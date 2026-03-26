package com.example.timeflow

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

data class UserSettings(
    val isDarkMode: Boolean,
    val bgType: AppBgType,
    val bgUri: String?,
    val maskOpacity: Float,
    val isBlackMask: Boolean,
    val defaultStartHour: Int
)

class SettingsManager(private val context: Context) {
    private val DARK_MODE = booleanPreferencesKey("dark_mode")
    private val BG_TYPE = stringPreferencesKey("bg_type")
    private val BG_URI = stringPreferencesKey("bg_uri")
    private val MASK_OPACITY = floatPreferencesKey("mask_opacity")
    private val IS_BLACK_MASK = booleanPreferencesKey("is_black_mask")
    private val START_HOUR = intPreferencesKey("start_hour")

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { p ->
        UserSettings(
            isDarkMode = p[DARK_MODE] ?: false,
            bgType = try {
                AppBgType.valueOf(p[BG_TYPE] ?: AppBgType.SOLID.name)
            } catch (e: Exception) {
                AppBgType.SOLID
            },
            bgUri = p[BG_URI],
            maskOpacity = p[MASK_OPACITY] ?: 0.3f,
            isBlackMask = p[IS_BLACK_MASK] ?: true,
            defaultStartHour = p[START_HOUR] ?: 6
        )
    }

    suspend fun saveDarkMode(enabled: Boolean) {
        context.dataStore.edit { it[DARK_MODE] = enabled }
    }

    suspend fun saveDefaultStartHour(hour: Int) {
        context.dataStore.edit { it[START_HOUR] = hour }
    }

    suspend fun saveBgSettings(type: AppBgType, uri: Uri?, opacity: Float, isBlack: Boolean) {
        context.dataStore.edit {
            it[BG_TYPE] = type.name
            it[BG_URI] = uri?.toString() ?: ""
            it[MASK_OPACITY] = opacity
            it[IS_BLACK_MASK] = isBlack
        }
    }
}