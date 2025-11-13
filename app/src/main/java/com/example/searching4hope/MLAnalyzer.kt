package com.example.searching4hope

import android.content.Context
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

class MLAnalyzer(private val context: Context) {
    
    private var interpreter: Interpreter? = null
    
    init {
        loadModel()
    }
    
    private fun loadModel() {
        try {
            val modelBuffer = loadModelFile("sentiment_model.tflite")
            interpreter = Interpreter(modelBuffer)
        } catch (e: Exception) {
            // Fallback to keyword-based detection if model fails
        }
    }
    
    private fun loadModelFile(modelPath: String): MappedByteBuffer {
        val fileDescriptor = context.assets.openFd(modelPath)
        val inputStream = FileInputStream(fileDescriptor.fileDescriptor)
        val fileChannel = inputStream.channel
        val startOffset = fileDescriptor.startOffset
        val declaredLength = fileDescriptor.declaredLength
        return fileChannel.map(FileChannel.MapMode.READ_ONLY, startOffset, declaredLength)
    }
    
    fun analyzeSentiment(text: String): Float {
        return try {
            interpreter?.let { 
                val input = arrayOf(text)
                val output = Array(1) { FloatArray(2) } // [negative, positive]
                
                it.run(input, output)
                output[0][0] // Return negative sentiment score
            } ?: fallbackAnalysis(text)
        } catch (e: Exception) {
            fallbackAnalysis(text)
        }
    }
    
    private fun fallbackAnalysis(text: String): Float {
        // Fallback keyword-based analysis
        val sensitiveKeywords = listOf(
            "suicide", "kill myself", "end my life", "want to die",
            "depression", "hopeless", "self harm", "suicidal"
        )
        
        val lowerText = text.lowercase()
        val matchCount = sensitiveKeywords.count { lowerText.contains(it) }
        
        return if (matchCount > 0) 0.8f else 0.1f
    }
    
    fun isConcerning(text: String): Boolean {
        val negativeScore = analyzeSentiment(text)
        return negativeScore > 0.6f // High negative sentiment indicates concern
    }
}