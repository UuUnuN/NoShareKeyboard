package com.noshare.keyboard

import java.io.Reader

/** Immutable after initialization. Entries on each line are in fixed preference order. */
class Dictionary(reader: Reader) {
    private val entries = HashMap<String, List<String>>()
    private val longest: Int
    init {
        reader.buffered().useLines { lines ->
            lines.filter { it.isNotBlank() }.forEach { line ->
                val parts = line.split(' ')
                entries[parts.first()] = parts.drop(1)
            }
        }
        longest = entries.keys.maxOfOrNull { it.length } ?: 0
    }

    fun lookup(code: String): List<Candidate> {
        if (code.isEmpty()) return emptyList()
        val result = linkedSetOf<Candidate>()
        fun add(size: Int) {
            entries[code.take(size)]?.forEach { result.add(Candidate(it, size)) }
        }
        add(code.length)
        if (result.isEmpty()) {
            // Prefer fewer chunks. Break ties in favor of the longer first match.
            val n = code.length
            val cost = IntArray(n + 1) { n + 1 }
            val best = arrayOfNulls<String>(n + 1)
            cost[n] = 0
            best[n] = ""
            for (i in n - 1 downTo 0) {
                for (end in minOf(n, i + longest) downTo i + 1) {
                    if (cost[end] + 1 >= cost[i]) continue
                    val word = entries[code.substring(i, end)]?.firstOrNull() ?: continue
                    cost[i] = cost[end] + 1
                    best[i] = word + best[end]
                }
            }
            best[0]?.let { result.add(Candidate(it, n)) }
        }
        // Selecting a leading word leaves the remaining syllables editable.
        for (size in minOf(longest, code.length - 1) downTo 1) add(size)
        return result.toList()
    }
}
