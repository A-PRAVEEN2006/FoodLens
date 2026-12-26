package com.example.foodlens.api

import android.graphics.Bitmap
import com.example.foodlens.BuildConfig
import com.google.ai.client.generativeai.GenerativeModel
import com.google.ai.client.generativeai.type.content
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object GeminiClient {
    private val apiKey = BuildConfig.GEMINI_API_KEY.replace("\"", "").trim()
    
    private val model = GenerativeModel(
        modelName = "gemini-2.5-flash",
        apiKey = apiKey

    )

    suspend fun analyzeImage(bitmap: Bitmap, prompt: String): String = withContext(Dispatchers.IO) {
        try {
            val response = model.generateContent(
                content {
                    image(bitmap)
                    text(prompt)
                }
            )
            response.text ?: "No analysis available."
        } catch (e: Exception) {
            "Error: ${e.message}"
        }
    }

    suspend fun chat(prompt: String, systemPrompt: String, history: List<Pair<String, String>>): String = withContext(Dispatchers.IO) {
        try {
            val chatModel = GenerativeModel(
                modelName = "gemini-2.5-flash",
                apiKey = apiKey,
                systemInstruction = content { text(systemPrompt) }
            )

            
            // Gemini requires strict alternating history starting with user.
            val normalizedHistory = mutableListOf<Pair<String, String>>()
            var currentRole: String? = null
            val currentText = StringBuilder()

            for ((role, text) in history) {
                if (role == currentRole) {
                    currentText.append("\n").append(text)
                } else {
                    if (currentRole != null) {
                        normalizedHistory.add(currentRole to currentText.toString())
                    }
                    currentRole = role
                    currentText.clear()
                    currentText.append(text)
                }
            }
            if (currentRole != null) {
                normalizedHistory.add(currentRole to currentText.toString())
            }

            // If history ends with "user", the next sendMessage will also be "user" which breaks alternation.
            // So we must ensure the history passed to startChat ends with "model".
            if (normalizedHistory.isNotEmpty() && normalizedHistory.last().first == "user") {
                normalizedHistory.removeAt(normalizedHistory.size - 1)
            }

            val chat = chatModel.startChat(
                history = normalizedHistory.map { (role, text) ->
                    content(role) { text(text) }
                }
            )
            
            val response = chat.sendMessage(prompt)
            response.text ?: "No reply available."
        } catch (e: Exception) {
            "Error: ${e.message}"
        }
    }
}
