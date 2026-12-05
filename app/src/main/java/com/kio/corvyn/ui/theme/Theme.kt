package com.kio.corvyn.ui.theme

import android.app.Activity
import android.content.Context
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.kio.corvyn.data.ThemeMode
import java.util.Calendar

private val NiagaraMonochromeDarkColors = darkColorScheme(
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF07080B),
    primaryContainer = Color(0xFF1F232B),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFFD2D7E0),
    onSecondary = Color(0xFF0D0F14),
    secondaryContainer = Color(0xFF1A1E25),
    onSecondaryContainer = Color(0xFFE9EDF4),
    tertiary = Color(0xFFB8C2D1),
    onTertiary = Color(0xFF0C1016),
    tertiaryContainer = Color(0xFF1B212A),
    onTertiaryContainer = Color(0xFFE1E8F2),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF3E0604),
    errorContainer = Color(0xFF5C1412),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF07080B),
    onBackground = Color(0xFFF6F7FA),
    surface = Color(0xFF07080B),
    onSurface = Color(0xFFF6F7FA),
    onSurfaceVariant = Color(0xFF939AA7),
    surfaceContainerLowest = Color(0xFF040507),
    surfaceContainerLow = Color(0xFF0D0F14),
    surfaceContainer = Color(0xFF13161D),
    surfaceContainerHigh = Color(0xFF1A1E27),
    surfaceContainerHighest = Color(0xFF232833),
    outline = Color(0xFF4F5663),
    outlineVariant = Color(0xFF20242E)
)

private val NiagaraMonochromeLightColors = lightColorScheme(
    primary = Color(0xFF0C0E14),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE0E4ED),
    onPrimaryContainer = Color(0xFF0C0E14),
    secondary = Color(0xFF424957),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE9EDF4),
    onSecondaryContainer = Color(0xFF101319),
    tertiary = Color(0xFF394454),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDDE3ED),
    onTertiaryContainer = Color(0xFF10161F),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    background = Color(0xFFF7F8FB),
    onBackground = Color(0xFF0C0E14),
    surface = Color(0xFFF7F8FB),
    onSurface = Color(0xFF0C0E14),
    onSurfaceVariant = Color(0xFF4E5563),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F2F7),
    surfaceContainer = Color(0xFFE8ECF3),
    surfaceContainerHigh = Color(0xFFDFE4EE),
    surfaceContainerHighest = Color(0xFFD5DCE8),
    outline = Color(0xFF6B7280),
    outlineVariant = Color(0xFFCFD5E0)
)

private val CorvynShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private val CorvynTypography = Typography(
    displaySmall = TextStyle(
        fontSize = 36.sp,
        lineHeight = 40.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.6).sp
    ),
    headlineLarge = TextStyle(
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp
    ),
    headlineMedium = TextStyle(
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.1.sp
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.4.sp
    ),
    labelMedium = TextStyle(
        fontSize = 11.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.4.sp
    )
)

val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalDarkTheme = staticCompositionLocalOf { true }

@Composable
fun CorvynTheme(
    themeMode: ThemeMode,
    dynamicColor: Boolean,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current

    var reducedMotion by remember(context) {
        mutableStateOf(readReducedMotion(context))
    }

    DisposableEffect(context) {
        val resolver = context.contentResolver
        val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                reducedMotion = readReducedMotion(context)
            }
        }
        runCatching { resolver.registerContentObserver(uri, false, observer) }
        onDispose {
            runCatching { resolver.unregisterContentObserver(observer) }
        }
    }

    val systemDark = isSystemInDarkTheme()
    val useDarkTheme = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.FOLLOW_SYSTEM -> systemDark
        ThemeMode.AUTO_NIGHT -> {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            hour < 6 || hour >= 19
        }
        ThemeMode.AUTO_BATTERY -> {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            pm?.isPowerSaveMode == true
        }
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (useDarkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        useDarkTheme -> NiagaraMonochromeDarkColors
        else -> NiagaraMonochromeLightColors
    }

    if (!view.isInEditMode) {
        DisposableEffect(view, useDarkTheme) {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !useDarkTheme
                    isAppearanceLightNavigationBars = !useDarkTheme
                }
            }
            onDispose {}
        }
    }

    CompositionLocalProvider(
        LocalReducedMotion provides reducedMotion,
        LocalDarkTheme provides useDarkTheme
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CorvynTypography,
            shapes = CorvynShapes,
            content = content
        )
    }
}

private fun readReducedMotion(context: Context): Boolean {
    val scale = runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
    }.getOrDefault(1f)
    return scale == 0f
}
