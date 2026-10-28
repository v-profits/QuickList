package com.semenenko.quicklist

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.semenenko.quicklist.data.Prefs
import com.semenenko.quicklist.reminders.ReminderReceiver
import com.semenenko.quicklist.ui.BeepMuter

class QuickListApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppCompatDelegate.setDefaultNightMode(Prefs.nightMode(Prefs(this).theme))
        ReminderReceiver.createChannel(this)
        BeepMuter.restore(this)
    }
}
