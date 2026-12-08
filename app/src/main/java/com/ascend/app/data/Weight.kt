package com.ascend.app.data

import kotlin.math.roundToInt

/** Converts between stored kilograms / centimetres and what the player sees. */
object Weight {
    const val LB_PER_KG = 2.20462
    const val CM_PER_IN = 2.54

    fun unit(p: Profile) = if (p.units == Units.IMPERIAL) "lb" else "kg"
    fun show(p: Profile, kg: Double) = if (p.units == Units.IMPERIAL) kg * LB_PER_KG else kg
    fun toKg(p: Profile, v: Double) = if (p.units == Units.IMPERIAL) v / LB_PER_KG else v
    fun num(p: Profile, kg: Double): String {
        val v = (show(p, kg) * 10).roundToInt() / 10.0
        return if (v % 1.0 == 0.0) v.toInt().toString() else v.toString()
    }
    fun fmt(p: Profile, kg: Double) = "${num(p, kg)} ${unit(p)}"

    fun heightText(p: Profile): String? {
        val cm = p.heightCm ?: return null
        return if (p.units == Units.IMPERIAL) {
            val inches = (cm / CM_PER_IN).roundToInt()
            "${inches / 12}′${inches % 12}″"
        } else "${cm.roundToInt()} cm"
    }

    /** Parses what the player typed ("176.4", "176,4"); null if it isn't a sensible weight. */
    fun parse(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it in 20.0..1000.0 }
}
