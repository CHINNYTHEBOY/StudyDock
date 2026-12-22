package com.studydock.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class AlarmBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val prefs = context.getSharedPreferences("studydock", Context.MODE_PRIVATE)
        try {
            val array = org.json.JSONArray(prefs.getString("alarms", "[]") ?: "[]")
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                scheduleAlarm(context, DockAlarm(item.getInt("id"), item.getInt("hour"), item.getInt("minute"), item.getString("label"), item.optBoolean("daily")))
            }
        } catch (_: Exception) { }
    }
}
