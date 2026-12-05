package com.example.lyrics

import com.example.model.LyricLine

object LyricsParser {

  private val lrcTagRegex = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")
  private val srtTimeRegex =
      Regex("""(\d{2}):(\d{2}):(\d{2})[,.](\d{3})\s*-->\s*\d{2}:\d{2}:\d{2}[,.]\d{3}""")
  private val metadataTagRegex = Regex("""^\[(ar|ti|al|by|offset|length|re|ve):.*]$""", RegexOption.IGNORE_CASE)

  fun parse(rawText: String, trackDurationMs: Long): List<LyricLine> {
    val trimmed = rawText.trim()
    if (trimmed.isEmpty()) return emptyList()

    // 1. Try LRC format
    val lrcLines = parseLrc(trimmed)
    if (lrcLines.isNotEmpty()) {
      return lrcLines
    }

    // 2. Try SRT format
    val srtLines = parseSrt(trimmed)
    if (srtLines.isNotEmpty()) {
      return srtLines
    }

    // 3. Fallback: plain text lines auto-distributed across track duration
    return distributePlainLyrics(trimmed, trackDurationMs)
  }

  fun parseLrc(rawText: String): List<LyricLine> {
    val result = mutableListOf<LyricLine>()
    rawText.lines().forEach { line ->
      val cleanLine = line.trim()
      if (cleanLine.isEmpty() || metadataTagRegex.matches(cleanLine)) return@forEach

      val matches = lrcTagRegex.findAll(cleanLine).toList()
      if (matches.isEmpty()) return@forEach

      val lyricBody = lrcTagRegex.replace(cleanLine, "").trim()
      matches.forEach { match ->
        val minutes = match.groupValues[1].toLongOrNull() ?: 0L
        val seconds = match.groupValues[2].toLongOrNull() ?: 0L
        val fractionStr = match.groupValues[3]
        val millis =
            when (fractionStr.length) {
              0 -> 0L
              1 -> (fractionStr.toLongOrNull() ?: 0L) * 100L
              2 -> (fractionStr.toLongOrNull() ?: 0L) * 10L
              else -> fractionStr.take(3).toLongOrNull() ?: 0L
            }
        val timestampMs = minutes * 60_000L + seconds * 1_000L + millis
        if (lyricBody.isNotEmpty()) {
          result += LyricLine(timestampMs = timestampMs, text = lyricBody)
        }
      }
    }
    return result.sortedBy { it.timestampMs }
  }

  fun parseSrt(rawText: String): List<LyricLine> {
    val blocks = rawText.replace("\r\n", "\n").split(Regex("""\n\s*\n"""))
    val result = mutableListOf<LyricLine>()
    blocks.forEach { block ->
      val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
      val timeLineIndex = lines.indexOfFirst { srtTimeRegex.containsMatchIn(it) }
      if (timeLineIndex >= 0 && timeLineIndex + 1 < lines.size) {
        val match = srtTimeRegex.find(lines[timeLineIndex]) ?: return@forEach
        val hours = match.groupValues[1].toLongOrNull() ?: 0L
        val mins = match.groupValues[2].toLongOrNull() ?: 0L
        val secs = match.groupValues[3].toLongOrNull() ?: 0L
        val ms = match.groupValues[4].toLongOrNull() ?: 0L
        val timestampMs = hours * 3_600_000L + mins * 60_000L + secs * 1_000L + ms
        val text = lines.drop(timeLineIndex + 1).joinToString(" ")
        if (text.isNotEmpty()) {
          result += LyricLine(timestampMs = timestampMs, text = text)
        }
      }
    }
    return result.sortedBy { it.timestampMs }
  }

  fun distributePlainLyrics(rawText: String, trackDurationMs: Long): List<LyricLine> {
    val lines =
        rawText.lines()
            .map { lrcTagRegex.replace(it.trim(), "").trim() }
            .filter { it.isNotEmpty() }
    if (lines.isEmpty()) return emptyList()

    val safeDuration = if (trackDurationMs > 4_000L) trackDurationMs else lines.size * 3_500L
    val leadInMs = (safeDuration * 0.04f).toLong().coerceAtMost(2_000L)
    val usableSpan = (safeDuration - leadInMs - 1_500L).coerceAtLeast(lines.size * 1_500L)
    val stepMs = usableSpan / lines.size.coerceAtLeast(1)

    return lines.mapIndexed { index, text ->
      LyricLine(timestampMs = leadInMs + index * stepMs, text = text)
    }
  }

  fun toLrcString(lines: List<LyricLine>): String {
    return lines.sortedBy { it.timestampMs }.joinToString("\n") { line ->
      val totalSeconds = (line.timestampMs.coerceAtLeast(0L)) / 1000L
      val minutes = totalSeconds / 60L
      val seconds = totalSeconds % 60L
      val centis = ((line.timestampMs.coerceAtLeast(0L)) % 1000L) / 10L
      "[%02d:%02d.%02d] %s".format(minutes, seconds, centis, line.text)
    }
  }

  fun findActiveIndex(lines: List<LyricLine>, effectivePositionMs: Long): Int {
    if (lines.isEmpty()) return -1
    var active = -1
    for (i in lines.indices) {
      if (lines[i].timestampMs <= effectivePositionMs) {
        active = i
      } else {
        break
      }
    }
    return active
  }

  fun lineProgress(
      lines: List<LyricLine>,
      activeIndex: Int,
      effectivePositionMs: Long,
      trackDurationMs: Long,
  ): Float {
    if (activeIndex < 0 || activeIndex >= lines.size) return 0f
    val start = lines[activeIndex].timestampMs
    val end =
        if (activeIndex + 1 < lines.size) {
          lines[activeIndex + 1].timestampMs
        } else {
          maxOf(start + 4_000L, trackDurationMs)
        }
    val span = (end - start).coerceAtLeast(500L)
    return ((effectivePositionMs - start).toFloat() / span.toFloat()).coerceIn(0f, 1f)
  }
}
