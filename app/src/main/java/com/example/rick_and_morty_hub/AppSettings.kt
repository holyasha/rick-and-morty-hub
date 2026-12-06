package com.example.rick_and_morty_hub

import android.content.Context

object AppSettings {

    private const val PREFS_NAME = "rick_and_morty_settings"

    private const val KEY_DARK_THEME = "dark_theme"
    private const val KEY_FONT_SCALE = "font_scale"
    private const val KEY_LANGUAGE = "language"

    private fun preferences(context: Context) =
        context.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        )

    fun isDarkTheme(context: Context): Boolean {
        return preferences(context)
            .getBoolean(KEY_DARK_THEME, true)
    }

    fun setDarkTheme(
        context: Context,
        enabled: Boolean
    ) {
        preferences(context)
            .edit()
            .putBoolean(KEY_DARK_THEME, enabled)
            .apply()
    }

    fun getFontScale(context: Context): Float {
        return preferences(context)
            .getFloat(KEY_FONT_SCALE, 1.0f)
    }

    fun setFontScale(
        context: Context,
        scale: Float
    ) {
        preferences(context)
            .edit()
            .putFloat(KEY_FONT_SCALE, scale)
            .apply()
    }

    fun getLanguage(context: Context): String {
        return preferences(context)
            .getString(KEY_LANGUAGE, "Русский")
            ?: "Русский"
    }

    fun setLanguage(
        context: Context,
        language: String
    ) {
        preferences(context)
            .edit()
            .putString(KEY_LANGUAGE, language)
            .apply()
    }


    /** Удаляет устаревшие дубликаты настройки уведомлений из SharedPreferences.
     * Актуальное значение хранится только в UserPreferencesStore (DataStore).
     */
    fun removeLegacyNotificationPreference(context: Context) {
        preferences(context).edit()
            .remove("notifications")
            .remove("notifications_enabled")
            .apply()
    }

}