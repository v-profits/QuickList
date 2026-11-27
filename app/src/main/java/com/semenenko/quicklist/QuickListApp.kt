package com.semenenko.quicklist

import android.app.Application
import android.content.Context
import android.media.AudioManager
import androidx.appcompat.app.AppCompatDelegate
import com.semenenko.quicklist.data.Prefs
import com.semenenko.quicklist.reminders.ReminderReceiver

class QuickListApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppCompatDelegate.setDefaultNightMode(Prefs.nightMode(Prefs(this).theme))
        ReminderReceiver.createChannel(this)
        restoreVoiceStreamsAfterUpdate()
    }

    private fun restoreVoiceStreamsAfterUpdate() {
        val prefs = getSharedPreferences("beep_muter", Context.MODE_PRIVATE)
        val saved = prefs.getString("streams", "").orEmpty()
        if (saved.isEmpty()) return
        val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        saved.split(",").mapNotNull { it.toIntOrNull() }.forEach { stream ->
            try {
                audio.adjustStreamVolume(stream, AudioManager.ADJUST_UNMUTE, 0)
            } catch (_: SecurityException) {
            }
        }
        prefs.edit().remove("streams").apply()
    }
}
