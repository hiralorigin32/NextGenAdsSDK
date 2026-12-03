package com.ogmediaapps.nextgen.ads.common.utils

import android.os.Environment
import android.os.StatFs

internal object StorageHelper {
    private const val MIN_REQUIRED_BYTES = 10L * 1024L * 1024L

    fun isStorageAvailable(): Boolean {
        return try {
            val path = Environment.getDataDirectory()
            val stat = StatFs(path.path)
            val availableBytes = stat.availableBlocksLong * stat.blockSizeLong
            availableBytes >= MIN_REQUIRED_BYTES
        } catch (e: Exception) {
            false
        }
    }
}



