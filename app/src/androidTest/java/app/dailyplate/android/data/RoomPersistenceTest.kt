package app.dailyplate.android.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.dailyplate.android.domain.Nutrients
import java.math.BigDecimal
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomPersistenceTest {
    @Test
    fun diaryNutritionSnapshotSurvivesFoodEdit() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, DailyPlateDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val foods = database.foods()
            val diary = database.diary()
            foods.save(FoodEntity("food-a", "Oats", "g", nutrients = Nutrients(calories = BigDecimal("380"))))
            diary.save(DiaryEntryEntity(
                "entry-a", "2026-11-27", "Breakfast", "food-a", "Oats", "50", "g",
                Nutrients(calories = BigDecimal("380")),
            ))
            foods.save(FoodEntity("food-a", "Oats", "g", nutrients = Nutrients(calories = BigDecimal("410"))))

            assertEquals(BigDecimal("380"), diary.get("entry-a")?.snapshot?.calories)
        } finally {
            database.close()
        }
    }

    @Test
    fun starterFoodsCanBeInsertedMoreThanOnceWithoutDuplicates() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, DailyPlateDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val seed = context.assets.open("food_macros_seed.csv").bufferedReader().use { parseSeedFoods(it.readText()) }
                .map { it.toEntity() }
            database.foods().insertSeedFoods(seed)
            val initialCount = database.foods().getAllOnce().size
            database.foods().insertSeedFoods(seed)

            assertEquals(initialCount, database.foods().getAllOnce().size)
        } finally {
            database.close()
        }
    }

    @Test
    fun csvCatalogueImportDoesNotOverwriteExistingFood() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, DailyPlateDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val repository = DailyPlateRepository(database)
            repository.saveFood(FoodEntity("existing-oats", "Oats", "g", nutrients = Nutrients(calories = BigDecimal("380"))))
            val result = importCsv(
                repository,
                "food_name,basis,calories,fat,saturated_fat,carbohydrates,sugars,protein,fiber,omega_3,omega_6\nOats,g,410,1,0,60,1,12,8,0,0",
                "2026-11-27",
            )

            assertEquals(0, result.added)
            assertEquals(BigDecimal("380"), database.foods().findByName("Oats")?.nutrients?.calories)
        } finally {
            database.close()
        }
    }
}
