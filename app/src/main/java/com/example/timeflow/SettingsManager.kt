package com.example.timeflow

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

// 定义扩展属性获取 DataStore 实例
private val Context.dataStore by preferencesDataStore(name = "settings")

private val SHOW_WEEK_NUMBER = booleanPreferencesKey("show_week_number")
private val TERM_START_DATE = longPreferencesKey("term_start_date")

/**
 * 用户设置数据模型
 */
data class UserSettings(
    val isDarkMode: Boolean,
    val bgType: AppBgType,
    val bgUri: String?,
    val maskOpacity: Float,
    val isBlackMask: Boolean,
    val defaultStartHour: Int,
    val showRealTime: Boolean,
    val showWeekNumber: Boolean = true,
    val termStartDate: Long? = null
)

/**
 * 设置管理器：负责 DataStore 的读写逻辑
 */
class SettingsManager(private val context: Context) {

    // --- 定义所有设置项的 Key ---
    private val DARK_MODE = booleanPreferencesKey("dark_mode")
    private val BG_TYPE = stringPreferencesKey("bg_type")
    private val BG_URI = stringPreferencesKey("bg_uri")
    private val MASK_OPACITY = floatPreferencesKey("mask_opacity")
    private val IS_BLACK_MASK = booleanPreferencesKey("is_black_mask")
    private val START_HOUR = intPreferencesKey("start_hour")

    // ✅ 新增 Key
    private val SHOW_REAL_TIME = booleanPreferencesKey("show_real_time")
    private val TERM_START_DATE = longPreferencesKey("term_start_date")

    /**
     * 提供一个 Flow，实时监听设置的变化
     */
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
            defaultStartHour = p[START_HOUR] ?: 6,

            // ✅ 新增字段的读取逻辑（设置默认值）
            showRealTime = p[SHOW_REAL_TIME] ?: false,
            termStartDate = p[TERM_START_DATE], // 可为空，不设默认值
            showWeekNumber = p[SHOW_WEEK_NUMBER] ?: true
        )
    }

    // --- 各种保存方法 ---

    suspend fun saveDarkMode(enabled: Boolean) {
        context.dataStore.edit { it[DARK_MODE] = enabled }
    }

    suspend fun saveDefaultStartHour(hour: Int) {
        context.dataStore.edit { it[START_HOUR] = hour }
    }

    // ✅ 新增：保存实时时间开关
    suspend fun saveShowRealTime(enabled: Boolean) {
        context.dataStore.edit { it[SHOW_REAL_TIME] = enabled }
    }

    // ✅ 新增：保存开学日期（传入 null 则移除该记录）
    suspend fun saveTermStartDate(timestamp: Long?) {
        context.dataStore.edit { preferences ->
            if (timestamp == null) {
                preferences.remove(TERM_START_DATE)
            } else {
                preferences[TERM_START_DATE] = timestamp
            }
        }
    }

    suspend fun saveShowWeekNumber(enabled: Boolean) {
        context.dataStore.edit { it[SHOW_WEEK_NUMBER] = enabled }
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