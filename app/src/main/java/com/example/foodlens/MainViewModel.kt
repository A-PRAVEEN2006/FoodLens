package com.example.foodlens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.foodlens.api.Content
import com.example.foodlens.api.ImageUrl
import com.example.foodlens.api.Message
import com.example.foodlens.api.NvidiaChatRequest
import com.example.foodlens.api.RetrofitClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed class NutritionState {
    object Idle : NutritionState()
    object Loading : NutritionState()
    data class Success(val result: String) : NutritionState()
    data class Error(val message: String) : NutritionState()
}

class MainViewModel : ViewModel() {

    private val _nutritionState = MutableStateFlow<NutritionState>(NutritionState.Idle)
    val nutritionState: StateFlow<NutritionState> = _nutritionState.asStateFlow()

    private val _selectedImageBitmap = MutableStateFlow<Bitmap?>(null)
    val selectedImageBitmap: StateFlow<Bitmap?> = _selectedImageBitmap.asStateFlow()

    private val _isOfflineMode = MutableStateFlow(false)
    val isOfflineMode: StateFlow<Boolean> = _isOfflineMode.asStateFlow()

    private var offlineClassifier: OfflineClassifier? = null
    private var historyManager: HistoryManager? = null

    private val _historyList = MutableStateFlow<List<NutritionHistoryItem>>(emptyList())
    val historyList: StateFlow<List<NutritionHistoryItem>> = _historyList.asStateFlow()

    fun initialize(context: Context) {
        if (offlineClassifier == null) {
            offlineClassifier = OfflineClassifier(context)
            offlineClassifier?.initialize()
        }
        if (historyManager == null) {
            historyManager = HistoryManager(context)
            _historyList.value = historyManager?.loadHistory() ?: emptyList()
        }
    }

    fun toggleOfflineMode(isOffline: Boolean) {
        _isOfflineMode.value = isOffline
    }

    override fun onCleared() {
        super.onCleared()
        offlineClassifier?.close()
    }

    fun setImageBitmap(bitmap: Bitmap?) {
        _selectedImageBitmap.value = bitmap
        _nutritionState.value = NutritionState.Idle
    }

    fun calculateNutrition() {
        val bitmap = _selectedImageBitmap.value ?: return
        _nutritionState.value = NutritionState.Loading

        if (_isOfflineMode.value) {
            val result = offlineClassifier?.infer(bitmap) ?: "Offline Classifier not available."
            saveResultToHistory(result, "Offline")
            _nutritionState.value = NutritionState.Success(result)
            return
        }

        viewModelScope.launch {
            try {
                // 1. Compress and encode to Base64
                val base64Image = compressAndEncodeImage(bitmap)

                // 2. Prepare Data
                val request = NvidiaChatRequest(
                    messages = listOf(
                        Message(
                            role = "user",
                            content = listOf(
                                Content(
                                    type = "text",
                                    text = "Analyze this food image. On the very first line, STRICTLY output 'Food Name: ' followed by the highly specific regional or colloquial name of the food (e.g., 'Chettinad Chicken' instead of just 'Chicken'). On the second line, STRICTLY output 'Tags: ' followed by comma-separated dietary and allergen tags (e.g., 'Pure Veg, Contains Dairy, Contains Nuts'). Then, on the next line, output the nutritional result STRICTLY as a Markdown table. The table must have two columns: 'Nutrient' and 'Amount'. You MUST include rows for Total Calories, Protein, Carbohydrates, Fats, Fiber, Sugars, and Sodium with your estimated values. Do not output any other conversational text."
                                ),
                                Content(
                                    type = "image_url",
                                    imageUrl = ImageUrl("data:image/jpeg;base64,$base64Image")
                                )
                            )
                        )
                    )
                )

                // 3. Network Call
                val token = BuildConfig.NVAPI_KEY
                val authHeader = "Bearer $token"
                
                val response = RetrofitClient.api.analyzeImage(authHeader, request)
                val resultText = response.choices.firstOrNull()?.message?.content ?: "No analysis available."
                
                saveResultToHistory(resultText, "Online")
                _nutritionState.value = NutritionState.Success(resultText)

            } catch (e: Exception) {
                e.printStackTrace()
                _nutritionState.value = NutritionState.Error(e.message ?: "An unknown error occurred")
            }
        }
    }

    private fun compressAndEncodeImage(originalBitmap: Bitmap): String {
        // Max dimensions
        val maxWidth = 1024
        val maxHeight = 1024

        val width = originalBitmap.width
        val height = originalBitmap.height

        val scaleWidth = maxWidth.toFloat() / width
        val scaleHeight = maxHeight.toFloat() / height
        val scaleFactor = minOf(scaleWidth, scaleHeight, 1.0f)

        val scaledBitmap = if (scaleFactor < 1.0f) {
            val matrix = Matrix()
            matrix.postScale(scaleFactor, scaleFactor)
            Bitmap.createBitmap(originalBitmap, 0, 0, width, height, matrix, true)
        } else {
            originalBitmap
        }

        val outputStream = ByteArrayOutputStream()
        // Compress the image (Quality 80 is a good balance)
        scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 80, outputStream)
        val byteArray = outputStream.toByteArray()

        return Base64.encodeToString(byteArray, Base64.NO_WRAP)
    }

    private fun saveResultToHistory(resultText: String, mode: String) {
        val sdf = SimpleDateFormat("MMM dd, yyyy - hh:mm a", Locale.getDefault())
        val dateString = sdf.format(Date())
        val item = NutritionHistoryItem(
            System.currentTimeMillis(),
            dateString,
            resultText,
            mode
        )
        historyManager?.saveHistoryItem(item)
        _historyList.value = historyManager?.loadHistory() ?: emptyList()
    }
}
