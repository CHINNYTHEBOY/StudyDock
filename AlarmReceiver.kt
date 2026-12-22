package com.studydock.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "studydock_alarms"
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(channelId, "StudyDock alarms", NotificationManager.IMPORTANCE_HIGH))
        }
        val label = intent.getStringExtra("label") ?: "StudyDock alarm"
        val id = intent.getIntExtra("id", 1)
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(label)
            .setContentText("It's time to study!")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        manager.notify(id, notification)
        if (intent.getBooleanExtra("daily", false)) {
            val prefs = context.getSharedPreferences("studydock", Context.MODE_PRIVATE)
            val raw = prefs.getString("alarms", "[]") ?: "[]"
            try {
                val array = org.json.JSONArray(raw)
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    if (item.optInt("id") == id) {
                        scheduleAlarm(context, DockAlarm(id, item.getInt("hour"), item.getInt("minute"), item.getString("label"), true))
                        break
                    }
                }
            } catch (_: Exception) { }
        }
    }
}
