package app.dailyplate.android.data

import app.dailyplate.android.domain.Basis
import app.dailyplate.android.domain.DiaryEntry
import app.dailyplate.android.domain.Food
import app.dailyplate.android.domain.Nutrients
import app.dailyplate.android.domain.RecipeDraft
import app.dailyplate.android.domain.calculateRecipe
import java.math.BigDecimal
import java.util.UUID

enum class ImportKind { FOODS, DIARY, RECIPES }

data class CsvInspection(
    val kind: ImportKind,
    val headers: List<String>,
    val records: List<List<String>>,
    val errors: List<String>,
    val invalidRows: Set<Int>,
) {
    val rowCount: Int get() = records.size
    val validCount: Int get() = rowCount - invalidRows.size
}

data class CsvImportResult(val added: Int, val skipped: Int, val errors: List<String>)

fun exportFoodsCsv(foods: List<FoodEntity>): String = buildString {
    appendLine("food_name,basis,calories,fat,saturated_fat,carbohydrates,sugars,protein,fiber,omega_3,omega_6")
    foods.filterNot { it.archived }.forEach { food ->
        val n = food.nutrients
        appendCsvRow(listOf(food.name, food.basis, n.calories, n.fat, n.saturatedFat, n.carbohydrates,
            n.sugars, n.protein, n.fiber, n.omega3, n.omega6))
    }
}

fun exportDiaryCsv(entries: List<DiaryEntryEntity>): String = buildString {
    appendLine("date,meal,food_name,grams_eaten,calories,protein,carbohydrates,fat,fiber,saturated_fat,sugars,omega_3,omega_6")
    entries.forEach { entry ->
        val amount = entry.amount.toBigDecimalOrNull() ?: BigDecimal.ZERO
        val nutrients = entry.snapshot.forQuantity(amount, Basis.parse(entry.basis))
        appendCsvRow(listOf(entry.date, entry.meal, entry.name, entry.amount,
            nutrients.calories.toDiaryCsvValue(), nutrients.protein.toDiaryCsvValue(),
            nutrients.carbohydrates.toDiaryCsvValue(), nutrients.fat.toDiaryCsvValue(),
            nutrients.fiber.toDiaryCsvValue(), nutrients.saturatedFat.toDiaryCsvValue(),
            nutrients.sugars.toDiaryCsvValue(), nutrients.omega3.toDiaryCsvValue(),
            nutrients.omega6.toDiaryCsvValue()))
    }
}

fun exportRecipesCsv(recipes: List<RecipeEntity>, ingredients: List<RecipeIngredientEntity>, foods: List<FoodEntity>): String = buildString {
    appendLine("recipe_name,yield_g,ingredient,amount,unit")
    val byId = foods.associateBy { it.id }
    recipes.filterNot { it.archived }.forEach { recipe ->
        ingredients.filter { it.recipeId == recipe.id }.forEach { ingredient ->
            byId[ingredient.foodId]?.let { food ->
                appendCsvRow(listOf(recipe.name, recipe.yieldGrams, food.name, ingredient.amount, Basis.parse(food.basis).unit))
            }
        }
    }
}

fun inspectCsv(text: String): CsvInspection {
    val rows = text.removePrefix("\uFEFF").lineSequence().filter { it.isNotBlank() }.map(::parseCsvRow).toList()
    require(rows.size >= 2) { "CSV needs a header and at least one data row." }
    val headerIndex = rows.indexOfFirst { row ->
        val keys = row.map(::key)
        keys.contains("foodname") && (keys.contains("amount") || keys.contains("gramseaten") || keys.contains("amountg"))
    }.takeIf { it >= 0 } ?: rows.indexOfFirst { row ->
        val keys = row.map(::key)
        keys.contains("foodname") && keys.any { it == "calories" || it == "calories100g" || it == "kcal" }
    }.takeIf { it >= 0 } ?: rows.indexOfFirst { row ->
        val keys = row.map(::key)
        keys.contains("recipename") && keys.contains("ingredient") && keys.any { it == "yieldg" || it == "yield" }
    }
    require(headerIndex >= 0) { "CSV header is not a supported food, diary, or recipe file." }

    val headers = rows[headerIndex].map(String::trim)
    val keys = headers.map(::key)
    val kind = when {
        keys.contains("recipename") -> ImportKind.RECIPES
        keys.contains("amount") || keys.contains("gramseaten") || keys.contains("amountg") -> ImportKind.DIARY
        else -> ImportKind.FOODS
    }
    val records = rows.drop(headerIndex + 1)
    val errors = mutableListOf<String>()
    val invalidRows = mutableSetOf<Int>()
    records.forEachIndexed { index, cells ->
        val rowNumber = headerIndex + index + 2
        fun field(vararg names: String) = cells.getOrNull(keys.indexOfFirst { it in names.map(::key) })?.trim().orEmpty()
        val problem = when (kind) {
            ImportKind.FOODS -> {
                val name = field("food_name", "name", "food")
                val calorieIndex = keys.indexOfFirst { it in setOf("calories", "calories100g", "kcal", "energy") }
                if (name.isBlank()) "Food name is blank"
                else if (calorieIndex < 0 || cells.getOrNull(calorieIndex)?.toBigDecimalOrNull() == null) "Calories are missing or invalid"
                else if (keys.indices.any { column ->
                    val nutrientKey = keys[column]
                    val isNutrient = nutrientKey in setOf("calories", "calories100g", "kcal", "energy", "fat", "fat100g", "saturatedfat", "saturatedfat100g", "carbohydrates", "carbohydrates100g", "carbs", "carbs100g", "sugars", "sugars100g", "sugar", "protein", "protein100g", "fiber", "fiber100g", "fibre", "omega3", "omega3100g", "omega6", "omega6100g")
                    val value = cells.getOrNull(column)?.trim().orEmpty()
                    isNutrient && value.isNotEmpty() && (value.replace(',', '.').toBigDecimalOrNull()?.signum() ?: -1) < 0
                }) "Nutrient values must be valid numbers greater than or equal to zero"
                else if (keys.indexOfFirst { it in setOf("basis", "per", "unitbasis", "nutrientsper", "servingbasis") }
                    .let { it >= 0 && cells.getOrNull(it)?.isNotBlank() == true && !isKnownBasis(cells[it]) }) "Unknown food basis"
                else null
            }
            ImportKind.DIARY -> {
                val name = field("food_name", "name", "food")
                val amount = field("grams_eaten", "grams", "amount", "amount_g", "quantity").toBigDecimalOrNull()
                val meal = field("meal", "time", "meal_type")
                val date = field("date", "diary_date")
                if (name.isBlank()) "Food name is blank"
                else if (amount == null || amount.signum() <= 0) "Amount must be greater than zero"
                else if (meal.isBlank()) "Meal is missing"
                else if (DiaryEntry.meals.none { it.equals(meal, ignoreCase = true) || (meal.equals("snack", true) && it == "Snacks") }) "Unknown meal: $meal"
                else if (date.isNotBlank() && runCatching { java.time.LocalDate.parse(date) }.isFailure) "Date must use YYYY-MM-DD"
                else null
            }
            ImportKind.RECIPES -> {
                val name = field("recipe_name", "recipe")
                val ingredient = field("ingredient", "food_name", "food")
                val amount = field("amount", "amount_g", "quantity").toBigDecimalOrNull()
                val yield = field("yield_g", "yield").toBigDecimalOrNull()
                if (name.isBlank() || ingredient.isBlank()) "Recipe name or ingredient is blank"
                else if (amount == null || amount.signum() <= 0 || yield == null || yield.signum() <= 0) "Ingredient amount and yield must be greater than zero"
                else null
            }
        }
        if (problem != null) {
            invalidRows += index
            errors += "Row $rowNumber: $problem"
        }
    }
    return CsvInspection(kind, headers, records, errors, invalidRows)
}

suspend fun importCsv(repository: DailyPlateRepository, text: String, fallbackDate: String): CsvImportResult {
    val preview = inspectCsv(text)
    val keys = preview.headers.map(::key)
    fun field(cells: List<String>, vararg names: String): String {
        val index = keys.indexOfFirst { key(it) in names.map(::key) }
        return cells.getOrNull(index)?.trim().orEmpty()
    }
    var added = 0
    var skipped = preview.invalidRows.size
    val extraErrors = mutableListOf<String>()

    when (preview.kind) {
        ImportKind.FOODS -> preview.records.forEachIndexed { index, row ->
            if (index in preview.invalidRows) return@forEachIndexed
            val name = field(row, "food_name", "name", "food")
            val nutrients = Nutrients(
                calories = decimalField(row, keys, "calories", "calories / 100g", "kcal", "energy"),
                fat = decimalField(row, keys, "fat", "fat / 100g"),
                saturatedFat = decimalField(row, keys, "saturated_fat", "saturated fat", "saturated fat / 100g"),
                carbohydrates = decimalField(row, keys, "carbohydrates", "carbs", "carbohydrates / 100g", "carbs / 100g"),
                sugars = decimalField(row, keys, "sugars", "sugar", "sugars / 100g"),
                protein = decimalField(row, keys, "protein", "proteins", "protein / 100g"),
                fiber = decimalField(row, keys, "fiber", "fibre", "dietary fiber", "fiber / 100g"),
                omega3 = decimalField(row, keys, "omega_3", "omega-3", "omega-3 / 100g"),
                omega6 = decimalField(row, keys, "omega_6", "omega-6", "omega-6 / 100g"),
            )
            val basisIndex = keys.indexOfFirst { it in setOf("basis", "per", "unitbasis", "nutrientsper", "servingbasis") }
            val basis = Basis.parse(row.getOrNull(basisIndex))
            val entity = FoodEntity(UUID.randomUUID().toString(), name, basis.csvValue, nutrients = nutrients)
            if (repository.addFoodIfMissing(entity)) added++ else skipped++
        }
        ImportKind.DIARY -> preview.records.forEachIndexed { index, row ->
            if (index in preview.invalidRows) return@forEachIndexed
            val name = field(row, "food_name", "name", "food")
            val amountText = field(row, "grams_eaten", "grams", "amount", "amount_g", "quantity")
            val amount = amountText.toBigDecimal()
            val mealText = field(row, "meal", "time", "meal_type")
            val meal = DiaryEntry.meals.firstOrNull { it.equals(mealText, true) }
                ?: if (mealText.equals("snack", true)) "Snacks" else mealText
            val food = repository.findFood(name)
            val recipe = if (food == null) repository.findRecipe(name) else null
            if (food == null && recipe == null) { skipped++; extraErrors += "Unknown catalogue item: $name"; return@forEachIndexed }
            val basis = if (food != null) Basis.parse(food.basis) else Basis.GRAMS
            val currentNutrients = food?.nutrients ?: recipe!!.recipe.nutrientsPer100g
            val snapshot = importDiarySnapshot(row, keys, currentNutrients, amount, basis)
            val date = field(row, "date", "diary_date").ifBlank { fallbackDate }
            val stable = "$date|$meal|${food?.id ?: recipe!!.recipe.id}|$amount|$index"
            val id = UUID.nameUUIDFromBytes(stable.toByteArray()).toString()
            repository.saveEntry(DiaryEntryEntity(id, date, meal, food?.id ?: recipe!!.recipe.id, name, amount.toPlainString(), basis.csvValue, snapshot))
            added++
        }
        ImportKind.RECIPES -> {
            val groups = preview.records.withIndex()
                .groupBy { field(it.value, "recipe_name", "recipe").trim().lowercase() }
            groups.values.forEach { rows ->
                if (rows.any { it.index in preview.invalidRows }) { skipped += rows.size; return@forEach }
                val first = rows.first().value
                val recipeName = field(first, "recipe_name", "recipe").trim()
                if (repository.findRecipe(recipeName) != null) { skipped += rows.size; return@forEach }
                val yield = field(first, "yield_g", "yield").toBigDecimal()
                var missingIngredient = false
                val mapped = rows.mapNotNull { item ->
                    val row = item.value
                    val ingredientName = field(row, "ingredient", "food_name", "food")
                    val food = repository.findFood(ingredientName)
                    val amount = field(row, "amount", "amount_g", "quantity").toBigDecimalOrNull()
                    if (food == null || amount == null) {
                        missingIngredient = true
                        extraErrors += "Recipe $recipeName has an unknown ingredient: $ingredientName"
                        null
                    } else food.toDomain() to amount
                }
                if (missingIngredient) { skipped += rows.size; return@forEach }
                runCatching { calculateRecipe(RecipeDraft(recipeName, yield, mapped)) }
                    .onSuccess { result ->
                        val id = UUID.randomUUID().toString()
                        val inserted = repository.addRecipeIfMissing(
                            RecipeEntity(id, recipeName, yield.toPlainString(), nutrientsPer100g = result.perHundredGrams),
                            mapped.mapIndexed { i, pair -> RecipeIngredientEntity(id, i, pair.first.id, pair.second.toPlainString()) },
                        )
                        if (inserted) added++ else skipped += rows.size
                    }.onFailure { error -> skipped += rows.size; extraErrors += "Recipe $recipeName: ${error.message}" }
            }
        }
    }
    return CsvImportResult(added, skipped, preview.errors + extraErrors)
}

private fun importDiarySnapshot(row: List<String>, keys: List<String>, current: Nutrients, amount: BigDecimal, basis: Basis): Nutrients {
    fun snapshotValue(vararg aliases: String): BigDecimal? {
        val index = keys.indexOfFirst { it in aliases.map(::key) }
        val total = row.getOrNull(index)?.toBigDecimalOrNull() ?: return null
        return when (basis) {
            Basis.COUNT -> total.divide(amount, 12, java.math.RoundingMode.HALF_UP)
            Basis.GRAMS -> total.multiply(BigDecimal("100")).divide(amount, 12, java.math.RoundingMode.HALF_UP)
        }
    }
    return current.copy(
        calories = snapshotValue("calories") ?: current.calories,
        protein = snapshotValue("protein") ?: current.protein,
        carbohydrates = snapshotValue("carbohydrates") ?: current.carbohydrates,
        fat = snapshotValue("fat") ?: current.fat,
        fiber = snapshotValue("fiber", "fibre") ?: current.fiber,
        saturatedFat = snapshotValue("saturated_fat", "saturated fat") ?: current.saturatedFat,
        sugars = snapshotValue("sugars", "sugar") ?: current.sugars,
        omega3 = snapshotValue("omega_3", "omega-3") ?: current.omega3,
        omega6 = snapshotValue("omega_6", "omega-6") ?: current.omega6,
    )
}

private fun isKnownBasis(value: String): Boolean = value.trim().lowercase() in
    setOf("g", "gram", "grams", "100g", "100grams", "per100g", "per100grams", "weight", "count", "percount", "item", "items", "peritem", "each", "piece", "pieces", "pcs", "pc", "unit", "units", "quantity", "qty", "serving", "perserving")

private fun decimalField(row: List<String>, keys: List<String>, vararg names: String): BigDecimal {
    val index = keys.indexOfFirst { it in names.map(::key) }
    return row.getOrNull(index)?.trim()?.replace(',', '.')?.toBigDecimalOrNull() ?: BigDecimal.ZERO
}

private fun key(value: String) = value.trim().lowercase().filter(Char::isLetterOrDigit)

private fun BigDecimal.toDiaryCsvValue(): String {
    val normalized = stripTrailingZeros()
    return (if (normalized.scale() < 1) normalized.setScale(1) else normalized).toPlainString()
}

private fun StringBuilder.appendCsvRow(values: List<Any>) {
    append(values.joinToString(",") { value ->
        val text = value.toString()
        if (text.any { it == ',' || it == '"' || it == '\n' }) "\"${text.replace("\"", "\"\"")}\"" else text
    })
    append('\n')
}
