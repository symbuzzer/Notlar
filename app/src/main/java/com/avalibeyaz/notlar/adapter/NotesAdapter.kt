package com.avalibeyaz.notlar.adapter

import android.content.Context
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import coil.load
import android.graphics.Paint
import android.content.res.ColorStateList
import android.graphics.Color
import android.text.Spannable
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.text.style.URLSpan
import android.text.util.Linkify
import android.view.MotionEvent
import com.avalibeyaz.notlar.R
import com.avalibeyaz.notlar.model.Note
import com.avalibeyaz.notlar.ui.ThemeManager
import java.io.File
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class NotesAdapter(
    private val notes: List<Note>,
    private val onSelectionChange: (selectedCount: Int) -> Unit,
    private val onMediaClick: (Note) -> Unit,
    private val onNoteLongClick: (Note) -> Unit,
    private val onTaskToggle: ((Note, String) -> Unit)? = null,
    private val onAddTitleClick: ((Note) -> Unit)? = null,
    private val onRenameClick: ((Note) -> Unit)? = null,
    private val onDisplayLimitChanged: (() -> Unit)? = null
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        const val ALIGN_RIGHT = "RIGHT"
        const val ALIGN_LEFT = "LEFT"
        const val ALIGN_FULL = "FULL"

        private const val VIEW_TYPE_NOTE = 0
        private const val VIEW_TYPE_DATE_HEADER = 1
        private const val VIEW_TYPE_OLDER_BUTTON = 2
    }

    sealed class AdapterItem {
        data class OlderButton(val olderCount: Int) : AdapterItem()
        data class DateHeader(val dateText: String) : AdapterItem()
        data class NoteItem(val note: Note) : AdapterItem()
    }

    var alignmentMode: String = ALIGN_RIGHT
    var displayLimit: Int = 20

    var isSelectionMode: Boolean = false
        private set

    val selectedNoteIds: MutableSet<Long> = mutableSetOf()
    var dimmedNoteId: Long? = null

    private val displayItems = mutableListOf<AdapterItem>()

    private var currentMediaPlayer: MediaPlayer? = null
    private var currentlyPlayingNoteId: Long = -1L
    private var isPaused: Boolean = false
    private var currentlyPlayingHolder: NoteViewHolder? = null

    private val progressHandler = Handler(Looper.getMainLooper())
    private var isUserSeeking: Boolean = false

    private val updateProgressRunnable = object : Runnable {
        override fun run() {
            val player = currentMediaPlayer
            if (player != null && player.isPlaying) {
                val holder = currentlyPlayingHolder
                if (holder != null && holder.adapterPosition != RecyclerView.NO_POSITION) {
                    if (!isUserSeeking) {
                        val duration = try { player.duration } catch (_: Exception) { 0 }
                        val current = try { player.currentPosition } catch (_: Exception) { 0 }
                        if (duration > 0) {
                            holder.sbAudioProgress.max = duration
                        }
                        holder.sbAudioProgress.progress = current
                    }
                }
                progressHandler.postDelayed(this, 100)
            }
        }
    }

    class NoteViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvContent: TextView = itemView.findViewById(R.id.tvNoteContent)
        val layoutTasksContainer: LinearLayout = itemView.findViewById(R.id.layoutTasksContainer)
        val tvTimestamp: TextView = itemView.findViewById(R.id.tvNoteTimestamp)
        val bubbleContainer: View = itemView.findViewById(R.id.bubbleContainer)
        val cbSelect: CheckBox = itemView.findViewById(R.id.cbSelect)
        val spaceSpacer: View = itemView.findViewById(R.id.spaceSpacer)
        val ivNoteImage: ImageView = itemView.findViewById(R.id.ivNoteImage)
        val ivPlayOverlay: ImageView = itemView.findViewById(R.id.ivPlayOverlay)
        val tvImageTitle: TextView = itemView.findViewById(R.id.tvImageTitle)
        val layoutFileAttachment: View = itemView.findViewById(R.id.layoutFileAttachment)
        val ivFileIcon: ImageView = itemView.findViewById(R.id.ivFileIcon)
        val ivStopIcon: ImageView = itemView.findViewById(R.id.ivStopIcon)
        val tvFileName: TextView = itemView.findViewById(R.id.tvFileName)
        val sbAudioProgress: SeekBar = itemView.findViewById(R.id.sbAudioProgress)
    }

    class DateHeaderViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvDateHeader: TextView = itemView.findViewById(R.id.tvDateHeader)
    }

    class OlderButtonViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvOlderNotes: TextView = itemView.findViewById(R.id.tvOlderNotes)
    }

    fun updateData(context: Context) {
        rebuildDisplayItems(context)
        notifyDataSetChanged()
    }

    fun rebuildDisplayItems(context: Context) {
        displayItems.clear()
        if (notes.size > displayLimit) {
            val olderCount = notes.size - displayLimit
            displayItems.add(AdapterItem.OlderButton(olderCount))
        }

        val visibleNotes = if (notes.size <= displayLimit) notes else notes.subList(notes.size - displayLimit, notes.size)

        var lastDayKey: String? = null
        val dayKeyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

        for (note in visibleNotes) {
            val dayKey = dayKeyFormat.format(Date(note.timestamp))
            if (dayKey != lastDayKey) {
                lastDayKey = dayKey
                val dateText = formatDateHeader(context, note.timestamp)
                displayItems.add(AdapterItem.DateHeader(dateText))
            }
            displayItems.add(AdapterItem.NoteItem(note))
        }
    }

    fun loadMoreOlderNotes(context: Context) {
        displayLimit += 20
        rebuildDisplayItems(context)
        notifyDataSetChanged()
        onDisplayLimitChanged?.invoke()
    }

    private fun formatDateHeader(context: Context, timestamp: Long): String {
        val noteCal = Calendar.getInstance().apply { timeInMillis = timestamp }
        val todayCal = Calendar.getInstance()
        val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }

        val isToday = noteCal.get(Calendar.YEAR) == todayCal.get(Calendar.YEAR) &&
                noteCal.get(Calendar.DAY_OF_YEAR) == todayCal.get(Calendar.DAY_OF_YEAR)

        val isYesterday = noteCal.get(Calendar.YEAR) == yesterdayCal.get(Calendar.YEAR) &&
                noteCal.get(Calendar.DAY_OF_YEAR) == yesterdayCal.get(Calendar.DAY_OF_YEAR)

        return when {
            isToday -> context.getString(R.string.date_today)
            isYesterday -> context.getString(R.string.date_yesterday)
            else -> {
                val dateFormat = DateFormat.getDateInstance(DateFormat.LONG, Locale.getDefault())
                dateFormat.format(Date(timestamp))
            }
        }
    }

    override fun getItemCount(): Int = displayItems.size

    fun getNoteAt(position: Int): Note? {
        if (position in displayItems.indices) {
            val item = displayItems[position]
            if (item is AdapterItem.NoteItem) {
                return item.note
            }
        }
        return null
    }

    override fun getItemViewType(position: Int): Int {
        if (position in displayItems.indices) {
            return when (displayItems[position]) {
                is AdapterItem.OlderButton -> VIEW_TYPE_OLDER_BUTTON
                is AdapterItem.NoteItem -> VIEW_TYPE_NOTE
                is AdapterItem.DateHeader -> VIEW_TYPE_DATE_HEADER
            }
        }
        return VIEW_TYPE_NOTE
    }

    override fun onViewRecycled(holder: RecyclerView.ViewHolder) {
        super.onViewRecycled(holder)
        if (holder == currentlyPlayingHolder) {
            currentlyPlayingHolder = null
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        if (displayItems.isEmpty() && notes.isNotEmpty()) {
            rebuildDisplayItems(parent.context)
        }
        return when (viewType) {
            VIEW_TYPE_OLDER_BUTTON -> {
                val view = LayoutInflater.from(parent.context)
                    .inflate(R.layout.item_older_notes_button, parent, false)
                OlderButtonViewHolder(view)
            }
            VIEW_TYPE_DATE_HEADER -> {
                val view = LayoutInflater.from(parent.context)
                    .inflate(R.layout.item_date_header, parent, false)
                DateHeaderViewHolder(view)
            }
            else -> {
                val view = LayoutInflater.from(parent.context)
                    .inflate(R.layout.item_note_bubble, parent, false)
                NoteViewHolder(view)
            }
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        if (position !in displayItems.indices) return
        val item = displayItems[position]

        if (holder is OlderButtonViewHolder && item is AdapterItem.OlderButton) {
            holder.tvOlderNotes.text = holder.itemView.context.getString(R.string.older_notes)
            holder.itemView.setOnClickListener {
                loadMoreOlderNotes(holder.itemView.context)
            }
            return
        }

        if (holder is DateHeaderViewHolder && item is AdapterItem.DateHeader) {
            holder.tvDateHeader.text = item.dateText
            return
        }

        if (holder is NoteViewHolder && item is AdapterItem.NoteItem) {
            val note = item.note
            val context = holder.itemView.context
            val isAudio = isAudioNote(note)
            val isVideo = isVideoNote(note)

            if (dimmedNoteId != null) {
                if (dimmedNoteId == note.id) {
                    holder.itemView.alpha = 1.0f
                    holder.itemView.elevation = 8f
                } else {
                    holder.itemView.alpha = 0.25f
                    holder.itemView.elevation = 0f
                }
            } else if (isSelectionMode) {
                val isSelected = selectedNoteIds.contains(note.id)
                if (isSelected) {
                    holder.itemView.alpha = 1.0f
                    holder.bubbleContainer.elevation = 4f
                } else {
                    holder.itemView.alpha = 0.5f
                    holder.bubbleContainer.elevation = 0f
                }
            } else {
                holder.itemView.alpha = 1.0f
                holder.itemView.elevation = 0f
            }

            val maxBubbleWidth = (context.resources.displayMetrics.widthPixels * 0.82f).toInt()
            holder.tvContent.maxWidth = maxBubbleWidth

            val rootLayout = holder.itemView as? LinearLayout
            val lp = holder.bubbleContainer.layoutParams as? LinearLayout.LayoutParams

            when (alignmentMode) {
                ALIGN_LEFT -> {
                    rootLayout?.gravity = Gravity.START or Gravity.CENTER_VERTICAL
                    holder.spaceSpacer.visibility = View.GONE
                    holder.bubbleContainer.setBackgroundResource(R.drawable.bg_chat_bubble_left)
                    if (lp != null) {
                        lp.width = if (note.type == Note.TYPE_FILE) maxBubbleWidth else ViewGroup.LayoutParams.WRAP_CONTENT
                        lp.weight = 0f
                        holder.bubbleContainer.layoutParams = lp
                    }
                }
                ALIGN_FULL -> {
                    rootLayout?.gravity = Gravity.START or Gravity.CENTER_VERTICAL
                    holder.spaceSpacer.visibility = View.GONE
                    holder.bubbleContainer.setBackgroundResource(R.drawable.bg_chat_bubble_full)
                    if (lp != null) {
                        if (isSelectionMode) {
                            lp.width = 0
                            lp.weight = 1f
                        } else {
                            lp.width = ViewGroup.LayoutParams.MATCH_PARENT
                            lp.weight = 0f
                        }
                        holder.bubbleContainer.layoutParams = lp
                    }
                }
                else -> {
                    rootLayout?.gravity = Gravity.CENTER_VERTICAL
                    holder.spaceSpacer.visibility = View.VISIBLE
                    holder.bubbleContainer.setBackgroundResource(R.drawable.bg_chat_bubble_sent)
                    if (lp != null) {
                        lp.width = if (note.type == Note.TYPE_FILE) maxBubbleWidth else ViewGroup.LayoutParams.WRAP_CONTENT
                        lp.weight = 0f
                        holder.bubbleContainer.layoutParams = lp
                    }
                }
            }

            holder.tvTimestamp.text = formatTimestamp(context, note.timestamp, note.fileSize, note.mediaUri, isAudio, note.type, note.fileName, isVoiceRecording(note))

            val isLeft = alignmentMode == ALIGN_LEFT
            val bubbleTextColor = ThemeManager.themeColor(context, if (isLeft) R.attr.bubbleLeftText else R.attr.bubbleText)
            val bubbleTimeColor = ThemeManager.themeColor(context, if (isLeft) R.attr.bubbleLeftTime else R.attr.bubbleTime)
            holder.tvFileName.setTextColor(bubbleTextColor)
            holder.tvTimestamp.setTextColor(bubbleTimeColor)

            val minWidthPx = (210 * context.resources.displayMetrics.density).toInt()

            when {
                note.type == Note.TYPE_IMAGE || isVideo -> {
                    holder.bubbleContainer.minimumWidth = 0
                    holder.ivNoteImage.visibility = View.VISIBLE
                    holder.ivPlayOverlay.visibility = if (isVideo) View.VISIBLE else View.GONE
                    holder.layoutFileAttachment.visibility = View.GONE
                    
                    val imageName = note.fileName.takeIf { !it.isNullOrBlank() } ?: note.content
                    if (imageName.isNotBlank()) {
                        holder.tvImageTitle.visibility = View.VISIBLE
                        holder.tvImageTitle.text = imageName
                        holder.tvImageTitle.setTextColor(bubbleTextColor)
                        holder.tvImageTitle.isSelected = true
                        holder.tvImageTitle.setHorizontallyScrolling(true)
                        val maxBubbleWidth = (context.resources.displayMetrics.widthPixels * 0.82f).toInt()
                        val density = context.resources.displayMetrics.density
                        val textTvMaxWidth = (maxBubbleWidth - (24 * density)).toInt()
                        holder.tvImageTitle.maxWidth = textTvMaxWidth
                        holder.tvImageTitle.layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply {
                            bottomMargin = (4 * density).toInt()
                        }
                        if (isSelectionMode) {
                            holder.tvImageTitle.tag = note.id
                            holder.tvImageTitle.setOnClickListener { v ->
                                val id = v.tag as? Long ?: note.id
                                toggleSelection(id)
                            }
                            holder.tvImageTitle.setOnLongClickListener {
                                toggleSelection(note.id)
                                true
                            }
                        } else {
                            holder.tvImageTitle.setOnClickListener {
                                onRenameClick?.invoke(note)
                            }
                            holder.tvImageTitle.setOnLongClickListener(null)
                        }
                    } else {
                        holder.tvImageTitle.visibility = View.GONE
                        holder.tvImageTitle.setOnClickListener(null)
                        holder.tvImageTitle.setOnLongClickListener(null)
                    }

                    note.mediaUri?.let { uriString ->
                        if (isVideo) {
                            loadVideoThumbnail(context, uriString, holder.ivNoteImage)
                        } else {
                            holder.ivNoteImage.load(uriString) {
                                crossfade(true)
                            }
                        }
                    }
                    val mediaClickListener = View.OnClickListener { _ ->
                        if (dimmedNoteId != null && dimmedNoteId != note.id) {
                            return@OnClickListener
                        }
                        if (isSelectionMode) {
                            toggleSelection(note.id)
                        } else {
                            onMediaClick(note)
                        }
                    }
                    holder.ivNoteImage.setOnClickListener(mediaClickListener)
                    holder.ivPlayOverlay.setOnClickListener(mediaClickListener)

                    val mediaLongClickListener = View.OnLongClickListener { _ ->
                        if (dimmedNoteId != null) {
                            return@OnLongClickListener true
                        }
                        if (!isSelectionMode) {
                            onNoteLongClick(note)
                        } else {
                            toggleSelection(note.id)
                        }
                        true
                    }
                    holder.ivNoteImage.setOnLongClickListener(mediaLongClickListener)
                    holder.ivPlayOverlay.setOnLongClickListener(mediaLongClickListener)

                    if (note.content.isNotBlank() && note.content != note.fileName) {
                        bindNoteContent(holder, note)
                    } else {
                        holder.tvContent.visibility = View.GONE
                        holder.layoutTasksContainer.visibility = View.GONE
                    }
                }
                note.type == Note.TYPE_FILE -> {
                    holder.bubbleContainer.minimumWidth = minWidthPx
                    holder.ivNoteImage.visibility = View.GONE
                    holder.ivPlayOverlay.visibility = View.GONE
                    holder.tvImageTitle.visibility = View.GONE
                    holder.tvImageTitle.setOnClickListener(null)
                    holder.tvImageTitle.setOnLongClickListener(null)
                    holder.layoutFileAttachment.visibility = View.VISIBLE
                    val displayName = if (isVoiceRecording(note)) {
                        val rawName = note.fileName ?: note.content
                        val lastDot = rawName.lastIndexOf('.')
                        if (lastDot > 0 && (rawName.endsWith(".m4a", true) || rawName.endsWith(".mp3", true) || rawName.endsWith(".wav", true) || rawName.endsWith(".3gp", true) || rawName.endsWith(".aac", true) || rawName.endsWith(".ogg", true))) {
                            rawName.substring(0, lastDot)
                        } else {
                            rawName
                        }
                    } else {
                        note.fileName ?: note.content
                    }
                    holder.tvFileName.text = displayName
                    holder.tvFileName.isSelected = true

                    holder.tvFileName.setOnClickListener(null)
                    holder.tvFileName.setOnLongClickListener(null)
                    holder.ivFileIcon.setOnClickListener(null)
                    holder.ivFileIcon.setOnLongClickListener(null)

                    if (isAudio) {
                        if (currentlyPlayingNoteId == note.id && currentMediaPlayer != null) {
                            currentlyPlayingHolder = holder
                            holder.tvFileName.visibility = View.GONE
                            holder.sbAudioProgress.visibility = View.VISIBLE
                            holder.ivStopIcon.visibility = View.VISIBLE
                            
                            holder.ivStopIcon.setOnClickListener(null)
                            holder.ivStopIcon.setOnLongClickListener(null)
                            holder.sbAudioProgress.setOnTouchListener(null)
                            
                            if (isSelectionMode) {
                                // Selection handled by bubbleContainer
                            } else {
                                holder.ivStopIcon.setOnClickListener {
                                    stopAudioPlayback()
                                }
                                holder.sbAudioProgress.isEnabled = true
                                val player = currentMediaPlayer!!
                                val duration = try { player.duration } catch (_: Exception) { 0 }
                                val current = try { player.currentPosition } catch (_: Exception) { 0 }
                                if (duration > 0) {
                                    holder.sbAudioProgress.max = duration
                                }
                                if (!isUserSeeking) {
                                    holder.sbAudioProgress.progress = current
                                }

                                if (player.isPlaying) {
                                    holder.ivFileIcon.setImageResource(R.drawable.ic_pause)
                                    progressHandler.removeCallbacks(updateProgressRunnable)
                                    progressHandler.post(updateProgressRunnable)
                                } else {
                                    holder.ivFileIcon.setImageResource(R.drawable.ic_play)
                                }

                                holder.sbAudioProgress.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                                    override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                                        if (fromUser && currentlyPlayingNoteId == note.id) {
                                            currentMediaPlayer?.seekTo(progress)
                                        }
                                    }

                                    override fun onStartTrackingTouch(seekBar: SeekBar?) {
                                        isUserSeeking = true
                                    }

                                    override fun onStopTrackingTouch(seekBar: SeekBar?) {
                                        isUserSeeking = false
                                        seekBar?.let {
                                            currentMediaPlayer?.seekTo(it.progress)
                                        }
                                    }
                                })
                            }
                        } else {
                            if (currentlyPlayingHolder == holder) {
                                currentlyPlayingHolder = null
                            }
                            holder.tvFileName.visibility = View.VISIBLE
                            holder.sbAudioProgress.visibility = View.GONE
                            holder.ivStopIcon.visibility = View.GONE
                            holder.ivStopIcon.setOnClickListener(null)
                            holder.ivStopIcon.setOnLongClickListener(null)
                            holder.sbAudioProgress.setOnSeekBarChangeListener(null)
                            holder.sbAudioProgress.setOnTouchListener(null)
                            if (isVoiceRecording(note)) {
                                holder.ivFileIcon.setImageResource(R.drawable.ic_play)
                            } else {
                                holder.ivFileIcon.setImageResource(R.drawable.ic_music)
                            }
                        }
                    } else if (isVideo) {
                        holder.tvFileName.visibility = View.VISIBLE
                        holder.sbAudioProgress.visibility = View.GONE
                        holder.ivStopIcon.visibility = View.GONE
                        holder.ivStopIcon.setOnClickListener(null)
                        holder.ivStopIcon.setOnLongClickListener(null)
                        holder.sbAudioProgress.setOnSeekBarChangeListener(null)
                        holder.sbAudioProgress.setOnTouchListener(null)
                        holder.ivFileIcon.setImageResource(R.drawable.ic_video)
                    } else {
                        holder.tvFileName.visibility = View.VISIBLE
                        holder.sbAudioProgress.visibility = View.GONE
                        holder.ivStopIcon.visibility = View.GONE
                        holder.ivStopIcon.setOnClickListener(null)
                        holder.ivStopIcon.setOnLongClickListener(null)
                        holder.sbAudioProgress.setOnSeekBarChangeListener(null)
                        holder.sbAudioProgress.setOnTouchListener(null)
                        holder.ivFileIcon.setImageResource(R.drawable.ic_file_doc)
                    }

                    if (note.content.isNotBlank() && note.content != note.fileName) {
                        bindNoteContent(holder, note)
                    } else {
                        holder.tvContent.visibility = View.GONE
                        holder.layoutTasksContainer.visibility = View.GONE
                    }
                }
                else -> {
                    holder.bubbleContainer.minimumWidth = 0
                    holder.ivNoteImage.visibility = View.GONE
                    holder.ivPlayOverlay.visibility = View.GONE
                    holder.tvImageTitle.visibility = View.GONE
                    holder.tvImageTitle.setOnClickListener(null)
                    holder.tvImageTitle.setOnLongClickListener(null)
                    holder.layoutFileAttachment.visibility = View.GONE
                    bindNoteContent(holder, note)
                }
            }

            if (isSelectionMode) {
                holder.cbSelect.visibility = View.VISIBLE
                holder.cbSelect.isChecked = selectedNoteIds.contains(note.id)
                holder.cbSelect.isClickable = true
                holder.cbSelect.setOnClickListener {
                    if (dimmedNoteId == null || dimmedNoteId == note.id) {
                        toggleSelection(note.id)
                    }
                }
            } else {
                holder.cbSelect.visibility = View.GONE
                holder.cbSelect.isChecked = false
                holder.cbSelect.setOnClickListener(null)
            }

            val clickListener = View.OnClickListener { _ ->
                if (dimmedNoteId != null && dimmedNoteId != note.id) {
                    return@OnClickListener
                }
                if (isSelectionMode) {
                    toggleSelection(note.id)
                } else if (isAudio) {
                    toggleAudioPlayback(context, note)
                } else if (note.type == Note.TYPE_IMAGE || note.type == Note.TYPE_FILE) {
                    onMediaClick(note)
                }
            }

            holder.bubbleContainer.setOnClickListener(clickListener)
            holder.itemView.setOnClickListener(clickListener)
            holder.tvFileName.setOnClickListener(clickListener)
            holder.ivFileIcon.setOnClickListener(clickListener)
            holder.ivNoteImage.setOnClickListener(clickListener)

            val longClickListener = View.OnLongClickListener {
                if (dimmedNoteId != null) {
                    return@OnLongClickListener true
                }
                if (!isSelectionMode) {
                    onNoteLongClick(note)
                } else {
                    toggleSelection(note.id)
                }
                true
            }

            holder.bubbleContainer.setOnLongClickListener(longClickListener)
            holder.itemView.setOnLongClickListener(longClickListener)
        }
    }

    private fun isAudioNote(note: Note): Boolean {
        if (isVoiceRecording(note)) return true
        val name = note.fileName?.lowercase() ?: ""
        val uriStr = note.mediaUri?.lowercase() ?: ""
        return (note.type == Note.TYPE_FILE) && (
                name.endsWith(".m4a") || name.endsWith(".mp3") || name.endsWith(".wav") ||
                        name.endsWith(".ogg") || name.endsWith(".aac") || name.endsWith(".3gp") ||
                        uriStr.endsWith(".m4a") || uriStr.endsWith(".mp3") || uriStr.endsWith(".wav") ||
                        uriStr.endsWith(".ogg") || uriStr.endsWith(".aac") || uriStr.endsWith(".3gp")
                )
    }

    private fun isAppVoiceRecording(note: Note): Boolean {
        return isVoiceRecording(note)
    }

    private fun isVoiceRecording(note: Note): Boolean {
        if (note.isVoiceRecording) return true
        val name = note.fileName?.lowercase() ?: ""
        val uriStr = note.mediaUri?.lowercase() ?: ""
        return name.startsWith("voice note") ||
               name.startsWith("ses kaydı") ||
               name.startsWith("voice_") ||
               uriStr.contains("voice_")
    }

    private fun isVideoNote(note: Note): Boolean {
        val name = note.fileName?.lowercase() ?: ""
        val uriStr = note.mediaUri?.lowercase() ?: ""
        return (note.type == Note.TYPE_FILE) && !isAudioNote(note) && (
                name.endsWith(".mp4") || name.endsWith(".mov") || name.endsWith(".avi") ||
                name.endsWith(".mkv") || name.endsWith(".webm") || name.endsWith(".3gp") ||
                uriStr.endsWith(".mp4") || uriStr.endsWith(".mov") || uriStr.endsWith(".avi") ||
                uriStr.endsWith(".mkv") || uriStr.endsWith(".webm")
        )
    }

    private fun isTaskNote(note: Note): Boolean {
        if (note.type != Note.TYPE_TEXT) return false
        val text = note.content
        val lines = text.split("\n")
        val isSecondLineEmpty = lines.size < 2 || isLineEmpty(lines[1])
        val validTaskCount = lines.count { line ->
            (line.startsWith("[ ] ") || line.startsWith("[x] ") || line.startsWith("[X] ")) && line.substring(4).isNotBlank()
        }
        return validTaskCount >= 1 && !isSecondLineEmpty
    }

    private fun getFileFromUriString(uriString: String?): File? {
        if (uriString.isNullOrBlank()) return null
        return try {
            if (uriString.startsWith("file://")) {
                val path = Uri.parse(uriString).path ?: return null
                var file = File(path)
                if (!file.exists()) {
                    file = File(Uri.decode(path))
                }
                if (file.exists()) file else null
            } else if (uriString.startsWith("/")) {
                val file = File(uriString)
                if (file.exists()) file else null
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun isSelectionShareableTogether(selectedNoteIds: Set<Long>): Boolean {
        val selectedNotes = notes.filter { selectedNoteIds.contains(it.id) }
        if (selectedNotes.isEmpty()) return false

        val textNotes = selectedNotes.filter { it.type == Note.TYPE_TEXT && !isAudioNote(it) }
        val mediaNotes = selectedNotes.filter { it.type != Note.TYPE_TEXT || isAudioNote(it) }

        if (textNotes.isNotEmpty() && mediaNotes.isNotEmpty()) {
            return false
        }

        if (textNotes.isNotEmpty()) {
            return textNotes.all { it.content.isNotBlank() }
        }

        if (mediaNotes.isNotEmpty()) {
            return mediaNotes.all { note ->
                val file = getFileFromUriString(note.mediaUri)
                file != null && file.exists()
            }
        }

        return false
    }

    private fun toggleAudioPlayback(context: Context, note: Note) {
        val uriString = note.mediaUri
        val file = getFileFromUriString(uriString)

        try {
            if (currentlyPlayingNoteId == note.id && currentMediaPlayer != null) {
                if (currentMediaPlayer!!.isPlaying) {
                    currentMediaPlayer!!.pause()
                    isPaused = true
                    progressHandler.removeCallbacks(updateProgressRunnable)
                    notifyDataSetChanged()
                } else {
                    currentMediaPlayer!!.start()
                    isPaused = false
                    progressHandler.post(updateProgressRunnable)
                    notifyDataSetChanged()
                }
            } else {
                progressHandler.removeCallbacks(updateProgressRunnable)
                currentMediaPlayer?.stop()
                currentMediaPlayer?.release()
                currentMediaPlayer = null
                currentlyPlayingHolder = null

                val player = MediaPlayer()
                if (file != null && file.exists()) {
                    player.setDataSource(file.absolutePath)
                } else if (!uriString.isNullOrBlank()) {
                    player.setDataSource(context, Uri.parse(uriString))
                } else {
                    onMediaClick(note)
                    return
                }

                player.prepare()
                player.setOnCompletionListener { mp ->
                    progressHandler.removeCallbacks(updateProgressRunnable)
                    currentlyPlayingNoteId = -1L
                    isPaused = false
                    currentlyPlayingHolder = null
                    try {
                        mp.release()
                    } catch (_: Exception) {}
                    currentMediaPlayer = null
                    notifyDataSetChanged()
                }
                player.start()

                currentMediaPlayer = player
                currentlyPlayingNoteId = note.id
                isPaused = false
                progressHandler.post(updateProgressRunnable)
                notifyDataSetChanged()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            progressHandler.removeCallbacks(updateProgressRunnable)
            currentMediaPlayer?.release()
            currentMediaPlayer = null
            currentlyPlayingNoteId = -1L
            isPaused = false
            currentlyPlayingHolder = null
            notifyDataSetChanged()
            onMediaClick(note)
        }
    }

    fun releaseAudioPlayer() {
        progressHandler.removeCallbacks(updateProgressRunnable)
        try {
            currentMediaPlayer?.stop()
            currentMediaPlayer?.release()
        } catch (_: Exception) {}
        currentMediaPlayer = null
        currentlyPlayingNoteId = -1L
        isPaused = false
        currentlyPlayingHolder = null
    }

    fun stopAudioPlayback() {
        releaseAudioPlayer()
        notifyDataSetChanged()
    }

    private fun getAudioDuration(context: Context, uriString: String?): Long {
        if (uriString.isNullOrBlank()) return 0L
        return try {
            val retriever = MediaMetadataRetriever()
            val file = getFileFromUriString(uriString)
            if (file != null && file.exists()) {
                retriever.setDataSource(file.absolutePath)
            } else {
                val uri = Uri.parse(uriString)
                retriever.setDataSource(context, uri)
            }
            val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            retriever.release()
            durationStr?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    private fun loadVideoThumbnail(context: Context, uriString: String, imageView: ImageView) {
        try {
            val retriever = MediaMetadataRetriever()
            val file = getFileFromUriString(uriString)
            if (file != null && file.exists()) {
                retriever.setDataSource(file.absolutePath)
            } else {
                retriever.setDataSource(context, Uri.parse(uriString))
            }
            val bitmap = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            retriever.release()
            if (bitmap != null) {
                imageView.setImageBitmap(bitmap)
            } else {
                imageView.setImageResource(R.drawable.ic_video)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            imageView.setImageResource(R.drawable.ic_video)
        }
    }

    private fun formatDuration(durationMs: Long): String {
        if (durationMs <= 0) return "0:00"
        val totalSeconds = durationMs / 1000
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return String.format(Locale.getDefault(), "%d:%02d", minutes, seconds)
    }

    fun startSelectionMode(initialNoteId: Long) {
        isSelectionMode = true
        selectedNoteIds.clear()
        selectedNoteIds.add(initialNoteId)
        notifyDataSetChanged()
        onSelectionChange(selectedNoteIds.size)
    }

    fun exitSelectionMode() {
        isSelectionMode = false
        selectedNoteIds.clear()
        notifyDataSetChanged()
        onSelectionChange(0)
    }

    fun toggleSelection(noteId: Long) {
        if (selectedNoteIds.contains(noteId)) {
            selectedNoteIds.remove(noteId)
        } else {
            selectedNoteIds.add(noteId)
        }

        if (selectedNoteIds.isEmpty()) {
            exitSelectionMode()
        } else {
            notifyDataSetChanged()
            onSelectionChange(selectedNoteIds.size)
        }
    }

    fun selectAll() {
        selectedNoteIds.clear()
        selectedNoteIds.addAll(notes.map { it.id })
        notifyDataSetChanged()
        onSelectionChange(selectedNoteIds.size)
    }

    fun deselectAll() {
        selectedNoteIds.clear()
        notifyDataSetChanged()
        onSelectionChange(0)
    }

    fun getSelectedNotes(): List<Note> {
        return notes.filter { selectedNoteIds.contains(it.id) }
    }

    private fun formatTimestamp(context: Context, timestamp: Long, fileSize: Long? = null, mediaUri: String? = null, isAudio: Boolean = false, noteType: String? = null, fileName: String? = null, isVoice: Boolean = false): String {
        val date = Date(timestamp)
        val dateFormat = SimpleDateFormat("d MMMM yyyy", Locale.getDefault())
        val is24Hour = android.text.format.DateFormat.is24HourFormat(context)
        val timePattern = if (is24Hour) "HH:mm" else "h:mm a"
        val timeFormat = SimpleDateFormat(timePattern, Locale.getDefault())
        val timeStr = "${dateFormat.format(date)} ${timeFormat.format(date)}"
        val parts = mutableListOf<String>()

        if (isAudio) {
            if (!isVoice) {
                val ext = getFileExtension(fileName) ?: getFileExtensionFromUri(mediaUri)
                if (!ext.isNullOrBlank()) {
                    parts.add(ext)
                }
            }
            val durationMs = getAudioDuration(context, mediaUri)
            if (durationMs > 0) {
                parts.add(formatDuration(durationMs))
            }
        } else if (noteType == Note.TYPE_FILE || noteType == Note.TYPE_IMAGE) {
            val ext = getFileExtension(fileName)
            if (!ext.isNullOrBlank()) {
                parts.add(ext)
            }
        }

        if (fileSize != null && fileSize > 0) {
            parts.add(formatFileSize(fileSize))
        }

        parts.add(timeStr)
        return parts.joinToString(" • ")
    }

    private fun getFileExtensionFromUri(mediaUri: String?): String? {
        if (mediaUri.isNullOrBlank()) return null
        val lastDot = mediaUri.lastIndexOf('.')
        if (lastDot in 0 until mediaUri.length - 1) {
            val ext = mediaUri.substring(lastDot + 1).lowercase(Locale.getDefault())
            if (ext.length <= 4 && ext.all { it.isLetterOrDigit() }) {
                return ext.uppercase(Locale.getDefault())
            }
        }
        return null
    }

    private fun getFileExtension(fileName: String?): String? {
        if (fileName.isNullOrBlank()) return null
        val lastDot = fileName.lastIndexOf('.')
        if (lastDot in 0 until fileName.length - 1) {
            return fileName.substring(lastDot + 1).uppercase(Locale.getDefault())
        }
        return null
    }

    private fun formatFileSize(sizeBytes: Long): String {
        if (sizeBytes <= 0) return "0 KB"
        val kb = sizeBytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format(Locale.getDefault(), "%.1f GB", gb)
            mb >= 1.0 -> String.format(Locale.getDefault(), "%.1f MB", mb)
            kb >= 1.0 -> String.format(Locale.getDefault(), "%.1f KB", kb)
            else -> "$sizeBytes B"
        }
    }

    private fun bindNoteContent(holder: NoteViewHolder, note: Note) {
        val context = holder.itemView.context
        val isLeft = alignmentMode == ALIGN_LEFT
        val bubbleTextColor = ThemeManager.themeColor(context, if (isLeft) R.attr.bubbleLeftText else R.attr.bubbleText)
        val bubbleTimeColor = ThemeManager.themeColor(context, if (isLeft) R.attr.bubbleLeftTime else R.attr.bubbleTime)
        holder.tvContent.setTextColor(bubbleTextColor)

        val maxBubbleWidth = (context.resources.displayMetrics.widthPixels * 0.82f).toInt()
        val text = note.content
        val lines = text.split("\n")
        val isSecondLineEmpty = lines.size < 2 || isLineEmpty(lines[1])
        val validTaskCount = lines.count { line ->
            (line.startsWith("[ ] ") || line.startsWith("[x] ") || line.startsWith("[X] ")) && line.substring(4).isNotBlank()
        }
        val hasTaskLine = validTaskCount >= 1 && !isSecondLineEmpty

        if (hasTaskLine) {
            holder.tvContent.visibility = View.GONE
            holder.layoutTasksContainer.visibility = View.VISIBLE
            holder.layoutTasksContainer.removeAllViews()

            val density = context.resources.displayMetrics.density
            val taskTvMaxWidth = (maxBubbleWidth - (44 * density)).toInt()
            val textTvMaxWidth = (maxBubbleWidth - (24 * density)).toInt()

            val hasTitle = lines.isNotEmpty() && !lines[0].startsWith("[ ] ") && !lines[0].startsWith("[x] ") && !lines[0].startsWith("[X] ") && lines[0].isNotBlank()

            val startIndex: Int
            if (hasTitle) {
                val titleText = lines[0]
                val titleTv = TextView(context).apply {
                    this.text = titleText
                    textSize = 16f
                    setTypeface(null, android.graphics.Typeface.BOLD)
                    setLineSpacing(2 * density, 1f)
                    setTextColor(bubbleTextColor)
                    maxLines = 1
                    isSingleLine = true
                    ellipsize = android.text.TextUtils.TruncateAt.MARQUEE
                    isSelected = true
                    setHorizontallyScrolling(true)
                    maxWidth = textTvMaxWidth
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = (2 * density).toInt()
                        bottomMargin = (6 * density).toInt()
                    }
                    if (!isSelectionMode) {
                        isFocusable = true
                        isFocusableInTouchMode = true
                        setOnClickListener {
                            onAddTitleClick?.invoke(note)
                        }
                    }
                }
                setupLinkify(titleTv, isLeft, context, note.id, isSelectionMode)
                holder.layoutTasksContainer.addView(titleTv)
                startIndex = 1
            } else {
                val addTitleTv = TextView(context).apply {
                    this.text = context.getString(R.string.add_title)
                    textSize = 14f
                    setTypeface(null, android.graphics.Typeface.ITALIC)
                    setTextColor(bubbleTimeColor)
                    maxWidth = textTvMaxWidth
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = (2 * density).toInt()
                        bottomMargin = (6 * density).toInt()
                    }
                    if (!isSelectionMode) {
                        setOnClickListener {
                            onAddTitleClick?.invoke(note)
                        }
                        setOnLongClickListener(null)
                    } else {
                        setOnClickListener {
                            if (dimmedNoteId == null || dimmedNoteId == note.id) {
                                toggleSelection(note.id)
                            }
                        }
                        setOnLongClickListener {
                            if (dimmedNoteId == null || dimmedNoteId == note.id) {
                                toggleSelection(note.id)
                            }
                            true
                        }
                    }
                }
                holder.layoutTasksContainer.addView(addTitleTv)
                startIndex = 0
            }

            for (lineIndex in startIndex until lines.size) {
                val line = lines[lineIndex]
                val trimmed = line.trim()
                if (trimmed == "[]" || trimmed == "[ ]" || trimmed == "[x]" || trimmed == "[X]") {
                    continue
                }

                val isUnchecked = line.startsWith("[ ] ")
                val isChecked = line.startsWith("[x] ") || line.startsWith("[X] ")

                if (isUnchecked || isChecked) {
                    val taskText = line.substring(4)
                    if (taskText.isBlank()) {
                        continue
                    }

                    val row = LinearLayout(context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply {
                            topMargin = (1 * density).toInt()
                            bottomMargin = (1 * density).toInt()
                        }
                    }

                    val cb = CheckBox(context).apply {
                        this.isChecked = isChecked
                        buttonTintList = ColorStateList.valueOf(bubbleTextColor)
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply {
                            marginEnd = (4 * density).toInt()
                        }
                        if (isSelectionMode) {
                            setOnClickListener(null)
                            setOnTouchListener { v, event ->
                                if (event.action == android.view.MotionEvent.ACTION_UP) {
                                    v.performClick()
                                    if (dimmedNoteId == null || dimmedNoteId == note.id) {
                                        toggleSelection(note.id)
                                    }
                                }
                                true
                            }
                        } else {
                            setOnTouchListener(null)
                            isClickable = true
                            isFocusable = true
                            setOnClickListener {
                                toggleTaskLine(note, lineIndex)
                            }
                        }
                    }

                    val tv = TextView(context).apply {
                        this.text = taskText
                        textSize = 15f
                        setLineSpacing(2 * density, 1f)
                        setTextColor(bubbleTextColor)
                        if (isChecked) {
                            paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                        } else {
                            paintFlags = paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
                        }
                        maxWidth = taskTvMaxWidth
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        )
                    }
                    setupTaskLinkify(tv, isLeft, context, note.id, isSelectionMode) {
                        cb.performClick()
                    }

                    row.addView(cb)
                    row.addView(tv)
                    holder.layoutTasksContainer.addView(row)
                } else {
                    if (line.isBlank()) continue

                    val tv = TextView(context).apply {
                        this.text = line
                        textSize = 15f
                        setLineSpacing(2 * density, 1f)
                        setTextColor(bubbleTextColor)
                        maxWidth = taskTvMaxWidth
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply {
                            topMargin = (1 * density).toInt()
                            bottomMargin = (1 * density).toInt()
                        }
                    }
                    setupLinkify(tv, isLeft, context, note.id, isSelectionMode)
                    holder.layoutTasksContainer.addView(tv)
                }
            }
        } else {
            holder.layoutTasksContainer.visibility = View.GONE
            holder.layoutTasksContainer.removeAllViews()
            holder.tvContent.visibility = View.VISIBLE
            var cleanText = text
            if (lines.size == 1 && (cleanText.startsWith("[ ] ") || cleanText.startsWith("[x] ") || cleanText.startsWith("[X] "))) {
                cleanText = cleanText.substring(4)
            } else if (isSecondLineEmpty && (cleanText.startsWith("[ ] ") || cleanText.startsWith("[x] ") || cleanText.startsWith("[X] "))) {
                val lineParts = cleanText.split("\n").toMutableList()
                lineParts[0] = stripTaskPrefix(lineParts[0])
                cleanText = lineParts.joinToString("\n")
            }
            holder.tvContent.text = cleanText
            setupLinkify(holder.tvContent, isLeft, context, note.id, isSelectionMode)
        }
    }

    private fun isLineEmpty(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isEmpty() || trimmed == "[]" || trimmed == "[ ]" || trimmed == "[x]" || trimmed == "[X]") {
            return true
        }
        if ((line.startsWith("[ ] ") || line.startsWith("[x] ") || line.startsWith("[X] ")) && line.substring(4).isBlank()) {
            return true
        }
        return false
    }

    private fun stripTaskPrefix(line: String): String {
        if (line.startsWith("[ ] ") || line.startsWith("[x] ") || line.startsWith("[X] ")) {
            return line.substring(4)
        }
        return line
    }

    private fun setupLinkify(textView: TextView, isLeft: Boolean, context: Context, noteId: Long, isSelectionMode: Boolean = false) {
        Linkify.addLinks(textView, Linkify.WEB_URLS or Linkify.EMAIL_ADDRESSES or Linkify.PHONE_NUMBERS)
        val linkColor = if (isLeft) {
            if (ThemeManager.isDark(context)) Color.parseColor("#80CBFF") else Color.parseColor("#0066CC")
        } else {
            Color.parseColor("#C2E7FF")
        }
        textView.setLinkTextColor(linkColor)

        if (isSelectionMode) {
            textView.movementMethod = null
            textView.setTextIsSelectable(false)
            textView.isFocusable = false
            textView.isFocusableInTouchMode = false
            textView.setOnClickListener {
                if (dimmedNoteId == null || dimmedNoteId == noteId) {
                    toggleSelection(noteId)
                }
            }
            textView.setOnLongClickListener {
                if (dimmedNoteId == null || dimmedNoteId == noteId) {
                    toggleSelection(noteId)
                }
                true
            }
        } else {
            textView.movementMethod = LinkMovementMethod.getInstance()
            textView.setTextIsSelectable(true)
            textView.isFocusable = true
            textView.isFocusableInTouchMode = true
            textView.setOnLongClickListener(null)
        }
    }

    private fun setupTaskLinkify(textView: TextView, isLeft: Boolean, context: Context, noteId: Long, isSelectionMode: Boolean, onTaskClick: () -> Unit) {
        if (isSelectionMode) {
            setupLinkify(textView, isLeft, context, noteId, isSelectionMode)
            textView.setOnClickListener {
                if (dimmedNoteId == null || dimmedNoteId == noteId) {
                    toggleSelection(noteId)
                }
            }
            textView.setOnLongClickListener {
                if (dimmedNoteId == null || dimmedNoteId == noteId) {
                    toggleSelection(noteId)
                }
                true
            }
            return
        }

        Linkify.addLinks(textView, Linkify.WEB_URLS or Linkify.EMAIL_ADDRESSES or Linkify.PHONE_NUMBERS)
        val linkColor = if (isLeft) {
            if (ThemeManager.isDark(context)) Color.parseColor("#80CBFF") else Color.parseColor("#0066CC")
        } else {
            Color.parseColor("#C2E7FF")
        }
        textView.setLinkTextColor(linkColor)
        textView.movementMethod = null
        textView.setTextIsSelectable(false)

        textView.setOnTouchListener { v, event ->
            val tv = v as TextView
            val text = tv.text
            if (event.action == MotionEvent.ACTION_UP) {
                var linkClicked = false
                if (text is Spannable) {
                    val x = event.x.toInt() - tv.totalPaddingLeft + tv.scrollX
                    val y = event.y.toInt() - tv.totalPaddingTop + tv.scrollY
                    val layout = tv.layout
                    if (layout != null) {
                        try {
                            val line = layout.getLineForVertical(y)
                            val off = layout.getOffsetForHorizontal(line, x.toFloat())
                            val spans = text.getSpans(off, off, ClickableSpan::class.java)
                            if (spans.isNotEmpty()) {
                                spans[0].onClick(tv)
                                linkClicked = true
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                }
                if (!linkClicked) {
                    onTaskClick()
                }
                return@setOnTouchListener true
            }
            true
        }
        textView.isFocusable = true
        textView.isFocusableInTouchMode = true
    }

    private fun toggleTaskLine(note: Note, lineIndex: Int) {
        val lines = note.content.split("\n").toMutableList()
        if (lineIndex in lines.indices) {
            val line = lines[lineIndex]
            if (line.startsWith("[ ] ")) {
                lines[lineIndex] = "[x] " + line.substring(4)
            } else if (line.startsWith("[x] ") || line.startsWith("[X] ")) {
                lines[lineIndex] = "[ ] " + line.substring(4)
            }
            val newContent = lines.joinToString("\n")
            onTaskToggle?.invoke(note, newContent)
        }
    }
}
