package app.dailyplate.android.domain

import java.math.BigDecimal
import java.math.RoundingMode

enum class Basis(val csvValue: String, val unit: String) {
    GRAMS("g", "g"), COUNT("count", "pcs");

    companion object {
        fun parse(value: String?): Basis = when (value?.trim()?.lowercase()) {
            "count", "percount", "item", "items", "per item", "peritem", "each", "piece", "pieces", "pcs", "pc", "unit", "units", "quantity", "qty", "serving", "perserving" -> COUNT
            else -> GRAMS
        }
    }
}

data class Nutrients(
    val calories: BigDecimal = ZERO,
    val fat: BigDecimal = ZERO,
    val saturatedFat: BigDecimal = ZERO,
    val carbohydrates: BigDecimal = ZERO,
    val sugars: BigDecimal = ZERO,
    val protein: BigDecimal = ZERO,
    val fiber: BigDecimal = ZERO,
    val omega3: BigDecimal = ZERO,
    val omega6: BigDecimal = ZERO,
) {
    operator fun plus(other: Nutrients) = Nutrients(
        calories + other.calories,
        fat + other.fat,
        saturatedFat + other.saturatedFat,
        carbohydrates + other.carbohydrates,
        sugars + other.sugars,
        protein + other.protein,
        fiber + other.fiber,
        omega3 + other.omega3,
        omega6 + other.omega6,
    )

    operator fun times(multiplier: BigDecimal) = Nutrients(
        calories * multiplier,
        fat * multiplier,
        saturatedFat * multiplier,
        carbohydrates * multiplier,
        sugars * multiplier,
        protein * multiplier,
        fiber * multiplier,
        omega3 * multiplier,
        omega6 * multiplier,
    )

    fun forQuantity(amount: BigDecimal, basis: Basis): Nutrients {
        require(amount.signum() >= 0) { "Amount must be zero or greater." }
        return when (basis) {
            Basis.COUNT -> this * amount
            Basis.GRAMS -> this * amount.divide(HUNDRED)
        }
    }

    fun perHundredGrams(yieldGrams: BigDecimal): Nutrients {
        require(yieldGrams.signum() > 0) { "Recipe yield must be greater than zero." }
        return this * HUNDRED.divide(yieldGrams, 16, RoundingMode.HALF_UP)
    }

    companion object {
        val ZERO = BigDecimal.ZERO
        private val HUNDRED = BigDecimal("100")
    }
}
