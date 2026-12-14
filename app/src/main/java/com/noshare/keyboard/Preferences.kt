package com.noshare.keyboard

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import kotlin.math.roundToInt

class Preferences(private val context: Context) {
    private val store = context.getSharedPreferences("keyboard", Context.MODE_PRIVATE)
    fun flag(key: String, initial: Boolean = false) = store.getBoolean(key, initial)
    fun save(key: String, value: Boolean) = store.edit().putBoolean(key,value).apply()
    fun number(key: String, initial: Int) = store.getInt(key,initial)
    fun save(key: String, value: Int) = store.edit().putInt(key,value).apply()
    val colorScheme get() = number("scheme",0)
    val keyboardColors get() = Palette(dark,colorScheme)
    private val flags = setOf("systemTheme","dark","digits","english","remember","fuzzy","mix","emojiHints",
        "spell","capital","autoSpace","vertical","swipeDelete","period","rime","sound","vibration","swipeSymbols",
        "hideTools","follow","rightDigits","pair","compactHints")
    private val limits = mapOf("mode" to 0..4,"hand" to 0..2,"width" to 70..100,"limit" to 8..200,
        "height" to 80..125,"gap" to 1..4,"radius" to 0..20,"step" to 6..13,"scheme" to 0..4,
        "font" to 0..2,"opacity" to 55..100)
    fun exportSettings() = org.json.JSONObject(store.all.filterKeys { it in flags || it in limits })
    fun restoreSettings(json: org.json.JSONObject) {
        val editor = store.edit()
        for (name in flags) if (json.has(name)) editor.putBoolean(name,json.getBoolean(name)) else editor.remove(name)
        for ((name,range) in limits) if (json.has(name)) {
            val value = json.getInt(name)
            require(value in range)
            editor.putInt(name,value)
        } else editor.remove(name)
        editor.apply()
    }
    var mode: Mode
        get() = Mode.entries.getOrNull(number("mode",0)) ?: Mode.PINYIN
        set(value) = save("mode",value.ordinal)
    var phrases: List<String>
        get() = store.getString("phrases","").orEmpty().lines().filter { it.isNotBlank() }
        set(value) = store.edit().putString("phrases",value.joinToString("\n")).apply()
    fun stars(key: String) = store.getStringSet(key, emptySet()).orEmpty().toSet()
    fun star(key: String, value: String): Boolean {
        val old = stars(key)
        store.edit().putStringSet(key, if (value in old) old-value else old+value).apply()
        return value !in old
    }
    var dark: Boolean
        get() = if (flag("systemTheme")) (context.resources.configuration.uiMode and 48) == 32
            else store.getBoolean("dark", false)
        set(value) = store.edit().putBoolean("dark", value).apply()
    var rime: Boolean
        get() = store.getBoolean("rime", true)
        set(value) = store.edit().putBoolean("rime", value).apply()
    var sound: Boolean
        get() = store.getBoolean("sound", false)
        set(value) = store.edit().putBoolean("sound", value).apply()
    var vibration: Boolean
        get() = store.getBoolean("vibration", false)
        set(value) = store.edit().putBoolean("vibration", value).apply()
    var height: Int
        get() = store.getInt("height", 100).coerceIn(80, 125)
        set(value) = store.edit().putInt("height", value.coerceIn(80, 125)).apply()
}

class Palette(val dark: Boolean, private val scheme: Int = 0) {
    private fun shade(vararg pairs: String) = Color.parseColor(pairs[scheme*2 + if (dark) 1 else 0])
    private fun pick(day: String, night: String) = Color.parseColor(if (dark) night else day)
    val page = pick("#F3F6F5", "#101716")
    val board = shade("#EDEFF3","#141D1C","#E2ECFA","#111C30","#F3E6EB","#2F1B27","#E1EFE8","#102822","#F7EDDC","#261D14")
    val card = pick("#FFFFFF", "#212C2B")
    val key = shade("#FFFFFF","#33413F","#F9FCFF","#273C5B","#FFFAFC","#513347","#FAFFFD","#25493E","#FFFCF7","#493729")
    val special = shade("#DDE0E7","#23302F","#C9DBF6","#1A2D46","#EACEDB","#402338","#C8E4D7","#1A392F","#ECD8B9","#35281F")
    val legend = shade("#18191B","#F0F8F6","#142E51","#E8F1FF","#501A32","#FFEAF4","#113D30","#DEFDF1","#482B12","#FFF1DD")
    val hint = pick("#96999F", "#ACBDBB")
    val tool = pick("#606369", "#C7D4D3")
    val ink = pick("#142D29", "#F0F8F6")
    val muted = pick("#526965", "#ABC2BC")
    val accent = pick("#006B58", "#83E5C6")
    val onAccent = pick("#FFFFFF", "#00382D")
    val soft = pick("#D5F5E9", "#17453A")
    val line = pick("#E3EBE8", "#344541")
}

fun Context.dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()
fun Context.rounded(color: Int, radius: Int) = GradientDrawable().apply {
    cornerRadius = dp(radius).toFloat()
    setColor(color)
}
fun Context.pressable(color: Int, radius: Int) = RippleDrawable(
    ColorStateList.valueOf(0x5066BBAA), rounded(color, radius), rounded(Color.WHITE, radius)
)
