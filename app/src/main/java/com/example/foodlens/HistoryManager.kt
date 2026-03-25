package com.example.foodlens

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

data class HistoryItem(
    val imagePath: String = "",
    val nutritionText: String,
    val mode: String, // "Online" or "Offline"
    val dateString: String,
    val timestamp: Long = System.currentTimeMillis()
)

class HistoryManager(context: Context) {
    private val prefs = context.getSharedPreferences("foodlens_history", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val HISTORY_KEY = "history_list"

    fun saveHistoryItem(item: HistoryItem) {
        val currentList = loadHistory().toMutableList()
        currentList.add(0, item) // Add to top so newest is first
        val json = gson.toJson(currentList)
        prefs.edit().putString(HISTORY_KEY, json).apply()
    }

    fun loadHistory(): List<HistoryItem> {
        val json = prefs.getString(HISTORY_KEY, null) ?: return emptyList()
        val type = object : TypeToken<List<HistoryItem>>() {}.type
        return gson.fromJson(json, type)
    }

    fun deleteHistoryItem(item: HistoryItem) {
        val currentList = loadHistory().toMutableList()
        currentList.remove(item)
        val json = gson.toJson(currentList)
        prefs.edit().putString(HISTORY_KEY, json).apply()
    }

    fun clearHistory() {
        prefs.edit().remove(HISTORY_KEY).apply()
    }
}
