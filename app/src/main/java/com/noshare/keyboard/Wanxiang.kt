package com.noshare.keyboard

import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import java.io.File

/** One process-wide decoder. Discard superseded work before and after JNI. */
internal object Wanxiang {
    private val main = Handler(Looper.getMainLooper())
    private val worker = Handler(HandlerThread("Wanxiang").apply { start() }.looper)
    private var started = false
    @Volatile var status = "首次使用中文键盘时加载"
        private set
    private var ready = false
    private val token = Any()
    @Volatile private var ticket = 0L

    fun warm(context: Context) {
        if (started) return
        started = true
        status = "正在校验离线资源，当前使用基础拼音"
        val app = context.applicationContext
        worker.post {
            ready = try {
                NativeRime.prepare(File(app.noBackupFilesDir, "rime")) { app.assets.open("wanxiang/$it") }
            } catch (_: LinkageError) { false }
              catch (_: Exception) { false }
            status = if (ready) "万象 Pure · 本地简体语法模型已加载"
                else "已回退基础拼音，请检查剩余空间并重启输入法"
        }
    }

    fun submit(input: String, accept: (List<String>) -> Unit) {
        val current = ++ticket
        worker.removeCallbacksAndMessages(token)
        if (input.isEmpty()) return
        worker.postDelayed({
            if (ready && current == ticket) {
                val result = NativeRime.candidates(input)
                if (result.isNotEmpty() && current == ticket) main.post {
                    if (current == ticket) accept(result)
                }
            }
        }, token, 0)
    }
}
