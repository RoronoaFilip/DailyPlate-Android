package app.dailyplate.android

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test

class MainActivityTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun launchesOnDiary() {
        compose.onNodeWithText("Daily Plate").assertIsDisplayed()
        compose.onNodeWithText("Diary").assertIsDisplayed()
        compose.onNodeWithText("Foods").assertIsDisplayed()
    }

    @Test
    fun bottomNavigationOpensFoodsAndCalendar() {
        compose.onAllNodesWithText("Foods").onFirst().performClick()
        compose.onNodeWithText("Search foods").assertIsDisplayed()
        compose.onNodeWithText("Calendar").performClick()
        compose.onNodeWithText("Diary history").assertIsDisplayed()
    }

    @Test
    fun userCanCreateFoodLogItAndConfirmDelete() {
        val foodName = "CI Food ${System.currentTimeMillis()}"
        compose.onAllNodesWithText("Foods").onFirst().performClick()
        compose.onNodeWithText("Add food").performClick()
        compose.onNodeWithText("Food name").performTextInput(foodName)
        compose.onNodeWithText("Save").performClick()

        compose.onNodeWithText("Diary").performClick()
        compose.onNodeWithText("Add food").performClick()
        compose.onNodeWithText("Find a food").performTextInput(foodName)
        compose.onAllNodesWithText(foodName).onLast().performClick()
        compose.onNodeWithText("Add").performClick()
        compose.onNodeWithText(foodName).assertIsDisplayed()

        compose.onNodeWithText("Delete").performClick()
        compose.onNodeWithText("Delete this diary entry?").assertIsDisplayed()
        compose.onNodeWithText("Delete").performClick()
        compose.onNodeWithText("Nothing logged").assertIsDisplayed()
    }
}
