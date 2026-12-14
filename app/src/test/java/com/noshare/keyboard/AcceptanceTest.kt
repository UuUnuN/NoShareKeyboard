package com.noshare.keyboard

import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class AcceptanceTest(private val code: String, private val expected: List<String>) {
    companion object {
        private val dict = Dictionary(File("src/main/assets/lexicon.bin").inputStream())
        @JvmStatic @Parameterized.Parameters(name = "{0}")
        fun cases() = listOf("a a", "h h", "w 我 我们", "wo 我 我们", "wom 我们", "women 我们",
            "wm 我们", "ni 你 你好", "nih 你好", "nh 你好", "zhon 中国 中文", "zg 中国",
            "haix 还行", "nihao 你好", "zhongguo 中国").map {
                val row = it.split(" ")
                arrayOf<Any>(row.first(), row.drop(1))
            }
    }

    @Test fun inputSelectBackspaceAndRetype() {
        val s = Session(dict)
        fun type() = code.forEach { assertEquals("",s.letter(it.toString())) }
        type()
        val words = s.choices.take(6).map { it.text }
        println("$code => ${s.literal?.text} | ${words.joinToString(" ")}")
        assertEquals(code,s.literal?.text)
        assertEquals(s.choices.size,s.choices.distinctBy { it.text }.size)
        assertTrue(s.choices.none { it.match == Match.LITERAL })
        for (term in expected) {
            assertTrue("$code expects $term in $words", term == code || term in words)
        }
        if (expected.first() != code && code != "zhon") assertEquals(expected.first(),words.first())
        if (code == "zhon") assertTrue(words.take(3).containsAll(expected))
        val previous = s.literal!!
        assertTrue(s.backspace())
        assertEquals(code.dropLast(1), s.raw)
        assertEquals(dict.lookup(s.raw), s.choices)
        s.letter(code.last().toString())
        assertEquals("",s.select(previous))
        for (term in expected) {
            if (s.raw.isEmpty()) type()
            val choice = if (term == code) s.literal!! else s.choices.first { it.text == term }
            assertEquals(term,s.select(choice))
            assertEquals("",s.raw)
            assertNull(s.literal)
            assertTrue(s.choices.isEmpty())
            assertEquals("",s.select(choice))
        }
    }
}
