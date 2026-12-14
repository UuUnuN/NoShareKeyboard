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

    @Test fun singleUpperReturnsToEnglishLowercase() {
        s.switchLanguage()
        s.shift(once = true)
        assertEquals("Hello", type("hello"))
        assertFalse(s.singleUpper)
        assertFalse(s.upper)
    }

    @Test fun singleUpperReturnsToPinyin() {
        s.shift(once = true)
        assertEquals("A", type("anihao"))
        assertEquals("你好", s.flush())
    }

    @Test fun clearRejectsStaleChoicesAndLiteral() {
        type("nihao")
        val old = s.choices.first()
        val raw = s.literal!!
        s.clear()
        assertTrue(s.raw.isEmpty() && s.choices.isEmpty() && s.literal == null)
        assertEquals("", s.select(old))
        assertEquals("", s.select(raw))
        assertEquals("", s.flush())
    }

    @Test fun switchingBetweenExtraPanelsFlushesOnce() {
        type("nihao")
        assertEquals("你好", s.switchPanel(Panel.KEYPAD))
        assertEquals(Panel.KEYPAD, s.panel)
        assertEquals("", s.switchPanel(Panel.PUNCTUATION))
        assertEquals(Panel.PUNCTUATION, s.panel)
        assertEquals("", s.switchPanel(Panel.LETTERS))
        assertTrue(s.chinese)
        assertEquals("", type("ni"))
    }

    @Test fun oneShotDoesNotLeakToAnotherFieldOrPanel() {
        s.shift(once = true)
        s.switchPanel(Panel.KEYPAD)
        assertFalse(s.upper || s.singleUpper)
        s.switchPanel(Panel.LETTERS)
        s.shift(once = true)
        s.start(secure = true, numeric = false, english = true)
        assertEquals("abc", type("abc"))
        assertFalse(s.singleUpper)
    }

    @Test fun pairKeysHaveExactlyOneClosingCharacter() {
        assertEquals(12, QuickSymbols.pairs.distinct().size)
        assertTrue(QuickSymbols.pairs.all { it.length == 2 && it.none(Char::isSurrogate) })
        assertTrue(QuickSymbols.marks.none { it in QuickSymbols.pairs })
    }

    @Test fun lateResultCannotOverrideBackspaceOrNewField() {
        type("nihao")
        s.backspace()
        val before = s.choices
        assertFalse(s.mergeRime("nihao", listOf("你好")))
        assertSame(before, s.choices)
        s.start(true, false, true)
        assertFalse(s.mergeRime("niha", listOf("你好")))
        assertTrue(s.choices.isEmpty())
        assertEquals("nihao", type("nihao"))
    }

    @Test fun rimeSentenceHasNoLearningIdAndCommitsOnlyOnce() {
        type("woxiangqubeijing")
        s.mergeRime(s.raw, listOf("我想去北京", "我想去北京"))
        val result = s.choices.single { it.text == "我想去北京" }
        assertEquals(0L, result.id)
        assertEquals("我想去北京", s.select(result))
        assertEquals("", s.select(result))
        assertTrue(s.raw.isEmpty())
    }

    @Test fun customIdSurvivesMerge() {
        val dict = Dictionary(File("src/main/assets/lexicon.bin").inputStream())
        dict.personal.insert(CustomWord(-42L, "妮好", listOf("ni","hao")))
        val test = Session(dict)
        "nihao".forEach { test.letter(it.toString()) }
        test.mergeRime("nihao", listOf("你好", "妮好"))
        assertEquals(-42L, test.choices.single { it.text == "妮好" }.id)
    }

    @Test fun prefixSurvivesAllInitialsExpansion() {
        type("zhon")
        s.mergeRime("zhon", listOf("之后欧尼"))
        assertTrue(s.choices.take(4).any { it.text == "中国" })
        assertFalse(s.choices.take(4).any { it.text == "之后欧尼" })
    }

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
