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
    private var preferChinese = true
    private var action = EditorInfo.IME_ACTION_NONE
    private var rememberLanguage = false

    override fun onCreate() {
        super.onCreate()
        val lexicon = LocalLexicon.get(this)
        lexicon.ready {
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
        rememberLanguage = !password && !numbers && !ascii
        session.start(password, numbers, ascii || !preferChinese,
            attribute.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0,
            builtInDemo = attribute.packageName == packageName && attribute.privateImeOptions == "noshare.trial")
        action = if (attribute.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0)
            EditorInfo.IME_ACTION_NONE else attribute.imeOptions and EditorInfo.IME_MASK_ACTION
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        container?.let { host ->
            val prefs = Preferences(this)
            host.removeAllViews()
            host.setBackgroundColor(Palette(prefs.dark).board)
            host.requestApplyInsets()

            keyboard = KeyboardView(this, session, prefs, enterLabel(), ::handle, ::choose)
            host.addView(keyboard)
            window.window?.apply {
                @Suppress("DEPRECATION")
                navigationBarColor = Palette(prefs.dark).board
                @Suppress("DEPRECATION")
                decorView.systemUiVisibility = if (prefs.dark) 0 else View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            }
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        keyboard?.stopRepeat()
        session.clear()
        keyboard?.refreshStrip()
        super.onFinishInputView(finishingInput)
    }

    override fun onFinishInput() {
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
        val text = session.select(candidate)
        if (text.isNotEmpty() && currentInputConnection?.commitText(text, 1) == true)
            session.learn(candidate)
        keyboard?.refreshStrip()
    }

    private fun handle(key: String) {
        if (key.startsWith("complete:")) {
            commit(session.completeEnglish(key.substringAfter(':')))
            keyboard?.refreshStrip()
            return
        }
        if (key != "delete" && key != "shift" && (key.length != 1 || key[0] !in 'a'..'z'))
            session.resetEnglish()
        when (key) {
            "delete" -> if (!session.backspace()) sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
            "space" -> {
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
            "shift" -> commit(session.shift())
            "lang" -> {
                commit(session.switchLanguage())
                if (rememberLanguage) preferChinese = session.chinese
            }
            "123" -> commit(session.switchPanel(Panel.NUMBERS))
            "ABC" -> commit(session.switchPanel(Panel.LETTERS))
            "#+=" -> commit(session.switchPanel(Panel.SYMBOLS))
            "picker" -> getSystemService(InputMethodManager::class.java).showInputMethodPicker()
            "settings" -> {
                requestHideSelf(0)
                startActivity(Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            else -> if (key.length == 1 && key[0] in 'a'..'z') commit(session.letter(key))
                else commit(session.flush() + key)
        }
        if (key in listOf("shift", "lang", "123", "ABC", "#+=")) keyboard?.rebuild()
        else keyboard?.refreshStrip()
    }
}
