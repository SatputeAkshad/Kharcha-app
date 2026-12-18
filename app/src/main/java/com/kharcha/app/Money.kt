package com.kharcha.app

import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

private val inFmt: NumberFormat = NumberFormat.getNumberInstance(Locale.forLanguageTag("en-IN")).apply {
    maximumFractionDigits = 2
    minimumFractionDigits = 0
}

/** Paise (signed) -> "₹1,25,000.50" */
fun rupees(paise: Long): String = "₹" + inFmt.format(BigDecimal(paise).movePointLeft(2))

fun rupeesAbs(paise: Long): String = rupees(kotlin.math.abs(paise))

/** "125.5" -> 12550 */
fun parsePaise(s: String): Long =
    if (s.isBlank()) 0L else BigDecimal(s).movePointRight(2).toLong()

/** Live keypad text -> grouped display, keeps a trailing dot and typed decimals. */
fun groupedInput(raw: String): String {
    val v = raw.ifEmpty { "0" }
    val dot = v.indexOf('.')
    val ip = if (dot < 0) v else v.substring(0, dot)
    val tail = if (dot < 0) "" else v.substring(dot)
    return inFmt.format(ip.toLong()) + tail
}
