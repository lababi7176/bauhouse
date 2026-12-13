package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = SagePrimary,
    onPrimary = OnSagePrimary,
    primaryContainer = SagePrimaryContainer,
    onPrimaryContainer = OnSagePrimaryContainer,
    secondary = TerracottaSecondary,
    onSecondary = OnTerracottaSecondary,
    secondaryContainer = TerracottaContainer,
    onSecondaryContainer = OnTerracottaContainer,
    tertiary = WarmOchreTertiary,
    onTertiary = OnWarmOchreTertiary,
    tertiaryContainer = WarmOchreContainer,
    onTertiaryContainer = OnWarmOchreContainer,
    background = CreamBackground,
    onBackground = AnthraciteText,
    surface = CreamSurface,
    onSurface = AnthraciteText,
    surfaceVariant = CreamSurfaceMedium,
    onSurfaceVariant = AnthraciteSecondary,
    surfaceContainerLowest = PureWarmWhite,
    surfaceContainerLow = CreamSurfaceLow,
    surfaceContainer = CreamSurfaceMedium,
    surfaceContainerHigh = CreamSurfaceHigh,
    outline = WarmOutline,
    outlineVariant = WarmOutlineVariant,
    error = AlertRed,
    onError = OnSagePrimary,
    errorContainer = AlertRedContainer,
    onErrorContainer = OnAlertRedContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkSagePrimary,
    onPrimary = DarkOnSagePrimary,
    primaryContainer = DarkSageContainer,
    onPrimaryContainer = DarkOnSageContainer,
    secondary = DarkTerracotta,
    onSecondary = OnTerracottaContainer,
    secondaryContainer = ColorTokens.DarkTerracottaContainer,
    onSecondaryContainer = TerracottaContainer,
    tertiary = WarmOchreContainer,
    onTertiary = OnWarmOchreContainer,
    background = DarkBotanicalBg,
    onBackground = DarkCreamText,
    surface = DarkBotanicalSurface,
    onSurface = DarkCreamText,
    surfaceVariant = DarkBotanicalSurfaceHigh,
    onSurfaceVariant = DarkMutedText,
    surfaceContainerLowest = DarkBotanicalBg,
    surfaceContainerLow = DarkBotanicalSurface,
    surfaceContainer = DarkBotanicalSurfaceHigh,
    outline = DarkMutedText,
    error = AlertRedContainer,
    onError = OnAlertRedContainer
)

private object ColorTokens {
    val DarkTerracottaContainer = androidx.compose.ui.graphics.Color(0xFF4F2A16)
}

val BauHouseShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun BauHouseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = BauHouseShapes,
        content = content
    )
}
