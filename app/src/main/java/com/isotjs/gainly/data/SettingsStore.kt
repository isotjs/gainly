package com.isotjs.gainly.data

import android.content.Context

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val disclaimerAccepted: Boolean = false,
    val autoApply: Boolean = false,
    val applyWithoutNotification: Boolean = false,
    val confirmMaximum: Boolean = true,
)

class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    fun load(): AppSettings = AppSettings(
        themeMode = ThemeMode.entries.firstOrNull { it.name == prefs.getString(KEY_THEME, null) }
            ?: ThemeMode.SYSTEM,
        dynamicColor = prefs.getBoolean(KEY_DYNAMIC_COLOR, true),
        disclaimerAccepted = prefs.getBoolean(KEY_DISCLAIMER_ACCEPTED, false),
        autoApply = prefs.getBoolean(KEY_AUTO_APPLY, false),
        applyWithoutNotification = prefs.getBoolean(KEY_APPLY_WITHOUT_NOTIFICATION, false),
        confirmMaximum = prefs.getBoolean(KEY_CONFIRM_MAXIMUM, true),
    )

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
    }

    fun setDynamicColor(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DYNAMIC_COLOR, enabled).apply()
    }

    fun setDisclaimerAccepted() {
        prefs.edit().putBoolean(KEY_DISCLAIMER_ACCEPTED, true).apply()
    }

    fun setAutoApply(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_APPLY, enabled).apply()
    }

    fun setApplyWithoutNotification(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_APPLY_WITHOUT_NOTIFICATION, enabled).apply()
    }

    fun setConfirmMaximum(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CONFIRM_MAXIMUM, enabled).apply()
    }

    fun lastAppliedRaw(deviceKey: String): Int? {
        val key = lastAppliedKey(deviceKey)
        return if (prefs.contains(key)) prefs.getInt(key, 0) else null
    }

    fun setLastAppliedRaw(deviceKey: String, raw: Int) {
        prefs.edit().putInt(lastAppliedKey(deviceKey), raw.coerceIn(Short.MIN_VALUE.toInt(), 0)).apply()
    }

    private fun lastAppliedKey(deviceKey: String) = "$KEY_LAST_APPLIED_RAW:$deviceKey"

    fun autoApplyKey(): String? = prefs.getString(KEY_AUTO_APPLY_KEY, null)

    fun autoApplyStamp(): Long = prefs.getLong(KEY_AUTO_APPLY_AT, 0L)

    fun setAutoApplyStamp(deviceKey: String) {
        prefs.edit()
            .putString(KEY_AUTO_APPLY_KEY, deviceKey)
            .putLong(KEY_AUTO_APPLY_AT, System.currentTimeMillis())
            .apply()
    }

    private companion object {
        const val FILE_NAME = "gainly_settings"
        const val KEY_THEME = "theme_mode"
        const val KEY_DYNAMIC_COLOR = "dynamic_color"
        const val KEY_DISCLAIMER_ACCEPTED = "disclaimer_accepted"
        const val KEY_AUTO_APPLY = "auto_apply"
        const val KEY_APPLY_WITHOUT_NOTIFICATION = "apply_without_notification"
        const val KEY_CONFIRM_MAXIMUM = "confirm_maximum"
        const val KEY_LAST_APPLIED_RAW = "last_applied_raw"
        const val KEY_AUTO_APPLY_KEY = "auto_apply_device"
        const val KEY_AUTO_APPLY_AT = "auto_apply_at"
    }
}
