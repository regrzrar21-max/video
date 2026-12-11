package com.example.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.ai.KurdiSubAiService
import com.example.data.MediaAudioExtractor
import com.example.data.SubtitleStyleStore
import com.example.model.KurdishDialect
import com.example.model.SubtitleCodec
import com.example.model.SubtitleColorChoice
import com.example.model.SubtitleCue
import com.example.model.SubtitleFontChoice
import com.example.model.SubtitlePosition
import com.example.model.SubtitleStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "StudioViewModel"

sealed interface AiTaskState {
    data object Idle : AiTaskState
    data class Loading(val statusMessage: String) : AiTaskState
    data class Success(val message: String) : AiTaskState
    data class Error(val message: String) : AiTaskState
}

data class StudioUiState(
    val videoUri: Uri? = null,
    val videoTitle: String? = null,
    val durationMs: Long = 12_000L,
    val currentPositionMs: Long = 0L,
    val isPlaying: Boolean = false,
    val isMuted: Boolean = false,
    val cues: List<SubtitleCue> = emptyList(),
    val selectedCueId: String? = null,
    val style: SubtitleStyle = SubtitleStyle(),
    val dialect: KurdishDialect = KurdishDialect.SORANI,
    val sourceLanguageHint: String = "",
    val aiState: AiTaskState = AiTaskState.Idle
) {
    val activeCue: SubtitleCue?
        get() = cues.firstOrNull { cue ->
            currentPositionMs in cue.startMs..cue.endMs
        }
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val aiService = KurdiSubAiService()
    private val audioExtractor = MediaAudioExtractor(appContext)
    private val styleStore = SubtitleStyleStore(appContext)

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    val exoPlayer: ExoPlayer = ExoPlayer.Builder(appContext).build()

    private var positionTickerJob: Job? = null
    private var virtualPlaybackJob: Job? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (_uiState.value.videoUri != null) {
                _uiState.update { it.copy(isPlaying = isPlaying) }
                if (isPlaying) startVideoPositionTicker() else stopVideoPositionTicker()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (_uiState.value.videoUri != null) {
                val duration = exoPlayer.duration
                if (duration > 0L) {
                    _uiState.update { it.copy(durationMs = duration) }
                }
                if (playbackState == Player.STATE_ENDED) {
                    _uiState.update { it.copy(isPlaying = false, currentPositionMs = 0L) }
                    exoPlayer.seekTo(0L)
                    exoPlayer.pause()
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            Log.e(TAG, "ExoPlayer error", error)
            _uiState.update {
                it.copy(
                    isPlaying = false,
                    aiState = AiTaskState.Error("نەتوانرا ڤیدیۆکە لێبدرێت: ${error.localizedMessage ?: "فۆرماتی نەناسراو"}")
                )
            }
        }
    }

    init {
        exoPlayer.addListener(playerListener)
        viewModelScope.launch {
            styleStore.preferencesFlow.collect { prefs ->
                _uiState.update { current ->
                    current.copy(style = prefs.style, dialect = prefs.dialect)
                }
            }
        }
    }

    override fun onCleared() {
        positionTickerJob?.cancel()
        virtualPlaybackJob?.cancel()
        exoPlayer.removeListener(playerListener)
        exoPlayer.release()
        super.onCleared()
    }

    fun selectVideo(uri: Uri) {
        stopVirtualPlayback()
        val displayName = resolveFileName(uri) ?: "ڤیدیۆی هەڵبژێردراو"
        exoPlayer.setMediaItem(MediaItem.fromUri(uri))
        exoPlayer.prepare()
        exoPlayer.playWhenReady = false
        _uiState.update {
            it.copy(
                videoUri = uri,
                videoTitle = displayName,
                currentPositionMs = 0L,
                isPlaying = false,
                aiState = AiTaskState.Idle
            )
        }
    }

    fun togglePlayPause() {
        val state = _uiState.value
        if (state.videoUri != null) {
            if (exoPlayer.isPlaying) {
                exoPlayer.pause()
            } else {
                exoPlayer.play()
            }
        } else {
            // Preview playback mode when working with sample or SRT cues without a video file
            if (state.isPlaying) {
                stopVirtualPlayback()
            } else {
                startVirtualPlayback()
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceIn(0L, _uiState.value.durationMs.coerceAtLeast(1000L))
        if (_uiState.value.videoUri != null) {
            exoPlayer.seekTo(clamped)
        }
        _uiState.update { it.copy(currentPositionMs = clamped) }
    }

    fun seekRelative(deltaMs: Long) {
        seekTo(_uiState.value.currentPositionMs + deltaMs)
    }

    fun toggleMute() {
        val nextMuted = !_uiState.value.isMuted
        exoPlayer.volume = if (nextMuted) 0f else 1f
        _uiState.update { it.copy(isMuted = nextMuted) }
    }

    fun loadSampleCues() {
        val dialect = _uiState.value.dialect
        val samples = SubtitleCodec.sampleDemoCues(dialect)
        val maxEnd = samples.maxOfOrNull { it.endMs } ?: 12_000L
        _uiState.update { state ->
            state.copy(
                cues = samples,
                selectedCueId = samples.firstOrNull()?.id,
                durationMs = if (state.videoUri == null) maxOf(12_000L, maxEnd + 1000L) else state.durationMs,
                currentPositionMs = 500L,
                aiState = AiTaskState.Idle
            )
        }
    }

    fun selectCue(cue: SubtitleCue) {
        _uiState.update { it.copy(selectedCueId = cue.id) }
        seekTo(cue.startMs + 50L)
    }

    fun updateCueText(cueId: String, kurdishText: String, originalText: String) {
        _uiState.update { state ->
            state.copy(
                cues = state.cues.map { cue ->
                    if (cue.id == cueId) {
                        cue.copy(kurdishText = kurdishText, originalText = originalText)
                    } else {
                        cue
                    }
                }
            )
        }
    }

    fun nudgeCueStart(cueId: String, deltaMs: Long) {
        _uiState.update { state ->
            state.copy(
                cues = state.cues.map { cue ->
                    if (cue.id == cueId) {
                        val newStart = (cue.startMs + deltaMs).coerceAtLeast(0L)
                        val newEnd = cue.endMs.coerceAtLeast(newStart + 250L)
                        cue.copy(startMs = newStart, endMs = newEnd)
                    } else cue
                }.sortedBy { it.startMs }
            )
        }
    }

    fun nudgeCueEnd(cueId: String, deltaMs: Long) {
        _uiState.update { state ->
            state.copy(
                cues = state.cues.map { cue ->
                    if (cue.id == cueId) {
                        val newEnd = (cue.endMs + deltaMs).coerceAtLeast(cue.startMs + 250L)
                        cue.copy(endMs = newEnd)
                    } else cue
                }
            )
        }
    }

    fun addManualCue() {
        val state = _uiState.value
        val start = if (state.cues.isEmpty()) {
            state.currentPositionMs
        } else {
            maxOf(state.currentPositionMs, state.cues.maxOf { it.endMs } + 200L)
        }
        val newCue = SubtitleCue(
            startMs = start,
            endMs = start + 2800L,
            originalText = "",
            kurdishText = if (state.dialect == KurdishDialect.SORANI) "دێڕی ژێرنووسی نوێ" else "Binnivîsa nû"
        )
        _uiState.update { current ->
            val updated = (current.cues + newCue).sortedBy { it.startMs }
            val maxEnd = updated.maxOfOrNull { it.endMs } ?: current.durationMs
            current.copy(
                cues = updated,
                selectedCueId = newCue.id,
                durationMs = if (current.videoUri == null) maxOf(current.durationMs, maxEnd + 1000L) else current.durationMs,
                currentPositionMs = newCue.startMs + 100L
            )
        }
    }

    fun deleteCue(cueId: String) {
        _uiState.update { state ->
            state.copy(
                cues = state.cues.filterNot { it.id == cueId },
                selectedCueId = if (state.selectedCueId == cueId) null else state.selectedCueId
            )
        }
    }

    fun importSubtitleText(rawText: String): Int {
        val parsed = SubtitleCodec.parseSrtOrVtt(rawText)
        if (parsed.isNotEmpty()) {
            val maxEnd = parsed.maxOf { it.endMs }
            _uiState.update { state ->
                state.copy(
                    cues = parsed,
                    selectedCueId = parsed.firstOrNull()?.id,
                    durationMs = if (state.videoUri == null) maxOf(state.durationMs, maxEnd + 1000L) else state.durationMs,
                    currentPositionMs = parsed.firstOrNull()?.startMs ?: 0L,
                    aiState = AiTaskState.Success("${parsed.size} دێڕی ژێرنووس هێنرا.")
                )
            }
        }
        return parsed.size
    }

    fun updateFontChoice(font: SubtitleFontChoice) = updateStyle { it.copy(fontChoice = font) }
    fun updateFontSize(sizeSp: Float) = updateStyle { it.copy(fontSizeSp = sizeSp.coerceIn(14f, 34f)) }
    fun updatePosition(pos: SubtitlePosition) = updateStyle { it.copy(position = pos) }
    fun updateTextColor(color: SubtitleColorChoice) = updateStyle { it.copy(textColor = color) }
    fun updateBgOpacity(opacity: Float) = updateStyle { it.copy(bgOpacity = opacity.coerceIn(0f, 0.95f)) }
    fun updateShowBackground(show: Boolean) = updateStyle { it.copy(showBackground = show) }
    fun updateTextOutline(outline: Boolean) = updateStyle { it.copy(textOutline = outline) }

    private fun updateStyle(transform: (SubtitleStyle) -> SubtitleStyle) {
        val next = transform(_uiState.value.style)
        _uiState.update { it.copy(style = next) }
        viewModelScope.launch {
            styleStore.saveStyle(next)
        }
    }

    fun updateDialect(dialect: KurdishDialect) {
        _uiState.update { it.copy(dialect = dialect) }
        viewModelScope.launch {
            styleStore.saveDialect(dialect)
        }
    }

    fun updateSourceLanguageHint(hint: String) {
        _uiState.update { it.copy(sourceLanguageHint = hint) }
    }

    fun clearAiStatus() {
        _uiState.update { it.copy(aiState = AiTaskState.Idle) }
    }

    fun transcribeAndTranslateVideo() {
        val uri = _uiState.value.videoUri
        if (uri == null) {
            _uiState.update {
                it.copy(aiState = AiTaskState.Error("سەرەتا ڤیدیۆیەک هەڵبژێرە بۆ وەرگێڕانی خۆکار."))
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(aiState = AiTaskState.Loading("خەریکی ئامادەکردنی دەنگی ڤیدیۆکەیە..."))
            }
            try {
                val payload = audioExtractor.prepareForGemini(uri).getOrElse { error ->
                    _uiState.update {
                        it.copy(aiState = AiTaskState.Error(error.localizedMessage ?: "هەڵە لە خوێندنەوەی ڤیدیۆکە."))
                    }
                    return@launch
                }

                _uiState.update {
                    it.copy(
                        aiState = AiTaskState.Loading(
                            if (payload.isAudioExtracted) {
                                "زیرەکی دەستکرد گوێ لە دەنگەکە دەگرێت و وەریدەگێڕێتە سەر کوردی..."
                            } else {
                                "زیرەکی دەستکرد ڤیدیۆکە دەخوێنێتەوە و وەریدەگێڕێتە سەر کوردی..."
                            }
                        )
                    )
                }

                val generatedCues = aiService.transcribeAndTranslateMedia(
                    mediaBytes = payload.bytes,
                    mimeType = payload.mimeType,
                    dialect = _uiState.value.dialect,
                    sourceLanguageHint = _uiState.value.sourceLanguageHint
                )

                if (generatedCues.isEmpty()) {
                    _uiState.update {
                        it.copy(aiState = AiTaskState.Error("هیچ گفتوگۆیەک لەم ڤیدیۆیەدا نەدۆزرایەوە."))
                    }
                } else {
                    _uiState.update { state ->
                        state.copy(
                            cues = generatedCues,
                            selectedCueId = generatedCues.firstOrNull()?.id,
                            currentPositionMs = generatedCues.first().startMs,
                            aiState = AiTaskState.Success("${generatedCues.size} دێڕی ژێرنووسی کوردی دروستکرا.")
                        )
                    }
                    seekTo(generatedCues.first().startMs)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI transcription timed out", e)
                _uiState.update {
                    it.copy(aiState = AiTaskState.Error("کاتی پەیوەندی تەواو بوو. تکایە دووبارە هەوڵبدەرەوە."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI transcription failed", e)
                _uiState.update {
                    it.copy(aiState = AiTaskState.Error(e.localizedMessage ?: "وەرگێڕانی ڤیدیۆ سەرکەوتوو نەبوو."))
                }
            }
        }
    }

    fun translatePastedTextOrCues(pastedText: String) {
        val currentCues = _uiState.value.cues
        if (pastedText.isBlank() && currentCues.isEmpty()) {
            _uiState.update {
                it.copy(aiState = AiTaskState.Error("تکایە دەقێک بنووسە یان فایلی SRT بهێنە بۆ وەرگێڕان."))
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(aiState = AiTaskState.Loading("خەریکی وەرگێڕانی دەقەکەیە بۆ کوردی..."))
            }
            try {
                val translated = aiService.translateTextOrSrt(
                    rawInput = pastedText.trim(),
                    existingCues = currentCues,
                    dialect = _uiState.value.dialect,
                    sourceLanguageHint = _uiState.value.sourceLanguageHint
                )
                if (translated.isEmpty()) {
                    _uiState.update {
                        it.copy(aiState = AiTaskState.Error("هیچ دێڕێکی ژێرنووس وەرنەگیرا."))
                    }
                } else {
                    val maxEnd = translated.maxOf { it.endMs }
                    _uiState.update { state ->
                        state.copy(
                            cues = translated,
                            selectedCueId = translated.firstOrNull()?.id,
                            durationMs = if (state.videoUri == null) maxOf(state.durationMs, maxEnd + 1000L) else state.durationMs,
                            currentPositionMs = translated.first().startMs,
                            aiState = AiTaskState.Success("${translated.size} دێڕ وەرگێڕدران بۆ کوردی.")
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI text translation timed out", e)
                _uiState.update {
                    it.copy(aiState = AiTaskState.Error("کاتی وەرگێڕان تەواو بوو. دووبارە هەوڵبدەرەوە."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI text translation failed", e)
                _uiState.update {
                    it.copy(aiState = AiTaskState.Error(e.localizedMessage ?: "وەرگێڕان سەرکەوتوو نەبوو."))
                }
            }
        }
    }

    fun polishKurdishCues() {
        val currentCues = _uiState.value.cues
        if (currentCues.isEmpty()) {
            _uiState.update {
                it.copy(aiState = AiTaskState.Error("هیچ دێڕێک نییە بۆ باشترکردنی ڕێنووس."))
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(aiState = AiTaskState.Loading("خەریکی ڕێکخستن و ڕاستکردنەوەی ڕێنووسی کوردیە..."))
            }
            try {
                val polished = aiService.polishKurdishSubtitles(
                    cues = currentCues,
                    dialect = _uiState.value.dialect
                )
                if (polished.isNotEmpty()) {
                    _uiState.update { state ->
                        state.copy(
                            cues = polished,
                            selectedCueId = polished.firstOrNull()?.id,
                            aiState = AiTaskState.Success("ڕێنووس و داڕشتنی کوردی باشتر کرا.")
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(aiState = AiTaskState.Error("نەتوانرا دێڕەکان باشتر بکرێن."))
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI polish timed out", e)
                _uiState.update {
                    it.copy(aiState = AiTaskState.Error("کاتی پەیوەندی تەواو بوو."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI polish failed", e)
                _uiState.update {
                    it.copy(aiState = AiTaskState.Error(e.localizedMessage ?: "باشترکردن سەرکەوتوو نەبوو."))
                }
            }
        }
    }

    fun buildSrtOutput(): String = SubtitleCodec.toSrt(_uiState.value.cues)
    fun buildVttOutput(): String = SubtitleCodec.toVtt(_uiState.value.cues)

    private fun startVideoPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = viewModelScope.launch {
            while (true) {
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                val dur = exoPlayer.duration
                _uiState.update { state ->
                    state.copy(
                        currentPositionMs = pos,
                        durationMs = if (dur > 0L) dur else state.durationMs
                    )
                }
                delay(80L)
            }
        }
    }

    private fun stopVideoPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }

    private fun startVirtualPlayback() {
        virtualPlaybackJob?.cancel()
        _uiState.update { it.copy(isPlaying = true) }
        virtualPlaybackJob = viewModelScope.launch {
            while (true) {
                delay(80L)
                val state = _uiState.value
                val nextPos = state.currentPositionMs + 80L
                if (nextPos >= state.durationMs) {
                    _uiState.update { it.copy(isPlaying = false, currentPositionMs = 0L) }
                    break
                } else {
                    _uiState.update { it.copy(currentPositionMs = nextPos) }
                }
            }
        }
    }

    private fun stopVirtualPlayback() {
        virtualPlaybackJob?.cancel()
        virtualPlaybackJob = null
        _uiState.update { it.copy(isPlaying = false) }
    }

    private fun resolveFileName(uri: Uri): String? {
        return try {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        } catch (_: Exception) {
            null
        }
    }
}
