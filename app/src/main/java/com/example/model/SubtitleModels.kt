package com.example.model

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.NotoNaskhArabicFontFamily
import com.example.ui.theme.SubAmber
import com.example.ui.theme.SubCyan
import com.example.ui.theme.SubEmerald
import com.example.ui.theme.SubSoftYellow
import com.example.ui.theme.SubWhite
import com.example.ui.theme.TajawalFontFamily
import com.example.ui.theme.VazirmatnFontFamily
import java.util.Locale
import java.util.UUID

data class SubtitleCue(
    val id: String = UUID.randomUUID().toString(),
    val startMs: Long,
    val endMs: Long,
    val originalText: String,
    val kurdishText: String
)

enum class SubtitlePosition(val labelKey: String) {
    TOP("top"),
    MIDDLE("middle"),
    BOTTOM("bottom")
}

enum class KurdishDialect(
    val id: String,
    val kurdishTitle: String,
    val promptInstruction: String
) {
    SORANI(
        id = "sorani",
        kurdishTitle = "سۆرانی",
        promptInstruction = "Central Kurdish (Sorani) written in standard Kurdish Arabic script (ئەلفوبێی کوردی سۆرانی with proper ی، ک، گ، ڤ، پ، چ، ژ، ڕ، ڵ، ۆ، ێ). Use natural, idiomatic Sorani phrasing suitable for cinema subtitles."
    ),
    KURMANJI(
        id = "kurmanji",
        kurdishTitle = "کورمانجی",
        promptInstruction = "Northern Kurdish (Kurmanji) written in standard Hawar Latin script (ç, ê, î, ş, û). Use natural, concise Kurmanji phrasing suitable for cinema subtitles."
    )
}

enum class SubtitleFontChoice(
    val id: String,
    val displayName: String,
    val fontFamily: FontFamily
) {
    VAZIRMATN("vazirmatn", "Vazirmatn", VazirmatnFontFamily),
    NOTO_NASKH("noto_naskh", "Noto Naskh", NotoNaskhArabicFontFamily),
    CAIRO("cairo", "Cairo", CairoFontFamily),
    TAJAWAL("tajawal", "Tajawal", TajawalFontFamily),
    AMIRI("amiri", "Amiri", AmiriFontFamily)
}

enum class SubtitleColorChoice(
    val id: String,
    val color: Color,
    val label: String
) {
    WHITE("white", SubWhite, "سپی"),
    AMBER("amber", SubAmber, "زێڕین"),
    SOFT_YELLOW("yellow", SubSoftYellow, "زەرد"),
    CYAN("cyan", SubCyan, "شینی ئاسمانی"),
    EMERALD("emerald", SubEmerald, "سەوز")
}

data class SubtitleStyle(
    val fontChoice: SubtitleFontChoice = SubtitleFontChoice.VAZIRMATN,
    val fontSizeSp: Float = 20f,
    val position: SubtitlePosition = SubtitlePosition.BOTTOM,
    val textColor: SubtitleColorChoice = SubtitleColorChoice.WHITE,
    val bgOpacity: Float = 0.72f,
    val showBackground: Boolean = true,
    val textOutline: Boolean = true
)

object SubtitleTimeFormat {
    fun formatClock(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val totalSeconds = safe / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatCompactTimestamp(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val totalSeconds = safe / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        val tenths = (safe % 1000L) / 100L
        return String.format(Locale.US, "%02d:%02d.%d", minutes, seconds, tenths)
    }

    fun formatSrtTimestamp(ms: Long): String = formatTimestamp(ms, ',')

    fun formatVttTimestamp(ms: Long): String = formatTimestamp(ms, '.')

    private fun formatTimestamp(ms: Long, decimalSep: Char): String {
        val safe = ms.coerceAtLeast(0L)
        val hours = safe / 3_600_000L
        val minutes = (safe % 3_600_000L) / 60_000L
        val seconds = (safe % 60_000L) / 1000L
        val millis = safe % 1000L
        return String.format(
            Locale.US,
            "%02d:%02d:%02d%c%03d",
            hours,
            minutes,
            seconds,
            decimalSep,
            millis
        )
    }

    fun parseTimestamp(raw: String): Long? {
        val cleaned = raw.trim().replace(',', '.')
        val parts = cleaned.split(":")
        return try {
            when (parts.size) {
                3 -> {
                    val h = parts[0].toLong()
                    val m = parts[1].toLong()
                    val secParts = parts[2].split(".")
                    val s = secParts[0].toLong()
                    val ms = if (secParts.size > 1) secParts[1].padEnd(3, '0').take(3).toLong() else 0L
                    ((h * 3600L) + (m * 60L) + s) * 1000L + ms
                }
                2 -> {
                    val m = parts[0].toLong()
                    val secParts = parts[1].split(".")
                    val s = secParts[0].toLong()
                    val ms = if (secParts.size > 1) secParts[1].padEnd(3, '0').take(3).toLong() else 0L
                    ((m * 60L) + s) * 1000L + ms
                }
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }
}

object SubtitleCodec {
    private val TIMESTAMP_LINE_REGEX = Regex(
        """(\d{1,2}:?\d{2}:\d{2}[.,]\d{1,3})\s*-->\s*(\d{1,2}:?\d{2}:\d{2}[.,]\d{1,3})"""
    )

    fun toSrt(cues: List<SubtitleCue>): String {
        val sorted = cues.sortedBy { it.startMs }
        return buildString {
            sorted.forEachIndexed { index, cue ->
                val text = cue.kurdishText.ifBlank { cue.originalText }.trim()
                append(index + 1).append('\n')
                append(SubtitleTimeFormat.formatSrtTimestamp(cue.startMs))
                append(" --> ")
                append(SubtitleTimeFormat.formatSrtTimestamp(cue.endMs.coerceAtLeast(cue.startMs + 200L)))
                append('\n')
                append(text)
                append("\n\n")
            }
        }.trimEnd() + "\n"
    }

    fun toVtt(cues: List<SubtitleCue>): String {
        val sorted = cues.sortedBy { it.startMs }
        return buildString {
            append("WEBVTT\n\n")
            sorted.forEachIndexed { index, cue ->
                val text = cue.kurdishText.ifBlank { cue.originalText }.trim()
                append(index + 1).append('\n')
                append(SubtitleTimeFormat.formatVttTimestamp(cue.startMs))
                append(" --> ")
                append(SubtitleTimeFormat.formatVttTimestamp(cue.endMs.coerceAtLeast(cue.startMs + 200L)))
                append('\n')
                append(text)
                append("\n\n")
            }
        }.trimEnd() + "\n"
    }

    fun parseSrtOrVtt(raw: String): List<SubtitleCue> {
        val normalized = raw
            .removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
        val blocks = normalized.split(Regex("\n\\s*\n"))
        val cues = mutableListOf<SubtitleCue>()

        for (block in blocks) {
            val lines = block.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
            if (lines.isEmpty()) continue
            if (lines.first().startsWith("WEBVTT", ignoreCase = true)) continue

            val timeIdx = lines.indexOfFirst { TIMESTAMP_LINE_REGEX.containsMatchIn(it) }
            if (timeIdx == -1) continue

            val match = TIMESTAMP_LINE_REGEX.find(lines[timeIdx]) ?: continue
            val startMs = SubtitleTimeFormat.parseTimestamp(match.groupValues[1]) ?: continue
            val endMs = SubtitleTimeFormat.parseTimestamp(match.groupValues[2]) ?: (startMs + 2500L)
            val textLines = lines.drop(timeIdx + 1)
                .joinToString("\n")
                .replace(Regex("<[^>]+>"), "")
                .trim()
            if (textLines.isBlank()) continue

            val containsArabicScript = textLines.any { it in '\u0600'..'\u06FF' }
            cues.add(
                SubtitleCue(
                    startMs = startMs,
                    endMs = endMs.coerceAtLeast(startMs + 250L),
                    originalText = if (containsArabicScript) "" else textLines,
                    kurdishText = if (containsArabicScript) textLines else ""
                )
            )
        }
        return cues.sortedBy { it.startMs }
    }

    fun sampleDemoCues(dialect: KurdishDialect): List<SubtitleCue> = listOf(
        SubtitleCue(
            startMs = 0L,
            endMs = 3200L,
            originalText = "Welcome to KurdiSub Studio, your smart subtitle editor.",
            kurdishText = if (dialect == KurdishDialect.SORANI) {
                "بەخێربێن بۆ KurdiSub Studio، ستۆدیۆی زیرەکی ژێرنووسی کوردی."
            } else {
                "Bi xêr hatin KurdiSub Studio, studyoya jîr a binnivîsa kurdî."
            }
        ),
        SubtitleCue(
            startMs = 3400L,
            endMs = 6800L,
            originalText = "Pick any video to automatically transcribe and translate into Kurdish.",
            kurdishText = if (dialect == KurdishDialect.SORANI) {
                "هەر ڤیدیۆیەک هەڵبژێرە بۆ وەرگێڕانی خۆکار بۆ زمانی کوردی."
            } else {
                "Her vîdyoyekê hilbijêre ji bo wergerandina xweber bo kurdî."
            }
        ),
        SubtitleCue(
            startMs = 7000L,
            endMs = 10500L,
            originalText = "Customize Kurdish fonts, colors, position, and export SRT or VTT.",
            kurdishText = if (dialect == KurdishDialect.SORANI) {
                "فۆنت و ڕەنگ و شوێنی ژێرنووس بگۆڕە و بە SRT یان VTT هەناردەی بکە."
            } else {
                "Font, reng û cihê binnivîsê biguherîne û wekî SRT an VTT tomar bike."
            }
        )
    )
}
