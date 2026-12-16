package com.isotjs.gainly.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColors = darkColorScheme(
    primary = TealDark,
    onPrimary = OnTealDark,
    primaryContainer = TealContainerDark,
    onPrimaryContainer = OnTealContainerDark,
    secondary = SlateDark,
    onSecondary = Night,
    secondaryContainer = SlateContainerDark,
    onSecondaryContainer = Mist,
    tertiary = EmberDark,
    onTertiary = Night,
    tertiaryContainer = EmberContainerDark,
    onTertiaryContainer = EmberContainer,
    background = Night,
    onBackground = Mist,
    surface = Night,
    onSurface = Mist,
    surfaceVariant = SlateContainerDark,
    onSurfaceVariant = SlateDark,
    surfaceDim = Night,
    surfaceBright = Color(0xFF2B3532),
    surfaceContainerLowest = Night,
    surfaceContainerLow = Color(0xFF151D1B),
    surfaceContainer = Color(0xFF1A2320),
    surfaceContainerHigh = Color(0xFF252E2B),
    surfaceContainerHighest = Color(0xFF303936),
    outline = SlateDark,
    outlineVariant = Color(0xFF465650),
)

private val LightColors = lightColorScheme(
    primary = Teal,
    onPrimary = OnTeal,
    primaryContainer = TealContainer,
    onPrimaryContainer = OnTealContainer,
    secondary = Slate,
    onSecondary = OnTeal,
    secondaryContainer = SlateContainer,
    onSecondaryContainer = OnTealContainer,
    tertiary = Ember,
    onTertiary = OnTeal,
    tertiaryContainer = EmberContainer,
    onTertiaryContainer = OnTealContainer,
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = SlateContainer,
    onSurfaceVariant = Slate,
    surfaceDim = Color(0xFFE1E8E5),
    surfaceBright = Color(0xFFF8FCFA),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEFF5F2),
    surfaceContainer = Color(0xFFEAF1EE),
    surfaceContainerHigh = Color(0xFFE4ECE8),
    surfaceContainerHighest = Color(0xFFDEE7E3),
    outline = Slate,
    outlineVariant = Color(0xFFBECFC9),
)

@Composable
fun GainlyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    val expressiveShapes = Shapes(
        extraSmall = androidx.compose.material3.ShapeDefaults.ExtraSmall,
        small = androidx.compose.material3.ShapeDefaults.Small,
        medium = androidx.compose.material3.ShapeDefaults.Medium,
        large = androidx.compose.material3.ShapeDefaults.Large,
        extraLarge = androidx.compose.material3.ShapeDefaults.ExtraLarge,
        largeIncreased = androidx.compose.material3.ShapeDefaults.LargeIncreased,
        extraLargeIncreased = androidx.compose.material3.ShapeDefaults.ExtraLargeIncreased,
        extraExtraLarge = androidx.compose.material3.ShapeDefaults.ExtraExtraLarge,
    )

    val motionScheme = remember { MotionScheme.expressive() }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = motionScheme,
        shapes = expressiveShapes,
        typography = Typography,
        content = content,
    )
}
