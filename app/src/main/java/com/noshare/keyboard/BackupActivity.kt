package com.noshare.keyboard

import android.app.AlertDialog
import android.content.Intent
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject

@Suppress("DEPRECATION")
class BackupActivity : Page() {
    private val store by lazy { LocalLexicon.get(this) }

    override fun content() {
        block(row().apply {
            addView(icon(R.drawable.ic_back,p.ink).apply {
                contentDescription="返回"
                setOnClickListener { finish() }
            },dp(48),dp(48))
            addView(label("本地备份",22,p.ink,true))
        })
        block(label("只选择本机文件夹。文件为明文，请妥善保管。设置备份包括外观与输入选项。词库备份仅包含手动添加的词语和读音。快捷短语、学习次数和输入内容均不导出。",15,p.muted))
        listOf("导出设置","恢复设置","导出自定义词库","合并自定义词库").forEachIndexed { i,title ->
            block(label(title,17,p.accent,true).apply {
                background=pressable(p.card,16)
                setPadding(dp(18),dp(17),dp(18),dp(17))
                setOnClickListener {
                    val create=i%2==0
                    val picker=Intent(if(create) Intent.ACTION_CREATE_DOCUMENT else Intent.ACTION_OPEN_DOCUMENT).apply {
                        type="application/json"
                        addCategory(Intent.CATEGORY_OPENABLE)
                        putExtra(Intent.EXTRA_LOCAL_ONLY,true)
                        if(create) putExtra(Intent.EXTRA_TITLE,if(i==0) "noshare-settings.json" else "noshare-words.json")
                    }
                    try { startActivityForResult(picker,i+30) } catch (_: android.content.ActivityNotFoundException) {
                        message("系统文件选择器不可用")
                    }
                }
            })
        }
    }
    private fun message(text:String) {
        Toast.makeText(this,text,Toast.LENGTH_LONG).show()
    }
    override fun onActivityResult(code:Int,result:Int,intent:Intent?) {
        super.onActivityResult(code,result,intent)
        if (result!=RESULT_OK || code !in 30..33) return
        val uri=intent?.data ?: return
        if (uri.scheme!="content") return
        val settings=code<32
        val kind=if(settings) "noshare-settings-v1" else "noshare-words-v1"
        store.ready { dictionary ->
            if (isDestroyed || isFinishing) return@ready
            val payload=if(code%2==0) {
                val doc=JSONObject().put("type",kind)
                if(settings) doc.put("settings",prefs.exportSettings())
                else {
                    val words=JSONArray()
                    dictionary.personal.words.values.forEach {
                        words.put(JSONArray().put(it.text).put(if(it.english) "" else it.syllables.joinToString(" ")))
                    }
                    doc.put("words",words)
                }
                doc.toString(2)
            } else null
            Thread {
                try {
                    if(payload!=null) {
                        checkNotNull(contentResolver.openOutputStream(uri,"wt")).use { it.write(payload.toByteArray()) }
                        runOnUiThread { message("已导出") }
                    } else {
                        val text=checkNotNull(contentResolver.openInputStream(uri)).bufferedReader().use { reader ->
                            val b=CharArray(4096)
                            val resultText=StringBuilder()
                            while(true) {
                                val n=reader.read(b)
                                if(n<0) break
                                resultText.append(b,0,n)
                                require(resultText.length<=128000)
                            }
                            resultText.toString()
                        }
                        val doc=JSONObject(text)
                        require(doc.getString("type")==kind)
                        val entries=if(settings) emptyList() else doc.getJSONArray("words").let { a ->
                            require(a.length()<=500)
                            List(a.length()) { i ->
                                val w=a.getJSONArray(i)
                                w.getString(0) to w.getString(1)
                            }
                        }
                        runOnUiThread {
                            if(!isFinishing && !isDestroyed) AlertDialog.Builder(this)
                                .setMessage(if(settings) "用备份中的设置替换当前设置？" else "合并 ${entries.size} 条词语？已有词语会保留。")
                                .setNegativeButton("取消",null)
                                .setPositiveButton("确定") { _,_ ->
                                    if(settings) {
                                        try {
                                            prefs.restoreSettings(doc.getJSONObject("settings"))
                                            message("设置已恢复，下次打开键盘时生效")
                                            finish()
                                        } catch (_:Exception) { message("设置格式无效，未修改") }
                                    } else store.importWords(entries) {
                                        message(if(it<0) "导入失败，请检查词语格式及 500 条上限" else "已新增 $it 条")
                                    }
                                }.show()
                        }
                    }
                } catch (_:Exception) { runOnUiThread { message("读写失败或文件格式不匹配") } }
            }.start()
        }
    }
}
