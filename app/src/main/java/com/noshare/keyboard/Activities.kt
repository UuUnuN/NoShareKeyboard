package com.noshare.keyboard

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.*
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.*
import android.widget.LinearLayout.LayoutParams as LP

abstract class Page : Activity() {
    protected val prefs by lazy { Preferences(this) }
    protected lateinit var p: Palette
    protected lateinit var body: LinearLayout
    protected fun label(s: String, size: Int, color: Int = p.ink, strong: Boolean = false) =
        TextView(this).apply {
            text = s
            textSize = size.toFloat()
            setTextColor(color)
            if (strong) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }

    protected fun icon(res: Int, tint: Int) = ImageView(this).apply {
        setImageResource(res)
        setColorFilter(tint)
        scaleType = ImageView.ScaleType.CENTER_INSIDE
    }

    protected fun row() = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
    protected fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    protected fun block(view: View, margin: Int = 16) {
        body.addView(view, LP(-1, -2).apply { topMargin = dp(margin) })
    }
    protected fun textArea(title: String, sub: String) = column().apply {
        addView(label(title, 17, p.ink, true))
        addView(label(sub, 13, p.muted).apply { setPadding(0, dp(4), 0, 0) })
    }
    protected fun divider() = View(this).apply { setBackgroundColor(p.line) }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)

        render()
    }

    override fun onResume() {
        super.onResume()
        if (p.dark != prefs.dark) render()
    }

    @Suppress("DEPRECATION")
    protected fun render() {
        p = Palette(prefs.dark)
        window.statusBarColor = p.page
        window.navigationBarColor = p.page
        window.decorView.systemUiVisibility = if (p.dark) 0 else
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        body = column().apply {
            val pad = dp(maxOf(20, (resources.configuration.screenWidthDp - 540) / 2))
            setPadding(pad, dp(22), pad, dp(32))
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
            if (android.os.Build.VERSION.SDK_INT >= 30) importantForContentCapture = View.IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS
        }
        val scroll = ScrollView(this).apply {
            setBackgroundColor(p.page)
            isFillViewport = true
            addView(body)
            if (android.os.Build.VERSION.SDK_INT >= 35) {
                setOnApplyWindowInsetsListener { v, insets ->
                    val bars = insets.getInsets(WindowInsets.Type.systemBars() or
                        WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
                    v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                    insets
                }
            }
        }
        setContentView(scroll)
        content()
    }
    protected abstract fun content()
}

class MainActivity : Page() {
    private val manager by lazy { getSystemService(InputMethodManager::class.java) }
    private lateinit var status: TextView
    private lateinit var first: TextView
    private lateinit var second: TextView
    private lateinit var hint: TextView
    private lateinit var test: EditText

    override fun content() {
        block(row().apply {
            addView(ImageView(context).apply {
                setImageResource(R.drawable.ic_launcher)
                background = rounded(p.accent, 14)
                clipToOutline = true
            }, dp(54), dp(54))
            addView(column().apply {
                setPadding(dp(14), 0, 0, 0)
                addView(label("禁享输入法", 24, p.ink, true))
                addView(label("NoShare Keyboard", 14, p.muted))
            }, LP(0, -2, 1f))
        }, 4)
        status = label("", 21, p.onAccent, true)
        hint = label("", 14, p.onAccent)
        block(column().apply {
            background = rounded(p.accent, 22)
            setPadding(dp(20), dp(20), dp(20), dp(22))
            addView(row().apply {
                addView(icon(R.drawable.ic_shield, p.onAccent), dp(20), dp(20))
                addView(label("  输入法状态", 14, p.onAccent))
            })
            addView(status.apply { setPadding(0, dp(16), 0, dp(4)) })
            addView(hint)
        }, 26)
        first = label("1", 16, p.accent, true)
        second = label("2", 16, p.accent, true)
        fun step(n: TextView, title: String, sub: String, click: () -> Unit) = row().apply {
            setPadding(dp(16), dp(18), dp(16), dp(18))
            background = pressable(p.card, 16)
            n.gravity = Gravity.CENTER
            n.background = rounded(p.soft, 18)
            addView(n, dp(36), dp(36))
            addView(textArea(title, sub).apply { setPadding(dp(14), 0, 0, 0) }, LP(0, -2, 1f))
            addView(icon(R.drawable.ic_right, p.muted), dp(20), dp(20))
            setOnClickListener { click() }
        }
        block(column().apply {
            background = rounded(p.card, 18)
            addView(step(first, "启用输入法", "在系统设置中开启禁享输入法") {
                startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            })
            addView(divider(), LP(-1, dp(1)).apply { leftMargin = dp(66) })
            addView(step(second, "切换输入法", "在系统列表中选择禁享输入法") {
                manager.showInputMethodPicker()
            })
        })
        block(row().apply {
            background = pressable(p.card, 18)
            setPadding(dp(20), dp(19), dp(16), dp(19))
            addView(icon(R.drawable.ic_settings, p.accent), dp(26), dp(26))
            addView(label("键盘设置", 17, p.ink, true).apply {
                setPadding(dp(19), 0, 0, 0)
            }, LP(0, -2, 1f))
            addView(icon(R.drawable.ic_right, p.muted), dp(20), dp(20))
            setOnClickListener { startActivity(Intent(context, SettingsActivity::class.java)) }
        })
        block(label("试打区", 15, p.muted, true), 24)
        test = EditText(this).apply {
            hint = "输入 nihao，或切换英文输入 hel"
            setHintTextColor(p.muted)
            setTextColor(p.ink)
            textSize = 17f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            privateImeOptions = "noshare.trial"
            imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            isSaveEnabled = false
            isLongClickable = false
            background = rounded(p.card, 16)
            setPadding(dp(18), dp(15), dp(18), dp(15))
            minLines = 2
            maxLines = 4
            gravity = Gravity.TOP
        }
        block(test, 10)
        test.setOnFocusChangeListener { _, focused ->
            if (focused) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        block(label("试打区不学习词频，离开页面后清空。可在键盘设置中管理本地词库。", 13, p.muted))
        body.isFocusableInTouchMode = true
        body.requestFocus()
        update()
    }

    private fun update() {
        val ime = ComponentName(this, NoShareIme::class.java)
        val enabled = manager.enabledInputMethodList.any { it.component == ime }
        val active = enabled && Settings.Secure.getString(contentResolver,
            Settings.Secure.DEFAULT_INPUT_METHOD)?.let(ComponentName::unflattenFromString) == ime
        first.text = if (enabled) "✓" else "1"
        second.text = if (active) "✓" else "2"
        status.text = when {
            active -> "正在使用禁享输入法"
            enabled -> "已启用，等待切换"
            else -> "尚未启用"
        }
        hint.text = when {
            active -> "点击下方试打区，开始输入。"
            enabled -> "完成第 2 步即可开始输入。"
            else -> "按下方两步设置你的键盘。"
        }
    }
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && ::status.isInitialized) update()
    }
    override fun onStop() {
        test.text.clear()
        test.clearFocus()
        body.requestFocus()
        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        super.onStop()
    }
}

class SettingsActivity : Page() {
    private var refreshAfterReturn = false
    override fun onResume() {
        super.onResume()
        if(refreshAfterReturn) render()
        refreshAfterReturn = true
    }
    override fun content() {
        block(row().apply {
            addView(icon(R.drawable.ic_back, p.ink).apply {
                contentDescription = "返回"
                background = pressable(p.card, 24)
                setOnClickListener { finish() }
            }, dp(48), dp(48))
            addView(label("键盘设置", 24, p.ink, true).apply { setPadding(dp(16), 0, 0, 0) })
        }, 0)
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        fun toggle(title: String, enabled: Boolean, save: (Boolean) -> Unit) = row().apply {
            setPadding(dp(18), dp(16), dp(18), dp(16))
            background = pressable(p.card, 16)
            addView(label(title, 17), LP(0, -2, 1f))
            val control = Switch(context).apply {
                contentDescription = title
                isChecked = enabled
                thumbTintList = ColorStateList(states, intArrayOf(p.accent, p.muted))
                trackTintList = ColorStateList(states, intArrayOf(p.soft, p.special))
                setOnCheckedChangeListener { _, value -> save(value) }
            }
            addView(control)
            setOnClickListener { control.toggle() }
        }
        fun option(title:String, key:String, default:Boolean=false) {
            block(toggle(title,prefs.flag(key,default)) { prefs.save(key,it) },6)
        }
        fun select(title:String,key:String,items:List<String>,values:List<Int>,default:Int) {
            val chosen=values.indexOf(prefs.number(key,default)).coerceAtLeast(0)
            val value=label(items[chosen],15,p.accent,true)
            block(row().apply {
                setPadding(dp(18),dp(16),dp(18),dp(16))
                background=pressable(p.card,16)
                addView(label(title,16),LP(0,-2,1f));addView(value)
                setOnClickListener {
                    android.app.AlertDialog.Builder(this@SettingsActivity).setTitle(title)
                        .setItems(items.toTypedArray()) { _,i -> prefs.save(key,values[i]);value.text=items[i] }.show()
                }
            },6)
        }
        fun size(title:String,key:String,values:List<Int>,default:Int,unit:String="") =
            select(title,key,values.map { "$it$unit" },values,default)
        block(label("布局与输入",15,p.muted,true),24)
        select("中文布局","mode",Mode.entries.map { it.title },Mode.entries.indices.toList(),0)
        select("键盘位置","hand",listOf("居中","靠左","靠右"),listOf(0,1,2),0)
        size("键盘宽度","width",listOf(70,75,80,85,90,95,100),100,"%")
        option("宽屏右侧数字区（至少 580 dp）","rightDigits")
        option("顶部数字行（竖屏）","digits")
        option("默认英文","english")
        option("记住本次使用的语言","remember",true)
        option("模糊音（平翘舌、n/l、前后鼻音）","fuzzy")
        option("拼音栏同时推荐英文","mix")
        option("选词后联想下一词（仅本次选词）","follow")
        option("中文关键词推荐 Emoji","emojiHints",true)
        option("英文拼写辅助与缩写展开","spell")
        block(label("开启后，英文在预编辑栏组词。点击候选确认，空格保留原拼写。关闭时直接输入。",14,p.muted))
        option("英文输入框首字母大写","capital")
        option("英文补全后加空格","autoSpace")
        size("候选数量上限","limit",listOf(8,16,32,60,120,200),120)
        block(label("手势",15,p.muted,true),22)
        option("空格上下滑动移动光标","vertical")
        option("字母键下滑输入上方字符","swipeSymbols")
        option("输入左括号或引号时自动配对","pair")
        option("退格左滑删词或清空拼音","swipeDelete")
        option("双击空格输入句号","period")
        select("空格横滑灵敏度","step",listOf("高","标准","低"),listOf(6,9,13),9)
        block(label("外观与反馈",15,p.muted,true),22)
        select("键盘配色","scheme",listOf("雾灰","晴蓝","樱粉","薄荷","暖砂"),(0..4).toList(),0)
        select("字母字体","font",listOf("系统","衬线","等宽"),listOf(0,1,2),0)
        size("按键不透明度","opacity",listOf(55,70,85,100),100,"%")
        option("隐藏字母键上的小字符","compactHints")
        option("收起工具栏，点模式名展开","hideTools")
        size("按键左右留白","gap",listOf(1,2,3,4),2," dp")
        size("按键圆角","radius",listOf(0,4,8,12,16,20),8," dp")
        block(toggle("跟随系统主题",prefs.flag("systemTheme")) { prefs.save("systemTheme",it);render() },6)
        block(column().apply {
            background = rounded(p.card, 18)
            addView(toggle("深色模式", prefs.dark) { prefs.save("systemTheme",false); prefs.dark = it; render() })
            addView(divider(), -1, dp(1))
            addView(toggle("按键音效", prefs.sound) { prefs.sound = it })
            addView(divider(), -1, dp(1))
            addView(toggle("振动反馈", prefs.vibration) { prefs.vibration = it })
        }, 10)
        val percent = label("${prefs.height}%", 17, p.accent, true)
        block(column().apply {
            background = rounded(p.card, 18)
            setPadding(dp(18), dp(20), dp(18), dp(18))
            addView(row().apply {
                addView(label("键盘高度", 17), LP(0, -2, 1f))
                addView(percent)
            })
            addView(SeekBar(context).apply {
                contentDescription = "键盘高度"
                max = 45
                progress = prefs.height - 80
                thumbTintList = ColorStateList.valueOf(p.accent)
                progressTintList = thumbTintList
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(bar: SeekBar, progress: Int, user: Boolean) {
                        if (user) {
                            prefs.height = 80 + progress
                            percent.text = java.text.NumberFormat.getPercentInstance().format(prefs.height / 100.0)
                        }
                    }
                    override fun onStartTrackingTouch(bar: SeekBar) {}
                    override fun onStopTrackingTouch(bar: SeekBar) {}
                })
            }, -1, dp(56))
            addView(row().apply {
                addView(label("较低  80%", 13, p.muted), LP(0, -2, 1f))
                addView(label("125%  较高", 13, p.muted))
            })
        })
        block(label("下次打开键盘时生效。音效和振动也会遵循系统设置。", 14, p.muted))
        block(row().apply {
            background = pressable(p.card, 18)
            setPadding(dp(18), dp(17), dp(18), dp(17))
            addView(textArea("本地词库", "添加自定义词、管理学习词频"), LP(0, -2, 1f))
            addView(icon(R.drawable.ic_right, p.muted), dp(20), dp(20))
            setOnClickListener { startActivity(Intent(this@SettingsActivity, LexiconActivity::class.java)) }
        }, 22)
        block(label("中文输入引擎", 15, p.muted, true), 24)
        block(toggle("万象拼音 · Rime", prefs.rime) { prefs.rime = it; render() }, 10)
        block(label(if (prefs.rime) Wanxiang.status else "使用基础拼音引擎", 14, p.muted))
        block(label("首次加载会在本机展开约 456 MB 数据。关闭后保留本地资源。", 14, p.muted))
        block(label("万象拼音 · amzxyz 及贡献者  /  开源许可 ›", 14, p.accent).apply {
            setPadding(0, dp(10), 0, dp(10))
            setOnClickListener {
                val notice = listOf("MODES-NOTICE.txt","RIME-NOTICE.txt","NOTICE.txt","UNICODE-LICENSE.txt","LGPL-3.txt","GPL-3.txt")
                    .joinToString("\n\n") { assets.open(it).bufferedReader().use { r -> r.readText() } }
                android.app.AlertDialog.Builder(this@SettingsActivity)
                    .setTitle("万象拼音与 Rime 开源许可")
                    .setMessage(notice)
                    .setPositiveButton("关闭", null).show()
            }
        })
        block(label("管理快捷短语、数字转换与查字   ›",16,p.accent,true).apply {
            background=pressable(p.card,16)
            setPadding(dp(16),dp(18),dp(16),dp(18))
            setOnClickListener { startActivity(Intent(this@SettingsActivity,ToolsActivity::class.java)) }
        },18)
        block(label("设置与自定义词库备份   ›",16,p.accent,true).apply {
            background=pressable(p.card,16)
            setPadding(dp(16),dp(18),dp(16),dp(18))
            setOnClickListener { startActivity(Intent(this@SettingsActivity,BackupActivity::class.java)) }
        },10)
        block(label("快捷操作", 15, p.muted, true), 24)
        block(label(listOf(
            "点键盘图标选布局，长按切换系统输入法",
            "点书本打开短语，长按回车打开工具",
            "长按候选查读音，长按表情收藏或取消",
            "双击 Shift 锁定大写",
            "左右滑动空格键，移动光标",
            "点候选栏的 ×，清空本次拼音",
            "长按 Shift，仅下一个字母大写",
            "长按 123，打开大号数字键盘",
            "长按逗号或句号，输入常用标点",
            "点成对符号，光标移到中间并返回字母键盘"
        ).joinToString("\n"), 15, p.ink).apply {
            background = rounded(p.card, 18)
            setPadding(dp(18), dp(16), dp(18), dp(16))
            setLineSpacing(dp(8).toFloat(), 1f)
        }, 10)
        block(label("隐私", 15, p.muted, true), 24)
        block(column().apply {
            background = rounded(p.card, 18)
            setPadding(dp(18), dp(18), dp(18), dp(20))
            addView(row().apply {
                addView(icon(R.drawable.ic_shield, p.accent), dp(23), dp(23))
                addView(label("  输入只属于你", 17, p.accent, true))
            })
            addView(label("输入法不联网、不读取剪贴板。自定义词和可选的词频学习仅保存在本机。密码框关闭拼音候选和学习。", 15, p.muted).apply {
                setPadding(0, dp(12), 0, 0)
                setLineSpacing(dp(4).toFloat(), 1f)
            })
        }, 10)
    }
}
