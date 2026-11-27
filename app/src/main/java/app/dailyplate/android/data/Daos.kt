package app.dailyplate.android.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface FoodDao {
    @Query("SELECT * FROM foods WHERE archived = 0 ORDER BY name COLLATE NOCASE")
    fun observeActive(): Flow<List<FoodEntity>>

    @Query("SELECT * FROM foods WHERE archived = 0 AND name LIKE '%' || :term || '%' COLLATE NOCASE ORDER BY name COLLATE NOCASE")
    fun search(term: String): Flow<List<FoodEntity>>

    @Query("SELECT * FROM foods WHERE id = :id")
    suspend fun get(id: String): FoodEntity?

    @Query("SELECT * FROM foods WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findByName(name: String): FoodEntity?

    @Query("SELECT * FROM foods ORDER BY name COLLATE NOCASE")
    suspend fun getAllOnce(): List<FoodEntity>

    @Upsert
    suspend fun save(food: FoodEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSeedFoods(foods: List<FoodEntity>): List<Long>

    @Query("UPDATE foods SET archived = 1 WHERE id = :id")
    suspend fun archive(id: String)
}

@Dao
interface DiaryDao {
    @Query("SELECT * FROM diary_entries ORDER BY date, meal, rowid")
    suspend fun getAllOnce(): List<DiaryEntryEntity>

    @Query("SELECT * FROM diary_entries WHERE date = :date ORDER BY CASE meal WHEN 'Breakfast' THEN 0 WHEN 'Lunch' THEN 1 WHEN 'Dinner' THEN 2 ELSE 3 END, rowid")
    fun observeDay(date: String): Flow<List<DiaryEntryEntity>>

    @Query("SELECT DISTINCT date FROM diary_entries ORDER BY date DESC")
    fun observeDates(): Flow<List<String>>

    @Query("SELECT * FROM diary_entries WHERE id = :id")
    suspend fun get(id: String): DiaryEntryEntity?

    @Upsert
    suspend fun save(entry: DiaryEntryEntity)

    @Query("DELETE FROM diary_entries WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface RecipeDao {
    @Query("SELECT * FROM recipe_ingredients ORDER BY recipeId, position")
    suspend fun getAllIngredients(): List<RecipeIngredientEntity>

    @Transaction
    @Query("SELECT * FROM recipes WHERE archived = 0 ORDER BY name COLLATE NOCASE")
    fun observeActive(): Flow<List<RecipeWithIngredients>>

    @Transaction
    @Query("SELECT * FROM recipes WHERE id = :id")
    suspend fun get(id: String): RecipeWithIngredients?

    @Transaction
    @Query("SELECT * FROM recipes WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findByName(name: String): RecipeWithIngredients?

    @Query("SELECT * FROM recipes ORDER BY name COLLATE NOCASE")
    suspend fun getAllOnce(): List<RecipeEntity>

    @Upsert
    suspend fun save(recipe: RecipeEntity)

    @Query("DELETE FROM recipe_ingredients WHERE recipeId = :id")
    suspend fun clearIngredients(id: String)

    @Insert
    suspend fun insertIngredients(ingredients: List<RecipeIngredientEntity>)

}

@Dao
interface TargetDao {
    @Query("SELECT * FROM targets")
    fun observeAll(): Flow<List<TargetEntity>>

    @Upsert
    suspend fun save(target: TargetEntity)

    @Query("DELETE FROM targets WHERE nutrient = :nutrient")
    suspend fun delete(nutrient: String)
}
