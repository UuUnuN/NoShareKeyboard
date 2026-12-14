package com.noshare.keyboard

import java.io.Reader

class Readings(input: Reader) {
    private val readings = arrayOfNulls<String>(0xa000 - 0x4e00)
    private val valid = hashSetOf<String>()

    init {
        input.buffered().useLines { lines ->
            lines.forEach { line ->
                val list = line.substring(2)
                readings[line.first().code - 0x4e00] = list
                valid.addAll(list.split(' '))
            }
        }
    }

    fun describe(text: String) = text.take(12).mapNotNull { c ->
        readings.getOrNull(c.code-0x4e00)?.let { "$c  $it" }
    }.joinToString("\n")

    /** Optional spelling. Explicit syllable boundaries also permit dialectal names. */
    fun resolve(word: String, spelling: String): List<String>? {
        if (word.length in 2..32 && word.all { it in 'a'..'z' || it in 'A'..'Z' })
            return if (spelling.isBlank()) listOf(word.lowercase()) else null
        if (word.length !in 1..12 || word.any { it !in '一'..'鿿' }) return null
        val code = spelling.trim().lowercase().replace('ü', 'v').replace('’', ' ')
            .replace('\'', ' ').replace(Regex("\\s+"), " ")
        if (code.replace(" ", "").length > 48) return null
        if (' ' in code) return code.split(' ').takeIf { parts ->
            parts.size == word.length && parts.all { it in valid }
        }
        val options = word.map { readings[it.code - 0x4e00]?.split(' ').orEmpty() }
        if (options.any { it.isEmpty() }) return null
        if (code.isEmpty()) return options.map { it.first() }.takeIf { parts -> parts.sumOf { it.length } <= 48 }
        val failed = hashSetOf<Pair<Int,Int>>()
        fun split(index: Int, offset: Int): List<String>? {
            if (index == word.length) return if (offset == code.length) emptyList() else null
            if (!failed.add(index to offset)) return null
            for (s in options[index]) if (code.startsWith(s, offset)) {
                val rest = split(index + 1, offset + s.length) ?: continue
                return listOf(s) + rest
            }
            return null
        }
        return split(0, 0)
    }
}
