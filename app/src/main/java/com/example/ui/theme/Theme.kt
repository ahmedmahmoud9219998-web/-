package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val ColorSurfaceVariantLight = androidx.compose.ui.graphics.Color(0xFFECEFE9)

private val LightColors = lightColorScheme(
    primary = ObsidianInk,
    onPrimary = PureWhite,
    primaryContainer = ObsidianCard,
    onPrimaryContainer = PureWhite,
    secondary = ElectricLime,
    onSecondary = OnElectricLime,
    secondaryContainer = ElectricLimeContainer,
    onSecondaryContainer = ObsidianInk,
    tertiary = EmeraldRoute,
    onTertiary = PureWhite,
    tertiaryContainer = EmeraldSoft,
    onTertiaryContainer = EmeraldDark,
    error = DropoffCoral,
    onError = PureWhite,
    errorContainer = DropoffCoralSoft,
    onErrorContainer = DropoffCoral,
    background = MistBackground,
    onBackground = ObsidianInk,
    surface = PureWhite,
    onSurface = ObsidianInk,
    surfaceVariant = ColorSurfaceVariantLight,
    onSurfaceVariant = SlateMuted,
    outline = SlateOutline,
    outlineVariant = SlateDivider
)

private val DarkColors = darkColorScheme(
    primary = ElectricLime,
    onPrimary = OnElectricLime,
    primaryContainer = ObsidianCard,
    onPrimaryContainer = ElectricLime,
    secondary = EmeraldRoute,
    onSecondary = ObsidianInk,
    secondaryContainer = ObsidianSurface,
    onSecondaryContainer = DarkTextPrimary,
    tertiary = TripBlue,
    onTertiary = PureWhite,
    error = DropoffCoral,
    onError = PureWhite,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = ObsidianSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = DarkTextSecondary,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorder
)

val MasarShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun MasarTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MasarTypography,
            shapes = MasarShapes,
            content = content
        )
    }
}
