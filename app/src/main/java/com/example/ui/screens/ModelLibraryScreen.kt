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
    val isProUser by viewModel.isProUser.collectAsState()
    val context = LocalContext.current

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
            if (!isProUser) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Upgrade to Pro", style = MaterialTheme.typography.titleMedium)
                        Text("Unlock larger models (7B+) and advanced reasoning capabilities.", style = MaterialTheme.typography.bodyMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(onClick = { 
                            if (context is Activity) {
                                viewModel.launchPurchaseFlow(context)
                            }
                        }) {
                            Text("Upgrade with Google Pay")
                        }
                    }
                }
            }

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
                    val isDownloaded = downloadedModels.any { it.name == "${model.id}.bin" }
                    ModelListItem(
                        model = model,
                        isDownloaded = isDownloaded,
                        isProUser = isProUser,
                        onDownload = { viewModel.startDownload(model) },
                        onLoad = {
                            val file = downloadedModels.find { it.name == "${model.id}.bin" }
                            if (file != null) {
                                viewModel.loadModel(file)
                                onNavigateBack()
                            }
                        },
                        onDelete = {
                            val file = downloadedModels.find { it.name == "${model.id}.bin" }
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
    isProUser: Boolean,
    onDownload: () -> Unit,
    onLoad: () -> Unit,
    onDelete: () -> Unit
) {
    val isLocked = model.isProRequired && !isProUser

    ListItem(
        headlineContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(model.name)
                if (model.isProRequired) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        Icons.Default.Lock,
                        contentDescription = "Pro Required",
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
                IconButton(onClick = onDownload, enabled = !isLocked) {
                    Icon(Icons.Default.Download, contentDescription = "Download Model")
                }
            }
        }
    )
    HorizontalDivider()
}
