package com.avalibeyaz.notlar.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.avalibeyaz.notlar.model.Note

class NotesDatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "notlar.db"
        private const val DATABASE_VERSION = 4

        private const val TABLE_NOTES = "notes"
        private const val COLUMN_ID = "id"
        private const val COLUMN_CONTENT = "content"
        private const val COLUMN_TIMESTAMP = "timestamp"
        private const val COLUMN_TYPE = "type"
        private const val COLUMN_MEDIA_URI = "media_uri"
        private const val COLUMN_FILE_NAME = "file_name"
        private const val COLUMN_FILE_SIZE = "file_size"
        private const val COLUMN_IS_VOICE_RECORDING = "is_voice_recording"
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createTable = ("CREATE TABLE " + TABLE_NOTES + " ("
                + COLUMN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COLUMN_CONTENT + " TEXT NOT NULL, "
                + COLUMN_TIMESTAMP + " INTEGER NOT NULL, "
                + COLUMN_TYPE + " TEXT DEFAULT '${Note.TYPE_TEXT}', "
                + COLUMN_MEDIA_URI + " TEXT, "
                + COLUMN_FILE_NAME + " TEXT, "
                + COLUMN_FILE_SIZE + " INTEGER, "
                + COLUMN_IS_VOICE_RECORDING + " INTEGER DEFAULT 0" + ")")
        db.execSQL(createTable)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE $TABLE_NOTES ADD COLUMN $COLUMN_TYPE TEXT DEFAULT '${Note.TYPE_TEXT}'")
            db.execSQL("ALTER TABLE $TABLE_NOTES ADD COLUMN $COLUMN_MEDIA_URI TEXT")
            db.execSQL("ALTER TABLE $TABLE_NOTES ADD COLUMN $COLUMN_FILE_NAME TEXT")
        }
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE $TABLE_NOTES ADD COLUMN $COLUMN_FILE_SIZE INTEGER")
        }
        if (oldVersion < 4) {
            db.execSQL("ALTER TABLE $TABLE_NOTES ADD COLUMN $COLUMN_IS_VOICE_RECORDING INTEGER DEFAULT 0")
            db.execSQL("UPDATE $TABLE_NOTES SET $COLUMN_IS_VOICE_RECORDING = 1 WHERE $COLUMN_FILE_NAME LIKE 'voice note%' OR $COLUMN_FILE_NAME LIKE 'ses kaydı%' OR $COLUMN_FILE_NAME LIKE 'voice_%' OR $COLUMN_MEDIA_URI LIKE '%voice_%'")
        }
    }

    fun insertNote(note: Note): Long {
        val db = this.writableDatabase
        val values = ContentValues().apply {
            put(COLUMN_CONTENT, note.content)
            put(COLUMN_TIMESTAMP, note.timestamp)
            put(COLUMN_TYPE, note.type)
            put(COLUMN_MEDIA_URI, note.mediaUri)
            put(COLUMN_FILE_NAME, note.fileName)
            put(COLUMN_FILE_SIZE, note.fileSize)
            put(COLUMN_IS_VOICE_RECORDING, if (note.isVoiceRecording) 1 else 0)
        }
        val id = db.insert(TABLE_NOTES, null, values)
        db.close()
        return id
    }

    fun updateNote(id: Long, newContent: String, newTimestamp: Long): Boolean {
        val db = this.writableDatabase
        val values = ContentValues().apply {
            put(COLUMN_CONTENT, newContent)
            put(COLUMN_TIMESTAMP, newTimestamp)
        }
        val result = db.update(TABLE_NOTES, values, "$COLUMN_ID=?", arrayOf(id.toString()))
        db.close()
        return result > 0
    }

    fun updateNoteFileName(id: Long, newFileName: String, newContent: String, newTimestamp: Long): Boolean {
        val db = this.writableDatabase
        val values = ContentValues().apply {
            put(COLUMN_FILE_NAME, newFileName)
            put(COLUMN_CONTENT, newContent)
            put(COLUMN_TIMESTAMP, newTimestamp)
        }
        val result = db.update(TABLE_NOTES, values, "$COLUMN_ID=?", arrayOf(id.toString()))
        db.close()
        return result > 0
    }

    fun getAllNotes(): List<Note> {
        val notesList = mutableListOf<Note>()
        val selectQuery = "SELECT * FROM $TABLE_NOTES ORDER BY $COLUMN_TIMESTAMP ASC"
        val db = this.readableDatabase
        val cursor = db.rawQuery(selectQuery, null)

        if (cursor.moveToFirst()) {
            val idIndex = cursor.getColumnIndexOrThrow(COLUMN_ID)
            val contentIndex = cursor.getColumnIndexOrThrow(COLUMN_CONTENT)
            val timestampIndex = cursor.getColumnIndexOrThrow(COLUMN_TIMESTAMP)
            val typeIndex = cursor.getColumnIndexOrThrow(COLUMN_TYPE)
            val mediaUriIndex = cursor.getColumnIndexOrThrow(COLUMN_MEDIA_URI)
            val fileNameIndex = cursor.getColumnIndexOrThrow(COLUMN_FILE_NAME)
            val fileSizeIndex = cursor.getColumnIndexOrThrow(COLUMN_FILE_SIZE)
            val isVoiceIndex = cursor.getColumnIndex(COLUMN_IS_VOICE_RECORDING)

            do {
                val typeStr = cursor.getString(typeIndex) ?: Note.TYPE_TEXT
                val fileSizeVal = if (!cursor.isNull(fileSizeIndex)) cursor.getLong(fileSizeIndex) else null
                val fName = cursor.getString(fileNameIndex)?.lowercase() ?: ""
                val mUri = cursor.getString(mediaUriIndex)?.lowercase() ?: ""
                val isVoiceVal = if (isVoiceIndex != -1 && !cursor.isNull(isVoiceIndex)) {
                    cursor.getInt(isVoiceIndex) == 1
                } else {
                    fName.startsWith("voice note") || fName.startsWith("ses kaydı") || fName.startsWith("voice_") || mUri.contains("voice_")
                }

                val note = Note(
                    id = cursor.getLong(idIndex),
                    content = cursor.getString(contentIndex),
                    timestamp = cursor.getLong(timestampIndex),
                    type = typeStr,
                    mediaUri = cursor.getString(mediaUriIndex),
                    fileName = cursor.getString(fileNameIndex),
                    fileSize = fileSizeVal,
                    isVoiceRecording = isVoiceVal
                )
                notesList.add(note)
            } while (cursor.moveToNext())
        }
        cursor.close()
        db.close()
        return notesList
    }

    fun deleteNote(context: Context, id: Long): Boolean {
        val db = this.writableDatabase
        var mediaUriToDelete: String? = null
        
        val cursor = db.query(TABLE_NOTES, arrayOf(COLUMN_MEDIA_URI), "$COLUMN_ID=?", arrayOf(id.toString()), null, null, null)
        if (cursor.moveToFirst()) {
            val mediaUriIndex = cursor.getColumnIndex(COLUMN_MEDIA_URI)
            if (mediaUriIndex != -1) {
                mediaUriToDelete = cursor.getString(mediaUriIndex)
            }
        }
        cursor.close()

        val result = db.delete(TABLE_NOTES, "$COLUMN_ID=?", arrayOf(id.toString()))
        db.close()

        if (result > 0 && !mediaUriToDelete.isNullOrBlank()) {
            try {
                if (mediaUriToDelete.startsWith("file://")) {
                    val path = android.net.Uri.parse(mediaUriToDelete).path
                    if (path != null) {
                        val file = java.io.File(path)
                        if (file.exists()) file.delete()
                    }
                } else if (mediaUriToDelete.startsWith("/")) {
                    val file = java.io.File(mediaUriToDelete)
                    if (file.exists()) file.delete()
                } else {
                    // Internal storage relative file name fallback or similar
                    val file = java.io.File(context.filesDir, mediaUriToDelete)
                    if (file.exists()) file.delete()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        return result > 0
    }
}
