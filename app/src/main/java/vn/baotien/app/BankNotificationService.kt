package vn.baotien.app

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class BankNotificationService : NotificationListenerService() {
    private var speaker: Speaker? = null

    override fun onCreate() {
        super.onCreate()
        speaker = Speaker(this)
    }

    override fun onDestroy() {
        speaker?.shutdown()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val pkg = sbn.packageName
        if (pkg == packageName) return
        val readAll = Prefs.readAll(this)
        if (!readAll && pkg !in Prefs.enabled(this)) return

        val ex = sbn.notification.extras
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
        val text = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: ex.getCharSequence(Notification.EXTRA_TEXT))?.toString() ?: ""
        val body = "$title $text".trim()
        if (body.isEmpty()) return

        val r = Parser.parse(body) ?: return

        // Chống trùng khi app ngân hàng cập nhật cùng một thông báo
        val key = "$pkg|${r.amount}|${r.type}"
        val now = System.currentTimeMillis()
        if (key == lastKey && now - lastTs < 60_000) return
        lastKey = key; lastTs = now

        val name = try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        } catch (e: Exception) { pkg }
        Db(this).insert(Tx(0, now, name, r.amount, r.type, body))
        Bus.version.intValue++
        if (Prefs.voice(this)) speaker?.say(Parser.speech(this, name, r.type, r.amount))
    }

    companion object {
        private var lastKey = ""
        private var lastTs = 0L
    }
}
