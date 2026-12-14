package com.noshare.keyboard

import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout

class NoShareIme : InputMethodService() {
    private val session = Session()
    private var container: FrameLayout? = null
    private var keyboard: KeyboardView? = null
    private val prefs by lazy { Preferences(this) }
    private var preferChinese = true
    private var priorDefault = false
    private var lastShift = 0L
    private var lastSpace = 0L
    private var composingSpace = false
    private fun finishSpace() {
        if (composingSpace) currentInputConnection?.finishComposingText()
        composingSpace = false
    }
    private fun selectMode(mode: Mode) {
        session.layout(mode,null)
        LocalLexicon.get(this).layout(mode) {
            session.layout(mode,it)
            keyboard?.refreshStrip()
        }
    }
    private fun modified(code: Int, meta: Int) {
        val time = android.os.SystemClock.uptimeMillis()
        for (event in listOf(KeyEvent.ACTION_DOWN,KeyEvent.ACTION_UP))
            currentInputConnection?.sendKeyEvent(KeyEvent(time,time,event,code,0,meta,
                android.view.KeyCharacterMap.VIRTUAL_KEYBOARD,0,KeyEvent.FLAG_SOFT_KEYBOARD))
    }
    private var action = EditorInfo.IME_ACTION_NONE
    private var rememberLanguage = false

    override fun onCreate() {
        super.onCreate()
        priorDefault = prefs.flag("english")
        preferChinese = !priorDefault
        session.onSpelling = { code ->
            val request = if (prefs.rime) code else ""
            if (request.isNotEmpty()) Wanxiang.warm(this)
            Wanxiang.submit(request) { words ->
                val view = keyboard
                if (view != null && view.acceptsResults && session.mergeRime(request, words))
                    view.refreshStrip()
            }
        }
        val lexicon = LocalLexicon.get(this)
        lexicon.ready {
            session.next=lexicon.next
            session.attach(it, lexicon.english)
            keyboard?.refreshStrip()
        }
    }

    override fun onEvaluateFullscreenMode() = false

    override fun onCreateInputView(): View = FrameLayout(this).apply {
        importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        if (android.os.Build.VERSION.SDK_INT >= 30) importantForContentCapture = View.IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS
        if (android.os.Build.VERSION.SDK_INT >= 35) {
            setOnApplyWindowInsetsListener { v, insets ->
                val edges = insets.getInsets(android.view.WindowInsets.Type.navigationBars() or
                    android.view.WindowInsets.Type.displayCutout())
                v.setPadding(edges.left, 0, edges.right, edges.bottom)
                insets
            }
        }
        container = this
    }

    override fun onStartInput(attribute: EditorInfo, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        val kind = attribute.inputType and InputType.TYPE_MASK_CLASS
        val variant = attribute.inputType and InputType.TYPE_MASK_VARIATION
        val password = when (kind) {
            InputType.TYPE_CLASS_TEXT -> variant in listOf(InputType.TYPE_TEXT_VARIATION_PASSWORD,
                InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)
            InputType.TYPE_CLASS_NUMBER -> variant == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            else -> false
        }
        val numbers = kind == InputType.TYPE_CLASS_NUMBER || kind == InputType.TYPE_CLASS_PHONE ||
            kind == InputType.TYPE_CLASS_DATETIME
        val ascii = attribute.imeOptions and EditorInfo.IME_FLAG_FORCE_ASCII != 0 ||
            (kind == InputType.TYPE_CLASS_TEXT && variant in listOf(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
                InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS, InputType.TYPE_TEXT_VARIATION_URI))
        composingSpace = false
        lastShift = 0
        rememberLanguage = !password && !numbers && !ascii
        session.assistEnglish = rememberLanguage && prefs.flag("spell")
        session.follow = prefs.flag("follow")
        session.fuzzy = prefs.flag("fuzzy")
        session.mix = prefs.flag("mix")
        session.emojiHints = prefs.flag("emojiHints",true)
        session.snippets = if (rememberLanguage) prefs.phrases else emptyList()
        if (!prefs.flag("remember",true) || priorDefault != prefs.flag("english")) {
            priorDefault=prefs.flag("english")
            preferChinese=!priorDefault
        }
        session.start(password, numbers, ascii || !preferChinese,
            attribute.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0,
            builtInDemo = attribute.packageName == packageName && attribute.privateImeOptions == "noshare.trial")
        selectMode(if (password) Mode.PINYIN else prefs.mode)
        if (kind == InputType.TYPE_CLASS_NUMBER) session.switchPanel(Panel.KEYPAD)
        if (rememberLanguage && !session.chinese && prefs.flag("capital")) session.shift(true)
        action = if (attribute.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0)
            EditorInfo.IME_ACTION_NONE else attribute.imeOptions and EditorInfo.IME_MASK_ACTION
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        container?.let { host ->
            val prefs = Preferences(this)
            if (session.mode == Mode.PINYIN && prefs.rime && !session.password && session.chinese) Wanxiang.warm(this)
            host.removeAllViews()
            host.setBackgroundColor(prefs.keyboardColors.board)
            host.requestApplyInsets()

            keyboard = KeyboardView(this, session, prefs, enterLabel(), ::handle, ::choose)
            host.addView(keyboard)
            window.window?.apply {
                @Suppress("DEPRECATION")
                navigationBarColor = prefs.keyboardColors.board
                @Suppress("DEPRECATION")
                decorView.systemUiVisibility = if (prefs.dark) 0 else View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            }
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        finishSpace()
        keyboard?.stopRepeat()
        session.clear()
        keyboard?.refreshStrip()
        super.onFinishInputView(finishingInput)
    }

    override fun onDestroy() {
        session.clear()
        session.onSpelling = null
        super.onDestroy()
    }

    override fun onFinishInput() {
        finishSpace()
        keyboard?.stopRepeat()
        session.clear()
        keyboard?.refreshStrip()
        super.onFinishInput()
    }

    private fun enterLabel() = when (action) {
        EditorInfo.IME_ACTION_DONE -> "完成"
        EditorInfo.IME_ACTION_GO -> "前往"
        EditorInfo.IME_ACTION_SEARCH -> "搜索"
        EditorInfo.IME_ACTION_SEND -> "发送"
        EditorInfo.IME_ACTION_NEXT -> "下一项"
        EditorInfo.IME_ACTION_PREVIOUS -> "上一项"
        else -> "↵"
    }

    private fun commit(text: String) {
        if (text.isNotEmpty()) currentInputConnection?.commitText(text, 1)
    }

    private fun choose(candidate: Candidate) {
        finishSpace()
        val append = session.editingEnglish && prefs.flag("autoSpace") && candidate !== session.literal
        val value = session.select(candidate)
        val text = if (append && value.isNotEmpty()) "$value " else value
        if (text.isNotEmpty() && currentInputConnection?.commitText(text, 1) == true) {
            session.learn(candidate)
            if (candidate.match != Match.LITERAL) session.afterSelection(value)
        }
        keyboard?.refreshStrip()
    }

    private fun handle(key: String) {
        val now = android.os.SystemClock.uptimeMillis()
        if (session.continuations.isNotEmpty()) {
            session.dismissSuggestions()
            if (key=="dismiss") { keyboard?.refreshStrip(); return }
        }
        if (key != "shift") lastShift = 0
        if (composingSpace && key == "space" && now-lastSpace < 320) {
            currentInputConnection?.commitText(if (session.chinese) "。" else ". ",1)
            composingSpace = false
            return
        }
        finishSpace()
        if (key.startsWith("hand:")) {
            val hand = key.last().digitToInt()
            prefs.save("hand",hand)
            prefs.save("width",if(hand==0) 100 else 80)
            keyboard?.updateWidth()
            keyboard?.rebuild()
            return
        }
        if (key.startsWith("mode:") && !session.password) {
            val mode = Mode.valueOf(key.substringAfter(':'))
            commit(session.flush())
            if (!session.chinese) session.switchLanguage()
            if (session.upper) session.shift()
            session.switchPanel(Panel.LETTERS)
            prefs.mode = mode
            preferChinese = true
            selectMode(mode)
            keyboard?.rebuild()
            return
        }
        if (key.startsWith("text:") && !session.password) {
            commit(session.flush()+key.removePrefix("text:"))
            keyboard?.refreshStrip()
            return
        }
        if (key.startsWith("code:") && session.chinese && !session.password) {
            commit(session.letter(key.removePrefix("code:")))
            keyboard?.refreshStrip()
            return
        }
        if (key.startsWith("edit:") && !session.password) {
            session.resetEnglish()
            val ctrl = KeyEvent.META_CTRL_ON
            val shift = KeyEvent.META_SHIFT_ON
            when (key.substringAfter(':')) {
                "全选" -> currentInputConnection?.performContextMenuAction(android.R.id.selectAll)
                "复制" -> currentInputConnection?.performContextMenuAction(android.R.id.copy)
                "剪切" -> currentInputConnection?.performContextMenuAction(android.R.id.cut)
                "粘贴" -> currentInputConnection?.performContextMenuAction(android.R.id.paste)
                "撤销" -> currentInputConnection?.performContextMenuAction(android.R.id.undo)
                "重做" -> currentInputConnection?.performContextMenuAction(android.R.id.redo)
                "左一词" -> modified(KeyEvent.KEYCODE_DPAD_LEFT,ctrl)
                "右一词" -> modified(KeyEvent.KEYCODE_DPAD_RIGHT,ctrl)
                "向左选" -> modified(KeyEvent.KEYCODE_DPAD_LEFT,shift)
                "向右选" -> modified(KeyEvent.KEYCODE_DPAD_RIGHT,shift)
                "删一词" -> modified(KeyEvent.KEYCODE_DEL,ctrl)
                "行首" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_MOVE_HOME)
                "行尾" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_MOVE_END)
            }
            return
        }
        if (key.startsWith("complete:")) {
            val suffix = session.completeEnglish(key.substringAfter(':'))
            if (suffix.isNotEmpty()) commit(suffix + if (prefs.flag("autoSpace")) " " else "")
            keyboard?.refreshStrip()
            return
        }
        val restoreLower = session.singleUpper && key.length == 1 && key[0] in 'a'..'z'
        if (key != "delete" && key != "shift" && key != "once" && (key.length != 1 || key[0] !in 'a'..'z'))
            session.resetEnglish()
        when (key) {
            "delete" -> if (!session.backspace()) sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
            "space" -> {
                if (session.editingEnglish && session.raw.isNotEmpty()) {
                    commit(session.flush()+" ")
                    keyboard?.refreshStrip()
                    return
                }
                if (session.raw.isEmpty() && rememberLanguage && prefs.flag("period")) {
                    lastSpace = now
                    composingSpace = currentInputConnection?.setComposingText(" ",1) == true
                    if (!composingSpace) commit(" ")
                    keyboard?.refreshStrip()
                    return
                }
                val best = session.choices.firstOrNull { it.consumed == session.raw.length }
                if (best != null) return choose(best)
                commit(if (session.raw.isEmpty()) " " else session.flush(true))
            }
            "enter" -> when {
                session.raw.isNotEmpty() -> commit(session.flush(literal = true))
                action in EditorInfo.IME_ACTION_GO..EditorInfo.IME_ACTION_PREVIOUS &&
                    currentInputConnection?.performEditorAction(action) == true -> Unit
                else -> sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
            }
            "shift" -> {
                if (!(session.upper && !session.singleUpper && lastShift != 0L && now-lastShift < 350))
                    commit(session.shift())
                lastShift = if (lastShift != 0L && now-lastShift < 350) 0 else now
            }
            "once" -> commit(session.shift(once = true))
            "clearPinyin" -> if (session.raw.isNotEmpty()) session.clear()
            "keypad" -> commit(session.switchPanel(Panel.KEYPAD))
            "punctuation" -> if (!session.password) commit(session.switchPanel(Panel.PUNCTUATION))
            in QuickSymbols.pairs -> {
                if (session.panel != Panel.PUNCTUATION || session.password) return
                if (currentInputConnection?.commitText(key, 1) == true) {
                    sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_LEFT)
                    session.switchPanel(Panel.LETTERS)
                    keyboard?.rebuild()
                }
                return
            }
            "lang" -> {
                commit(session.switchLanguage())
                if (rememberLanguage) preferChinese = session.chinese
            }
            "123" -> commit(session.switchPanel(Panel.NUMBERS))
            "ABC" -> commit(session.switchPanel(Panel.LETTERS))
            "#+=" -> commit(session.switchPanel(Panel.SYMBOLS))
            "picker" -> getSystemService(InputMethodManager::class.java).showInputMethodPicker()
            "hide" -> requestHideSelf(0)
            "left" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_LEFT)
            "right" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_RIGHT)
            "up" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_UP)
            "down" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_DOWN)
            "settings", "lexicon", "tools" -> {
                requestHideSelf(0)
                val target = when (key) {
                    "settings" -> SettingsActivity::class.java
                    "tools" -> ToolsActivity::class.java
                    else -> LexiconActivity::class.java
                }
                startActivity(Intent(this, target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            else -> if (prefs.flag("pair") && rememberLanguage && key in listOf("(","[","{","<","“","‘","「","\"")) {
                val right = mapOf("(" to ")","[" to "]","{" to "}","<" to ">","“" to "”","‘" to "’","「" to "」","\"" to "\"")
                if (currentInputConnection?.commitText(session.flush()+key+right.getValue(key),1)==true)
                    sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_LEFT)
            } else if (key.length == 1 && key[0] in 'a'..'z') commit(session.letter(key))
                else commit(session.flush() + key)
        }
        if (restoreLower || key in listOf("shift", "once", "lang", "123", "ABC", "#+=", "keypad", "punctuation")) keyboard?.rebuild()
        else keyboard?.refreshStrip()
    }
}
