package com.avalibeyaz.notlar.worker

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.avalibeyaz.notlar.data.BackupManager
import java.util.Calendar

object AutoBackupScheduler {
    fun scheduleAutoBackup(context: Context) {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, AutoBackupReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                1001,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val calendar = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= System.currentTimeMillis()) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }

            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }

            try {
                if (canExact) {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        calendar.timeInMillis,
                        pendingIntent
                    )
                } else {
                    alarmManager.set(
                        AlarmManager.RTC_WAKEUP,
                        calendar.timeInMillis,
                        pendingIntent
                    )
                }
            } catch (_: Throwable) {
                try {
                    alarmManager.set(
                        AlarmManager.RTC_WAKEUP,
                        calendar.timeInMillis,
                        pendingIntent
                    )
                } catch (_: Throwable) {}
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun cancelAutoBackup(context: Context) {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, AutoBackupReceiver::class.java)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                1001,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pendingIntent)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun shouldTakeDailyBackup(context: Context): Boolean {
        try {
            val prefs = context.getSharedPreferences("notlar_prefs", Context.MODE_PRIVATE)
            val isAutoBackupEnabled = prefs.getBoolean("auto_backup_enabled", false)
            if (!isAutoBackupEnabled) return false

            val lastTimestamp = BackupManager.getLastBackupTimestamp(context)
            val now = System.currentTimeMillis()

            val todayCutoff = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }

            val targetCutoffTime = if (now < todayCutoff.timeInMillis) {
                todayCutoff.apply { add(Calendar.DAY_OF_YEAR, -1) }.timeInMillis
            } else {
                todayCutoff.timeInMillis
            }

            return now >= targetCutoffTime && lastTimestamp < targetCutoffTime
        } catch (e: Exception) {
            e.printStackTrace()
            return false
        }
    }
}
