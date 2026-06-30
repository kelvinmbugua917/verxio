package com.example.hardware

import android.app.ActivityManager
import android.content.Context
import android.os.Environment
import android.os.StatFs

data class HardwareInfo(
    val totalRamBytes: Long,
    val availableRamBytes: Long,
    val availableStorageBytes: Long
)

class HardwareCheck(private val context: Context) {
    fun getHardwareInfo(): HardwareInfo {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memoryInfo)

        val path = Environment.getDataDirectory()
        val stat = StatFs(path.path)
        val availableStorage = stat.availableBlocksLong * stat.blockSizeLong

        return HardwareInfo(
            totalRamBytes = memoryInfo.totalMem,
            availableRamBytes = memoryInfo.availMem,
            availableStorageBytes = availableStorage
        )
    }

    fun canDownloadModel(modelSizeBytes: Long): Boolean {
        val info = getHardwareInfo()
        // Model must not exceed 70% of available RAM
        val maxAllowedRam = (info.availableRamBytes * 0.7).toLong()
        
        // Check storage as well (need space to download)
        val hasEnoughStorage = info.availableStorageBytes > modelSizeBytes

        return modelSizeBytes <= maxAllowedRam && hasEnoughStorage
    }
}
