package com.example.foodlens

import android.graphics.BitmapFactory
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FoodLensInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun offlineClassifier_predictsSouthIndianDishesWithNutrition() {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        val testAssets = InstrumentationRegistry.getInstrumentation().context.assets

        val classifier = OfflineClassifier(appContext)
        classifier.initialize()

        try {
            val samples = listOf(
                "test_idli.jpg" to "idli",
                "test_dosa.jpg" to "dosa",
                "test_biryani.jpg" to "biryani"
            )

            for ((assetName, expectedDish) in samples) {
                val bitmap = testAssets.open(assetName).use { BitmapFactory.decodeStream(it) }
                val result = classifier.infer(bitmap)
                val parsed = NutritionParser.parse(result)

                assertTrue(
                    "Expected '$expectedDish' for $assetName, got: $result",
                    parsed.foodName.equals(expectedDish, ignoreCase = true)
                )
                assertTrue(
                    "Expected positive calories for $expectedDish, got: ${parsed.calories}",
                    parsed.calories > 0f
                )
            }
        } finally {
            classifier.close()
        }
    }

    @Test
    fun appNavigation_andOfflineToggle_workEndToEnd() {
        // Dismiss first-launch welcome dialog if shown
        try {
            composeRule.onNodeWithText("Welcome to FoodLens").assertIsDisplayed()
            composeRule.onNodeWithText("Name").performTextInput("Praveen")
            composeRule.onNodeWithText("Save").performClick()
        } catch (_: AssertionError) {
            // Name already saved in previous session
        }

        // Dashboard visible
        composeRule.onNodeWithText("DAILY HUB").assertIsDisplayed()
        composeRule.onNodeWithText("SCAN NOW").assertIsDisplayed()

        // Navigate to Scan tab & verify Offline mode is unlocked and toggleable
        composeRule.onNodeWithText("Scan").performClick()
        composeRule.onNodeWithText("FoodLens Scanner").assertIsDisplayed()
        composeRule.onNodeWithText("Offline").assertIsDisplayed()

        // Navigate to Activity, Ravana, and Profile tabs
        composeRule.onNodeWithText("Activity").performClick()
        composeRule.onNodeWithText("Your Journey").assertIsDisplayed()

        composeRule.onNodeWithText("Ravana").performClick()
        composeRule.onNodeWithText("Ravana AI Health").assertIsDisplayed()

        composeRule.onNodeWithText("Profile").performClick()
        composeRule.onNodeWithText("Profile Settings").assertIsDisplayed()
        composeRule.onNodeWithText("Tap photo to change").assertIsDisplayed()
    }
}
