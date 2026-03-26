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
fun VerticalTimelineBar(
    tasks: List<Task>,
    userSettings: UserSettings,
    modifier: Modifier,
    currentTime: Long
) {
    // 1. 获取主题文字颜色
    val themeTextColor = MaterialTheme.colorScheme.onSurface.toArgb()

    // 2. 统一时间轴起始计算逻辑
    val todayStart = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    val defaultStartHour = userSettings.defaultStartHour
    val earliestTaskHour = tasks.minByOrNull { it.startTime }?.let {
        val cal = Calendar.getInstance().apply { timeInMillis = it.startTime }
        cal.get(Calendar.HOUR_OF_DAY) - 1
    } ?: defaultStartHour

    // 最终确定的显示起始小时和总跨度
    val displayStartHour = minOf(defaultStartHour, earliestTaskHour).coerceAtLeast(0)
    val displayStart = todayStart + displayStartHour * 3600000L
    // 计算从起始小时到当天结束的总毫秒数
    val totalDuration = (24 * 3600000L - displayStartHour * 3600000L).toFloat()

    // 3. 计算红线相对于整体时间轴的比例位置
    val currentOffset = (currentTime - displayStart).toFloat()
    val redLineProgress = (currentOffset / totalDuration).coerceIn(0f, 1f)

    Canvas(modifier.fillMaxHeight().padding(vertical = 16.dp)) {
        val centerX = size.width / 2

        // 绘制垂直中心轴线
        drawLine(
            color = Color.Gray.copy(alpha = 0.2f),
            start = Offset(centerX, 0f),
            end = Offset(centerX, size.height),
            strokeWidth = 1.dp.toPx()
        )

        // 绘制时间刻度文字和刻度线
        drawIntoCanvas { canvas ->
            val paint = android.graphics.Paint().apply {
                color = themeTextColor
                textSize = 28f
                textAlign = android.graphics.Paint.Align.CENTER
                alpha = 180
                isAntiAlias = true
            }
            // 每 2 小时画一个刻度
            for (hour in displayStartHour..24 step 2) {
                val hourTime = todayStart + hour * 3600000L
                val timeOffset = (hourTime - displayStart).toFloat()
                if (timeOffset in 0f..totalDuration) {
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

        // 绘制任务色块（显示在时间轴上的小方块）
        tasks.forEach { task ->
            val taskTimeOffset = (task.startTime - displayStart).toFloat()
            val topRatio = taskTimeOffset / totalDuration
            val heightRatio = (task.durationMinutes * 60000f) / totalDuration

            if (topRatio in 0f..1f) {
                drawRoundRect(
                    color = Color(task.color).copy(alpha = 0.8f),
                    topLeft = Offset(centerX - 8f, topRatio * size.height),
                    size = Size(16f, heightRatio * size.height),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(4f, 4f)
                )
            }
        }

// ✅ 4. 新增：绘制指示当前时间的红色横线
        val yRedLine = redLineProgress * size.height

// 🛠️ 修改这里：将横线的绘制范围局限在中心线附近
        val redLineWidth = 10.dp.toPx() // ✅ 定义红线向两边扩展的宽度（例如 20dp）

        drawLine(
            color = Color.Red,
            // 🛠️ 修改 start 和 end 的 X 坐标，让它从中心向两边扩展
            start = Offset(centerX - redLineWidth / 2, yRedLine),
            end = Offset(centerX + redLineWidth / 2, yRedLine),
            strokeWidth = 1.dp.toPx() // ✅ 保留你之前改细的 strokeWidth
        )

// 绘制左侧的小圆点（增强视觉指引）
// 你可以选择保留它，也可以删掉它。如果保留，建议把它移到红线的起始点或终点
        drawCircle(
            color = Color.Red,
            radius = 1.dp.toPx(),
            center = Offset(centerX, yRedLine) // 小圆点依然在中心线上
        )
    }
}