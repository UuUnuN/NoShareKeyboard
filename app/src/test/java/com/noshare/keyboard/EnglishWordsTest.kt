package com.noshare.keyboard

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer

class EnglishWordsTest {
    private val file = File("src/main/assets/english.bin")
    private val english = EnglishWords(file.inputStream())
    private val chinese = Dictionary(File("src/main/assets/lexicon.bin").inputStream())
    private val session = Session(chinese,english).also { it.switchLanguage() }
    private fun type(s: String) = s.map { session.letter(it.toString()) }.joinToString("")

    @Test fun everyPrefixMatchesReferenceRanking() {
        val data = file.readBytes()
        val head = ByteBuffer.wrap(data)
        val start = 12 + english.size * 4 + head.getInt(8) * 56
        val words = String(data, start, data.size - start, Charsets.US_ASCII).split('\u0000').dropLast(1)
        assertTrue(english.size > 80000)
        assertEquals(english.size,words.distinct().size)
        val expected = mutableMapOf<String,MutableList<String>>()
        for (word in words) for (end in 1 until word.length) {
            if (word[end-1] !in 'a'..'z') break
            val bucket = expected.getOrPut(word.take(end)) { mutableListOf() }
            if (bucket.size < 12) bucket.add(word)
        }
        for ((prefix, matches) in expected) assertEquals(prefix,matches,english.suggestions(prefix))
        println("Verified ${expected.size} distinct prefixes for ${words.size} terms")
    }

    @Test fun frequentAndSpecializedWords() {
        for ((key,word) in mapOf("he" to "hello","wor" to "world","keyb" to "keyboard",
                "priv" to "privacy","tom" to "tomorrow","algor" to "algorithm",
                "eng" to "english","compu" to "computer","techn" to "technology",
                "blu" to "bluetooth","andr" to "android","nosh" to "noshare")) {
            assertEquals(word,english.suggestions(key).first())
        }
        assertTrue(english.suggestions("xyzqqq").isEmpty())
        assertFalse(english.suggestions("hello").contains("hello"))
    }

    @Test fun caseDeleteAndSuffix() {
        session.shift()
        assertEquals("H",type("h"))
        session.shift()
        assertEquals("elx",type("elx"))
        assertFalse(session.backspace())
        assertEquals("Hello",session.suggestions.first())
        assertEquals("lo",session.completeEnglish("Hello"))
        assertEquals("",session.completeEnglish("Hello"))
        session.shift()
        assertEquals("WOR",type("wor"))
        assertEquals("WORLD",session.suggestions.first())
        assertEquals("LD",session.completeEnglish("WORLD"))
    }

    @Test fun customWordsStaySeparate() {
        val readings = Readings(File("src/main/assets/readings.txt").reader())
        val py = readings.resolve("OceanDesk","")!!
        assertNull(readings.resolve("OceanDesk","wrong"))
        val p = chinese.personal
        p.insert(CustomWord(-1,"OceanDesk",py))
        type("oce")
        assertEquals("oceanDesk",session.suggestions.first())
        assertTrue(chinese.lookup("oce").none { it.id == -1L })
        p.remove(-1)
        session.clear()
        type("oce")
        assertFalse(session.suggestions.any { it.equals("OceanDesk",true) })
        assertTrue(p.counts.isEmpty())
    }

    @Test fun switchingAndColdLoad() {
        val fresh = Session()
        fresh.start(false,false,true)
        fresh.letter("h"); fresh.letter("e")
        assertTrue(fresh.suggestions.isEmpty())
        fresh.attach(chinese,english)
        assertEquals("hello",fresh.suggestions.first())
        fresh.switchPanel(Panel.NUMBERS)
        assertTrue(fresh.suggestions.isEmpty())
        fresh.switchPanel(Panel.LETTERS)
        fresh.switchLanguage()
        "nihao".forEach { fresh.letter(it.toString()) }
        assertEquals("你好",fresh.choices.first().text)
        assertTrue(fresh.suggestions.isEmpty())
    }

    @Test fun noPasswordHints() {
        session.start(true,false,true,true,builtInDemo=true)
        type("hel")
        assertTrue(session.suggestions.isEmpty())
        session.start(false,false,true,true)
        type("hel")
        assertTrue(session.suggestions.isEmpty())
        session.start(false,false,true,true,builtInDemo=true)
        type("hel")
        assertEquals("hello",session.suggestions.first())
    }
}
