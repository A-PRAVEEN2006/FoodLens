package com.example.foodlens

import android.content.Context
import android.graphics.Bitmap
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.support.common.FileUtil
import org.tensorflow.lite.support.common.ops.NormalizeOp
import org.tensorflow.lite.support.image.ImageProcessor
import org.tensorflow.lite.support.image.TensorImage
import org.tensorflow.lite.support.image.ops.ResizeOp
import org.tensorflow.lite.support.image.ops.ResizeWithCropOrPadOp
import java.io.File
import java.nio.MappedByteBuffer

class OfflineClassifier(private val context: Context) {

    private var interpreter: Interpreter? = null
    private var labels = listOf<String>()
    private val kbManager = KnowledgeBaseManager(context)
    
    // Defaulting to 224 (Standard for Teachable Machine & MobileNet)
    private val modelInputSize = 224

    // Hardcoded Fallback Database
    private val fallbackNutritionDatabase = mapOf(
        "idli" to mapOf("Total Calories" to "116 kcal", "Protein" to "4 g", "Carbohydrates" to "24 g", "Fats" to "0.4 g", "Fiber" to "1.5 g", "Sugars" to "0 g", "Sodium" to "70 mg"),
        "dosa" to mapOf("Total Calories" to "133 kcal", "Protein" to "3 g", "Carbohydrates" to "29 g", "Fats" to "0.5 g", "Fiber" to "1 g", "Sugars" to "0 g", "Sodium" to "94 mg"),
        "biryani" to mapOf("Total Calories" to "350 kcal", "Protein" to "12 g", "Carbohydrates" to "45 g", "Fats" to "12 g", "Fiber" to "2 g", "Sugars" to "1 g", "Sodium" to "800 mg"),
        "vada" to mapOf("Total Calories" to "97 kcal", "Protein" to "3 g", "Carbohydrates" to "12 g", "Fats" to "4 g", "Fiber" to "2 g", "Sugars" to "1 g", "Sodium" to "180 mg"),
        "pongal" to mapOf("Total Calories" to "212 kcal", "Protein" to "5 g", "Carbohydrates" to "32 g", "Fats" to "7 g", "Fiber" to "3 g", "Sugars" to "0 g", "Sodium" to "450 mg"),
        "sambar" to mapOf("Total Calories" to "150 kcal", "Protein" to "6 g", "Carbohydrates" to "18 g", "Fats" to "4 g", "Fiber" to "5 g", "Sugars" to "2 g", "Sodium" to "600 mg")
    )

    private var biasMap = mutableMapOf<String, Float>()

    fun initialize() {
        try {
            val modelBuffer: MappedByteBuffer = FileUtil.loadMappedFile(context, "model.tflite")
            
            val options = Interpreter.Options()
            interpreter = Interpreter(modelBuffer, options)
            labels = FileUtil.loadLabels(context, "labels.txt")

            // Load Local Personalization Biases (Orbit 2)
            val deltaFile = File(context.filesDir, "Local_Weight_Delta.bin")
            if (deltaFile.exists()) {
                val jsonStr: String = deltaFile.readText()
                val type: java.lang.reflect.Type = object : com.google.gson.reflect.TypeToken<Map<String, Float>>() {}.type
                biasMap = com.google.gson.Gson().fromJson(jsonStr, type)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun infer(bitmap: Bitmap): String {
        val tflite = interpreter ?: return "Offline Engine Not Ready."
        if (labels.isEmpty()) return "Labels not loaded."

        try {
            val shortestSide = Math.min(bitmap.width, bitmap.height)
            val imageProcessor = ImageProcessor.Builder()
                .add(ResizeWithCropOrPadOp(shortestSide, shortestSide))
                .add(ResizeOp(modelInputSize, modelInputSize, ResizeOp.ResizeMethod.BILINEAR))
                .add(NormalizeOp(127.5f, 127.5f))
                .build()

            var tensorImage = TensorImage(org.tensorflow.lite.DataType.FLOAT32)
            tensorImage.load(bitmap)
            tensorImage = imageProcessor.process(tensorImage)

            val probabilityBuffer = org.tensorflow.lite.support.tensorbuffer.TensorBuffer.createFixedSize(
                intArrayOf(1, labels.size), org.tensorflow.lite.DataType.FLOAT32
            )

            tflite.run(tensorImage.buffer, probabilityBuffer.buffer)

            val floats = probabilityBuffer.floatArray
            var maxIdx = -1
            var maxProb = 0f
            
            for (i in floats.indices) {
                val label = labels[i].lowercase().trim()
                // Apply "Knowledge Overdrive" bias from personalization
                val bias = biasMap[label] ?: 1.0f
                val biasedProb = floats[i] * bias

                if (biasedProb > maxProb) {
                    maxProb = biasedProb
                    maxIdx = i
                }
            }

            if (maxIdx != -1 && maxProb > 0.3f) {
                val className = labels[maxIdx]
                val key = className.lowercase().trim()
                val confidence = (maxProb * 100).toInt().coerceAtMost(100)

                val kb = kbManager.getAllKnowledge()
                val db = kb[key] ?: fallbackNutritionDatabase[key]

                val sb = StringBuilder()
                sb.append("Food Name: **$className**\n")
                sb.append("Tags: Offline\n")
                sb.append("Score: ${confidence / 10}/10\n")
                sb.append("Confidence Score (S): $maxProb\n\n")
                sb.append("| Item | Amount | Calories | Protein | Carbs | Fats | Fiber |\n")
                sb.append("|---|---|---|---|---|---|---|\n")
                
                val cal = db?.get("Total Calories")?.replace("kcal", "")?.trim() ?: "0"
                val pro = db?.get("Protein") ?: "0g"
                val carb = db?.get("Carbohydrates") ?: "0g"
                val fat = db?.get("Fats") ?: "0g"
                val fib = db?.get("Fiber") ?: "0g"

                sb.append("| Main Dish | 1 serving | $cal | $pro | $carb | $fat | $fib |\n")
                sb.append("| **Total** | | **$cal** | **$pro** | **$carb** | **$fat** | **$fib** |\n")
                
                if (db == null) {
                    sb.append("\nNote: Nutrition facts missing from local offline database.")
                }
                sb.append("\n(Knowledge Overdrive: $confidence%)")
                return sb.toString()
            } else {
                return "Class: Unknown\n\nPlease try a clearer photo or use Online Mode."
            }
        } catch (e: Exception) {
            e.printStackTrace()
            return "Offline Error: ${e.message}"
        }
    }

    fun close() {
        interpreter?.close()
        interpreter = null
    }
}
