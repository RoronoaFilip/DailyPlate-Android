package app.dailyplate.android.data

import app.dailyplate.android.domain.Basis
import app.dailyplate.android.domain.Food
import app.dailyplate.android.domain.Nutrients
import java.math.BigDecimal
import java.util.UUID

fun parseSeedFoods(csv: String): List<Food> {
    val rows = csv.removePrefix("\uFEFF").lineSequence().map(::parseCsvRow).toList()
    val headerIndex = rows.indexOfFirst { row -> row.firstOrNull()?.trim()?.equals("food_name", ignoreCase = true) == true }
    require(headerIndex >= 0) { "The starter food CSV has no food_name header." }
    val header = rows[headerIndex].map { it.trim().lowercase() }
    val columns = mapOf(
        "calories" to listOf("calories / 100g", "calories / 100 g"),
        "fat" to listOf("fat / 100g", "fat / 100 g"),
        "saturated_fat" to listOf("saturated_fat / 100g", "saturated_fat / 100 g"),
        "carbohydrates" to listOf("carbohydrates / 100g", "carbohydrates / 100 g"),
        "sugars" to listOf("sugars / 100g", "sugars / 100 g"),
        "protein" to listOf("protein / 100g", "protein / 100 g"),
        "fiber" to listOf("fiber / 100g", "fiber / 100 g"),
        "omega3" to listOf("omega-3 / 100g", "omega-3 / 100 g"),
        "omega6" to listOf("omega-6 / 100g", "omega-6 / 100 g"),
    ).mapValues { (_, aliases) -> header.indexOfFirst { it in aliases } }
    require(columns.values.all { it >= 0 }) { "The starter food CSV is missing a nutrient column." }

    return rows.drop(headerIndex + 1).mapNotNull { row ->
        val name = row.getOrNull(header.indexOf("food_name"))?.trim().orEmpty()
        if (name.isBlank() || name.equals("cocoa ice cream", true) || name.equals("vanilla ice cream", true)) return@mapNotNull null
        fun value(key: String): BigDecimal = row.getOrNull(columns.getValue(key))
            ?.trim()?.replace(',', '.')?.toBigDecimalOrNull() ?: BigDecimal.ZERO
        val nutrients = Nutrients(
            calories = value("calories"), fat = value("fat"), saturatedFat = value("saturated_fat"),
            carbohydrates = value("carbohydrates"), sugars = value("sugars"), protein = value("protein"),
            fiber = value("fiber"), omega3 = value("omega3"), omega6 = value("omega6"),
        )
        val stableId = UUID.nameUUIDFromBytes(name.trim().lowercase().toByteArray()).toString()
        Food("seed:$stableId", name, nutrients, Basis.GRAMS)
    }
}

internal fun parseCsvRow(line: String): List<String> {
    val cells = mutableListOf<String>()
    val value = StringBuilder()
    var quoted = false
    var index = 0
    while (index < line.length) {
        val char = line[index]
        when {
            char == '"' && quoted && line.getOrNull(index + 1) == '"' -> { value.append('"'); index++ }
            char == '"' -> quoted = !quoted
            char == ',' && !quoted -> { cells += value.toString(); value.clear() }
            else -> value.append(char)
        }
        index++
    }
    cells += value.toString()
    return cells
}
