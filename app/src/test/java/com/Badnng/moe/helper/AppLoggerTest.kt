package com.Badnng.moe.helper

import java.nio.charset.StandardCharsets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AppLoggerTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun extractsTagFromStandardLogcatTimeLine() {
        assertEquals(
            "Tag",
            extractLogcatTag("04-29 17:13:58.239  1234  5678 D Tag: message"),
        )
    }

    @Test
    fun extractsTagWhenLogcatPadsColumnsWithMultipleSpaces() {
        assertEquals(
            "PaddleOcrHelper",
            extractLogcatTag("12-02 09:01:02.003   123   456 W PaddleOcrHelper:   msg"),
        )
        assertEquals(
            "UpdateCheck",
            extractLogcatTag("12-02 09:01:02.003 1 2 I    UpdateCheck: check"),
        )
    }

    @Test
    fun keepsSpacesInsideTagAndTrimsPaddingBeforeColon() {
        assertEquals(
            "My Tag",
            extractLogcatTag("12-02 09:01:02.003 1 2 I My Tag: hello"),
        )
        assertEquals(
            "Tag",
            extractLogcatTag("12-02 09:01:02.003 1 2 I Tag   : hello"),
        )
    }

    @Test
    fun returnsNullForNonLogcatLines() {
        assertNull(extractLogcatTag(""))
        assertNull(extractLogcatTag("--------- beginning of main"))
        assertNull(extractLogcatTag("12-02 09:01:02.003 1 2 I nocolon"))
        assertNull(extractLogcatTag("12-02 09:01:02.003 1 2"))
        assertNull(extractLogcatTag("12-02 09:01:02.003 1 2 I : empty tag"))
    }

    @Test
    fun utf8ByteLengthMatchesPlatformEncoder() {
        val samples = listOf(
            "",
            "plain ascii",
            "取餐码 1234",
            "😀 emoji",
            "混合 ascii 取餐码 🚚\n",
            "a\uD83D",
            "\uDE00",
            "\uD83D\uDE00",
        )
        for (sample in samples) {
            assertEquals(
                "byte length mismatch for: $sample",
                sample.toByteArray(StandardCharsets.UTF_8).size.toLong(),
                utf8ByteLength(sample),
            )
        }
    }

    @Test
    fun trimKeepsTailOnLineBoundaryAndResetsLength() {
        val file = temporaryFolder.newFile("app.log")
        val content = buildString {
            repeat(500) { index -> append("line-").append(index).append('\n') }
        }
        file.writeText(content, Charsets.UTF_8)

        val keptBytes = trimLogFileToTailBytes(file, 128L)

        assertEquals(file.length(), keptBytes)
        assertTrue(keptBytes > 0L)
        assertTrue(keptBytes <= 128L)
        val trimmed = file.readText(Charsets.UTF_8)
        assertTrue(content.endsWith(trimmed))
        assertTrue(trimmed.endsWith("\n"))
    }

    @Test
    fun trimDoesNotSplitUtf8Characters() {
        val file = temporaryFolder.newFile("utf8.log")
        val content = "开始\n取餐码 A123\n快递单号 SF123456\n结束\n"
        file.writeText(content, Charsets.UTF_8)

        val keptBytes = trimLogFileToTailBytes(file, 20L)

        val trimmed = file.readText(Charsets.UTF_8)
        assertEquals(file.length(), keptBytes)
        assertTrue(trimmed.length < content.length)
        assertTrue(content.endsWith(trimmed))
        assertFalse(trimmed.contains('\uFFFD'))
        assertTrue(trimmed.endsWith("\n"))
    }

    @Test
    fun trimKeepsFileWhenItFitsWithinLimit() {
        val file = temporaryFolder.newFile("small.log")
        file.writeText("abc\n", Charsets.UTF_8)

        assertEquals(4L, trimLogFileToTailBytes(file, 100L))
        assertEquals("abc\n", file.readText(Charsets.UTF_8))
    }

    @Test
    fun trimWithZeroBytesEmptiesFile() {
        val file = temporaryFolder.newFile("empty.log")
        file.writeText("abc", Charsets.UTF_8)

        assertEquals(0L, trimLogFileToTailBytes(file, 0L))
        assertEquals(0L, file.length())
    }

    @Test
    fun trimKeepsRawTailWhenThereIsNoLineBreak() {
        val file = temporaryFolder.newFile("single-line.log")
        file.writeText("x".repeat(100), Charsets.UTF_8)

        val keptBytes = trimLogFileToTailBytes(file, 10L)

        assertEquals(10L, keptBytes)
        assertEquals(10L, file.length())
        assertEquals("x".repeat(10), file.readText(Charsets.UTF_8))
    }

    @Test
    fun trimStartsExactlyAtLineBoundaryWhenTailBeginsOnNewline() {
        val file = temporaryFolder.newFile("boundary.log")
        file.writeText("aaaa\nbbbb\n", Charsets.UTF_8)

        val keptBytes = trimLogFileToTailBytes(file, 5L)

        assertEquals(5L, keptBytes)
        assertEquals("bbbb\n", file.readText(Charsets.UTF_8))
    }
}
