package com.example.data

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer

private const val TAG = "MediaAudioExtractor"
private const val MAX_INLINE_BYTES = 18 * 1024 * 1024 // Stay safely below Gemini 20MB inline limit

data class PreparedMediaPayload(
    val bytes: ByteArray,
    val mimeType: String,
    val isAudioExtracted: Boolean
)

class MediaAudioExtractor(private val context: Context) {

    suspend fun prepareForGemini(uri: Uri): Result<PreparedMediaPayload> = withContext(Dispatchers.IO) {
        try {
            // 1. Prefer compact audio-only track extraction so larger videos stay under 18MB
            val extractedAudio = extractAudioTrack(uri)
            if (extractedAudio != null && extractedAudio.size in 1..MAX_INLINE_BYTES) {
                Log.d(TAG, "Extracted audio track (${extractedAudio.size} bytes) for Gemini.")
                return@withContext Result.success(
                    PreparedMediaPayload(
                        bytes = extractedAudio,
                        mimeType = "audio/mp4",
                        isAudioExtracted = true
                    )
                )
            }

            // 2. Fallback to raw video bytes when under 18MB
            val mimeType = context.contentResolver.getType(uri) ?: "video/mp4"
            val declaredSize = queryFileSize(uri)
            if (declaredSize > MAX_INLINE_BYTES) {
                return@withContext Result.failure(
                    IllegalArgumentException(
                        "قەبارەی فایلەکە زۆر گەورەیە (${declaredSize / (1024 * 1024)} MB). تکایە ڤیدیۆیەکی کورتتر هەڵبژێرە یان فایلی SRT بهێنە."
                    )
                )
            }

            val rawBytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                val buffer = stream.readBytes()
                if (buffer.size > MAX_INLINE_BYTES) null else buffer
            } ?: return@withContext Result.failure(
                IllegalArgumentException("قەبارەی ڤیدیۆکە لە ١٨ مێگابایت زیاترە و ناتوانرێت ڕاستەوخۆ بنێردرێت.")
            )

            Result.success(
                PreparedMediaPayload(
                    bytes = rawBytes,
                    mimeType = mimeType,
                    isAudioExtracted = false
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed preparing media payload", e)
            Result.failure(e)
        }
    }

    private fun extractAudioTrack(uri: Uri): ByteArray? {
        var extractor: MediaExtractor? = null
        var muxer: MediaMuxer? = null
        val tempFile = File.createTempFile("kurdisub_audio_", ".m4a", context.cacheDir)
        return try {
            extractor = MediaExtractor().apply {
                setDataSource(context, uri, null)
            }

            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = format
                    break
                }
            }

            if (audioTrackIndex == -1 || audioFormat == null) {
                return null
            }

            extractor.selectTrack(audioTrackIndex)
            muxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxerTrackIndex = muxer.addTrack(audioFormat)
            muxer.start()

            val maxInputSize = if (audioFormat.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                audioFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceAtLeast(64 * 1024)
            } else {
                256 * 1024
            }
            val buffer = ByteBuffer.allocate(maxInputSize)
            val bufferInfo = MediaCodec.BufferInfo()

            while (true) {
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break

                bufferInfo.offset = 0
                bufferInfo.size = sampleSize
                bufferInfo.presentationTimeUs = extractor.sampleTime
                bufferInfo.flags = extractor.sampleFlags

                muxer.writeSampleData(muxerTrackIndex, buffer, bufferInfo)
                extractor.advance()
            }

            muxer.stop()
            muxer.release()
            muxer = null

            val bytes = tempFile.readBytes()
            if (bytes.isEmpty()) null else bytes
        } catch (e: Exception) {
            Log.w(TAG, "Audio extraction fallback triggered: ${e.message}")
            null
        } finally {
            try {
                extractor?.release()
            } catch (_: Exception) {
            }
            try {
                muxer?.release()
            } catch (_: Exception) {
            }
            tempFile.delete()
        }
    }

    private fun queryFileSize(uri: Uri): Long {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (idx >= 0 && !cursor.isNull(idx)) cursor.getLong(idx) else -1L
                    } else -1L
                } ?: -1L
        } catch (_: Exception) {
            -1L
        }
    }
}
