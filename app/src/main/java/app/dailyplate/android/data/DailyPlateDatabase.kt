package app.dailyplate.android.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.withTransaction
import app.dailyplate.android.domain.Basis
import app.dailyplate.android.domain.Food
import app.dailyplate.android.domain.Nutrients
import java.math.BigDecimal

class DecimalConverters {
    @TypeConverter fun fromDecimal(value: BigDecimal?): String? = value?.toPlainString()
    @TypeConverter fun toDecimal(value: String?): BigDecimal? = value?.toBigDecimalOrNull()
}

@Database(
    entities = [FoodEntity::class, RecipeEntity::class, RecipeIngredientEntity::class, DiaryEntryEntity::class, TargetEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(DecimalConverters::class)
abstract class DailyPlateDatabase : RoomDatabase() {
    abstract fun foods(): FoodDao
    abstract fun diary(): DiaryDao
    abstract fun recipes(): RecipeDao
    abstract fun targets(): TargetDao

    companion object {
        @Volatile private var instance: DailyPlateDatabase? = null

        fun get(context: Context): DailyPlateDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, DailyPlateDatabase::class.java, "daily_plate.db")
                .build().also { instance = it }
        }
    }
}

class DailyPlateRepository(private val database: DailyPlateDatabase) {
    fun foods() = database.foods().observeActive()
    fun searchFoods(term: String) = database.foods().search(term)
    fun diary(date: String) = database.diary().observeDay(date)
    fun diaryDates() = database.diary().observeDates()
    fun recipes() = database.recipes().observeActive()
    fun targets() = database.targets().observeAll()

    suspend fun saveFood(food: FoodEntity) = database.foods().save(food)
    suspend fun findFood(name: String) = database.foods().findByName(name)
    suspend fun allFoods() = database.foods().getAllOnce()
    suspend fun allDiaryEntries() = database.diary().getAllOnce()
    suspend fun allRecipes() = database.recipes().getAllOnce()
    suspend fun allRecipeIngredients() = database.recipes().getAllIngredients()
    suspend fun findRecipe(name: String) = database.recipes().findByName(name)
    suspend fun addFoodIfMissing(food: FoodEntity): Boolean {
        if (database.foods().findByName(food.name) != null) return false
        database.foods().save(food)
        return true
    }
    suspend fun archiveFood(id: String) = database.foods().archive(id)
    suspend fun saveEntry(entry: DiaryEntryEntity) = database.diary().save(entry)
    suspend fun deleteEntry(id: String) = database.diary().delete(id)
    suspend fun saveRecipe(recipe: RecipeEntity, ingredients: List<RecipeIngredientEntity>) = database.withTransaction {
        database.recipes().save(recipe)
        database.recipes().clearIngredients(recipe.id)
        if (ingredients.isNotEmpty()) database.recipes().insertIngredients(ingredients)
    }
    suspend fun addRecipeIfMissing(recipe: RecipeEntity, ingredients: List<RecipeIngredientEntity>): Boolean = database.withTransaction {
        if (database.recipes().findByName(recipe.name) != null) false else {
            database.recipes().save(recipe)
            if (ingredients.isNotEmpty()) database.recipes().insertIngredients(ingredients)
            true
        }
    }
    suspend fun saveTarget(target: TargetEntity) = database.targets().save(target)
    suspend fun deleteTarget(nutrient: String) = database.targets().delete(nutrient)

    suspend fun seedFromAssets(context: Context) {
        if (database.foods().getAllOnce().isNotEmpty()) return
        val foods = context.assets.open("food_macros_seed.csv").bufferedReader().use { parseSeedFoods(it.readText()) }
        database.foods().insertSeedFoods(foods.map(Food::toEntity))
    }
}

fun FoodEntity.toDomain() = Food(id, name, nutrients, Basis.parse(basis), archived)

fun Food.toEntity() = FoodEntity(id, name, basis.csvValue, archived, nutrients)
