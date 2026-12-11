package com.example.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ui.components.AiAndExportPanel
import com.example.ui.components.CueEditorPanel
import com.example.ui.components.StudioHeader
import com.example.ui.components.StyleControlsPanel
import com.example.ui.components.VideoStageCard
import kotlinx.coroutines.launch

@Composable
fun KurdiSubStudioScreen(
    studioViewModel: StudioViewModel = viewModel()
) {
    val state by studioViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var selectedCompactTab by remember { mutableIntStateOf(0) }
    var showPasteTranslateDialog by remember { mutableStateOf(false) }
    var pasteInputText by remember { mutableStateOf("") }

    val copiedMsg = stringResource(R.string.msg_copied_srt)
    val exportedMsg = stringResource(R.string.msg_exported_success)
    val importedMsg = stringResource(R.string.msg_imported_success)

    // Zero-permission Android Photo Picker for videos (Play Policy compliant)
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            studioViewModel.selectVideo(uri)
        }
    }

    // SAF document picker for importing .srt / .vtt / .txt subtitles
    val importSubtitleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                    it.readText()
                }.orEmpty()
                val count = studioViewModel.importSubtitleText(raw)
                coroutineScope.launch {
                    if (count > 0) {
                        snackbarHostState.showSnackbar("$importedMsg ($count)")
                    } else {
                        snackbarHostState.showSnackbar("هیچ دێڕێکی دروست لە فایلەکەدا نەدۆزرایەوە.")
                    }
                }
            } catch (e: Exception) {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(e.localizedMessage ?: "هەڵە لە خوێندنەوەی فایل.")
                }
            }
        }
    }

    // SAF document creator for saving .srt
    val exportSrtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/x-subrip")
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(studioViewModel.buildSrtOutput().toByteArray(Charsets.UTF_8))
                }
                coroutineScope.launch { snackbarHostState.showSnackbar(exportedMsg) }
            } catch (e: Exception) {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(e.localizedMessage ?: "هەڵە لە پاشەکەوتکردن.")
                }
            }
        }
    }

    // SAF document creator for saving .vtt
    val exportVttLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/vtt")
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(studioViewModel.buildVttOutput().toByteArray(Charsets.UTF_8))
                }
                coroutineScope.launch { snackbarHostState.showSnackbar(exportedMsg) }
            } catch (e: Exception) {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(e.localizedMessage ?: "هەڵە لە پاشەکەوتکردن.")
                }
            }
        }
    }

    val launchVideoPicker = {
        videoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
        )
    }

    val launchImportSrt = {
        importSubtitleLauncher.launch(arrayOf("text/*", "application/x-subrip", "*/*"))
    }

    val launchExportSrt = {
        exportSrtLauncher.launch("kurdisub_subtitles.srt")
    }

    val launchExportVtt = {
        exportVttLauncher.launch("kurdisub_subtitles.vtt")
    }

    val copySrtToClipboard = {
        val srt = studioViewModel.buildSrtOutput()
        clipboardManager.setText(AnnotatedString(srt))
        coroutineScope.launch { snackbarHostState.showSnackbar(copiedMsg) }
        Unit
    }

    val shareSrtText = {
        val srt = studioViewModel.buildSrtOutput()
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "KurdiSub Studio Subtitles (.srt)")
            putExtra(Intent.EXTRA_TEXT, srt)
        }
        context.startActivity(Intent.createChooser(intent, "هاوبەشکردنی ژێرنووسی کوردی"))
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!isExpanded) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        NavigationBarItem(
                            selected = selectedCompactTab == 0,
                            onClick = { selectedCompactTab = 0 },
                            icon = {
                                Icon(
                                    imageVector = Icons.Filled.Subtitles,
                                    contentDescription = stringResource(R.string.tab_cues)
                                )
                            },
                            label = { Text(stringResource(R.string.tab_cues)) },
                            modifier = Modifier.testTag("nav_tab_cues")
                        )
                        NavigationBarItem(
                            selected = selectedCompactTab == 1,
                            onClick = { selectedCompactTab = 1 },
                            icon = {
                                Icon(
                                    imageVector = Icons.Filled.Palette,
                                    contentDescription = stringResource(R.string.tab_style)
                                )
                            },
                            label = { Text(stringResource(R.string.tab_style)) },
                            modifier = Modifier.testTag("nav_tab_style")
                        )
                        NavigationBarItem(
                            selected = selectedCompactTab == 2,
                            onClick = { selectedCompactTab = 2 },
                            icon = {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = stringResource(R.string.tab_ai_export)
                                )
                            },
                            label = { Text(stringResource(R.string.tab_ai_export)) },
                            modifier = Modifier.testTag("nav_tab_ai")
                        )
                    }
                }
            }
        ) { innerPadding ->
            if (isExpanded) {
                // Tablet / Foldable Two-Pane Studio Workspace
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    item {
                        StudioHeader(
                            cueCount = state.cues.size,
                            onPickVideo = launchVideoPicker,
                            onImportSrt = launchImportSrt,
                            onExportSrt = launchExportSrt,
                            modifier = Modifier.widthIn(max = 1240.dp)
                        )
                    }
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 1240.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                modifier = Modifier.weight(1.2f),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                VideoStageCard(
                                    exoPlayer = studioViewModel.exoPlayer,
                                    videoUri = state.videoUri,
                                    videoTitle = state.videoTitle,
                                    currentPositionMs = state.currentPositionMs,
                                    durationMs = state.durationMs,
                                    isPlaying = state.isPlaying,
                                    isMuted = state.isMuted,
                                    activeCue = state.activeCue,
                                    hasCues = state.cues.isNotEmpty(),
                                    style = state.style,
                                    onPickVideo = launchVideoPicker,
                                    onLoadSample = studioViewModel::loadSampleCues,
                                    onTogglePlayPause = studioViewModel::togglePlayPause,
                                    onSeekTo = studioViewModel::seekTo,
                                    onSeekRelative = studioViewModel::seekRelative,
                                    onToggleMute = studioViewModel::toggleMute
                                )

                                StyleControlsPanel(
                                    style = state.style,
                                    onFontSelected = studioViewModel::updateFontChoice,
                                    onFontSizeChanged = studioViewModel::updateFontSize,
                                    onPositionSelected = studioViewModel::updatePosition,
                                    onColorSelected = studioViewModel::updateTextColor,
                                    onBgOpacityChanged = studioViewModel::updateBgOpacity,
                                    onShowBackgroundChanged = studioViewModel::updateShowBackground,
                                    onTextOutlineChanged = studioViewModel::updateTextOutline
                                )
                            }

                            Column(
                                modifier = Modifier.weight(0.95f),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                AiAndExportPanel(
                                    hasVideo = state.videoUri != null,
                                    cueCount = state.cues.size,
                                    dialect = state.dialect,
                                    sourceLanguageHint = state.sourceLanguageHint,
                                    aiState = state.aiState,
                                    onDialectSelected = studioViewModel::updateDialect,
                                    onSourceHintChanged = studioViewModel::updateSourceLanguageHint,
                                    onTranscribeVideo = studioViewModel::transcribeAndTranslateVideo,
                                    onOpenPasteTranslate = { showPasteTranslateDialog = true },
                                    onPolishKurdish = studioViewModel::polishKurdishCues,
                                    onExportSrt = launchExportSrt,
                                    onExportVtt = launchExportVtt,
                                    onCopySrt = copySrtToClipboard,
                                    onShareSrt = shareSrtText
                                )

                                CueEditorPanel(
                                    cues = state.cues,
                                    activeCueId = state.activeCue?.id,
                                    selectedCueId = state.selectedCueId,
                                    onSelectCue = studioViewModel::selectCue,
                                    onUpdateCueText = studioViewModel::updateCueText,
                                    onNudgeStart = studioViewModel::nudgeCueStart,
                                    onNudgeEnd = studioViewModel::nudgeCueEnd,
                                    onAddCue = studioViewModel::addManualCue,
                                    onDeleteCue = studioViewModel::deleteCue,
                                    onLoadSample = studioViewModel::loadSampleCues
                                )
                            }
                        }
                    }
                }
            } else {
                // Phone Compact Studio Layout
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    item {
                        StudioHeader(
                            cueCount = state.cues.size,
                            onPickVideo = launchVideoPicker,
                            onImportSrt = launchImportSrt,
                            onExportSrt = launchExportSrt,
                            modifier = Modifier.widthIn(max = 600.dp)
                        )
                    }

                    item {
                        VideoStageCard(
                            exoPlayer = studioViewModel.exoPlayer,
                            videoUri = state.videoUri,
                            videoTitle = state.videoTitle,
                            currentPositionMs = state.currentPositionMs,
                            durationMs = state.durationMs,
                            isPlaying = state.isPlaying,
                            isMuted = state.isMuted,
                            activeCue = state.activeCue,
                            hasCues = state.cues.isNotEmpty(),
                            style = state.style,
                            onPickVideo = launchVideoPicker,
                            onLoadSample = studioViewModel::loadSampleCues,
                            onTogglePlayPause = studioViewModel::togglePlayPause,
                            onSeekTo = studioViewModel::seekTo,
                            onSeekRelative = studioViewModel::seekRelative,
                            onToggleMute = studioViewModel::toggleMute,
                            modifier = Modifier.widthIn(max = 600.dp)
                        )
                    }

                    item {
                        when (selectedCompactTab) {
                            0 -> CueEditorPanel(
                                cues = state.cues,
                                activeCueId = state.activeCue?.id,
                                selectedCueId = state.selectedCueId,
                                onSelectCue = studioViewModel::selectCue,
                                onUpdateCueText = studioViewModel::updateCueText,
                                onNudgeStart = studioViewModel::nudgeCueStart,
                                onNudgeEnd = studioViewModel::nudgeCueEnd,
                                onAddCue = studioViewModel::addManualCue,
                                onDeleteCue = studioViewModel::deleteCue,
                                onLoadSample = studioViewModel::loadSampleCues,
                                modifier = Modifier.widthIn(max = 600.dp)
                            )

                            1 -> StyleControlsPanel(
                                style = state.style,
                                onFontSelected = studioViewModel::updateFontChoice,
                                onFontSizeChanged = studioViewModel::updateFontSize,
                                onPositionSelected = studioViewModel::updatePosition,
                                onColorSelected = studioViewModel::updateTextColor,
                                onBgOpacityChanged = studioViewModel::updateBgOpacity,
                                onShowBackgroundChanged = studioViewModel::updateShowBackground,
                                onTextOutlineChanged = studioViewModel::updateTextOutline,
                                modifier = Modifier.widthIn(max = 600.dp)
                            )

                            else -> AiAndExportPanel(
                                hasVideo = state.videoUri != null,
                                cueCount = state.cues.size,
                                dialect = state.dialect,
                                sourceLanguageHint = state.sourceLanguageHint,
                                aiState = state.aiState,
                                onDialectSelected = studioViewModel::updateDialect,
                                onSourceHintChanged = studioViewModel::updateSourceLanguageHint,
                                onTranscribeVideo = studioViewModel::transcribeAndTranslateVideo,
                                onOpenPasteTranslate = { showPasteTranslateDialog = true },
                                onPolishKurdish = studioViewModel::polishKurdishCues,
                                onExportSrt = launchExportSrt,
                                onExportVtt = launchExportVtt,
                                onCopySrt = copySrtToClipboard,
                                onShareSrt = shareSrtText,
                                modifier = Modifier.widthIn(max = 600.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPasteTranslateDialog) {
        AlertDialog(
            onDismissRequest = { showPasteTranslateDialog = false },
            title = { Text(stringResource(R.string.ai_paste_dialog_title)) },
            text = {
                OutlinedTextField(
                    value = pasteInputText,
                    onValueChange = { pasteInputText = it },
                    placeholder = { Text(stringResource(R.string.ai_paste_placeholder)) },
                    minLines = 5,
                    maxLines = 9,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("paste_translate_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPasteTranslateDialog = false
                        studioViewModel.translatePastedTextOrCues(pasteInputText)
                    },
                    modifier = Modifier.testTag("paste_translate_confirm_button")
                ) {
                    Text(stringResource(R.string.ai_translate_confirm))
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showPasteTranslateDialog = false },
                    modifier = Modifier.testTag("paste_translate_cancel_button")
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
