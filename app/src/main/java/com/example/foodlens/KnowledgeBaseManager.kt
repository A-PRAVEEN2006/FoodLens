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

    suspend fun syncWithCommunity(url: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val json = URL(url).readText()
            // Verify it's a valid map by attempting to parse it
            val type = object : TypeToken<Map<String, Map<String, String>>>() {}.type
            gson.fromJson<Map<String, Map<String, String>>>(json, type)
            
            prefs.edit().putString(COMMUNITY_KEY, json).apply()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun getCommunityItems(): Map<String, Map<String, String>> {
        val json = prefs.getString(COMMUNITY_KEY, null) ?: return emptyMap()
        val type = object : TypeToken<Map<String, Map<String, String>>>() {}.type
        return gson.fromJson(json, type)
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
            val nameMatch = Regex("Food Name:\\s*(.*)", RegexOption.IGNORE_CASE).find(markdown)
            val foodName = nameMatch?.groupValues?.get(1)?.trim()?.removeSurrounding("**") ?: return
            
            val nutritionMap = mutableMapOf<String, String>()
            val lines = markdown.split("\n")
            lines.forEach { line ->
                if (line.contains("|") && !line.lowercase().contains("nutrient") && !line.lowercase().contains("---") && !line.lowercase().contains("item")) {
                    val cells = line.split("|").map { it.trim().removeSurrounding("**") }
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
