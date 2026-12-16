package com.pulse.feature.common

import com.pulse.ui.designsystem.PulseShapes
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddTask
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.pulse.data.preferences.PulseSettings
import com.pulse.ui.designsystem.MorphBlob
import com.pulse.ui.designsystem.PulseAccentPresets
import com.pulse.ui.designsystem.segmentedItemShape
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WelcomeOnboardingSheet(
    settings: PulseSettings = PulseSettings(),
    onSetDarkMode: (String) -> Unit = {},
    onSetAccentPreset: (String) -> Unit = {},
    onSetReviewBoxEnabled: (Boolean) -> Unit = {},
    onSetCalendarSyncEnabled: (Boolean) -> Unit = {},
    onStartEmpty: () -> Unit,
    onCreateFirstTask: () -> Unit,
    onActivateDemo: () -> Unit,
    onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val pagerState = rememberPagerState(pageCount = { 4 })

    var notifGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var calGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED,
        )
    }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        notifGranted = ok
    }
    val calLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        calGranted = ok
        if (ok) onSetCalendarSyncEnabled(true)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = cs.background,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .drawWithCache {
                            val brush = Brush.radialGradient(
                                colors = listOf(
                                    cs.primaryContainer.copy(alpha = 0.65f),
                                    cs.primaryContainer.copy(alpha = 0f),
                                ),
                                center = Offset(size.width * 0.5f, 0f),
                                radius = size.width * 0.95f,
                            )
                            onDrawBehind { drawRect(brush = brush) }
                        },
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 22.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    // Top Bar: Step Indicator Dots + Skip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            repeat(4) { idx ->
                                val active = pagerState.currentPage == idx
                                val width by animateDpAsState(
                                    targetValue = if (active) 24.dp else 8.dp,
                                    animationSpec = spring(),
                                    label = "stepDot",
                                )
                                val color by animateColorAsState(
                                    targetValue = if (active) cs.primary else cs.outlineVariant,
                                    label = "stepDotColor",
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = color,
                                    modifier = Modifier
                                        .height(8.dp)
                                        .width(width),
                                ) {}
                            }
                        }
                        if (pagerState.currentPage < 3) {
                            TextButton(onClick = onStartEmpty) {
                                Text("رد کردن")
                            }
                        }
                    }

                    // Animated Pager Content
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    ) { page ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            when (page) {
                                0 -> OnboardingWelcomeStep()
                                1 -> OnboardingThemeStep(
                                    settings = settings,
                                    onSetDarkMode = onSetDarkMode,
                                    onSetAccentPreset = onSetAccentPreset,
                                )
                                2 -> OnboardingFeaturesPermissionsStep(
                                    reviewBoxEnabled = settings.reviewBoxEnabled,
                                    notifGranted = notifGranted,
                                    calGranted = calGranted,
                                    onToggleReviewBox = onSetReviewBoxEnabled,
                                    onRequestNotif = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    },
                                    onRequestCalendar = {
                                        calLauncher.launch(Manifest.permission.READ_CALENDAR)
                                    },
                                )
                                else -> OnboardingReadyStep(
                                    onCreateFirstTask = onCreateFirstTask,
                                    onActivateDemo = onActivateDemo,
                                    onStartEmpty = onStartEmpty,
                                )
                            }
                        }
                    }

                    // Bottom Navigation Row
                    if (pagerState.currentPage < 3) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (pagerState.currentPage > 0) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                                    },
                                    modifier = Modifier.height(50.dp),
                                    shape = CircleShape,
                                ) {
                                    Text("قبلی")
                                }
                            }
                            Button(
                                onClick = {
                                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp),
                                shape = CircleShape,
                            ) {
                                Text(
                                    text = if (pagerState.currentPage == 0) "شروع شخصی‌سازی" else "مرحله بعد",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingWelcomeStep() {
    val cs = MaterialTheme.colorScheme
    Spacer(Modifier.height(8.dp))
    MorphBlob(
        from = MaterialShapes.Cookie9Sided,
        to = MaterialShapes.Clover4Leaf,
        active = true,
        containerColor = cs.primaryContainer,
        modifier = Modifier.size(96.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = cs.onPrimaryContainer,
            modifier = Modifier.size(38.dp),
        )
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("به پالس خوش آمدید", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            text = "دستیار آرام و هوشمند برای نظم روزانه، تمرکز و پیگیری برنامه‌ها",
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        OnboardingCardRow(0, 3, Icons.Rounded.AddTask, "ثبت هوشمند با زبان محاوره‌ای", "بنویس «شیمی فردا ۷ صبح» تا خودش زمان و تاریخ را بچیند")
        OnboardingCardRow(1, 3, Icons.Rounded.CalendarMonth, "تقویم سه‌گانه و مناسبت‌ها", "شمسی، میلادی و قمری کنار رویدادهای تقویم گوشی")
        OnboardingCardRow(2, 3, Icons.Rounded.Timer, "تایمر تمرکز و پومودورو", "کار با آرامش، صداهای محیطی و آمار دقیق")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingThemeStep(
    settings: PulseSettings,
    onSetDarkMode: (String) -> Unit,
    onSetAccentPreset: (String) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Icon(Icons.Rounded.Palette, contentDescription = null, tint = cs.primary, modifier = Modifier.size(44.dp))
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("ظاهر دلخواهت را بساز", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            text = "رنگ‌بندی و حالت روشن یا تاریک را همین الان زنده انتخاب کن",
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("system" to "خودکار", "light" to "روشن", "dark" to "تاریک").forEach { (mode, label) ->
            val selected = settings.darkMode == mode
            Surface(
                onClick = { onSetDarkMode(mode) },
                shape = CircleShape,
                color = if (selected) cs.primaryContainer else cs.surfaceContainer,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        PulseAccentPresets.forEach { preset ->
            val selected = settings.accentPreset == preset.id
            Surface(
                onClick = { onSetAccentPreset(preset.id) },
                shape = CircleShape,
                color = if (selected) cs.primaryContainer else cs.surfaceContainerLow,
                border = if (selected) BorderStroke(2.dp, cs.primary) else null,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(shape = CircleShape, color = preset.swatchLight, modifier = Modifier.size(18.dp)) {}
                    Text(preset.labelFa, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun OnboardingFeaturesPermissionsStep(
    reviewBoxEnabled: Boolean,
    notifGranted: Boolean,
    calGranted: Boolean,
    onToggleReviewBox: (Boolean) -> Unit,
    onRequestNotif: () -> Unit,
    onRequestCalendar: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Text("ابزارها و دسترسی‌ها", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    Text(
        text = "هر کدام را بخواهی فعال کن؛ بعداً در تنظیمات قابل تغییر است",
        style = MaterialTheme.typography.bodySmall,
        color = cs.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        // Notification Permission
        Surface(
            onClick = { if (!notifGranted) onRequestNotif() },
            shape = segmentedItemShape(0, 3, 22.dp, 6.dp),
            color = cs.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Rounded.Notifications, contentDescription = null, tint = cs.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text("اعلان‌های تایمر و یادآور", style = MaterialTheme.typography.titleSmall)
                    Text("نمایش زمان‌سنج روی صفحه قفل", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
                if (notifGranted) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = cs.primary)
                } else {
                    Text("فعال‌سازی", style = MaterialTheme.typography.labelLarge, color = cs.primary)
                }
            }
        }

        // Calendar Permission
        Surface(
            onClick = { if (!calGranted) onRequestCalendar() },
            shape = segmentedItemShape(1, 3, 22.dp, 6.dp),
            color = cs.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = cs.secondary)
                Column(modifier = Modifier.weight(1f)) {
                    Text("اتصال تقویم گوشی و گوگل", style = MaterialTheme.typography.titleSmall)
                    Text("نمایش کلاس‌ها و جلسات در تقویم پالس", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
                if (calGranted) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = cs.secondary)
                } else {
                    Text("اتصال", style = MaterialTheme.typography.labelLarge, color = cs.secondary)
                }
            }
        }

        // Optional Review Box Toggle
        Surface(
            onClick = { onToggleReviewBox(!reviewBoxEnabled) },
            shape = segmentedItemShape(2, 3, 22.dp, 6.dp),
            color = cs.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Rounded.Style, contentDescription = null, tint = cs.tertiary)
                Column(modifier = Modifier.weight(1f)) {
                    Text("جعبه مرور هوشمند", style = MaterialTheme.typography.titleSmall)
                    Text("افزودن وظایف مروری با تکرار زمان‌بندی‌شده", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
                Switch(checked = reviewBoxEnabled, onCheckedChange = onToggleReviewBox)
            }
        }
    }
}

@Composable
private fun OnboardingReadyStep(
    onCreateFirstTask: () -> Unit,
    onActivateDemo: () -> Unit,
    onStartEmpty: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Spacer(Modifier.height(16.dp))
    MorphBlob(
        from = MaterialShapes.Sunny,
        to = MaterialShapes.Clover4Leaf,
        active = true,
        containerColor = cs.secondaryContainer,
        modifier = Modifier.size(92.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = cs.onSecondaryContainer,
            modifier = Modifier.size(38.dp),
        )
    }
    Text("همه‌چیز آماده است!", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    Text(
        text = "چطور دوست داری شروع کنی؟",
        style = MaterialTheme.typography.bodyMedium,
        color = cs.onSurfaceVariant,
    )
    Spacer(Modifier.height(8.dp))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Button(
            onClick = onCreateFirstTask,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = CircleShape,
        ) {
            Icon(Icons.Rounded.AddTask, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("ساخت اولین وظیفه", style = MaterialTheme.typography.titleMedium)
        }
        OutlinedButton(
            onClick = onActivateDemo,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = CircleShape,
        ) {
            Icon(Icons.Rounded.Explore, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("امتحان حالت دمو (نمونه کامل)")
        }
        TextButton(
            onClick = onStartEmpty,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Text("ورود با فضای خالی")
        }
    }
}

@Composable
private fun OnboardingCardRow(
    index: Int,
    total: Int,
    icon: ImageVector,
    title: String,
    subtitle: String,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = segmentedItemShape(index, total, outer = 22.dp, inner = 6.dp),
        color = cs.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = PulseShapes.Chip,
                color = cs.secondaryContainer,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = cs.onSecondaryContainer,
                    modifier = Modifier.padding(9.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        }
    }
}
