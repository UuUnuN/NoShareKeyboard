package com.noshare.keyboard

enum class Panel { LETTERS, NUMBERS, SYMBOLS, KEYPAD, PUNCTUATION }

internal object QuickSymbols {
    val pairs = listOf("“”", "‘’", "（）", "《》", "【】", "「」", "()", "[]", "{}", "<>", "\"\"", "''")
    val marks = listOf("，", "。", "？", "！", "、", "：", "；", "……", "——", "·", "～", "…")
}

class Session(private var dictionary: Dictionary? = null, private var englishWords: EnglishWords? = null) {
    var mode = Mode.PINYIN
        private set
    private var index: CodeIndex? = null
    var fuzzy = false
    var follow = false
    var next: CodeIndex? = null
    var continuations = emptyList<String>()
        private set
    fun afterSelection(word: String) {
        continuations = if (follow && !privateMode && chinese && !password && word.length in 1..3)
            next?.find(word).orEmpty().take(8) else emptyList()
    }
    fun dismissSuggestions() { continuations=emptyList() }
    var emojiHints = false
    var mix = false
    var assistEnglish = false
    val editingEnglish get() = !chinese && !password && allowEnglish && assistEnglish && panel == Panel.LETTERS
    var snippets = emptyList<String>()
    fun layout(next: Mode, codes: CodeIndex?) {
        if (mode != next) clear()
        mode = next
        index = codes
        if (raw.isNotEmpty()) update(raw)
    }
    internal var onSpelling: ((String) -> Unit)? = null
    private var privateMode = false
    private var allowEnglish = true
    private var overflow = 0
    private var englishPrefix = ""
    var suggestions = emptyList<String>()
        private set

    fun resetEnglish() {
        englishPrefix = ""
        overflow = 0
        suggestions = emptyList()
    }

    fun completeEnglish(word: String): String {
        if (word !in suggestions || !word.startsWith(englishPrefix) || englishPrefix.isEmpty()) return ""
        val suffix = word.drop(englishPrefix.length)
        resetEnglish()
        return suffix
    }

    private fun refreshEnglish() {
        suggestions = if (englishPrefix.isEmpty() || overflow > 0 || !allowEnglish) emptyList()
        else {
            val user = dictionary?.personal?.englishStartingWith(englishPrefix.first()).orEmpty()
            englishWords?.suggestions(englishPrefix, user).orEmpty()
        }
    }

    fun attach(index: Dictionary, words: EnglishWords? = englishWords) {
        dictionary = index
        englishWords = words
        update(raw)
        refreshEnglish()
    }

    fun learn(choice: Candidate) {
        if (!privateMode && !password) dictionary?.personal?.selected(choice.id)
    }
    var panel = Panel.LETTERS
        private set
    var chinese = true
        private set
    var singleUpper = false
        private set
    var upper = false
        private set
    var password = false
        private set
    var raw = ""
        private set
    var literal: Candidate? = null
        private set
    var choices: List<Candidate> = emptyList()
        private set

    fun start(secure: Boolean, numeric: Boolean, english: Boolean, noLearning: Boolean = false,
              builtInDemo: Boolean = false) {
        privateMode = secure || noLearning
        allowEnglish = !secure && (!noLearning || builtInDemo)
        clear()
        password = secure
        chinese = !(secure || numeric || english)
        panel = if (numeric) Panel.NUMBERS else Panel.LETTERS
        upper = false
        singleUpper = false
    }

    private fun update(input: String) {
        dismissSuggestions()
        raw = input
        literal = input.takeIf { it.isNotEmpty() }?.let { Candidate(it, it.length, 0, Match.LITERAL) }
        if (editingEnglish && input.isNotEmpty()) {
            val suggestions = englishWords?.suggestions(input).orEmpty()
            val phrases = listOfNotNull(Assist.expansions[input.lowercase()]) +
                snippets.filter { it.substringBefore('=') == input && '=' in it }.map { it.substringAfter('=') }
            val fixes = englishWords?.corrections(input).orEmpty()
            choices = (phrases + fixes.take(1) + suggestions.take(3) + fixes.drop(1) + suggestions.drop(3)).distinct()
                .map { Candidate(it,input.length) }
            onSpelling?.invoke("")
            return
        }
        val pinyin = mode == Mode.PINYIN
        val local = when {
            input.isEmpty() || password -> emptyList()
            !pinyin -> index?.find(input).orEmpty().map { Candidate(it,input.length) }
            else -> dictionary?.lookup(input, privateMode).orEmpty()
        }
        val extra = mutableListOf<Candidate>()
        if (input.isNotEmpty() && !password && pinyin) {
            if (emojiHints) local.take(4).mapNotNull { Assist.emoji[it.text] }.distinct().take(2)
                .forEach { extra.add(Candidate(it,input.length)) }
            if (mix && input.length >= 3) {
                englishWords?.suggestions(input)?.take(2)?.forEach { extra.add(Candidate(it,input.length)) }
                Assist.expansions[input]?.let { extra.add(Candidate(it,input.length)) }
            }
            if (fuzzy && input.length>=2) for (alt in Assist.fuzzyKeys(input)) {
                dictionary?.lookup(alt,privateMode)?.filter { it.match==Match.FULL }?.take(3)
                    ?.forEach { extra.add(it.copy(consumed=input.length)) }
            }
        }
        val shortcuts = if (!password && pinyin && input.isNotEmpty()) snippets.filter {
            it.substringBefore('=') == input && '=' in it
        }.map { Candidate(it.substringAfter('='),input.length) } else emptyList()
        choices = (shortcuts + local.take(3) + extra + local.drop(3)).distinctBy { it.text }
        onSpelling?.invoke(if (password || !pinyin) "" else input)
    }

    // Rime supplies phrases/sentences. Preserve local IDs, strong short matches
    // and learned/custom choices. A generated sentence has no persistent ID.
    internal fun mergeRime(code: String, words: List<String>): Boolean {
        if (!chinese || password || mode != Mode.PINYIN || raw != code || code.isEmpty() || words.isEmpty()) return false
        val local = choices
        val whole = local.filter { it.consumed == code.length }.associateBy { it.text }
        val merged = linkedMapOf<String, Candidate>()
        fun add(item: Candidate) { merged.putIfAbsent(item.text, item) }
        val first = local.firstOrNull()
        val prefix = first?.match == Match.PREFIX && code.length <= 5
        first?.takeIf { it.consumed == code.length &&
            (it.id < 0 || it.match == Match.FULL || it.match == Match.INITIALS ||
             (!privateMode && (dictionary?.personal?.bonus(it.id) ?: 0) > 0))
        }?.let(::add)
        if (code.length <= 2 || prefix)
            local.filter { it.consumed == code.length }.take(3).forEach(::add)
        fun fromRime(text: String) {
            add(whole[text] ?: Candidate(text, code.length, match = Match.SENTENCE))
        }
        // Keep speculative one-letter-per-character expansions behind real prefix hits.
        val (speculative, ranked) = words.partition {
            prefix && it.length >= code.length && it !in whole
        }
        ranked.take(3).forEach(::fromRime)
        local.take(8).forEach(::add)
        ranked.drop(3).forEach(::fromRime)
        speculative.forEach(::fromRime)
        local.forEach(::add)
        if (merged.values.toList() == local) return false
        choices = merged.values.toList()
        return true
    }

    fun clear() {
        resetEnglish()
        update("")
    }

    fun letter(key: String): String {
        if (chinese && !upper && !password) {
            if (raw.length < 48) update(raw + key)
            return ""
        }
        val direct = if (upper) key.uppercase() else key
        if (singleUpper) {
            upper = false
            singleUpper = false
        }
        if (editingEnglish) {
            if (raw.length >= 32) {
                val before = raw
                update(direct)
                return before
            }
            update(raw+direct)
            return ""
        }
        if (!chinese && allowEnglish && panel == Panel.LETTERS) {
            if (englishPrefix.length < 32) englishPrefix += direct else overflow++
            refreshEnglish()
        }
        return direct
    }

    fun select(choice: Candidate): String {
        if (choice !== literal && choices.none { it === choice }) return ""
        clear()
        return choice.text
    }

    fun backspace(): Boolean {
        if (raw.isEmpty()) {
            // English letters have already been committed. Update local hints
            // but still send the delete key to the target editor.
            if (overflow > 0) overflow--
            else if (englishPrefix.isNotEmpty()) englishPrefix = englishPrefix.dropLast(1)
            refreshEnglish()
            return false
        }
        update(raw.dropLast(1))
        return true
    }

    fun flush(literal: Boolean = false): String {
        val value = if (literal || editingEnglish) raw else choices.firstOrNull { it.consumed == raw.length }?.text ?: raw
        clear()
        return value
    }

    fun shift(once: Boolean = false): String {
        upper = once || !upper
        singleUpper = once
        return if (chinese) flush(literal = true) else ""
    }

    fun switchLanguage(): String {
        if (password) return ""
        chinese = !chinese
        upper = false
        singleUpper = false
        panel = Panel.LETTERS
        return flush(true)
    }

    fun switchPanel(next: Panel): String {
        if (singleUpper) {
            upper = false
            singleUpper = false
        }
        val previous = flush()
        panel = next
        return previous
    }
}
