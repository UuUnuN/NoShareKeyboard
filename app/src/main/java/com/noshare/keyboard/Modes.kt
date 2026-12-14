package com.noshare.keyboard

import java.io.InputStream
import java.nio.ByteBuffer

enum class Mode(val title: String, val asset: String) {
    PINYIN("全拼", ""), FLY("小鹤双拼","fly"), T9("九宫格","t9"),
    WUBI("五笔86","wubi"), STROKE("笔画","stroke")
}

// Flat sorted UTF-8 rows. Each exact/prefix bucket is already frequency ordered.
class CodeIndex(stream: InputStream) {
    private val bytes = stream.use { it.readBytes() }
    private val data = ByteBuffer.wrap(bytes)
    private val size = data.getInt(0)
    private val start = 8 + size * 4
    private fun offset(i: Int) = start + data.getInt(4 + i * 4)
    private fun row(i: Int) = String(bytes, offset(i), offset(i+1)-offset(i), Charsets.UTF_8)
    fun find(key: String): List<String> {
        var a = 0
        var b = size
        while (a < b) {
            val m = (a+b) ushr 1
            val value = row(m)
            val k = value.substringBefore(' ')
            if (key == k) return value.substringAfter(' ').split(' ')
            if (key < k) b = m else a = m+1
        }
        return emptyList()
    }
    fun keys() = List(size) { row(it).substringBefore(' ') }
}

internal object Assist {
    val emoji = mapOf("哈哈" to "😂", "笑" to "😄", "爱" to "❤️", "赞" to "👍", "哭" to "😭",
        "谢谢" to "🙏", "生日快乐" to "🎂", "晚安" to "🌙", "开心" to "😊", "加油" to "💪",
        "抱抱" to "🤗", "好的" to "👌", "花" to "🌹", "咖啡" to "☕", "狗" to "🐶", "猫" to "🐱")
    val expansions = mapOf("brb" to "be right back", "omw" to "on my way", "idk" to "I don't know",
        "asap" to "as soon as possible", "ty" to "thank you", "btw" to "by the way",
        "imo" to "in my opinion", "fyi" to "for your information", "gn" to "good night",
        "gm" to "good morning", "np" to "no problem", "thx" to "thanks", "lmk" to "let me know")
    fun fuzzyKeys(code: String): Set<String> {
        val out = linkedSetOf<String>()
        for (c in "zcs") if (code.startsWith(c)) out.add(if (code.startsWith("${c}h"))
            code.removeRange(1,2) else c+"h"+code.drop(1))
        if (code.startsWith("l")) out.add("n"+code.drop(1))
        if (code.startsWith("n")) out.add("l"+code.drop(1))
        if (code.endsWith("ng")) out.add(code.dropLast(1))
        else if (code.endsWith("n")) out.add(code+"g")
        return out
    }

    fun convert(number: String, money: Boolean): String? {
        if (!number.matches(Regex("[0-9]{1,12}(\\.[0-9]{1,2})?"))) return null
        val digits = if (money) "零壹贰叁肆伍陆柒捌玖" else "零一二三四五六七八九"
        val units = if (money) listOf("","拾","佰","仟") else listOf("","十","百","千")
        val whole = number.substringBefore('.').toLong().toString()
        val s = StringBuilder()
        var zero = false
        whole.forEachIndexed { i, c ->
            val place = whole.lastIndex-i
            if (c != '0') {
                if (zero && s.isNotEmpty()) s.append('零')
                if (money || c!='1' || place%4!=1 || s.isNotEmpty()) s.append(digits[c-'0'])
                s.append(units[place%4])
                zero = false
            } else zero = true
            if (place > 0 && place%4==0 && whole.take(i+1).takeLast(4).any { it!='0' })
                s.append(if (place==8) "亿" else "万")
        }
        if (s.isEmpty()) s.append('零')
        val fraction = number.substringAfter('.', "")
        if (!money) return s.toString() + if (fraction.isEmpty()) "" else "点"+fraction.map { digits[it-'0'] }.joinToString("")
        val f = fraction.padEnd(2,'0')
        s.append("元")
        if (f=="00") s.append("整") else {
            if (f[0]!='0') s.append(digits[f[0]-'0']).append("角") else if (whole!="0") s.append("零")
            if (f[1]!='0') s.append(digits[f[1]-'0']).append("分")
        }
        return s.toString()
    }
}
