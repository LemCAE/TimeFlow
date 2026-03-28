package com.example.timeflow.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.timeflow.SettingsManager
import com.example.timeflow.UserSettings
import com.example.timeflow.Task
import com.example.timeflow.data.AppDatabase
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar

class TimeViewModel(
    application: Application,
    private val settingsManager: SettingsManager
) : AndroidViewModel(application) {

    // ✅ 获取 Dao 实例
    private val taskDao = AppDatabase.getDatabase(application).taskDao()

    // ✅ 提供所有的 Task 供 UI 监听
    val allTasks: Flow<List<Task>> = taskDao.getAllTasks()

    val userSettings: StateFlow<UserSettings?> = settingsManager.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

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

    private val _selectedDate = MutableStateFlow(Calendar.getInstance())
    val selectedDate: StateFlow<Calendar> = _selectedDate.asStateFlow()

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

    // --- ✅ 补齐丢失的任务操作方法 ---

    fun addTask(task: Task) {
        viewModelScope.launch {
            taskDao.insertTask(task)
        }
    }

    fun saveCourseTask(baseTask: Task, startWeek: Int, endWeek: Int, repeatType: Int) {
        viewModelScope.launch {
            val settings = userSettings.value
            val termStart = settings?.termStartDate ?: System.currentTimeMillis()

            val groupId = java.util.UUID.randomUUID().toString()
            val tasksToInsert = mutableListOf<Task>()

            for (week in startWeek..endWeek) {
                if (repeatType == 2 && week % 2 == 0) continue
                if (repeatType == 3 && week % 2 != 0) continue

                val weekOffsetMillis = (week - 1) * 7L * 24 * 60 * 60 * 1000

                tasksToInsert.add(baseTask.copy(
                    id = 0,
                    startTime = baseTask.startTime + weekOffsetMillis,
                    repeatGroupId = groupId,
                    repeatType = repeatType
                ))
            }
            taskDao.insertTasks(tasksToInsert)
        }
    }

    fun updateTask(task: Task) {
        viewModelScope.launch { taskDao.updateTask(task) }
    }

    fun deleteTask(task: Task) {
        viewModelScope.launch {
            // 假设你在构造函数里已经拿到了 taskDao 或者是通过数据库实例获取
            // 如果你的 ViewModel 还没有 taskDao，参考下方的构造说明
            taskDao.deleteTask(task)
        }
    }
}