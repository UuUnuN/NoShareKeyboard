package com.noshare.keyboard

import android.app.AlertDialog
import android.content.res.ColorStateList
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.*
import android.widget.LinearLayout.LayoutParams as LP

class LexiconActivity : Page() {
    private val store by lazy { LocalLexicon.get(this) }
    private var dict: Dictionary? = null
    private var page = 0

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        store.ready {
            if (!isDestroyed && !isFinishing) {
                dict = it
                render()
            }
        }
    }

    private fun action(title: String, prominent: Boolean = false, run: () -> Unit) =
        label(title, 15, if (prominent) p.onAccent else p.accent, true).apply {
            gravity = Gravity.CENTER
            minHeight = dp(48)
            setPadding(dp(12), 0, dp(12), 0)
            background = pressable(if (prominent) p.accent else p.soft, 14)
            setOnClickListener { run() }
        }

    private fun confirm(title: String, message: String, execute: () -> Unit) {
        AlertDialog.Builder(this).setTitle(title).setMessage(message)
            .setNegativeButton("取消", null).setPositiveButton("确认") { _, _ -> execute() }.show()
    }

    private fun complete(msg: String) {
        if (!isDestroyed && !isFinishing) {
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            render()
        }
    }

    private fun field(hintText: String, latin: Boolean) = EditText(this).apply {
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or
            if (latin) (EditorInfo.IME_FLAG_FORCE_ASCII or EditorInfo.IME_ACTION_DONE) else EditorInfo.IME_ACTION_NEXT
        hint = hintText
        contentDescription = hintText
        setTextColor(p.ink)
        setHintTextColor(p.muted)
        setSingleLine()
        textSize = 16f
        isSaveEnabled = false
        filters = arrayOf(InputFilter.LengthFilter(if (latin) 60 else 32))
        background = rounded(p.page, 12)
        setPadding(dp(14), dp(12), dp(14), dp(12))
        minHeight = dp(50)
    }

    override fun content() {
        body.isFocusableInTouchMode = true
        body.requestFocus()
        block(row().apply {
            addView(icon(R.drawable.ic_back, p.ink).apply {
                contentDescription = "返回"
                background = pressable(p.card, 24)
                setOnClickListener { finish() }
            }, dp(48), dp(48))
            addView(label("本地词库", 24, p.ink, true).apply { setPadding(dp(16), 0, 0, 0) })
        }, 0)
        val data = dict?.personal ?: run {
            block(label("正在加载本地词库…", 15, p.muted))
            return
        }
        block(label("已内置中文和英文词库，英文共 ${store.english.size} 个词条。", 14, p.muted))
        val count = label("", 13, p.muted)
        fun caption() {
            count.text = if (data.enabled) "已开启 · 已学习 ${data.counts.size} 个词条"
                else if (data.counts.isEmpty()) "已关闭 · 使用默认排序"
                else "已关闭 · 保留 ${data.counts.size} 个词条的计数"
        }
        caption()
        block(column().apply {
            background = rounded(p.card, 18)
            setPadding(dp(18), dp(18), dp(18), dp(16))
            val switch = Switch(context).apply {
                contentDescription = "本地词频学习"
                isChecked = data.enabled
                val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
                thumbTintList = ColorStateList(states, intArrayOf(p.accent, p.muted))
                trackTintList = ColorStateList(states, intArrayOf(p.soft, p.special))
                setOnCheckedChangeListener { _, value -> store.enable(value); caption() }
            }
            addView(row().apply {
                addView(label("本地词频学习", 17, p.ink, true), LP(0, -2, 1f))
                addView(switch)
                minimumHeight = dp(48)
                setOnClickListener { switch.toggle() }
            })
            addView(count)
            addView(label("仅累计中文选词的编号和次数。英文补全不学习。组合整句、密码框和禁止学习的输入框不计入。", 14, p.muted).apply {
                setPadding(0, dp(10), 0, dp(14))
                setLineSpacing(dp(2).toFloat(), 1f)
            })
            addView(action("清除学习词频") {
                confirm("清除学习词频？", "恢复默认排序，保留自定义词。此操作无法撤销。") {
                    store.clearCounts { complete("已清除学习词频") }
                }
            }, -1, -2)
        }, 22)

        block(label("添加自定义词", 16, p.ink, true), 22)
        val word = field("中文词语或英文单词", false)
        val spelling = field("中文拼音可选，英文请留空", true)
        val feedback = label("中文支持 1 至 12 个汉字，英文支持 2 至 32 个字母。", 13, p.muted)
        val button = action("添加到本机词库", true) {
            val w = word.text.toString().trim()
            val py = spelling.text.toString()
            store.resolve(w, py) { parts ->
                if (isDestroyed || isFinishing) return@resolve
                when {
                    parts == null -> feedback.setText(R.string.invalid_word)
                    data.words.values.any { it.text.equals(w, ignoreCase = true) && it.syllables == parts } ->
                        feedback.setText(R.string.duplicate_word)
                    data.words.size >= 500 -> feedback.setText(R.string.limit_words)
                    else -> {
                        getSystemService(InputMethodManager::class.java)
                            .hideSoftInputFromWindow(word.windowToken, 0)
                        store.add(w, parts) {
                            page = 0
                            complete("已添加至本机词库")
                        }
                    }
                }
            }
        }
        block(column().apply {
            background = rounded(p.card, 18)
            setPadding(dp(16), dp(16), dp(16), dp(16))
            addView(word, -1, -2)
            addView(spelling, LP(-1, -2).apply { topMargin = dp(10) })
            addView(feedback.apply { setPadding(0, dp(10), 0, dp(14)) })
            addView(button, -1, -2)
        }, 10)
        val items = data.words.values.toList().asReversed()
        page = minOf(page, (items.size - 1).coerceAtLeast(0) / 20)
        block(row().apply {
            addView(label("我的词库 · ${items.size}", 16, p.ink, true), LP(0, -2, 1f))
            if (items.isNotEmpty()) addView(action("清空词库") {
                confirm("清空自定义词？", "移除所有自定义词及其次数，保留内置词库和内置词的学习次数。") {
                    store.remove(null) { complete("已清空自定义词库") }
                }
            })
        }, 18)
        if (items.isEmpty()) block(label("中文支持全拼和简拼，英文按开头字母补全。", 14, p.muted), 8)
        items.drop(page * 20).take(20).forEach { item ->
            block(row().apply {
                background = rounded(p.card, 16)
                setPadding(dp(16), dp(12), dp(12), dp(12))
                addView(textArea(item.text, if (item.english) "英文 · 单词补全" else item.syllables.joinToString(" ") + "  ·  " + item.initials),
                    LP(0, -2, 1f))
                addView(action("删除") {
                    confirm("删除此词？", "将从本机词库移除此词及其相关数据。") {
                        store.remove(item.id) { complete("已删除自定义词") }
                    }
                })
            }, 10)
        }
        if (items.size > 20) block(row().apply {
            if (page > 0) addView(action("上一页") { page--; render() }, LP(0, -2, 1f))
            if (items.size > (page + 1) * 20) addView(action("下一页") { page++; render() }, LP(0, -2, 1f))
        })
    }
}
