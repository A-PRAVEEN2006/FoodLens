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
import java.nio.MappedByteBuffer

class OfflineClassifier(private val context: Context) {

    private var interpreter: Interpreter? = null
    private var labels = listOf<String>()
    private val kbManager = KnowledgeBaseManager(context)
    
    // Defaulting to 224 (Standard for Teachable Machine & MobileNet)
    private val modelInputSize = 224

    // Hardcoded Fallback Database
    private val fallbackNutritionDatabase = mapOf(
        "idli" to mapOf("Total Calories" to "(2 pieces) 116 kcal", "Protein" to "4 g", "Carbohydrates" to "24 g", "Fats" to "0.4 g", "Fiber" to "1.5 g", "Sugars" to "0 g", "Sodium" to "70 mg"),
        "dosa" to mapOf("Total Calories" to "(1 plain) 133 kcal", "Protein" to "3 g", "Carbohydrates" to "29 g", "Fats" to "0.5 g", "Fiber" to "1 g", "Sugars" to "0 g", "Sodium" to "94 mg"),
        "biryani" to mapOf("Total Calories" to "(1 cup) 350 kcal", "Protein" to "12 g", "Carbohydrates" to "45 g", "Fats" to "12 g", "Fiber" to "2 g", "Sugars" to "1 g", "Sodium" to "800 mg"),
        "vada" to mapOf("Total Calories" to "(1 piece) 97 kcal", "Protein" to "3 g", "Carbohydrates" to "12 g", "Fats" to "4.5 g", "Fiber" to "2 g", "Sugars" to "0 g", "Sodium" to "120 mg"),
        "pongal" to mapOf("Total Calories" to "(1 cup) 212 kcal", "Protein" to "6 g", "Carbohydrates" to "31 g", "Fats" to "11 g", "Fiber" to "4 g", "Sugars" to "0.5 g", "Sodium" to "450 mg"),
        "sambar" to mapOf("Total Calories" to "(1 bowl) 130 kcal", "Protein" to "5 g", "Carbohydrates" to "18 g", "Fats" to "4 g", "Fiber" to "5 g", "Sugars" to "4 g", "Sodium" to "550 mg")
    )

    fun initialize() {
        try {
            val modelBuffer: MappedByteBuffer = FileUtil.loadMappedFile(context, "model.tflite")
            val options = Interpreter.Options()
            interpreter = Interpreter(modelBuffer, options)
            labels = FileUtil.loadLabels(context, "labels.txt")
        } catch (e: Exception) {
            e.printStackTrace()
            // Assets missing: model.tflite or labels.txt
        }
    }

    fun infer(bitmap: Bitmap): String {
        val tflite = interpreter ?: return "Offline Engine Not Ready.\nPlease ensure 'model.tflite' and 'labels.txt' are in assets."
        if (labels.isEmpty()) return "Labels not loaded."

        try {
            // Robust Preprocessing: Center Crop then Resize to avoid distortion
            val shortestSide = Math.min(bitmap.width, bitmap.height)
            val imageProcessor = ImageProcessor.Builder()
                .add(ResizeWithCropOrPadOp(shortestSide, shortestSide)) // Create a square
                .add(ResizeOp(modelInputSize, modelInputSize, ResizeOp.ResizeMethod.BILINEAR))
                .add(NormalizeOp(127.5f, 127.5f)) // Teachable Machine standard [-1, 1]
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
                if (floats[i] > maxProb) {
                    maxProb = floats[i]
                    maxIdx = i
                }
            }

            if (maxIdx != -1 && maxProb > 0.4f) {
                val className = labels[maxIdx]
                val key = className.lowercase().trim()
                val confidence = (maxProb * 100).toInt()

                // Check Dynamic Knowledge Base first, then fallback
                val kb = kbManager.getAllKnowledge()
                val db = kb[key] ?: fallbackNutritionDatabase[key]

                return if (db != null) {
                    val sb = StringBuilder()
                    sb.append("Class: $className\n")
                    sb.append("| Nutrient | Amount |\n")
                    sb.append("| --- | --- |\n")
                    db.forEach { (nutrient, amount) ->
                        sb.append("| $nutrient | $amount |\n")
                    }
                    sb.append("\n(Offline Confidence: $confidence%)")
                    sb.toString()
                } else {
                    "Class: $className\n\nIdentified offline, but no nutritional data for this specific item yet.\n(Offline Confidence: $confidence%)"
                }
            } else {
                val prob = (maxProb * 100).toInt()
                return "Class: Unknown\n\nLow confidence ($prob%). Please try a clearer photo or use Online Mode."
            }
        } catch (e: Exception) {
            e.printStackTrace()
            return "Offline Inference Error: ${e.message}"
        }
    }

    fun close() {
        interpreter?.close()
        interpreter = null
    }
}
