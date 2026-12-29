package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

/** The paint pots. Teal and orange belong to the logo and are not here on purpose. */
object RoomPaint {
    val Marigold = Color(0xFFFFC22E)
    val Maroon = Color(0xFF5A1230)
    val Tomato = Color(0xFFE4402B)
    /** Tomato behind small white letters, dark enough to read (5.3 to 1). */
    val TomatoDeep = Color(0xFFC93420)
    val Sky = Color(0xFF8FD0EA)
    val White = Color(0xFFFFFFFF)
    val Ink = Color(0xFF3A0A1E)
}

/** Colours the Material roles have no name for. */
@Immutable
data class RoomColors(
    /** The full-width band that carries whatever is happening now. */
    val band: Color,
    val onBand: Color,
    val bandAction: Color,
    val onBandAction: Color,
    val track: Color,
    val dark: Boolean
)

private val DayColors = RoomColors(
    band = RoomPaint.Maroon, onBand = Color.White,
    bandAction = RoomPaint.Marigold, onBandAction = RoomPaint.Ink,
    track = Color(0xFFF3DDE2), dark = false
)
private val NightColors = RoomColors(
    band = RoomPaint.Marigold, onBand = RoomPaint.Ink,
    bandAction = RoomPaint.Maroon, onBandAction = Color.White,
    track = Color(0xFF6A3044), dark = true
)

val LocalRoomColors = staticCompositionLocalOf { DayColors }

private val DayScheme = lightColorScheme(
    primary = RoomPaint.Maroon,
    onPrimary = Color.White,
    primaryContainer = RoomPaint.Tomato,
    onPrimaryContainer = Color.White,
    secondary = RoomPaint.Maroon,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE3A0),
    onSecondaryContainer = RoomPaint.Ink,
    tertiary = Color(0xFF1F5F7A),
    onTertiary = Color.White,
    tertiaryContainer = RoomPaint.Sky,
    onTertiaryContainer = RoomPaint.Ink,
    background = RoomPaint.Marigold,
    onBackground = RoomPaint.Ink,
    surface = Color.White,
    onSurface = RoomPaint.Ink,
    surfaceVariant = Color(0xFFFBEDEF),
    onSurfaceVariant = Color(0xFF6E3A4C),
    surfaceTint = Color.White,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFF3DDE2),
    outline = Color(0xFF8A5C6B),
    outlineVariant = Color(0xFFEBD3D9),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD5),
    onErrorContainer = Color(0xFF5F1009)
)

private val NightScheme = darkColorScheme(
    primary = RoomPaint.Marigold,
    onPrimary = RoomPaint.Ink,
    primaryContainer = RoomPaint.Marigold,
    onPrimaryContainer = RoomPaint.Ink,
    secondary = RoomPaint.Marigold,
    onSecondary = RoomPaint.Ink,
    secondaryContainer = Color(0xFF6A3044),
    onSecondaryContainer = Color(0xFFFFF1DC),
    tertiary = RoomPaint.Sky,
    onTertiary = RoomPaint.Ink,
    tertiaryContainer = Color(0xFF2F5668),
    onTertiaryContainer = Color.White,
    background = Color(0xFF2A0716),
    onBackground = Color(0xFFFFF1DC),
    surface = Color(0xFF451227),
    onSurface = Color(0xFFFFF1DC),
    surfaceVariant = Color(0xFF55203A),
    onSurfaceVariant = Color(0xFFE3BFC8),
    surfaceTint = Color(0xFF451227),
    surfaceContainerLowest = Color(0xFF2A0716),
    surfaceContainerLow = Color(0xFF3A0D20),
    surfaceContainer = Color(0xFF451227),
    surfaceContainerHigh = Color(0xFF55203A),
    surfaceContainerHighest = Color(0xFF6A3044),
    outline = Color(0xFFB98796),
    outlineVariant = Color(0xFF6A3044),
    error = Color(0xFFFFB4A8),
    onError = Color(0xFF5F1009),
    errorContainer = Color(0xFF7A1C13),
    onErrorContainer = Color(0xFFFFDAD5)
)

/** Signs and titles only. It has one weight, so never ask it for bold. */
val SignFont = FontFamily(Font(R.font.room_display))

val RoomTextFont = FontFamily(
    Font(R.font.room_text_regular, FontWeight.Normal),
    Font(R.font.room_text_medium, FontWeight.Medium),
    Font(R.font.room_text_semibold, FontWeight.SemiBold),
    Font(R.font.room_text_bold, FontWeight.Bold)
)

private fun sign(size: TextUnit, line: TextUnit) =
    TextStyle(fontFamily = SignFont, fontWeight = FontWeight.Normal, fontSize = size, lineHeight = line)

private fun text(size: TextUnit, line: TextUnit, weight: FontWeight) =
    TextStyle(fontFamily = RoomTextFont, fontWeight = weight, fontSize = size, lineHeight = line)

private val RoomTypography = Typography(
    displayLarge = sign(40.sp, 46.sp),
    displayMedium = sign(32.sp, 38.sp),
    displaySmall = sign(28.sp, 34.sp),
    headlineLarge = sign(26.sp, 32.sp),
    headlineMedium = sign(22.sp, 28.sp),
    headlineSmall = sign(19.sp, 26.sp),
    titleLarge = sign(18.sp, 24.sp),
    titleMedium = text(16.sp, 22.sp, FontWeight.SemiBold),
    titleSmall = text(15.sp, 20.sp, FontWeight.SemiBold),
    bodyLarge = text(16.sp, 24.sp, FontWeight.Normal),
    bodyMedium = text(15.sp, 21.sp, FontWeight.Normal),
    bodySmall = text(14.sp, 19.sp, FontWeight.Normal),
    labelLarge = text(16.sp, 20.sp, FontWeight.SemiBold),
    labelMedium = text(13.sp, 17.sp, FontWeight.SemiBold),
    labelSmall = text(12.sp, 16.sp, FontWeight.Medium)
)

/** Cut card and board, so corners are barely eased. Nothing here is a pill except the tab marker. */
private val RoomShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(3.dp),
    medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(6.dp),
    extraLarge = RoundedCornerShape(8.dp)
)

@Composable
fun RoomTheme(dark: Boolean, content: @Composable () -> Unit) {
    val scheme = if (dark) NightScheme else DayScheme
    MaterialTheme(colorScheme = scheme, typography = RoomTypography, shapes = RoomShapes) {
        CompositionLocalProvider(
            LocalRoomColors provides if (dark) NightColors else DayColors,
            LocalContentColor provides scheme.onBackground,
            content = content
        )
    }
}
