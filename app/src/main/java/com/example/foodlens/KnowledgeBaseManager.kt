package com.example.foodlens

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL

/**
 * Manages the "Self-Learning" Knowledge Base.
 * Stores nutritional data learned from Online scans and synced from the community.
 */
class KnowledgeBaseManager(private val context: Context) {
    private val prefs = context.getSharedPreferences("foodlens_kb", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val LEARNED_KEY = "learned_nutrition"
    private val COMMUNITY_KEY = "community_nutrition"

    // --- Learning Logic ---

    fun saveLearnedItem(foodName: String, nutrition: Map<String, String>) {
        val learned = getLearnedItems().toMutableMap()
        learned[foodName.lowercase().trim()] = nutrition
        prefs.edit().putString(LEARNED_KEY, gson.toJson(learned)).apply()
    }

    fun getLearnedItems(): Map<String, Map<String, String>> {
        val json = prefs.getString(LEARNED_KEY, null) ?: return emptyMap()
        val type = object : TypeToken<Map<String, Map<String, String>>>() {}.type
        return gson.fromJson(json, type)
    }

    // --- Community Sync Logic ---

    /**
     * @return Pair(Success, Message)
     */
    suspend fun syncWithCommunity(url: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        try {
            val connection = URL(url).openConnection()
            connection.connectTimeout = 5000
            connection.readTimeout = 5000
            val json = connection.getInputStream().bufferedReader().use { it.readText() }
            
            // Verify it's a valid map
            val type = object : TypeToken<Map<String, Map<String, String>>>() {}.type
            val communityMap: Map<String, Map<String, String>> = gson.fromJson(json, type)
            
            if (communityMap.isEmpty()) return@withContext false to "Sync complete, but the file was empty."
            
            prefs.edit().putString(COMMUNITY_KEY, json).apply()
            true to "Successfully synced ${communityMap.size} foods!"
        } catch (e: Exception) {
            e.printStackTrace()
            false to "Sync failed: ${e.message ?: "Network error"}"
        }
    }

    fun getCommunityItems(): Map<String, Map<String, String>> {
        val json = prefs.getString(COMMUNITY_KEY, null) ?: return emptyMap()
        val type = object : TypeToken<Map<String, Map<String, String>>>() {}.type
        return try { gson.fromJson(json, type) } catch(e: Exception) { emptyMap() }
    }

    fun getAllKnowledge(): Map<String, Map<String, String>> {
        val combined = mutableMapOf<String, Map<String, String>>()
        combined.putAll(getCommunityItems())
        combined.putAll(getLearnedItems()) // Local learning overrides community for the same food
        return combined
    }

    // --- Extraction Helper ---

    fun learnFromMarkdown(markdown: String) {
        try {
            // Robust regex ensemble for capturing diverse AI response styles
            val nameRegexes = listOf(
                Regex("Food Name:\\s*(.*)", RegexOption.IGNORE_CASE),
                Regex("Name of Dish:\\s*(.*)", RegexOption.IGNORE_CASE),
                Regex("Dish:\\s*(.*)", RegexOption.IGNORE_CASE),
                Regex("Item:\\s*(.*)", RegexOption.IGNORE_CASE),
                Regex("\\*\\*Food:\\s*(.*)", RegexOption.IGNORE_CASE)
            )
            
            var foodName: String? = null
            for (regex in nameRegexes) {
                val match = regex.find(markdown)
                if (match != null) {
                    foodName = match.groupValues[1].trim()
                        .removeSurrounding("**")
                        .removeSurrounding("__")
                        .removeSuffix(":")
                        .trim()
                    break
                }
            }

            if (foodName == null) return
            
            val nutritionMap = mutableMapOf<String, String>()
            val lines = markdown.split("\n")
            lines.forEach { line ->
                if (line.contains("|") && !line.lowercase().contains("nutrient") && !line.lowercase().contains("---") && !line.lowercase().contains("item")) {
                    val cells = line.split("|").map { it.trim().removeSurrounding("**").removeSurrounding("__") }
                    if (cells.size >= 3) {
                        val key = cells[1]
                        val value = cells[2]
                        if (key.isNotEmpty() && value.isNotEmpty()) {
                            nutritionMap[key] = value
                        }
                    }
                }
            }
            
            if (nutritionMap.isNotEmpty()) {
                saveLearnedItem(foodName, nutritionMap)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
