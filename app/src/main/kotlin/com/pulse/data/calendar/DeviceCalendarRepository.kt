package com.pulse.data.calendar

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.pulse.domain.model.AppError
import com.pulse.domain.model.DeviceCalendarInfo
import com.pulse.domain.model.ExternalCalendarEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.util.TimeZone

interface DeviceCalendarRepository {
    fun hasReadPermission(): Boolean
    fun hasWritePermission(): Boolean
    suspend fun listDeviceCalendars(): List<DeviceCalendarInfo>
    suspend fun getEventsInRange(
        startDate: LocalDate,
        endDate: LocalDate,
        calendarIds: Set<Long>,
    ): List<ExternalCalendarEvent>
    suspend fun exportStudyBlock(
        calendarId: Long,
        title: String,
        startMillis: Long,
        endMillis: Long,
        description: String,
    ): Result<Long>
    fun observeCalendarChanges(): Flow<Unit>
}

class AndroidCalendarContractRepository(
    private val context: Context,
) : DeviceCalendarRepository {

    override fun hasReadPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    override fun hasWritePermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED

    override suspend fun listDeviceCalendars(): List<DeviceCalendarInfo> = withContext(Dispatchers.IO) {
        if (!hasReadPermission()) return@withContext emptyList()
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.ACCOUNT_TYPE,
            CalendarContract.Calendars.CALENDAR_COLOR,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL,
        )
        runCatching {
            buildList {
                context.contentResolver.query(
                    CalendarContract.Calendars.CONTENT_URI,
                    projection,
                    "${CalendarContract.Calendars.VISIBLE} = 1",
                    null,
                    "${CalendarContract.Calendars.ACCOUNT_NAME} ASC, ${CalendarContract.Calendars.CALENDAR_DISPLAY_NAME} ASC",
                )?.use { cursor ->
                    val idIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars._ID)
                    val nameIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)
                    val accNameIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.ACCOUNT_NAME)
                    val accTypeIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.ACCOUNT_TYPE)
                    val colorIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_COLOR)
                    val accessIdx = cursor.getColumnIndexOrThrow(CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL)
                    while (cursor.moveToNext()) {
                        val access = cursor.getInt(accessIdx)
                        add(
                            DeviceCalendarInfo(
                                id = cursor.getLong(idIdx),
                                displayName = cursor.getString(nameIdx) ?: "Calendar",
                                accountName = cursor.getString(accNameIdx) ?: "",
                                accountType = cursor.getString(accTypeIdx) ?: "",
                                colorInt = cursor.getInt(colorIdx),
                                isWritable = access >= CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR,
                            ),
                        )
                    }
                }
            }
        }.getOrElse { emptyList() }
    }

    override suspend fun getEventsInRange(
        startDate: LocalDate,
        endDate: LocalDate,
        calendarIds: Set<Long>,
    ): List<ExternalCalendarEvent> = withContext(Dispatchers.IO) {
        if (!hasReadPermission() || calendarIds.isEmpty()) return@withContext emptyList()
        val zone = ZoneId.systemDefault()
        val startMs = startDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val endMs = endDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L

        val uriBuilder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(uriBuilder, startMs)
        ContentUris.appendId(uriBuilder, endMs)

        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.CALENDAR_ID,
            CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.EVENT_LOCATION,
        )
        val placeholders = calendarIds.joinToString(",") { "?" }
        val selection = "${CalendarContract.Instances.CALENDAR_ID} IN ($placeholders)"
        val args = calendarIds.map(Long::toString).toTypedArray()

        runCatching {
            buildList {
                context.contentResolver.query(
                    uriBuilder.build(),
                    projection,
                    selection,
                    args,
                    "${CalendarContract.Instances.BEGIN} ASC",
                )?.use { cursor ->
                    val eventIdIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_ID)
                    val calIdIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.CALENDAR_ID)
                    val calNameIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.CALENDAR_DISPLAY_NAME)
                    val titleIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
                    val beginIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
                    val endIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.END)
                    val allDayIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.ALL_DAY)
                    val locIdx = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_LOCATION)
                    while (cursor.moveToNext()) {
                        val title = cursor.getString(titleIdx)?.trim().orEmpty()
                        if (title.isEmpty()) continue
                        add(
                            ExternalCalendarEvent(
                                eventId = cursor.getLong(eventIdIdx),
                                calendarId = cursor.getLong(calIdIdx),
                                calendarName = cursor.getString(calNameIdx) ?: "",
                                title = title,
                                startEpochMillis = cursor.getLong(beginIdx),
                                endEpochMillis = cursor.getLong(endIdx),
                                isAllDay = cursor.getInt(allDayIdx) == 1,
                                location = cursor.getString(locIdx)?.takeIf { it.isNotBlank() },
                            ),
                        )
                    }
                }
            }
        }.getOrElse { emptyList() }
    }

    override suspend fun exportStudyBlock(
        calendarId: Long,
        title: String,
        startMillis: Long,
        endMillis: Long,
        description: String,
    ): Result<Long> = withContext(Dispatchers.IO) {
        if (!hasWritePermission()) {
            return@withContext Result.failure(
                SecurityException("دسترسی نوشتن در تقویم داده نشده است"),
            )
        }
        runCatching {
            val values = ContentValues().apply {
                put(CalendarContract.Events.DTSTART, startMillis)
                put(CalendarContract.Events.DTEND, endMillis)
                put(CalendarContract.Events.TITLE, title)
                put(CalendarContract.Events.DESCRIPTION, description)
                put(CalendarContract.Events.CALENDAR_ID, calendarId)
                put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
            }
            val uri = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
                ?: error("ثبت رویداد در تقویم انجام نشد")
            ContentUris.parseId(uri)
        }
    }

    @OptIn(kotlinx.coroutines.FlowPreview::class)
    override fun observeCalendarChanges(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        runCatching {
            context.contentResolver.registerContentObserver(
                CalendarContract.Events.CONTENT_URI,
                true,
                observer,
            )
        }
        awaitClose {
            runCatching { context.contentResolver.unregisterContentObserver(observer) }
        }
    }.debounce(500L)
}
