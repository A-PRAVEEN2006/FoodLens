package com.example.foodlens

data class ParsedNutrition(
    val foodName: String = "Mixed Meal",
    val calories: Float = 0f,
    val protein: Float = 0f,
    val carbs: Float = 0f,
    val fats: Float = 0f,
    val fiber: Float = 0f,
    val multiplier: Int = 1
)

object NutritionParser {

    private val numberRegex = Regex("([\\d.]+)")
    private val multiplierRegex = Regex("(?:selected\\s+)?(\\d+)x(?:\\s+portion)?", RegexOption.IGNORE_CASE)
    private val foodNameRegex = Regex("(?i)(?:\\d*\\.?\\s*)?(?:food name|name of dish|dish|class)[:\\s]+\\**([^\\n*|]+)\\**")
    private val foodNameCutRegex = Regex("(?i)\\s+(?:tags|score|confidence|calories|energy|protein|carbs|carbohydrates|fats|fat|fiber)\\s*[:=]|\\.(?:\\s|$)|;")

    fun extractNumber(raw: String?): Float {
        if (raw.isNullOrBlank()) return 0f
        val cleaned = raw.removeSurrounding("**").removeSurrounding("*").trim()
        return numberRegex.find(cleaned)?.groupValues?.get(1)?.toFloatOrNull() ?: 0f
    }

    fun parse(markdown: String, applyMultiplier: Boolean = true): ParsedNutrition {
        val rawFoodName = foodNameRegex.find(markdown)
            ?.groupValues?.get(1)
            ?.trim()
            ?.removeSurrounding("**")
            ?.removeSurrounding("*")
            ?.trim()
        val foodName = rawFoodName
            ?.split(foodNameCutRegex, limit = 2)
            ?.firstOrNull()
            ?.trim()
            ?.trimEnd('.', ',', ':', ';', '-')
            ?.takeIf { it.isNotBlank() }
            ?: "Mixed Meal"

        val multiplier = multiplierRegex.find(markdown)
            ?.groupValues?.get(1)
            ?.toIntOrNull()
            ?.coerceAtLeast(1)
            ?: 1

        var calories = 0f
        var protein = 0f
        var carbs = 0f
        var fats = 0f
        var fiber = 0f

        val lines = markdown.split("\n").map { it.trim() }.filter { it.isNotBlank() }
        val tableLines = lines.filter { it.contains("|") && !it.contains("---") }

        // Strategy A: Wide table (| Item | Amount | Calories | Protein | Carbs | Fats | Fiber |)
        val totalRow = tableLines.find { line ->
            val cells = splitTableCells(line)
            cells.size >= 7 && line.lowercase().contains("total")
        }

        if (totalRow != null) {
            val cells = splitTableCells(totalRow)
            calories = extractNumber(cells.getOrNull(2))
            protein = extractNumber(cells.getOrNull(3))
            carbs = extractNumber(cells.getOrNull(4))
            fats = extractNumber(cells.getOrNull(5))
            fiber = extractNumber(cells.getOrNull(6))
        } else {
            var parsedWideItems = false
            for (line in tableLines) {
                val cells = splitTableCells(line)
                val firstLower = cells.getOrNull(0)?.lowercase() ?: ""
                if (cells.size >= 7 && !firstLower.contains("item") && !firstLower.contains("nutrient")) {
                    val rowCals = extractNumber(cells.getOrNull(2))
                    calories += rowCals
                    protein += extractNumber(cells.getOrNull(3))
                    carbs += extractNumber(cells.getOrNull(4))
                    fats += extractNumber(cells.getOrNull(5))
                    fiber += extractNumber(cells.getOrNull(6))
                    parsedWideItems = true
                }
            }

            // Strategy B: 2-column vertical table (| Nutrient | Amount |) used by Barcode / Offline
            if (!parsedWideItems) {
                for (line in tableLines) {
                    val cells = splitTableCells(line)
                    if (cells.size >= 2) {
                        val label = cells[0].lowercase()
                        if (label.contains("nutrient") || label == "item") continue
                        val value = extractNumber(cells[1])
                        when {
                            label.contains("calorie") || label.contains("kcal") -> calories += value
                            label.contains("protein") -> protein += value
                            label.contains("carb") -> carbs += value
                            label == "fat" || label == "fats" -> fats += value
                            label.contains("fiber") -> fiber += value
                        }
                    }
                }
            }
        }

        // Strategy C: Plain-text / bullet / inline paragraph key-value pairs (common from small offline VLMs)
        if (calories == 0f && protein == 0f && carbs == 0f && fats == 0f && fiber == 0f) {
            val kvRegex = Regex("""(?i)(?:^|[\s\-*•.,;]+)(total\s+calories|calories|energy|protein|carbohydrates|carbs|fats|fat|fiber)\s*[:=\-]\s*\**\s*([\d.]+)""")
            for (line in lines) {
                val cleanedLine = line.replace("**", "").replace("*", "")
                for (match in kvRegex.findAll(cleanedLine)) {
                    val key = match.groupValues[1].lowercase().trim()
                    val value = match.groupValues[2].toFloatOrNull() ?: continue
                    when {
                        key.contains("calorie") || key == "energy" -> if (calories == 0f) calories = value
                        key.contains("protein") -> if (protein == 0f) protein = value
                        key.contains("carb") -> if (carbs == 0f) carbs = value
                        key == "fat" || key == "fats" -> if (fats == 0f) fats = value
                        key.contains("fiber") -> if (fiber == 0f) fiber = value
                    }
                }
            }
        }

        val mult = if (applyMultiplier) multiplier.toFloat() else 1f
        return ParsedNutrition(
            foodName = foodName,
            calories = calories * mult,
            protein = protein * mult,
            carbs = carbs * mult,
            fats = fats * mult,
            fiber = fiber * mult,
            multiplier = multiplier
        )
    }

    private fun splitTableCells(line: String): List<String> {
        return line.trim()
            .removePrefix("|")
            .removeSuffix("|")
            .split("|")
            .map { it.trim().removeSurrounding("**").removeSurrounding("*") }
    }
}
