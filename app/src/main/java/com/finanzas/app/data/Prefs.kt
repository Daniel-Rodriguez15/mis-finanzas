package com.finanzas.app.data

import android.content.Context
import com.finanzas.app.notif.KnownApps

/** Qué apps se monitorean. Se guarda en SharedPreferences. */
object Prefs {
    private const val FILE = "prefs"
    private const val KEY_MONITORED = "monitored_packages"
    private const val KEY_NOTIFY = "notify_on_register"
    private const val KEY_THEME = "theme_mode"

    /** "system" (como el celular), "light" o "dark". */
    fun themeMode(context: Context): String =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY_THEME, "system") ?: "system"

    fun setThemeMode(context: Context, mode: String) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY_THEME, mode).apply()
    }

    fun notifyOnRegister(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY_NOTIFY, true)

    fun setNotifyOnRegister(context: Context, on: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY_NOTIFY, on).apply()
    }

    fun getMonitored(context: Context): Set<String> =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getStringSet(KEY_MONITORED, null)?.toSet() ?: KnownApps.defaults

    fun isMonitored(context: Context, pkg: String) = pkg in getMonitored(context)

    fun setMonitored(context: Context, pkg: String, monitored: Boolean) {
        val current = getMonitored(context).toMutableSet()
        if (monitored) current.add(pkg) else current.remove(pkg)
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit().putStringSet(KEY_MONITORED, current).apply()
    }
}
