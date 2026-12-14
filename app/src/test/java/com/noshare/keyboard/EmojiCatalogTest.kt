package com.noshare.keyboard

import org.junit.Assert.*
import org.junit.Test
import java.util.regex.Pattern

class EmojiCatalogTest {
    private val items = EmojiCatalog.groups.flatMap { it.second }

    @Test fun distinctCompleteGraphemes() {
        val grapheme = Pattern.compile("\\X")
        assertEquals(items.size, items.distinct().size)
        for (item in items) {
            assertTrue(item, grapheme.matcher(item).matches())
            assertFalse(item.contains('\uFFFD'))
        }
    }

    @Test fun combinedSymbolsRemainSingleOptions() {
        for (value in listOf("👩‍💻", "❤️", "🇨🇳", "1️⃣")) assertTrue(value in items)
    }
}
