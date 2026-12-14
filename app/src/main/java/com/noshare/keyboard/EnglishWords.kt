package com.noshare.keyboard

import java.io.InputStream
import java.nio.ByteBuffer

/**
 * Sorted word offsets into a frequency-ordered ASCII pool (tools/build_english.py).
 * Two binary searches give the range of strict completions. Short prefixes have
 * pre-ranked ranges. Other ranges contain at most 32 entries.
 */
class EnglishWords(input: InputStream) {
    private val bytes = input.use { it.readBytes() }
    private val data = ByteBuffer.wrap(bytes)
    val size = data.getInt(4)
    private val heads = data.getInt(8)
    private val table = 12 + size * 4
    private val pool = table + heads * 56
    init { require(data.getInt(0) == 0x454e4731 && pool in 12 until bytes.size) }

    private fun offset(i: Int) = data.getInt(12 + 4 * i)

    private fun bound(key: String, upper: Boolean): Int {
        var lo = 0
        var hi = size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            val start = pool + offset(mid)
            var k = 0
            while (k < key.length && bytes[start + k].toInt() == key[k].code) k++
            val ch = bytes[start + k].toInt()
            val before = if (k == key.length) upper || ch == 0 else ch < key[k].code
            if (before) lo = mid + 1 else hi = mid
        }
        return lo
    }

    private fun top(start: Int, end: Int): IntArray {
        if (end - start <= 32) return IntArray(end - start) { offset(start + it) }.also { it.sort() }
        val key = (start.toLong() shl 32) or end.toLong()
        var lo = 0
        var hi = heads
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            val pos = table + 56 * mid
            val value = data.getLong(pos)
            when {
                value < key -> lo = mid + 1
                value > key -> hi = mid
                else -> return IntArray(12) { data.getInt(pos + 8 + it * 4) }
            }
        }
        return intArrayOf()
    }

    fun corrections(input: String): List<String> {
        val code = input.lowercase()
        if (code.length !in 3..20 || code.any { it !in 'a'..'z' }) return emptyList()
        fun rank(word: String): Int? {
            val pos = bound(word, false)-1
            if (pos < 0) return null
            val start = pool + offset(pos)
            if (start+word.length >= bytes.size || bytes[start+word.length].toInt()!=0) return null
            return if (word.indices.all { bytes[start+it].toInt()==word[it].code }) offset(pos) else null
        }
        if (rank(code)!=null) return emptyList()
        val hits = mutableMapOf<String,Int>()
        fun tryWord(value: String, priority: Int=0) {
            rank(value)?.let { hits.putIfAbsent(value, it+priority) }
        }
        for (i in 0 until code.lastIndex)
            tryWord(code.replaceRange(i,i+2,code.substring(i,i+2).reversed()))
        for (i in 0..code.length) {
            if (i<code.length) tryWord(code.removeRange(i,i+1),30000)
            for (c in 'a'..'z') {
                tryWord(code.replaceRange(i,i,c.toString()),30000)
                if (i<code.length) tryWord(code.replaceRange(i,i+1,c.toString()),60000)
            }
        }
        return hits.keys.sortedBy { hits[it] }.take(4).map {
            when {
                input.all(Char::isUpperCase) -> it.uppercase()
                input.first().isUpperCase() -> it.replaceFirstChar(Char::uppercase)
                else -> it
            }
        }
    }

    fun suggestions(prefix: String, custom: List<CustomWord> = emptyList()): List<String> {
        if (prefix.length !in 1..31 || prefix.any { it !in 'a'..'z' && it !in 'A'..'Z' }) return emptyList()
        val key = prefix.lowercase()
        val caps = prefix.length > 1 && prefix.all { it.isUpperCase() }
        val result = linkedMapOf<String, String>()
        fun add(word: String) {
            val tail = word.drop(prefix.length)
            result.putIfAbsent(word.lowercase(), prefix + if (caps) tail.uppercase() else tail)
        }
        for (item in custom) {
            if (item.text.length > prefix.length && item.text.startsWith(key, ignoreCase = true)) add(item.text)
            if (result.size == 12) break
        }
        for (value in top(bound(key, false), bound(key, true))) {
            if (result.size == 12) break
            val start = pool + value
            var end = start
            while (bytes[end].toInt() != 0) end++
            add(String(bytes, start, end - start, Charsets.US_ASCII))
        }
        return result.values.toList()
    }
}
