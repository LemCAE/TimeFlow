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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
// 如果你用的是 Coil 官方库：
import coil.compose.AsyncImage
import android.net.Uri  // ✅ 必须添加这一行
import android.content.Intent // 用于后续修复权限问题'
import com.example.timeflow.TaskEditScreen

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
    timeViewModel: TimeViewModel
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()

    // 外层包裹全局背景
    Box(modifier = Modifier.fillMaxSize()) {

        // --- 1. 背景层 ---
        when (userSettings.bgType) {
            AppBgType.IMAGE -> {
                if (!userSettings.bgUri.isNullOrEmpty()) {
                    AsyncImage(
                        model = Uri.parse(userSettings.bgUri), // ✅ 确保重新解析回 Uri
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
            }
            AppBgType.SOLID -> {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
            }
            // ✅ 补全 GRADIENT 分支，防止报错 :86
            AppBgType.GRADIENT -> {
                // 暂时给个纯色或者默认渐变，防止崩溃
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primaryContainer))
            }
        }

        // --- 2. 遮罩层 ---
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (userSettings.isBlackMask) Color.Black.copy(alpha = userSettings.maskOpacity)
                    else Color.White.copy(alpha = userSettings.maskOpacity)
                )
        )

        // --- 3. 导航层 ---
        NavHost(
            navController = navController,
            startDestination = "main",
            modifier = Modifier.fillMaxSize()
        ) {
            // 主页
            composable("main") {
                TimeFlowScreen(
                    tasks = tasks,
                    userSettings = userSettings,
                    viewModel = timeViewModel,
                    onTaskClick = { task -> navController.navigate("detail/${task.id}") },
                    onAddClick = { navController.navigate("add") },
                    onSettingsClick = { navController.navigate("settings") }
                )
            }

            // 添加页
            composable("add") {
                val selectedDate by timeViewModel.selectedDate.collectAsState()
                // 在 MainActivity.kt 的 NavHost 内部
                val selectedTask = null
                TaskEditScreen(
                    task = selectedTask, // 如果是新建则为 null
                    onBack = { navController.popBackStack() },
                    onSave = { baseTask, isRepeat, repeatType, sWeek, eWeek ->
                        if (isRepeat) {
                            // 如果开启了重复，调用批量保存
                            timeViewModel.saveCourseTask(baseTask, sWeek, eWeek, repeatType)
                        } else {
                            // 否则，走原来的单条添加/更新逻辑
                            timeViewModel.addTask(baseTask)
                        }
                        navController.popBackStack()
                    },
                    defaultDate = selectedDate, // 你之前传的默认日期
                    viewModel = timeViewModel
                )
            }

// 1. 详情页
            composable(
                "detail/{id}",
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) { entry ->
                val id = entry.arguments?.getLong("id") ?: 0L
                // 注意：这里的 tasks 应该是通过 collectAsState 获取的 List<Task>
                val task = tasks.find { it.id == id }

                if (task != null) {
                    TaskDetailScreen(
                        task = task,
                        onBack = { navController.popBackStack() },
                        onEdit = { taskId ->
                            // ✅ 统一路由：跳转到 task_edit 并携带查询参数
                            navController.navigate("task_edit?taskId=$taskId")
                        },
                        onDelete = {
                            scope.launch {
                                timeViewModel.deleteTask(task) // 建议通过 viewModel 删除
                                navController.popBackStack()
                            }
                        }
                    )
                }
            }

// 2. 编辑页 (确保支持可选参数 taskId)
            composable(
                route = "task_edit?taskId={taskId}",
                arguments = listOf(
                    navArgument("taskId") {
                        type = NavType.LongType
                        defaultValue = -1L // ✅ 设置默认值，防止新建任务时报错
                    }
                )
            ) { backStackEntry ->
                val taskId = backStackEntry.arguments?.getLong("taskId") ?: -1L
                val selectedTask = tasks.find { it.id == taskId }
                val currentDate by timeViewModel.selectedDate.collectAsState()

                TaskEditScreen(
                    task = selectedTask,
                    onBack = { navController.popBackStack() },
                    onSave = { task, isRepeat, rType, sWeek, eWeek ->
                        if (isRepeat) {
                            timeViewModel.saveCourseTask(task, sWeek, eWeek, rType)
                        } else {
                            // 根据 ID 判断是更新还是新增
                            if (task.id == 0L) {
                                timeViewModel.addTask(task)
                            } else {
                                timeViewModel.updateTask(task)
                            }
                        }
                        navController.popBackStack()
                    },
                    defaultDate = currentDate,
                    viewModel = timeViewModel
                )
            }

            // 设置页
            composable("settings") {
                val context = LocalContext.current // ✅ 获取 Context 用于申请权限
                SettingsScreen(
                    settings = userSettings,
                    onDarkChange = { scope.launch { settingsManager.saveDarkMode(it) } },
                    onStartHourChange = { scope.launch { settingsManager.saveDefaultStartHour(it) } },
                    onBgUpdate = { type, uri, op, isB ->
                        scope.launch {
                            // ✅ 核心修复：如果是图片类型且 URI 不为空，锁定永久访问权限
                            if (type == AppBgType.IMAGE && uri != null) {
                                try {
                                    context.contentResolver.takePersistableUriPermission(
                                        uri,
                                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                                    )
                                } catch (e: Exception) {
                                    e.printStackTrace() // 防止某些特殊 URI 导致崩溃
                                }
                            }
                            settingsManager.saveBgSettings(type, uri, op, isB)
                        }
                    },
                    onWeekDisplayChange = { scope.launch { settingsManager.saveShowWeekNumber(it) } },
                    onTermStartUpdate = { scope.launch { settingsManager.saveTermStartDate(it) } },
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}