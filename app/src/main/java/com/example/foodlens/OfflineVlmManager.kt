package com.example.foodlens

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

enum class OfflineVlmModel(
    val id: String,
    val displayName: String,
    val shortName: String,
    val subtitle: String,
    val fileName: String,
    val downloadUrl: String,
    val expectedBytes: Long,
    val requiresHfToken: Boolean,
    val hfRepoUrl: String
) {
    FAST_VLM_0_5B(
        id = "fastvlm_0_5b",
        displayName = "FastVLM 0.5B",
        shortName = "FastVLM 0.5B",
        subtitle = "Lightweight & fast • ~1.1 GB • Open download",
        fileName = "FastVLM-0.5B.litertlm",
        downloadUrl = "https://huggingface.co/litert-community/FastVLM-0.5B/resolve/main/FastVLM-0.5B.litertlm",
        expectedBytes = 1_156_342_768L,
        requiresHfToken = false,
        hfRepoUrl = "https://huggingface.co/litert-community/FastVLM-0.5B"
    ),
    GEMMA_3N_E2B(
        id = "gemma_3n_e2b",
        displayName = "Gemma 3n E2B (int4)",
        shortName = "Gemma 3n E2B",
        subtitle = "Best Gemini-style accuracy • ~3.4 GB • HF token required",
        fileName = "gemma-3n-E2B-it-int4.litertlm",
        downloadUrl = "https://huggingface.co/google/gemma-3n-E2B-it-litert-lm/resolve/main/gemma-3n-E2B-it-int4.litertlm",
        expectedBytes = 3_655_827_456L,
        requiresHfToken = true,
        hfRepoUrl = "https://huggingface.co/google/gemma-3n-E2B-it-litert-lm"
    );

    companion object {
        fun fromId(id: String?): OfflineVlmModel =
            entries.find { it.id == id } ?: FAST_VLM_0_5B
    }
}

sealed class VlmDownloadState {
    object Idle : VlmDownloadState()
    data class Downloading(
        val model: OfflineVlmModel,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : VlmDownloadState() {
        val progress: Float
            get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    }
    data class Ready(val model: OfflineVlmModel) : VlmDownloadState()
    data class Error(val model: OfflineVlmModel, val message: String) : VlmDownloadState()
}

class OfflineVlmManager(private val context: Context) {

    companion object {
        private const val PREF_SELECTED_MODEL = "offline_vlm_selected_model"
        private const val PREF_HF_TOKEN = "hf_access_token"
        private const val SECURE_PREFS_NAME = "FoodLensSecurePrefs"
        private const val SETTINGS_PREFS_NAME = "FoodLensSettings"
        private const val MODELS_DIR = "offline_vlms"
        private const val MAX_IMAGE_DIM = 768
        private const val TAG = "OfflineVlmManager"
    }

    private data class BackendPair(val label: String, val text: () -> Backend, val vision: () -> Backend)

    private val backendCandidates = listOf(
        BackendPair("CPU+CPU", { Backend.CPU() }, { Backend.CPU() }),
        BackendPair("GPU+GPU", { Backend.GPU() }, { Backend.GPU() })
    )

    private val settingsPrefs = context.getSharedPreferences(SETTINGS_PREFS_NAME, Context.MODE_PRIVATE)
    private val securePrefs = runCatching {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            SECURE_PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }.getOrNull() ?: settingsPrefs

    private val modelsDir = File(context.filesDir, MODELS_DIR).apply { mkdirs() }
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val engineMutex = Mutex()
    private var activeEngine: Engine? = null
    private var activeEngineModel: OfflineVlmModel? = null
    private var activeBackendIndex: Int = -1
    private var downloadJob: Job? = null

    private val _selectedModel = MutableStateFlow(
        OfflineVlmModel.fromId(settingsPrefs.getString(PREF_SELECTED_MODEL, OfflineVlmModel.FAST_VLM_0_5B.id))
    )
    val selectedModel: StateFlow<OfflineVlmModel> = _selectedModel.asStateFlow()

    private val _downloadedModels = MutableStateFlow(computeDownloadedModels())
    val downloadedModels: StateFlow<Set<OfflineVlmModel>> = _downloadedModels.asStateFlow()

    private val _downloadState = MutableStateFlow<VlmDownloadState>(VlmDownloadState.Idle)
    val downloadState: StateFlow<VlmDownloadState> = _downloadState.asStateFlow()

    private val _hfToken = MutableStateFlow(securePrefs.getString(PREF_HF_TOKEN, "") ?: "")
    val hfToken: StateFlow<String> = _hfToken.asStateFlow()

    fun modelFile(model: OfflineVlmModel): File = File(modelsDir, model.fileName)
    private fun partFile(model: OfflineVlmModel): File = File(modelsDir, "${model.fileName}.part")

    private fun computeDownloadedModels(): Set<OfflineVlmModel> =
        OfflineVlmModel.entries.filter { modelFile(it).let { f -> f.exists() && f.length() > 1_000_000L } }.toSet()

    fun isModelDownloaded(model: OfflineVlmModel = _selectedModel.value): Boolean =
        _downloadedModels.value.contains(model)

    fun refreshDownloadedModels() {
        _downloadedModels.value = computeDownloadedModels()
    }

    fun selectModel(model: OfflineVlmModel) {
        if (_selectedModel.value == model) return
        settingsPrefs.edit().putString(PREF_SELECTED_MODEL, model.id).apply()
        _selectedModel.value = model
        // Release currently loaded engine so the newly selected model loads on next inference
        if (activeEngineModel != model) {
            releaseEngineInternal()
        }
    }

    fun saveHfToken(token: String) {
        val cleaned = token.trim()
        securePrefs.edit().putString(PREF_HF_TOKEN, cleaned).apply()
        _hfToken.value = cleaned
    }

    suspend fun downloadModel(model: OfflineVlmModel, tokenOverride: String? = null) {
        withContext(Dispatchers.IO) {
            val target = modelFile(model)
            val temp = partFile(model)
            if (target.exists() && target.length() > 1_000_000L) {
                refreshDownloadedModels()
                _downloadState.value = VlmDownloadState.Ready(model)
                return@withContext
            }

            val token = (tokenOverride ?: _hfToken.value).trim()
            if (model.requiresHfToken && token.isEmpty()) {
                _downloadState.value = VlmDownloadState.Error(
                    model,
                    "Hugging Face token required for ${model.displayName}. Accept the license on Hugging Face and enter your token below."
                )
                return@withContext
            }

            val existingBytes = if (temp.exists()) temp.length() else 0L
            val requestBuilder = Request.Builder()
                .url(model.downloadUrl)
                .apply {
                    if (existingBytes > 0L) {
                        addHeader("Range", "bytes=$existingBytes-")
                    }
                    if (token.isNotEmpty()) {
                        addHeader("Authorization", "Bearer $token")
                    }
                }

            try {
                downloadJob = coroutineContext[Job]
                httpClient.newCall(requestBuilder.build()).execute().use { response ->
                    when (response.code) {
                        401, 403 -> {
                            _downloadState.value = VlmDownloadState.Error(
                                model,
                                "Access denied (HTTP ${response.code}). Accept the model license on Hugging Face and verify your HF token."
                            )
                            return@withContext
                        }
                        416 -> {
                            // Partial file is already complete
                            if (temp.exists()) {
                                temp.renameTo(target)
                                refreshDownloadedModels()
                                _downloadState.value = VlmDownloadState.Ready(model)
                                return@withContext
                            }
                        }
                    }

                    if (!response.isSuccessful) {
                        _downloadState.value = VlmDownloadState.Error(
                            model,
                            "Download failed (HTTP ${response.code}). Please try again."
                        )
                        return@withContext
                    }

                    val body = response.body ?: run {
                        _downloadState.value = VlmDownloadState.Error(model, "Empty download response.")
                        return@withContext
                    }

                    val isResume = response.code == 206 && existingBytes > 0L
                    val contentLength = body.contentLength()
                    val totalBytes = when {
                        isResume && contentLength > 0L -> existingBytes + contentLength
                        contentLength > 0L -> contentLength
                        else -> model.expectedBytes
                    }

                    var downloaded = if (isResume) existingBytes else 0L
                    _downloadState.value = VlmDownloadState.Downloading(model, downloaded, totalBytes)

                    val buffer = ByteArray(64 * 1024)
                    var lastEmit = 0L

                    FileOutputStream(temp, isResume).use { out ->
                        body.byteStream().use { input ->
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                out.write(buffer, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastEmit > 150L || downloaded >= totalBytes) {
                                    _downloadState.value = VlmDownloadState.Downloading(model, downloaded, totalBytes)
                                    lastEmit = now
                                }
                            }
                            out.flush()
                        }
                    }

                    if (target.exists()) target.delete()
                    if (!temp.renameTo(target)) {
                        _downloadState.value = VlmDownloadState.Error(model, "Failed to finalize downloaded model file.")
                        return@withContext
                    }

                    refreshDownloadedModels()
                    _downloadState.value = VlmDownloadState.Ready(model)
                }
            } catch (_: CancellationException) {
                _downloadState.value = VlmDownloadState.Idle
            } catch (e: Exception) {
                _downloadState.value = VlmDownloadState.Error(model, e.message ?: "Download failed.")
            } finally {
                downloadJob = null
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _downloadState.value = VlmDownloadState.Idle
    }

    suspend fun deleteModel(model: OfflineVlmModel) {
        withContext(Dispatchers.IO) {
            if (activeEngineModel == model) {
                engineMutex.withLock { releaseEngineInternal() }
            }
            partFile(model).delete()
            modelFile(model).delete()
            refreshDownloadedModels()
            if (_downloadState.value is VlmDownloadState.Ready &&
                (_downloadState.value as VlmDownloadState.Ready).model == model
            ) {
                _downloadState.value = VlmDownloadState.Idle
            }
        }
    }

    private fun ensureEngine(model: OfflineVlmModel, startIndex: Int = 0): Pair<Engine, Int> {
        val existing = activeEngine
        if (existing != null && activeEngineModel == model && activeBackendIndex >= startIndex) {
            return existing to activeBackendIndex
        }
        releaseEngineInternal()

        val path = modelFile(model).absolutePath
        var lastError: Exception? = null
        for (i in startIndex until backendCandidates.size) {
            val candidate = backendCandidates[i]
            try {
                Log.d(TAG, "Initializing ${model.displayName} with ${candidate.label}")
                val config = EngineConfig(
                    modelPath = path,
                    backend = candidate.text(),
                    visionBackend = candidate.vision()
                )
                val engine = Engine(config).also { it.initialize() }
                activeEngine = engine
                activeEngineModel = model
                activeBackendIndex = i
                Log.d(TAG, "Initialized ${model.displayName} with ${candidate.label}")
                return engine to i
            } catch (e: Exception) {
                Log.e(TAG, "Init failed for ${model.displayName} with ${candidate.label}: ${e.message}", e)
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("Failed to initialize ${model.displayName} on any backend.")
    }

    suspend fun analyzeImage(bitmap: Bitmap, prompt: String): String = withContext(Dispatchers.IO) {
        val model = _selectedModel.value
        if (!isModelDownloaded(model)) {
            return@withContext "Error: Offline model '${model.displayName}' is not downloaded yet. Open Profile → Offline AI Models to download it."
        }

        val tempImage = File(context.cacheDir, "vlm_scan_${System.currentTimeMillis()}.jpg")
        try {
            val scaled = scaleBitmapIfNeeded(bitmap, MAX_IMAGE_DIM)
            FileOutputStream(tempImage).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }

            engineMutex.withLock {
                var nextIndex = 0
                var lastError: Exception? = null
                while (nextIndex < backendCandidates.size) {
                    val (engine, usedIndex) = ensureEngine(model, nextIndex)
                    val label = backendCandidates[usedIndex].label
                    try {
                        return@withLock engine.createConversation(ConversationConfig()).use { conversation ->
                            val message = Message.of(
                                Content.ImageFile(tempImage.absolutePath),
                                Content.Text(prompt)
                            )
                            val response = conversation.sendMessage(message)
                            val text = response.toString().trim()
                            Log.d(TAG, "Raw response ($label, len=${text.length}): ${text.take(500)}")
                            text.ifBlank { "Error: Empty response from ${model.displayName}." }
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "analyzeImage failed on $label: ${e.message}", e)
                        lastError = e
                        releaseEngineInternal()
                        nextIndex = usedIndex + 1
                    }
                }
                "Error: ${lastError?.message ?: "Offline VLM inference failed."}"
            }
        } catch (e: Exception) {
            Log.e(TAG, "analyzeImage outer error: ${e.message}", e)
            "Error: ${e.message ?: "Offline VLM inference failed."}"
        } finally {
            tempImage.delete()
        }
    }

    suspend fun chat(
        prompt: String,
        systemPrompt: String,
        history: List<Pair<String, String>>
    ): String = withContext(Dispatchers.IO) {
        val model = _selectedModel.value
        if (!isModelDownloaded(model)) {
            return@withContext "Offline AI model (${model.displayName}) is not downloaded yet. Go to Profile → Offline AI Models to download FastVLM 0.5B or Gemma 3n E2B."
        }

        try {
            engineMutex.withLock {
                val (engine, _) = ensureEngine(model)
                val fullPrompt = buildString {
                    appendLine("System: $systemPrompt")
                    appendLine()
                    history.takeLast(6).forEach { (role, text) ->
                        val label = if (role == "model" || role == "assistant") "Assistant" else "User"
                        appendLine("$label: $text")
                    }
                    appendLine("User: $prompt")
                    append("Assistant:")
                }

                engine.createConversation(ConversationConfig()).use { conversation ->
                    val response = conversation.sendMessage(Message.of(Content.Text(fullPrompt)))
                    response.toString().trim().ifBlank { "I couldn't generate an offline response right now." }
                }
            }
        } catch (e: Exception) {
            "Offline VLM Error: ${e.message ?: "Unable to reply."}"
        }
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= maxDim) return bitmap
        val scale = maxDim.toFloat() / longest.toFloat()
        val w = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val h = (bitmap.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, w, h, true)
    }

    private fun releaseEngineInternal() {
        runCatching { activeEngine?.close() }
        activeEngine = null
        activeEngineModel = null
        activeBackendIndex = -1
    }

    fun close() {
        cancelDownload()
        releaseEngineInternal()
    }
}
