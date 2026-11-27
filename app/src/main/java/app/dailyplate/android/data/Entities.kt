package app.dailyplate.android.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import app.dailyplate.android.domain.Nutrients

@Entity(tableName = "foods", indices = [Index(value = ["name"], unique = true)])
data class FoodEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
    val basis: String,
    val archived: Boolean = false,
    @Embedded(prefix = "n_") val nutrients: Nutrients,
)

@Entity(tableName = "recipes", indices = [Index(value = ["name"], unique = true)])
data class RecipeEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
    val yieldGrams: String,
    val archived: Boolean = false,
    @Embedded(prefix = "n_") val nutrientsPer100g: Nutrients,
)

@Entity(
    tableName = "recipe_ingredients",
    primaryKeys = ["recipeId", "position"],
    foreignKeys = [
        ForeignKey(entity = RecipeEntity::class, parentColumns = ["id"], childColumns = ["recipeId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = FoodEntity::class, parentColumns = ["id"], childColumns = ["foodId"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("foodId")],
)
data class RecipeIngredientEntity(
    val recipeId: String,
    val position: Int,
    val foodId: String,
    val amount: String,
)

data class RecipeWithIngredients(
    @Embedded val recipe: RecipeEntity,
    @Relation(parentColumn = "id", entityColumn = "recipeId")
    val ingredients: List<RecipeIngredientEntity>,
)

@Entity(tableName = "diary_entries", indices = [Index("date"), Index(value = ["date", "meal"])])
data class DiaryEntryEntity(
    @PrimaryKey val id: String,
    val date: String,
    val meal: String,
    val foodId: String?,
    val name: String,
    val amount: String,
    val basis: String,
    @Embedded(prefix = "snapshot_") val snapshot: Nutrients,
)

@Entity(tableName = "targets")
data class TargetEntity(@PrimaryKey val nutrient: String, val amount: String)
