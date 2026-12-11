package com.example.ai

import android.util.Log
import com.example.model.KurdishDialect
import com.example.model.SubtitleCue
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "KurdiSubAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class KurdiSubAiService {

    private val subtitleResponseSchema = Schema.obj(
        properties = mapOf(
            "detectedLanguage" to Schema.string(description = "Detected source spoken language"),
            "cues" to Schema.array(
                description = "Chronological subtitle cues with millisecond start/end times and Kurdish translation",
                items = Schema.obj(
                    properties = mapOf(
                        "startMs" to Schema.integer(description = "Cue start timestamp in milliseconds"),
                        "endMs" to Schema.integer(description = "Cue end timestamp in milliseconds"),
                        "originalText" to Schema.string(description = "Transcribed or source dialogue text"),
                        "kurdishText" to Schema.string(description = "Natural Kurdish subtitle translation")
                    )
                )
            )
        ),
        optionalProperties = listOf("detectedLanguage")
    )

    private fun subtitleConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = subtitleResponseSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun systemPrompt(): Content = content {
        text(
            """
            You are KurdiSub Studio's expert Kurdish subtitling and translation engine.
            Always produce concise, natural, readable cinema subtitles in Kurdish.
            Ensure timestamps are strictly chronological, non-overlapping, and realistic for reading speed.
            When translating to Central Kurdish (Sorani), always use accurate Unicode Kurdish Arabic letters (ئ، ا، ب، پ، ت، ج، چ، ح، خ، د، ر، ڕ، ز، ژ، س، ش، ع، غ، ف، ڤ، ق، ک، گ، ل، ڵ، م، ن، و، ۆ، ه، ە، ی، ێ).
            Never include explanatory prose outside the JSON schema.
            """.trimIndent()
        )
    }

    private val primarySubtitleModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = subtitleConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt()
        )
    }

    private val fallbackSubtitleModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = subtitleConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt()
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primarySubtitleModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model transient failure; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackSubtitleModel) }
    }

    suspend fun transcribeAndTranslateMedia(
        mediaBytes: ByteArray,
        mimeType: String,
        dialect: KurdishDialect,
        sourceLanguageHint: String
    ): List<SubtitleCue> {
        val hintClause = if (sourceLanguageHint.isNotBlank()) {
            "Source language hint: $sourceLanguageHint."
        } else {
            "Detect the spoken language automatically."
        }

        val prompt = content {
            inlineData(mediaBytes, mimeType)
            text(
                """
                Listen carefully to the spoken dialogue in this media clip.
                $hintClause
                1. Transcribe every spoken sentence or natural subtitle phrase with accurate startMs and endMs timestamps in milliseconds.
                2. Translate each cue into ${dialect.promptInstruction}
                3. Keep each subtitle cue concise (1 to 2 short lines, easy to read on screen).
                """.trimIndent()
            )
        }

        val rawJson = streamJson(prompt)
        return parseCuesJson(rawJson)
    }

    suspend fun translateTextOrSrt(
        rawInput: String,
        existingCues: List<SubtitleCue>,
        dialect: KurdishDialect,
        sourceLanguageHint: String
    ): List<SubtitleCue> {
        val hintClause = if (sourceLanguageHint.isNotBlank()) {
            "Source language hint: $sourceLanguageHint."
        } else {
            ""
        }

        val promptText = if (existingCues.isNotEmpty() && rawInput.isBlank()) {
            val serialized = JSONArray().apply {
                existingCues.forEach { cue ->
                    put(
                        JSONObject().apply {
                            put("startMs", cue.startMs)
                            put("endMs", cue.endMs)
                            put("originalText", cue.originalText.ifBlank { cue.kurdishText })
                        }
                    )
                }
            }
            """
            Translate the following subtitle cues into ${dialect.promptInstruction}
            $hintClause
            Preserve the exact startMs, endMs, and originalText values while writing fluent Kurdish subtitles in kurdishText.
            Input cues JSON:
            $serialized
            """.trimIndent()
        } else {
            """
            Convert and translate the following transcript or SRT/VTT content into timed Kurdish subtitle cues in ${dialect.promptInstruction}
            $hintClause
            If timestamps are already present, preserve them in milliseconds.
            If timestamps are absent, split the text into natural subtitle segments of ~2.5 to 4 seconds each starting from 0ms.
            Input text:
            $rawInput
            """.trimIndent()
        }

        val rawJson = streamJson(content { text(promptText) })
        return parseCuesJson(rawJson)
    }

    suspend fun polishKurdishSubtitles(
        cues: List<SubtitleCue>,
        dialect: KurdishDialect
    ): List<SubtitleCue> {
        val serialized = JSONArray().apply {
            cues.forEach { cue ->
                put(
                    JSONObject().apply {
                        put("startMs", cue.startMs)
                        put("endMs", cue.endMs)
                        put("originalText", cue.originalText)
                        put("kurdishText", cue.kurdishText)
                    }
                )
            }
        }
        val prompt = content {
            text(
                """
                Proofread, polish, and improve these Kurdish subtitles for natural flow, accurate punctuation, and proper orthography in ${dialect.promptInstruction}
                Preserve startMs, endMs, and originalText exactly. Improve kurdishText so it reads cleanly on screen.
                Input cues JSON:
                $serialized
                """.trimIndent()
            )
        }

        val rawJson = streamJson(prompt)
        return parseCuesJson(rawJson)
    }

    private suspend fun streamJson(prompt: Content): String {
        val raw = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }
        if (raw.isBlank()) {
            throw IllegalStateException("AI model returned an empty response.")
        }
        return raw
    }

    private fun parseCuesJson(jsonString: String): List<SubtitleCue> {
        val root = JSONObject(jsonString)
        val cuesArray = root.getJSONArray("cues")
        val result = ArrayList<SubtitleCue>(cuesArray.length())
        for (i in 0 until cuesArray.length()) {
            val item = cuesArray.getJSONObject(i)
            val startMs = item.optLong("startMs", i * 3000L).coerceAtLeast(0L)
            val endMs = item.optLong("endMs", startMs + 2800L).coerceAtLeast(startMs + 250L)
            val originalText = item.optString("originalText", "").trim()
            val kurdishText = item.optString("kurdishText", "").trim()
            if (originalText.isNotEmpty() || kurdishText.isNotEmpty()) {
                result.add(
                    SubtitleCue(
                        startMs = startMs,
                        endMs = endMs,
                        originalText = originalText,
                        kurdishText = kurdishText.ifEmpty { originalText }
                    )
                )
            }
        }
        return result.sortedBy { it.startMs }
    }
}
