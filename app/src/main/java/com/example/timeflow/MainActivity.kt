package com.example.timeflow

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.example.timeflow.ui.theme.TimeFlowTheme
import kotlinx.coroutines.launch
import com.example.timeflow.data.AppDatabase
import com.example.timeflow.data.TaskDao
import com.example.timeflow.ui.viewmodel.TimeViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val settingsManager = SettingsManager(this)
        val database = AppDatabase.getDatabase(this)
        val taskDao = database.taskDao()

        setContent {
            // 1. 获取 Context 并初始化 ViewModel
            val context = LocalContext.current

            // 使用工厂模式创建 ViewModel，因为我们需要传入 settingsManager
            val timeViewModel: TimeViewModel = viewModel(
                factory = object : ViewModelProvider.Factory {
                    override fun <T : ViewModel> create(modelClass: Class<T>): T {
                        return TimeViewModel(application, settingsManager) as T
                    }
                }
            )

            // 2. 收集设置流，补全所有缺失的参数默认值
            val userSettings by settingsManager.settingsFlow.collectAsState(
                initial = UserSettings(
                    isDarkMode = false,
                    bgType = AppBgType.SOLID,
                    bgUri = null,
                    maskOpacity = 0.3f,
                    isBlackMask = true,
                    defaultStartHour = 6,
                    showRealTime = false, // ✅ 补齐参数
                    termStartDate = null  // ✅ 补齐参数
                )
            )

            val tasks by taskDao.getAllTasks().collectAsState(initial = emptyList())

            TimeFlowTheme(darkTheme = userSettings.isDarkMode) {
                AppBackgroundWrapper(
                    type = userSettings.bgType,
                    imagePath = userSettings.bgUri,
                    opacity = userSettings.maskOpacity,
                    isBlack = userSettings.isBlackMask
                ) {
                    // 3. 将新的 timeViewModel 传下去
                    AppNavigation(userSettings, settingsManager, tasks, taskDao, timeViewModel)
                }
            }
        }
    }
}

@Composable
fun AppNavigation(
    userSettings: UserSettings,
    settingsManager: SettingsManager,
    tasks: List<Task>,
    taskDao: TaskDao,
    timeViewModel: TimeViewModel // ✅ 确保传入 ViewModel
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()

    NavHost(navController = navController, startDestination = "main") {
        // 1. 主界面
        composable("main") {
            TimeFlowScreen(
                tasks = tasks,
                userSettings = userSettings,
                viewModel = timeViewModel, // ✅ 传入 ViewModel 驱动 Pager 和 Header
                onTaskClick = { task -> navController.navigate("detail/${task.id}") },
                onAddClick = { navController.navigate("add") },
                onSettingsClick = { navController.navigate("settings") }
            )
        }

        // 2. 添加任务界面 (使用 TaskEditScreen，传入 null 表示新建)
// 在 AppNavigation 内部
        composable("add") {
            // 从 ViewModel 获取当前用户正在查看的日期
            val selectedDate by timeViewModel.selectedDate.collectAsState()

            TaskEditScreen(
                task = null,
                // ✅ 传入当前页面对应的日期
                defaultDate = selectedDate,
                onBack = { navController.popBackStack() },
                onSave = { newTask: Task ->
                    scope.launch {
                        val adjustedTasks = TaskManager.adjustFollowingTasks(newTask, tasks + newTask)
                        adjustedTasks.forEach { taskDao.insertTask(it) }
                        navController.popBackStack()
                    }
                }
            )
        }

        // 3. 详情界面
        composable(
            "detail/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType })
        ) { entry ->
            val id = entry.arguments?.getLong("id") ?: 0L
            tasks.find { it.id == id }?.let { task ->
                TaskDetailScreen(
                    task = task,
                    onBack = { navController.popBackStack() },
                    onEdit = { navController.navigate("edit/${task.id}") },
                    onDelete = {
                        scope.launch {
                            taskDao.deleteTask(task)
                            navController.popBackStack()
                        }
                    }
                )
            }
        }

        // 4. 编辑界面 (使用 TaskEditScreen，传入现有 task)
        composable(
            "edit/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType })
        ) { entry ->
            val id = entry.arguments?.getLong("id") ?: 0L
            tasks.find { it.id == id }?.let { task ->
                TaskEditScreen(
                    task = task,
                    onBack = { navController.popBackStack() },
                    onSave = { updated ->
                        scope.launch {
                            val newTaskList = tasks.map { if (it.id == updated.id) updated else it }
                            val adjustedTasks = TaskManager.adjustFollowingTasks(updated, newTaskList)
                            adjustedTasks.forEach { taskDao.insertTask(it) }
                            navController.popBackStack()
                        }
                    }
                )
            }
        }

        // 5. 设置界面
        composable("settings") {
            SettingsScreen(
                settings = userSettings,
                onDarkChange = { scope.launch { settingsManager.saveDarkMode(it) } },
                onStartHourChange = { scope.launch { settingsManager.saveDefaultStartHour(it) } },
                onBgUpdate = { type, uri, op, isB ->
                    scope.launch { settingsManager.saveBgSettings(type, uri, op, isB) }
                },
                onBack = { navController.popBackStack() }
            )
        }
    }
}