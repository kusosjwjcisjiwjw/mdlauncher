package ru.example.mdlauncher

import android.app.Notification
import android.app.PendingIntent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow

data class NotifItem(
    val key: String,
    val app: String,
    val title: String,
    val text: String,
    val time: Long,
    val open: PendingIntent?,
    val clearable: Boolean
)

/** Текущие уведомления, которые видит панель лаунчера. */
object NotifStore {
    val items = MutableStateFlow<List<NotifItem>>(emptyList())

    @Volatile
    var service: NotifListener? = null
}

/**
 * Читает уведомления, чтобы показать их в панели лаунчера.
 * Работает только после того, как пользователь разрешит доступ в настройках.
 */
class NotifListener : NotificationListenerService() {

    override fun onListenerConnected() {
        NotifStore.service = this
        AppLog.i("доступ к уведомлениям включён")
        refresh()
    }

    override fun onListenerDisconnected() {
        NotifStore.service = null
        AppLog.i("доступ к уведомлениям отключён")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refresh()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refresh()
    }

    private fun refresh() {
        val list = try {
            activeNotifications?.toList().orEmpty()
        } catch (e: Exception) {
            AppLog.e("не удалось прочитать уведомления", e)
            emptyList()
        }
        NotifStore.items.value = list
            .map { toItem(it) }
            .sortedByDescending { it.time }
    }

    private fun toItem(sbn: StatusBarNotification): NotifItem {
        val n = sbn.notification
        val extras = n.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val app = try {
            val info = packageManager.getApplicationInfo(sbn.packageName, 0)
            packageManager.getApplicationLabel(info).toString()
        } catch (e: Exception) {
            sbn.packageName
        }
        return NotifItem(sbn.key, app, title, text, sbn.postTime, n.contentIntent, sbn.isClearable)
    }
}

/** Убирает уведомление из системы и из панели. */
fun dismissNotif(item: NotifItem) {
    try {
        NotifStore.service?.cancelNotification(item.key)
    } catch (e: Exception) {
        AppLog.e("не удалось убрать уведомление ${item.app}", e)
    }
    NotifStore.items.value = NotifStore.items.value.filterNot { it.key == item.key }
}
