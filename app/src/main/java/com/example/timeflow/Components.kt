package com.example.timeflow

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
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
fun VerticalTimelineBar(tasks: List<Task>, userSettings: UserSettings, modifier: Modifier) {
    // 修正点 2：在 Canvas 外部提前获取颜色
    // 这样在暗色模式下，onSurface 会自动变成白色
    val themeTextColor = MaterialTheme.colorScheme.onSurface.toArgb()

    val todayStart = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    val defaultStartHour = userSettings.defaultStartHour
    val earliestTaskHour = tasks.minByOrNull { it.startTime }?.let {
        val cal = Calendar.getInstance().apply { timeInMillis = it.startTime }
        cal.get(Calendar.HOUR_OF_DAY) - 1
    } ?: defaultStartHour

    val displayStartHour = minOf(defaultStartHour, earliestTaskHour).coerceAtLeast(0)
    val displayStart = todayStart + displayStartHour * 3600000L
    val totalDuration = (24 * 3600000L - displayStartHour * 3600000L).toFloat()

    Canvas(modifier.fillMaxHeight().padding(vertical = 16.dp)) {
        val centerX = size.width / 2
        drawLine(Color.Gray.copy(alpha = 0.2f), Offset(centerX, 0f), Offset(centerX, size.height), 1.dp.toPx())

        drawIntoCanvas { canvas ->
            val paint = android.graphics.Paint().apply {
                color = themeTextColor // 修正点 3：使用提前获取好的 themeTextColor
                textSize = 28f
                textAlign = android.graphics.Paint.Align.CENTER
                alpha = 180 // 设置一个不完全透明的数值
                isAntiAlias = true
            }
            for (hour in displayStartHour..24 step 2) {
                val hourTime = todayStart + hour * 3600000L
                val timeOffset = (hourTime - displayStart).toFloat()
                if (timeOffset in 0f..totalDuration) {
                    val y = (timeOffset / totalDuration) * size.height
                    canvas.nativeCanvas.drawText(String.format("%02d", hour % 24), centerX, y - 10f, paint)
                    drawLine(Color.Gray.copy(alpha = 0.3f), Offset(centerX - 8f, y), Offset(centerX + 8f, y), 1.dp.toPx())
                }
            }
        }

        tasks.forEach { task ->
            val taskTimeOffset = (task.startTime - displayStart).toFloat()
            val topRatio = taskTimeOffset / totalDuration
            val heightRatio = (task.durationMinutes * 60000f) / totalDuration
            if (topRatio >= 0 && topRatio <= 1f) {
                drawRoundRect(
                    color = task.taskColor.copy(alpha = 0.8f),
                    topLeft = Offset(centerX - 8f, topRatio * size.height),
                    size = Size(16f, heightRatio * size.height),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f)
                )
            }
        }
    }
}