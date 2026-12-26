package com.wiffles.edupage.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.wiffles.edupage.R

/** Launcher icons selectable from Appearance → App icon. */
enum class AppIcon(
    val key: String,
    val labelRes: Int,
    val backgroundColor: Int,
    val aliasClass: String,
) {
    CLASSIC(
        key = "classic",
        labelRes = R.string.app_icon_classic,
        backgroundColor = 0xFF010202.toInt(),
        aliasClass = "com.wiffles.edupage.LauncherIconClassic",
    ),
    PASTEL_BLUE(
        key = "pastel_blue",
        labelRes = R.string.app_icon_pastel_blue,
        backgroundColor = 0xFF7FA7E0.toInt(),
        aliasClass = "com.wiffles.edupage.LauncherIconPastelBlue",
    ),
    PASTEL_MINT(
        key = "pastel_mint",
        labelRes = R.string.app_icon_pastel_mint,
        backgroundColor = 0xFF7CC5B0.toInt(),
        aliasClass = "com.wiffles.edupage.LauncherIconPastelMint",
    ),
    PASTEL_GREEN(
        key = "pastel_green",
        labelRes = R.string.app_icon_pastel_green,
        backgroundColor = 0xFF8DC48D.toInt(),
        aliasClass = "com.wiffles.edupage.LauncherIconPastelGreen",
    ),
    PASTEL_LEMON(
        key = "pastel_lemon",
        labelRes = R.string.app_icon_pastel_lemon,
        backgroundColor = 0xFFE2C46F.toInt(),
        aliasClass = "com.wiffles.edupage.LauncherIconPastelLemon",
    ),
    PASTEL_PEACH(
        key = "pastel_peach",
        labelRes = R.string.app_icon_pastel_peach,
        backgroundColor = 0xFFEFA07C.toInt(),
        aliasClass = "com.wiffles.edupage.LauncherIconPastelPeach",
    ),
    PASTEL_CORAL(
        key = "pastel_coral",
        labelRes = R.string.app_icon_pastel_coral,
        backgroundColor = 0xFFEC8880.toInt(),
        aliasClass = "com.wiffles.edupage.LauncherIconPastelCoral",
    ),
    PASTEL_ROSE(
        key = "pastel_rose",
        labelRes = R.string.app_icon_pastel_rose,
        backgroundColor = 0xFFE48FAF.toInt(),
        aliasClass = "com.wiffles.edupage.LauncherIconPastelRose",
    ),
    PASTEL_LAVENDER(
        key = "pastel_lavender",
        labelRes = R.string.app_icon_pastel_lavender,
        backgroundColor = 0xFFA69BE0.toInt(),
        aliasClass = "com.wiffles.edupage.LauncherIconPastelLavender",
    ),
    PASTEL_SKY(
        key = "pastel_sky",
        labelRes = R.string.app_icon_pastel_sky,
        backgroundColor = 0xFF7BC4E0.toInt(),
        aliasClass = "com.wiffles.edupage.LauncherIconPastelSky",
    ),
    PASTEL_LILAC(
        key = "pastel_lilac",
        labelRes = R.string.app_icon_pastel_lilac,
        backgroundColor = 0xFFBF96DC.toInt(),
        aliasClass = "com.wiffles.edupage.LauncherIconPastelLilac",
    );

    val isPastel: Boolean get() = this != CLASSIC

    companion object {
        val DEFAULT = CLASSIC
        val PASTEL: List<AppIcon> get() = entries.filter { it.isPastel }
        fun fromKey(key: String?): AppIcon = entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}

/** Switches the enabled launcher activity-alias to the chosen app icon. */
object AppIconManager {
    fun apply(context: Context, selected: AppIcon) {
        val pm = context.packageManager
        val packageName = context.packageName
        AppIcon.entries.forEach { icon ->
            val component = ComponentName(packageName, icon.aliasClass)
            val current = runCatching {
                pm.getComponentEnabledSetting(component)
            }.getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            val enabledNow = when (current) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED -> false
                // The manifest enables the classic alias by default and disables the rest.
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> icon == AppIcon.CLASSIC
                else -> false
            }
            val shouldEnable = icon == selected
            if (enabledNow != shouldEnable) {
                runCatching {
                    pm.setComponentEnabledSetting(
                        component,
                        if (shouldEnable) {
                            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                        } else {
                            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                        },
                        PackageManager.DONT_KILL_APP,
                    )
                }
            }
        }
    }
}
