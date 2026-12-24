package com.avalibeyaz.notlar.data

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.format.DateFormat
import androidx.core.content.edit
import com.avalibeyaz.notlar.db.NotesDatabaseHelper
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.EncryptionMethod
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BackupManager {
    private const val PREFS_NAME = "notlar_prefs"
    private const val KEY_LAST_BACKUP_TIMESTAMP = "last_backup_timestamp"

    @Volatile
    private var isBackupInProgress = false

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

    fun restorePreferencesFromFile(context: Context, prefsFile: File) {
        if (!prefsFile.exists()) return
        try {
            val factory = org.xmlpull.v1.XmlPullParserFactory.newInstance()
            val parser = factory.newPullParser()
            parser.setInput(prefsFile.inputStream(), "UTF-8")

            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val editor = prefs.edit()

            var eventType = parser.eventType
            while (eventType != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
                if (eventType == org.xmlpull.v1.XmlPullParser.START_TAG) {
                    val currentTag = parser.name
                    val nameAttr = parser.getAttributeValue(null, "name")
                    val valueAttr = parser.getAttributeValue(null, "value")

                    if (nameAttr != null) {
                        when (currentTag) {
                            "string" -> {
                                val text = parser.nextText()
                                editor.putString(nameAttr, text)
                            }
                            "int" -> {
                                val valStr = valueAttr ?: parser.nextText()
                                valStr.toIntOrNull()?.let { editor.putInt(nameAttr, it) }
                            }
                            "long" -> {
                                val valStr = valueAttr ?: parser.nextText()
                                valStr.toLongOrNull()?.let { editor.putLong(nameAttr, it) }
                            }
                            "boolean" -> {
                                val valStr = valueAttr ?: parser.nextText()
                                val valBool = valStr.toBooleanStrictOrNull() ?: valStr.equals("true", ignoreCase = true)
                                editor.putBoolean(nameAttr, valBool)
                            }
                            "float" -> {
                                val valStr = valueAttr ?: parser.nextText()
                                valStr.toFloatOrNull()?.let { editor.putFloat(nameAttr, it) }
                            }
                        }
                    }
                }
                eventType = parser.next()
            }
            editor.commit()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun performBackup(context: Context, password: String?): Boolean {
        synchronized(this) {
            if (isBackupInProgress) return false
            isBackupInProgress = true
        }

        try {
            val dbFile = context.getDatabasePath("notlar.db")
            if (!dbFile.exists()) {
                return false
            }

            val timeStr = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val fileName = "notlar_$timeStr.not"

            val cacheDir = context.cacheDir
            val tempZipFile = File.createTempFile("backup_", ".zip", cacheDir)
            val innerZipFile = File.createTempFile("backup_inner_", ".zip", cacheDir)

            try {
                val innerZip = ZipFile(innerZipFile)
                val innerParameters = ZipParameters()

                innerParameters.fileNameInZip = "notlar.db"
                innerZip.addFile(dbFile, innerParameters)

                val prefsFile = File(context.applicationInfo.dataDir, "shared_prefs/notlar_prefs.xml")
                if (prefsFile.exists()) {
                    innerParameters.fileNameInZip = "shared_prefs/notlar_prefs.xml"
                    innerZip.addFile(prefsFile, innerParameters)
                }

                val dbHelper = NotesDatabaseHelper(context)
                val allNotes = dbHelper.getAllNotes()
                val referencedFileNames = mutableSetOf<String>()
                for (note in allNotes) {
                    val mUri = note.mediaUri
                    if (!mUri.isNullOrBlank()) {
                        try {
                            if (mUri.startsWith("file://")) {
                                val path = android.net.Uri.parse(mUri).path
                                if (path != null) {
                                    val f = File(path)
                                    if (f.exists()) referencedFileNames.add(f.name)
                                }
                            } else if (mUri.startsWith("/")) {
                                val f = File(mUri)
                                if (f.exists()) referencedFileNames.add(f.name)
                            } else {
                                referencedFileNames.add(mUri)
                            }
                        } catch (_: Exception) {}
                    }
                    val fName = note.fileName
                    if (!fName.isNullOrBlank()) {
                        referencedFileNames.add(fName)
                    }
                }

                val filesFolder = context.filesDir
                if (filesFolder.exists() && filesFolder.isDirectory) {
                    filesFolder.listFiles()?.forEach { file ->
                        if (file.isFile && referencedFileNames.contains(file.name)) {
                            innerParameters.fileNameInZip = "files/${file.name}"
                            innerZip.addFile(file, innerParameters)
                        }
                    }
                }

                if (!password.isNullOrEmpty()) {
                    val outerZip = ZipFile(tempZipFile, password.toCharArray())
                    val outerParameters = ZipParameters().apply {
                        encryptionMethod = EncryptionMethod.AES
                        aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
                        isEncryptFiles = true
                        fileNameInZip = "payload.zip"
                    }
                    outerZip.addFile(innerZipFile, outerParameters)
                } else {
                    val outerZip = ZipFile(tempZipFile)
                    val outerParameters = ZipParameters().apply {
                        fileNameInZip = "payload.zip"
                    }
                    outerZip.addFile(innerZipFile, outerParameters)
                }
            } finally {
                innerZipFile.delete()
            }

            val saved: Boolean
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        tempZipFile.inputStream().use { inputStream ->
                            inputStream.copyTo(out)
                        }
                    }
                    saved = true
                } else {
                    saved = false
                }
            } else {
                val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (!downloadsDir.exists()) downloadsDir.mkdirs()
                val destFile = File(downloadsDir, fileName)
                tempZipFile.copyTo(destFile, overwrite = true)
                saved = true
            }

            tempZipFile.delete()

            if (saved) {
                setLastBackupTimestamp(context)
            }
            return saved
        } catch (e: Exception) {
            e.printStackTrace()
            return false
        } finally {
            synchronized(this) {
                isBackupInProgress = false
            }
        }
    }
}
