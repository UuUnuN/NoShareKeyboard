package com.noshare.keyboard

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.util.TypedValue
import android.view.*
import android.widget.*

// Only created programmatically by the IME, never inflated from XML.
@android.annotation.SuppressLint("ViewConstructor")
class KeyboardView(
    context: Context, private val session: Session, private val prefs: Preferences,
    private val enter: String, private val send: (String) -> Unit,
    private val choose: (Candidate) -> Unit
) : LinearLayout(context) {
    private val p = Palette(prefs.dark)
    // This is an IME-owned InputConnection. Its editable lives only in this
    // keyboard. A remote editor must never receive unfinished Latin spelling.
    private val composition = android.view.inputmethod.BaseInputConnection(this, true)
    private val preview = label("", 17, p.accent).apply {
        gravity = Gravity.START or Gravity.CENTER_VERTICAL
        setPadding(context.dp(12), 0, context.dp(8), 0)
        ellipsize = android.text.TextUtils.TruncateAt.START
        typeface = Typeface.DEFAULT_BOLD
        background = context.pressable(p.soft, 9)
        visibility = GONE
    }
    private val strip = FrameLayout(context)
    private val expandedList = ListView(context).apply {
        visibility = GONE
        divider = null
        isSaveEnabled = false
        isVerticalScrollBarEnabled = true
    }
    private val keys = LinearLayout(context).apply { orientation = VERTICAL }
    private val screen = resources.configuration
    private val compact = screen.screenHeightDp < 500
    private val unitHeight = ((if (compact) 42 else 57) * prefs.height / 100)
        .coerceAtMost((screen.screenHeightDp * 0.18).toInt().coerceAtLeast(32))
    private val stripHeight = if (compact) 38 else 48
    private var repeating = false
    private val repeatDelete = object : Runnable {
        override fun run() {
            if (!repeating || !isShown) return
            send("delete")
            postDelayed(this, 65)
        }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_UP ||
            event.actionMasked == MotionEvent.ACTION_POINTER_UP ||
            event.actionMasked == MotionEvent.ACTION_CANCEL) stopRepeat()
        return super.dispatchTouchEvent(event)
    }

    fun stopRepeat() {
        repeating = false
        removeCallbacks(repeatDelete)
    }

    override fun onDetachedFromWindow() {
        stopRepeat()
        super.onDetachedFromWindow()
    }

    init {
        orientation = VERTICAL
        layoutDirection = LAYOUT_DIRECTION_LTR
        setBackgroundColor(p.board)
        setPadding(context.dp(3), 0, context.dp(3), context.dp(5))
        addView(preview, -1, context.dp(if (compact) 28 else 34))
        addView(strip, -1, context.dp(stripHeight))
        addView(expandedList, -1, context.dp(4 * unitHeight))
        addView(keys, -1, -2)
        rebuild()
    }

    private fun View.bind(action: () -> Unit) {
        isSoundEffectsEnabled = prefs.sound
        isHapticFeedbackEnabled = prefs.vibration
        setOnClickListener {
            if (prefs.vibration) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            action()
        }
    }

    private fun label(value: String, size: Int, color: Int) = TextView(context).apply {
        text = value
        gravity = Gravity.CENTER
        setTextColor(color)
        setTextSize(TypedValue.COMPLEX_UNIT_DIP, size.toFloat())
        setSingleLine()
        includeFontPadding = false
        isSaveEnabled = false
    }

    private fun icon(res: Int, description: String, color: Int) = ImageView(context).apply {
        setImageResource(res)
        setColorFilter(color)
        contentDescription = description
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        setPadding(0, context.dp(4), 0, context.dp(4))
    }

    private fun LinearLayout.key(id: String, weight: Float = 1f, special: Boolean = false) {
        val dp = context::dp
        val highlight = id == "enter" || id == "shift" && session.upper
        val bg = when {
            highlight -> p.accent
            special -> p.special
            else -> p.key
        }
        val fg = if (highlight) p.onAccent else p.ink
        val small = screen.screenWidthDp < 360
        val view: View = when (id) {
            "delete" -> icon(R.drawable.ic_delete, "退格", fg)
            "shift" -> icon(R.drawable.ic_shift, if (session.upper) "切换小写" else "切换大写", fg)
            "enter" -> if (enter == "↵") icon(R.drawable.ic_enter, "回车", fg)
                else label(enter, if (small) 13 else 15, fg)
            "space" -> label("空格", 15, p.muted)
            "lang" -> label(if (session.chinese) "中" else "英", 17, p.accent)
            else -> label(if (session.upper && !special) id.uppercase() else id,
                if (special) (if (small) 13 else 15) else (if (compact || small) 19 else 22), fg)
        }
        view.background = context.pressable(bg, 8)
        view.elevation = dp(1).toFloat()
        view.bind { send(id) }
        if (id == "delete") {
            view.setOnLongClickListener {
                repeating = true
                post(repeatDelete)
                true
            }
        }
        if (id == "space") view.setOnLongClickListener { send("picker"); true }
        val gap = dp(if (small) 2 else 3)
        val vertical = dp(if (compact) 2 else 4)
        addView(view, LayoutParams(0, -1, weight).apply { setMargins(gap, vertical, gap, vertical) })
    }

    private fun row(build: LinearLayout.() -> Unit) {
        keys.addView(LinearLayout(context).apply(build), -1, context.dp(unitHeight))
    }

    fun rebuild() {
        stopRepeat()
        keys.removeAllViews()
        val letters = session.panel == Panel.LETTERS
        val cn = session.chinese && !session.upper
        when (session.panel) {
            Panel.LETTERS -> {
                row { "qwertyuiop".forEach { key(it.toString()) } }
                row {
                    addView(Space(context), LayoutParams(0, 1, .5f))
                    "asdfghjkl".forEach { key(it.toString()) }
                    addView(Space(context), LayoutParams(0, 1, .5f))
                }
                row {
                    key("shift", 1.5f, true)
                    "zxcvbnm".forEach { key(it.toString()) }
                    key("delete", 1.5f, true)
                }
            }
            Panel.NUMBERS -> {
                row { "1234567890".forEach { key(it.toString()) } }
                row { "-/:;()￥&@\"".forEach { key(it.toString()) } }
                row {
                    key("#+=", 1.5f, true)
                    ".,?!'_%".forEach { key(it.toString()) }
                    key("delete", 1.5f, true)
                }
            }
            Panel.SYMBOLS -> {
                row { "[]{}#%^*+=".forEach { key(it.toString()) } }
                row { "\\|~<>$€£·`".forEach { key(it.toString()) } }
                row {
                    key("123", 1.5f, true)
                    "、：「」…！？".forEach { key(it.toString()) }
                    key("delete", 1.5f, true)
                }
            }
        }
        row {
            key(if (letters) "123" else "ABC", 1.5f, true)
            if (!session.password) key("lang", 1.2f, true)
            key(if (cn) "，" else ",")
            key("space", if (session.password) 5.5f else 4.3f)
            key(if (cn) "。" else ".")
            key("enter", 2f, true)
        }
        refreshStrip()
    }

    private fun hideExpanded() {
        expandedList.visibility = GONE
        expandedList.adapter = null
        keys.visibility = VISIBLE
    }

    private fun candidate(item: Candidate, first: Boolean) =
        label(item.text, if (compact) 18 else 20, if (first) p.accent else p.ink).apply {
            if (first) typeface = Typeface.DEFAULT_BOLD
            minimumWidth = context.dp(48)
            val pad = context.dp(11)
            setPadding(pad, 0, pad, 0)
            background = context.pressable(Color.TRANSPARENT, 10)
            bind { choose(item) }
        }

    // A virtualized list of variable-width rows. Long phrases don't get forced
    // into a single-character grid cell, and offscreen rows have no live views.
    private fun expand(items: List<Candidate>) {
        val space = width.coerceAtLeast(context.dp(120)) - context.dp(12)
        val measure = label("", if (compact) 18 else 20, p.ink).paint
        val rows = mutableListOf<MutableList<Candidate>>()
        var used = 0
        for (item in items) {
            val cell = maxOf(context.dp(48), measure.measureText(item.text).toInt() + context.dp(24))
            if (rows.isEmpty() || used + cell > space) {
                rows.add(mutableListOf())
                used = 0
            }
            rows.last().add(item)
            used += cell
        }
        expandedList.adapter = object : BaseAdapter() {
            override fun getCount() = rows.size
            override fun getItem(index: Int) = rows[index]
            override fun getItemId(index: Int) = index.toLong()
            override fun getView(index: Int, recycled: View?, parent: ViewGroup): View {
                val line = recycled as? LinearLayout ?: LinearLayout(context)
                line.removeAllViews()
                for (item in rows[index]) {
                    val cell = candidate(item, item === items.first())
                    cell.setSingleLine(false)
                    cell.maxWidth = space
                    cell.minHeight = context.dp(stripHeight)
                    line.addView(cell, -2, -2)
                }
                return line
            }
        }
        keys.visibility = GONE
        expandedList.visibility = VISIBLE
    }

    private fun setPreview(literal: Candidate?) {
        val value = literal?.text.orEmpty()
        if (value != preview.text.toString()) {
            composition.setComposingText(value, 1)
            if (value.isEmpty()) composition.finishComposingText()
            preview.text = composition.editable?.toString().orEmpty()
        }
        preview.visibility = if (literal == null) GONE else VISIBLE
        if (literal == null) preview.setOnClickListener(null)
        else preview.bind { choose(literal) }
    }

    private var idleLabel: String? = null
    fun refreshStrip() {
        val mode = when {
            session.password -> "密码输入"
            session.panel == Panel.NUMBERS -> "数字与标点"
            session.panel == Panel.SYMBOLS -> "符号"
            session.upper -> "英文大写"
            session.chinese -> "中文拼音"
            else -> "English"
        }
        if (session.raw.isEmpty() && session.suggestions.isEmpty() && idleLabel == mode) return
        hideExpanded()
        setPreview(session.literal)
        strip.removeAllViews()
        val bar = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        if (session.raw.isEmpty() && session.suggestions.isEmpty()) {
            idleLabel = mode
            bar.addView(icon(R.drawable.ic_globe, "切换输入法", p.muted).apply {
                background = context.pressable(Color.TRANSPARENT, 16)
                bind { send("picker") }
            }, context.dp(48), -1)
            bar.addView(label(mode, 14, p.muted), LayoutParams(0, -1, 1f))
            bar.addView(icon(R.drawable.ic_settings, "键盘设置", p.muted).apply {
                background = context.pressable(Color.TRANSPARENT, 16)
                bind { send("settings") }
            }, context.dp(48), -1)
            strip.addView(bar, -1, -1)
            return
        }
        idleLabel = null
        val scroller = HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false }
        scroller.addView(bar, -2, -1)
        val controls = LinearLayout(context)
        controls.addView(scroller, LayoutParams(0, -1, 1f))
        strip.addView(controls, -1, -1)
        if (session.suggestions.isNotEmpty()) {
            session.suggestions.forEach { word ->
                bar.addView(label(word, 17, p.ink).apply {
                    setPadding(context.dp(14), 0, context.dp(14), 0)
                    background = context.pressable(Color.TRANSPARENT, 10)
                    bind { send("complete:$word") }
                }, -2, -1)
            }
            return
        }
        val choices = session.choices
        if (choices.isEmpty()) {
            bar.addView(label("点击上方拼音输入原文", 13, p.muted).apply {
                setPadding(context.dp(12), 0, 0, 0)
            }, -2, -1)
            return
        }
        var shown = 0
        fun more() {
            val end = minOf(choices.size, shown + 12)
            while (shown < end) {
                val item = choices[shown++]
                bar.addView(candidate(item, shown == 1), -2, -1)
            }
        }
        more()
        scroller.setOnScrollChangeListener { _, x, _, _, _ ->
            if (x + scroller.width + context.dp(160) >= bar.width) more()
        }
        if (choices.size > 1) {
            val heading = label("全部候选 · ${choices.size}", 14, p.muted).apply {
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                setPadding(context.dp(12), 0, 0, 0)
                visibility = GONE
            }
            controls.addView(heading, LayoutParams(0, -1, 1f))
            val toggle = icon(R.drawable.ic_right, "展开候选词", p.accent).apply {
                rotation = 90f
                background = context.pressable(p.soft, 12)
                bind {
                    if (expandedList.visibility == VISIBLE) {
                        hideExpanded()
                        heading.visibility = GONE
                        scroller.visibility = VISIBLE
                        rotation = 90f
                        contentDescription = "展开候选词"
                    } else {
                        expand(choices)
                        scroller.visibility = GONE
                        heading.visibility = VISIBLE
                        rotation = -90f
                        contentDescription = "收起候选词"
                    }
                }
            }
            controls.addView(toggle, LayoutParams(context.dp(38), context.dp(34)).apply {
                gravity = Gravity.CENTER_VERTICAL
                marginEnd = context.dp(5)
            })
        }
    }
}
