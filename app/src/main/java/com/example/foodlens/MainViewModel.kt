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
import kotlinx.coroutines.*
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

data class DailyStats(
    val calories: Float = 0f,
    val protein: Float = 0f,
    val carbs: Float = 0f,
    val fats: Float = 0f,
    val fiber: Float = 0f
)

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

    private val _historyList = MutableStateFlow<List<HistoryItem>>(emptyList())
    val historyList: StateFlow<List<HistoryItem>> = _historyList.asStateFlow()

    private val _todayStats = MutableStateFlow(DailyStats())
    val todayStats: StateFlow<DailyStats> = _todayStats.asStateFlow()

    private val _userName = MutableStateFlow("")
    val userName: StateFlow<String> = _userName.asStateFlow()

    private val _syncStatus = MutableStateFlow("")
    val syncStatus: StateFlow<String> = _syncStatus.asStateFlow()

    private val _pendingCameraLaunch = MutableStateFlow(false)
    val pendingCameraLaunch: StateFlow<Boolean> = _pendingCameraLaunch.asStateFlow()

    private val _learningProgress = MutableStateFlow(0)
    val learningProgress: StateFlow<Int> = _learningProgress.asStateFlow()

    private val _isPersonalized = MutableStateFlow(false)
    val isPersonalized: StateFlow<Boolean> = _isPersonalized.asStateFlow()

    private val _isLearningActive = MutableStateFlow(false)
    val isLearningActive: StateFlow<Boolean> = _isLearningActive.asStateFlow()

    fun setPendingCameraLaunch(pending: Boolean) {
        _pendingCameraLaunch.value = pending
    }

    private val PREF_AVATAR = "user_avatar_base64"
    private val _userAvatarBase64 = MutableStateFlow("")
    val userAvatarBase64: StateFlow<String> = _userAvatarBase64.asStateFlow()

    private val PREF_WEIGHT = "user_weight"
    private val PREF_HEIGHT = "user_height"
    private val _weightKg = MutableStateFlow(0f)
    val weightKg: StateFlow<Float> = _weightKg.asStateFlow()
    private val _heightCm = MutableStateFlow(0f)
    val heightCm: StateFlow<Float> = _heightCm.asStateFlow()

    // Categorized Chat Histories
    private val _foodChatHistory = MutableStateFlow<List<RavanaChatMessage>>(emptyList())
    val foodChatHistory = _foodChatHistory.asStateFlow()

    private val _macrosChatHistory = MutableStateFlow<List<RavanaChatMessage>>(emptyList())
    val macrosChatHistory = _macrosChatHistory.asStateFlow()

    private val _physicalChatHistory = MutableStateFlow<List<RavanaChatMessage>>(emptyList())
    val physicalChatHistory = _physicalChatHistory.asStateFlow()

    private val _mentalChatHistory = MutableStateFlow<List<RavanaChatMessage>>(emptyList())
    val mentalChatHistory = _mentalChatHistory.asStateFlow()
    
    private val _isRavanaTyping = MutableStateFlow(false)
    val isRavanaTyping: StateFlow<Boolean> = _isRavanaTyping.asStateFlow()

    var sharedPrefs: android.content.SharedPreferences? = null
    var kbManager: KnowledgeBaseManager? = null
    private var trainingCacheManager: TrainingCacheManager? = null

    fun initialize(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            sharedPrefs = context.getSharedPreferences("FoodLensSettings", Context.MODE_PRIVATE)
            val name = sharedPrefs?.getString("user_name", "") ?: ""
            val avatar = sharedPrefs?.getString(PREF_AVATAR, "") ?: ""
            val weight = sharedPrefs?.getFloat(PREF_WEIGHT, 70f) ?: 70f
            val height = sharedPrefs?.getFloat(PREF_HEIGHT, 170f) ?: 170f

            withContext(Dispatchers.Main) {
                _userName.value = name
                _userAvatarBase64.value = avatar
                _weightKg.value = weight
                _heightCm.value = height
            }

            if (kbManager == null) {
                kbManager = KnowledgeBaseManager(context)
            }
            
            if (offlineClassifier == null) {
                offlineClassifier = OfflineClassifier(context)
                offlineClassifier?.initialize()
            }
            if (trainingCacheManager == null) {
                trainingCacheManager = TrainingCacheManager(context)
            }
            if (historyManager == null) {
                historyManager = HistoryManager(context)
                val history = historyManager?.loadHistory() ?: emptyList()
                withContext(Dispatchers.Main) {
                    _historyList.value = history
                    updateDailyStats(history)
                }
            }

            loadAllChatHistories()

            refreshLearningStatus(context)

            // Schedule Hybrid Sync Workers (Orbit 2)
            ModelPersonalizationWorker.schedule(context)
        }
    }

    private fun updateDailyStats(history: List<HistoryItem>) {
        viewModelScope.launch(Dispatchers.Default) {
            val todayStart = java.util.Calendar.getInstance().apply {
                set(java.util.Calendar.HOUR_OF_DAY, 0)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }.timeInMillis
            val todayStr = java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault()).format(java.util.Date())

            val todayItems = history.filter { 
                it.timestamp >= todayStart || (it.timestamp == 0L && it.dateString.startsWith(todayStr))
            }

            var cals = 0f; var prot = 0f; var carbs = 0f; var fats = 0f; var fiber = 0f
            
            todayItems.forEach { item ->
                val lines = item.nutritionText.split("\n")
                val multMatch = Regex("(\\d+)x").find(item.nutritionText.lowercase())
                val mult = multMatch?.groupValues?.get(1)?.toFloatOrNull() ?: 1f
                
                var foundTotal = false
                fun extractNum(s: String?) = Regex("([\\d.]+)").find(s ?: "")?.groupValues?.get(1)?.toFloatOrNull() ?: 0f

                lines.forEach { line ->
                    if (line.lowercase().contains("total") && line.contains("|")) {
                        val cells = line.split("|").map { it.trim().removeSurrounding("**") }
                        if (cells.size >= 7) {
                            val offset = if (cells[0].isEmpty()) 1 else 0
                            cals += extractNum(cells.getOrNull(2 + offset)) * mult
                            prot += extractNum(cells.getOrNull(3 + offset)) * mult
                            carbs += extractNum(cells.getOrNull(4 + offset)) * mult
                            fats += extractNum(cells.getOrNull(5 + offset)) * mult
                            fiber += extractNum(cells.getOrNull(6 + offset)) * mult
                            foundTotal = true
                        }
                    }
                }
                if (!foundTotal) {
                    lines.forEach { line ->
                        val l = line.lowercase()
                        if (l.contains("|") && !l.contains("---") && !l.contains("nutrient")) {
                            val cells = line.split("|").map { it.trim().removeSurrounding("**") }
                            cells.forEachIndexed { idx, cell ->
                                val cellLower = cell.lowercase()
                                val value = extractNum(cells.getOrNull(idx + 1))
                                if (value > 0) {
                                    when {
                                        cellLower.contains("calorie") || cellLower.contains("kcal") -> cals += value * mult
                                        cellLower == "protein" -> prot += value * mult
                                        cellLower.contains("carb") -> carbs += value * mult
                                        cellLower == "fats" || cellLower == "fat" -> fats += value * mult
                                        cellLower == "fiber" -> fiber += value * mult
                                    }
                                }
                            }
                        }
                    }
                }
            }
            _todayStats.value = DailyStats(cals, prot, carbs, fats, fiber)
        }
    }

    private fun loadAllChatHistories() {
        _foodChatHistory.value = historyManager?.loadChatHistory(RavanaCategory.FOOD)?.ifEmpty { 
            listOf(RavanaChatMessage("assistant", "Hey! I'm your Ravana Food Expert. Send me photos of your meals or ask about ingredients! 🍎")) 
        } ?: emptyList()
        
        _macrosChatHistory.value = historyManager?.loadChatHistory(RavanaCategory.MACROS)?.ifEmpty { 
            listOf(RavanaChatMessage("assistant", "Ravana Macro Specialist here. Let's optimize your Protein, Carbs, and Fats for your goals. ⚖️")) 
        } ?: emptyList()
        
        _physicalChatHistory.value = historyManager?.loadChatHistory(RavanaCategory.PHYSICAL)?.ifEmpty { 
            listOf(RavanaChatMessage("assistant", "Ready to move? I'm your Ravana Fitness Coach. Ask me about workouts or recovery! 🏋️")) 
        } ?: emptyList()
        
        _mentalChatHistory.value = historyManager?.loadChatHistory(RavanaCategory.MENTAL)?.ifEmpty { 
            listOf(RavanaChatMessage("assistant", "Find your calm. I'm your Ravana Wellness Guide. Let's talk about sleep, stress, and focus. 🧘")) 
        } ?: emptyList()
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

    fun getHistoryFlow(category: RavanaCategory) = when(category) {
        RavanaCategory.FOOD -> _foodChatHistory
        RavanaCategory.MACROS -> _macrosChatHistory
        RavanaCategory.PHYSICAL -> _physicalChatHistory
        RavanaCategory.MENTAL -> _mentalChatHistory
    }

    fun sendRavanaMessage(category: RavanaCategory, userQuery: String) {
        if (userQuery.isBlank()) return
        
        val historyFlow = getHistoryFlow(category)
        val userMsg = RavanaChatMessage("user", userQuery)
        historyFlow.value += userMsg
        historyManager?.saveChatHistory(category, historyFlow.value)
        _isRavanaTyping.value = true
        
        viewModelScope.launch {
            try {
                val basePrompt = when(category) {
                    RavanaCategory.FOOD -> "You are Ravana, a world-class nutritionist. Help the user (name: ${_userName.value}) understand their food and suggest healthier alternatives. Suggest deep nutritional insights."
                    RavanaCategory.MACROS -> "You are Ravana, a metabolic specialist. Focus on macro-nutrient distribution and calorie targets for user ${_userName.value}."
                    RavanaCategory.PHYSICAL -> "You are Ravana, an elite fitness coach. Provide workout advice and recovery tips for user ${_userName.value}."
                    RavanaCategory.MENTAL -> "You are Ravana, a mindfulness coach. Focus on sleep, stress management, and mental clarity for user ${_userName.value}."
                }
                
                // --- Memory Integration ---
                val memoryWindow = historyFlow.value.takeLast(11).dropLast(1) // Last 10 messages excluding the current user message
                val messages = mutableListOf<Message>()
                messages.add(Message(role = "system", content = listOf(Content("text", basePrompt))))
                
                memoryWindow.forEach { msg ->
                    messages.add(Message(role = msg.role, content = listOf(Content("text", msg.content))))
                }
                messages.add(Message(role = "user", content = listOf(Content("text", userQuery))))
                
                val request = NvidiaChatRequest(messages = messages)
                
                val token = BuildConfig.NVAPI_KEY.replace("\"", "").trim()
                val response = RetrofitClient.api.analyzeImage("Bearer $token", request)
                val reply = response.choices.firstOrNull()?.message?.content ?: "Sorry, I'm having trouble connecting right now."
                
                historyFlow.value += RavanaChatMessage("assistant", reply)
                historyManager?.saveChatHistory(category, historyFlow.value)
            } catch (e: Exception) {
                historyFlow.value += RavanaChatMessage("assistant", "I encountered an error: ${e.message}")
            } finally {
                _isRavanaTyping.value = false
            }
        }
    }

    fun saveMultipliedResult(rawMarkdown: String, multiplier: Int) {
        val dateString = SimpleDateFormat("MMM dd, yyyy - hh:mm a", Locale.getDefault()).format(Date())
        val multiplierNote = if (multiplier > 1) "\n\n**Note: User selected ${multiplier}x portion.**" else ""
        
        val newItem = HistoryItem(
            imagePath = "",
            nutritionText = rawMarkdown + multiplierNote,
            mode = "Online",
            dateString = dateString,
            timestamp = System.currentTimeMillis()
        )
        
        viewModelScope.launch(Dispatchers.IO) {
            kbManager?.learnFromMarkdown(rawMarkdown)
            historyManager?.saveHistoryItem(newItem)
            val history = historyManager?.loadHistory() ?: emptyList()
            withContext(Dispatchers.Main) {
                _historyList.value = history
                updateDailyStats(history)
                _nutritionState.value = NutritionState.Idle
                _selectedImageBitmap.value = null
            }
        }
    }

    private fun saveResultToHistory(resultText: String, mode: String) {
        val dateString = SimpleDateFormat("MMM dd, yyyy - hh:mm a", Locale.getDefault()).format(Date())
        val item = HistoryItem(
            imagePath = "",
            nutritionText = resultText,
            mode = mode,
            dateString = dateString,
            timestamp = System.currentTimeMillis()
        )
        viewModelScope.launch(Dispatchers.IO) {
            historyManager?.saveHistoryItem(item)
            val history = historyManager?.loadHistory() ?: emptyList()
            withContext(Dispatchers.Main) {
                _historyList.value = history
                updateDailyStats(history)
            }
        }
    }

    fun deleteHistoryItem(item: HistoryItem) {
        viewModelScope.launch(Dispatchers.IO) {
            historyManager?.deleteHistoryItem(item)
            val history = historyManager?.loadHistory() ?: emptyList()
            withContext(Dispatchers.Main) {
                _historyList.value = history
                updateDailyStats(history)
            }
        }
    }

    fun resetNutritionState() {
        _nutritionState.value = NutritionState.Idle
        _selectedImageBitmap.value = null
    }


    fun clearAllHistory() {
        historyManager?.clearHistory()
        _historyList.value = emptyList()
        historyManager?.clearAllChatHistory()
        loadAllChatHistories()
    }

    fun resetProfile() {
        sharedPrefs?.edit()?.clear()?.apply()
        _userName.value = ""
        _userAvatarBase64.value = ""
        _weightKg.value = 70f
        _heightCm.value = 170f
        _historyList.value = emptyList()
        historyManager?.clearHistory()
        historyManager?.clearAllChatHistory()
        loadAllChatHistories()
    }

    fun syncCommunityKnowledge() {
        viewModelScope.launch {
            _syncStatus.value = "Syncing with Global Lab..."
            // Points to your actual repo and master branch
            val communityUrl = "https://raw.githubusercontent.com/A-PRAVEEN2006/FoodLens/master/macros.json"
            val result = kbManager?.syncWithCommunity(communityUrl) ?: (false to "Manager not initialized")
            
            _syncStatus.value = result.second
        }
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

        viewModelScope.launch {
            if (_isOfflineMode.value) {
                val result = withContext(Dispatchers.IO) {
                    offlineClassifier?.infer(bitmap) ?: "Offline Classifier not available."
                }
                saveResultToHistory(result, "Offline")
                _nutritionState.value = NutritionState.Success(result)
                return@launch
            }

            try {
                val base64Image = withContext(Dispatchers.Default) {
                    compressAndEncodeImage(bitmap)
                }
                val request = NvidiaChatRequest(
                    messages = listOf(
                        Message(
                            role = "user",
                            content = listOf(
                                 Content(
                                    type = "text",
                                    text = "Analyze this food image like Ravana, a pro nutritionist. Strictly follow this structure:\n1. 'Food Name: ' followed by the meal name.\n2. 'Tags: ' followed by dietary tags.\n3. 'Score: ' followed by a Health Score from 1 to 10 (e.g. 'Score: 8/10').\n4. 'Confidence Score (S): ' followed by your prediction confidence from 0.0 to 1.0 (e.g. 'Confidence Score (S): 0.98').\n5. A Markdown table breaking down the Main Dish and all Side Dishes separately. The table must have columns: Item, Amount, Calories, Protein, Carbs, Fats, Fiber.\nExample Table:\n| Item | Amount | Calories | Protein | Carbs | Fats | Fiber |\n|---|---|---|---|---|---|---|\n| Chicken Biryani | 1 plate | 389 | 24g | 45g | 20g | 2g |\n| Boiled Egg | 1 piece | 68 | 6g | 1g | 5g | 0g |\n| **Total** | | **457** | **30g** | **46g** | **25g** | **2g** |\nEnsure the 'Total' row is at the bottom. Do not include introductory text."
                                ),
                                Content(
                                    type = "image_url",
                                    imageUrl = ImageUrl("data:image/jpeg;base64,$base64Image")
                                )
                            )
                        )
                    )
                )

                val token = BuildConfig.NVAPI_KEY.replace("\"", "").trim()
                val authHeader = "Bearer $token"
                
                val response = withContext(Dispatchers.IO) {
                    RetrofitClient.api.analyzeImage(authHeader, request)
                }
                val resultText = response.choices.firstOrNull()?.message?.content ?: "No analysis available."
                
                saveResultToHistory(resultText, "Online")
                _nutritionState.value = NutritionState.Success(resultText)

                // Orbit 1: Extremely Resilient Extraction (Diagnostic Mode)
                val fuzzyScoreMatch = Regex("(?:confidence|trust|score|s).*?([\\d.]+)", RegexOption.IGNORE_CASE).find(resultText)
                val s = fuzzyScoreMatch?.groupValues?.get(1)?.toFloatOrNull() ?: 0f
                
                // Append trust info to result for UI feedback
                val diagnosticResult = resultText + "\n\n(Diagnostic) Trust Score extracted: ${(s * 100).toInt()}%"
                _nutritionState.value = NutritionState.Success(diagnosticResult)

                if (s > 0.85f) { // Slightly lower for broader testing
                    val nameMatch = Regex("(?:food name|item|dish):.*?\\*?\\*?(.+?)\\*?\\*?(\n|$)", RegexOption.IGNORE_CASE).find(resultText)
                    val label = nameMatch?.groupValues?.get(1)?.trim() ?: "mixed_meal"
                    
                    trainingCacheManager?.saveGoldData(bitmap, label, s)
                    
                    // Delay slightly then refresh to ensure file sync
                    viewModelScope.launch {
                        delay(200)
                        refreshLearningStatus(trainingCacheManager?.getAllSamples()?.size ?: 0)
                    }
                }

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
                
                if (connection.responseCode == 200) {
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
                    _nutritionState.value = NutritionState.Error("API Network Error: ${connection.responseCode}")
                }
            } catch (e: Exception) {
                e.printStackTrace()
                _nutritionState.value = NutritionState.Error(e.message ?: "Unknown scanning error.")
            }
        }
    }

    private fun compressAndEncodeImage(originalBitmap: Bitmap): String {
        val maxWidth = 1024
        val maxHeight = 1024
        val width = originalBitmap.width
        val height = originalBitmap.height

        val scaleFactor = minOf(maxWidth.toFloat() / width, maxHeight.toFloat() / height, 1.0f)

        val scaledBitmap = if (scaleFactor < 1.0f) {
            val matrix = Matrix()
            matrix.postScale(scaleFactor, scaleFactor)
            Bitmap.createBitmap(originalBitmap, 0, 0, width, height, matrix, true)
        } else originalBitmap

        val outputStream = ByteArrayOutputStream()
        scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 80, outputStream)
        return Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
    }

    fun refreshLearningStatus(context: android.content.Context? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val samples = trainingCacheManager?.getAllSamples()?.size ?: 0
            val personalized = java.io.File(context?.filesDir ?: trainingCacheManager?.let { context?.filesDir }, "Local_Weight_Delta.bin").exists()
            withContext(Dispatchers.Main) {
                _learningProgress.value = samples
                _isPersonalized.value = personalized
            }
        }
    }
    
    // Internal helper for faster updates
    private fun refreshLearningStatus(count: Int) {
        _learningProgress.value = count
    }

    fun triggerManualLearning(context: android.content.Context) {
        _isLearningActive.value = true
        ModelPersonalizationWorker.runManual(context)
        
        // Mock a brief loading state for UX
        viewModelScope.launch {
            delay(3000)
            refreshLearningStatus(context)
            _isLearningActive.value = false
        }
    }
}
