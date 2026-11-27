package app.dailyplate.android.data

import app.dailyplate.android.domain.Nutrients
import app.dailyplate.android.domain.DiaryEntry
import app.dailyplate.android.domain.Basis
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class CsvExchangeTest {
    @Test
    fun foodExportUsesDesktopCatalogueHeaders() {
        val csv = exportFoodsCsv(listOf(FoodEntity(
            "oats", "Oats", "g", nutrients = Nutrients(calories = BigDecimal("380"), protein = BigDecimal("13")),
        )))

        assertEquals("food_name,basis,calories,fat,saturated_fat,carbohydrates,sugars,protein,fiber,omega_3,omega_6", csv.lineSequence().first())
        assertEquals("Oats,g,380,0,0,0,0,13,0,0,0", csv.lineSequence().filter(String::isNotBlank).last())
    }

    @Test
    fun previewRecognizesDesktopDiaryHeadersAndReportsBadRows() {
        val preview = inspectCsv("date,meal,food_name,grams_eaten,calories,protein,carbohydrates,fat,fiber\n2026-11-27,Breakfast,Oats,50,190,6.5,34,3.5,5")

        assertEquals(ImportKind.DIARY, preview.kind)
        assertEquals(1, preview.rowCount)
        assertEquals(emptyList<String>(), preview.errors)
    }

    @Test
    fun previewFlagsRowsWithInvalidAmountsBeforeImport() {
        val preview = inspectCsv("food_name,grams_eaten,meal\nOats,0,Breakfast")

        assertEquals(0, preview.validCount)
        assertEquals(1, preview.errors.size)
    }

    @Test
    fun previewRecognizesPerHundredGramDesktopNutrientHeaders() {
        val preview = inspectCsv(
            "food_name,calories / 100g,fat / 100g,saturated_fat / 100g,carbohydrates / 100g,sugars / 100g,protein / 100g,fiber / 100g,omega-3 / 100g,omega-6 / 100g\n" +
                "Oats,380,7,1,60,1,13,10,0.1,0.2",
        )

        assertEquals(1, preview.validCount)
        assertEquals(emptyList<String>(), preview.errors)
    }

    @Test
    fun previewRejectsUnknownFoodBasisInsteadOfAssumingGrams() {
        val preview = inspectCsv("food_name,basis,calories\nOats,handful,380")

        assertEquals(0, preview.validCount)
        assertEquals(listOf("Row 2: Unknown food basis"), preview.errors)
    }

    @Test
    fun diaryExportIncludesAllSnapshotNutrientsAsConsumedTotals() {
        val entry = DiaryEntry(
            id = "entry", date = "2026-11-27", meal = "Breakfast", foodId = "food", name = "Oats",
            amount = BigDecimal("50"), basis = Basis.GRAMS,
            snapshot = Nutrients(
                calories = BigDecimal("380"), fat = BigDecimal("7"), saturatedFat = BigDecimal("1"),
                carbohydrates = BigDecimal("60"), sugars = BigDecimal("2"), protein = BigDecimal("13"),
                fiber = BigDecimal("10"), omega3 = BigDecimal("0.1"), omega6 = BigDecimal("0.2"),
            ),
        )
        val csv = exportDiaryCsv(listOf(DiaryEntryEntity(
            entry.id, entry.date, entry.meal, entry.foodId, entry.name, entry.amount.toPlainString(), entry.basis.csvValue, entry.snapshot,
        )))

        assertEquals(
            "date,meal,food_name,grams_eaten,calories,protein,carbohydrates,fat,fiber,saturated_fat,sugars,omega_3,omega_6",
            csv.lineSequence().first(),
        )
        assertEquals("2026-11-27,Breakfast,Oats,50,190.0,6.5,30.0,3.5,5.0,0.5,1.0,0.05,0.1", csv.lineSequence().last())
    }
}
