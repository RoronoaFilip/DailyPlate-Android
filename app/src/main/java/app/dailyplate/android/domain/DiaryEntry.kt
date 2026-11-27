package app.dailyplate.android.domain

import java.math.BigDecimal

data class DiaryEntry(
    val id: String,
    val date: String,
    val meal: String,
    val foodId: String?,
    val name: String,
    val amount: BigDecimal,
    val basis: Basis,
    val snapshot: Nutrients,
) {
    fun nutrients() = snapshot.forQuantity(amount, basis)

    companion object {
        val meals = listOf("Breakfast", "Lunch", "Dinner", "Snacks")

        fun fromFood(id: String, date: String, meal: String, food: Food, amount: BigDecimal) = DiaryEntry(
            id = id,
            date = date,
            meal = meal,
            foodId = food.id,
            name = food.name,
            amount = amount,
            basis = food.basis,
            snapshot = food.nutrients,
        )
    }
}
