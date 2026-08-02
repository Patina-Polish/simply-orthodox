package com.lilott8apps.simpleorthodoxy.data

import android.content.Context

/**
 * App-wide settings for the prayer hours: the user-chosen time for each [Hour]
 * and whether to be notified at those times. Mirrors [NotificationPreferences].
 */
object HoursPreferences {

    private const val PREFS_NAME = "com.lilott8apps.simpleorthodoxy.Hours"
    private const val KEY_NOTIFY = "notify"

    fun isNotifyEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_NOTIFY, false)

    fun setNotifyEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_NOTIFY, enabled).apply()
    }

    fun hour(context: Context, hour: Hour): Int =
        prefs(context).getInt(hourKey(hour), hour.defaultHour)

    fun minute(context: Context, hour: Hour): Int =
        prefs(context).getInt(minuteKey(hour), hour.defaultMinute)

    fun setTime(context: Context, hour: Hour, hourOfDay: Int, minute: Int) {
        prefs(context).edit()
            .putInt(hourKey(hour), hourOfDay)
            .putInt(minuteKey(hour), minute)
            .apply()
    }

    private fun hourKey(hour: Hour) = "hour_${hour.name}"
    private fun minuteKey(hour: Hour) = "minute_${hour.name}"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
