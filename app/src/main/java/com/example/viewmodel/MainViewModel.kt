package com.example.viewmodel

import android.app.Application
import android.app.Activity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.billing.BillingManager
import com.example.data.AppDatabase
import com.example.data.ChatRepository
import com.example.data.ChatMessage
import com.example.downloader.DownloadState
import com.example.downloader.ModelDownloader
import com.example.engine.OnDeviceEngine
import com.example.hardware.HardwareCheck
import com.example.models.GenAiModel
import com.example.models.ModelRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

enum class ThemeMode { AUTO, LIGHT, DARK }

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val hardwareCheck = HardwareCheck(application)
    private val downloader = ModelDownloader(application)
    val modelRepository = ModelRepository(application, downloader, hardwareCheck)
    
    private val chatDao = AppDatabase.getDatabase(application).chatDao()
    private val chatRepository = ChatRepository(chatDao)
    
    private val engine = OnDeviceEngine(application)
    private val billingManager = BillingManager(application)

    val isProUser: StateFlow<Boolean> = billingManager.isPro

    private val _themeMode = MutableStateFlow(ThemeMode.AUTO)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    val messages: StateFlow<List<ChatMessage>> = chatRepository.allMessages.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _activeModelName = MutableStateFlow<String?>("No Model Loaded")
    val activeModelName: StateFlow<String?> = _activeModelName.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _currentDownloadState = MutableStateFlow<DownloadState>(DownloadState.Idle)
    val currentDownloadState: StateFlow<DownloadState> = _currentDownloadState.asStateFlow()

    // Used to hold the in-progress AI response
    private val _streamingMessage = MutableStateFlow<String?>(null)
    val streamingMessage: StateFlow<String?> = _streamingMessage.asStateFlow()

    override fun onCleared() {
        super.onCleared()
        viewModelScope.launch {
            engine.unloadModel()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
    }

    fun launchPurchaseFlow(activity: Activity) {
        billingManager.launchBillingFlow(activity)
    }

    fun startDownload(model: GenAiModel) {
        val downloadFlow = modelRepository.downloadModel(model)
        if (downloadFlow == null) {
            _currentDownloadState.value = DownloadState.Error("Hardware constraint failed. Not enough RAM or Storage.")
            return
        }

        viewModelScope.launch {
            downloadFlow.collect { state ->
                _currentDownloadState.value = state
                if (state is DownloadState.Success) {
                    modelRepository.refreshDownloadedModels()
                    // Revert to idle after a few seconds if desired, or keep Success
                }
            }
        }
    }

    fun resetDownloadState() {
        _currentDownloadState.value = DownloadState.Idle
    }

    fun loadModel(file: File) {
        viewModelScope.launch {
            _activeModelName.value = "Loading ${file.name}..."
            val success = engine.loadModel(file.absolutePath)
            if (success) {
                _activeModelName.value = file.name
            } else {
                _activeModelName.value = "Failed to load ${file.name}"
            }
        }
    }
    
    fun clearChat() {
        viewModelScope.launch {
            chatRepository.clearHistory()
        }
    }
    
    fun purgeAllData() {
        clearChat()
        modelRepository.deleteAllModels()
        viewModelScope.launch {
            engine.unloadModel()
            _activeModelName.value = "No Model Loaded"
        }
    }

    fun sendMessage(text: String) {
        if (text.isBlank()) return
        
        viewModelScope.launch {
            chatRepository.insert(ChatMessage(role = "user", content = text))
        
            _isGenerating.value = true
            var currentResponse = ""
            _streamingMessage.value = currentResponse
            
            engine.generateResponse(text).collect { token ->
                currentResponse += token
                _streamingMessage.value = currentResponse
            }
            
            // Once generation is done, save it to the database
            chatRepository.insert(ChatMessage(role = "model", content = currentResponse))
            _streamingMessage.value = null
            _isGenerating.value = false
        }
    }
}
