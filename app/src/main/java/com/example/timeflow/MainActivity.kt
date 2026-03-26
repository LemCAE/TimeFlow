package com.example.timeflow

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.example.timeflow.ui.theme.TimeFlowTheme
import kotlinx.coroutines.launch
import java.util.Calendar
import com.example.timeflow.Task
import com.example.timeflow.data.TaskDao
import com.example.timeflow.data.AppDatabase

class MainActivity : ComponentActivity() {
    // MainActivity.kt
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val settingsManager = SettingsManager(this)

        // 1. 初始化数据库和 DAO
        val database = AppDatabase.getDatabase(this)
        val taskDao = database.taskDao()

        setContent {
            val userSettings by settingsManager.settingsFlow.collectAsState(
                initial = UserSettings(false, AppBgType.SOLID, null, 0.3f, true, 6)
            )

            // 2. 将数据库中的任务流转化为 State
            // 这里我们使用 collectAsState，当数据库变化时，UI 会自动刷新
            val tasks by taskDao.getAllTasks().collectAsState(initial = emptyList())

            TimeFlowTheme(darkTheme = userSettings.isDarkMode) {
                AppBackgroundWrapper(
                    type = userSettings.bgType,
                    imagePath = userSettings.bgUri,
                    opacity = userSettings.maskOpacity,
                    isBlack = userSettings.isBlackMask
                ) {
                    // 3. 将 taskDao 传给导航，方便后续增删改查
                    AppNavigation(userSettings, settingsManager, tasks, taskDao)
                }
            }
        }
    }
}

@Composable
fun AppNavigation(
    userSettings: UserSettings,
    settingsManager: SettingsManager,
    tasks: List<Task>, // 现在的 tasks 来自数据库
    taskDao: TaskDao   // 新增参数
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()

    NavHost(navController = navController, startDestination = "main") {
        composable("main") {
            TimeFlowScreen(
                tasks, userSettings,
                onTaskClick = { navController.navigate("detail/${it.id}") },
                onAddClick = { navController.navigate("add") },
                onSettingsClick = { navController.navigate("settings") }
            )
        }

        composable("add") {
            TaskEditScreen(
                task = null,
                onBack = { navController.popBackStack() },
                onSave = { newTask ->
                    scope.launch {
                        // 自动调整后续任务并存入数据库
                        val adjustedTasks = TaskManager.adjustFollowingTasks(newTask, tasks + newTask)
                        adjustedTasks.forEach { taskDao.insertTask(it) }
                        navController.popBackStack()
                    }
                }
            )
        }

        composable("detail/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
            val id = entry.arguments?.getLong("id") ?: 0L
            tasks.find { it.id == id }?.let { task ->
                TaskDetailScreen(
                    task,
                    onBack = { navController.popBackStack() },
                    onEdit = { navController.navigate("edit/${task.id}") },
                    onDelete = {
                        scope.launch {
                            taskDao.deleteTask(task) // 从数据库删除
                            navController.popBackStack()
                        }
                    }
                )
            }
        }

        composable("edit/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
            val id = entry.arguments?.getLong("id") ?: 0L
            tasks.find { it.id == id }?.let { task ->
                TaskEditScreen(
                    task,
                    onBack = { navController.popBackStack() },
                    onSave = { updated ->
                        scope.launch {
                            // 更新并重新调整逻辑
                            val newTaskList = tasks.map { if (it.id == updated.id) updated else it }
                            val adjustedTasks = TaskManager.adjustFollowingTasks(updated, newTaskList)
                            adjustedTasks.forEach { taskDao.insertTask(it) }
                            navController.popBackStack()
                        }
                    }
                )
            }
        }

        composable("settings") {
            val context = LocalContext.current // 👈 添加这一行获取 Context
            SettingsScreen(
                settings = userSettings,
                onDarkChange = { scope.launch { settingsManager.saveDarkMode(it) } },
                onStartHourChange = { scope.launch { settingsManager.saveDefaultStartHour(it) } },
                onBgUpdate = { type, uri, op, isB ->
                    scope.launch {
                        uri?.let {
                            try {
                                // ✅ 修改这里：使用 context.contentResolver
                                context.contentResolver.takePersistableUriPermission(
                                    it,
                                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                                )
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }
                        settingsManager.saveBgSettings(type, uri, op, isB)
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }
    }
}