package com.wiffles.edupage.ui.widgets

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.color.ColorProviders
import androidx.glance.material3.ColorProviders as MaterialColorProviders
import androidx.glance.unit.ColorProvider
import com.wiffles.edupage.data.AppPreferences
import com.wiffles.edupage.data.DarkModePreference
import com.wiffles.edupage.ui.theme.buildEdupageColorScheme

/**
 * Wraps widget content in the app's own Material theme.
 *
 * Glance defaults to the platform's baseline palette, which is why the widgets used to look
 * disconnected from the app. Resolving the scheme from [AppPreferences] keeps dynamic colour,
 * the accent presets, custom accents and AMOLED in sync with what the user picked in Settings.
 */
@Composable
fun WidgetTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val preferences = remember(context) { AppPreferences(context) }
    val darkTheme = resolveDarkTheme(context, preferences)

    GlanceTheme(
        colors = MaterialColorProviders(
            buildEdupageColorScheme(
                context = context,
                darkTheme = darkTheme,
                dynamicColor = preferences.dynamicColor,
                amoled = preferences.useAmoled,
                accent = preferences.accentColor,
                customAccentArgb = if (preferences.enhancedAppearanceEnabled) {
                    preferences.customAccentArgb
                } else {
                    null
                },
            )
        ),
        content = content,
    )
}

/** Whether the widget should render dark, honouring an explicit Light/Dark choice first. */
fun resolveDarkTheme(context: Context, preferences: AppPreferences = AppPreferences(context)): Boolean =
    when (preferences.darkMode) {
        DarkModePreference.DARK -> true
        DarkModePreference.LIGHT -> false
        DarkModePreference.SYSTEM -> isNightMode(context)
    }

fun isNightMode(context: Context): Boolean {
    val uiMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
    return uiMode == Configuration.UI_MODE_NIGHT_YES
}

/**
 * Accent role for a widget. Each widget gets its own tonal family so two widgets stacked on the
 * same home screen read as a set instead of looking duplicated.
 */
enum class WidgetTone {
    PRIMARY,
    SECONDARY,
    TERTIARY,
}

fun WidgetTone.container(colors: ColorProviders): ColorProvider = when (this) {
    WidgetTone.PRIMARY -> colors.primaryContainer
    WidgetTone.SECONDARY -> colors.secondaryContainer
    WidgetTone.TERTIARY -> colors.tertiaryContainer
}

fun WidgetTone.onContainer(colors: ColorProviders): ColorProvider = when (this) {
    WidgetTone.PRIMARY -> colors.onPrimaryContainer
    WidgetTone.SECONDARY -> colors.onSecondaryContainer
    WidgetTone.TERTIARY -> colors.onTertiaryContainer
}

fun WidgetTone.solid(colors: ColorProviders): ColorProvider = when (this) {
    WidgetTone.PRIMARY -> colors.primary
    WidgetTone.SECONDARY -> colors.secondary
    WidgetTone.TERTIARY -> colors.tertiary
}

/**
 * Colour for a subject's accent bar.
 *
 * [customArgb] wins when the subject has a colour picked in the subject editor. Otherwise this
 * mirrors `pastelPair` in the app, so the widget's bars match the avatars used on the timetable
 * screen (a vibrant variant of the same hue, tuned per light/dark).
 */
fun subjectAccent(customArgb: Int?, subject: String, darkTheme: Boolean): ColorProvider {
    val argb = customArgb ?: vibrantPastelArgb(subject, darkTheme)
    return ColorProvider(Color(argb))
}

/** Matches the vibrant half of `pastelPair` in `ui/core/cards/PastelIcon.kt`. */
fun vibrantPastelArgb(key: String, darkTheme: Boolean): Int {
    val hue = (((key.hashCode() % 360) + 360) % 360).toFloat()
    val saturation = if (darkTheme) 0.35f else 0.72f
    val value = if (darkTheme) 0.92f else 0.38f
    return android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, value))
}

/** Solid colour provider for an ARGB int, or null when there is nothing to show. */
fun accentOrNull(argb: Int?): ColorProvider? = argb?.let { ColorProvider(Color(it)) }
