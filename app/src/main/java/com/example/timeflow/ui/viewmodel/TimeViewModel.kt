package com.example.timeflow.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.timeflow.SettingsManager // 确保导入路径正确
import com.example.timeflow.UserSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar

// 注意：这里我们加入了 settingsManager 参数
class TimeViewModel(
    application: Application,
    private val settingsManager: SettingsManager
) : AndroidViewModel(application) {

    // 1. 直接从 SettingsManager 获取设置流，并转为 StateFlow 供 UI 使用
    // 这里的 SharingStarted.WhileSubscribed(5000) 会在界面销毁 5 秒后停止监听，节省电力
    val userSettings: StateFlow<UserSettings?> = settingsManager.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null // 初始可以设为 null，表示正在加载
        )

    // 2. 当前界面选中的日期
    private val _selectedDate = MutableStateFlow(Calendar.getInstance())
    val selectedDate: StateFlow<Calendar> = _selectedDate.asStateFlow()

    // 3. 实时更新的时间戳流（每秒发一次信号）
    val currentTime = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(1000)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = System.currentTimeMillis()
    )

    // --- 业务方法：改用 settingsManager 存储数据 ---

    fun updateSelectedDate(calendar: Calendar) {
        _selectedDate.value = calendar
    }

    fun toggleRealTime(enabled: Boolean) {
        viewModelScope.launch {
            settingsManager.saveShowRealTime(enabled)
        }
    }

    fun setTermStartDate(timestamp: Long?) {
        viewModelScope.launch {
            settingsManager.saveTermStartDate(timestamp)
        }
    }

    fun goToToday() {
        _selectedDate.value = Calendar.getInstance()
    }
}