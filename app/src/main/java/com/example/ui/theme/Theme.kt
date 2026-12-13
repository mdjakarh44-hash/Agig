package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class TallySemanticColors(
    val receivable: Color,
    val receivableContainer: Color,
    val payable: Color,
    val payableContainer: Color,
    val isDark: Boolean
)

val LocalTallyColors = staticCompositionLocalOf {
    TallySemanticColors(
        receivable = ReceivableGreenLight,
        receivableContainer = ReceivableGreenContainerLight,
        payable = PayableRedLight,
        payableContainer = PayableRedContainerLight,
        isDark = false
    )
}

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldPrimaryContainer,
    onPrimaryContainer = EmeraldOnPrimaryContainer,
    secondary = BrassSecondary,
    onSecondary = BrassOnSecondary,
    secondaryContainer = BrassSecondaryContainer,
    onSecondaryContainer = BrassOnSecondaryContainer,
    tertiary = SlateTertiary,
    onTertiary = SlateOnTertiary,
    tertiaryContainer = SlateTertiaryContainer,
    onTertiaryContainer = SlateOnTertiaryContainer,
    background = WarmIvoryBackground,
    onBackground = DeepInkText,
    surface = PureCardSurface,
    onSurface = DeepInkText,
    surfaceVariant = SoftSageSurfaceVariant,
    onSurfaceVariant = MutedInkText,
    outline = SoftBorderOutline,
    error = ErrorRedLight
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkEmeraldPrimary,
    onPrimary = DarkEmeraldOnPrimary,
    primaryContainer = DarkEmeraldContainer,
    onPrimaryContainer = DarkEmeraldOnContainer,
    secondary = DarkBrassSecondary,
    onSecondary = DarkBrassOnSecondary,
    secondaryContainer = DarkBrassContainer,
    onSecondaryContainer = DarkBrassOnContainer,
    tertiary = DarkSlateTertiary,
    onTertiary = DarkSlateOnTertiary,
    tertiaryContainer = DarkSlateContainer,
    onTertiaryContainer = DarkSlateOnContainer,
    background = ObsidianBackground,
    onBackground = ObsidianText,
    surface = ObsidianSurface,
    onSurface = ObsidianText,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = ObsidianMutedText,
    outline = ObsidianOutline,
    error = ErrorRedDark
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AmarTallyKhataTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) {
        TallySemanticColors(
            receivable = ReceivableGreenDark,
            receivableContainer = ReceivableGreenContainerDark,
            payable = PayableRedDark,
            payableContainer = PayableRedContainerDark,
            isDark = true
        )
    } else {
        TallySemanticColors(
            receivable = ReceivableGreenLight,
            receivableContainer = ReceivableGreenContainerLight,
            payable = PayableRedLight,
            payableContainer = PayableRedContainerLight,
            isDark = false
        )
    }

    CompositionLocalProvider(LocalTallyColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
