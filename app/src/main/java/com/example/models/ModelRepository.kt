package com.example.models

import android.content.Context
import com.example.downloader.DownloadState
import com.example.downloader.ModelDownloader
import com.example.hardware.HardwareCheck
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

data class GenAiModel(
    val id: String,
    val name: String,
    val url: String,
    val sizeBytes: Long,
    val isProRequired: Boolean
)

class ModelRepository(
    private val context: Context,
    private val downloader: ModelDownloader,
    private val hardwareCheck: HardwareCheck
) {
    private val _availableModels = MutableStateFlow<List<GenAiModel>>(emptyList())
    val availableModels: StateFlow<List<GenAiModel>> = _availableModels.asStateFlow()

    private val _downloadedModels = MutableStateFlow<List<File>>(emptyList())
    val downloadedModels: StateFlow<List<File>> = _downloadedModels.asStateFlow()

    init {
        // Hardcode some example Mediapipe compatible models (.bin)
        _availableModels.value = listOf(
            GenAiModel(
                id = "gemma-2b-int4",
                name = "Gemma 2B (INT4)",
                url = "https://huggingface.co/google/gemma-2b-it-cpu/resolve/main/gemma-2b-it-cpu-int4.bin",
                sizeBytes = 1_500_000_000L, // ~1.5 GB
                isProRequired = false
            ),
            GenAiModel(
                id = "phi-2-int4",
                name = "Phi-2 (INT4)",
                url = "https://huggingface.co/google/phi-2-cpu/resolve/main/phi-2-cpu-int4.bin",
                sizeBytes = 1_600_000_000L, // ~1.6 GB
                isProRequired = false
            ),
            GenAiModel(
                id = "falcon-7b-int4",
                name = "Falcon 7B (Pro)",
                url = "https://huggingface.co/google/falcon-7b-cpu/resolve/main/falcon-7b-cpu-int4.bin",
                sizeBytes = 4_500_000_000L, // ~4.5 GB
                isProRequired = true
            )
        )
        refreshDownloadedModels()
    }

    fun refreshDownloadedModels() {
        val files = context.filesDir.listFiles { _, name -> name.endsWith(".bin") }
        _downloadedModels.value = files?.toList() ?: emptyList()
    }

    fun downloadModel(model: GenAiModel): Flow<DownloadState>? {
        if (!hardwareCheck.canDownloadModel(model.sizeBytes)) {
            return null // Hardware constraint failed
        }
        val fileName = "${model.id}.bin"
        return downloader.downloadModel(model.url, fileName)
    }

    fun deleteModel(file: File) {
        if (file.exists()) {
            file.delete()
            refreshDownloadedModels()
        }
    }

    fun deleteAllModels() {
        val files = context.filesDir.listFiles { _, name -> name.endsWith(".bin") }
        files?.forEach { it.delete() }
        refreshDownloadedModels()
    }
}
