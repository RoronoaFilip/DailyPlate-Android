package app.dailyplate.android.data

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeedFoodParserTest {
    @Test
    fun findsDesktopSeedHeaderAndReadsNutrients() {
        val csv = """cover row
            another cover row
            third cover row
            fourth cover row
            food_name,grams_eaten (all meals),calories / 100g,fat / 100g,saturated_fat / 100g,carbohydrates / 100g,sugars / 100g,protein / 100g,fiber / 100g,omega-3 / 100g,omega-6 / 100g
            "Test oats",0,380,7,1,68,1,13,10,0.1,2
        """.trimIndent()

        val foods = parseSeedFoods(csv)

        assertEquals(1, foods.size)
        assertEquals("Test oats", foods.single().name)
        assertEquals(BigDecimal("380"), foods.single().nutrients.calories)
        assertEquals(BigDecimal("13"), foods.single().nutrients.protein)
        assertTrue(foods.single().id.startsWith("seed:"))
        assertEquals(foods.single().id, parseSeedFoods(csv).single().id)
    }
}
