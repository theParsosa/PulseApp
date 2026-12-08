package com.pulse.widget

import androidx.glance.LocalContext
import com.pulse.R
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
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
import com.pulse.data.sync.PulseRepository
import com.pulse.domain.engine.DailyPlanEngine
import com.pulse.domain.text.toPersianDigits
import kotlinx.coroutines.flow.first
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

class PulseSmallWidget : GlanceAppWidget(), KoinComponent {
    private val repository: PulseRepository by inject()

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val manifest = repository.planManifest.first()
        val progress = repository.taskProgressMap.first()
        val overrides = repository.dayOverridesMap.first()
        val today = LocalDate.now()
        val summary = manifest?.let { DailyPlanEngine.computeDayView(today, it, progress, overrides, false) }
        val preDays = ChronoUnit.DAYS.between(today, LocalDate.of(2027, 2, 4)).coerceAtLeast(0)

        provideContent {
            GlanceTheme {
                SmallWidgetContent(
                    completedMin = summary?.completedMinutes ?: 0,
                    totalMin = summary?.totalMinutes ?: 0,
                    daysToExam = preDays.toInt(),
                )
            }
        }
    }
}

@Composable
private fun SmallWidgetContent(completedMin: Int, totalMin: Int, daysToExam: Int) {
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
        Spacer(GlanceModifier.height(4.dp))
        Text(
            text = context.getString(R.string.widget_days_to_exam, daysToExam.toPersianDigits()),
            style = TextStyle(color = GlanceTheme.colors.onPrimaryContainer),
        )
    }
}

class PulseMediumWidget : GlanceAppWidget(), KoinComponent {
    private val repository: PulseRepository by inject()

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val manifest = repository.planManifest.first()
        val progress = repository.taskProgressMap.first()
        val overrides = repository.dayOverridesMap.first()
        val today = LocalDate.now()
        val tasks = manifest?.let {
            DailyPlanEngine.computeDayView(today, it, progress, overrides, false).allTasksForDay.take(3)
        }.orEmpty()

        provideContent {
            GlanceTheme {
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .background(GlanceTheme.colors.surface)
                        .padding(12.dp),
                ) {
                    Text(
                        text = context.getString(R.string.widget_first_tasks),
                        style = TextStyle(fontWeight = FontWeight.Bold, color = GlanceTheme.colors.onSurface),
                    )
                    Spacer(GlanceModifier.height(6.dp))
                    tasks.forEach { task ->
                        val done = progress[task.id]?.completed == true
                        CheckBox(
                            checked = done,
                            onCheckedChange = actionRunCallback<ToggleTaskWidgetAction>(
                                actionParametersOf(TaskIdKey to task.id, DoneStateKey to !done)
                            ),
                            text = context.getString(R.string.widget_task_item, task.title, task.minutes.toPersianDigits()),
                        )
                    }
                }
            }
        }
    }
}

private val TaskIdKey = ActionParameters.Key<Int>("task_id")
private val DoneStateKey = ActionParameters.Key<Boolean>("done_state")

class ToggleTaskWidgetAction : ActionCallback, KoinComponent {
    private val repository: PulseRepository by inject()

    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val taskId = parameters[TaskIdKey] ?: return
        val done = parameters[DoneStateKey] ?: return
        repository.toggleTaskDone(taskId, done)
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
