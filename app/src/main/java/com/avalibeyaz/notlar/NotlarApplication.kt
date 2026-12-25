package com.avalibeyaz.notlar

import android.app.Application
import com.avalibeyaz.notlar.ui.ThemeManager

class NotlarApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val mode = ThemeManager.getThemeMode(this)
        ThemeManager.applyNightMode(mode)
        ThemeManager.updateLauncherAlias(this, mode)
    }
}
