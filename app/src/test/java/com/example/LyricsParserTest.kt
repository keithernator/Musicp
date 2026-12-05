package com.example

import com.example.lyrics.LyricsParser
import com.example.model.LyricLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsParserTest {

  @Test
  fun `parses standard and multi-timestamp lrc lines sorted by time`() {
    val lrc =
        """
        [ti:Sample]
        [00:10.50][00:25.00] Chorus hook line
        [00:02.00] Opening verse line
        """
            .trimIndent()

    val parsed = LyricsParser.parse(lrc, 60_000L)
    assertEquals(3, parsed.size)
    assertEquals(2_000L, parsed[0].timestampMs)
    assertEquals("Opening verse line", parsed[0].text)
    assertEquals(10_500L, parsed[1].timestampMs)
    assertEquals("Chorus hook line", parsed[1].text)
    assertEquals(25_000L, parsed[2].timestampMs)
  }

  @Test
  fun `parses srt subtitles cleanly`() {
    val srt =
        """
        1
        00:00:04,200 --> 00:00:08,000
        First floating caption

        2
        00:00:09,000 --> 00:00:12,500
        Second floating caption
        """
            .trimIndent()

    val parsed = LyricsParser.parse(srt, 30_000L)
    assertEquals(2, parsed.size)
    assertEquals(4_200L, parsed[0].timestampMs)
    assertEquals("First floating caption", parsed[0].text)
    assertEquals(9_000L, parsed[1].timestampMs)
  }

  @Test
  fun `auto distributes plain text lyrics across duration`() {
    val plain = "Line one\nLine two\nLine three\nLine four"
    val parsed = LyricsParser.parse(plain, 40_000L)
    assertEquals(4, parsed.size)
    assertTrue(parsed[0].timestampMs < parsed[1].timestampMs)
    assertTrue(parsed[1].timestampMs < parsed[2].timestampMs)
    assertTrue(parsed[2].timestampMs < parsed[3].timestampMs)
  }

  @Test
  fun `finds active lyric index and progress accurately`() {
    val lines =
        listOf(
            LyricLine(1_000L, "One"),
            LyricLine(5_000L, "Two"),
            LyricLine(9_000L, "Three"),
        )
    assertEquals(-1, LyricsParser.findActiveIndex(lines, 500L))
    assertEquals(0, LyricsParser.findActiveIndex(lines, 3_000L))
    assertEquals(1, LyricsParser.findActiveIndex(lines, 7_000L))

    val progress = LyricsParser.lineProgress(lines, 1, 7_000L, 15_000L)
    assertEquals(0.5f, progress, 0.01f)
  }
}
