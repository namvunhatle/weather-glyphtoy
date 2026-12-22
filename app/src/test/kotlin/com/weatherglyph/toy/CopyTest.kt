package com.weatherglyph.toy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class CopyTest {
    /** The strings of every build. Those of the test tools are with the debug sources. */
    @Test
    fun `no visible string says you, your or me`() {
        val strings = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/main/res/values/strings.xml")).getElementsByTagName("string")
        assertTrue(strings.length > 0)
        val word = Regex("\\b(you|your|me)\\b", RegexOption.IGNORE_CASE)
        val wrong = (0 until strings.length).map { strings.item(it).textContent }.filter { word.containsMatchIn(it) }
        assertEquals(emptyList<String>(), wrong)
    }
}
