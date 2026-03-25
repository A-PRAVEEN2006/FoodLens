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
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager

sealed class NutritionState {
    object Idle : NutritionState()
    object Loading : NutritionState()
    data class Success(val result: String) : NutritionState()
    data class Error(val message: String) : NutritionState()
}

data class RavanaChatMessage(
    val role: String,
    val content: String,
    val timestamp: Long = System.currentTimeMillis()
)

class MainViewModel : ViewModel(), SensorEventListener {

    private val _nutritionState = MutableStateFlow<NutritionState>(NutritionState.Idle)
    val nutritionState: StateFlow<NutritionState> = _nutritionState.asStateFlow()

    private val _selectedImageBitmap = MutableStateFlow<Bitmap?>(null)
    val selectedImageBitmap: StateFlow<Bitmap?> = _selectedImageBitmap.asStateFlow()

    private val _isOfflineMode = MutableStateFlow(false)
    val isOfflineMode: StateFlow<Boolean> = _isOfflineMode.asStateFlow()

    private var offlineClassifier: OfflineClassifier? = null
    private var historyManager: HistoryManager? = null

    private val _historyList = MutableStateFlow<List<HistoryItem>>(emptyList())
    val historyList: StateFlow<List<HistoryItem>> = _historyList.asStateFlow()

    private val _userName = MutableStateFlow("")
    val userName: StateFlow<String> = _userName.asStateFlow()

    private val PREF_AVATAR = "user_avatar_base64"
    private val _userAvatarBase64 = MutableStateFlow("")
    val userAvatarBase64: StateFlow<String> = _userAvatarBase64.asStateFlow()

    private val PREF_WEIGHT = "user_weight"
    private val PREF_HEIGHT = "user_height"
    private val PREF_WATER = "user_water_intake"
    private val PREF_STEPS = "user_steps"
    
    private val _weightKg = MutableStateFlow(0f)
    val weightKg: StateFlow<Float> = _weightKg.asStateFlow()
    private val _heightCm = MutableStateFlow(0f)
    val heightCm: StateFlow<Float> = _heightCm.asStateFlow()

    private val _ravanaChatHistory = MutableStateFlow<List<RavanaChatMessage>>(listOf(
        RavanaChatMessage("assistant", "Hey there! I'm Ravana, your personal health AI. I can help you with diet plans, analyze your logs, and give you fitness tips. How can I help you today? 😊")
    ))
    val ravanaChatHistory: StateFlow<List<RavanaChatMessage>> = _ravanaChatHistory.asStateFlow()
    
    private val _isRavanaTyping = MutableStateFlow(false)
    val isRavanaTyping: StateFlow<Boolean> = _isRavanaTyping.asStateFlow()

    private val _waterIntake = MutableStateFlow(0)
    val waterIntake: StateFlow<Int> = _waterIntake.asStateFlow()
    
    private val _stepsCount = MutableStateFlow(0)
    val stepsCount: StateFlow<Int> = _stepsCount.asStateFlow()

    var sharedPrefs: android.content.SharedPreferences? = null
    private var sensorManager: SensorManager? = null
    private var stepSensor: Sensor? = null
    private var initialStepsAtReboot: Int = -1
    private val PREF_INITIAL_STEPS = "initial_steps_at_reboot"

    fun initialize(context: Context) {
        sharedPrefs = context.getSharedPreferences("FoodLensSettings", Context.MODE_PRIVATE)
        _userName.value = sharedPrefs?.getString("user_name", "") ?: ""
        _userAvatarBase64.value = sharedPrefs?.getString(PREF_AVATAR, "") ?: ""
        _weightKg.value = sharedPrefs?.getFloat(PREF_WEIGHT, 70f) ?: 70f
        _heightCm.value = sharedPrefs?.getFloat(PREF_HEIGHT, 170f) ?: 170f
        
        // Load daily trackers (resets logic should be here if date changes, done in Dashboard for now)
        _waterIntake.value = sharedPrefs?.getInt(PREF_WATER, 0) ?: 0
        _stepsCount.value = sharedPrefs?.getInt(PREF_STEPS, 0) ?: 0

        if (offlineClassifier == null) {
            offlineClassifier = OfflineClassifier(context)
            offlineClassifier?.initialize()
        }
        if (historyManager == null) {
            historyManager = HistoryManager(context)
            _historyList.value = historyManager?.loadHistory() ?: emptyList()
        }

        loadChatHistory()

        // Initialize Sensor
        sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        stepSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        initialStepsAtReboot = sharedPrefs?.getInt(PREF_INITIAL_STEPS, -1) ?: -1
        
        stepSensor?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    private fun saveChatHistory() {
        val json = Gson().toJson(_ravanaChatHistory.value)
        sharedPrefs?.edit()?.putString("ravana_chats", json)?.apply()
    }

    private fun loadChatHistory() {
        val json = sharedPrefs?.getString("ravana_chats", null)
        if (json != null) {
            try {
                val type = object : TypeToken<List<RavanaChatMessage>>() {}.type
                val savedChats: List<RavanaChatMessage> = Gson().fromJson(json, type)
                if (savedChats.isNotEmpty()) {
                    _ravanaChatHistory.value = savedChats
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type == Sensor.TYPE_STEP_COUNTER) {
            val totalStepsSinceReboot = event.values[0].toInt()
            
            if (initialStepsAtReboot == -1) {
                // First time sensor seen today or overall
                initialStepsAtReboot = totalStepsSinceReboot
                sharedPrefs?.edit()?.putInt(PREF_INITIAL_STEPS, initialStepsAtReboot)?.apply()
            }
            
            val dailySteps = (totalStepsSinceReboot - initialStepsAtReboot).coerceAtLeast(0)
            // If the user manually added steps, we should probably add them to the sensor count?
            // For now, let's keep it clean: Sensor count is primary.
            _stepsCount.value = dailySteps
            sharedPrefs?.edit()?.putInt(PREF_STEPS, dailySteps)?.apply()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    fun resetDailySteps() {
        // Called when date changes, reset initialStepsAtReboot to current total
        // We'll need a way to get the current sensor value without a change event? 
        // No, we just wait for the next event and set initialStepsAtReboot = current
        initialStepsAtReboot = -1 
        sharedPrefs?.edit()?.putInt(PREF_INITIAL_STEPS, -1)?.apply()
        _stepsCount.value = 0
        sharedPrefs?.edit()?.putInt(PREF_STEPS, 0)?.apply()
    }

    fun toggleOfflineMode(isOffline: Boolean) {
        _isOfflineMode.value = isOffline
    }

    fun saveUserName(name: String) {
        sharedPrefs?.edit()?.putString("user_name", name)?.apply()
        _userName.value = name
    }

    fun saveProfileMetrics(weight: Float, height: Float) {
        sharedPrefs?.edit()?.putFloat(PREF_WEIGHT, weight)?.putFloat(PREF_HEIGHT, height)?.apply()
        _weightKg.value = weight
        _heightCm.value = height
    }

    fun saveUserAvatar(bitmap: Bitmap) {
        val scaleFactor = minOf(150f / bitmap.width, 150f / bitmap.height, 1.0f)
        val scaledBitmap = if (scaleFactor < 1.0f) {
            val matrix = android.graphics.Matrix()
            matrix.postScale(scaleFactor, scaleFactor)
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } else bitmap

        val outputStream = java.io.ByteArrayOutputStream()
        scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 70, outputStream)
        val base64Str = android.util.Base64.encodeToString(outputStream.toByteArray(), android.util.Base64.NO_WRAP)
        
        sharedPrefs?.edit()?.putString(PREF_AVATAR, base64Str)?.apply()
        _userAvatarBase64.value = base64Str
    }

    fun updateWaterIntake(delta: Int) {
        val newVal = (_waterIntake.value + delta).coerceAtLeast(0)
        sharedPrefs?.edit()?.putInt(PREF_WATER, newVal)?.apply()
        _waterIntake.value = newVal
    }

    fun updateSteps(steps: Int) {
        sharedPrefs?.edit()?.putInt(PREF_STEPS, steps)?.apply()
        _stepsCount.value = steps
    }

    fun sendRavanaMessage(userQuery: String) {
        if (userQuery.isBlank()) return
        
        val userMsg = RavanaChatMessage("user", userQuery)
        _ravanaChatHistory.value += userMsg
        saveChatHistory()
        _isRavanaTyping.value = true
        
        viewModelScope.launch {
            try {
                val contextPrompt = "You are Ravana, a helpful and expert health and fitness AI coach. Your goal is to guide the user (name: ${_userName.value}) with food tracking, workout tips, and overall wellness. Be conversational, encouraging, and highly knowledgeable about nutrition. Keep responses concise and friendly."
                
                val request = NvidiaChatRequest(
                    messages = listOf(
                        Message(role = "system", content = listOf(Content("text", contextPrompt))),
                        Message(role = "user", content = listOf(Content("text", userQuery)))
                    )
                )
                
                val token = BuildConfig.NVAPI_KEY.replace("\"", "").trim()
                val response = RetrofitClient.api.analyzeImage("Bearer $token", request)
                val reply = response.choices.firstOrNull()?.message?.content ?: "Sorry, I'm having trouble connecting right now."
                
                _ravanaChatHistory.value += RavanaChatMessage("assistant", reply)
                saveChatHistory()
            } catch (e: Exception) {
                _ravanaChatHistory.value += RavanaChatMessage("assistant", "I encountered an error: ${e.message}")
                saveChatHistory()
            } finally {
                _isRavanaTyping.value = false
            }
        }
    }

    fun saveMultipliedResult(finalizedMarkdown: String) {
        val newItem = HistoryItem(
            imagePath = "", // Placeholder or from current preview
            nutritionText = finalizedMarkdown,
            mode = "Online",
            dateString = SimpleDateFormat("MMM dd, yyyy - hh:mm a", Locale.getDefault()).format(Date())
        )
        historyManager?.saveHistoryItem(newItem)
        _historyList.value = (historyManager?.loadHistory() ?: emptyList())
    }

    fun resetNutritionState() {
        _nutritionState.value = NutritionState.Idle
        _selectedImageBitmap.value = null
    }

    fun deleteHistoryItem(item: HistoryItem) {
        historyManager?.deleteHistoryItem(item)
        _historyList.value = historyManager?.loadHistory() ?: emptyList()
    }

    fun clearAllHistory() {
        historyManager?.clearHistory()
        _historyList.value = emptyList()
        _ravanaChatHistory.value = listOf(
            RavanaChatMessage("assistant", "History cleared! I'm ready to start fresh with your next scan. 😊")
        )
        saveChatHistory()
    }

    fun resetProfile() {
        sharedPrefs?.edit()?.clear()?.apply()
        _userName.value = ""
        _userAvatarBase64.value = ""
        _weightKg.value = 70f
        _heightCm.value = 170f
        _waterIntake.value = 0
        _stepsCount.value = 0
        _historyList.value = emptyList()
        _ravanaChatHistory.value = listOf(
            RavanaChatMessage("assistant", "Profile reset! Let's build a new healthy journey together. 😊")
        )
        historyManager?.clearHistory()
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
                                    text = "Analyze this food image like Ravana, a pro nutritionist. Strictly follow this structure:\n1. 'Food Name: ' followed by the meal name.\n2. 'Tags: ' followed by dietary tags.\n3. 'Score: ' followed by a Health Score from 1 to 10 (e.g. 'Score: 8/10').\n4. A Markdown table breaking down the Main Dish and all Side Dishes separately. The table must have columns: Item, Amount, Calories, Protein, Carbs, Fats, Fiber.\nExample Table:\n| Item | Amount | Calories | Protein | Carbs | Fats | Fiber |\n|---|---|---|---|---|---|---|\n| Chicken Biryani | 1 plate | 389 | 24g | 45g | 20g | 2g |\n| Boiled Egg | 1 piece | 68 | 6g | 1g | 5g | 0g |\n| **Total** | | **457** | **30g** | **46g** | **25g** | **2g** |\nEnsure the 'Total' row is at the bottom. Do not include introductory text."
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
                val token = BuildConfig.NVAPI_KEY.replace("\"", "").trim()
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

    fun fetchBarcodeNutrition(barcode: String) {
        _nutritionState.value = NutritionState.Loading
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val url = java.net.URL("https://world.openfoodfacts.org/api/v0/product/$barcode.json")
                val connection = url.openConnection() as java.net.HttpURLConnection
                connection.requestMethod = "GET"
                
                val responseCode = connection.responseCode
                if (responseCode == 200) {
                    val reader = java.io.BufferedReader(java.io.InputStreamReader(connection.inputStream))
                    val response = StringBuilder()
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        response.append(line)
                    }
                    reader.close()
                    
                    val jsonResponse = org.json.JSONObject(response.toString())
                    if (jsonResponse.getInt("status") == 1) {
                        val product = jsonResponse.getJSONObject("product")
                        val productName = product.optString("product_name", "Unknown Product")
                        
                        val nutriments = product.optJSONObject("nutriments")
                        if (nutriments != null) {
                            val cals = nutriments.optDouble("energy-kcal_100g", 0.0)
                            val protein = nutriments.optDouble("proteins_100g", 0.0)
                            val carbs = nutriments.optDouble("carbohydrates_100g", 0.0)
                            val fat = nutriments.optDouble("fat_100g", 0.0)
                            val fiber = nutriments.optDouble("fiber_100g", 0.0)
                            val sugars = nutriments.optDouble("sugars_100g", 0.0)
                            val sodium = nutriments.optDouble("sodium_100g", 0.0)
                            
                            val markdownResult = """
                                Food Name: **$productName**
                                Tags: Barcode Scan, OpenFoodFacts
                                
                                Based on standard 100g portion sizes:
                                | Nutrient | Amount |
                                |---|---|
                                | Total Calories | ${cals.toInt()} kcal |
                                | Protein | ${protein.toInt()} g |
                                | Carbohydrates | ${carbs.toInt()} g |
                                | Fats | ${fat.toInt()} g |
                                | Fiber | ${fiber.toInt()} g |
                                | Sugars | ${sugars.toInt()} g |
                                | Sodium | ${sodium.toInt()} mg |
                            """.trimIndent()
                            
                            _nutritionState.value = NutritionState.Success(markdownResult)
                            saveResultToHistory(markdownResult, "Barcode")
                        } else {
                            _nutritionState.value = NutritionState.Error("Nutrition data absent for barcode.")
                        }
                    } else {
                        _nutritionState.value = NutritionState.Error("Product not found in OpenFoodFacts database.")
                    }
                } else {
                    _nutritionState.value = NutritionState.Error("API Network Error: $responseCode")
                }
            } catch (e: Exception) {
                e.printStackTrace()
                _nutritionState.value = NutritionState.Error(e.message ?: "Unknown scanning error.")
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
        val item = HistoryItem(
            imagePath = "",
            nutritionText = resultText,
            mode = mode,
            dateString = dateString,
            timestamp = System.currentTimeMillis()
        )
        historyManager?.saveHistoryItem(item)
        _historyList.value = historyManager?.loadHistory() ?: emptyList()
    }
}
