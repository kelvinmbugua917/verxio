package com.example.ui.screens

import android.app.Activity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.downloader.DownloadState
import com.example.models.GenAiModel
import com.example.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelLibraryScreen(
    viewModel: MainViewModel,
    onNavigateBack: () -> Unit
) {
    val availableModels by viewModel.modelRepository.availableModels.collectAsState()
    val downloadedModels by viewModel.modelRepository.downloadedModels.collectAsState()
    val downloadState by viewModel.currentDownloadState.collectAsState()
    val context = LocalContext.current

    var modelRequiringCode by remember { mutableStateOf<GenAiModel?>(null) }
    var enteredCode by remember { mutableStateOf("") }
    var codeError by remember { mutableStateOf(false) }

    if (modelRequiringCode != null) {
        AlertDialog(
            onDismissRequest = { 
                modelRequiringCode = null 
                enteredCode = ""
                codeError = false
            },
            title = { Text("Access Code Required") },
            text = {
                Column {
                    Text("Please enter the passcode to access ${modelRequiringCode?.name}.")
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = enteredCode,
                        onValueChange = { enteredCode = it; codeError = false },
                        isError = codeError,
                        singleLine = true,
                        label = { Text("Passcode") }
                    )
                    if (codeError) {
                        Text("Incorrect passcode.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (enteredCode == modelRequiringCode?.accessCode) {
                        viewModel.startDownload(modelRequiringCode!!)
                        modelRequiringCode = null
                        enteredCode = ""
                        codeError = false
                    } else {
                        codeError = true
                    }
                }) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = { 
                    modelRequiringCode = null
                    enteredCode = ""
                    codeError = false
                }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Model Library") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.purgeAllData() }) {
                        Icon(Icons.Default.Delete, contentDescription = "Purge All Data")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (downloadState !is DownloadState.Idle) {
                DownloadBanner(downloadState, viewModel)
            }

            Text(
                "Available Models",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(16.dp)
            )

            LazyColumn(modifier = Modifier.weight(1f)) {
                items(availableModels) { model ->
                    val isDownloaded = downloadedModels.any { it.name.startsWith(model.id) }
                    ModelListItem(
                        model = model,
                        isDownloaded = isDownloaded,
                        onDownload = {
                            if (model.requiresCode) {
                                modelRequiringCode = model
                            } else {
                                viewModel.startDownload(model)
                            }
                        },
                        onLoad = {
                            val file = downloadedModels.find { it.name.startsWith(model.id) }
                            if (file != null) {
                                viewModel.loadModel(file)
                                onNavigateBack()
                            }
                        },
                        onDelete = {
                            val file = downloadedModels.find { it.name.startsWith(model.id) }
                            if (file != null) viewModel.modelRepository.deleteModel(file)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun DownloadBanner(state: DownloadState, viewModel: MainViewModel) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            when (state) {
                is DownloadState.Downloading -> {
                    Text("Downloading... ${state.progressPercent}%")
                    LinearProgressIndicator(
                        progress = { state.progressPercent / 100f },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                    Text("${"%.2f".format(state.downloadedMB)} MB / ${"%.2f".format(state.totalMB)} MB", style = MaterialTheme.typography.bodySmall)
                }
                is DownloadState.Error -> {
                    Text("Error: ${state.message}", color = MaterialTheme.colorScheme.error)
                    Button(onClick = { viewModel.resetDownloadState() }) {
                        Text("Dismiss")
                    }
                }
                is DownloadState.Success -> {
                    Text("Download Complete!", color = MaterialTheme.colorScheme.primary)
                    Button(onClick = { viewModel.resetDownloadState() }) {
                        Text("Dismiss")
                    }
                }
                DownloadState.Idle -> {}
            }
        }
    }
}

@Composable
fun ModelListItem(
    model: GenAiModel,
    isDownloaded: Boolean,
    onDownload: () -> Unit,
    onLoad: () -> Unit,
    onDelete: () -> Unit
) {
    ListItem(
        headlineContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(model.name)
                if (model.requiresCode) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        Icons.Default.Lock,
                        contentDescription = "Access Code Required",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        supportingContent = { Text("Size: ${model.sizeBytes / (1024 * 1024)} MB") },
        trailingContent = {
            if (isDownloaded) {
                Row {
                    IconButton(onClick = onLoad) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Load Model")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete Model")
                    }
                }
            } else {
                IconButton(onClick = onDownload) {
                    Icon(Icons.Default.Download, contentDescription = "Download Model")
                }
            }
        }
    )
    HorizontalDivider()
}
