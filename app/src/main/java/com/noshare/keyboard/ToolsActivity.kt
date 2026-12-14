package com.noshare.keyboard

import android.text.InputType
import android.view.Gravity
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.*
import android.widget.LinearLayout.LayoutParams as LP

class ToolsActivity : Page() {
    private val radicals by lazy { CodeIndex(assets.open("radical.idx")) }
    private fun button(title: String, action: ()->Unit) = label(title,15,p.accent,true).apply {
        gravity=Gravity.CENTER
        minHeight=dp(46)
        background=pressable(p.soft,12)
        setOnClickListener { action() }
    }
    private fun input(info: String) = EditText(this).apply {
        setSingleLine()
        hint=info
        setTextColor(p.ink)
        setHintTextColor(p.muted)
        textSize=16f
        setPadding(dp(14),dp(10),dp(14),dp(10))
        minHeight=dp(50)
        background=rounded(p.card,12)
        inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        imeOptions=EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or EditorInfo.IME_ACTION_DONE
        isSaveEnabled=false
        importantForAutofill=android.view.View.IMPORTANT_FOR_AUTOFILL_NO
        if(android.os.Build.VERSION.SDK_INT>=30) importantForContentCapture=android.view.View.IMPORTANT_FOR_CONTENT_CAPTURE_NO
    }
    override fun content() {
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        body.isFocusableInTouchMode=true
        body.requestFocus()
        block(row().apply {
            addView(icon(R.drawable.ic_back,p.ink).apply {
                contentDescription="返回";setOnClickListener { finish() }
            },dp(48),dp(48))
            addView(label("实用工具",24,p.ink,true))
        },0)
        block(label("离线转换与查字",17,p.ink,true))
        val source=input("输入数字、英文、汉字或 U+ 编码")
        val result = label("",17,p.accent).apply { setTextIsSelectable(true) }
        block(source)
        val names=listOf("中文数字","金额大写","手机号","转大写","转小写","拼音反查","部首查字","Unicode","存为短语")
        names.chunked(3).forEach { part ->
            block(row().apply {
                part.forEach { item -> addView(button(item) {
                    val text=source.text.toString().trim()
                    if(item=="拼音反查") {
                        LocalLexicon.get(this@ToolsActivity).pronounce(text) { result.text=it.ifEmpty { "请输入常用汉字" } }
                    } else result.text = when(item) {
                        "中文数字","金额大写" -> Assist.convert(text,item=="金额大写") ?: "请输入最多 12 位整数，最多两位小数"
                        "手机号" -> text.filter(Char::isDigit).takeIf { it.length==11 }?.let { it.take(3)+" "+it.substring(3,7)+" "+it.takeLast(4) } ?: "请输入 11 位数字"
                        "转大写" -> text.uppercase()
                        "转小写" -> text.lowercase()
                        "部首查字" -> {
                            val key=mapOf("氵" to "水","扌" to "手","忄" to "心","艹" to "艸","钅" to "金","亻" to "人","讠" to "言","纟" to "糸","辶" to "辵").getOrDefault(text,text)
                            if(key.isEmpty()) radicals.keys().joinToString(" ")
                            else radicals.find(key).joinToString(" ").ifEmpty { "请输入单个部首，如 水、木、口。留空查看部首。" }
                        }
                        "Unicode" -> {
                            val cp=text.uppercase().removePrefix("U+").toIntOrNull(16)
                            if(cp!=null && cp in 32..0x10ffff && cp !in 0xd800..0xdfff) String(Character.toChars(cp))
                            else if(text.isNotEmpty()) "U+"+text.codePointAt(0).toString(16).uppercase() else "输入 U+1F600 或单个字符"
                        }
                        else -> {
                            val v=result.text.toString()
                            if(v.length in 1..160 && '\n' !in v && prefs.phrases.size<100) {
                                prefs.phrases=(prefs.phrases+v).distinct()
                                render()
                            }
                            v
                        }
                    }
                },LP(0,-2,1f).apply { setMargins(dp(2),0,dp(2),0) }) }
            },6)
        }
        block(result)
        block(label("我的快捷短语",17,p.ink,true))
        block(label("仅保存在本机。点键盘书本图标可插入。可填写英文缩写，例如 dz；在全拼模式输入 dz 后点选即可展开。",14,p.muted))
        val shortcut=input("可选缩写，2 至 12 个小写字母")
        shortcut.imeOptions=shortcut.imeOptions or EditorInfo.IME_FLAG_FORCE_ASCII
        val phrase=input("输入短语、地址或模板，最多 160 字")
        block(shortcut)
        block(phrase)
        block(button("保存到本机") {
            val key=shortcut.text.toString().trim().lowercase()
            val v=phrase.text.toString().trim()
            if(v.length !in 1..160 || '=' in v || prefs.phrases.size>=100 || key.isNotEmpty() && !key.matches(Regex("[a-z]{2,12}"))) {
                Toast.makeText(this,"请检查长度或缩写，短语不能含等号，最多保存 100 条",Toast.LENGTH_LONG).show()
            } else {
                prefs.phrases=(prefs.phrases+(if(key.isEmpty()) v else "$key=$v")).distinct()
                render()
            }
        })
        prefs.phrases.forEach { value ->
            block(row().apply {
                addView(label(value,15),LP(0,-2,1f))
                addView(button("删除") {
                    android.app.AlertDialog.Builder(this@ToolsActivity).setMessage("删除这条快捷短语？")
                        .setNegativeButton("取消",null).setPositiveButton("删除") { _,_ ->
                            prefs.phrases=prefs.phrases-value
                            render()
                        }.show()
                },dp(64),-2)
            })
        }
    }
}
