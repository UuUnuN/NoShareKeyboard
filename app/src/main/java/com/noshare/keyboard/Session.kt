package com.noshare.keyboard

enum class Panel { LETTERS, NUMBERS, SYMBOLS }

class Session(private var dictionary: Dictionary? = null, private var englishWords: EnglishWords? = null) {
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
    }

    private fun update(input: String) {
        raw = input
        literal = input.takeIf { it.isNotEmpty() }?.let { Candidate(it, it.length, 0, Match.LITERAL) }
        choices = if (input.isEmpty()) emptyList() else dictionary?.lookup(input, privateMode).orEmpty()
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
        val value = if (literal) raw else choices.firstOrNull { it.consumed == raw.length }?.text ?: raw
        clear()
        return value
    }

    fun shift(): String {
        upper = !upper
        return if (chinese) flush(literal = true) else ""
    }

    fun switchLanguage(): String {
        if (password) return ""
        chinese = !chinese
        upper = false
        panel = Panel.LETTERS
        return flush(true)
    }

    fun switchPanel(next: Panel): String {
        panel = next
        return flush()
    }
}
