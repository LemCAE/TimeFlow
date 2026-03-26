package com.example.timeflow

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb // 修正点 1：确保导入了这个转换工具
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import java.io.File
import java.util.*

@Composable
fun AppBackgroundWrapper(type: AppBgType, imagePath: String?, opacity: Float, isBlack: Boolean, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        when (type) {
            AppBgType.SOLID -> Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
            AppBgType.GRADIENT -> Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFFE0F2F1), Color(0xFFB2DFDB)))))
            AppBgType.IMAGE -> {
                if (!imagePath.isNullOrEmpty()) {
                    Image(
                        // ✅ 修改点：直接传入字符串 imagePath，不要包裹 File()
                        painter = rememberAsyncImagePainter(model = imagePath),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
            }
        }
        Box(modifier = Modifier.fillMaxSize().background((if (isBlack) Color.Black else Color.White).copy(alpha = opacity)))
        content()
    }
}

@Composable
fun VerticalTimelineBar(
    tasks: List<Task>,
    userSettings: UserSettings,
    modifier: Modifier,
    currentTime: Long,
    pageDate: Calendar // ✅ 已正确接收当前页面的日期
) {
    val themeTextColor = MaterialTheme.colorScheme.onSurface.toArgb()

    // 1. 【关键修复】根据 pageDate 计算该页面当天的凌晨 0 点
    val pageStart = remember(pageDate) {
        (pageDate.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    val defaultStartHour = userSettings.defaultStartHour
    // 计算该页面所有任务中最早的一个，用来决定起始显示位置
    val earliestTaskHour = tasks.minByOrNull { it.startTime }?.let {
        val cal = Calendar.getInstance().apply { timeInMillis = it.startTime }
        cal.get(Calendar.HOUR_OF_DAY) - 1
    } ?: defaultStartHour

    val displayStartHour = minOf(defaultStartHour, earliestTaskHour).coerceAtLeast(0)
    // 整个时间轴相对于该页面凌晨的起始偏移
    val displayStartTimestamp = pageStart + displayStartHour * 3600000L
    val totalDuration = (24 * 3600000L - displayStartHour * 3600000L).toFloat()

    Canvas(modifier.fillMaxHeight().padding(vertical = 16.dp)) {
        val centerX = size.width / 2

        // 绘制垂直中心轴线
        drawLine(
            color = Color.Gray.copy(alpha = 0.2f),
            start = Offset(centerX, 0f),
            end = Offset(centerX, size.height),
            strokeWidth = 1.dp.toPx()
        )

        // 2. 绘制时间刻度
        drawIntoCanvas { canvas ->
            val paint = android.graphics.Paint().apply {
                color = themeTextColor
                textSize = 28f
                textAlign = android.graphics.Paint.Align.CENTER
                alpha = 180
                isAntiAlias = true
            }
            for (hour in displayStartHour..24 step 2) {
                val hourTime = pageStart + hour * 3600000L
                val timeOffset = (hourTime - displayStartTimestamp).toFloat()
                if (timeOffset >= 0f && timeOffset <= totalDuration) {
                    val y = (timeOffset / totalDuration) * size.height
                    canvas.nativeCanvas.drawText(String.format("%02d", hour % 24), centerX, y - 10f, paint)
                    drawLine(
                        color = Color.Gray.copy(alpha = 0.3f),
                        start = Offset(centerX - 8f, y),
                        end = Offset(centerX + 8f, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            }
        }

        // 3. 绘制任务色块
        tasks.forEach { task ->
            // 计算任务相对于【当前页面起始时间】的偏移
            val taskTimeOffset = (task.startTime - displayStartTimestamp).toFloat()
            val topRatio = taskTimeOffset / totalDuration
            val heightRatio = (task.durationMinutes * 60000f) / totalDuration

            // 只有当任务在当前显示范围内时才绘制
            if (topRatio in 0f..1f) {
                drawRoundRect(
                    color = Color(task.color).copy(alpha = 0.8f),
                    topLeft = Offset(centerX - 8f, topRatio * size.height),
                    size = Size(16f, heightRatio * size.height),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f)
                )
            }
        }

        // 4. 【关键修复】红线逻辑：只有翻到“今天”这一页时才画红线
        val now = Calendar.getInstance()
        val isTodayPage = pageDate.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
                pageDate.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)

        if (isTodayPage) {
            val currentOffset = (currentTime - displayStartTimestamp).toFloat()
            val redLineProgress = (currentOffset / totalDuration).coerceIn(0f, 1f)
            val yRedLine = redLineProgress * size.height
            val redLineWidth = 10.dp.toPx()

            // 绘制红线
            drawLine(
                color = Color.Red,
                start = Offset(centerX - redLineWidth / 2, yRedLine),
                end = Offset(centerX + redLineWidth / 2, yRedLine),
                strokeWidth = 1.dp.toPx()
            )
            // 绘制中心小红点
            drawCircle(
                color = Color.Red,
                radius = 1.5.dp.toPx(),
                center = Offset(centerX, yRedLine)
            )
        }
    }
}