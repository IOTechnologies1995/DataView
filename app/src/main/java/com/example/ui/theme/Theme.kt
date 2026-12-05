package com.example.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DataDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = ObsidianBlack,
    primaryContainer = CyanContainerDark,
    onPrimaryContainer = IceCyan,
    secondary = SilverGray,
    onSecondary = ObsidianBlack,
    secondaryContainer = SlateContainer,
    onSecondaryContainer = PureWhite,
    tertiary = CyanBright,
    onTertiary = ObsidianBlack,
    tertiaryContainer = CyanDeep,
    onTertiaryContainer = CrispWhite,
    background = ObsidianBlack,
    onBackground = PureWhite,
    surface = CarbonSurface,
    onSurface = PureWhite,
    surfaceVariant = GraphiteElevated,
    onSurfaceVariant = MutedTechGray,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = CarbonSurface,
    surfaceContainer = GraphiteElevated,
    surfaceContainerHigh = SlateContainer,
    surfaceContainerHighest = SteelBorder,
    outline = SteelBorder,
    outlineVariant = SubtleDivider,
    error = CrispWhite,
    onError = ObsidianBlack,
    errorContainer = SlateContainer,
    onErrorContainer = NeonCyan,
    inverseSurface = PureWhite,
    inverseOnSurface = ObsidianBlack,
    inversePrimary = CyanMid
)

val DataShapes = Shapes(
    extraSmall = CutCornerShape(topEnd = 4.dp, bottomStart = 4.dp),
    small = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
    medium = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp),
    large = RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomEnd = 4.dp, bottomStart = 16.dp),
    extraLarge = CutCornerShape(topEnd = 18.dp, bottomStart = 18.dp)
)

@Composable
fun DataTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DataDarkColorScheme,
        typography = DataTypography,
        shapes = DataShapes,
        content = content
    )
}
