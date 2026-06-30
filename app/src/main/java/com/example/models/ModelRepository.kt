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
    val requiresCode: Boolean = false,
    val accessCode: String? = null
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
        // Models supported by MediaPipe / LlmInference
        _availableModels.value = listOf(
            GenAiModel(
                id = "lfm2.5-230m",
                name = "LFM 2.5 230M",
                url = "https://huggingface.co/LiquidAI/LFM2.5-230M-GGUF/resolve/main/LFM2.5-230M-Q4_K_M.gguf",
                sizeBytes = 230_000_000L
            ),
            GenAiModel(
                id = "lfm2.5-350m",
                name = "LFM 2.5 350M",
                url = "https://huggingface.co/LiquidAI/LFM2.5-350M-GGUF/resolve/main/LFM2.5-350M-Q4_K_M.gguf",
                sizeBytes = 350_000_000L
            ),
            GenAiModel(
                id = "blade",
                name = "Blade",
                url = "https://huggingface.co/mlabonne/Qwen3-0.6B-abliterated-GGUF/resolve/main/qwen3-0.6b-abliterated.q4_k_m.gguf",
                sizeBytes = 600_000_000L,
                requiresCode = true,
                accessCode = "blade2024" // A simulated passcode for accessing this model
            ),
            GenAiModel(
                id = "qwen3-0.6b",
                name = "Qwen 3 0.6B",
                url = "https://huggingface.co/unsloth/Qwen3-0.6B-GGUF/resolve/main/Qwen3-0.6B-Q4_K_M.gguf",
                sizeBytes = 600_000_000L
            ),
            GenAiModel(
                id = "minicpm5-1b",
                name = "MiniCPM 5 1B",
                url = "https://huggingface.co/openbmb/MiniCPM5-1B-GGUF/resolve/main/MiniCPM5-1B-Q4_K_M.gguf",
                sizeBytes = 1_000_000_000L
            ),
            GenAiModel(
                id = "embedding-gemma-300m",
                name = "Embedding Gemma 300M",
                url = "https://huggingface.co/google/embeddinggemma-300m/resolve/main/model.safetensors",
                sizeBytes = 300_000_000L
            )
        )
        refreshDownloadedModels()
    }

    fun refreshDownloadedModels() {
        val files = context.filesDir.listFiles { _, name -> 
            name.endsWith(".bin") || name.endsWith(".gguf") || name.endsWith(".safetensors")
        }
        _downloadedModels.value = files?.toList() ?: emptyList()
    }

    fun downloadModel(model: GenAiModel): Flow<DownloadState>? {
        if (!hardwareCheck.canDownloadModel(model.sizeBytes)) {
            return null // Hardware constraint failed
        }
        val extension = when {
            model.url.endsWith(".gguf") -> ".gguf"
            model.url.endsWith(".safetensors") -> ".safetensors"
            else -> ".bin"
        }
        val fileName = "${model.id}$extension"
        return downloader.downloadModel(model.url, fileName)
    }

    fun deleteModel(file: File) {
        if (file.exists()) {
            file.delete()
            refreshDownloadedModels()
        }
    }

    fun deleteAllModels() {
        val files = context.filesDir.listFiles { _, name -> 
            name.endsWith(".bin") || name.endsWith(".gguf") || name.endsWith(".safetensors")
        }
        files?.forEach { it.delete() }
        refreshDownloadedModels()
    }
}
