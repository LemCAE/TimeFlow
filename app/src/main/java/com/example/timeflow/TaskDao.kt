package com.example.timeflow.data

import androidx.room.*
import com.example.timeflow.Task
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM task_table ORDER BY startTime ASC")
    fun getAllTasks(): Flow<List<Task>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: Task)

    // ✅ 新增：批量插入（用于生成课程表）
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<Task>)

    @Update
    suspend fun updateTask(task: Task)

    @Delete
    suspend fun deleteTask(task: Task)

    // ✅ 新增：批量删除同一组课程
    @Query("DELETE FROM task_table WHERE repeatGroupId = :groupId")
    suspend fun deleteRepeatGroup(groupId: String)


}