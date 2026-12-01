package com.devpulse.domain.model

data class DownloadItem(
    val fileName: String,
    val localPath: String,
    val sizeBytes: Long,
    val mimeType: String,
    val downloadedAtMs: Long
) {
    val isApk: Boolean get() = fileName.endsWith(".apk", ignoreCase = true)
}

sealed interface InAppDownloadState {
    data object Idle : InAppDownloadState
    data class Downloading(
        val fileName: String,
        val progressPercent: Int,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : InAppDownloadState
    data class Completed(val item: DownloadItem) : InAppDownloadState
    data class Failed(val fileName: String, val message: String) : InAppDownloadState
}
