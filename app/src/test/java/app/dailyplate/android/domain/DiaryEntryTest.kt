package app.dailyplate.android.domain

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class DiaryEntryTest {
    @Test
    fun loggedEntryKeepsFoodNutritionSnapshot() {
        val original = Food(id = "food-1", name = "Oats", nutrients = Nutrients(calories = BigDecimal("380")))
        val entry = DiaryEntry.fromFood("entry-1", "2026-11-27", "Breakfast", original, BigDecimal("50"))
        val edited = original.copy(nutrients = Nutrients(calories = BigDecimal("410")))

        assertEquals(0, entry.nutrients().calories.compareTo(BigDecimal("190")))
        assertEquals(BigDecimal("410"), edited.nutrients.calories)
        assertEquals(BigDecimal("190"), entry.snapshot.calories.multiply(entry.amount).divide(BigDecimal("100")))
    }
}
