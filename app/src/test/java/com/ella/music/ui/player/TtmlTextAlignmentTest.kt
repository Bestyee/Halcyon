package com.ella.music.ui.player

import androidx.compose.ui.text.style.TextAlign
import com.ella.music.data.parser.LrcParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TtmlTextAlignmentTest {
    @Test
    fun existingExternalTtmlWithoutSingersUsesTheSelectedAlignment() {
        val lines = LrcParser.parse(ttml("""
            <p begin="1s" end="2s">First line</p>
            <p begin="3s" end="4s" ttm:agent="  ">Second line</p>
        """.trimIndent())).lyrics

        assertEquals(2, lines.size)
        assertEquals(listOf(null, null), lines.map { it.agent })
        assertTrue(lines.all { it.duetTextAlign(TextAlign.Center) == TextAlign.Center })
    }

    private fun ttml(paragraphs: String, agents: String = "") = """
        <tt xmlns="http://www.w3.org/ns/ttml" xmlns:ttm="http://www.w3.org/ns/ttml#metadata">
          <head><metadata>$agents</metadata></head>
          <body><div>$paragraphs</div></body>
        </tt>
    """.trimIndent().trim()
}
