package com.example.downloader

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

sealed class DownloadState {
    object Idle : DownloadState()
    data class Downloading(val progressPercent: Int, val downloadedMB: Float, val totalMB: Float) : DownloadState()
    data class Success(val file: File) : DownloadState()
    data class Error(val message: String) : DownloadState()
}

class ModelDownloader(private val context: Context) {
    private val client = OkHttpClient()

    fun downloadModel(url: String, fileName: String): Flow<DownloadState> = flow {
        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Android; Mobile) Verxio/1.0")
                .build()
            val response = client.newCall(request).execute()

            if (!response.isSuccessful) {
                emit(DownloadState.Error("Failed to download: HTTP ${response.code}"))
                return@flow
            }

            val body = response.body
            if (body == null) {
                emit(DownloadState.Error("Empty response body"))
                return@flow
            }

            val totalBytes = body.contentLength()
            val totalMB = totalBytes / (1024f * 1024f)

            // Save to context.filesDir to ensure privacy and scoped storage compliance
            val destinationFile = File(context.filesDir, fileName)
            val inputStream = body.byteStream()
            val outputStream = FileOutputStream(destinationFile)

            var downloadedBytes = 0L
            val buffer = ByteArray(8 * 1024)
            var bytesRead: Int
            var lastProgressEmit = -1

            inputStream.use { input ->
                outputStream.use { output ->
                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        output.write(buffer, 0, bytesRead)
                        downloadedBytes += bytesRead

                        if (totalBytes > 0) {
                            val progressPercent = ((downloadedBytes * 100) / totalBytes).toInt()
                            if (progressPercent > lastProgressEmit) {
                                val downloadedMB = downloadedBytes / (1024f * 1024f)
                                emit(DownloadState.Downloading(progressPercent, downloadedMB, totalMB))
                                lastProgressEmit = progressPercent
                            }
                        }
                    }
                }
            }

            // Verify file integrity (Simple check: Does the downloaded size match Content-Length?)
            if (totalBytes > 0 && destinationFile.length() != totalBytes) {
                destinationFile.delete()
                emit(DownloadState.Error("File integrity check failed: Size mismatch. Expected $totalBytes, got ${destinationFile.length()}"))
            } else {
                emit(DownloadState.Success(destinationFile))
            }
        } catch (e: Exception) {
            emit(DownloadState.Error(e.localizedMessage ?: "Unknown error occurred"))
        }
    }.flowOn(Dispatchers.IO)
}
