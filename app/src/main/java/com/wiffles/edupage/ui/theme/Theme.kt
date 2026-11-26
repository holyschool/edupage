package com.wiffles.edupage.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.wiffles.edupage.data.AccentColor

private val LightColorScheme = lightColorScheme(
    primary                = Primary40,
    onPrimary              = OnPrimary10,
    primaryContainer       = PrimaryContainer90,
    onPrimaryContainer     = OnPrimaryContainer10,
    secondary              = Secondary40,
    onSecondary            = OnSecondary10,
    secondaryContainer     = SecondaryContainer90,
    onSecondaryContainer   = OnSecondaryContainer10,
    tertiary               = Tertiary40,
    onTertiary             = OnTertiary10,
    tertiaryContainer      = TertiaryContainer90,
    onTertiaryContainer    = OnTertiaryContainer10,
    error                  = Error40,
    onError                = OnError10,
    errorContainer         = ErrorContainer90,
    onErrorContainer       = OnErrorContainer10,
    background             = Background99,
    onBackground           = OnBackground10,
    surface                = Surface99,
    onSurface              = OnSurface10,
    surfaceVariant         = SurfaceVariant94,
    onSurfaceVariant       = OnSurfaceVariant30,
    outline                = Outline50,
    surfaceContainerLowest = SurfaceContainerLowest,
    surfaceContainerLow    = SurfaceContainerLow,
    surfaceContainer       = SurfaceContainer,
    surfaceContainerHigh   = SurfaceContainerHigh,
    surfaceContainerHighest= SurfaceContainerHighest,
    surfaceBright          = SurfaceBrightLight,
    surfaceDim             = SurfaceDimLight,
)

private val DarkColorScheme = darkColorScheme(
    primary                = Primary80,
    onPrimary              = OnPrimary20,
    primaryContainer       = PrimaryContainer30,
    onPrimaryContainer     = OnPrimaryContainer90,
    secondary              = Secondary80,
    onSecondary            = OnSecondary20,
    secondaryContainer     = SecondaryContainer30,
    onSecondaryContainer   = OnSecondaryContainer90,
    tertiary               = Tertiary80,
    onTertiary             = OnTertiary20,
    tertiaryContainer      = TertiaryContainer30,
    onTertiaryContainer    = OnTertiaryContainer90,
    error                  = Error80,
    onError                = OnError20,
    errorContainer         = ErrorContainer30,
    onErrorContainer       = OnErrorContainer90,
    background             = Background6,
    onBackground           = OnBackground90,
    surface                = Surface6,
    onSurface              = OnSurface90,
    surfaceVariant         = SurfaceVariant17,
    onSurfaceVariant       = OnSurfaceVariant80,
    outline                = Outline60,
    surfaceContainerLowest = SurfaceContainerLowestDark,
    surfaceContainerLow    = SurfaceContainerLowDark,
    surfaceContainer       = SurfaceContainerDark,
    surfaceContainerHigh   = SurfaceContainerHighDark,
    surfaceContainerHighest= SurfaceContainerHighestDark,
    surfaceBright          = SurfaceBrightDark,
    surfaceDim             = SurfaceDimDark,
)

private val AmoledBlack = Color(0xFF000000)

/**
 * Resolves the colour scheme for the given preferences without needing a composition.
 *
 * Kept separate from [Edupage2Theme] so the home-screen widgets (which render through Glance, not
 * Compose UI) can pick up the exact same dynamic colour, accent and AMOLED choices as the app.
 */
fun buildEdupageColorScheme(
    context: Context,
    darkTheme: Boolean,
    dynamicColor: Boolean,
    amoled: Boolean,
    accent: AccentColor,
    customAccentArgb: Int?,
): ColorScheme {
    val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val baseScheme = when {
        dynamicColor && dynamicSupported -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        customAccentArgb != null -> {
            val roles = accentRolesFromArgb(customAccentArgb, darkTheme)
            val base = if (darkTheme) DarkColorScheme else LightColorScheme
            base.copy(
                primary            = roles.primary,
                onPrimary          = roles.onPrimary,
                primaryContainer   = roles.container,
                onPrimaryContainer = roles.onContainer,
            )
        }
        darkTheme -> {
            val roles = accentDarkPrimary(accent)
            DarkColorScheme.copy(
                primary            = roles.primary,
                onPrimary          = roles.onPrimary,
                primaryContainer   = roles.container,
                onPrimaryContainer = roles.onContainer,
            )
        }
        else -> {
            val roles = accentLightPrimary(accent)
            LightColorScheme.copy(
                primary            = roles.primary,
                onPrimary          = roles.onPrimary,
                primaryContainer   = roles.container,
                onPrimaryContainer = roles.onContainer,
            )
        }
    }

    return if (darkTheme && amoled) {
        baseScheme.copy(
            background             = AmoledBlack,
            surface                = AmoledBlack,
            surfaceVariant         = AmoledBlack,
            surfaceContainerLowest = AmoledBlack,
            surfaceContainerLow    = AmoledBlack,
            surfaceContainer       = AmoledBlack,
            surfaceContainerHigh   = AmoledBlack,
            surfaceContainerHighest= AmoledBlack,
        )
    } else {
        baseScheme
    }
}

@Composable
fun Edupage2Theme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,

    amoled: Boolean = false,
    accent: AccentColor = AccentColor.DEFAULT,
    customAccentArgb: Int? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = remember(context, darkTheme, dynamicColor, amoled, accent, customAccentArgb) {
        buildEdupageColorScheme(
            context = context,
            darkTheme = darkTheme,
            dynamicColor = dynamicColor,
            amoled = amoled,
            accent = accent,
            customAccentArgb = customAccentArgb,
        )
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        typography  = Typography,
        shapes      = AppShapes,
        content     = content
    )
}

