package app.dailyplate.android.domain

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class NutritionTest {
    @Test
    fun gramAmountsScalePerHundredGrams() {
        val result = Nutrients(calories = bd("250"), protein = bd("10"))
            .forQuantity(bd("150"), Basis.GRAMS)

        assertEquals(0, result.calories.compareTo(bd("375")))
        assertEquals(0, result.protein.compareTo(bd("15")))
    }

    @Test
    fun itemBasisScalesByFractionalCount() {
        val result = Nutrients(calories = bd("72.5"))
            .forQuantity(bd("1.5"), Basis.COUNT)

        assertEquals(bd("108.75"), result.calories)
    }

    @Test
    fun recipeNutritionUsesYieldRatherThanIngredientWeight() {
        val total = Nutrients(calories = bd("400"), protein = bd("20"))
        val perHundred = total.perHundredGrams(bd("200"))

        assertEquals(0, perHundred.calories.compareTo(bd("200")))
        assertEquals(0, perHundred.protein.compareTo(bd("10")))
    }

    private fun bd(value: String) = BigDecimal(value)
}
