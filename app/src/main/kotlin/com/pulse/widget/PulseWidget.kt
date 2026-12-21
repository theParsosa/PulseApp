package com.pulse.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.CheckBox
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.pulse.MainActivity
import com.pulse.R
import com.pulse.data.sync.PulseRepository
import com.pulse.domain.engine.UniversalPlanEngine
import com.pulse.domain.text.bidiIsolate
import com.pulse.domain.text.toPersianDigits
import kotlinx.coroutines.flow.first
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

class PulseSmallWidget : GlanceAppWidget(), KoinComponent {
    private val repository: PulseRepository by inject()

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val items = repository.studyItems.first()
        val completions = repository.completionsMap.first()
        val subjects = repository.subjects.first().associateBy { it.id }
        val overrides = repository.dayOverridesMap.first()
        val goals = repository.goalEvents.first()
        val today = LocalDate.now()
        val summary = UniversalPlanEngine.computeDaySnapshot(
            date = today,
            items = items,
            completions = completions,
            subjects = subjects,
            dayOverride = overrides[today.toString()],
        )
        val nextGoal = goals
            .filter { it.isPrimaryCountdown }
            .mapNotNull { g ->
                val d = runCatching { ChronoUnit.DAYS.between(today, LocalDate.parse(g.targetDate)) }.getOrNull()
                if (d != null && d >= 0) d.toInt() to g.title else null
            }
            .minByOrNull { it.first }

        provideContent {
            GlanceTheme {
                SmallWidgetContent(
                    completedMin = summary.completedMinutes,
                    totalMin = summary.plannedMinutes,
                    nextGoalDays = nextGoal?.first,
                    nextGoalTitle = nextGoal?.second,
                )
            }
        }
    }
}

@Composable
private fun SmallWidgetContent(
    completedMin: Int,
    totalMin: Int,
    nextGoalDays: Int?,
    nextGoalTitle: String?,
) {
    val context = LocalContext.current
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.primaryContainer)
            .padding(14.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) {
        Text(
            text = context.getString(R.string.widget_today_title),
            style = TextStyle(fontWeight = FontWeight.Bold, color = GlanceTheme.colors.onPrimaryContainer),
        )
        Spacer(GlanceModifier.height(6.dp))
        Text(
            text = context.getString(R.string.widget_minutes_progress, completedMin.toPersianDigits(), totalMin.toPersianDigits()),
            style = TextStyle(color = GlanceTheme.colors.onPrimaryContainer),
        )
        if (nextGoalDays != null && !nextGoalTitle.isNullOrBlank()) {
            Spacer(GlanceModifier.height(4.dp))
            Text(
                text = context.getString(R.string.widget_days_to_exam, nextGoalDays.toPersianDigits(), nextGoalTitle.bidiIsolate()),
                style = TextStyle(color = GlanceTheme.colors.onPrimaryContainer),
            )
        }
    }
}

class PulseMediumWidget : GlanceAppWidget(), KoinComponent {
    private val repository: PulseRepository by inject()

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val items = repository.studyItems.first()
        val completions = repository.completionsMap.first()
        val subjects = repository.subjects.first().associateBy { it.id }
        val overrides = repository.dayOverridesMap.first()
        val today = LocalDate.now()
        val occurrences = UniversalPlanEngine.computeDaySnapshot(
            date = today,
            items = items,
            completions = completions,
            subjects = subjects,
            dayOverride = overrides[today.toString()],
        ).scheduledItems.take(3)

        provideContent {
            GlanceTheme {
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .background(GlanceTheme.colors.surface)
                        .padding(12.dp)
                        .clickable(actionStartActivity<MainActivity>()),
                ) {
                    Text(
                        text = context.getString(R.string.widget_first_tasks),
                        style = TextStyle(fontWeight = FontWeight.Bold, color = GlanceTheme.colors.onSurface),
                    )
                    Spacer(GlanceModifier.height(6.dp))
                    if (occurrences.isEmpty()) {
                        Text(
                            text = context.getString(R.string.widget_empty_tasks),
                            style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant),
                        )
                    } else {
                        occurrences.forEach { occ ->
                            CheckBox(
                                checked = occ.done,
                                onCheckedChange = actionRunCallback<ToggleTaskWidgetAction>(
                                    actionParametersOf(
                                        ItemIdKey to occ.item.id,
                                        OccurrenceKeyParam to occ.occurrenceKey,
                                        DoneStateKey to !occ.done,
                                    ),
                                ),
                                text = context.getString(
                                    R.string.widget_task_item,
                                    occ.item.title.bidiIsolate(),
                                    occ.item.estimatedMinutes.toPersianDigits(),
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

private val ItemIdKey = ActionParameters.Key<String>("item_id")
private val OccurrenceKeyParam = ActionParameters.Key<String>("occurrence_key")
private val DoneStateKey = ActionParameters.Key<Boolean>("done_state")

class ToggleTaskWidgetAction : ActionCallback, KoinComponent {
    private val repository: PulseRepository by inject()

    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val itemId = parameters[ItemIdKey] ?: return
        val occKey = parameters[OccurrenceKeyParam] ?: LocalDate.now().toString()
        val done = parameters[DoneStateKey] ?: return
        repository.toggleItemCompletion(itemId, occKey, done)
        PulseWidgetUpdater.updateAll(context)
    }
}

class PulseSmallWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PulseSmallWidget()
}

class PulseMediumWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PulseMediumWidget()
}

object PulseWidgetUpdater {
    suspend fun updateAll(context: Context) {
        PulseSmallWidget().updateAll(context)
        PulseMediumWidget().updateAll(context)
    }
}
