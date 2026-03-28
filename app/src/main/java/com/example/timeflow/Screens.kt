package com.example.timeflow

import android.R.attr.showWeekNumber
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.timeflow.ui.theme.AcademicDeepGreen
import com.example.timeflow.ui.theme.AddTaskControl
import com.example.timeflow.ui.theme.HighLightCards
import com.example.timeflow.ui.theme.SecondaryTextGray
import com.example.timeflow.ui.viewmodel.TimeViewModel
import java.text.SimpleDateFormat
import java.util.*

val formatter = SimpleDateFormat("HH:mm", Locale.getDefault())
// 建议写在 TimeFlowHeader 附近
fun getWeekString(current: Calendar, startTimestamp: Long?): String {
    if (startTimestamp == null) return ""

    // 将起始时间对齐到那一周的周一凌晨
    val startCal = Calendar.getInstance().apply {
        timeInMillis = startTimestamp
        set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        set(Calendar.HOUR_OF_DAY, 0)
    }

    val diffMillis = current.timeInMillis - startCal.timeInMillis
    if (diffMillis < 0) return "开学前"

    val weeks = (diffMillis / (7 * 24 * 3600000L)).toInt() + 1
    return "第 $weeks 周"
}


@Composable
fun TimeFlowHeader(
    selectedDate: Calendar,
    termStartDate: Calendar?,    // ✅ 修改为 Calendar?，由 Screen 传进来
    showRealTime: Boolean,
    showWeekNumber: Boolean,      // ✅ 确保参数列表里有这个开关
    currentTime: Long,
    onSettingsClick: () -> Unit,
    onTitleClick: () -> Unit
) {
    val dateFormat = SimpleDateFormat("M月d日 EEEE", Locale.CHINESE)
    val timeFormat = SimpleDateFormat("HH:mm", Locale.CHINESE)

    // ✅ 周数计算逻辑（统一放在这里或调用 getWeekString）
    val weekString = termStartDate?.let { start ->
        // 克隆一份防止修改原对象
        val s = start.clone() as Calendar
        // 强制对齐到周一基准（可选，视你学校习惯而定）
        s.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        s.set(Calendar.HOUR_OF_DAY, 0)

        val diff = selectedDate.timeInMillis - s.timeInMillis
        val weeks = (diff / (7 * 24 * 3600000L)).toInt() + 1
        if (weeks >= 1) "第 $weeks 周" else "开学前"
    } ?: ""

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = 26.dp,    // 左间距
                end = 26.dp,      // 右间距
                top = 48.dp,      // 👈 这里单独控制标题距离手机顶部的距离（调大或调小）
                bottom = 8.dp    // 👈 这里单独控制标题距离下方时间轴的距离
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clickable { onTitleClick() }
        ) {
            Text(
                text = "TimeFlow",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Text(
                    text = dateFormat.format(selectedDate.time),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                // ✅ 修复点：显示周数
                if (showWeekNumber && weekString.isNotEmpty()) {
                    Text(
                        text = " · $weekString",
                        style = MaterialTheme.typography.bodyMedium, // 建议统一用 bodyMedium 比较整齐
                        color = SecondaryTextGray, // 建议用灰色，主日期用深色
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }

                if (showRealTime) {
                    Text(
                        text = " · ${timeFormat.format(currentTime)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AcademicDeepGreen,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }

                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "选择日期",
                    tint = SecondaryTextGray,
                    modifier = Modifier.size(18.dp).padding(start = 4.dp)
                )
            }
        }

        IconButton(onClick = onSettingsClick) {
            Icon(Icons.Default.Settings, contentDescription = "设置",tint = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun TimeFlowScreen(
    tasks: List<Task>,
    userSettings: UserSettings,
    viewModel: TimeViewModel,
    onTaskClick: (Task) -> Unit,
    onAddClick: () -> Unit, // 👈 确保这个回调被正确触发
    onSettingsClick: () -> Unit
) {
    val selectedDate by viewModel.selectedDate.collectAsState()
    val currentTime by viewModel.currentTime.collectAsState()

    // 1. Pager 状态：设置 20000 页，初始在中间
    val initialPage = 10000
    val pagerState = rememberPagerState(initialPage = initialPage) { 20000 }



    // 2. 联动逻辑：滑动翻页时更新标题日期
    LaunchedEffect(pagerState.currentPage) {
        val calendar = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, pagerState.currentPage - initialPage)
        }
        viewModel.updateSelectedDate(calendar)
    }

    val termStartCalendar = userSettings.termStartDate?.let {
        Calendar.getInstance().apply { timeInMillis = it }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TimeFlowHeader(
                selectedDate = selectedDate,
                // ✅ 修复：这里直接传我们上面刚转换好的 Calendar 对象
                termStartDate = termStartCalendar,

                showRealTime = userSettings.showRealTime,
                showWeekNumber = userSettings.showWeekNumber, // 👈 现在这里不会报 Type mismatch 了
                currentTime = currentTime,
                onSettingsClick = onSettingsClick,
                onTitleClick = { /* 日历逻辑 */ }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddClick, // 👈 修复闪退：确保这里调用了传入的点击事件
                containerColor = AddTaskControl, // 使用你定义的颜色
                shape = CircleShape
            ) {
                Icon(Icons.Default.Add, "添加任务")
            }
        }
    ) { p ->
        // 3. 页面主体：无限滑动的 Pager
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.padding(p).fillMaxSize()
        ) { pageIndex ->
            // 1. 计算当前页代表的具体日期
            val dateOfPage = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, pageIndex - initialPage)
            }

            // 2. 数据过滤：只显示属于该日期的任务
            val tasksForDay = tasks.filter { task ->
                val taskCal = Calendar.getInstance().apply { timeInMillis = task.startTime }
                taskCal.get(Calendar.YEAR) == dateOfPage.get(Calendar.YEAR) &&
                        taskCal.get(Calendar.DAY_OF_YEAR) == dateOfPage.get(Calendar.DAY_OF_YEAR)
            }

            // 3. 渲染单日内容
            Row(Modifier.fillMaxSize()) {
                // ✅ 核心修改：传入 pageDate
                // 这样时间轴才知道这一页是“哪一天”，从而正确计算任务的 Y 轴高度
                VerticalTimelineBar(
                    tasks = tasksForDay,
                    userSettings = userSettings,
                    modifier = Modifier.weight(0.1f),
                    currentTime = currentTime,
                    pageDate = dateOfPage // 👈 加上这一行
                )

                LazyColumn(
                    Modifier.weight(0.82f).padding(5.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(tasksForDay) { task ->
                        // 判断逻辑保持不变
                        val isToday = dateOfPage.get(Calendar.DAY_OF_YEAR) == Calendar.getInstance().get(Calendar.DAY_OF_YEAR) &&
                                dateOfPage.get(Calendar.YEAR) == Calendar.getInstance().get(Calendar.YEAR)

                        val isCurrentTask = isToday && currentTime in task.startTime until task.endTime

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onTaskClick(task) }
                                .then(
                                    if (isCurrentTask) Modifier.border(
                                        width = 1.dp,
                                        color = Color(task.color).copy(alpha = 0.65f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) else Modifier
                                ),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isCurrentTask) {
                                    Color(task.color).copy(alpha = 0.3f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                }
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            // ... 内部 Row 和 Column 逻辑保持不变 ...
                            Row(Modifier.height(IntrinsicSize.Min)) {
                                Box(
                                    Modifier
                                        .width(6.dp)
                                        .fillMaxHeight()
                                        .background(Color(task.color))
                                )
                                Column(Modifier.padding(16.dp)) {
                                    Text(
                                        text = task.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    val formatter = SimpleDateFormat("HH:mm", Locale.CHINESE)
                                    Text(
                                        text = "${formatter.format(Date(task.startTime))} - ${formatter.format(Date(task.endTime))} · ${task.durationMinutes}分钟",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (task.description.isNotEmpty()) {
                                        Text(
                                            text = task.description,
                                            style = MaterialTheme.typography.bodySmall ,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditScreen(
    task: Task?,
    onBack: () -> Unit,
    // 更新回调参数：基础任务, 是否开启重复, 重复类型(1-3), 起始周, 结束周
    onSave: (Task, Boolean, Int, Int, Int) -> Unit,
    defaultDate: Calendar = Calendar.getInstance()
) {
    // --- 原有基础状态 ---
    var name by remember { mutableStateOf(task?.name ?: "") }
    var desc by remember { mutableStateOf(task?.description ?: "") }
    var selectedColor by remember { mutableStateOf(task?.taskColor ?: MorandiPalette[0]) }
    var duration by remember { mutableStateOf(task?.durationMinutes?.toString() ?: "45") }
    var isFixed by remember { mutableStateOf(task?.isFixed ?: false) }

    // --- 新增：课程重复模式状态 ---
    var isCourseMode by remember { mutableStateOf(false) }
    var repeatType by remember { mutableStateOf(1) } // 1:每周, 2:单周, 3:双周
    var startWeek by remember { mutableStateOf("1") }
    var endWeek by remember { mutableStateOf("16") }

    // --- 时间处理逻辑 ---
    val calendar = remember {
        Calendar.getInstance().apply {
            if (task != null) {
                timeInMillis = task.startTime
            } else {
                set(Calendar.YEAR, defaultDate.get(Calendar.YEAR))
                set(Calendar.MONTH, defaultDate.get(Calendar.MONTH))
                set(Calendar.DAY_OF_MONTH, defaultDate.get(Calendar.DAY_OF_MONTH))
                val now = Calendar.getInstance()
                set(Calendar.HOUR_OF_DAY, now.get(Calendar.HOUR_OF_DAY))
                set(Calendar.MINUTE, now.get(Calendar.MINUTE))
            }
        }
    }

    // 开始时间选择器状态
    var showTimePicker by remember { mutableStateOf(false) }
    val timePickerState = rememberTimePickerState(
        initialHour = calendar.get(Calendar.HOUR_OF_DAY),
        initialMinute = calendar.get(Calendar.MINUTE)
    )

    // 结束时间选择器状态 (用于双向联动)
    var showEndTimePicker by remember { mutableStateOf(false) }
    val endTimePickerState = rememberTimePickerState(
        initialHour = ((calendar.get(Calendar.HOUR_OF_DAY) + (duration.toIntOrNull() ?: 45) / 60) % 24),
        initialMinute = (calendar.get(Calendar.MINUTE) + (duration.toIntOrNull() ?: 45) % 60) % 60
    )

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("TimeFlow", color = MaterialTheme.colorScheme.onSurface) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.Close, "取消", tint = MaterialTheme.colorScheme.onSurface)
                    }
                },
                actions = {
                    Button(onClick = {
                        // 同步开始时间
                        calendar.set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                        calendar.set(Calendar.MINUTE, timePickerState.minute)

                        val finalTask = Task(
                            id = task?.id ?: 0L,
                            name = name,
                            description = desc,
                            color = selectedColor.toArgb(),
                            durationMinutes = duration.toIntOrNull() ?: 30,
                            startTime = calendar.timeInMillis,
                            isFixed = if (isCourseMode) true else isFixed // 课程模式强制固定
                        )

                        onSave(
                            finalTask,
                            isCourseMode,
                            repeatType,
                            startWeek.toIntOrNull() ?: 1,
                            endWeek.toIntOrNull() ?: 16
                        )
                    }) { Text("保存") }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { p ->
        Column(Modifier.padding(p).padding(16.dp).verticalScroll(rememberScrollState())) {
            // 1. 任务名
            OutlinedTextField(name, { name = it }, label = { Text("任务名") }, modifier = Modifier.fillMaxWidth())

            Spacer(Modifier.height(16.dp))

            // 2. 时间选择与联动展示
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // 开始时间点击
                Column(Modifier.weight(1f).clickable { showTimePicker = true }) {
                    Text("开始时间", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = String.format("%02d:%02d", timePickerState.hour, timePickerState.minute),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }

                // 结束时间点击 (用于联动计算时长)
                Column(Modifier.weight(1f).clickable { showEndTimePicker = true }, horizontalAlignment = Alignment.End) {
                    Text("结束时间", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = String.format("%02d:%02d", endTimePickerState.hour, endTimePickerState.minute),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // 3. 持续时间输入
            OutlinedTextField(
                value = duration,
                onValueChange = { duration = it },
                label = { Text("持续时间 (分钟)") },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(24.dp))

            // 4. 课程模式 Switch
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("开启课程模式 (批量重复)", modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
                Switch(checked = isCourseMode, onCheckedChange = { isCourseMode = it })
            }

            // 5. 课程模式额外选项
            if (isCourseMode) {
                Spacer(Modifier.height(16.dp))
                Text("重复周期", style = MaterialTheme.typography.labelSmall)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    val options = listOf("每周", "单周", "双周")
                    options.forEachIndexed { index, label ->
                        SegmentedButton(
                            selected = repeatType == index + 1,
                            onClick = { repeatType = index + 1 },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = 3)
                        ) { Text(label) }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth()) {
                    OutlinedTextField(startWeek, { startWeek = it }, label = { Text("起始周") }, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(endWeek, { endWeek = it }, label = { Text("结束周") }, modifier = Modifier.weight(1f))
                }
            }

            Spacer(Modifier.height(24.dp))

            // 6. 任务属性 (原有功能)
            Text("任务属性", color = MaterialTheme.colorScheme.onSurface)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                SegmentedButton(selected = !isFixed, onClick = { isFixed = false }, shape = RoundedCornerShape(8.dp)) { Text("动态") }
                SegmentedButton(selected = isFixed, onClick = { isFixed = true }, shape = RoundedCornerShape(8.dp)) { Text("固定") }
            }

            Spacer(Modifier.height(24.dp))

            // 7. 备注详情 (原有功能)
            OutlinedTextField(desc, { desc = it }, label = { Text("备注详情") }, modifier = Modifier.fillMaxWidth(), minLines = 3)

            Spacer(Modifier.height(24.dp))

            // 8. 配色方案 (原有功能)
            Text("配色方案", color = MaterialTheme.colorScheme.onSurface)
            Box(Modifier.height(115.dp).padding(top = 12.dp)) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(8),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(MorandiPalette) { color ->
                        Box(
                            Modifier.aspectRatio(1f).background(color, CircleShape)
                                .border(if (selectedColor == color) 2.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                .clickable { selectedColor = color }
                        )
                    }
                }
            }
        }
    }

    // --- 弹窗逻辑 ---

    // 开始时间选择弹窗
    if (showTimePicker) {
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = { TextButton(onClick = { showTimePicker = false }) { Text("确定") } },
            text = { TimePicker(state = timePickerState) }
        )
    }

    // 结束时间选择弹窗 (联动逻辑核心)
    if (showEndTimePicker) {
        AlertDialog(
            onDismissRequest = { showEndTimePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val startTotal = timePickerState.hour * 60 + timePickerState.minute
                    var endTotal = endTimePickerState.hour * 60 + endTimePickerState.minute

                    // 跨天处理：如果结束时间小于开始时间，视为第二天
                    if (endTotal < startTotal) endTotal += 24 * 60

                    // 反向计算时长并更新 duration 文字
                    duration = (endTotal - startTotal).toString()
                    showEndTimePicker = false
                }) { Text("确定") }
            },
            text = { TimePicker(state = endTimePickerState) }
        )
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskDetailScreen(task: Task, onBack: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    var menuExpanded by remember { mutableStateOf(false) }
    val formatter = SimpleDateFormat("HH:mm", Locale.getDefault())
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("任务详情") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "返回",tint = MaterialTheme.colorScheme.onSurface) } },
                actions = {
                    IconButton(onClick = { menuExpanded = true }) { Icon(Icons.Default.MoreVert, "更多",tint = MaterialTheme.colorScheme.onSurface) }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(text = { Text("编辑") }, onClick = { menuExpanded = false; onEdit() })
                        DropdownMenuItem(text = { Text("删除", color = Color.Red) }, onClick = { menuExpanded = false; onDelete() })
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { p ->
        Column(Modifier.padding(p).fillMaxSize().padding(24.dp)) {
            Box(Modifier.size(40.dp, 4.dp).background(task.taskColor, CircleShape))
            Spacer(Modifier.height(16.dp))
            Text(
                text = task.name,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface // 👈 确保任务名变白
            )
            Spacer(Modifier.height(32.dp))
            DetailItem("预计时间", "${formatter.format(Date(task.startTime))} - ${formatter.format(Date(task.endTime))}")
            DetailItem("备注详情", task.description.ifBlank { "无备注" })
            DetailItem("任务属性", if (task.isFixed) "固定" else "动态")
        }
    }
}

@Composable
fun DetailItem(label: String, value: String) {
    Column(Modifier.padding(vertical = 12.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant // 👈 次要文字用 Variant 颜色
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface // 👈 主要内容用标准 onSurface
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: UserSettings,
    onDarkChange: (Boolean) -> Unit,
    onStartHourChange: (Int) -> Unit,
    onBgUpdate: (AppBgType, Uri?, Float, Boolean) -> Unit,
    onBack: () -> Unit,
    // ✅ 新增这两个参数
    onWeekDisplayChange: (Boolean) -> Unit,
    onTermStartUpdate: (Long?) -> Unit,
) {
    val launcher = rememberLauncherForActivityResult(
        // 建议改用 PickVisualMedia，它更现代且专门为选图设计
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onBgUpdate(settings.bgType, uri, settings.maskOpacity, settings.isBlackMask)
        }
    }
    Scaffold(
        containerColor = Color.Transparent,
        topBar = { TopAppBar(title = { Text("个性化设置") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "返回",tint = MaterialTheme.colorScheme.onSurface) } }, colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)) }
    ) { p ->
        Column(Modifier.padding(p).padding(16.dp).verticalScroll(rememberScrollState())) {
            ListItem(
                headlineContent = { Text("深色模式") },
                trailingContent = { Switch(settings.isDarkMode, onCheckedChange = { onDarkChange(it) }) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            )
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("时间轴起始点: ${settings.defaultStartHour}:00", color = MaterialTheme.colorScheme.onSurface)
            Slider(value = settings.defaultStartHour.toFloat(), onValueChange = { onStartHourChange(it.toInt()) }, valueRange = 0f..12f, steps = 11)
            Spacer(Modifier.height(16.dp))
            Text("背景样式", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppBgType.entries.forEach { type ->
                    FilterChip(
                        selected = settings.bgType == type,
                        onClick = { onBgUpdate(type, settings.bgUri?.let { Uri.parse(it) }, settings.maskOpacity, settings.isBlackMask) },
                        label = { Text(type.name) }
                    )
                }
            }
            if (settings.bgType == AppBgType.IMAGE) {
                // ✅ 关键修改：将 "image/*" 改为 arrayOf("image/*")
                OutlinedButton(onClick = { launcher.launch(arrayOf("image/*")) }, Modifier.fillMaxWidth()) {
                    Text("更换背景图")
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("遮罩透明度: ${(settings.maskOpacity * 100).toInt()}%", color = MaterialTheme.colorScheme.onSurface)
            Slider(value = settings.maskOpacity, onValueChange = { onBgUpdate(settings.bgType, settings.bgUri?.let { Uri.parse(it) }, it, settings.isBlackMask) })
            // 在 SettingsScreen 的 Column 内部添加
            Text("学期设置", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)

            // 1. 周数显示开关
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("显示周数", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
                Switch(checked = settings.showWeekNumber, onCheckedChange = { onWeekDisplayChange(it) })
            }

            // 2. 起始日期选择
            val context = LocalContext.current
            OutlinedButton(
                onClick = {
                    val cal = Calendar.getInstance()
                    android.app.DatePickerDialog(context, { _, y, m, d ->
                        val selected = Calendar.getInstance().apply { set(y, m, d, 0, 0, 0) }
                        onTermStartUpdate(selected.timeInMillis)
                    }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                },
                Modifier.fillMaxWidth()
            ) {
                val dateStr = settings.termStartDate?.let {
                    SimpleDateFormat("yyyy-MM-dd", Locale.CHINESE).format(Date(it))
                } ?: "未设置起始日"
                Text("设置开学日期: $dateStr")
            }
        }
    }
}