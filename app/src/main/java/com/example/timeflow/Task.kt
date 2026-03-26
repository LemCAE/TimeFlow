package com.example.timeflow

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.room.Entity
import androidx.room.PrimaryKey

// 1. 背景类型枚举
enum class AppBgType { SOLID, GRADIENT, IMAGE }

// 2. 莫兰迪配色
val MorandiPalette = listOf(
    Color(0xFFE57373), Color(0xFFF06292), Color(0xFFBA68C8), Color(0xFF9575CD),
    Color(0xFF7986CB), Color(0xFF64B5F6), Color(0xFF4FC3F7), Color(0xFF4DD0E1),
    Color(0xFF4DB6AC), Color(0xFF81C784), Color(0xFFAED581), Color(0xFFFFD54F),
    Color(0xFFFFB74D), Color(0xFFFF8A65), Color(0xFFA1887F), Color(0xFF90A4AE)
)

// 3. 数据库实体
// 注意：tableName 修改为 "task_table" 以匹配你之前的设计
@Entity(tableName = "task_table")
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String,
    val color: Int, // 👈 数据库存 Int 类型
    val durationMinutes: Int,
    val startTime: Long,
    val isFixed: Boolean
) {
    // 辅助属性：将 Int 颜色转回 Compose 的 Color 对象
    val taskColor: androidx.compose.ui.graphics.Color
        get() = androidx.compose.ui.graphics.Color(color)


    // 自动计算结束时间（含5分钟缓冲）
    val endTimeWithBuffer: Long
        get() = startTime + (durationMinutes + 5) * 60000L

    val endTime: Long
        get() = startTime + durationMinutes * 60000L
}

// 4. 任务调整逻辑（保持不变）
object TaskManager {
    fun adjustFollowingTasks(changedTask: Task, allTasks: List<Task>): List<Task> {
        val sorted = allTasks.sortedBy { it.startTime }.toMutableList()
        val index = sorted.indexOfFirst { it.id == changedTask.id }
        if (index == -1) return allTasks

        var currentEndTime = changedTask.endTimeWithBuffer
        for (i in index + 1 until sorted.size) {
            val current = sorted[i]
            // 如果后续任务不是固定任务且时间冲突，则自动顺延
            if (!current.isFixed && current.startTime < currentEndTime) {
                sorted[i] = current.copy(startTime = currentEndTime)
                currentEndTime = sorted[i].endTimeWithBuffer
            } else {
                break
            }
        }
        return sorted
    }
}