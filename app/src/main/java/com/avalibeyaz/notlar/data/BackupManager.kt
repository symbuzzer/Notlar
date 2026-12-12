package com.avalibeyaz.notlar.data

import android.content.Context
import android.text.format.DateFormat
import androidx.core.content.edit
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BackupManager {
    private const val PREFS_NAME = "notlar_prefs"
    private const val KEY_LAST_BACKUP_TIMESTAMP = "last_backup_timestamp"

    fun getLastBackupTimestamp(context: Context): Long {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getLong(KEY_LAST_BACKUP_TIMESTAMP, -1L)
    }

    fun setLastBackupTimestamp(context: Context, timestamp: Long = System.currentTimeMillis()) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit {
            putLong(KEY_LAST_BACKUP_TIMESTAMP, timestamp)
        }
    }

    fun getLastBackupDateFormatted(context: Context): String? {
        val timestamp = getLastBackupTimestamp(context)
        if (timestamp <= 0L) return null

        val date = Date(timestamp)
        val dateFormat = SimpleDateFormat("d MMMM yyyy", Locale.getDefault())
        val is24Hour = DateFormat.is24HourFormat(context)
        val timePattern = if (is24Hour) "HH:mm" else "h:mm a"
        val timeFormat = SimpleDateFormat(timePattern, Locale.getDefault())

        return "${dateFormat.format(date)} ${timeFormat.format(date)}"
    }
}
