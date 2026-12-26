package com.avalibeyaz.notlar

import android.animation.ObjectAnimator
import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.content.DialogInterface
import android.text.InputType
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.widget.TooltipCompat
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.MenuItemCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.EncryptionMethod
import androidx.recyclerview.widget.RecyclerView
import com.avalibeyaz.notlar.adapter.NotesAdapter
import com.avalibeyaz.notlar.data.BackupManager
import com.avalibeyaz.notlar.db.NotesDatabaseHelper
import com.avalibeyaz.notlar.model.Note
import com.avalibeyaz.notlar.ui.ThemeManager
import com.avalibeyaz.notlar.ui.ThemeMode
import com.google.android.material.appbar.MaterialToolbar
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

class MainActivity : AppCompatActivity() {

    private lateinit var dbHelper: NotesDatabaseHelper
    private lateinit var notesAdapter: NotesAdapter
    private val notesList = mutableListOf<Note>()

    private lateinit var toolbar: MaterialToolbar
    private lateinit var toolbarTitleContainer: View
    private lateinit var tvLastBackup: TextView
    private lateinit var rvNotes: RecyclerView
    private lateinit var swipeRefreshLayout: androidx.swiperefreshlayout.widget.SwipeRefreshLayout
    private lateinit var etNoteInput: EditText
    private lateinit var btnAttachNote: ImageButton
    private lateinit var btnMic: ImageButton
    private lateinit var btnSaveNote: ImageButton
    private lateinit var btnCancelEdit: ImageButton
    private lateinit var tvEmptyNotes: View
    private lateinit var headerBar: View
    private lateinit var inputBarContainer: View

    private lateinit var viewDimOverlay: View
    private lateinit var layoutRecordingBar: View
    private lateinit var viewRedDot: View
    private lateinit var tvRecordingTimer: TextView
    private lateinit var btnCancelRecord: ImageButton
    private lateinit var btnStopRecord: ImageButton

    private var mainMenu: Menu? = null
    private var selectionHeaderView: View? = null
    private var editingNoteId: Long? = null
    private var isFormattingTask: Boolean = false

    private val backPressedCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            if (notesAdapter.isSelectionMode) {
                notesAdapter.exitSelectionMode()
            } else if (editingNoteId != null) {
                cancelEditing()
            } else if (mediaRecorder != null) {
                cancelAudioRecording()
            }
            updateBackPressState()
        }
    }

    private fun updateBackPressState() {
        backPressedCallback.isEnabled = notesAdapter.isSelectionMode || editingNoteId != null || mediaRecorder != null
    }

    private var mediaRecorder: MediaRecorder? = null
    private var recordingOutputFile: File? = null
    private var recordingStartTime: Long = 0L
    private val recordingHandler = Handler(Looper.getMainLooper())
    private val recordingRunnable = object : Runnable {
        override fun run() {
            val elapsedMillis = System.currentTimeMillis() - recordingStartTime
            val seconds = (elapsedMillis / 1000) % 60
            val minutes = (elapsedMillis / (1000 * 60)) % 60
            tvRecordingTimer.text = String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
            recordingHandler.postDelayed(this, 500)
        }
    }

    private val blinkAnimator by lazy {
        ObjectAnimator.ofFloat(viewRedDot, "alpha", 1f, 0.2f).apply {
            duration = 600
            repeatMode = ObjectAnimator.REVERSE
            repeatCount = ObjectAnimator.INFINITE
        }
    }

    private var onMicPermissionResult: ((Boolean) -> Unit)? = null
    private var showAttachmentSheet by mutableStateOf(false)
    private var isCameraDisabled = false

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        val callback = onMicPermissionResult
        onMicPermissionResult = null
        if (isGranted) {
            callback?.invoke(true) ?: startAudioRecording()
        } else {
            callback?.invoke(false)
            showPermissionSettingsDialog(
                getString(R.string.audio_permission_title),
                getString(R.string.audio_permission_rationale)
            )
        }
    }

    private var pendingCameraAction: (() -> Unit)? = null
    private var pendingCameraDeniedAction: (() -> Unit)? = null

    private val requestCameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        val cb = pendingCameraAction
        val deniedCb = pendingCameraDeniedAction
        pendingCameraAction = null
        pendingCameraDeniedAction = null
        if (isGranted) {
            cb?.invoke()
        } else {
            deniedCb?.invoke()
            showPermissionSettingsDialog(
                getString(R.string.camera_permission_title),
                getString(R.string.camera_permission_rationale)
            )
        }
    }

    private val selectImagesLauncher = registerForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            handleSelectedMediaUris(uris, Note.TYPE_IMAGE)
        }
    }

    private val selectFilesLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            handleSelectedMediaUris(uris, Note.TYPE_FILE)
        }
    }

    private val selectBackupFileLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            handleRestoreUri(uri)
        }
    }

    private var cameraImageUri: Uri? = null

    private val takePictureLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            cameraImageUri?.let { uri ->
                handleCameraMediaUri(uri, Note.TYPE_IMAGE)
            }
        }
    }

    private var cameraVideoUri: Uri? = null

    private val captureVideoLauncher = registerForActivityResult(
        ActivityResultContracts.CaptureVideo()
    ) { success ->
        if (success) {
            cameraVideoUri?.let { uri ->
                handleCameraMediaUri(uri, Note.TYPE_FILE)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeManager.applySavedTheme(this)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        checkFirstLaunchDisclaimer()

        try {
            val prefs = getSharedPreferences("notlar_prefs", Context.MODE_PRIVATE)
            if (prefs.getBoolean("auto_backup_enabled", false)) {
                com.avalibeyaz.notlar.worker.AutoBackupScheduler.scheduleAutoBackup(this)
            }
        } catch (e: Throwable) {
            e.printStackTrace()
        }

        dbHelper = NotesDatabaseHelper(this)

        toolbar = findViewById(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayShowTitleEnabled(false)
        toolbarTitleContainer = findViewById(R.id.toolbarTitleContainer)
        tvLastBackup = findViewById(R.id.tvLastBackup)
        updateLastBackupDisplay()

        headerBar = findViewById(R.id.headerBar)
        inputBarContainer = findViewById(R.id.inputBarContainer)
        rvNotes = findViewById(R.id.rvNotes)
        swipeRefreshLayout = findViewById(R.id.swipeRefreshLayout)
        swipeRefreshLayout.setOnRefreshListener {
            if (notesAdapter.displayLimit < notesList.size) {
                notesAdapter.displayLimit += 20
                notesAdapter.updateData(this)
            }
            swipeRefreshLayout.isRefreshing = false
            updateSwipeRefreshState()
        }
        etNoteInput = findViewById(R.id.etNoteInput)
        btnAttachNote = findViewById(R.id.btnAttachNote)
        btnMic = findViewById(R.id.btnMic)
        btnSaveNote = findViewById(R.id.btnSaveNote)
        btnCancelEdit = findViewById(R.id.btnCancelEdit)
        tvEmptyNotes = findViewById(R.id.tvEmptyNotes)

        viewDimOverlay = findViewById(R.id.viewDimOverlay)
        layoutRecordingBar = findViewById(R.id.layoutRecordingBar)
        viewRedDot = findViewById(R.id.viewRedDot)
        tvRecordingTimer = findViewById(R.id.tvRecordingTimer)
        btnCancelRecord = findViewById(R.id.btnCancelRecord)
        btnStopRecord = findViewById(R.id.btnStopRecord)

        TooltipCompat.setTooltipText(btnAttachNote, getString(R.string.attach))
        TooltipCompat.setTooltipText(btnMic, getString(R.string.record_audio))
        TooltipCompat.setTooltipText(btnSaveNote, getString(R.string.save_button))
        TooltipCompat.setTooltipText(btnCancelEdit, getString(R.string.cancel))

        setupEdgeToEdgeInsets()
        setupRecyclerView()
        loadNotes()
        syncMicButtonVisibility()

        handleIncomingIntent(intent)

        btnAttachNote.setOnClickListener {
            val prefs = getSharedPreferences("notlar_prefs", Context.MODE_PRIVATE)
            isCameraDisabled = prefs.getBoolean("disable_camera_recording", false)
            showAttachmentSheet = true
        }

        btnMic.setOnClickListener {
            checkAndStartRecording()
        }

        btnCancelRecord.setOnClickListener {
            cancelAudioRecording()
        }

        btnStopRecord.setOnClickListener {
            stopAudioRecording()
        }

        btnSaveNote.setOnClickListener {
            saveNote()
        }

        btnCancelEdit.setOnClickListener {
            cancelEditing()
        }

        etNoteInput.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (!isFormattingTask && count == 1 && s != null && start < s.length && s[start] == '\n') {
                    etNoteInput.text?.delete(start, start + 1)
                    performEnterTaskMode(etNoteInput)
                    return
                }
                val hasText = !s.isNullOrBlank()
                btnSaveNote.visibility = if (hasText) View.VISIBLE else View.GONE
                btnAttachNote.visibility = if (hasText) View.GONE else View.VISIBLE
                if (editingNoteId != null) {
                    btnCancelEdit.visibility = View.VISIBLE
                }
                syncMicButtonVisibility()
            }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })

        etNoteInput.setOnKeyListener { _, keyCode, event ->
            if (event.action == KeyEvent.ACTION_DOWN) {
                if (keyCode == KeyEvent.KEYCODE_ENTER) {
                    return@setOnKeyListener performEnterTaskMode(etNoteInput)
                } else if (keyCode == KeyEvent.KEYCODE_DEL) {
                    if (performBackspaceTaskMode(etNoteInput)) {
                        return@setOnKeyListener true
                    }
                }
            }
            false
        }

        etNoteInput.setOnEditorActionListener { _, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                saveNote()
                true
            } else if (actionId == EditorInfo.IME_NULL && event != null && event.action == KeyEvent.ACTION_DOWN && event.keyCode == KeyEvent.KEYCODE_ENTER) {
                performEnterTaskMode(etNoteInput)
                true
            } else {
                false
            }
        }

        toolbar.setNavigationOnClickListener {
            if (notesAdapter.isSelectionMode) {
                notesAdapter.exitSelectionMode()
            }
        }

        onBackPressedDispatcher.addCallback(this, backPressedCallback)
        updateBackPressState()

        if (intent?.action == Intent.ACTION_APPLICATION_PREFERENCES) {
            rvNotes.post { showSettingsDialog() }
        }

        val bottomSheetView = androidx.compose.ui.platform.ComposeView(this)
        addContentView(bottomSheetView, android.view.ViewGroup.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT))
        bottomSheetView.setContent {
            com.avalibeyaz.notlar.ui.NotlarAppTheme {
                if (showAttachmentSheet) {
                    @OptIn(ExperimentalMaterial3Api::class)
                    ModalBottomSheet(
                        onDismissRequest = { showAttachmentSheet = false },
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        tonalElevation = 0.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 32.dp, start = 8.dp, end = 8.dp)
                        ) {
                            val options = buildList<Triple<ImageVector, String, () -> Unit>> {
                                add(
                                    Triple(
                                        Icons.AutoMirrored.Filled.InsertDriveFile,
                                        getString(R.string.attach_file)
                                    ) { selectFilesLauncher.launch(arrayOf("*/*")) }
                                )
                                add(
                                    Triple(
                                        Icons.Default.Image,
                                        getString(R.string.attach_image)
                                    ) { selectImagesLauncher.launch("image/*") }
                                )
                                if (!isCameraDisabled) {
                                    add(
                                        Triple(
                                            Icons.Default.PhotoCamera,
                                            getString(R.string.take_photo)
                                        ) { launchCameraPhoto() }
                                    )
                                    add(
                                        Triple(
                                            Icons.Default.Videocam,
                                            getString(R.string.record_video)
                                        ) { launchCameraVideo() }
                                    )
                                }
                            }
                            options.forEach { (icon, title, action) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            action()
                                            showAttachmentSheet = false
                                        }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun checkFirstLaunchDisclaimer() {
        if (!com.avalibeyaz.notlar.data.DisclaimerManager.isDisclaimerAccepted(this)) {
            showDisclaimerDialog()
        }
    }

    private var disclaimerDialogRef: androidx.appcompat.app.AlertDialog? = null

    private fun showDisclaimerDialog() {
        val composeView = androidx.compose.ui.platform.ComposeView(this).apply {
            setContent {
                com.avalibeyaz.notlar.ui.NotlarAppTheme {
                    com.avalibeyaz.notlar.ui.DisclaimerDialog(
                        onAccept = {
                            disclaimerDialogRef?.dismiss()
                        },
                        onDecline = {
                            disclaimerDialogRef?.dismiss()
                            finish()
                        }
                    )
                }
            }
        }

        disclaimerDialogRef = MaterialAlertDialogBuilder(this)
            .setView(composeView)
            .setCancelable(false)
            .create()

        disclaimerDialogRef?.setCanceledOnTouchOutside(false)
        disclaimerDialogRef?.setOnKeyListener { _, keyCode, event ->
            if (keyCode == android.view.KeyEvent.KEYCODE_BACK && event.action == android.view.KeyEvent.ACTION_UP) {
                finish()
                true
            } else {
                false
            }
        }

        disclaimerDialogRef?.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        disclaimerDialogRef?.show()
    }

    private fun syncMicButtonVisibility(forcedDisabled: Boolean? = null) {
        val prefs = getSharedPreferences("notlar_prefs", Context.MODE_PRIVATE)
        val isMicDisabled = forcedDisabled ?: prefs.getBoolean("disable_voice_recording", false)
        val hasText = !etNoteInput.text.isNullOrBlank()

        if (isMicDisabled || hasText) {
            btnMic.visibility = View.GONE
        } else {
            btnMic.visibility = View.VISIBLE
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun checkAndStartRecording() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startAudioRecording()
        } else {
            if (ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.RECORD_AUDIO)) {
                showPermissionRationaleDialog(
                    getString(R.string.audio_permission_title),
                    getString(R.string.audio_permission_rationale)
                ) {
                    requestPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            } else {
                requestPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    private fun startAudioRecording() {
        try {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
            imm?.hideSoftInputFromWindow(etNoteInput.windowToken, 0)

            recordingOutputFile = File.createTempFile("voice_${System.currentTimeMillis()}", ".m4a", cacheDir)
            mediaRecorder = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(this)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }).apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setOutputFile(recordingOutputFile!!.absolutePath)
                prepare()
                start()
            }

            recordingStartTime = System.currentTimeMillis()
            recordingHandler.post(recordingRunnable)
            blinkAnimator.start()

            inputBarContainer.visibility = View.GONE
            viewDimOverlay.visibility = View.VISIBLE
            layoutRecordingBar.visibility = View.VISIBLE
            updateBackPressState()
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, getString(R.string.cannot_open_file), Toast.LENGTH_SHORT).show()
        }
    }

    private fun stopAudioRecording() {
        try {
            recordingHandler.removeCallbacks(recordingRunnable)
            blinkAnimator.cancel()
            viewRedDot.alpha = 1f

            mediaRecorder?.apply {
                stop()
                release()
            }
            mediaRecorder = null
            updateBackPressState()

            val file = recordingOutputFile
            if (file != null && file.exists()) {
                val timeStr = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                val fileName = "${getString(R.string.voice_note)}_$timeStr.m4a"
                val copyResult = copyUriToInternalStorage(Uri.fromFile(file), fileName)
                val internalUriString = copyResult?.first ?: Uri.fromFile(file).toString()
                val fileSize = copyResult?.second ?: file.length()

                val newNote = Note(
                    content = fileName,
                    timestamp = System.currentTimeMillis(),
                    type = Note.TYPE_FILE,
                    mediaUri = internalUriString,
                    fileName = fileName,
                    fileSize = fileSize,
                    isVoiceRecording = true
                )
                val id = dbHelper.insertNote(newNote)
                if (id != -1L) {
                    val savedNote = newNote.copy(id = id)
                    notesList.add(savedNote)
                    notesAdapter.updateData(this)
                    if (notesAdapter.itemCount > 0) {
                        rvNotes.smoothScrollToPosition(notesAdapter.itemCount - 1)
                    }
                    updateEmptyState()
                }
                file.delete()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            viewDimOverlay.visibility = View.GONE
            layoutRecordingBar.visibility = View.GONE
            inputBarContainer.visibility = View.VISIBLE
        }
    }

    private fun cancelAudioRecording() {
        try {
            recordingHandler.removeCallbacks(recordingRunnable)
            blinkAnimator.cancel()
            viewRedDot.alpha = 1f

            mediaRecorder?.apply {
                stop()
                release()
            }
            mediaRecorder = null
            updateBackPressState()
            recordingOutputFile?.delete()
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            viewDimOverlay.visibility = View.GONE
            layoutRecordingBar.visibility = View.GONE
            inputBarContainer.visibility = View.VISIBLE
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_main, menu)
        mainMenu = menu

        updateSelectionToolbar(notesAdapter.selectedNoteIds.size)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (editingNoteId != null) return true
        return when (item.itemId) {
            R.id.action_edit_selected -> {
                val selectedNotes = notesAdapter.getSelectedNotes()
                if (selectedNotes.size == 1) {
                    val note = selectedNotes[0]
                    if (note.type == Note.TYPE_TEXT) {
                        editingNoteId = note.id
                        updateBackPressState()
                        notesAdapter.dimmedNoteId = note.id
                        notesAdapter.notifyDataSetChanged()
                        viewDimOverlay.visibility = View.VISIBLE
                        btnCancelEdit.visibility = View.VISIBLE
                        etNoteInput.setText(note.content)
                        etNoteInput.setSelection(note.content.length)
                        etNoteInput.requestFocus()
                        val imm = getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
                        imm.showSoftInput(etNoteInput, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
                    } else if (note.type == Note.TYPE_FILE || note.type == Note.TYPE_IMAGE) {
                        showRenameFileDialog(note)
                    }
                }
                notesAdapter.exitSelectionMode()
                true
            }
            R.id.action_copy_selected -> {
                val selectedNotes = notesAdapter.getSelectedNotes()
                val textToCopy = selectedNotes.joinToString("\n") { it.content }
                copyToClipboard(textToCopy)
                notesAdapter.exitSelectionMode()
                true
            }
            R.id.action_forward_selected -> {
                val selectedNotes = notesAdapter.getSelectedNotes()
                if (selectedNotes.isNotEmpty()) {
                    if (selectedNotes.size == 1) {
                        forwardSingleNote(selectedNotes[0])
                    } else {
                        val uriList = ArrayList<Uri>()
                        val textBuilder = StringBuilder()

                        for (note in selectedNotes) {
                            if (note.content.isNotBlank() && note.content != note.fileName) {
                                textBuilder.append(note.content).append("\n")
                            }
                            val uriString = note.mediaUri
                            if (!uriString.isNullOrBlank()) {
                                try {
                                    val uri = if (uriString.startsWith("file://")) {
                                        val file = File(Uri.parse(uriString).path ?: "")
                                        androidx.core.content.FileProvider.getUriForFile(
                                            this,
                                            "${packageName}.fileprovider",
                                            file
                                        )
                                    } else {
                                        Uri.parse(uriString)
                                    }
                                    uriList.add(uri)
                                } catch (_: Exception) {}
                            }
                        }

                        val combinedText = textBuilder.toString().trim()

                        if (uriList.isNotEmpty()) {
                            val shareIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                                type = "*/*"
                                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uriList)
                                if (combinedText.isNotBlank()) {
                                    putExtra(Intent.EXTRA_TEXT, combinedText)
                                }
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            startActivity(Intent.createChooser(shareIntent, null))
                        } else if (combinedText.isNotBlank()) {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, combinedText)
                            }
                            startActivity(Intent.createChooser(shareIntent, null))
                        }
                    }
                }
                true
            }
            R.id.action_restore -> {
                Toast.makeText(this, getString(R.string.select_backup_file), Toast.LENGTH_SHORT).show()
                selectBackupFileLauncher.launch(arrayOf("*/*"))
                true
            }
            R.id.action_backup -> {
                backupDatabase()
                true
            }
            R.id.action_settings -> {
                showSettingsDialog()
                true
            }
            R.id.action_about -> {
                showAboutDialog()
                true
            }
            R.id.action_delete_selected -> {
                confirmDeleteSelectedNotes()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun forwardSingleNote(note: Note) {
        val uriString = note.mediaUri
        if (!uriString.isNullOrBlank()) {
            try {
                val uri = if (uriString.startsWith("file://")) {
                    val file = File(Uri.parse(uriString).path ?: "")
                    androidx.core.content.FileProvider.getUriForFile(
                        this,
                        "${packageName}.fileprovider",
                        file
                    )
                } else {
                    Uri.parse(uriString)
                }
                val mimeType = when (note.type) {
                    Note.TYPE_IMAGE -> "image/*"
                    else -> contentResolver.getType(uri) ?: "*/*"
                }
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = mimeType
                    putExtra(Intent.EXTRA_STREAM, uri)
                    if (note.content.isNotBlank() && note.content != note.fileName) {
                        putExtra(Intent.EXTRA_TEXT, note.content)
                    }
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                startActivity(Intent.createChooser(shareIntent, null))
            } catch (e: Exception) {
                e.printStackTrace()
                shareTextOnly(listOf(note))
            }
        } else {
            shareTextOnly(listOf(note))
        }
    }

    private fun shareTextOnly(selectedNotes: List<Note>) {
        val textToShare = selectedNotes.joinToString("\n") { it.content }
        val sendIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, textToShare)
            type = "text/plain"
        }
        startActivity(Intent.createChooser(sendIntent, null))
    }

    private fun styleDialogInput(input: EditText) {
        input.setTextColor(ThemeManager.themeColor(this, com.google.android.material.R.attr.colorOnSurfaceVariant))
        input.setHintTextColor(ThemeManager.themeColor(this, R.attr.inputHintColor))
    }

    private fun showProgressDialog(message: String): androidx.appcompat.app.AlertDialog {
        val composeView = androidx.compose.ui.platform.ComposeView(this).apply {
            setContent {
                com.avalibeyaz.notlar.ui.NotlarAppTheme {
                    androidx.compose.foundation.layout.Box(
                        modifier = androidx.compose.ui.Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = androidx.compose.ui.Alignment.Center
                    ) {
                        androidx.compose.foundation.layout.Column(
                            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
                        ) {
                            androidx.compose.material3.CircularProgressIndicator(
                                color = androidx.compose.material3.MaterialTheme.colorScheme.primary
                            )
                            androidx.compose.foundation.layout.Spacer(modifier = androidx.compose.ui.Modifier.height(16.dp))
                            androidx.compose.material3.Text(
                                text = message,
                                style = androidx.compose.material3.MaterialTheme.typography.bodyLarge,
                                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
        return MaterialAlertDialogBuilder(this)
            .setView(composeView)
            .setCancelable(false)
            .create()
    }

    private fun backupDatabase() {
        if (notesList.isEmpty()) return

        val input = android.widget.EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            hint = getString(R.string.backup_password_hint)
        }
        styleDialogInput(input)
        val container = android.widget.FrameLayout(this).apply {
            setPadding(48, 24, 48, 0)
            addView(input)
        }

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.backup_password_title))
            .setMessage(getString(R.string.backup_password_message))
            .setView(container)
            .setPositiveButton(getString(R.string.backup), null)
            .setNegativeButton(getString(R.string.cancel), null)
            .create()

        dialog.setOnShowListener {
            val positiveButton = dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE)
            positiveButton.isEnabled = false
            positiveButton.alpha = 0.4f
            input.addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    val isNotEmpty = !s.isNullOrEmpty()
                    positiveButton.isEnabled = isNotEmpty
                    positiveButton.alpha = if (isNotEmpty) 1.0f else 0.4f
                }
                override fun afterTextChanged(s: android.text.Editable?) {}
            })
            positiveButton.setOnClickListener {
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
                imm?.hideSoftInputFromWindow(input.windowToken, 0)
                
                val password = input.text.toString()
                dialog.dismiss()
                val progressDialog = showProgressDialog(getString(R.string.backing_up))
                progressDialog.show()
                lifecycleScope.launch(Dispatchers.IO) {
                    val startTime = System.currentTimeMillis()
                    performBackup(password)
                    val elapsedTime = System.currentTimeMillis() - startTime
                    if (elapsedTime < 600) {
                        kotlinx.coroutines.delay(600 - elapsedTime)
                    }
                    withContext(Dispatchers.Main) {
                        progressDialog.dismiss()
                    }
                }
            }
        }
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        dialog.show()

        input.requestFocus()
        input.post {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private suspend fun performBackup(password: String) {
        val success = withContext(Dispatchers.IO) {
            BackupManager.performBackup(this@MainActivity, password)
        }
        withContext(Dispatchers.Main) {
            if (success) {
                updateLastBackupDisplay()
                val timeStr = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                val fileName = "notlar_$timeStr.not"
                Toast.makeText(this@MainActivity, getString(R.string.backup_success, fileName), Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(this@MainActivity, getString(R.string.backup_failed), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun handleRestoreUri(uri: Uri) {
        try {
            val fileName = getFileNameFromUri(uri) ?: ""
            val isValidExtension = fileName.endsWith(".not", true) ||
                    fileName.endsWith(".zip", true) ||
                    fileName.endsWith(".not.zip", true)
            if (!isValidExtension) {
                Toast.makeText(this, getString(R.string.invalid_backup_file), Toast.LENGTH_SHORT).show()
                return
            }

            val tempZipFile = File.createTempFile("restore_check_", ".zip", cacheDir)
            contentResolver.openInputStream(uri)?.use { input ->
                tempZipFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }

            val zipFile = ZipFile(tempZipFile)
            val isEncrypted = zipFile.isEncrypted

            if (isEncrypted) {
                tempZipFile.delete()
                showRestorePasswordDialog(uri)
            } else {
                performUnencryptedRestore(tempZipFile)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, getString(R.string.restore_failed), Toast.LENGTH_SHORT).show()
        }
    }

    private fun performUnencryptedRestore(tempZipFile: File) {
        val progressDialog = showProgressDialog(getString(R.string.restoring))
        progressDialog.show()

        lifecycleScope.launch(Dispatchers.IO) {
            val startTime = System.currentTimeMillis()
            try {
                val tempExtractDir = File(cacheDir, "restore_extract_${System.currentTimeMillis()}")
                tempExtractDir.mkdirs()

                val zipFile = ZipFile(tempZipFile)
                zipFile.extractAll(tempExtractDir.absolutePath)
                tempZipFile.delete()

                val payloadZip = File(tempExtractDir, "payload.zip")
                if (payloadZip.exists()) {
                    val innerExtractDir = File(cacheDir, "inner_extract_${System.currentTimeMillis()}")
                    innerExtractDir.mkdirs()
                    try {
                        val innerZip = ZipFile(payloadZip)
                        innerZip.extractAll(innerExtractDir.absolutePath)
                        payloadZip.delete()
                        innerExtractDir.listFiles()?.forEach { file ->
                            val dest = File(tempExtractDir, file.name)
                            if (file.isDirectory) {
                                file.copyRecursively(dest, overwrite = true)
                                file.deleteRecursively()
                            } else {
                                file.copyTo(dest, overwrite = true)
                                file.delete()
                            }
                        }
                    } finally {
                        innerExtractDir.deleteRecursively()
                    }
                }

                val elapsedTime = System.currentTimeMillis() - startTime
                if (elapsedTime < 600) {
                    kotlinx.coroutines.delay(600 - elapsedTime)
                }

                withContext(Dispatchers.Main) {
                    progressDialog.dismiss()

                    if (notesList.isEmpty()) {
                        performRestoreExtracted(tempExtractDir, merge = false)
                    } else {
                        MaterialAlertDialogBuilder(this@MainActivity)
                            .setTitle(getString(R.string.merge_dialog_title))
                            .setPositiveButton(getString(R.string.merge_dialog_yes)) { _, _ ->
                                performRestoreExtracted(tempExtractDir, merge = true)
                            }
                            .setNegativeButton(getString(R.string.merge_dialog_no)) { _, _ ->
                                performRestoreExtracted(tempExtractDir, merge = false)
                            }
                            .show()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                tempZipFile.delete()
                withContext(Dispatchers.Main) {
                    progressDialog.dismiss()
                    Toast.makeText(this@MainActivity, getString(R.string.restore_failed), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun showRestorePasswordDialog(uri: Uri) {
        val input = android.widget.EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            hint = getString(R.string.restore_password_hint)
        }
        styleDialogInput(input)

        val errorTextView = TextView(this).apply {
            setTextColor(android.graphics.Color.RED)
            textSize = 14f
            visibility = View.GONE
            setPadding(0, 8, 0, 0)
        }

        val layout = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(48, 24, 48, 0)
            addView(input)
            addView(errorTextView)
        }

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.restore_password_title))
            .setMessage(getString(R.string.restore_password_message))
            .setView(layout)
            .setPositiveButton(getString(R.string.restore), null)
            .setNegativeButton(getString(R.string.cancel), null)
            .create()

        dialog.setOnShowListener {
            val positiveButton = dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE)
            positiveButton.isEnabled = false
            positiveButton.alpha = 0.4f
            input.addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    val isNotEmpty = !s.isNullOrEmpty()
                    positiveButton.isEnabled = isNotEmpty
                    positiveButton.alpha = if (isNotEmpty) 1.0f else 0.4f
                }
                override fun afterTextChanged(s: android.text.Editable?) {}
            })
            positiveButton.setOnClickListener {
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
                imm?.hideSoftInputFromWindow(input.windowToken, 0)
                
                val password = input.text.toString()
                
                val progressDialog = showProgressDialog(getString(R.string.restoring))
                progressDialog.show()

                lifecycleScope.launch(Dispatchers.IO) {
                    val startTime = System.currentTimeMillis()
                    val tempZipFile = File.createTempFile("restore_", ".zip", cacheDir)
                    try {
                        contentResolver.openInputStream(uri)?.use { inputStream ->
                            tempZipFile.outputStream().use { outputStream ->
                                inputStream.copyTo(outputStream)
                            }
                        }

                        val tempExtractDir = File(cacheDir, "restore_extract_${System.currentTimeMillis()}")
                        tempExtractDir.mkdirs()

                        val zipFile = ZipFile(tempZipFile, password.toCharArray())
                        if (zipFile.isEncrypted) {
                            zipFile.setPassword(password.toCharArray())
                        }
                        zipFile.extractAll(tempExtractDir.absolutePath)
                        tempZipFile.delete()

                        val payloadZip = File(tempExtractDir, "payload.zip")
                        if (payloadZip.exists()) {
                            val innerExtractDir = File(cacheDir, "inner_extract_${System.currentTimeMillis()}")
                            innerExtractDir.mkdirs()
                            try {
                                val innerZip = ZipFile(payloadZip)
                                innerZip.extractAll(innerExtractDir.absolutePath)
                                payloadZip.delete()
                                innerExtractDir.listFiles()?.forEach { file ->
                                    val dest = File(tempExtractDir, file.name)
                                    if (file.isDirectory) {
                                        file.copyRecursively(dest, overwrite = true)
                                        file.deleteRecursively()
                                    } else {
                                        file.copyTo(dest, overwrite = true)
                                        file.delete()
                                    }
                                }
                            } finally {
                                innerExtractDir.deleteRecursively()
                            }
                        }

                        val elapsedTime = System.currentTimeMillis() - startTime
                        if (elapsedTime < 600) {
                            kotlinx.coroutines.delay(600 - elapsedTime)
                        }

                        withContext(Dispatchers.Main) {
                            progressDialog.dismiss()
                            dialog.dismiss()

                            if (notesList.isEmpty()) {
                                performRestoreExtracted(tempExtractDir, merge = false)
                            } else {
                                MaterialAlertDialogBuilder(this@MainActivity)
                                    .setTitle(getString(R.string.merge_dialog_title))
                                    .setPositiveButton(getString(R.string.merge_dialog_yes)) { _, _ ->
                                        performRestoreExtracted(tempExtractDir, merge = true)
                                    }
                                    .setNegativeButton(getString(R.string.merge_dialog_no)) { _, _ ->
                                        performRestoreExtracted(tempExtractDir, merge = false)
                                    }
                                    .show()
                            }
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                        tempZipFile.delete()
                        withContext(Dispatchers.Main) {
                            progressDialog.dismiss()
                            errorTextView.text = getString(R.string.wrong_password_error)
                            errorTextView.visibility = View.VISIBLE
                        }
                    }
                }
            }
        }

        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        dialog.show()

        input.requestFocus()
        input.post {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private fun performRestoreExtracted(tempExtractDir: File, merge: Boolean) {
        try {
            val currentDbFile = getDatabasePath("notlar.db")
            val extractedDbFile = File(tempExtractDir, "notlar.db")
            val extractedFilesDir = File(tempExtractDir, "files")

            if (extractedFilesDir.exists() && extractedFilesDir.isDirectory) {
                extractedFilesDir.listFiles()?.forEach { file ->
                    if (file.isFile) {
                        val destFile = File(filesDir, file.name)
                        file.copyTo(destFile, overwrite = true)
                    }
                }
            }

            if (extractedDbFile.exists()) {
                if (merge) {
                    val tempDb = android.database.sqlite.SQLiteDatabase.openDatabase(
                        extractedDbFile.absolutePath,
                        null,
                        android.database.sqlite.SQLiteDatabase.OPEN_READONLY
                    )
                    val cursor = tempDb.rawQuery("SELECT * FROM notes ORDER BY timestamp ASC", null)
                    if (cursor.moveToFirst()) {
                        val contentIndex = cursor.getColumnIndexOrThrow("content")
                        val timestampIndex = cursor.getColumnIndexOrThrow("timestamp")
                        val typeIndex = cursor.getColumnIndexOrThrow("type")
                        val mediaUriIndex = cursor.getColumnIndexOrThrow("media_uri")
                        val fileNameIndex = cursor.getColumnIndexOrThrow("file_name")
                        val fileSizeIndex = cursor.getColumnIndexOrThrow("file_size")
                        val isVoiceRecordingIndex = cursor.getColumnIndex("is_voice_recording")

                        do {
                            val typeStr = cursor.getString(typeIndex) ?: Note.TYPE_TEXT
                            val fileSizeVal = if (!cursor.isNull(fileSizeIndex)) cursor.getLong(fileSizeIndex) else null
                            val fName = cursor.getString(fileNameIndex)?.lowercase() ?: ""
                            val mUri = cursor.getString(mediaUriIndex)?.lowercase() ?: ""
                            val isVoiceVal = if (isVoiceRecordingIndex != -1 && !cursor.isNull(isVoiceRecordingIndex)) {
                                cursor.getInt(isVoiceRecordingIndex) == 1
                            } else {
                                fName.startsWith("voice note") || fName.startsWith("ses kaydı") || fName.startsWith("voice_") || mUri.contains("voice_")
                            }

                            val note = Note(
                                content = cursor.getString(contentIndex),
                                timestamp = cursor.getLong(timestampIndex),
                                type = typeStr,
                                mediaUri = cursor.getString(mediaUriIndex),
                                fileName = cursor.getString(fileNameIndex),
                                fileSize = fileSizeVal,
                                isVoiceRecording = isVoiceVal
                            )
                            dbHelper.insertNote(note)
                        } while (cursor.moveToNext())
                    }
                    cursor.close()
                    tempDb.close()
                } else {
                    extractedDbFile.copyTo(currentDbFile, overwrite = true)
                }
            }

            val extractedPrefsFile = File(tempExtractDir, "shared_prefs/notlar_prefs.xml")
            if (extractedPrefsFile.exists()) {
                BackupManager.restorePreferencesFromFile(this, extractedPrefsFile)
            }

            BackupManager.setLastBackupTimestamp(this, System.currentTimeMillis())

            tempExtractDir.deleteRecursively()

            val prefs = getSharedPreferences("notlar_prefs", Context.MODE_PRIVATE)
            val restoredTheme = ThemeManager.getThemeMode(this)
            ThemeManager.applyNightMode(restoredTheme)

            if (prefs.getBoolean("auto_backup_enabled", false)) {
                com.avalibeyaz.notlar.worker.AutoBackupScheduler.scheduleAutoBackup(this)
            } else {
                com.avalibeyaz.notlar.worker.AutoBackupScheduler.cancelAutoBackup(this)
            }

            Toast.makeText(this, getString(R.string.restore_success), Toast.LENGTH_SHORT).show()
            recreate()
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, getString(R.string.restore_failed), Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupEdgeToEdgeInsets() {
        val rootLayout = findViewById<View>(R.id.rootLayout)
        ViewCompat.setOnApplyWindowInsetsListener(rootLayout) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())

            headerBar.setPadding(
                headerBar.paddingLeft,
                systemBars.top,
                headerBar.paddingRight,
                headerBar.paddingBottom
            )

            val bottomPadding = if (ime.bottom > 0) ime.bottom else systemBars.bottom
            inputBarContainer.setPadding(
                inputBarContainer.paddingLeft,
                inputBarContainer.paddingTop,
                inputBarContainer.paddingRight,
                bottomPadding + 8
            )
            layoutRecordingBar.setPadding(
                layoutRecordingBar.paddingLeft,
                layoutRecordingBar.paddingTop,
                layoutRecordingBar.paddingRight,
                bottomPadding + 8
            )

            insets
        }
    }

    private fun performEnterTaskMode(et: EditText): Boolean {
        val editable = et.text ?: return false
        val start = et.selectionStart
        val end = et.selectionEnd
        if (start < 0) return false

        if (start != end) {
            val minSel = minOf(start, end)
            val maxSel = maxOf(start, end)
            editable.delete(minSel, maxSel)
        }

        val selPos = et.selectionStart
        val textStr = editable.toString()

        val lineStart = if (selPos > 0) textStr.lastIndexOf('\n', selPos - 1) + 1 else 0
        val lineEnd = textStr.indexOf('\n', selPos).let { if (it == -1) textStr.length else it }
        val currentLine = textStr.substring(lineStart, lineEnd)

        val isUnchecked = currentLine.startsWith("[ ] ")
        val isChecked = currentLine.startsWith("[x] ") || currentLine.startsWith("[X] ")
        val hasPrefix = isUnchecked || isChecked

        isFormattingTask = true
        try {
            if (hasPrefix) {
                if (currentLine == "[ ] " || currentLine == "[x] " || currentLine == "[X] ") {
                    editable.replace(lineStart, lineEnd, "")
                    et.setSelection(lineStart)
                    return true
                } else {
                    editable.insert(selPos, "\n[ ] ")
                    et.setSelection(selPos + 5)
                    return true
                }
            } else {
                if (currentLine.isBlank()) {
                    editable.replace(lineStart, lineEnd, "[ ] ")
                    et.setSelection(lineStart + 4)
                    return true
                } else {
                    editable.insert(lineStart, "[ ] ")
                    val newSelPos = selPos + 4
                    editable.insert(newSelPos, "\n[ ] ")
                    et.setSelection(newSelPos + 5)
                    return true
                }
            }
        } finally {
            isFormattingTask = false
        }
    }

    private fun performBackspaceTaskMode(et: EditText): Boolean {
        val editable = et.text ?: return false
        val selStart = et.selectionStart
        val selEnd = et.selectionEnd
        if (selStart != selEnd || selStart <= 0) return false

        val textStr = editable.toString()
        val lineStart = textStr.lastIndexOf('\n', selStart - 1) + 1

        if (selStart == lineStart + 4) {
            val prefix = textStr.substring(lineStart, selStart)
            if (prefix == "[ ] " || prefix == "[x] " || prefix == "[X] ") {
                isFormattingTask = true
                try {
                    editable.delete(lineStart, selStart)
                    et.setSelection(lineStart)
                    return true
                } finally {
                    isFormattingTask = false
                }
            }
        }
        return false
    }

    private fun setupRecyclerView() {
        val layoutManager = LinearLayoutManager(this)
        layoutManager.stackFromEnd = true
        rvNotes.layoutManager = layoutManager

        val prefs = getSharedPreferences("notlar_prefs", Context.MODE_PRIVATE)
        val savedAlignment = prefs.getString("alignment_mode", NotesAdapter.ALIGN_RIGHT) ?: NotesAdapter.ALIGN_RIGHT

        notesAdapter = NotesAdapter(
            notes = notesList,
            onSelectionChange = { selectedCount ->
                updateSelectionToolbar(selectedCount)
                updateBackPressState()
            },
            onMediaClick = { note ->
                openMediaNote(note)
            },
            onNoteLongClick = { note ->
                notesAdapter.startSelectionMode(note.id)
            },
            onTaskToggle = { note, newContent ->
                dbHelper.updateNote(note.id, newContent, note.timestamp)
                val index = notesList.indexOfFirst { it.id == note.id }
                if (index != -1) {
                    notesList[index] = note.copy(content = newContent)
                    notesAdapter.updateData(this)
                }
            },
            onAddTitleClick = { note ->
                showAddTitleDialog(note)
            },
            onRenameClick = { note ->
                showRenameFileDialog(note)
            },
            onDisplayLimitChanged = {
                updateSwipeRefreshState()
            }
        ).apply {
            alignmentMode = savedAlignment
        }
        rvNotes.adapter = notesAdapter
        setupSwipeToSelect()
    }

    private fun setupSwipeToSelect() {
        val swipeCallback = object : ItemTouchHelper.SimpleCallback(
            0,
            ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT
        ) {
            override fun getSwipeDirs(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder
            ): Int {
                if (viewHolder !is NotesAdapter.NoteViewHolder) return 0
                if (notesAdapter.dimmedNoteId != null) return 0
                return super.getSwipeDirs(recyclerView, viewHolder)
            }

            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean = false

            override fun getSwipeThreshold(viewHolder: RecyclerView.ViewHolder): Float {
                return 0.2f
            }

            override fun onChildDraw(
                c: Canvas,
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                dX: Float,
                dY: Float,
                actionState: Int,
                isCurrentlyActive: Boolean
            ) {
                if (actionState == ItemTouchHelper.ACTION_STATE_SWIPE) {
                    val maxSwipePx = 100f * recyclerView.resources.displayMetrics.density
                    val sign = if (dX < 0) -1f else 1f
                    val absDx = kotlin.math.abs(dX)
                    val limitedDx = sign * kotlin.math.min(absDx * 0.4f, maxSwipePx)
                    super.onChildDraw(c, recyclerView, viewHolder, limitedDx, dY, actionState, isCurrentlyActive)
                } else {
                    super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive)
                }
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val pos = viewHolder.adapterPosition
                if (pos != RecyclerView.NO_POSITION) {
                    val note = notesAdapter.getNoteAt(pos)
                    if (note != null) {
                        if (notesAdapter.isSelectionMode) {
                            notesAdapter.toggleSelection(note.id)
                        } else {
                            notesAdapter.startSelectionMode(note.id)
                        }
                    }
                }
                notesAdapter.notifyItemChanged(pos)
            }

            override fun clearView(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder
            ) {
                super.clearView(recyclerView, viewHolder)
                viewHolder.itemView.translationX = 0f
            }
        }

        val itemTouchHelper = ItemTouchHelper(swipeCallback)
        itemTouchHelper.attachToRecyclerView(rvNotes)
    }

    private fun updateSelectionToolbar(selectedCount: Int) {
        val menu = mainMenu ?: return

        val settingsItem = menu.findItem(R.id.action_settings)
        val aboutItem = menu.findItem(R.id.action_about)
        val backupItem = menu.findItem(R.id.action_backup)
        val restoreItem = menu.findItem(R.id.action_restore)
        val deleteSelectedItem = menu.findItem(R.id.action_delete_selected)
        val copySelectedItem = menu.findItem(R.id.action_copy_selected)
        val forwardSelectedItem = menu.findItem(R.id.action_forward_selected)
        val editSelectedItem = menu.findItem(R.id.action_edit_selected)

        settingsItem?.let { MenuItemCompat.setTooltipText(it, getString(R.string.settings)) }
        aboutItem?.let { MenuItemCompat.setTooltipText(it, getString(R.string.about)) }
        backupItem?.let { MenuItemCompat.setTooltipText(it, getString(R.string.backup)) }
        restoreItem?.let { MenuItemCompat.setTooltipText(it, getString(R.string.restore)) }
        copySelectedItem?.let { MenuItemCompat.setTooltipText(it, getString(R.string.copy_selected)) }
        forwardSelectedItem?.let { MenuItemCompat.setTooltipText(it, getString(R.string.forward_selected)) }
        editSelectedItem?.let { MenuItemCompat.setTooltipText(it, getString(R.string.edit_selected)) }

        if (notesAdapter.isSelectionMode) {
            toolbarTitleContainer.visibility = View.GONE
            tvLastBackup.visibility = View.GONE
            supportActionBar?.setDisplayShowTitleEnabled(false)
            if (selectionHeaderView == null) {
                selectionHeaderView = LayoutInflater.from(this).inflate(R.layout.layout_selection_header, toolbar, false)
                supportActionBar?.setDisplayShowCustomEnabled(true)
                supportActionBar?.customView = selectionHeaderView
            } else {
                supportActionBar?.setDisplayShowCustomEnabled(true)
            }

            val tvSelectionCount = selectionHeaderView?.findViewById<TextView>(R.id.tvSelectionCount)
            val btnToggleSelectAll = selectionHeaderView?.findViewById<ImageButton>(R.id.btnToggleSelectAll)

            tvSelectionCount?.text = selectedCount.toString()

            toolbar.navigationIcon = ContextCompat.getDrawable(this, R.drawable.ic_close)
            toolbar.navigationContentDescription = getString(R.string.cancel)

            settingsItem?.isVisible = false
            aboutItem?.isVisible = false
            backupItem?.isVisible = false
            restoreItem?.isVisible = false

            val selectedNotes = notesAdapter.getSelectedNotes()
            val allText = selectedNotes.isNotEmpty() && selectedNotes.all { it.type == Note.TYPE_TEXT }
            val allShareable = notesAdapter.isSelectionShareableTogether(notesAdapter.selectedNoteIds)

            deleteSelectedItem?.isVisible = selectedCount > 0
            copySelectedItem?.isVisible = selectedCount > 0 && allText
            forwardSelectedItem?.isVisible = selectedCount > 0 && allShareable
            editSelectedItem?.isVisible = (selectedCount == 1)

            deleteSelectedItem?.let {
                it.title = getString(R.string.delete)
                MenuItemCompat.setTooltipText(it, getString(R.string.delete))
            }

            if (selectedCount == notesList.size && notesList.isNotEmpty()) {
                btnToggleSelectAll?.setImageResource(R.drawable.ic_deselect_all)
                btnToggleSelectAll?.contentDescription = getString(R.string.deselect_all)
                btnToggleSelectAll?.let { TooltipCompat.setTooltipText(it, getString(R.string.deselect_all)) }
                btnToggleSelectAll?.setOnClickListener {
                    notesAdapter.deselectAll()
                }
            } else {
                btnToggleSelectAll?.setImageResource(R.drawable.ic_select_all)
                btnToggleSelectAll?.contentDescription = getString(R.string.select_all)
                btnToggleSelectAll?.let { TooltipCompat.setTooltipText(it, getString(R.string.select_all)) }
                btnToggleSelectAll?.setOnClickListener {
                    notesAdapter.selectAll()
                }
            }
        } else {
            supportActionBar?.setDisplayShowCustomEnabled(false)
            supportActionBar?.setDisplayShowTitleEnabled(false)
            toolbarTitleContainer.visibility = View.VISIBLE
            tvLastBackup.visibility = View.VISIBLE
            toolbar.navigationIcon = null

            settingsItem?.isVisible = true
            aboutItem?.isVisible = true
            backupItem?.isVisible = notesList.isNotEmpty()
            restoreItem?.isVisible = true
            deleteSelectedItem?.isVisible = false
            copySelectedItem?.isVisible = false
            forwardSelectedItem?.isVisible = false
            editSelectedItem?.isVisible = false
        }
    }

    private fun loadNotes() {
        notesList.clear()
        notesList.addAll(dbHelper.getAllNotes())
        notesAdapter.displayLimit = 20
        notesAdapter.updateData(this)
        updateEmptyState()

        if (notesAdapter.itemCount > 0) {
            rvNotes.post {
                rvNotes.smoothScrollToPosition(notesAdapter.itemCount - 1)
            }
        }
    }

    private fun launchCameraPhoto() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            performLaunchCameraPhoto()
        } else {
            pendingCameraAction = { performLaunchCameraPhoto() }
            if (ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.CAMERA)) {
                showPermissionRationaleDialog(
                    getString(R.string.camera_permission_title),
                    getString(R.string.camera_permission_rationale)
                ) {
                    requestCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            } else {
                requestCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }

    private fun performLaunchCameraPhoto() {
        try {
            val photoFile = File.createTempFile("photo_${System.currentTimeMillis()}", ".jpg", cacheDir)
            cameraImageUri = androidx.core.content.FileProvider.getUriForFile(
                this,
                "${packageName}.fileprovider",
                photoFile
            )
            cameraImageUri?.let { takePictureLauncher.launch(it) }
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, getString(R.string.cannot_open_file), Toast.LENGTH_SHORT).show()
        }
    }

    private fun launchCameraVideo() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            performLaunchCameraVideo()
        } else {
            pendingCameraAction = { performLaunchCameraVideo() }
            if (ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.CAMERA)) {
                showPermissionRationaleDialog(
                    getString(R.string.camera_permission_title),
                    getString(R.string.camera_permission_rationale)
                ) {
                    requestCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            } else {
                requestCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }

    private fun performLaunchCameraVideo() {
        try {
            val videoFile = File.createTempFile("video_${System.currentTimeMillis()}", ".mp4", cacheDir)
            cameraVideoUri = androidx.core.content.FileProvider.getUriForFile(
                this,
                "${packageName}.fileprovider",
                videoFile
            )
            cameraVideoUri?.let { captureVideoLauncher.launch(it) }
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, getString(R.string.cannot_open_file), Toast.LENGTH_SHORT).show()
        }
    }

    private fun handleCameraMediaUri(uri: Uri, type: String) {
        val fileName = getFileNameFromUri(uri) ?: "capture_${System.currentTimeMillis()}"
        val copyResult = copyUriToInternalStorage(uri, fileName)
        val internalUriString = copyResult?.first ?: uri.toString()
        val fileSize = copyResult?.second ?: 0L

        val newNote = Note(
            content = fileName,
            timestamp = System.currentTimeMillis(),
            type = type,
            mediaUri = internalUriString,
            fileName = fileName,
            fileSize = fileSize
        )
        val id = dbHelper.insertNote(newNote)
        if (id != -1L) {
            val savedNote = newNote.copy(id = id)
            notesList.add(savedNote)
            notesAdapter.updateData(this)
            if (notesAdapter.itemCount > 0) {
                rvNotes.smoothScrollToPosition(notesAdapter.itemCount - 1)
            }
            updateEmptyState()
        }
    }

    private fun handleSelectedMediaUris(uris: List<Uri>, requestedType: String) {
        val timestamp = System.currentTimeMillis()
        var insertedCount = 0

        for (uri in uris) {
            val fileName = getFileNameFromUri(uri)
            val mimeType = contentResolver.getType(uri) ?: ""

            var effectiveType = requestedType
            if (effectiveType == Note.TYPE_IMAGE) {
                if (mimeType.isNotBlank() && !isImageFile(fileName, mimeType)) {
                    effectiveType = Note.TYPE_FILE
                }
            } else if (effectiveType == Note.TYPE_FILE) {
                if (isImageFile(fileName, mimeType)) {
                    effectiveType = Note.TYPE_IMAGE
                }
            }

            val copyResult = copyUriToInternalStorage(uri, fileName)
            val internalUriString = copyResult?.first ?: uri.toString()
            val fileSize = copyResult?.second ?: 0L

            val newNote = Note(
                content = fileName ?: "",
                timestamp = timestamp + insertedCount,
                type = effectiveType,
                mediaUri = internalUriString,
                fileName = fileName,
                fileSize = fileSize
            )
            val id = dbHelper.insertNote(newNote)
            if (id != -1L) {
                val savedNote = newNote.copy(id = id)
                notesList.add(savedNote)
                insertedCount++
            }
        }

        if (insertedCount > 0) {
            notesAdapter.updateData(this)
            if (notesAdapter.itemCount > 0) {
                rvNotes.smoothScrollToPosition(notesAdapter.itemCount - 1)
            }
            updateEmptyState()
        }
    }

    private fun copyUriToInternalStorage(uri: Uri, fileName: String?): Pair<String, Long>? {
        return try {
            val inputStream = contentResolver.openInputStream(uri) ?: return null
            val safeName = fileName ?: "file_${System.currentTimeMillis()}"
            val destinationFile = File(filesDir, "attach_${System.currentTimeMillis()}_$safeName")

            destinationFile.outputStream().use { outputStream ->
                inputStream.copyTo(outputStream)
            }
            inputStream.close()

            Pair(Uri.fromFile(destinationFile).toString(), destinationFile.length())
        } catch (_: Exception) {
            null
        }
    }

    private fun getFileNameFromUri(uri: Uri): String? {
        var name: String? = null
        if (uri.scheme == "content") {
            val cursor = contentResolver.query(uri, null, null, null, null)
            cursor?.use {
                if (it.moveToFirst()) {
                    val index = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index != -1) {
                        name = it.getString(index)
                    }
                }
            }
        }
        if (name == null) {
            name = uri.path?.let {
                val cut = it.lastIndexOf('/')
                if (cut != -1) it.substring(cut + 1) else it
            }
        }
        return name
    }

    private fun openMediaNote(note: Note) {
        val uriString = note.mediaUri ?: return
        try {
            val uri = if (uriString.startsWith("file://")) {
                val file = File(Uri.parse(uriString).path ?: return)
                androidx.core.content.FileProvider.getUriForFile(
                    this,
                    "${packageName}.fileprovider",
                    file
                )
            } else {
                Uri.parse(uriString)
            }

            val mimeType = when (note.type) {
                Note.TYPE_IMAGE -> "image/*"
                else -> {
                    val resolved = contentResolver.getType(uri)
                    if (resolved.isNullOrBlank()) {
                        when {
                            note.fileName?.endsWith(".pdf", true) == true -> "application/pdf"
                            note.fileName?.endsWith(".txt", true) == true -> "application/text"
                            note.fileName?.endsWith(".doc", true) == true || note.fileName?.endsWith(".docx", true) == true -> "application/msword"
                            note.fileName?.endsWith(".xls", true) == true || note.fileName?.endsWith(".xlsx", true) == true -> "application/vnd.ms-excel"
                            note.fileName?.endsWith(".m4a", true) == true || note.fileName?.endsWith(".mp3", true) == true -> "audio/*"
                            else -> "*/*"
                        }
                    } else {
                        resolved
                    }
                }
            }

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(intent)
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, getString(R.string.cannot_open_file), Toast.LENGTH_SHORT).show()
        }
    }

    private fun sanitizeNoteContent(rawText: String): String {
        val lines = rawText.split("\n").toMutableList()

        while (lines.isNotEmpty() && isLineEmpty(lines.last())) {
            lines.removeAt(lines.size - 1)
        }

        if (lines.isEmpty()) return ""

        val isSecondLineEmpty = lines.size < 2 || isLineEmpty(lines[1])

        val cleanedLines = mutableListOf<String>()
        for ((index, line) in lines.withIndex()) {
            if (index == 0 && isSecondLineEmpty) {
                cleanedLines.add(stripTaskPrefix(line))
                continue
            }
            val trimmed = line.trim()
            if (trimmed == "[]" || trimmed == "[ ]" || trimmed == "[x]" || trimmed == "[X]") {
                continue
            }
            if ((line.startsWith("[ ] ") || line.startsWith("[x] ") || line.startsWith("[X] ")) && line.substring(4).isBlank()) {
                continue
            }
            cleanedLines.add(line)
        }

        while (cleanedLines.isNotEmpty() && cleanedLines.last().isBlank()) {
            cleanedLines.removeAt(cleanedLines.size - 1)
        }

        return cleanedLines.joinToString("\n")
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

    private fun saveNote() {
        val rawText = etNoteInput.text.toString()
        val text = sanitizeNoteContent(rawText).trim()
        if (text.isEmpty()) {
            etNoteInput.text.clear()
            return
        }

        val timestamp = System.currentTimeMillis()
        val editId = editingNoteId

        if (editId != null) {
            dbHelper.updateNote(editId, text, timestamp)
            editingNoteId = null
            updateBackPressState()
            notesAdapter.dimmedNoteId = null
            notesAdapter.notifyDataSetChanged()
            viewDimOverlay.visibility = View.GONE
            btnCancelEdit.visibility = View.GONE
            loadNotes()
        } else {
            val newNote = Note(content = text, timestamp = timestamp, type = Note.TYPE_TEXT)
            val id = dbHelper.insertNote(newNote)

            if (id != -1L) {
                val savedNote = newNote.copy(id = id)
                notesList.add(savedNote)
                notesAdapter.updateData(this)
                if (notesAdapter.itemCount > 0) {
                    rvNotes.smoothScrollToPosition(notesAdapter.itemCount - 1)
                }
                updateEmptyState()
            }
        }

        etNoteInput.text.clear()
        val imm = getSystemService(INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
        imm?.hideSoftInputFromWindow(etNoteInput.windowToken, 0)
        etNoteInput.clearFocus()
    }

    private fun updateSwipeRefreshState() {
        swipeRefreshLayout.isEnabled = notesAdapter.displayLimit < notesList.size
    }

    private fun updateEmptyState() {
        if (notesList.isEmpty()) {
            tvEmptyNotes.visibility = View.VISIBLE
        } else {
            tvEmptyNotes.visibility = View.GONE
        }
        updateSwipeRefreshState()
        updateSelectionToolbar(notesAdapter.selectedNoteIds.size)
    }

    private fun showAddTitleDialog(note: Note) {
        val lines = note.content.split("\n")
        val hasTitle = lines.isNotEmpty() && !lines[0].startsWith("[ ] ") && !lines[0].startsWith("[x] ") && !lines[0].startsWith("[X] ") && lines[0].isNotBlank()
        val currentTitle = if (hasTitle) lines[0] else null

        val input = EditText(this).apply {
            hint = getString(R.string.title_hint)
            isSingleLine = true
            maxLines = 1
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            imeOptions = EditorInfo.IME_ACTION_DONE
            if (currentTitle != null) {
                setText(currentTitle)
                setSelection(currentTitle.length)
            }
            val px = (16 * resources.displayMetrics.density).toInt()
            setPadding(px, px, px, px)
        }
        styleDialogInput(input)

        fun saveTitle(dialog: DialogInterface) {
            val title = input.text.toString().trim()
            val mutableLines = note.content.split("\n").toMutableList()

            val newContent = if (currentTitle != null) {
                if (title.isEmpty()) {
                    mutableLines.removeAt(0)
                } else {
                    mutableLines[0] = title
                }
                mutableLines.joinToString("\n")
            } else {
                if (title.isNotEmpty()) {
                    "$title\n${note.content}"
                } else {
                    note.content
                }
            }

            if (newContent != note.content) {
                dbHelper.updateNote(note.id, newContent, note.timestamp)
                val index = notesList.indexOfFirst { it.id == note.id }
                if (index != -1) {
                    notesList[index] = note.copy(content = newContent)
                    notesAdapter.updateData(this)
                }
            }
            dialog.dismiss()
        }

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(if (currentTitle != null) getString(R.string.edit_title) else getString(R.string.add_title))
            .setView(input)
            .setPositiveButton(getString(R.string.save_button)) { d, _ ->
                saveTitle(d)
            }
            .setNegativeButton(getString(R.string.cancel)) { d, _ ->
                d.dismiss()
            }
            .create()

        input.setOnEditorActionListener { _, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_DONE ||
                (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
            ) {
                saveTitle(dialog)
                true
            } else {
                false
            }
        }

        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        dialog.show()

        input.requestFocus()
        input.post {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private fun isAppVoiceRecording(note: Note): Boolean {
        if (note.isVoiceRecording) return true
        val name = note.fileName?.lowercase() ?: ""
        val uriStr = note.mediaUri?.lowercase() ?: ""
        return name.startsWith("voice note") ||
               name.startsWith("ses kaydı") ||
               name.startsWith("voice_") ||
               uriStr.contains("voice_")
    }

    private fun showRenameFileDialog(note: Note) {
        val rawName = note.fileName ?: note.content
        val isVoice = isAppVoiceRecording(note)
        val displayName = if (isVoice) {
            val lastDot = rawName.lastIndexOf('.')
            if (lastDot > 0 && (rawName.endsWith(".m4a", true) || rawName.endsWith(".mp3", true) || rawName.endsWith(".wav", true) || rawName.endsWith(".3gp", true) || rawName.endsWith(".aac", true) || rawName.endsWith(".ogg", true))) {
                rawName.substring(0, lastDot)
            } else {
                rawName
            }
        } else {
            rawName
        }

        val input = EditText(this).apply {
            hint = getString(R.string.file_name_hint)
            isSingleLine = true
            maxLines = 1
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_DONE
            setText(displayName)
            val lastDot = displayName.lastIndexOf('.')
            if (lastDot > 0) {
                setSelection(0, lastDot)
            } else {
                setSelection(0, displayName.length)
            }
            val px = (16 * resources.displayMetrics.density).toInt()
            setPadding(px, px, px, px)
        }
        styleDialogInput(input)

        fun saveRename(dialog: DialogInterface) {
            var newName = input.text.toString().trim()
            if (newName.isBlank()) {
                return
            }
            if (!isVoice) {
                val lastDotInRaw = rawName.lastIndexOf('.')
                if (lastDotInRaw > 0 && lastDotInRaw < rawName.length - 1) {
                    val origExt = rawName.substring(lastDotInRaw + 1)
                    if (!newName.endsWith(".$origExt", ignoreCase = true)) {
                        val lastDotInNew = newName.lastIndexOf('.')
                        if (lastDotInNew == -1) {
                            newName = "$newName.$origExt"
                        }
                    }
                }
            }
            if (newName != rawName) {
                val newContent = if (note.content.isBlank() || note.content == note.fileName) {
                    newName
                } else {
                    note.content
                }
                val newTimestamp = System.currentTimeMillis()
                dbHelper.updateNoteFileName(note.id, newName, newContent, newTimestamp)
                loadNotes()
            }
            dialog.dismiss()
        }

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.rename_file_title))
            .setView(input)
            .setPositiveButton(getString(R.string.save_button)) { d, _ ->
                saveRename(d)
            }
            .setNegativeButton(getString(R.string.cancel)) { d, _ ->
                d.dismiss()
            }
            .create()

        input.setOnEditorActionListener { _, actionId, event ->
            if (actionId == EditorInfo.IME_ACTION_DONE ||
                (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
            ) {
                saveRename(dialog)
                true
            } else {
                false
            }
        }

        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        dialog.show()

        input.requestFocus()
        input.post {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private fun checkAndRequestMicPermissionIfNeeded(
        disableMic: Boolean,
        onSuccess: () -> Unit,
        onDenied: () -> Unit
    ) {
        if (!disableMic && ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            onMicPermissionResult = { granted ->
                if (granted) {
                    onSuccess()
                } else {
                    onDenied()
                    Toast.makeText(this, getString(R.string.permission_required), Toast.LENGTH_SHORT).show()
                }
            }
            if (ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.RECORD_AUDIO)) {
                showPermissionRationaleDialog(
                    getString(R.string.audio_permission_title),
                    getString(R.string.audio_permission_rationale)
                ) {
                    requestPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            } else {
                requestPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        } else {
            onSuccess()
        }
    }

    private fun showSettingsDialog() {
        val prefs = getSharedPreferences("notlar_prefs", Context.MODE_PRIVATE)

        val currentAlignment = prefs.getString("alignment_mode", NotesAdapter.ALIGN_RIGHT) ?: NotesAdapter.ALIGN_RIGHT
        val currentTheme = ThemeManager.getThemeMode(this).value
        val currentDisableMic = prefs.getBoolean("disable_voice_recording", false)
        val currentDisableCamera = prefs.getBoolean("disable_camera_recording", false)
        val currentAutoBackup = prefs.getBoolean("auto_backup_enabled", false)

        val dialog = androidx.appcompat.app.AppCompatDialog(this)
        val activity = this

        val composeView = androidx.compose.ui.platform.ComposeView(this).apply {
            setContent {
                com.avalibeyaz.notlar.ui.NotlarAppTheme {
                    com.avalibeyaz.notlar.ui.SettingsDialog(
                        initialAlignment = currentAlignment,
                        initialTheme = currentTheme,
                        initialDisableVoice = currentDisableMic,
                        initialDisableCamera = currentDisableCamera,
                        initialAutoBackup = currentAutoBackup,
                        onDismiss = { dialog.dismiss() },
                        onSave = { al, th, dv, dc, ab ->
                            var tempDisableMic = dv
                            var tempDisableCamera = dc

                            val applyChangesAndDismiss: () -> Unit = {
                                prefs.edit()
                                    .putString("alignment_mode", al)
                                    .putInt(ThemeManager.KEY_THEME_MODE, th)
                                    .putBoolean("disable_voice_recording", tempDisableMic)
                                    .putBoolean("disable_camera_recording", tempDisableCamera)
                                    .putBoolean("auto_backup_enabled", ab)
                                    .commit()

                                if (ab) {
                                    com.avalibeyaz.notlar.worker.AutoBackupScheduler.scheduleAutoBackup(activity)
                                } else {
                                    com.avalibeyaz.notlar.worker.AutoBackupScheduler.cancelAutoBackup(activity)
                                }

                                notesAdapter.alignmentMode = al
                                notesAdapter.notifyDataSetChanged()

                                ThemeManager.applyNightMode(ThemeMode.fromValue(th))

                                activity.syncMicButtonVisibility(tempDisableMic)
                                dialog.dismiss()
                                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                                    try {
                                        activity.recreate()
                                    } catch (_: Exception) {}
                                }, 150)
                            }

                            if (!tempDisableCamera && ContextCompat.checkSelfPermission(activity, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                                activity.pendingCameraAction = {
                                    tempDisableCamera = false
                                    checkAndRequestMicPermissionIfNeeded(tempDisableMic, applyChangesAndDismiss) {
                                        tempDisableMic = true
                                    }
                                }
                                activity.pendingCameraDeniedAction = {
                                    tempDisableCamera = true
                                    Toast.makeText(activity, activity.getString(R.string.permission_required), Toast.LENGTH_SHORT).show()
                                }
                                if (ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)) {
                                    activity.showPermissionRationaleDialog(
                                        activity.getString(R.string.camera_permission_title),
                                        activity.getString(R.string.camera_permission_rationale)
                                    ) {
                                        activity.requestCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                } else {
                                    activity.requestCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            } else {
                                checkAndRequestMicPermissionIfNeeded(tempDisableMic, applyChangesAndDismiss) {
                                    tempDisableMic = true
                                }
                            }
                        }
                    )
                }
            }
        }

        dialog.setContentView(composeView)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.show()
    }

    private fun showAboutDialog() {
        val versionName = try {
            packageManager.getPackageInfo(packageName, 0).versionName
        } catch (_: Exception) {
            "1.0"
        }

        val versionCode = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                packageManager.getPackageInfo(packageName, 0).longVersionCode
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(packageName, 0).versionCode.toLong()
            }
        } catch (_: Exception) {
            1L
        }

        val dialog = androidx.appcompat.app.AppCompatDialog(this)
        val composeView = androidx.compose.ui.platform.ComposeView(this).apply {
            setContent {
                com.avalibeyaz.notlar.ui.NotlarAppTheme {
                    com.avalibeyaz.notlar.ui.AboutDialog(
                        versionName = versionName ?: "1.0",
                        versionCode = versionCode,
                        onDismiss = { dialog.dismiss() }
                    )
                }
            }
        }

        dialog.setContentView(composeView)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.show()
    }

    private fun showPermissionRationaleDialog(title: String, message: String, onGrant: () -> Unit) {
        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton(getString(R.string.grant_permission)) { _, _ -> onGrant() }
            .setNegativeButton(getString(R.string.cancel), null)
            .show()
    }

    private fun showPermissionSettingsDialog(title: String, message: String) {
        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton(getString(R.string.open_settings)) { _, _ ->
                val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
            }
            .setNegativeButton(getString(R.string.cancel), null)
            .show()
    }

    private fun confirmDeleteSelectedNotes() {
        val selectedNotes = notesAdapter.getSelectedNotes()
        if (selectedNotes.isEmpty()) return

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.delete_selected_title))
            .setMessage(getString(R.string.delete_selected_confirm))
            .setPositiveButton(getString(R.string.delete)) { _, _ ->
                for (note in selectedNotes) {
                    dbHelper.deleteNote(this, note.id)
                    val index = notesList.indexOfFirst { it.id == note.id }
                    if (index != -1) {
                        notesList.removeAt(index)
                    }
                }
                notesAdapter.exitSelectionMode()
                notesAdapter.updateData(this)
                updateEmptyState()
            }
            .setNegativeButton(getString(R.string.cancel), null)
            .create()

        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(
            ContextCompat.getColor(this, android.R.color.holo_red_dark)
        )
    }

    private fun copyToClipboard(text: String) {
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("Note", text)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(this, getString(R.string.note_copied), Toast.LENGTH_SHORT).show()
    }



    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action

        if (action == Intent.ACTION_APPLICATION_PREFERENCES) {
            rvNotes.post { showSettingsDialog() }
            return
        }

        if (action == Intent.ACTION_SEND) {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT)
            val streamUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }

            var handled = false
            val timestamp = System.currentTimeMillis()

            if (streamUri != null) {
                handled = true
                processAndSaveSharedUri(streamUri, timestamp)
            }

            if (!text.isNullOrBlank()) {
                handled = true
                val newNote = Note(content = text, timestamp = timestamp, type = Note.TYPE_TEXT)
                val id = dbHelper.insertNote(newNote)
                if (id != -1L) {
                    val savedNote = newNote.copy(id = id)
                    notesList.add(savedNote)
                }
            }

            if (handled) {
                notesAdapter.updateData(this)
                updateEmptyState()
                if (notesAdapter.itemCount > 0) {
                    rvNotes.post { rvNotes.smoothScrollToPosition(notesAdapter.itemCount - 1) }
                }
                intent.action = null
            }
        } else if (action == Intent.ACTION_SEND_MULTIPLE) {
            val texts = intent.getStringArrayListExtra(Intent.EXTRA_TEXT)
            val streamUris = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
            }

            var insertedCount = 0
            val baseTimestamp = System.currentTimeMillis()

            if (!streamUris.isNullOrEmpty()) {
                for (uri in streamUris) {
                    if (uri != null) {
                        if (processAndSaveSharedUri(uri, baseTimestamp + insertedCount)) {
                            insertedCount++
                        }
                    }
                }
            }

            if (!texts.isNullOrEmpty()) {
                for (text in texts) {
                    if (!text.isNullOrBlank()) {
                        val newNote = Note(
                            content = text,
                            timestamp = baseTimestamp + insertedCount,
                            type = Note.TYPE_TEXT
                        )
                        val id = dbHelper.insertNote(newNote)
                        if (id != -1L) {
                            val savedNote = newNote.copy(id = id)
                            notesList.add(savedNote)
                            insertedCount++
                        }
                    }
                }
            }

            if (insertedCount > 0) {
                notesAdapter.updateData(this)
                updateEmptyState()
                if (notesAdapter.itemCount > 0) {
                    rvNotes.post { rvNotes.smoothScrollToPosition(notesAdapter.itemCount - 1) }
                }
                intent.action = null
            }
        }
    }

    private fun isImageFile(fileName: String?, mimeType: String): Boolean {
        val previewableMimeTypes = listOf(
            "image/jpeg",
            "image/jpg",
            "image/png",
            "image/webp",
            "image/gif",
            "image/bmp"
        )
        if (mimeType.isNotBlank() && (previewableMimeTypes.contains(mimeType.lowercase()) || mimeType.startsWith("image/"))) {
            return true
        }
        if (fileName != null) {
            val lower = fileName.lowercase()
            if (lower.endsWith(".jpg") ||
                lower.endsWith(".jpeg") ||
                lower.endsWith(".png") ||
                lower.endsWith(".webp") ||
                lower.endsWith(".gif") ||
                lower.endsWith(".bmp")
            ) {
                return true
            }
        }
        return false
    }

    private fun processAndSaveSharedUri(uri: Uri, timestamp: Long): Boolean {
        val fileName = getFileNameFromUri(uri) ?: "shared_${System.currentTimeMillis()}"
        val mimeType = contentResolver.getType(uri) ?: ""

        val effectiveType = if (isImageFile(fileName, mimeType)) {
            Note.TYPE_IMAGE
        } else {
            Note.TYPE_FILE
        }

        val copyResult = copyUriToInternalStorage(uri, fileName)
        val internalUriString = copyResult?.first ?: uri.toString()
        val fileSize = copyResult?.second ?: 0L

        val newNote = Note(
            content = fileName,
            timestamp = timestamp,
            type = effectiveType,
            mediaUri = internalUriString,
            fileName = fileName,
            fileSize = fileSize
        )
        val id = dbHelper.insertNote(newNote)
        if (id != -1L) {
            val savedNote = newNote.copy(id = id)
            notesList.add(savedNote)
            return true
        }
        return false
    }

    private fun cancelEditing() {
        editingNoteId = null
        updateBackPressState()
        notesAdapter.dimmedNoteId = null
        notesAdapter.notifyDataSetChanged()
        viewDimOverlay.visibility = View.GONE
        btnCancelEdit.visibility = View.GONE
        etNoteInput.text.clear()
        val imm = getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
        imm.hideSoftInputFromWindow(etNoteInput.windowToken, 0)
    }

    override fun onResume() {
        super.onResume()
        try {
            updateLastBackupDisplay()
            if (com.avalibeyaz.notlar.worker.AutoBackupScheduler.shouldTakeDailyBackup(this)) {
                lifecycleScope.launch(Dispatchers.IO) {
                    try {
                        BackupManager.performBackup(this@MainActivity, null)
                        withContext(Dispatchers.Main) {
                            updateLastBackupDisplay()
                        }
                    } catch (e: Throwable) {
                        e.printStackTrace()
                    }
                }
            }
        } catch (e: Throwable) {
            e.printStackTrace()
        }
    }

    private fun updateLastBackupDisplay() {
        if (!::tvLastBackup.isInitialized) return
        val formattedDate = BackupManager.getLastBackupDateFormatted(this)
        val valueText = formattedDate ?: getString(R.string.last_backup_none)
        tvLastBackup.text = getString(R.string.last_backup_format, valueText)
    }

    override fun onDestroy() {
        notesAdapter.releaseAudioPlayer()
        super.onDestroy()
    }
}