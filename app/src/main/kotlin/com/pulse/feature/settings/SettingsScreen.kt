package com.pulse.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulse.domain.text.bidiIsolate
import com.pulse.domain.text.toPersianDigits

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var url by remember(state.settings.workerBaseUrl) { mutableStateOf(state.settings.workerBaseUrl) }
    var password by remember { mutableStateOf("") }

    val planPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.onIntent(SettingsIntent.ImportPlanUri(uri))
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is SettingsEffect.ShowMessage -> onShowMessage(effect.text)
                is SettingsEffect.ShowError -> onShowMessage(effect.error.userMessageFa)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("تنظیمات و همگام‌سازی") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "بازگشت")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("همگام‌سازی Cloudflare Worker", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (state.isLoggedIn) "متصل (Rev ${state.settings.lastSyncRev.toPersianDigits()})" else "متصل نیست",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        OutlinedTextField(
                            value = url,
                            onValueChange = { url = it },
                            label = { Text("آدرس Worker") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("رمز عبور") },
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { viewModel.onIntent(SettingsIntent.Login(url, password)) }) {
                                Text("ورود و اتصال")
                            }
                            if (state.isLoggedIn) {
                                OutlinedButton(onClick = { viewModel.onIntent(SettingsIntent.SyncNow) }) {
                                    Text("سینک الان")
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("نسخه برنامه درسی (PlanManifest)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "نسخه ${state.planVersion.toPersianDigits()} · ${state.planChecksum.bidiIsolate()}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        OutlinedButton(onClick = { planPicker.launch(arrayOf("application/json")) }) {
                            Text("بارگذاری فایل plan.json آفلاین")
                        }
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("ظاهر و انیمیشن", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        SettingSwitchRow(
                            title = "حالت آرام (بدون انیمیشن)",
                            checked = state.settings.calmMotion,
                            onCheckedChange = { viewModel.onIntent(SettingsIntent.SetCalmMotion(it)) },
                        )
                        SettingSwitchRow(
                            title = "مشکی مطلق OLED در حالت شب",
                            checked = state.settings.oledBlack,
                            onCheckedChange = { viewModel.onIntent(SettingsIntent.SetOledBlack(it)) },
                        )
                        SettingSwitchRow(
                            title = "رنگ پویا از والپیپر (Dynamic Color)",
                            checked = state.settings.dynamicColor,
                            onCheckedChange = { viewModel.onIntent(SettingsIntent.SetDynamicColor(it)) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
