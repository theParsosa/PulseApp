package com.pulse

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulse.data.preferences.PulsePreferences
import com.pulse.data.preferences.PulseSettings
import com.pulse.feature.analytics.AnalyticsRoute
import com.pulse.feature.analytics.AnalyticsViewModel
import com.pulse.feature.errors.ErrorsIntent
import com.pulse.feature.errors.ErrorsRoute
import com.pulse.feature.errors.ErrorsViewModel
import com.pulse.feature.plan.PlanRoute
import com.pulse.feature.plan.PlanViewModel
import com.pulse.feature.settings.SettingsScreen
import com.pulse.feature.settings.SettingsViewModel
import com.pulse.feature.today.FocusTimerScreen
import com.pulse.feature.today.TodayRoute
import com.pulse.feature.today.TodayViewModel
import com.pulse.system.ErrorAttachmentStore
import com.pulse.ui.designsystem.DockDestination
import com.pulse.ui.designsystem.ExpressiveDock
import com.pulse.ui.designsystem.OrionMessage
import com.pulse.ui.designsystem.PulseTheme
import kotlinx.coroutines.delay
import org.koin.android.ext.android.inject
import org.koin.androidx.compose.koinViewModel

sealed interface PulseDest {
    data object Today : PulseDest
    data object Plan : PulseDest
    data object Errors : PulseDest
    data object Analytics : PulseDest
    data object Settings : PulseDest
    data class Timer(val taskId: Int) : PulseDest
}

class MainActivity : ComponentActivity() {
    private val prefs: PulsePreferences by inject()
    private val attachmentStore: ErrorAttachmentStore by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val snapShortcut = intent?.action == "com.pulse.action.SNAP_ERROR"

        setContent {
            val settings by prefs.settings.collectAsStateWithLifecycle(initialValue = PulseSettings())
            PulseTheme(
                darkMode = settings.darkMode,
                oledBlack = settings.oledBlack,
                dynamicColor = settings.dynamicColor,
                calmMotion = settings.calmMotion,
            ) {
                PulseRoot(
                    openSnapErrorOnStart = snapShortcut,
                    attachmentStore = attachmentStore,
                )
            }
        }
    }
}

@Composable
private fun PulseRoot(
    openSnapErrorOnStart: Boolean,
    attachmentStore: ErrorAttachmentStore,
) {
    val todayVm: TodayViewModel = koinViewModel()
    val planVm: PlanViewModel = koinViewModel()
    val errorsVm: ErrorsViewModel = koinViewModel()
    val analyticsVm: AnalyticsViewModel = koinViewModel()
    val settingsVm: SettingsViewModel = koinViewModel()

    val backstack = remember { mutableStateListOf<PulseDest>(if (openSnapErrorOnStart) PulseDest.Errors else PulseDest.Today) }
    val current = backstack.lastOrNull() ?: PulseDest.Today

    LaunchedEffect(openSnapErrorOnStart) {
        if (openSnapErrorOnStart) errorsVm.onIntent(ErrorsIntent.OpenCapture(true))
    }

    var snackMessage by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(snackMessage) {
        if (snackMessage != null) {
            delay(3200L)
            snackMessage = null
        }
    }

    var dockVisible by remember { mutableStateOf(true) }
    val hideOnScroll = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -12f) dockVisible = false
                else if (available.y > 12f) dockVisible = true
                return Offset.Zero
            }
        }
    }

    val destinations = remember {
        listOf(
            DockDestination("today", "امروز", Icons.Rounded.Today),
            DockDestination("plan", "برنامه", Icons.Rounded.CalendarMonth),
            DockDestination("errors", "خطاها", Icons.Rounded.ErrorOutline),
            DockDestination("analytics", "آمار", Icons.Rounded.Analytics),
        )
    }

    val isRootTab = current is PulseDest.Today || current is PulseDest.Plan ||
        current is PulseDest.Errors || current is PulseDest.Analytics

    SharedTransitionLayout {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(hideOnScroll),
        ) {
            Scaffold(
                topBar = {
                    if (isRootTab) {
                        TopAppBar(
                            title = { Text("پالس") },
                            actions = {
                                IconButton(onClick = { backstack.add(PulseDest.Settings) }) {
                                    Icon(Icons.Rounded.Settings, contentDescription = "تنظیمات")
                                }
                            },
                        )
                    }
                },
            ) { innerPadding ->
                AnimatedContent(
                    targetState = current,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "pulseNav",
                ) { dest ->
                    when (dest) {
                        PulseDest.Today -> TodayRoute(
                            viewModel = todayVm,
                            sharedScope = this@SharedTransitionLayout,
                            animatedScope = this@AnimatedContent,
                            onOpenTimer = { id -> backstack.add(PulseDest.Timer(id)) },
                            onShowMessage = { snackMessage = it },
                        )
                        PulseDest.Plan -> PlanRoute(
                            viewModel = planVm,
                            onShowMessage = { snackMessage = it },
                        )
                        PulseDest.Errors -> ErrorsRoute(
                            viewModel = errorsVm,
                            attachmentStore = attachmentStore,
                            onShowMessage = { snackMessage = it },
                        )
                        PulseDest.Analytics -> AnalyticsRoute(
                            viewModel = analyticsVm,
                            onShowMessage = { snackMessage = it },
                        )
                        PulseDest.Settings -> SettingsScreen(
                            viewModel = settingsVm,
                            onBack = { if (backstack.size > 1) backstack.removeAt(backstack.lastIndex) },
                            onShowMessage = { snackMessage = it },
                        )
                        is PulseDest.Timer -> FocusTimerScreen(
                            taskId = dest.taskId,
                            viewModel = todayVm,
                            sharedScope = this@SharedTransitionLayout,
                            animatedScope = this@AnimatedContent,
                            onBack = { if (backstack.size > 1) backstack.removeAt(backstack.lastIndex) },
                        )
                    }
                }
            }

            if (isRootTab) {
                val activeRoute = when (current) {
                    PulseDest.Today -> "today"
                    PulseDest.Plan -> "plan"
                    PulseDest.Errors -> "errors"
                    PulseDest.Analytics -> "analytics"
                    else -> "today"
                }
                ExpressiveDock(
                    destinations = destinations,
                    currentRoute = activeRoute,
                    visible = dockVisible,
                    onSelect = { route ->
                        val target = when (route) {
                            "today" -> PulseDest.Today
                            "plan" -> PulseDest.Plan
                            "errors" -> PulseDest.Errors
                            else -> PulseDest.Analytics
                        }
                        backstack.clear()
                        backstack.add(target)
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 16.dp),
                )
            }

            snackMessage?.let { msg ->
                OrionMessage(
                    message = msg,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = if (isRootTab) 88.dp else 16.dp),
                )
            }
        }
    }
}
