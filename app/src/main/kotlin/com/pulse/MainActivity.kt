package com.pulse

import androidx.compose.ui.res.stringResource
import com.pulse.ui.designsystem.PulseMessage
import androidx.compose.runtime.mutableStateListOf
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.androidx.compose.koinViewModel

sealed interface OverlayDest {
    data object Settings : OverlayDest
    data class Timer(val taskId: Int) : OverlayDest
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

    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(
        initialPage = if (openSnapErrorOnStart) 2 else 0,
        pageCount = { 4 },
    )
    var overlay by remember { mutableStateOf<OverlayDest?>(null) }

    BackHandler(enabled = overlay != null || pagerState.currentPage != 0) {
        if (overlay != null) {
            overlay = null
        } else {
            scope.launch { pagerState.animateScrollToPage(0) }
        }
    }

    LaunchedEffect(openSnapErrorOnStart) {
        if (openSnapErrorOnStart) errorsVm.onIntent(ErrorsIntent.OpenCapture(true))
    }

    // G20: queued messages (no overwrite), optional action (Undo), longer dwell when actionable.
    val messages = remember { mutableStateListOf<PulseMessage>() }
    val postMessage: (PulseMessage) -> Unit = { m ->
        val duplicate = m.onAction == null && messages.any { it.onAction == null && it.text == m.text }
        if (!duplicate) {
            messages.add(m)
            while (messages.size > 3) messages.removeAt(1)
        }
    }
    val currentMessage = messages.firstOrNull()
    val a11yManager = LocalAccessibilityManager.current
    LaunchedEffect(currentMessage) {
        if (currentMessage != null) {
            val baseTimeout = if (currentMessage.onAction != null) 6000L else 3200L
            val effectiveTimeout = a11yManager?.calculateRecommendedTimeoutMillis(
                originalTimeoutMillis = baseTimeout,
                containsIcons = true,
                containsText = true,
                containsControls = currentMessage.onAction != null,
            ) ?: baseTimeout
            delay(effectiveTimeout)
            messages.remove(currentMessage)
        }
    }
    val undoLabel = stringResource(R.string.action_undo)
    val postUndo: (String, () -> Unit) -> Unit = { text, undo ->
        postMessage(PulseMessage(text, actionLabel = undoLabel, onAction = undo))
    }

    var dockVisible by remember { mutableStateOf(true) }
    // B4: never strand the user without navigation — a new page (which may be too
    // short to scroll) or a closed overlay always brings the dock back.
    LaunchedEffect(pagerState.currentPage, overlay) {
        dockVisible = true
    }
    val hideOnScroll = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -14f) dockVisible = false
                else if (available.y > 14f) dockVisible = true
                return Offset.Zero
            }
        }
    }

    val dockLabels = listOf(
        stringResource(R.string.tab_today),
        stringResource(R.string.tab_plan),
        stringResource(R.string.tab_errors),
        stringResource(R.string.tab_analytics),
    )
    val destinations = remember(dockLabels) {
        listOf(
            DockDestination("today", dockLabels[0], Icons.Rounded.Today),
            DockDestination("plan", dockLabels[1], Icons.Rounded.CalendarMonth),
            DockDestination("errors", dockLabels[2], Icons.Rounded.ErrorOutline),
            DockDestination("analytics", dockLabels[3], Icons.Rounded.Analytics),
        )
    }

    val tabScrollSpec = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 520f,
    )
    val overlaySpatial = MaterialTheme.motionScheme.defaultSpatialSpec<androidx.compose.ui.unit.IntOffset>()
    val overlayFade = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        SharedTransitionLayout {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(hideOnScroll),
            ) {
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 3,
                userScrollEnabled = true,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                when (page) {
                    0 -> TodayRoute(
                        viewModel = todayVm,
                        sharedScope = this@SharedTransitionLayout,
                        openTimerTaskId = (overlay as? OverlayDest.Timer)?.taskId,
                        onOpenTimer = { id -> overlay = OverlayDest.Timer(id) },
                        onOpenSettings = { overlay = OverlayDest.Settings },
                        onShowMessage = { postMessage(PulseMessage(it)) },
                        onShowUndo = postUndo,
                    )
                    1 -> PlanRoute(
                        viewModel = planVm,
                        onOpenSettings = { overlay = OverlayDest.Settings },
                        onShowMessage = { postMessage(PulseMessage(it)) },
                        onShowUndo = postUndo,
                    )
                    2 -> ErrorsRoute(
                        viewModel = errorsVm,
                        attachmentStore = attachmentStore,
                        onShowMessage = { postMessage(PulseMessage(it)) },
                        onShowUndo = postUndo,
                    )
                    else -> AnalyticsRoute(
                        viewModel = analyticsVm,
                        onOpenSettings = { overlay = OverlayDest.Settings },
                        onShowMessage = { postMessage(PulseMessage(it)) },
                    )
                }
            }

            ExpressiveDock(
                destinations = destinations,
                currentIndex = pagerState.targetPage,
                visible = dockVisible && overlay == null,
                onSelectIndex = { idx ->
                    scope.launch {
                        dockVisible = true
                        pagerState.animateScrollToPage(idx, animationSpec = tabScrollSpec)
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp),
            )

            AnimatedVisibility(
                visible = overlay != null,
                enter = slideInVertically(overlaySpatial) { it / 6 } + fadeIn(overlayFade),
                exit = slideOutVertically(overlaySpatial) { it / 6 } + fadeOut(overlayFade),
            ) {
                when (val ov = overlay) {
                    OverlayDest.Settings -> SettingsScreen(
                        viewModel = settingsVm,
                        onBack = { overlay = null },
                        onShowMessage = { postMessage(PulseMessage(it)) },
                    )
                    is OverlayDest.Timer -> FocusTimerScreen(
                        taskId = ov.taskId,
                        viewModel = todayVm,
                        sharedScope = this@SharedTransitionLayout,
                        animatedScope = this@AnimatedVisibility,
                        onBack = { overlay = null },
                    )
                    null -> Unit
                }
            }

            currentMessage?.let { msg ->
                OrionMessage(
                    message = msg.text,
                    actionLabel = msg.actionLabel,
                    onAction = msg.onAction?.let { act -> { act(); messages.remove(msg) } },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = if (overlay == null) 88.dp else 16.dp),
                )
            }
        }
    }
    }
}
