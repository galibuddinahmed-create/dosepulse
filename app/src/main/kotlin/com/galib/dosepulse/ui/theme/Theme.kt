package com.galib.dosepulse.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val TrueOledColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = EmeraldOnContainer,
    secondary = AmberSecondary,
    onSecondary = AmberOnSecondary,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = AmberOnContainer,
    tertiary = SkyTertiary,
    onTertiary = SkyOnTertiary,
    tertiaryContainer = SkyContainer,
    onTertiaryContainer = SkyOnContainer,
    error = RoseError,
    onError = RoseOnError,
    errorContainer = RoseContainer,
    onErrorContainer = RoseOnContainer,
    background = OledBlack,
    onBackground = OledOnSurface,
    surface = OledBlack,
    onSurface = OledOnSurface,
    surfaceVariant = OledSurface,
    onSurfaceVariant = OledOnSurfaceVariant,
    surfaceContainerLowest = OledBlack,
    surfaceContainerLow = OledSurfaceLow,
    surfaceContainer = OledSurface,
    surfaceContainerHigh = OledSurfaceHigh,
    surfaceContainerHighest = OledSurfaceHighest,
    outline = OledOutline,
    outlineVariant = OledOutlineVariant,
    scrim = OledBlack
)

@Composable
fun DosePulseTheme(
    dynamicAccent: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = if (dynamicAccent && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        // Material You dynamic accents while strictly enforcing true #000000 OLED black surfaces.
        dynamicDarkColorScheme(context).copy(
            background = OledBlack,
            surface = OledBlack,
            surfaceContainerLowest = OledBlack,
            surfaceContainerLow = OledSurfaceLow,
            surfaceContainer = OledSurface,
            surfaceContainerHigh = OledSurfaceHigh,
            surfaceContainerHighest = OledSurfaceHighest,
            outlineVariant = OledOutlineVariant,
            scrim = OledBlack
        )
    } else {
        TrueOledColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = DosePulseTypography,
        content = content
    )
}
