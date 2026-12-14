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
    private val p = prefs.keyboardColors
    private val keyTypeface=when (prefs.number("font",0)) {1->Typeface.SERIF;2->Typeface.MONOSPACE;else->Typeface.DEFAULT}
    private val alphaKey=prefs.number("opacity",100)*255/100
    // This is an IME-owned InputConnection. Its editable lives only in this
    // keyboard. A remote editor must never receive unfinished Latin spelling.
    private val composition = android.view.inputmethod.BaseInputConnection(this, true)
    private val compact = resources.configuration.screenHeightDp < 500
    private val preview = label("", if (compact) 12 else 14, p.accent).apply {
        gravity = Gravity.START or Gravity.CENTER_VERTICAL
        setPadding(context.dp(12), 0, context.dp(8), 0)
        ellipsize = android.text.TextUtils.TruncateAt.START
        typeface = Typeface.DEFAULT_BOLD
        background = context.pressable(Color.TRANSPARENT, 6)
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
    private val unitHeight = ((if (compact) 42 else 57) * prefs.height / 100)
        .coerceAtMost((screen.screenHeightDp * 0.18).toInt().coerceAtLeast(32))
    private val digitsRow = prefs.flag("digits") && !compact
    private val bodyHeight = context.dp(unitHeight)*4 + if (digitsRow) context.dp(38) else 0
    private val gapDp = prefs.number("gap",2)
    private val radius = prefs.number("radius",8)
    private val stripHeight = if (compact) 38 else 48
    private var repeating = false
    private val repeatDelete = object : Runnable {
        override fun run() {
            if (!repeating || !isShown) return
            send("delete")
            postDelayed(this, 65)
        }
    }

    private var stripTouched = false
    internal val acceptsResults get() = !stripTouched && expandedList.visibility != VISIBLE

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN && event.y < strip.bottom)
            stripTouched = true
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

    private val hints = "qwertyuiopasdfghjklzxcvbnm".zip("1234567890~!@#%“”*?()-_:;、").toMap()

    init {
        orientation = VERTICAL
        layoutDirection = LAYOUT_DIRECTION_LTR
        setBackgroundColor(p.board)
        updateWidth()
        addView(strip, -1, context.dp(stripHeight))
        addView(expandedList, -1, bodyHeight)
        addView(keys, -1, -2)
        rebuild()
    }

    fun updateWidth() {
        val side = context.dp(3)
        val width = minOf(screen.screenWidthDp, 760) * prefs.number("width",100) / 100
        val extra = context.dp((screen.screenWidthDp-width.coerceAtLeast(300)).coerceAtLeast(0))
        val left = when(prefs.number("hand",0)) { 1 -> 0; 2 -> extra; else -> extra/2 }
        setPadding(side+left, 0, side+extra-left, context.dp(5))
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

    private fun letterCap(id: String, hint: String): View {
        val title = if (session.chinese || session.upper) id.uppercase() else id
        val available = unitHeight - if (compact) 4 else 8
        val tight = available < 42
        return FrameLayout(context).apply {
            contentDescription = "$title，长按$hint"
            addView(label(title, if (available < 32) 16 else if (tight) 18 else 22, p.legend).apply {
                importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
                typeface=keyTypeface
                setPadding(0, context.dp(if (available < 30) 0 else if (tight) 8 else 6), 0, 0)
            }, -1, -1)
            if (available >= 30 && !prefs.flag("compactHints")) addView(label(hint, if (tight) 9 else 11, p.hint).apply {
                importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
            }, FrameLayout.LayoutParams(-1, context.dp(if (tight) 11 else 15), Gravity.TOP))
            setOnLongClickListener { send(hint); true }
        }
    }

    private fun languageCap(small: Boolean) = LinearLayout(context).apply {
        gravity = Gravity.CENTER
        val cn = session.chinese
        contentDescription = if (cn) "中文，切换英文" else "英文，切换中文"
        addView(label(if (cn) "中" else "英", if (small) 14 else 16, p.legend))
        addView(label(if (cn) "/英" else "/中", if (small) 9 else 10, p.hint))
    }

    private fun LinearLayout.key(id: String, weight: Float = 1f, special: Boolean = false) {
        val dp = context::dp
        val highlight = id == "shift" && session.upper
        val bg = when {
            highlight -> p.accent
            special -> p.special
            else -> p.key
        }
        val fg = if (highlight) p.onAccent else p.legend
        val hint = id.singleOrNull()?.let { hints[it] }
        val small = screen.screenWidthDp < 360
        val view: View = when (id) {
            "code:2","code:3","code:4","code:5","code:6","code:7","code:8","code:9" -> {
                val digit = id.last()
                label("$digit  " + listOf("ABC","DEF","GHI","JKL","MNO","PQRS","TUV","WXYZ")[digit-'2'], if (small) 14 else 16,fg)
            }
            "code:h","code:s","code:p","code:n","code:z" ->
                label(listOf("一 横","丨 竖","丿 撇","丶 捺","乙 折")["hspnz".indexOf(id.last())],16,fg)
            "delete" -> icon(R.drawable.ic_delete, "退格", fg)
            "shift" -> if (session.singleUpper) label("⇧¹", 18, fg).apply {
                contentDescription = "仅下一个字母大写"
            } else icon(R.drawable.ic_shift, if (session.upper) "切换小写" else "切换大写，长按仅大写一次", fg)
            "enter" -> if (enter == "↵") icon(R.drawable.ic_enter, "回车", fg)
                else label(enter, if (enter.length > 2) 12 else if (small) 13 else 15, fg)
            "space" -> icon(R.drawable.ic_space, "空格，左右滑动移动光标", fg)
            "lang" -> languageCap(small)
            "#+=" -> label("符", 17, fg)
            "123", "ABC" -> label(if (id == "123" && session.panel == Panel.KEYPAD) "符号" else id,
                if (small) 14 else 16, fg)
            "……", "——" -> label(id, if (screen.screenWidthDp < 360) 13 else 16, fg)
            else -> if (hint != null) letterCap(id, hint.toString()) else label(id, if (compact || small) 18 else 20, fg)
        }
        view.background = context.pressable((bg and 0x00ffffff) or (alphaKey shl 24), radius)
        view.elevation = dp(1).toFloat()
        view.bind { send(id) }
        if (hint!=null && prefs.flag("swipeSymbols")) bindSwipeSymbol(view,hint)
        if (id == "delete") {
            if (!session.password && prefs.flag("swipeDelete")) bindSwipeDelete(view)
            view.setOnLongClickListener {
                repeating = true
                post(repeatDelete)
                true
            }
        }
        when (id) {
            "space" -> bindSpaceGesture(view as ImageView)
            "shift" -> view.setOnLongClickListener { send("once"); true }
            "123" -> if (session.panel != Panel.KEYPAD) {
                view.contentDescription = "数字，长按打开大号数字键盘"
                view.setOnLongClickListener { send("keypad"); true }
            }
            "，", "。", ",", "." -> if (!session.password && session.panel != Panel.PUNCTUATION) {
                view.contentDescription = "$id，长按打开常用标点"
                view.setOnLongClickListener { send("punctuation"); true }
            }
        }
        if (id=="enter" && !session.password) view.setOnLongClickListener {
            if (session.raw.isEmpty()) quickPanel() else send("enter")
            true
        }
        if (id.startsWith("code:") && id.last().isDigit()) view.setOnLongClickListener {
            send(id.last().toString())
            true
        }
        val gap = dp(if (small || prefs.number("width",100)<90) minOf(gapDp,2) else gapDp)
        val vertical = dp(if (compact) 2 else 4)
        addView(view, LayoutParams(0, -1, weight).apply { setMargins(gap, vertical, gap, vertical) })
    }

    @android.annotation.SuppressLint("ClickableViewAccessibility")
    private fun bindSwipeSymbol(key:View,hint:Char) {
        var origin=0f
        var used=false
        var downTime=0L
        key.setOnTouchListener { view,event ->
            when(event.actionMasked) {
                MotionEvent.ACTION_DOWN -> { origin=event.y;used=false;downTime=event.eventTime }
                MotionEvent.ACTION_MOVE -> if(!used && event.eventTime-downTime<ViewConfiguration.getLongPressTimeout() &&
                    event.y-origin>context.dp(22)) {
                    used=true
                    view.cancelLongPress()
                    view.isPressed=false
                    send(hint.toString())
                }
            }
            used
        }
    }

    @android.annotation.SuppressLint("ClickableViewAccessibility")
    private fun bindSwipeDelete(key: View) {
        var start=0f
        var swiped=false
        key.setOnTouchListener { view,event ->
            when(event.actionMasked) {
                MotionEvent.ACTION_DOWN -> { start=event.x; swiped=false }
                MotionEvent.ACTION_MOVE -> if(!repeating && !swiped && start-event.x>=context.dp(32)) {
                    view.cancelLongPress()
                    view.isPressed=false
                    swiped=true
                    send(if(session.raw.isEmpty()) "edit:删一词" else "clearPinyin")
                }
                MotionEvent.ACTION_CANCEL -> swiped=false
            }
            swiped
        }
    }

    // Standard ImageView click listener remains accessible. A tap calls performClick below.
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    private fun bindSpaceGesture(space: ImageView) {
        val step = prefs.number("step",9)
        val threshold = maxOf(context.dp(step+3), ViewConfiguration.get(context).scaledTouchSlop)
        var x0=0f
        var y0=0f
        var vertical=false
        var horizontal=false
        val gesture = SpaceGesture(threshold.toFloat(), context.dp(step).toFloat())
        fun reset() {
            gesture.cancel()
            space.isPressed = false
            space.setImageResource(R.drawable.ic_space)
        }
        fun track(x: Float, y: Float) {
            if (!horizontal && !vertical && kotlin.math.abs(y-y0)>threshold*1.6f &&
                kotlin.math.abs(y-y0)>kotlin.math.abs(x-x0)*1.6f && prefs.flag("vertical")) {
                vertical=true
                gesture.cancel()
            }
            if (vertical) {
                val delta=(y-y0)/context.dp(20)
                if (kotlin.math.abs(delta)>=1) {
                    val count=delta.toInt()
                    repeat(kotlin.math.abs(count)) { send(if (count<0) "up" else "down") }
                    y0+=count*context.dp(20)
                    space.setImageResource(R.drawable.ic_cursor)
                }
                return
            }
            val steps = gesture.move(x, y)
            if (steps == 0) return
            horizontal=true
            space.setImageResource(R.drawable.ic_cursor)
            val key = if (steps < 0) "left" else "right"
            repeat(kotlin.math.abs(steps)) { send(key) }
        }
        space.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    vertical=false
                    horizontal=false
                    x0=event.x
                    y0=event.y
                    gesture.start(event.x, event.y)
                    space.drawableHotspotChanged(event.x, event.y)
                    space.isPressed = true
                }
                MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> {
                    for (i in 0 until event.historySize) {
                        track(event.getHistoricalX(i), event.getHistoricalY(i))
                    }
                    track(event.x, event.y)
                    if (event.actionMasked == MotionEvent.ACTION_UP) {
                        val tap = gesture.finish()
                        reset()
                        if (tap) space.performClick()
                    }
                }
                MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> reset()
            }
            true
        }
    }

    private fun row(build: LinearLayout.() -> Unit) {
        val line=LinearLayout(context).apply(build)
        if (prefs.flag("rightDigits") && screen.screenWidthDp * prefs.number("width",100)/100 >= 580 &&
            session.panel==Panel.LETTERS && (!session.chinese || session.mode !in listOf(Mode.STROKE,Mode.T9))) {
            line.addView(Space(context),context.dp(8),1)
            val index=keys.childCount - if(digitsRow) 1 else 0
            listOf("123","456","789","-0.")[index].forEach { line.key(it.toString(),special=true) }
        }
        keys.addView(line,-1,context.dp(unitHeight))
    }

    fun rebuild() {
        stopRepeat()
        keys.removeAllViews()
        hideExpanded()
        idleLabel = null
        if (digitsRow) keys.addView(LinearLayout(context).apply {
            "1234567890".forEach { key(it.toString()) }
        }, -1, context.dp(38))
        val cn = session.chinese && !session.upper
        if (cn && session.panel == Panel.LETTERS && session.mode in listOf(Mode.T9,Mode.STROKE)) {
            if (session.mode == Mode.T9) {
                row { key("，"); key("code:2"); key("code:3"); key("delete",special=true) }
                row { key("code:4"); key("code:5"); key("code:6"); key("。") }
                row { key("code:7"); key("code:8"); key("code:9"); key("123",special=true) }
            } else {
                row { key("code:h"); key("code:s"); key("code:p"); key("delete",special=true) }
                row { key("code:n"); key("code:z"); key("，"); key("。") }
                row { key("？"); key("！"); key("、"); key("123",special=true) }
            }
            row { key("#+=",special=true); key("space",2f); key("lang",special=true); key("enter",special=true) }
            refreshStrip()
            return
        }
        when (session.panel) {
            Panel.KEYPAD -> {
                row { key("1"); key("2"); key("3"); key("delete", special = true) }
                row { key("4"); key("5"); key("6"); key("-", special = true) }
                row { key("7"); key("8"); key("9"); key("123", special = true) }
                row { key("ABC", special = true); key("0"); key("."); key("enter", special = true) }
                refreshStrip()
                return
            }
            Panel.PUNCTUATION -> {
                row { QuickSymbols.marks.take(8).forEach { key(it) } }
                row { QuickSymbols.pairs.take(6).forEach { key(it) } }
                row {
                    QuickSymbols.pairs.drop(6).forEach { key(it) }
                    key("delete", 1.3f, true)
                }
                row {
                    key("ABC", 1.5f, true)
                    QuickSymbols.marks.drop(8).forEach { key(it) }
                    key("space", 2f)
                    key("enter", 1.5f, true)
                }
                refreshStrip()
                return
            }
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
                    key("+", 1.5f)
                    ".,?!'_%".forEach { key(it.toString()) }
                    key("delete", 1.5f, true)
                }
            }
            Panel.SYMBOLS -> {
                row { "[]{}#%^*+=".forEach { key(it.toString()) } }
                row { "\\|~<>$€£·`".forEach { key(it.toString()) } }
                row {
                    key("…", 1.5f)
                    "、：「」…！？".forEach { key(it.toString()) }
                    key("delete", 1.5f, true)
                }
            }
        }
        row {
            key(if (session.panel == Panel.SYMBOLS) "ABC" else "#+=", 1.5f, true)
            key(if (session.panel == Panel.NUMBERS) "ABC" else "123", 1.15f, true)
            key(if (cn) "，" else ",")
            key("space", if (session.password) 3.85f else 2.7f)
            key(if (cn) "。" else ".")
            if (!session.password) key("lang", 1.15f, true)
            key("enter", 1.5f, true)
        }
        refreshStrip()
    }

    private fun hideExpanded() {
        expandedList.visibility = GONE
        expandedList.adapter = null
        keys.visibility = VISIBLE
    }

    private fun candidate(item: Candidate, first: Boolean) =
        label(item.text, if (item.match == Match.ENGLISH) 17 else if (compact) 18 else 20, if (first) p.accent else p.ink).apply {
            if (first) typeface = Typeface.DEFAULT_BOLD
            minimumWidth = context.dp(48)
            val pad = context.dp(11)
            setPadding(pad, 0, pad, 0)
            background = context.pressable(Color.TRANSPARENT, 10)
            if (item.match != Match.ENGLISH && !session.password) setOnLongClickListener {
                val readings = LocalLexicon.get(context)
                readings.pronounce(item.text) { value ->
                    if (isAttachedToWindow && value.isNotEmpty())
                        Toast.makeText(context,value,Toast.LENGTH_SHORT).show()
                }
                true
            }
            bind {
                if (item.match == Match.ENGLISH) send("complete:" + item.text) else choose(item)
            }
        }

    // A virtualized list of variable-width rows. Long phrases don't get forced
    // into a single-character grid cell, and offscreen rows have no live views.
    private fun expand(items: List<Candidate>) {
        val space = (width-paddingLeft-paddingRight).coerceAtLeast(context.dp(120)) - context.dp(12)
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
        val original = literal?.text.orEmpty()
        val value = if (session.mode==Mode.STROKE && session.chinese) original.map {
            "一丨丿丶乙".getOrNull("hspnz".indexOf(it)) ?: it
        }.joinToString("") else original
        if (value != preview.text.toString()) {
            composition.setComposingText(value, 1)
            if (value.isEmpty()) composition.finishComposingText()
            preview.text = composition.editable?.toString().orEmpty()
        }
        preview.visibility = if (literal == null) GONE else VISIBLE
        if (literal == null) preview.setOnClickListener(null)
        else preview.bind { choose(literal) }
    }

    private fun LinearLayout.tool(res: Int, title: String, action: () -> Unit) {
        addView(icon(res, title, p.tool).apply {
            background = context.pressable(Color.TRANSPARENT, 14)
            bind(action)
        }, LayoutParams(0, -1, 1f))
    }

    private fun showTools(bar: LinearLayout, revealed:Boolean=false) {
        bar.removeAllViews()
        if (!revealed && prefs.flag("hideTools") && !session.password) {
            bar.addView(label(if (session.chinese) session.mode.title else "English",14,p.muted).apply {
                contentDescription="显示工具栏"
                bind { showTools(bar,true) }
            },-1,-1)
            return
        }
        bar.tool(R.drawable.ic_menu, "键盘设置") { send("settings") }
        if (session.password) bar.tool(R.drawable.ic_globe, "切换输入法") { send("picker") }
        else {
            bar.tool(R.drawable.ic_board, "输入布局与快捷工具") { quickPanel() }
            bar.getChildAt(bar.childCount-1).setOnLongClickListener { send("picker"); true }
        }
        if (!session.password) bar.tool(R.drawable.ic_smile, "Emoji 表情") { showEmoji(bar) }
        bar.tool(R.drawable.ic_cursor, "光标与编辑") {
            if (session.password) showShortcuts(bar, listOf("←", "↑", "↓", "→"), listOf("left", "up", "down", "right"))
            else quickPanel(1)
        }
        if (!session.password) bar.tool(R.drawable.ic_book, "快捷短语与词库") { quickPanel(2) }
        bar.tool(R.drawable.ic_hide, "收起键盘") { send("hide") }
    }

    private fun quickPanel(page: Int = 0) {
        val bar = LinearLayout(context)
        strip.removeAllViews()
        strip.addView(bar,-1,-1)
        val now = java.time.LocalDateTime.now()
        fun stamp(format: String) = now.format(java.time.format.DateTimeFormatter.ofPattern(format))
        val phrases = prefs.phrases.map { it.substringAfter('=') } + listOf(
            "收到，谢谢！","好的，没问题。","稍等一下","我马上到","稍后回复你","辛苦了！","谢谢你的帮助","明天见")
        val editor = listOf("←","↑","↓","→","左一词","右一词","行首","行尾","向左选","向右选","全选","删一词","复制","剪切","粘贴","撤销","重做")
        val symbols = listOf("数学" to "± × ÷ ≈ ≠ ≤ ≥ √ ∞ ∑ ∫ ∆ ∏ ∈ ∉ ∩ ∪ ∅ ∠ ⊥ ∥ ≡ ∝ ² ³ ½ ⅓ ¼ ⅔ ¾ ‰ π",
            "单位" to "℃ ℉ ° ㎜ ㎝ ㎞ ㎡ ㎥ ㎏ ㎎ ㎖ ㏄ mL kg km cm mm kWh Hz MHz GB MB m/s km/h",
            "货币" to "¥ ￥ $ € £ ₩ ₽ ₹ ₫ ฿ ₱ ₴ ₺ ¢ HK$ US$ 元 角 分 万 亿",
            "希腊" to "α β γ δ ε ζ η θ ι κ λ μ ν ξ ο π ρ σ τ υ φ χ ψ ω Α Β Γ Δ Ε Ζ Η Θ Ι Κ Λ Μ Ν Ξ Ο Π Ρ Σ Τ Υ Φ Χ Ψ Ω",
            "箭头" to "← ↑ → ↓ ↔ ↕ ↖ ↗ ↘ ↙ ⇐ ⇒ ⇔ ⟶ ↩ ↪ ➤ ▸ ▶ ◀ ▲ ▼",
            "特殊" to "© ® ™ № ★ ☆ ♡ ♥ ◆ ◇ ● ○ ✓ ✗ ※ § ¶ • ① ② ③ ④ ⑤ ⑥ ⑦ ⑧ ⑨ ⑩ Ⅰ Ⅱ Ⅲ Ⅳ Ⅴ",
            "声调" to "ā á ǎ à ē é ě è ī í ǐ ì ō ó ǒ ò ū ú ǔ ù ü ǖ ǘ ǚ ǜ ń ň ǹ",
            "颜文字" to "(^_^) (´▽｀) (╯°□°)╯ (≧∀≦) (T_T) (￣▽￣) (•‿•) (ง•̀_•́)ง (｡♥‿♥｡) (˘ω˘) (≧∇≦) (´･ω･`)").map { it.first to it.second.split(' ') }
        val groups = listOf(
            "布局" to (Mode.entries.map { it.title } + listOf("系统切换","词库","设置","实用工具","靠左","居中","靠右")),
            "编辑" to editor,
            "短语" to (listOf("管理短语","管理词库")+phrases),
            "时间" to (listOf("yyyy-MM-dd","yyyy年M月d日","MM/dd","HH:mm","HH:mm:ss","yyyy-MM-dd HH:mm").map(::stamp)+listOf("制表符","换行","实用工具"))
        ) + symbols
        bar.addView(icon(R.drawable.ic_back,"返回键盘",p.tool).apply { bind { rebuild() } },context.dp(44),-1)
        val tabs = LinearLayout(context)
        val scroll = HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled=false; addView(tabs,-2,-1) }
        bar.addView(scroll,LayoutParams(0,-1,1f))
        bar.addView(icon(R.drawable.ic_delete,"退格",p.tool).apply { bind { send("delete") } },context.dp(44),-1)
        fun display(n: Int) {
            for (i in 0 until tabs.childCount) (tabs.getChildAt(i) as TextView).apply {
                setTextColor(if (i==n) p.accent else p.tool)
                background=context.pressable(if(i==n) p.soft else Color.TRANSPARENT,12)
            }
            val tab=tabs.getChildAt(n)
            scroll.post { scroll.smoothScrollTo(tab.left-(scroll.width-tab.width)/2,0) }
            val values = groups[n].second
            val cols = when(n) { 0 -> 3; 1 -> 4; 2 -> 1; 3 -> 2; groups.lastIndex -> 3; else -> 5 }
            val rows = values.chunked(cols)
            expandedList.adapter = object:BaseAdapter() {
                override fun getCount()=rows.size
                override fun getItem(position:Int)=rows[position]
                override fun getItemId(position:Int)=position.toLong()
                override fun getView(position:Int,old:View?,parent:ViewGroup):View {
                    val line = LinearLayout(context)
                    repeat(cols) { col ->
                        val at=position*cols+col
                        val v=values.getOrNull(at)
                        val button = label(v.orEmpty(),if (n in 4 until groups.lastIndex) 18 else 14,p.legend).apply {
                            if (v==null) visibility=INVISIBLE else {
                                ellipsize=android.text.TextUtils.TruncateAt.END
                                background=context.pressable(if(n==0 && session.mode.title==v) p.soft else p.key,radius)
                                bind {
                                    when(n) {
                                        0 -> when(at) {
                                            in Mode.entries.indices -> send("mode:"+Mode.entries[at].name)
                                            5 -> send("picker")
                                            6 -> send("lexicon")
                                            7 -> send("settings")
                                            8 -> send("tools")
                                            else -> send("hand:"+listOf(1,0,2)[at-9])
                                        }
                                        1 -> send(if (at<4) listOf("left","up","down","right")[at] else "edit:$v")
                                        2 -> when(at) { 0->send("tools");1->send("lexicon");else->send("text:$v") }
                                        3 -> when(v) { "制表符"->send("text:\t");"换行"->send("text:\n");"实用工具"->send("tools");else->send("text:$v") }
                                        else -> send("text:$v")
                                    }
                                }
                            }
                        }
                        val gap=context.dp(3)
                        line.addView(button, LayoutParams(0,bodyHeight/4-2*gap,1f).apply { setMargins(gap,gap,gap,gap) })
                    }
                    return line
                }
            }
            keys.visibility=GONE
            expandedList.visibility=VISIBLE
            expandedList.setSelection(0)
        }
        groups.forEachIndexed { i,g -> tabs.addView(label(g.first,14,p.tool).apply { bind { display(i) } },context.dp(if(g.first.length>2) 68 else 52),-1) }
        display(page)
    }

    private fun showEmoji(bar: LinearLayout) {
        val groups = EmojiCatalog.groups.toMutableList()
        val favorites = prefs.stars("emoji")
        if (favorites.isNotEmpty()) groups.add(0,"收藏" to favorites.toList())
        bar.removeAllViews()
        bar.addView(icon(R.drawable.ic_board, "返回键盘", p.tool).apply {
            bind {
                hideExpanded()
                showTools(bar)
            }
        }, context.dp(46), -1)
        val tabs = LinearLayout(context)
        val scroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            addView(tabs, -2, -1)
        }
        bar.addView(scroll, LayoutParams(0, -1, 1f))
        bar.addView(icon(R.drawable.ic_delete, "退格", p.tool).apply {
            bind { send("delete") }
        }, context.dp(46), -1)

        fun select(index: Int) {
            for (i in 0 until tabs.childCount) {
                val tab = tabs.getChildAt(i) as TextView
                tab.isSelected = i == index
                tab.setTextColor(if (tab.isSelected) p.accent else p.tool)
                tab.background = context.pressable(if (tab.isSelected) p.soft else Color.TRANSPARENT, 12)
            }
            val active = tabs.getChildAt(index)
            scroll.smoothScrollTo(active.left - (scroll.width - active.width) / 2, 0)
            val columns = (keys.width / context.dp(46)).coerceAtLeast(1)
            val rows = groups[index].second.chunked(columns)
            expandedList.adapter = object : BaseAdapter() {
                override fun getCount() = rows.size
                override fun getItem(position: Int) = rows[position]
                override fun getItemId(position: Int) = position.toLong()
                override fun getView(position: Int, recycled: View?, parent: ViewGroup): View {
                    val line = recycled as? LinearLayout ?: LinearLayout(context)
                    if (line.childCount == 0) repeat(columns) {
                        val cell = label("", if (compact) 23 else 27, p.legend).apply {
                            background = context.pressable(Color.TRANSPARENT, 10)
                            bind { send(text.toString()) }
                            setOnLongClickListener {
                                val added = prefs.star("emoji",text.toString())
                                Toast.makeText(context,if (added) "已收藏" else "已取消收藏",Toast.LENGTH_SHORT).show()
                                if (groups[index].first=="收藏") showEmoji(bar)
                                true
                            }
                        }
                        line.addView(cell, LayoutParams(0, context.dp(unitHeight), 1f))
                    }
                    for (i in 0 until columns) {
                        val cell = line.getChildAt(i) as TextView
                        val value = rows[position].getOrNull(i)
                        cell.text = value
                        cell.visibility = if (value == null) INVISIBLE else VISIBLE
                    }
                    return line
                }
            }
            expandedList.setSelection(0)
        }
        groups.forEachIndexed { index, group ->
            tabs.addView(label(group.first, 14, p.tool).apply {
                bind { select(index) }
            }, context.dp(52), -1)
        }
        keys.visibility = GONE
        expandedList.visibility = VISIBLE
        select(0)
    }

    private fun showShortcuts(bar: LinearLayout, titles: List<String>, actions: List<String>) {
        bar.removeAllViews()
        bar.addView(icon(R.drawable.ic_back, "返回工具栏", p.tool).apply {
            bind { showTools(bar) }
        }, context.dp(46), -1)
        val line = LinearLayout(context)
        titles.forEachIndexed { i, title ->
            line.addView(label(title, 21, p.legend).apply {
                background = context.pressable(Color.TRANSPARENT, 10)
                bind { send(actions[i]) }
            }, context.dp(48), -1)
        }
        bar.addView(HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            addView(line, -2, -1)
        }, LayoutParams(0, -1, 1f))
    }

    private var idleLabel: String? = null
    fun refreshStrip() {
        stripTouched = false
        val mode = when {
            session.password -> "密码输入"
            session.panel == Panel.KEYPAD -> "大号数字键盘"
            session.panel == Panel.PUNCTUATION -> "常用标点"
            session.panel == Panel.NUMBERS -> "数字与标点"
            session.panel == Panel.SYMBOLS -> "符号"
            session.upper -> "英文大写"
            session.chinese -> session.mode.title
            else -> "English"
        }
        if (session.continuations.isNotEmpty()) {
            hideExpanded()
            setPreview(null)
            idleLabel=null
            strip.removeAllViews()
            val holder=LinearLayout(context)
            val line=LinearLayout(context)
            session.continuations.forEach { word ->
                line.addView(label(word,17,p.legend).apply {
                    setPadding(context.dp(14),0,context.dp(14),0)
                    background=context.pressable(Color.TRANSPARENT,10)
                    bind { send("text:$word") }
                },-2,-1)
            }
            holder.addView(HorizontalScrollView(context).apply {
                isHorizontalScrollBarEnabled=false
                addView(line,-2,-1)
            },LayoutParams(0,-1,1f))
            holder.addView(label("×",22,p.tool).apply {
                contentDescription="关闭联想";bind { send("dismiss") }
            },context.dp(44),-1)
            strip.addView(holder,-1,-1)
            return
        }
        if (session.raw.isEmpty() && session.suggestions.isEmpty() && idleLabel == mode) return
        hideExpanded()
        setPreview(session.literal)
        strip.removeAllViews()
        val bar = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        if (session.raw.isEmpty() && session.suggestions.isEmpty()) {
            idleLabel = mode
            showTools(bar)
            strip.addView(bar, -1, -1)
            return
        }
        idleLabel = null
        val scroller = HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false }
        scroller.addView(bar, -2, -1)
        val controls = LinearLayout(context)
        controls.addView(scroller, LayoutParams(0, -1, 1f))
        // Keep composition inside the fixed strip so editor insets never change on typing.
        val previewHeight = if (preview.visibility == VISIBLE) context.dp(if (compact) 15 else 18) else 0
        val choices = if (session.suggestions.isNotEmpty())
            session.suggestions.map { Candidate(it, 0, match = Match.ENGLISH) }
        else session.choices.take(prefs.number("limit",120))
        val toggleWidth = if (choices.size > 1) context.dp(46) else 0
        val clearWidth = if (previewHeight > 0) context.dp(40) else 0
        val endSpace = toggleWidth + clearWidth
        if (clearWidth > 0) {
            strip.addView(label("×", 23, p.tool).apply {
                contentDescription = "清空当前编码"
                background = context.pressable(Color.TRANSPARENT, 12)
                bind { send("clearPinyin") }
            }, FrameLayout.LayoutParams(clearWidth, -1, Gravity.END).apply {
                marginEnd = toggleWidth
            })
        }
        if (previewHeight > 0) {
            strip.addView(preview, FrameLayout.LayoutParams(-2, previewHeight).apply {
                marginEnd = endSpace
            })
        }
        strip.addView(controls, FrameLayout.LayoutParams(-1, -1).apply {
            topMargin = previewHeight
            marginEnd = endSpace
        })
        if (choices.isEmpty()) {
            bar.addView(label("点上方编码输入原文", 13, p.muted).apply {
                setPadding(context.dp(12), 0, 0, 0)
            }, -2, -1)
            return
        }
        var shown = 0
        fun more() {
            val end = minOf(choices.size, shown + 12)
            while (shown < end) {
                val item = choices[shown++]
                val cell = candidate(item, shown == 1)
                if (previewHeight > 0) cell.setTextSize(TypedValue.COMPLEX_UNIT_DIP, if (compact) 16f else 18f)
                bar.addView(cell, -2, -1)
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
            val side = context.dp(if (compact) 34 else 40)
            strip.addView(toggle, FrameLayout.LayoutParams(side, side).apply {
                gravity = Gravity.END or Gravity.CENTER_VERTICAL
                marginEnd = context.dp(3)
            })
        }
    }
}
