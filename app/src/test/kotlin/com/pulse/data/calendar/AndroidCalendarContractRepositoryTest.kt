package com.pulse.data.calendar

import android.Manifest
import android.content.Context
import android.provider.CalendarContract
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.fakes.RoboCursor
import org.robolectric.shadows.ShadowContentResolver
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class AndroidCalendarContractRepositoryTest {

    @Test
    fun `permission denied returns empty lists and failed export cleanly`() = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val app = RuntimeEnvironment.getApplication()
        Shadows.shadowOf(app).denyPermissions(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)

        val repo = AndroidCalendarContractRepository(context)
        assertFalse(repo.hasReadPermission())
        assertFalse(repo.hasWritePermission())
        assertTrue(repo.listDeviceCalendars().isEmpty())
        assertTrue(repo.getEventsInRange(LocalDate.now(), LocalDate.now().plusDays(1), setOf(1L)).isEmpty())
        assertTrue(repo.exportStudyBlock(1L, "Test", 1000L, 2000L, "Desc").isFailure)
    }

    @Test
    fun `granted read permission lists calendars and expands instances in range`() = runBlocking {
        val context: Context = RuntimeEnvironment.getApplication()
        val app = RuntimeEnvironment.getApplication()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.READ_CALENDAR)

        val today = LocalDate.of(2026, 12, 15)
        val zone = ZoneId.systemDefault()
        val startMs = today.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        val endMs = today.atTime(11, 30).atZone(zone).toInstant().toEpochMilli()

        val calCursor = RoboCursor().apply {
            setColumnNames(
                listOf(
                    CalendarContract.Calendars._ID,
                    CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
                    CalendarContract.Calendars.ACCOUNT_NAME,
                    CalendarContract.Calendars.ACCOUNT_TYPE,
                    CalendarContract.Calendars.CALENDAR_COLOR,
                    CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL,
                ),
            )
            setResults(
                arrayOf(
                    arrayOf<Any?>(42L, "Personal", "user@gmail.com", "com.google", 0xFF123456.toInt(), CalendarContract.Calendars.CAL_ACCESS_OWNER),
                ),
            )
        }

        val instCursor = RoboCursor().apply {
            setColumnNames(
                listOf(
                    CalendarContract.Instances.EVENT_ID,
                    CalendarContract.Instances.CALENDAR_ID,
                    CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
                    CalendarContract.Instances.TITLE,
                    CalendarContract.Instances.BEGIN,
                    CalendarContract.Instances.END,
                    CalendarContract.Instances.ALL_DAY,
                    CalendarContract.Instances.EVENT_LOCATION,
                ),
            )
            setResults(
                arrayOf(
                    arrayOf<Any?>(99L, 42L, "Personal", "کلاس فیزیولوژی", startMs, endMs, 0, "تالار ۱"),
                ),
            )
        }

        val shadowResolver: ShadowContentResolver = Shadows.shadowOf(context.contentResolver)
        shadowResolver.setCursor(CalendarContract.Calendars.CONTENT_URI, calCursor)
        val rangeStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val rangeEnd = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L
        val instUri = CalendarContract.Instances.CONTENT_URI.buildUpon()
            .appendPath(rangeStart.toString())
            .appendPath(rangeEnd.toString())
            .build()
        shadowResolver.setCursor(instUri, instCursor)

        val repo = AndroidCalendarContractRepository(context)
        assertTrue(repo.hasReadPermission())
        val cals = repo.listDeviceCalendars()
        assertEquals(1, cals.size)
        assertEquals("Personal", cals.first().displayName)
        assertTrue(cals.first().isWritable)

        val events = repo.getEventsInRange(today, today, setOf(42L))
        assertEquals(1, events.size)
        assertEquals("کلاس فیزیولوژی", events.first().title)
        assertEquals("تالار ۱", events.first().location)
    }
}
