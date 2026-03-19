package com.example.foodlens

import android.content.Context
import android.graphics.Bitmap
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.support.common.FileUtil
import org.tensorflow.lite.support.common.ops.NormalizeOp
import org.tensorflow.lite.support.image.ImageProcessor
import org.tensorflow.lite.support.image.TensorImage
import org.tensorflow.lite.support.image.ops.ResizeOp
import java.nio.MappedByteBuffer

class OfflineClassifier(private val context: Context) {

    private var interpreter: Interpreter? = null
    private var labels = listOf<String>()
    
    // Defaulting to 224 based on standard MobileNet/Colab configs
    private val modelInputSize = 224

    fun initialize() {
        try {
            val modelBuffer: MappedByteBuffer = FileUtil.loadMappedFile(context, "food_adulteration_model.tflite")
            val options = Interpreter.Options()
            interpreter = Interpreter(modelBuffer, options)
            labels = FileUtil.loadLabels(context, "labels.txt")
        } catch (e: Exception) {
            e.printStackTrace()
            // Model files missing from assets/
        }
    }

    fun infer(bitmap: Bitmap): String {
        val tflite = interpreter ?: return "Model not initialized.\nPlease ensure 'food_adulteration_model.tflite' and 'labels.txt' are in the assets folder."
        if (labels.isEmpty()) return "Labels not loaded."

        try {
            // Preprocess Image 
            val imageProcessor = ImageProcessor.Builder()
                .add(ResizeOp(modelInputSize, modelInputSize, ResizeOp.ResizeMethod.BILINEAR))
                // Normalizes values from [0, 255] to [0, 1]. Change to NormalizeOp(127.5f, 127.5f) if model expects [-1, 1].
                .add(NormalizeOp(0f, 255f)) 
                .build()

            var tensorImage = TensorImage(org.tensorflow.lite.DataType.FLOAT32)
            val argbBitmap = if (bitmap.config == Bitmap.Config.ARGB_8888) bitmap else bitmap.copy(Bitmap.Config.ARGB_8888, true) ?: bitmap
            tensorImage.load(argbBitmap)
            tensorImage = imageProcessor.process(tensorImage)

            val probabilityBuffer = org.tensorflow.lite.support.tensorbuffer.TensorBuffer.createFixedSize(
                intArrayOf(1, labels.size), org.tensorflow.lite.DataType.FLOAT32
            )

            tflite.run(tensorImage.buffer, probabilityBuffer.buffer)

            val floats = probabilityBuffer.floatArray
            // Attempt to find the maximal matching probability
        var maxIdx = 0
        var maxProb = 0f
        for (i in labels.indices) {
            if (floats[i] > maxProb) {
                maxProb = floats[i]
                maxIdx = i
            }
        }

        val confidence = (maxProb * 100).toInt()
        
        // Static Lookup Dictionary mapping to Kaggle's standard "Indian Food Images" dataset labels
        val nutritionDatabase = mapOf(
            "idli" to mapOf("Total Calories" to "(2 pieces) 116 kcal", "Protein" to "4 g", "Carbohydrates" to "24 g", "Fats" to "0.4 g", "Fiber" to "1.5 g", "Sugars" to "0 g", "Sodium" to "70 mg"),
            "dosa" to mapOf("Total Calories" to "(1 plain) 133 kcal", "Protein" to "3 g", "Carbohydrates" to "29 g", "Fats" to "0.5 g", "Fiber" to "1 g", "Sugars" to "0 g", "Sodium" to "94 mg"),
            "biryani" to mapOf("Total Calories" to "(1 cup) 350 kcal", "Protein" to "12 g", "Carbohydrates" to "45 g", "Fats" to "12 g", "Fiber" to "2 g", "Sugars" to "1 g", "Sodium" to "800 mg"),
            "vada" to mapOf("Total Calories" to "(1 piece) 97 kcal", "Protein" to "3 g", "Carbohydrates" to "12 g", "Fats" to "4.5 g", "Fiber" to "2 g", "Sugars" to "0 g", "Sodium" to "120 mg"),
            "pongal" to mapOf("Total Calories" to "(1 cup) 212 kcal", "Protein" to "6 g", "Carbohydrates" to "31 g", "Fats" to "11 g", "Fiber" to "4 g", "Sugars" to "0.5 g", "Sodium" to "450 mg"),
            "sambar" to mapOf("Total Calories" to "(1 bowl) 130 kcal", "Protein" to "5 g", "Carbohydrates" to "18 g", "Fats" to "4 g", "Fiber" to "5 g", "Sugars" to "4 g", "Sodium" to "550 mg")
        )

        return if (confidence >= 50) {
            val className = labels[maxIdx]
            val key = className.lowercase()
            
            // Format to perfectly mirror Nvidia's dynamic markdown table!
            if (nutritionDatabase.containsKey(key)) {
                val db = nutritionDatabase[key]!!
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
                "Class: $className\n\nNo offline nutritional data logged for this specific food yet.\n(Offline Confidence: $confidence%)"
            }
        } else {
            "Class: Unknown\n\nConfidence too low ($confidence%). Please take a clearer photo."
        }
        } catch (e: Exception) {
            e.printStackTrace()
            return "Inference Error: ${e.message}"
        }
    }

    fun close() {
        interpreter?.close()
        interpreter = null
    }
}
