package ru.example.mdlauncher

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/** Виджет, который уже добавлен на главный экран. */
@Composable
fun WidgetSlot(host: AppWidgetHost, manager: AppWidgetManager, widgetId: Int) {
    val info = manager.getAppWidgetInfo(widgetId) ?: return
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        // minHeight у виджета указан в dp
        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .height(info.minHeight.coerceAtLeast(110).dp),
            factory = { ctx -> host.createView(ctx, widgetId, info) }
        )
    }
}

/** Список установленных виджетов. */
@Composable
fun WidgetPicker(
    manager: AppWidgetManager,
    onPick: (AppWidgetProviderInfo) -> Unit,
    onDismiss: () -> Unit
) {
    val pm = LocalContext.current.packageManager
    val providers = remember {
        manager.installedProviders.sortedBy { it.loadLabel(pm).toString().lowercase() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        },
        title = { Text("Выберите виджет") },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(providers) { info ->
                    Text(
                        text = info.loadLabel(pm).toString(),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(info) }
                            .padding(vertical = 12.dp)
                    )
                }
            }
        }
    )
}
