package com.example.timeflow.data

import androidx.room.*
import com.example.timeflow.Task
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    // 获取所有任务，按开始时间升序排列
    @Query("SELECT * FROM task_table ORDER BY startTime ASC")
    fun getAllTasks(): Flow<List<Task>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: Task)

    @Update
    suspend fun updateTask(task: Task)

    @Delete
    suspend fun deleteTask(task: Task)
}