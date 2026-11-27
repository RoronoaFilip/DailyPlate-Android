package app.dailyplate.android.domain

import java.math.BigDecimal

data class Food(
    val id: String,
    val name: String,
    val nutrients: Nutrients,
    val basis: Basis = Basis.GRAMS,
    val archived: Boolean = false,
) {
    init { require(name.isNotBlank()) { "Food name must not be blank." } }
}

data class RecipeDraft(
    val name: String,
    val yieldGrams: BigDecimal,
    val ingredients: List<Pair<Food, BigDecimal>>,
)

data class RecipeNutrition(val total: Nutrients, val perHundredGrams: Nutrients)

fun calculateRecipe(draft: RecipeDraft): RecipeNutrition {
    require(draft.name.isNotBlank()) { "Enter a recipe name." }
    require(draft.yieldGrams.signum() > 0) { "Recipe yield must be greater than zero." }
    require(draft.ingredients.isNotEmpty()) { "Add at least one ingredient." }
    val total = draft.ingredients.fold(Nutrients()) { sum, (food, amount) ->
        require(amount.signum() > 0) { "Ingredient amount must be greater than zero." }
        require(!food.archived) { "Archived foods cannot be recipe ingredients." }
        sum + food.nutrients.forQuantity(amount, food.basis)
    }
    return RecipeNutrition(total, total.perHundredGrams(draft.yieldGrams))
}
