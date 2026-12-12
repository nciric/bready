package org.kaziprst.bready.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = WarmCrustDark,
    onPrimary = OnCrustDark,
    primaryContainer = CrustContainerDark,
    onPrimaryContainer = OnCrustContainerDark,
    secondary = WheatDark,
    onSecondary = OnCrustDark,
    secondaryContainer = WheatContainerDark,
    onSecondaryContainer = OnWheatContainerDark,
    tertiary = SageDark,
    onTertiary = OnCrustDark,
    tertiaryContainer = SageContainerDark,
    onTertiaryContainer = OnSageContainerDark,
    background = DarkRyeBackground,
    onBackground = CreamInk,
    surface = DarkRyeSurface,
    onSurface = CreamInk,
    surfaceVariant = DarkRyeSurfaceHigh,
    onSurfaceVariant = MutedCreamInk,
    outline = DarkOutline
)

private val LightColorScheme = lightColorScheme(
    primary = CrustBrown,
    onPrimary = OnCrustWhite,
    primaryContainer = CrustContainerLight,
    onPrimaryContainer = OnCrustContainerLight,
    secondary = WheatGold,
    onSecondary = OnCrustWhite,
    secondaryContainer = WheatContainerLight,
    onSecondaryContainer = OnWheatContainerLight,
    tertiary = SageHerb,
    onTertiary = OnCrustWhite,
    tertiaryContainer = SageContainerLight,
    onTertiaryContainer = OnSageContainerLight,
    background = FlourCream,
    onBackground = DarkInk,
    surface = WarmSurface,
    onSurface = DarkInk,
    surfaceVariant = WarmSurfaceHigh,
    onSurfaceVariant = MutedInk,
    outline = WarmOutline
)

@Composable
fun BreadyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
