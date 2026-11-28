package com.fintrack.app.core.util

import java.util.Locale
import kotlin.math.abs

/**
 * One money format for the whole app: "Ksh 1,234.50". Screens used to mix "%.2f", "%,.2f" and
 * "%,.0f", so the same amount looked different from screen to screen.
 *
 * @param signed prefix "+" for positive and "-" for negative amounts (transaction lists).
 */
fun formatMoney(amount: Double, currencySymbol: String, signed: Boolean = false): String {
    val number = String.format(Locale.getDefault(), "%,.2f", abs(amount))
    val sign = when {
        !signed -> if (amount < 0) "-" else ""
        amount > 0 -> "+"
        amount < 0 -> "-"
        else -> ""
    }
    return "$sign$currencySymbol $number"
}

/**
 * Keeps only what a money field accepts: digits and one decimal point, at most 2 decimals.
 * Thousands separators and spaces (e.g. pasted "1,500") are dropped instead of making the
 * amount fail to parse on save.
 */
fun sanitizeAmountInput(raw: String): String {
    val cleaned = StringBuilder()
    var seenDot = false
    var decimals = 0
    for (c in raw) {
        when {
            c.isDigit() -> {
                if (seenDot) {
                    if (decimals == 2) continue
                    decimals++
                }
                cleaned.append(c)
            }
            c == '.' && !seenDot -> {
                seenDot = true
                cleaned.append(c)
            }
        }
    }
    return cleaned.toString()
}

/**
 * An amount as an editable field value: "1500" / "1500.5", never "1500.0" or "1.0E7"
 * (what Double.toString() gives).
 */
fun amountForInput(amount: Double): String =
    java.math.BigDecimal.valueOf(amount).setScale(2, java.math.RoundingMode.HALF_UP)
        .stripTrailingZeros().toPlainString()

/**
 * Transaction notes as shown to the user. M-Pesa imports used to append "| Phone: 07…" to the
 * notes; that part is dropped here so older imports don't show phone numbers either.
 * Returns null when nothing is left.
 */
fun displayNotes(notes: String?): String? =
    notes
        ?.split(" | ")
        ?.filterNot { it.trim().startsWith("Phone:", ignoreCase = true) }
        ?.joinToString(" | ")
        ?.trim()
        ?.takeIf { it.isNotBlank() }
