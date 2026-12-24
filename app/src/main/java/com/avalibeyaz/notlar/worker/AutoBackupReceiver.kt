package com.avalibeyaz.notlar.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.avalibeyaz.notlar.data.BackupManager

class AutoBackupReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = context.getSharedPreferences("notlar_prefs", Context.MODE_PRIVATE)
        val isAutoBackupEnabled = prefs.getBoolean("auto_backup_enabled", false)
        if (isAutoBackupEnabled) {
            if (AutoBackupScheduler.shouldTakeDailyBackup(context)) {
                BackupManager.performBackup(context, null)
            }
            AutoBackupScheduler.scheduleAutoBackup(context)
        }
    }
}
