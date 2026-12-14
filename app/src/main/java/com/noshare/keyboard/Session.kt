package com.noshare.keyboard

enum class Panel { LETTERS, NUMBERS, SYMBOLS }


class Session(private var dictionary: Dictionary? = null) {
    private var privateMode = false

    fun attach(index: Dictionary) {
        dictionary = index
        update(raw)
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
    var choices: List<Candidate> = emptyList()
        private set

    fun start(secure: Boolean, numeric: Boolean, english: Boolean, noLearning: Boolean = false) {
        privateMode = secure || noLearning
        clear()
        password = secure
        chinese = !(secure || numeric || english)
        panel = if (numeric) Panel.NUMBERS else Panel.LETTERS
        upper = false
    }

    private fun update(input: String) {
        raw = input
        choices = if (input.isEmpty()) emptyList() else dictionary?.lookup(input, privateMode).orEmpty()
    }

    fun clear() = update("")

    fun letter(key: String): String {
        if (chinese && !upper && !password) {
            if (raw.length < 48) update(raw + key)
            return ""
        }
        return if (upper) key.uppercase() else key
    }

    fun select(choice: Candidate): String {
        if (choice !in choices) return ""
        update(raw.drop(choice.consumed))
        return choice.text
    }

    fun backspace(): Boolean {
        if (raw.isEmpty()) return false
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
        return flush()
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
