package com.pulse.feature.settings

import com.pulse.ui.designsystem.PulseShapes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.pulse.data.ai.AiProviderConfig
import com.pulse.data.ai.AiProviderType

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiSettingsSheet(
    currentConfig: AiProviderConfig,
    hasSavedKey: Boolean,
    isTesting: Boolean,
    onSave: (AiProviderConfig, String?) -> Unit,
    onTestConnection: (AiProviderConfig, String?) -> Unit,
    onClearKey: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var provider by remember(currentConfig) { mutableStateOf(currentConfig.provider) }
    var modelId by remember(currentConfig) { mutableStateOf(currentConfig.modelId) }
    var customBaseUrl by remember(currentConfig) { mutableStateOf(currentConfig.customBaseUrl) }
    var rawApiKey by remember { mutableStateOf("") }
    var revealKey by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = "تنظیمات دستیار هوش مصنوعی (BYOK)",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }

            Surface(
                shape = PulseShapes.Chip,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "کلید API فقط با رمزنگاری Keystore روی گوشی ذخیره می‌شود و مستقیماً به سرویس انتخابی خودت متصل می‌شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp),
                )
            }

            Text("انتخاب سرویس", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AiProviderType.entries.forEach { p ->
                    FilterChip(
                        selected = provider == p,
                        onClick = {
                            provider = p
                            modelId = p.defaultModel
                        },
                        label = { Text(p.labelFa) },
                    )
                }
            }

            OutlinedTextField(
                value = modelId,
                onValueChange = { modelId = it },
                label = { Text("نام مدل (Model ID)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = PulseShapes.Control,
            )

            if (provider == AiProviderType.CUSTOM_OPENAI) {
                OutlinedTextField(
                    value = customBaseUrl,
                    onValueChange = { customBaseUrl = it },
                    label = { Text("آدرس پایه (Base URL)") },
                    placeholder = { Text("https://api.example.com/v1") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = PulseShapes.Control,
                )
            }

            OutlinedTextField(
                value = rawApiKey,
                onValueChange = { rawApiKey = it },
                label = { Text(if (hasSavedKey) "کلید API جدید (برای تغییر وارد کن)" else "کلید API شخصی") },
                singleLine = true,
                visualTransformation = if (revealKey) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton(onClick = { revealKey = !revealKey }) {
                        Icon(
                            if (revealKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = null,
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = PulseShapes.Control,
            )

            val builtConfig = AiProviderConfig(
                provider = provider,
                modelId = modelId.trim().ifBlank { provider.defaultModel },
                customBaseUrl = customBaseUrl.trim(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { onTestConnection(builtConfig, rawApiKey.takeIf { it.isNotBlank() }) },
                    enabled = !isTesting && (rawApiKey.isNotBlank() || hasSavedKey),
                    modifier = Modifier.weight(1f),
                    shape = CircleShape,
                ) {
                    Text(if (isTesting) "در حال تست..." else "تست اتصال")
                }
                if (hasSavedKey) {
                    OutlinedButton(
                        onClick = {
                            rawApiKey = ""
                            onClearKey()
                        },
                        shape = CircleShape,
                    ) {
                        Text("حذف کلید", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            Button(
                onClick = {
                    onSave(builtConfig, rawApiKey.takeIf { it.isNotBlank() })
                    rawApiKey = ""
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
                shape = CircleShape,
            ) {
                Text("ذخیره تنظیمات")
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
