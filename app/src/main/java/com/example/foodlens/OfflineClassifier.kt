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
            var maxIdx = -1
            var maxProb = -1f

            for (i in floats.indices) {
                if (floats[i] > maxProb) {
                    maxProb = floats[i]
                    maxIdx = i
                }
            }

            if (maxIdx != -1) {
                val confidence = (maxProb * 100).toInt()
                return "Offline Prediction:\n-------------------\nClass: ${labels[maxIdx]}\nConfidence: $confidence%"
            }
        } catch (e: Exception) {
            e.printStackTrace()
            return "Inference Error: ${e.message}"
        }
        return "Classification Failed"
    }

    fun close() {
        interpreter?.close()
        interpreter = null
    }
}
