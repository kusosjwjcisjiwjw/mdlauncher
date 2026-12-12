@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package ru.example.mdlauncher

import android.app.Activity
import android.app.role.RoleManager
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Режим производительности: если true, анимации отключаются. */
val LocalPerf = compositionLocalOf { false }

/** Чёрные иконки: монохромные и почти чёрные. */
private val BLACK_ICONS = ColorMatrix(
    floatArrayOf(
        0.05f, 0.18f, 0.02f, 0f, 0f,
        0.05f, 0.18f, 0.02f, 0f, 0f,
        0.05f, 0.18f, 0.02f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )
)

@Composable
fun LauncherApp(host: AppWidgetHost, manager: AppWidgetManager) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    val roleManager = remember { context.getSystemService(RoleManager::class.java) }

    val apps by produceState(initialValue = emptyList<AppEntry>()) {
        value = withContext(Dispatchers.IO) { loadApps(context) }
    }
    val notifs by NotifStore.items.collectAsState()

    var pinned by remember { mutableStateOf(prefs.pinned) }
    var darkIcons by remember { mutableStateOf(prefs.darkIcons) }
    var perf by remember { mutableStateOf(prefs.perf) }
    var widgetId by remember { mutableIntStateOf(prefs.widgetId) }
    var pendingWidgetId by remember { mutableIntStateOf(-1) }
    var drawerOpen by remember { mutableStateOf(false) }
    var notifOpen by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var pickerOpen by remember { mutableStateOf(false) }
    // При каждом входе: если лаунчер ещё не главный, спрашиваем
    var askDefault by remember {
        mutableStateOf(roleManager?.isRoleHeld(RoleManager.ROLE_HOME) == false)
    }

    val bindLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && pendingWidgetId != -1) {
            prefs.widgetId = pendingWidgetId
            widgetId = pendingWidgetId
            AppLog.i("виджет добавлен, id=$pendingWidgetId")
        } else if (pendingWidgetId != -1) {
            host.deleteAppWidgetId(pendingWidgetId)
            AppLog.i("добавление виджета отменено")
        }
        pendingWidgetId = -1
    }

    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        val isDefault = roleManager?.isRoleHeld(RoleManager.ROLE_HOME) == true
        AppLog.i("запрос главного экрана: лаунчер главный = $isDefault")
        askDefault = !isDefault
    }

    fun requestDefault() {
        val intent = roleManager?.createRequestRoleIntent(RoleManager.ROLE_HOME)
        if (intent == null) {
            AppLog.e("запрос главного экрана недоступен на этом телефоне")
            Toast.makeText(context, "Выберите лаунчер в настройках телефона", Toast.LENGTH_LONG).show()
            return
        }
        askDefault = false
        roleLauncher.launch(intent)
    }

    fun removeWidget() {
        if (widgetId != -1) host.deleteAppWidgetId(widgetId)
        prefs.widgetId = -1
        widgetId = -1
        AppLog.i("виджет убран")
    }

    fun bindWidget(info: AppWidgetProviderInfo) {
        removeWidget()
        pickerOpen = false
        val id = host.allocateAppWidgetId()
        if (manager.bindAppWidgetIdIfAllowed(id, info.provider)) {
            prefs.widgetId = id
            widgetId = id
            AppLog.i("виджет ${info.provider.className} добавлен")
        } else {
            // системе нужно подтверждение пользователя
            pendingWidgetId = id
            bindLauncher.launch(
                Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                }
            )
        }
    }

    fun togglePin(packageName: String) {
        pinned = if (packageName in pinned) pinned - packageName else pinned + packageName
        prefs.pinned = pinned
        Toast.makeText(
            context,
            if (packageName in pinned) "Закреплено на главном экране" else "Откреплено",
            Toast.LENGTH_SHORT
        ).show()
    }

    fun launch(app: AppEntry) {
        drawerOpen = false
        notifOpen = false
        try {
            context.startActivity(
                Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(app.component)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {
            AppLog.e("не открылось приложение ${app.label}", e)
            Toast.makeText(context, "Не открывается: ${app.label}", Toast.LENGTH_SHORT).show()
        }
    }

    val pinnedApps = pinned.mapNotNull { pkg -> apps.firstOrNull { it.packageName == pkg } }

    BackHandler(enabled = drawerOpen || notifOpen) {
        if (notifOpen) notifOpen = false else drawerOpen = false
    }

    CompositionLocalProvider(LocalPerf provides perf) {
        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .pointerInput(Unit) {
                    // свайп вверх открывает приложения, вниз — уведомления
                    var total = 0f
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f },
                        onDragEnd = {
                            if (total < -120f) drawerOpen = true
                            if (total > 120f) notifOpen = true
                        },
                        onVerticalDrag = { _, amount -> total += amount }
                    )
                }
        ) {
            // ---- главный экран ----
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Clock()

                if (widgetId != -1) {
                    Spacer(Modifier.height(12.dp))
                    key(widgetId) { WidgetSlot(host, manager, widgetId) }
                }

                if (pinnedApps.isEmpty()) {
                    Text(
                        "Проведите вверх, найдите приложение и удерживайте значок, чтобы закрепить его здесь.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 16.dp)
                    )
                }

                LazyVerticalGrid(
                    columns = GridCells.Adaptive(84.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(12.dp)
                ) {
                    items(pinnedApps, key = { it.packageName }) { app ->
                        AppTile(
                            app = app,
                            darkIcons = darkIcons,
                            pinned = true,
                            onClick = { launch(app) },
                            onLongClick = { togglePin(app.packageName) }
                        )
                    }
                }

                TaskBar(
                    notifCount = notifs.size,
                    onApps = { drawerOpen = true },
                    onNotifs = { notifOpen = true },
                    onSettings = { settingsOpen = true }
                )
            }

            // ---- панель приложений: выезжает снизу ----
            AnimatedVisibility(
                visible = drawerOpen,
                modifier = Modifier.fillMaxSize(),
                enter = if (perf) EnterTransition.None else
                    slideInVertically(
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                    ) { it / 4 } + fadeIn(),
                exit = if (perf) ExitTransition.None else slideOutVertically { it / 4 } + fadeOut()
            ) {
                AppDrawer(
                    apps = apps,
                    pinned = pinned,
                    darkIcons = darkIcons,
                    onLaunch = { launch(it) },
                    onTogglePin = { togglePin(it) }
                )
            }

            // ---- панель уведомлений: выезжает сверху ----
            AnimatedVisibility(
                visible = notifOpen,
                modifier = Modifier.fillMaxSize(),
                enter = if (perf) EnterTransition.None else slideInVertically { -it / 3 } + fadeIn(),
                exit = if (perf) ExitTransition.None else slideOutVertically { -it / 3 } + fadeOut()
            ) {
                NotifPanel(list = notifs, onClose = { notifOpen = false })
            }
        }
    }

    if (settingsOpen) {
        SettingsSheet(
            darkIcons = darkIcons,
            perf = perf,
            hasWidget = widgetId != -1,
            onDarkIcons = {
                darkIcons = it
                prefs.darkIcons = it
                AppLog.i("чёрные иконки: $it")
            },
            onPerf = {
                perf = it
                prefs.perf = it
                AppLog.i("режим производительности: $it")
            },
            onPickWidget = {
                settingsOpen = false
                pickerOpen = true
            },
            onRemoveWidget = { removeWidget() },
            onMakeDefault = {
                settingsOpen = false
                requestDefault()
            },
            onDismiss = { settingsOpen = false }
        )
    }

    if (pickerOpen) {
        WidgetPicker(
            manager = manager,
            onPick = { bindWidget(it) },
            onDismiss = { pickerOpen = false }
        )
    }

    if (askDefault) {
        AlertDialog(
            onDismissRequest = { askDefault = false },
            title = { Text("Сделать MD Launcher главным?") },
            text = {
                Text(
                    "Тогда кнопка «Домой» будет открывать этот лаунчер. " +
                        "Система покажет окно выбора: выберите MD Launcher."
                )
            },
            confirmButton = {
                TextButton(onClick = { requestDefault() }) { Text("Сделать главным") }
            },
            dismissButton = {
                TextButton(onClick = { askDefault = false }) { Text("Позже") }
            }
        )
    }
}

@Composable
private fun Clock() {
    val perf = LocalPerf.current
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(perf) {
        while (true) {
            now = Date()
            delay(if (perf) 60_000L else 30_000L)
        }
    }
    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
    val date = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(now)
        .replaceFirstChar { it.uppercase() }

    Column(Modifier.padding(start = 28.dp, end = 28.dp, top = 24.dp)) {
        Text(
            time,
            style = MaterialTheme.typography.displayLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            date,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Панель задач внизу: приложения, уведомления и настройки. */
@Composable
private fun TaskBar(
    notifCount: Int,
    onApps: () -> Unit,
    onNotifs: () -> Unit,
    onSettings: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 3.dp
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalIconButton(onClick = onApps) {
                Icon(Icons.Default.Apps, contentDescription = "Все приложения")
            }
            BadgedBox(
                badge = {
                    if (notifCount > 0) {
                        Badge { Text(notifCount.toString()) }
                    }
                }
            ) {
                FilledTonalIconButton(onClick = onNotifs) {
                    Icon(Icons.Default.Notifications, contentDescription = "Уведомления")
                }
            }
            FilledTonalIconButton(onClick = onSettings) {
                Icon(Icons.Default.Settings, contentDescription = "Настройки")
            }
        }
    }
}

@Composable
private fun AppDrawer(
    apps: List<AppEntry>,
    pinned: List<String>,
    darkIcons: Boolean,
    onLaunch: (AppEntry) -> Unit,
    onTogglePin: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val shown = remember(apps, query) {
        apps.filter { it.label.contains(query, ignoreCase = true) }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Поиск приложений") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(28.dp)
        )
        Spacer(Modifier.height(8.dp))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(84.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(shown, key = { it.packageName }) { app ->
                AppTile(
                    app = app,
                    darkIcons = darkIcons,
                    pinned = app.packageName in pinned,
                    onClick = { onLaunch(app) },
                    onLongClick = { onTogglePin(app.packageName) }
                )
            }
        }
    }
}

/** Плитка приложения. При нажатии уменьшается с пружинкой; в режиме производительности без анимации. */
@Composable
private fun AppTile(
    app: AppEntry,
    darkIcons: Boolean,
    pinned: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val perf = LocalPerf.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !perf) 0.86f else 1f,
        animationSpec = if (perf) {
            snap<Float>()
        } else {
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
        },
        label = "tileScale"
    )

    Column(
        modifier = Modifier
            .scale(scale)
            .combinedClickable(
                interactionSource = source,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AppIcon(app = app, darkIcons = darkIcons, size = 56.dp)
        Spacer(Modifier.height(6.dp))
        Text(
            text = app.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelMedium,
            color = if (pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(76.dp)
        )
    }
}

@Composable
private fun AppIcon(app: AppEntry, darkIcons: Boolean, size: Dp) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, app.packageName) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.packageManager
                    .getApplicationIcon(app.packageName)
                    .toBitmap(128, 128)
                    .asImageBitmap()
            }.getOrNull()
        }
    }

    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(percent = 30))
            .then(if (darkIcons) Modifier.background(Color.White) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        bitmap?.let { bmp ->
            Image(
                bitmap = bmp,
                contentDescription = app.label,
                modifier = Modifier.size(size * 0.8f),
                colorFilter = if (darkIcons) ColorFilter.colorMatrix(BLACK_ICONS) else null
            )
        }
    }
}
