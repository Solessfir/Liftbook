package app.liftbook.ui.workout

import app.liftbook.data.model.Equipment
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormatSymbols
import java.util.Locale

/** 100000 g -> "100", 62500 g -> "62.5", or "62,5" where the language uses a comma. Display only. */
fun formatKg(grams: Int, locale: Locale = Locale.getDefault()): String =
    BigDecimal(grams).movePointLeft(3).stripTrailingZeros().toPlainString()
        .replace('.', DecimalFormatSymbols.getInstance(locale).decimalSeparator)

/** Typed kilograms (either decimal separator) to grams, or null if it isn't a non-negative number. */
fun parseKg(text: String): Int? {
    val value = text.trim().replace(',', '.').toBigDecimalOrNull() ?: return null
    if (value.signum() < 0) return null
    return value.movePointRight(3).setScale(0, RoundingMode.HALF_UP).toInt()
}

data class SetValues(val weightGrams: Int, val reps: Int)

/** "60 × 8, 62.5 × 7, 6": the weight is repeated only when it changes. */
fun setsSummary(sets: List<SetValues>): String = buildString {
    var weight: Int? = null
    for (s in sets) {
        if (isNotEmpty()) append(", ")
        if (s.weightGrams != weight) append(formatKg(s.weightGrams)).append(" × ")
        append(s.reps)
        weight = s.weightGrams
    }
}

/** Empty bar for the plate hint, or null when the equipment isn't a loaded bar. */
fun barGrams(equipment: Equipment): Int? = when (equipment) {
    Equipment.Barbell -> 20_000
    Equipment.EzBar -> 10_000
    else -> null
}

// No 25 kg plates by default: the first logged session loaded 80 kg bench as 20 + 10 a side.
val DefaultPlatesGrams = listOf(20_000, 15_000, 10_000, 5_000, 2_500, 1_250)

/**
 * Plates per side for [weightGrams] on a [barGrams] bar, greedy from the heaviest: "20 + 20".
 * Prefixed with "≈" when the plates can't make the weight exactly; null at or below the bar.
 */
fun platesPerSide(weightGrams: Int, barGrams: Int, plates: List<Int> = DefaultPlatesGrams): String? {
    if (weightGrams <= barGrams) return null
    var side = (weightGrams - barGrams) / 2
    val exact = (weightGrams - barGrams) % 2 == 0
    val used = ArrayList<Int>()
    for (p in plates.sortedDescending()) {
        while (side >= p) {
            used += p
            side -= p
        }
    }
    if (used.isEmpty()) return null
    val text = used.joinToString(" + ") { formatKg(it) }
    return if (exact && side == 0) text else "≈ $text"
}
