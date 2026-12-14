package com.noshare.keyboard

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class FeatureTest {
    private fun asset(name:String) = File("src/main/assets/$name").inputStream()
    private fun index(mode:Mode) = CodeIndex(asset(mode.asset+".idx"))
    private val s=Session()
    private fun type(input:String) = input.forEach { s.letter(it.toString()) }

    @Test fun t9WordsAndBackspace() {
        s.layout(Mode.T9,index(Mode.T9))
        type("64426")
        assertTrue(s.choices.take(4).any { it.text=="你好" })
        assertTrue(s.backspace())
        assertEquals("6442",s.raw)
        s.clear()
        type("94664486")
        assertTrue(s.choices.any { it.text=="中国" })
    }
    @Test fun flypy() {
        s.layout(Mode.FLY,index(Mode.FLY))
        type("nihc")
        assertTrue(s.choices.take(4).any { it.text=="你好" })
        s.clear()
        type("vsgo")
        assertTrue(s.choices.any { it.text=="中国" })
    }
    @Test fun shape() {
        assertTrue("我" in index(Mode.WUBI).find("trnt"))
        assertTrue("大" in index(Mode.STROKE).find("hpn"))
        assertTrue("林" in CodeIndex(asset("radical.idx")).find("木"))
    }
    @Test fun spelling() {
        val en=EnglishWords(asset("english.bin"))
        assertTrue("the" in en.corrections("teh"))
        assertTrue("hello" in en.corrections("helllo"))
        assertTrue(en.corrections("keyboard").isEmpty())
        s.start(false,false,true)
        s.assistEnglish=true
        type("brb")
        assertEquals("be right back",s.choices.first().text)
        assertEquals("brb",s.flush())
    }
    @Test fun amounts() {
        assertEquals("壹万零叁元零伍分", Assist.convert("10003.05",true))
        assertEquals("十亿零一", Assist.convert("1000000001",false))
        assertEquals("零元整",Assist.convert("0",true))
        assertNull(Assist.convert("1.012",true))
    }
    @Test fun privateAndShortcut() {
        s.snippets=listOf("dz=一个地址")
        type("dz")
        assertEquals("一个地址",s.flush())
        s.start(true,false,true)
        s.assistEnglish=true
        s.layout(Mode.T9,index(Mode.T9))
        assertEquals("d",s.letter("d"))
        assertTrue(s.choices.isEmpty())
    }
    @Test fun oneWordContextIsEphemeral() {
        s.next=CodeIndex(asset("next.idx"))
        s.follow=true
        s.afterSelection("今天")
        assertEquals("晚上",s.continuations.first())
        s.letter("n")
        assertTrue(s.continuations.isEmpty())
        s.start(false,false,false,true)
        s.afterSelection("今天")
        assertTrue(s.continuations.isEmpty())
    }
    @Test fun fuzzy() {
        assertTrue("zhong" in Assist.fuzzyKeys("zong"))
        assertTrue("lin" in Assist.fuzzyKeys("nin"))
        assertTrue("shen" in Assist.fuzzyKeys("sheng"))
    }
}
