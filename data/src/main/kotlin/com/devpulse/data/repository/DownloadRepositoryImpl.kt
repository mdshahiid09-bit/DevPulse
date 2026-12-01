package com.devpulse.data.repository

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.devpulse.data.local.AccountStore
import com.devpulse.domain.model.DownloadItem
import com.devpulse.domain.model.InAppDownloadState
import com.devpulse.domain.repository.DownloadRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DownloadRepositoryImpl @Inject constructor(
    private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val accountStore: AccountStore
) : DownloadRepository {

    private val downloadsDir: File
        get() = File(context.filesDir, "downloads").apply { mkdirs() }

    private fun sanitizeFileName(raw: String): String {
        val clean = File(raw).name.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return clean.ifBlank { "download_${System.currentTimeMillis()}" }
    }

    private fun inferMimeType(fileName: String, serverMime: String?): String {
        if (!serverMime.isNullOrBlank() && serverMime != "application/octet-stream") return serverMime
        return when {
            fileName.endsWith(".apk", true) -> "application/vnd.android.package-archive"
            fileName.endsWith(".zip", true) -> "application/zip"
            fileName.endsWith(".tar.gz", true) || fileName.endsWith(".tgz", true) -> "application/gzip"
            fileName.endsWith(".json", true) -> "application/json"
            fileName.endsWith(".kt", true) || fileName.endsWith(".txt", true) || fileName.endsWith(".md", true) -> "text/plain"
            else -> "application/octet-stream"
        }
    }

    override fun downloadFile(
        url: String,
        fileName: String,
        mimeType: String?,
        useAuthHeader: Boolean
    ): Flow<InAppDownloadState> = flow {
        val safeName = sanitizeFileName(fileName)
        emit(InAppDownloadState.Downloading(safeName, 0, 0L, -1L))

        val reqBuilder = Request.Builder().url(url)
        if (url.contains("api.github.com")) {
            reqBuilder.header("Accept", "application/octet-stream")
        }
        if (useAuthHeader) {
            val token = accountStore.getActiveToken()
            if (!token.isNullOrBlank()) {
                reqBuilder.header("Authorization", "Bearer $token")
            }
        }

        val response = okHttpClient.newCall(reqBuilder.build()).execute()
        if (!response.isSuccessful) {
            emit(InAppDownloadState.Failed(safeName, "Download failed (${response.code}): ${response.message}"))
            return@flow
        }

        val body = response.body ?: run {
            emit(InAppDownloadState.Failed(safeName, "Empty response body"))
            return@flow
        }

        val resolvedMime = inferMimeType(safeName, mimeType ?: body.contentType()?.toString())
        val outFile = File(downloadsDir, safeName)
        val tmpFile = File(downloadsDir, "$safeName.part")
        val total = body.contentLength()
        var downloaded = 0L

        body.byteStream().use { input ->
            FileOutputStream(tmpFile).use { output ->
                val buffer = ByteArray(8192)
                var read: Int
                var lastPct = -1
                while (input.read(buffer).also { read = it } != -1) {
                    output.write(buffer, 0, read)
                    downloaded += read
                    val pct = if (total > 0) ((downloaded * 100) / total).toInt().coerceIn(0, 100) else -1
                    if (pct != lastPct || total <= 0) {
                        lastPct = pct
                        emit(InAppDownloadState.Downloading(safeName, pct.coerceAtLeast(0), downloaded, total))
                    }
                }
            }
        }

        if (outFile.exists()) outFile.delete()
        check(tmpFile.renameTo(outFile)) { "Failed to finalize downloaded file" }

        val item = DownloadItem(
            fileName = safeName,
            localPath = outFile.absolutePath,
            sizeBytes = outFile.length(),
            mimeType = resolvedMime,
            downloadedAtMs = outFile.lastModified()
        )
        emit(InAppDownloadState.Completed(item))
    }.flowOn(Dispatchers.IO)

    override suspend fun listDownloads(): List<DownloadItem> = withContext(Dispatchers.IO) {
        downloadsDir.listFiles()
            ?.filter { it.isFile && !it.name.endsWith(".part") }
            ?.sortedByDescending { it.lastModified() }
            ?.map { f ->
                DownloadItem(
                    fileName = f.name,
                    localPath = f.absolutePath,
                    sizeBytes = f.length(),
                    mimeType = inferMimeType(f.name, null),
                    downloadedAtMs = f.lastModified()
                )
            }
            ?: emptyList()
    }

    override suspend fun deleteDownload(localPath: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val f = File(localPath).canonicalFile
            val root = downloadsDir.canonicalFile
            require(f.path.startsWith(root.path + File.separator)) { "Invalid download path" }
            check(f.delete()) { "Failed to delete file" }
        }
    }

    override suspend fun exportToPublicDownloads(
        localPath: String,
        fileName: String,
        mimeType: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(localPath)
            require(src.exists()) { "Downloaded file not found" }
            val safeName = sanitizeFileName(fileName)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/DevPulse")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Could not create entry in Downloads")
                resolver.openOutputStream(uri)?.use { out ->
                    src.inputStream().use { inp -> inp.copyTo(out) }
                } ?: throw IllegalStateException("Could not write to Downloads")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                "Saved to Downloads/DevPulse/$safeName"
            } else {
                @Suppress("DEPRECATION")
                val pubDir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "DevPulse").apply {
                    mkdirs()
                }
                val dst = File(pubDir, safeName)
                src.copyTo(dst, overwrite = true)
                "Saved to ${dst.absolutePath}"
            }
        }
    }
}
