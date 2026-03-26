package com.example.timeflow

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.timeflow.ui.theme.AddTaskControl
import com.example.timeflow.ui.theme.HighLightCards
import java.text.SimpleDateFormat
import java.util.*

val formatter = SimpleDateFormat("HH:mm", Locale.getDefault())

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeFlowScreen(
    tasks: List<Task>,
    userSettings: UserSettings,
    onTaskClick: (Task) -> Unit,
    onAddClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    // 1. 自动刷新逻辑：每分钟获取一次当前系统时间
    var currentTime by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            currentTime = System.currentTimeMillis()
            // 60秒延迟
            kotlinx.coroutines.delay(60_000)
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        topBar = {
            TopAppBar(
                title = { Text("TimeFlow", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = onSettingsClick) { Icon(Icons.Default.Settings, "设置") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddClick,
                containerColor = AddTaskControl,
                shape = CircleShape
            ) {
                Icon(Icons.Default.Add, "添加任务")
            }
        }
    ) { p ->
        Row(Modifier.padding(p).fillMaxSize()) {
            // 2. 将 currentTime 传给时间轴，用于绘制那条红色的指示线
            VerticalTimelineBar(tasks, userSettings, Modifier.weight(0.18f), currentTime)

            LazyColumn(
                Modifier.weight(0.82f).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(tasks) { task ->
                    // 3. 判断当前时间是否在任务的开始和结束时间之间
                    val isCurrentTask = currentTime in task.startTime until task.endTime

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onTaskClick(task) }
                            // 4. 如果是当前任务，增加一个 2dp 的主色调边框
                            .then(
                                if (isCurrentTask) Modifier.border(
                                    width = 1.dp,
                                    color = task.taskColor.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(12.dp)
                                ) else Modifier
                            ),
                        colors = CardDefaults.cardColors(
                            // 5. 如果是当前任务，背景色稍微亮一点（PrimaryContainer）
                            containerColor = if (isCurrentTask) {
                                task.taskColor.copy(alpha = 0.3f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            }
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(Modifier.height(IntrinsicSize.Min)) {
                            Box(
                                Modifier
                                    .width(6.dp)
                                    .fillMaxHeight()
                                    .background(Color(task.color)) // 这里的 task.color 是 Int，转为 Color
                            )
                            Column(Modifier.padding(16.dp)) {
                                Text(
                                    text = task.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    // 6. 如果是当前任务，标题文字也使用主色调
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${formatter.format(Date(task.startTime))} - ${formatter.format(Date(task.endTime))}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (task.description.isNotEmpty()) {
                                    Text(
                                        text = task.description,
                                        style = MaterialTheme.typography.bodySmall,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditScreen(task: Task?, onBack: () -> Unit, onSave: (Task) -> Unit) {
    var name by remember { mutableStateOf(task?.name ?: "") }
    var desc by remember { mutableStateOf(task?.description ?: "") }
    var selectedColor by remember { mutableStateOf(task?.taskColor ?: MorandiPalette[0]) }
    var duration by remember { mutableStateOf(task?.durationMinutes?.toString() ?: "45") }
    var isFixed by remember { mutableStateOf(task?.isFixed ?: false) }

    val calendar = Calendar.getInstance().apply {
        timeInMillis = task?.startTime ?: System.currentTimeMillis()
    }
    var showTimePicker by remember { mutableStateOf(false) }
    val timePickerState = rememberTimePickerState(
        initialHour = calendar.get(Calendar.HOUR_OF_DAY),
        initialMinute = calendar.get(Calendar.MINUTE)
    )

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Text("TimeFlow", color = MaterialTheme.colorScheme.onSurface)
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.Close, "取消") } },
// Screens.kt 内部的 onSave 点击事件
                actions = {
                    Button(onClick = {
                        calendar.set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                        calendar.set(Calendar.MINUTE, timePickerState.minute)

                        onSave(Task(
                            id = task?.id ?: 0L,              // 👈 确保 id 是 Long
                            name = name,
                            description = desc,
                            color = selectedColor.toArgb(),   // ✅ 关键：参数名必须是 color
                            durationMinutes = duration.toIntOrNull() ?: 30,
                            startTime = calendar.timeInMillis,
                            isFixed = isFixed
                        ))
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
            OutlinedTextField(name, { name = it }, label = { Text("任务名") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(duration, { duration = it }, label = { Text("持续时间 (分钟)") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(24.dp))
            Row(
                Modifier.fillMaxWidth().clickable { showTimePicker = true },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("开始时间", color = MaterialTheme.colorScheme.onSurface)

                // ✅ 关键修改：直接从 timePickerState 获取小时和分钟进行显示
                // 这样只要你拨动时间选择器，这里的文字就会实时刷新
                Text(
                    text = String.format("%02d:%02d", timePickerState.hour, timePickerState.minute),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(24.dp))
            Text("任务属性", color = MaterialTheme.colorScheme.onSurface)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                SegmentedButton(selected = !isFixed, onClick = { isFixed = false }, shape = RoundedCornerShape(8.dp)) { Text("动态") }
                SegmentedButton(selected = isFixed, onClick = { isFixed = true }, shape = RoundedCornerShape(8.dp)) { Text("固定") }
            }
            Spacer(Modifier.height(24.dp))
            OutlinedTextField(desc, { desc = it }, label = { Text("备注详情") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
            Spacer(Modifier.height(24.dp))
            Text("配色方案", color = MaterialTheme.colorScheme.onSurface)
            Box(Modifier.height(115.dp).padding(top = 12.dp)) {
                LazyVerticalGrid(columns = GridCells.Fixed(8), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
    if (showTimePicker) {
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = { TextButton(onClick = { showTimePicker = false }) { Text("确定") } },
            text = { TimePicker(state = timePickerState) }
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
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "返回") } },
                actions = {
                    IconButton(onClick = { menuExpanded = true }) { Icon(Icons.Default.MoreVert, "更多") }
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
    onBack: () -> Unit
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
        topBar = { TopAppBar(title = { Text("个性化设置") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "返回") } }, colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)) }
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
        }
    }
}