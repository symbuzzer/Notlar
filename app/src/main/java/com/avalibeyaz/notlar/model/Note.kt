package com.avalibeyaz.notlar.model

data class Note(
    val id: Long = 0,
    val content: String,
    val timestamp: Long,
    val type: String = TYPE_TEXT,
    val mediaUri: String? = null,
    val fileName: String? = null,
    val fileSize: Long? = null,
    val isVoiceRecording: Boolean = false
) {
    companion object {
        const val TYPE_TEXT = "TEXT"
        const val TYPE_IMAGE = "IMAGE"
        const val TYPE_FILE = "FILE"
    }
}