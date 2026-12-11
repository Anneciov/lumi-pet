package dev.anneciov.lumi

import android.content.Intent
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.view.WindowManager
import android.webkit.JavascriptInterface
import androidx.core.app.NotificationManagerCompat
import org.json.JSONArray
import org.json.JSONObject

class Bridge(private val a: MainActivity) {
    @JavascriptInterface
    fun speak(text: String, pitch: Double, rate: Double, voice: String) {
        val t = a.tts ?: return
        if (!a.ttsReady) return
        try {
            if (voice.isNotEmpty()) t.voices?.firstOrNull { it.name == voice }?.let { t.voice = it }
            t.setPitch(pitch.toFloat())
            t.setSpeechRate(rate.toFloat())
            t.speak(text, TextToSpeech.QUEUE_FLUSH, null, "lumi")
        } catch (_: Exception) {}
    }

    @JavascriptInterface
    fun voices(): String {
        val arr = JSONArray()
        try {
            a.tts?.voices
                ?.filter { it.locale.language == "pt" && it.features?.contains("notInstalled") != true }
                ?.sortedByDescending { (if (it.locale.country == "BR") 1000 else 0) + it.quality - (if (it.isNetworkConnectionRequired) 1 else 0) }
                ?.forEach {
                    arr.put(JSONObject().put("name", it.name).put("lang", it.locale.toLanguageTag()).put("net", it.isNetworkConnectionRequired))
                }
        } catch (_: Exception) {}
        return arr.toString()
    }

    @JavascriptInterface
    fun hasNotifAccess(): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(a).contains(a.packageName)

    @JavascriptInterface
    fun openNotifAccess() {
        a.runOnUiThread {
            try { a.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } catch (_: Exception) {}
        }
    }

    @JavascriptInterface
    fun schedule(id: String, at: Double, text: String, rep: String) = Reminders.schedule(a, id, at.toLong(), text, rep)

    @JavascriptInterface
    fun cancel(id: String) = Reminders.cancel(a, id)

    @JavascriptInterface
    fun battery(): Int = a.battery()

    @JavascriptInterface
    fun listen() = a.listen()

    @JavascriptInterface
    fun stopListen() = a.stopListen()

    @JavascriptInterface
    fun stopSpeak() { try { a.tts?.stop() } catch (_: Exception) {} }

    @JavascriptInterface
    fun keepScreenOn(on: Boolean) {
        a.runOnUiThread {
            if (on) a.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else a.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}
