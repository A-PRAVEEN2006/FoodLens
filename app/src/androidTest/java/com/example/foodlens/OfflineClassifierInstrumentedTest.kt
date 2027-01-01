package com.example.foodlens

import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OfflineClassifierInstrumentedTest {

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
}
