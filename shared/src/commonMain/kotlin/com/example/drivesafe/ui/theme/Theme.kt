package com.example.drivesafe.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DriveSafeColors =
    lightColorScheme(
        primary = BrandBlue,
        onPrimary = Color.White,
        primaryContainer = Color(0xFFD7E3FF),
        onPrimaryContainer = Color(0xFF002C64),
        secondary = BrandDeep,
        secondaryContainer = Color(0xFFE3EDFC),
        onSecondaryContainer = BrandDeep,
        background = PageBackground,
        onBackground = Ink,
        surface = Color.White,
        onSurface = Ink,
        surfaceVariant = SurfaceSoft,
        onSurfaceVariant = Muted,
        outline = Outline,
        error = Danger,
    )

@Composable
fun DriveSafeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DriveSafeColors,
        typography = driveSafeTypography(),
        shapes =
            Shapes(
                small = RoundedCornerShape(8.dp),
                medium = RoundedCornerShape(12.dp),
                large = RoundedCornerShape(16.dp),
            ),
        content = content,
    )
}
