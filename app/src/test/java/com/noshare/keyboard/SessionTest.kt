package com.noshare.keyboard

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class SessionTest {
    companion object {
        private val dictionary = Dictionary(File("src/main/assets/lexicon.bin").inputStream())
    }
    private val s = Session(dictionary)
    private fun type(value: String) = value.map { s.letter(it.toString()) }.joinToString("")

    @Test fun fullPhrases() {
        mapOf("nihao" to "你好", "zhongguo" to "中国", "shijie" to "世界",
            "nihaoshijie" to "你好世界", "woaini" to "我爱你", "nv" to "女",
            "jinxiangshurufa" to "禁享输入法", "zhongwen" to "中文", "xiexie" to "谢谢",
            "pinyin" to "拼音").forEach { (code, expected) ->
            assertEquals("", type(code))
            assertEquals(expected, s.flush())
            assertEquals("", s.raw)
        }
    }

    @Test fun compoundAndLeadingSelectionClearsPreview() {
        type("nihaozhongguo")
        assertEquals("你好中国", s.choices.first().text)
        assertEquals("你好", s.select(s.choices.first { it.text == "你好" }))
        assertEquals("", s.raw)
        assertEquals("", s.flush())
    }

    @Test fun alternateAndDelete() {
        type("nihaox")
        assertTrue(s.backspace())
        assertEquals("你", s.select(s.choices.first { it.text == "你" }))
        assertEquals("", s.raw)
        type("hao")
        assertEquals("号", s.select(s.choices.first { it.text == "号" }))
        assertFalse(s.backspace())
    }

    @Test fun noCandidateOrLiteral() {
        type("vvvvv")
        assertEquals("vvvvv", s.flush())
        type("nihao")
        assertEquals("nihao", s.flush(true))
    }

    @Test fun englishAndShift() {
        s.switchLanguage()
        assertEquals("abc", type("abc"))
        s.shift()
        assertEquals("XYZ", type("xyz"))
        s.shift()
        assertEquals("z", type("z"))
        assertTrue(s.choices.isEmpty())
    }

    @Test fun passwordCannotCompose() {
        type("zhongwen")
        val oldChoice = s.choices.first()
        s.start(true, false, false)
        assertEquals("", s.select(oldChoice))
        s.switchLanguage()
        assertEquals("nihao", type("nihao"))
        assertTrue(s.choices.isEmpty())
        assertEquals("", s.raw)
        s.start(true, true, false)
        assertEquals(Panel.NUMBERS, s.panel)
        s.switchPanel(Panel.LETTERS)
        assertEquals("test", type("test"))
        assertFalse(s.chinese)
    }

    @Test fun panelChangeAndNewField() {
        type("ceshi")
        assertEquals("测试", s.switchPanel(Panel.SYMBOLS))
        assertEquals(Panel.SYMBOLS, s.panel)
        s.start(false, false, false)
        assertEquals(Panel.LETTERS, s.panel)
        type("nihao")
        s.start(false, false, true)
        assertTrue(s.choices.isEmpty())
        assertEquals("", s.raw)
    }

    @Test fun boundedBuffer() {
        type("z".repeat(70))
        assertEquals(48, s.raw.length)
        s.clear()
        assertTrue(s.raw.isEmpty())
        assertTrue(s.choices.isEmpty())
    }
}
