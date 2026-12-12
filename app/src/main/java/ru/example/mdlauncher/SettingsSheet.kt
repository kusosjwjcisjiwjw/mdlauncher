package ru.example.mdlauncher

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    darkIcons: Boolean,
    perf: Boolean,
    hasWidget: Boolean,
    onDarkIcons: (Boolean) -> Unit,
    onPerf: (Boolean) -> Unit,
    onPickWidget: () -> Unit,
    onRemoveWidget: () -> Unit,
    onMakeDefault: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val notifAccess = NotificationManagerCompat.getEnabledListenerPackages(context)
        .contains(context.packageName)
    var showLogs by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text("Настройки", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(12.dp))

            SwitchRow(
                title = "Чёрные иконки",
                subtitle = "Монохромные иконки на светлой подложке",
                checked = darkIcons,
                onChange = onDarkIcons
            )
            SwitchRow(
                title = "Режим производительности",
                subtitle = "Без анимаций и теней. Для слабых телефонов",
                checked = perf,
                onChange = onPerf
            )

            Spacer(Modifier.height(20.dp))
            if (hasWidget) {
                OutlinedButton(onClick = onRemoveWidget, modifier = Modifier.fillMaxWidth()) {
                    Text("Убрать виджет")
                }
                Spacer(Modifier.height(8.dp))
            }
            Button(onClick = onPickWidget, modifier = Modifier.fillMaxWidth()) {
                Text("Добавить виджет")
            }

            Spacer(Modifier.height(20.dp))
            Text("Уведомления", style = MaterialTheme.typography.titleMedium)
            Text(
                if (notifAccess) {
                    "Доступ разрешён: уведомления видны в панели."
                } else {
                    "Доступа нет: панель уведомлений пуста."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Настроить доступ к уведомлениям")
            }

            Spacer(Modifier.height(20.dp))
            Button(onClick = onMakeDefault, modifier = Modifier.fillMaxWidth()) {
                Text("Сделать главным лаунчером")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { showLogs = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Журнал (logs.txt)")
            }
        }
    }

    if (showLogs) {
        LogsDialog(onDismiss = { showLogs = false })
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun LogsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var text by remember { mutableStateOf(AppLog.read()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("logs.txt") },
        text = {
            Column(
                Modifier
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    if (text.isBlank()) "Записей пока нет." else text,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { shareLog(context, text) }) {
                Text("Поделиться")
            }
        },
        dismissButton = {
            TextButton(onClick = {
                AppLog.clear()
                text = AppLog.read()
            }) {
                Text("Очистить")
            }
        }
    )
}

private fun shareLog(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_SUBJECT, "logs.txt, MD Launcher")
        .putExtra(Intent.EXTRA_TEXT, text.ifBlank { "Записей нет" })
    context.startActivity(Intent.createChooser(intent, "Отправить журнал"))
}
