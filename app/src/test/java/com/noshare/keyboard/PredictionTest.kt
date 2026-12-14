package com.noshare.keyboard

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class PredictionTest {
    private val engine = Dictionary(File("src/main/assets/lexicon.bin").inputStream())

    @Test fun separateMatchingModes() {
        val examples = listOf(
            Triple("zhongg", "中国", Match.PREFIX),
            Triple("zhongguo", "中国", Match.FULL),
            Triple("zg", "中国", Match.INITIALS),
            Triple("pengy", "朋友", Match.PREFIX),
            Triple("shuruf", "输入法", Match.PREFIX),
            Triple("shouj", "手机", Match.PREFIX),
            Triple("zaij", "再见", Match.PREFIX),
            Triple("wanshangh", "晚上好", Match.PREFIX),
            Triple("chongq", "重庆", Match.PREFIX),
            Triple("yinh", "银行", Match.PREFIX),
            Triple("bj", "北京", Match.INITIALS),
            Triple("zgr", "中国人", Match.INITIALS)
        )
        for ((query, word, kind) in examples) {
            val result = engine.lookup(query)
            println("$query => ${result.take(6).map { it.text }}")
            assertTrue("$query $word", result.take(6).any { it.text == word && it.match == kind })
        }
        assertEquals(listOf("我","我们","我的"), engine.lookup("wo").take(3).map { it.text })
        assertTrue(engine.lookup("ni").take(3).map { it.text }.containsAll(listOf("你","你好","你们")))
    }

    @Test fun customPredictsBeforeWordIsComplete() {
        val custom = CustomWord(-7,"云河里", listOf("yun","he","li"))
        engine.personal.insert(custom)
        for (query in listOf("yunh","yunhel","yhl","yunheli")) {
            val result = engine.lookup(query)
            assertTrue(result.take(4).any { it.id == -7L && it.consumed == query.length })
        }
        engine.personal.remove(-7)
        assertTrue(engine.lookup("yunh").none { it.id == -7L })
    }

    @Test fun partialLastWordAndLearning() {
        val items = engine.lookup("wojintianqubeij")
        assertEquals("我今天去北京", items.first().text)
        assertEquals(0L,items.first().id)
        val p = engine.personal
        p.enabled = true
        val next = engine.lookup("zhon").first { it.text == "中文" }
        repeat(3) { p.selected(next.id) }
        assertEquals("中文",engine.lookup("zhon").first().text)
        assertEquals("中",engine.lookup("zhong").first().text)
        assertFalse(engine.lookup("zhon", true).first().text == "中文")
    }

    @Test fun everyLetterIsVisibleEvenDuringColdStart() {
        val session = Session()
        for (c in 'a'..'z') {
            val text = c.toString()
            session.letter(text)
            assertEquals(text,session.literal!!.text)
            assertEquals(text,session.select(session.literal!!))
            assertTrue(session.choices.isEmpty())
        }
        session.letter("n")
        session.attach(engine)
        assertEquals("n",session.literal!!.text)
        assertTrue(session.choices.any { it.text == "你" })
        session.backspace()
        assertNull(session.literal)
    }

    @Test fun directEnglishAndPrivateFields() {
        val session = Session(engine, EnglishWords(File("src/main/assets/english.bin").inputStream()))
        session.switchLanguage()
        for (s in listOf("h","e","l")) assertEquals(s,session.letter(s))
        assertTrue(session.choices.isEmpty())
        assertNull(session.literal)
        assertTrue("hello" in session.suggestions)
        assertEquals("lo",session.completeEnglish("hello"))
        assertEquals("",session.completeEnglish("hello"))
        for (secure in listOf(false,true)) {
            session.start(secure, false, true, true)
            for (c in "hello") assertEquals(c.toString(),session.letter(c.toString()))
            assertTrue(session.suggestions.isEmpty())
            assertNull(session.literal)
        }
    }
}
