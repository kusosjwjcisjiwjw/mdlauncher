package ru.example.mdlauncher

import android.content.ComponentName
import android.content.Context
import android.content.Intent

data class AppEntry(
    val label: String,
    val packageName: String,
    val component: ComponentName
)

/** Все приложения с значком запуска, кроме самого лаунчера, по алфавиту. */
fun loadApps(context: Context): List<AppEntry> {
    val pm = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(intent, 0)
        .map { ri ->
            val ai = ri.activityInfo
            AppEntry(ri.loadLabel(pm).toString(), ai.packageName, ComponentName(ai.packageName, ai.name))
        }
        .filter { it.packageName != context.packageName }
        .distinctBy { it.packageName }
        .sortedBy { it.label.lowercase() }
}

/** Настройки лаунчера. Хранятся на телефоне. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("launcher", Context.MODE_PRIVATE)

    var darkIcons: Boolean
        get() = sp.getBoolean("dark_icons", false)
        set(value) {
            sp.edit().putBoolean("dark_icons", value).apply()
        }

    var perf: Boolean
        get() = sp.getBoolean("perf", false)
        set(value) {
            sp.edit().putBoolean("perf", value).apply()
        }

    var widgetId: Int
        get() = sp.getInt("widget_id", -1)
        set(value) {
            sp.edit().putInt("widget_id", value).apply()
        }

    /** Закреплённые приложения (пакеты) в порядке показа на главном экране. */
    var pinned: List<String>
        get() = (sp.getString("pinned", "") ?: "").split(",").filter { it.isNotBlank() }
        set(value) {
            sp.edit().putString("pinned", value.joinToString(",")).apply()
        }
}
