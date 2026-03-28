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
    fun addTask(task: Task) {
        viewModelScope.launch {
            // 1. 冲突检查
            if (isFixedConflict(task)) {
                // 这里可以添加一个错误提示通道
                return@launch
            }
            // 2. 插入
            taskDao.insertTask(task)
            // 3. ✅ 触发自动顺延
            autoPushForward(task.startTime)
        }
    }

    // 自动顺延算法：保证动态任务不被挡住
    private suspend fun autoPushForward(startTime: Long) {
        val cal = Calendar.getInstance().apply { timeInMillis = startTime }
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0)
        val startOfDay = cal.timeInMillis
        cal.add(Calendar.DAY_OF_YEAR, 1)
        val endOfDay = cal.timeInMillis

        // 获取当天任务并排序
        val tasks = taskDao.getAllTasks().first()
            .filter { it.startTime in startOfDay until endOfDay }
            .sortedBy { it.startTime }

        var lastEnd = 0L
        tasks.forEach { t ->
            if (t.isFixed) {
                lastEnd = t.startTime + (t.durationMinutes * 60000L)
            } else {
                // 如果动态任务的开始时间早于上一个任务的结束时间，则推后
                if (t.startTime < lastEnd) {
                    val newStart = lastEnd
                    taskDao.updateTask(t.copy(startTime = newStart))
                    lastEnd = newStart + (t.durationMinutes * 60000L)
                } else {
                    lastEnd = t.startTime + (t.durationMinutes * 60000L)
                }
            }
        }
    }

    // 冲突检查：检查是否撞到了固定任务
    private suspend fun isFixedConflict(newTask: Task): Boolean {
        val tasks = taskDao.getAllTasks().first()
        val newEnd = newTask.startTime + (newTask.durationMinutes * 60000L)
        return tasks.any { it.isFixed && it.id != newTask.id &&
                maxOf(it.startTime, newTask.startTime) < minOf(it.startTime + (it.durationMinutes * 60000L), newEnd)
        }
    }

    fun updateTask(task: Task) {
        viewModelScope.launch {
            taskDao.updateTask(task)
            // ✅ 修改后立即触发
            rescheduleDayTasks(task.startTime)
        }
    }

    private fun rescheduleDayTasks(dateMillis: Long) {
        viewModelScope.launch {
            // 1. 获取当天的凌晨和深夜时间戳
            val cal = Calendar.getInstance().apply { timeInMillis = dateMillis }
            cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0)
            val startOfDay = cal.timeInMillis
            cal.add(Calendar.DAY_OF_YEAR, 1)
            val endOfDay = cal.timeInMillis

            // 2. 这里的逻辑需要从数据库拿当天所有任务并重新排序
            // 注意：你需要确保 Dao 有这个 getTasksByRange 的同步方法或 Flow
            taskDao.getAllTasks().first().filter { it.startTime in startOfDay until endOfDay }
                .sortedBy { it.startTime }
                .let { dayTasks ->
                    var lastEndTime = 0L
                    dayTasks.forEach { t ->
                        if (t.isFixed) {
                            lastEndTime = t.startTime + (t.durationMinutes * 60000L)
                        } else {
                            // 如果当前非固定任务的开始时间早于上一个任务的结束时间，则顺延
                            if (t.startTime < lastEndTime) {
                                val newStart = lastEndTime
                                taskDao.updateTask(t.copy(startTime = newStart))
                                lastEndTime = newStart + (t.durationMinutes * 60000L)
                            } else {
                                lastEndTime = t.startTime + (t.durationMinutes * 60000L)
                            }
                        }
                    }
                }
        }
    }

    fun deleteTask(task: Task) {
        viewModelScope.launch {
            // 假设你在构造函数里已经拿到了 taskDao 或者是通过数据库实例获取
            // 如果你的 ViewModel 还没有 taskDao，参考下方的构造说明
            taskDao.deleteTask(task)
        }
    }

    suspend fun checkFixedConflict(newTask: Task): Boolean {
        // 1. 获取当天的所有任务（包含固定和非固定）
        val cal = Calendar.getInstance().apply { timeInMillis = newTask.startTime }
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0)
        val startOfDay = cal.timeInMillis
        cal.add(Calendar.DAY_OF_YEAR, 1)
        val endOfDay = cal.timeInMillis

        val dayTasks = taskDao.getAllTasks().first().filter {
            it.startTime in startOfDay until endOfDay && it.id != newTask.id
        }

        val newTaskEnd = newTask.startTime + (newTask.durationMinutes * 60000L)

        // 2. 检查逻辑：新任务的时间段是否与任何一个【固定任务】有重叠
        return dayTasks.any { existing ->
            existing.isFixed &&
                    maxOf(existing.startTime, newTask.startTime) < minOf(existing.startTime + (existing.durationMinutes * 60000L), newTaskEnd)
        }
    }
}