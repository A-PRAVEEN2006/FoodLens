package com.example.foodlens

import org.junit.Assert.assertEquals
import org.junit.Test

class NutritionParserTest {

    @Test
    fun `parses wide gemini table with total row and zero macro without shifting`() {
        val markdown = """
            Food Name: Chicken Biryani
            Tags: High Protein
            Score: 7/10
            Confidence Score (S): 0.95
            | Item | Amount | Calories | Protein | Carbs | Fats | Fiber |
            |---|---|---|---|---|---|---|
            | Chicken Biryani | 1 plate | 389 | 24g | 45g | 20g | 0g |
            | Boiled Egg | 1 piece | 68 | 6g | 1g | 5g | 0g |
            | **Total** | | **457** | **30g** | **46g** | **25g** | **0g** |
        """.trimIndent()

        val parsed = NutritionParser.parse(markdown)
        assertEquals("Chicken Biryani", parsed.foodName)
        assertEquals(457f, parsed.calories, 0.01f)
        assertEquals(30f, parsed.protein, 0.01f)
        assertEquals(46f, parsed.carbs, 0.01f)
        assertEquals(25f, parsed.fats, 0.01f)
        assertEquals(0f, parsed.fiber, 0.01f)
        assertEquals(1, parsed.multiplier)
    }

    @Test
    fun `parses wide table with zero protein without shifting carbs into protein`() {
        val markdown = """
            Food Name: Apple Juice
            | Item | Amount | Calories | Protein | Carbs | Fats | Fiber |
            |---|---|---|---|---|---|---|
            | **Total** | | **110** | **0g** | **28g** | **0g** | **1g** |
        """.trimIndent()

        val parsed = NutritionParser.parse(markdown)
        assertEquals(110f, parsed.calories, 0.01f)
        assertEquals(0f, parsed.protein, 0.01f)
        assertEquals(28f, parsed.carbs, 0.01f)
        assertEquals(0f, parsed.fats, 0.01f)
        assertEquals(1f, parsed.fiber, 0.01f)
    }

    @Test
    fun `parses wide table without total row by summing items`() {
        val markdown = """
            Food Name: Idli Sambar
            | Item | Amount | Calories | Protein | Carbs | Fats | Fiber |
            |---|---|---|---|---|---|---|
            | Idli | 2 pieces | 116 | 4g | 24g | 0.4g | 1.5g |
            | Sambar | 1 bowl | 150 | 6g | 18g | 4g | 5g |
        """.trimIndent()

        val parsed = NutritionParser.parse(markdown)
        assertEquals(266f, parsed.calories, 0.01f)
        assertEquals(10f, parsed.protein, 0.01f)
        assertEquals(42f, parsed.carbs, 0.01f)
        assertEquals(4.4f, parsed.fats, 0.01f)
        assertEquals(6.5f, parsed.fiber, 0.01f)
    }

    @Test
    fun `parses plain text key-value lines from offline small VLM`() {
        val text = """
            Food Name: Chicken Biryani
            Calories: 450 kcal
            Protein: 24 g
            Carbs: 52 g
            Fats: 16 g
            Fiber: 3 g
        """.trimIndent()

        val parsed = NutritionParser.parse(text)
        assertEquals("Chicken Biryani", parsed.foodName)
        assertEquals(450f, parsed.calories, 0.01f)
        assertEquals(24f, parsed.protein, 0.01f)
        assertEquals(52f, parsed.carbs, 0.01f)
        assertEquals(16f, parsed.fats, 0.01f)
        assertEquals(3f, parsed.fiber, 0.01f)
    }

    @Test
    fun `parses inline paragraph output cleanly without leaking paragraph into foodName`() {
        val text = "Food Name: Chicken Biryani. Calories: 480 kcal. Protein: 26g, Carbs: 50g, Fats: 18g, Fiber: 2g."

        val parsed = NutritionParser.parse(text)
        assertEquals("Chicken Biryani", parsed.foodName)
        assertEquals(480f, parsed.calories, 0.01f)
        assertEquals(26f, parsed.protein, 0.01f)
        assertEquals(50f, parsed.carbs, 0.01f)
        assertEquals(18f, parsed.fats, 0.01f)
        assertEquals(2f, parsed.fiber, 0.01f)
    }

    @Test
    fun `parses two-column barcode table`() {
        val markdown = """
            Food Name: **Oat Bar**
            Tags: Barcode Scan, OpenFoodFacts

            Based on standard 100g portion sizes:
            | Nutrient | Amount |
            |---|---|
            | Total Calories | 412 kcal |
            | Protein | 9 g |
            | Carbohydrates | 64 g |
            | Fats | 13 g |
            | Fiber | 7 g |
            | Sugars | 18 g |
            | Sodium | 120 mg |
        """.trimIndent()

        val parsed = NutritionParser.parse(markdown)
        assertEquals("Oat Bar", parsed.foodName)
        assertEquals(412f, parsed.calories, 0.01f)
        assertEquals(9f, parsed.protein, 0.01f)
        assertEquals(64f, parsed.carbs, 0.01f)
        assertEquals(13f, parsed.fats, 0.01f)
        assertEquals(7f, parsed.fiber, 0.01f)
    }

    @Test
    fun `applies portion multiplier when present`() {
        val markdown = """
            Food Name: **Banana**
            | Nutrient | Amount |
            |---|---|
            | Total Calories | 100 kcal |
            | Protein | 1 g |
            | Carbohydrates | 25 g |
            | Fats | 0 g |
            | Fiber | 3 g |

            **Note: User selected 3x portion.**
        """.trimIndent()

        val applied = NutritionParser.parse(markdown, applyMultiplier = true)
        assertEquals(3, applied.multiplier)
        assertEquals(300f, applied.calories, 0.01f)
        assertEquals(3f, applied.protein, 0.01f)
        assertEquals(75f, applied.carbs, 0.01f)

        val unapplied = NutritionParser.parse(markdown, applyMultiplier = false)
        assertEquals(100f, unapplied.calories, 0.01f)
        assertEquals(25f, unapplied.carbs, 0.01f)
    }
}
