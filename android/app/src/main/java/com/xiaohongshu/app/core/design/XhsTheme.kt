package com.xiaohongshu.app.core.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val XhsLightColors = lightColorScheme(
    primary = XhsColor.Red,
    onPrimary = Color.White,
    background = XhsColor.Bg,
    onBackground = XhsColor.Text1,
    surface = XhsColor.Bg,
    onSurface = XhsColor.Text1,
    surfaceVariant = XhsColor.BgGray,
    onSurfaceVariant = XhsColor.Text2,
    outline = XhsColor.Divider,
    error = XhsColor.Error,
    onError = Color.White,
)

private val XhsShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(Dimens.radiusCard),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(Dimens.radiusSheet),
    large = androidx.compose.foundation.shape.RoundedCornerShape(Dimens.radiusSheet),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(Dimens.radiusSheet),
)

private val XhsTypography = Typography(
    titleLarge = XhsType.pageTitle,
    titleMedium = XhsType.sectionTitle,
    bodyLarge = XhsType.body,
    bodyMedium = XhsType.listTitle,
    labelLarge = XhsType.buttonLabel,
    labelMedium = XhsType.meta,
)

val LocalXhsDark = staticCompositionLocalOf { false }

val LocalXhsScrimVisible = staticCompositionLocalOf { false }

val LocalXhsImmersive = staticCompositionLocalOf { false }

@Composable
fun XhsTheme(
    dark: Boolean = false,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalXhsDark provides dark,
        LocalContentColor provides if (dark) Color.White else XhsColor.Text1,
    ) {
        MaterialTheme(
            colorScheme = XhsLightColors,
            typography = XhsTypography,
            shapes = XhsShapes,
            content = content,
        )
    }
}

object XhsColors {
    val divider: Color
        @Composable @ReadOnlyComposable
        get() = if (LocalXhsDark.current) Color(0xFF2A2A2A) else XhsColor.Divider

    val bg: Color
        @Composable @ReadOnlyComposable
        get() = if (LocalXhsDark.current) XhsColor.Black else XhsColor.Bg

    val text1: Color
        @Composable @ReadOnlyComposable
        get() = if (LocalXhsDark.current) XhsColor.Text1Dark else XhsColor.Text1

    val text2: Color
        @Composable @ReadOnlyComposable
        get() = if (LocalXhsDark.current) XhsColor.Text2Dark else XhsColor.Text2

    val text3: Color
        @Composable @ReadOnlyComposable
        get() = if (LocalXhsDark.current) XhsColor.Text3Dark else XhsColor.Text3

    val barSurface: Color
        @Composable @ReadOnlyComposable
        get() = if (LocalXhsDark.current) XhsColor.Dark else XhsColor.Bg

    val pillSurface: Color
        @Composable @ReadOnlyComposable
        get() = if (LocalXhsDark.current) Color(0x33FFFFFF) else XhsColor.BgGray
}

val ZeroDp: Dp = 0.dp

fun TextStyle.on(color: Color): TextStyle = copy(color = color)
