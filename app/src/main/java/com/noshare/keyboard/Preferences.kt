package com.noshare.keyboard

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import kotlin.math.roundToInt

class Preferences(context: Context) {
    private val store = context.getSharedPreferences("keyboard", Context.MODE_PRIVATE)
    var dark: Boolean
        get() = store.getBoolean("dark", false)
        set(value) = store.edit().putBoolean("dark", value).apply()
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

class Palette(val dark: Boolean) {
    private fun pick(day: String, night: String) = Color.parseColor(if (dark) night else day)
    val page = pick("#F3F6F5", "#101716")
    val board = pick("#E3EAE8", "#141D1C")
    val card = pick("#FFFFFF", "#212C2B")
    val key = pick("#FFFFFF", "#33413F")
    val special = pick("#CDDAD7", "#23302F")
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
