package com.avalibeyaz.notlar.ui

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.util.TypedValue
import androidx.annotation.AttrRes
import androidx.annotation.ColorInt
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import com.avalibeyaz.notlar.R

/**
 * App theme choices. [value] is what gets stored in SharedPreferences
 * (same numbers as before, so existing installs keep their selection).
 */
enum class ThemeMode(val value: Int) {
    SYSTEM(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM),
    LIGHT(AppCompatDelegate.MODE_NIGHT_NO),
    DARK(AppCompatDelegate.MODE_NIGHT_YES),
    OLED(4);

    /** The AppCompat night mode this theme maps to. OLED is a dark variant. */
    val nightMode: Int
        get() = if (this == OLED) AppCompatDelegate.MODE_NIGHT_YES else value

    companion object {
        fun fromValue(value: Int): ThemeMode = entries.firstOrNull { it.value == value } ?: SYSTEM
    }
}

object ThemeManager {

    const val PREFS_NAME = "notlar_prefs"
    const val KEY_THEME_MODE = "theme_mode"

    fun getThemeMode(context: Context): ThemeMode {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return ThemeMode.fromValue(prefs.getInt(KEY_THEME_MODE, ThemeMode.SYSTEM.value))
    }

    fun isOled(context: Context): Boolean = getThemeMode(context) == ThemeMode.OLED

    fun isDark(context: Context): Boolean {
        val nightMask = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return isOled(context) || nightMask == Configuration.UI_MODE_NIGHT_YES
    }

    fun applyNightMode(mode: ThemeMode) {
        AppCompatDelegate.setDefaultNightMode(mode.nightMode)
    }

    /** Call before super.onCreate(): sets night mode, activity theme, and updates launcher alias. */
    fun applySavedTheme(activity: Activity) {
        val mode = getThemeMode(activity)
        applyNightMode(mode)
        if (mode == ThemeMode.OLED) {
            activity.setTheme(R.style.Theme_Notlar_Oled)
        } else {
            activity.setTheme(R.style.Theme_Notlar)
        }
        updateLauncherAlias(activity, mode)
    }

    /** Updates the active launcher component alias in PackageManager so the Android OS
     * draws the exact window background color for cold launch before process start. */
    fun updateLauncherAlias(context: Context, mode: ThemeMode) {
        try {
            val pm = context.packageManager
            val pkg = context.packageName

            val aliases = mapOf(
                ThemeMode.SYSTEM to ComponentName(pkg, "$pkg.SplashActivitySystem"),
                ThemeMode.LIGHT to ComponentName(pkg, "$pkg.SplashActivityLight"),
                ThemeMode.DARK to ComponentName(pkg, "$pkg.SplashActivityDark"),
                ThemeMode.OLED to ComponentName(pkg, "$pkg.SplashActivityOled")
            )

            val target = aliases[mode] ?: aliases[ThemeMode.SYSTEM]!!

            aliases.values.forEach { alias ->
                val state = if (alias == target) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                } else {
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                }
                if (pm.getComponentEnabledSetting(alias) != state) {
                    pm.setComponentEnabledSetting(
                        alias,
                        state,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
        } catch (_: Exception) {}
    }

    /** Returns the exact splash background color for the user's selected theme mode. */
    @ColorInt
    fun getSplashBackgroundColor(context: Context): Int {
        val mode = getThemeMode(context)
        return when (mode) {
            ThemeMode.LIGHT -> ContextCompat.getColor(context, R.color.splash_bg_light)
            ThemeMode.DARK -> ContextCompat.getColor(context, R.color.splash_bg_dark)
            ThemeMode.OLED -> ContextCompat.getColor(context, R.color.splash_bg_oled)
            ThemeMode.SYSTEM -> {
                val nightMask = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                if (nightMask == Configuration.UI_MODE_NIGHT_YES) {
                    ContextCompat.getColor(context, R.color.splash_bg_dark)
                } else {
                    ContextCompat.getColor(context, R.color.splash_bg_light)
                }
            }
        }
    }

    /** Resolves a theme color attribute (e.g. R.attr.bubbleText) for the given context. */
    @ColorInt
    fun themeColor(context: Context, @AttrRes attr: Int): Int {
        val tv = TypedValue()
        context.theme.resolveAttribute(attr, tv, true)
        return if (tv.type >= TypedValue.TYPE_FIRST_COLOR_INT && tv.type <= TypedValue.TYPE_LAST_COLOR_INT) {
            tv.data
        } else {
            ContextCompat.getColor(context, tv.resourceId)
        }
    }
}
