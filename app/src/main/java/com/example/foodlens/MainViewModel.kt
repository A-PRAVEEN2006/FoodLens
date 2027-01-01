package com.example.foodlens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.foodlens.api.GeminiClient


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

    private val _currentScanMode = MutableStateFlow("Online")
    val currentScanMode: StateFlow<String> = _currentScanMode.asStateFlow()

    private val _selectedImageBitmap = MutableStateFlow<Bitmap?>(null)
    val selectedImageBitmap: StateFlow<Bitmap?> = _selectedImageBitmap.asStateFlow()

    private val _isOfflineMode = MutableStateFlow(false)
    val isOfflineMode: StateFlow<Boolean> = _isOfflineMode.asStateFlow()

    private var offlineVlmManager: OfflineVlmManager? = null
    private var historyManager: HistoryManager? = null

    private val _selectedVlmModel = MutableStateFlow(OfflineVlmModel.FAST_VLM_0_5B)
    val selectedVlmModel: StateFlow<OfflineVlmModel> = _selectedVlmModel.asStateFlow()

    private val _downloadedVlmModels = MutableStateFlow<Set<OfflineVlmModel>>(emptySet())
    val downloadedVlmModels: StateFlow<Set<OfflineVlmModel>> = _downloadedVlmModels.asStateFlow()

    private val _vlmDownloadState = MutableStateFlow<VlmDownloadState>(VlmDownloadState.Idle)
    val vlmDownloadState: StateFlow<VlmDownloadState> = _vlmDownloadState.asStateFlow()

    private val _hfToken = MutableStateFlow("")
    val hfToken: StateFlow<String> = _hfToken.asStateFlow()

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
            
            if (offlineVlmManager == null) {
                val manager = OfflineVlmManager(context.applicationContext)
                offlineVlmManager = manager
                viewModelScope.launch {
                    manager.selectedModel.collect { _selectedVlmModel.value = it }
                }
                viewModelScope.launch {
                    manager.downloadedModels.collect { _downloadedVlmModels.value = it }
                }
                viewModelScope.launch {
                    manager.downloadState.collect { _vlmDownloadState.value = it }
                }
                viewModelScope.launch {
                    manager.hfToken.collect { _hfToken.value = it }
                }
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
                val parsed = NutritionParser.parse(item.nutritionText, applyMultiplier = true)
                cals += parsed.calories
                prot += parsed.protein
                carbs += parsed.carbs
                fats += parsed.fats
                fiber += parsed.fiber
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

    fun selectVlmModel(model: OfflineVlmModel) {
        offlineVlmManager?.selectModel(model)
    }

    fun saveHfToken(token: String) {
        offlineVlmManager?.saveHfToken(token)
    }

    fun downloadVlmModel(model: OfflineVlmModel, tokenOverride: String? = null) {
        viewModelScope.launch {
            offlineVlmManager?.downloadModel(model, tokenOverride)
        }
    }

    fun cancelVlmDownload() {
        offlineVlmManager?.cancelDownload()
    }

    fun deleteVlmModel(model: OfflineVlmModel) {
        viewModelScope.launch {
            offlineVlmManager?.deleteModel(model)
        }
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
                
                // --- Gemini Integration ---
                val memoryWindow = historyFlow.value.takeLast(11).dropLast(1)
                
                // Gemini requires history to start with a "user" message and alternate.
                // We drop any leading "model" messages from the Ravana initial prompts.
                val history = memoryWindow
                    .map { msg ->
                        val role = if (msg.role == "assistant") "model" else "user"
                        role to msg.content
                    }
                    .dropWhile { it.first == "model" } 


                
                val reply = if (_isOfflineMode.value) {
                    val manager = offlineVlmManager
                    if (manager == null) {
                        "Offline AI engine is still initializing. Please try again."
                    } else {
                        manager.chat(userQuery, basePrompt, history)
                    }
                } else {
                    GeminiClient.chat(userQuery, basePrompt, history)
                }

                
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
            mode = _currentScanMode.value,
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
        _todayStats.value = DailyStats()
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
        _todayStats.value = DailyStats()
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
        offlineVlmManager?.close()
    }

    fun setImageBitmap(bitmap: Bitmap?) {
        _selectedImageBitmap.value = bitmap
        _nutritionState.value = NutritionState.Idle
    }

    private fun lookupFallbackNutrition(foodName: String): String? {
        val target = foodName.lowercase().trim()
        val kb = kbManager?.getAllKnowledge().orEmpty()
        val match = kb[target]
            ?: kb.entries.firstOrNull { (k, _) ->
                target.contains(k.lowercase()) || k.lowercase().contains(target)
            }?.value
            ?: return null

        val cals = match["Total Calories"] ?: match["Calories"] ?: "0 kcal"
        val protein = match["Protein"] ?: "0 g"
        val carbs = match["Carbohydrates"] ?: match["Carbs"] ?: "0 g"
        val fats = match["Fats"] ?: match["Fat"] ?: "0 g"
        val fiber = match["Fiber"] ?: "0 g"

        return """
            Food Name: $foodName
            Tags: Offline KB Estimate
            | Nutrient | Amount |
            |---|---|
            | Total Calories | $cals |
            | Protein | $protein |
            | Carbohydrates | $carbs |
            | Fats | $fats |
            | Fiber | $fiber |
        """.trimIndent()
    }

    fun calculateNutrition() {
        val bitmap = _selectedImageBitmap.value ?: return
        _nutritionState.value = NutritionState.Loading

        viewModelScope.launch {
            val prompt = "Analyze this food image like Ravana, a pro nutritionist. Strictly follow this structure:\n1. 'Food Name: ' followed by the meal name (e.g., Food Name: Chicken Biryani).\n2. 'Tags: ' followed by dietary tags.\n3. 'Score: ' followed by a Health Score from 1 to 10 (e.g. 'Score: 8/10').\n4. 'Confidence Score (S): ' followed by your prediction confidence from 0.0 to 1.0 (e.g. 'Confidence Score (S): 0.98').\n5. A Markdown table breaking down the Main Dish and all Side Dishes separately. The table must have columns: Item, Amount, Calories, Protein, Carbs, Fats, Fiber.\nExample Table:\n| Item | Amount | Calories | Protein | Carbs | Fats | Fiber |\n|---|---|---|---|---|---|---|\n| Chicken Biryani | 1 plate | 389 | 24g | 45g | 20g | 2g |\n| Boiled Egg | 1 piece | 68 | 6g | 1g | 5g | 0g |\n| **Total** | | **457** | **30g** | **46g** | **25g** | **2g** |\nEnsure the 'Total' row is at the bottom. Do not include introductory text."

            if (_isOfflineMode.value) {
                val manager = offlineVlmManager
                val model = _selectedVlmModel.value
                _currentScanMode.value = "Offline (${model.shortName})"
                if (manager == null || !manager.isModelDownloaded(model)) {
                    _nutritionState.value = NutritionState.Error(
                        "Offline model '${model.displayName}' is not downloaded yet. Open Profile → Offline AI Models to download FastVLM 0.5B or Gemma 3n E2B."
                    )
                    return@launch
                }
                val offlinePrompt = """
                    Identify this food accurately (pay attention to regional/Indian dishes such as biryani, dosa, idli, parotta, sambar, curd rice vs fried rice).
                    Estimate nutrition for one serving. Reply ONLY as a markdown table using this exact format (no paragraph text):
                    Food Name: <dish name>
                    | Nutrient | Amount |
                    |---|---|
                    | Total Calories | <number> kcal |
                    | Protein | <number> g |
                    | Carbohydrates | <number> g |
                    | Fats | <number> g |
                    | Fiber | <number> g |
                """.trimIndent()
                val resultText = manager.analyzeImage(bitmap, offlinePrompt)
                if (resultText.startsWith("Error:")) {
                    _nutritionState.value = NutritionState.Error(resultText)
                } else {
                    val parsed = NutritionParser.parse(resultText, applyMultiplier = false)
                    val hasMacros = parsed.calories > 0f || parsed.protein > 0f || parsed.carbs > 0f || parsed.fats > 0f
                    val finalText = when {
                        !hasMacros && parsed.foodName != "Mixed Meal" ->
                            lookupFallbackNutrition(parsed.foodName) ?: resultText
                        hasMacros && !resultText.contains("|---|") -> """
                            Food Name: ${parsed.foodName}
                            Tags: Offline (${model.shortName})
                            | Nutrient | Amount |
                            |---|---|
                            | Total Calories | ${parsed.calories.toInt()} kcal |
                            | Protein | ${"%.1f".format(parsed.protein)} g |
                            | Carbohydrates | ${"%.1f".format(parsed.carbs)} g |
                            | Fats | ${"%.1f".format(parsed.fats)} g |
                            | Fiber | ${"%.1f".format(parsed.fiber)} g |
                        """.trimIndent()
                        else -> resultText
                    }
                    _nutritionState.value = NutritionState.Success(finalText)
                }
                return@launch
            }

            try {
                _currentScanMode.value = "Online"
                val resultText = GeminiClient.analyzeImage(bitmap, prompt)
                if (resultText.startsWith("Error:")) {
                    _nutritionState.value = NutritionState.Error(resultText)
                } else {
                    _nutritionState.value = NutritionState.Success(resultText)
                }

            } catch (e: Exception) {
                e.printStackTrace()
                _nutritionState.value = NutritionState.Error(e.message ?: "An unknown error occurred")
            }
        }
    }

    fun fetchBarcodeNutrition(barcode: String) {
        _nutritionState.value = NutritionState.Loading
        _currentScanMode.value = "Barcode"
        viewModelScope.launch(Dispatchers.IO) {
            var connection: java.net.HttpURLConnection? = null
            try {
                val url = java.net.URL("https://world.openfoodfacts.org/api/v0/product/$barcode.json")
                connection = url.openConnection() as java.net.HttpURLConnection
                connection.requestMethod = "GET"
                connection.connectTimeout = 10000
                connection.readTimeout = 10000
                
                if (connection.responseCode == 200) {
                    val response = connection.inputStream.bufferedReader().use { it.readText() }
                    
                    val jsonResponse = org.json.JSONObject(response)
                    if (jsonResponse.optInt("status", 0) == 1) {
                        val product = jsonResponse.getJSONObject("product")
                        val productName = product.optString("product_name", "Unknown Product").ifBlank { "Unknown Product" }
                        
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
            } finally {
                connection?.disconnect()
            }
        }
    }
}
