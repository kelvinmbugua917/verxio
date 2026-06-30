package com.example.engine

import android.content.Context
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.channels.SendChannel

/**
 * On-Device AI Engine using Google's MediaPipe Tasks GenAI.
 * This runs locally on the device (CPU/GPU) without requiring an internet connection
 * or custom NDK/C++ compilation. It supports .bin models like Gemma, Phi-2, and Falcon.
 */
class OnDeviceEngine(private val context: Context) {
    
    private var llmInference: LlmInference? = null
    var isLoaded = false
        private set
        
    private var currentChannel: SendChannel<String>? = null

    suspend fun loadModel(modelPath: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val options = LlmInference.LlmInferenceOptions.builder()
                .setModelPath(modelPath)
                .setMaxTokens(1024)
                .setResultListener { partialResult, done ->
                    currentChannel?.trySend(partialResult ?: "")
                    if (done) {
                        currentChannel?.close()
                        currentChannel = null
                    }
                }
                .build()
            
            llmInference = LlmInference.createFromOptions(context, options)
            isLoaded = true
            true
        } catch (e: Exception) {
            e.printStackTrace()
            isLoaded = false
            false
        }
    }

    suspend fun unloadModel() = withContext(Dispatchers.IO) {
        llmInference?.close()
        llmInference = null
        isLoaded = false
        currentChannel?.close()
        currentChannel = null
    }

    fun generateResponse(prompt: String): Flow<String> = callbackFlow {
        val inference = llmInference
        if (inference == null || !isLoaded) {
            trySend("Error: Model not loaded. Please download and load a model from the Library.")
            close()
            return@callbackFlow
        }
        
        currentChannel = this
        try {
            inference.generateResponseAsync(prompt)
        } catch (e: Exception) {
            trySend("\n[Error generating response: ${e.message}]")
            close()
            currentChannel = null
        }
        
        awaitClose { 
            currentChannel = null
        }
    }.flowOn(Dispatchers.IO)
}

