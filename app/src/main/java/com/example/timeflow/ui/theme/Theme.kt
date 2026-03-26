package com.example.timeflow.ui.theme // 确保这里是你自己的包名

import androidx.compose.ui.graphics.Color
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

// 定义深色模式下的颜色（暂时简单处理）
private val DarkColorScheme = darkColorScheme(
    primary = AcademicDeepGreen,
    secondary = MorandiBlue,
    tertiary = MorandiOrange,
    background = Color(0xFF121212), // 深色背景
    onPrimary = Color.White,             // 影响：按钮上的文字
    primaryContainer = AddTaskControl,    // 影响：FAB (加号按钮) 的背景
    onPrimaryContainer = Color.White,    // 影响：FAB 里的加号图标颜色
)

// 定义浅色模式下的颜色（我们的清新绿方案）
private val LightColorScheme = lightColorScheme(
    primary = AcademicDeepGreen,
    secondary = MorandiBlue,   // 次要颜色：天蓝色
    tertiary = MorandiOrange,    // 强调色：暖橙色
    background = StudyPageGreen,       // 背景色：极浅绿
    surface = Color.White,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = Color.White,
    onBackground = Color(0xFF1C1B1F),
    onSurface = Color(0xFF1C1B1F),
)

@Composable
fun TimeFlowTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Android 12+ 支持动态配色，如果你想完全手动控制清新色，可以把这个设为 false
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography, // 确保你的项目中原本就有 Typography.kt
        content = content
    )
}