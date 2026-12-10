package dev.anneciov.lumi

import android.app.Notification
import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.Base64
import java.io.ByteArrayOutputStream
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import org.json.JSONObject

class NotifService : NotificationListenerService() {
    companion object {
        private val pending = mutableListOf<JSONObject>()
        private val last = HashMap<String, String>()
        private val icons = HashMap<String, String>()

        fun queue(o: JSONObject) = synchronized(pending) {
            pending.add(o)
            while (pending.size > 30) pending.removeAt(0)
        }

        fun takePending(): List<JSONObject> = synchronized(pending) {
            val l = pending.toList()
            pending.clear()
            l
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName || sbn.packageName == "android" || sbn.packageName == "com.android.systemui") return
        val n = sbn.notification
        if (sbn.isOngoing || (n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        if (n.category == Notification.CATEGORY_TRANSPORT || n.category == Notification.CATEGORY_PROGRESS || n.category == Notification.CATEGORY_SERVICE) return
        val ex = n.extras
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim() ?: ""
        val text = (ex.getCharSequence(Notification.EXTRA_TEXT) ?: ex.getCharSequence(Notification.EXTRA_BIG_TEXT))?.toString()?.trim() ?: ""
        if (title.isEmpty() && text.isEmpty()) return
        val sig = "$title|$text"
        synchronized(last) {
            if (last[sbn.key] == sig) return
            if (last.size > 300) last.clear()
            last[sbn.key] = sig
        }
        val app = try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(sbn.packageName, 0)).toString()
        } catch (_: Exception) { sbn.packageName.substringAfterLast('.') }
        val o = JSONObject()
            .put("pkg", sbn.packageName)
            .put("app", app)
            .put("title", title.take(120))
            .put("text", text.take(400))
            .put("at", sbn.postTime)
            .put("icon", iconFor(sbn.packageName))
        val a = MainActivity.instance
        if (a != null) a.deliver(o) else queue(o)
    }

    private fun iconFor(pkg: String): String = synchronized(icons) {
        icons.getOrPut(pkg) {
            try {
                val d = packageManager.getApplicationIcon(pkg)
                val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
                d.setBounds(0, 0, 96, 96)
                d.draw(Canvas(b))
                val os = ByteArrayOutputStream()
                b.compress(Bitmap.CompressFormat.PNG, 100, os)
                "data:image/png;base64," + Base64.encodeToString(os.toByteArray(), Base64.NO_WRAP)
            } catch (_: Exception) { "" }
        }
    }
}
