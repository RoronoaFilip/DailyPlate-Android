package app.dailyplate.android.domain

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class RecipeTest {
    @Test
    fun recipeTotalAndPerHundredUseExplicitYield() {
        val oats = Food("oats", "Oats", Nutrients(calories = BigDecimal("380")))
        val recipe = calculateRecipe(
            RecipeDraft("Porridge", BigDecimal("200"), listOf(oats to BigDecimal("100"))),
        )

        assertEquals(BigDecimal("380"), recipe.total.calories)
        assertEquals(0, recipe.perHundredGrams.calories.compareTo(BigDecimal("190")))
    }
}
