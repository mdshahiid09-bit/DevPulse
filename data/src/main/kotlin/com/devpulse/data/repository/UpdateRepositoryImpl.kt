package com.devpulse.data.repository

import android.content.Context
import com.devpulse.data.remote.GitHubApiService
import com.devpulse.domain.model.AppUpdateInfo
import com.devpulse.domain.model.UpdateDownloadState
import com.devpulse.domain.repository.UpdateRepository
import com.devpulse.domain.usecase.CompareVersionsUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject

class UpdateRepositoryImpl @Inject constructor(
    private val context: Context,
    private val api: GitHubApiService,
    private val okHttpClient: OkHttpClient,
    private val compareVersions: CompareVersionsUseCase
) : UpdateRepository {

    override suspend fun checkForUpdate(
        owner: String,
        repo: String,
        currentVersion: String
    ): Result<AppUpdateInfo> = runCatching {
        val release = api.getLatestRelease(owner, repo)
        val apkAsset = release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
        val isNewer = compareVersions.isNewer(release.tagName, currentVersion)
        AppUpdateInfo(
            currentVersion = currentVersion,
            latestVersion = release.tagName,
            releaseName = release.name ?: release.tagName,
            changelog = release.body ?: "Bug fixes and improvements.",
            apkDownloadUrl = apkAsset?.browserDownloadUrl,
            apkName = apkAsset?.name,
            apkSizeBytes = apkAsset?.size ?: 0L,
            htmlUrl = release.htmlUrl,
            publishedAt = release.publishedAt ?: release.createdAt ?: "",
            isUpdateAvailable = isNewer
        )
    }

    override fun downloadApk(downloadUrl: String, fileName: String): Flow<UpdateDownloadState> = flow {
        emit(UpdateDownloadState.Downloading(0, 0L, 0L))
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val targetFile = File(updatesDir, fileName.ifBlank { "DevPulse-update.apk" })

        val request = Request.Builder().url(downloadUrl).build()
        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                emit(UpdateDownloadState.Failed("Download failed (HTTP ${response.code})"))
                return@flow
            }
            val body = response.body ?: run {
                emit(UpdateDownloadState.Failed("Empty APK response"))
                return@flow
            }
            val totalBytes = body.contentLength()
            var downloaded = 0L
            val buffer = ByteArray(16 * 1024)

            body.byteStream().use { input ->
                FileOutputStream(targetFile).use { output ->
                    var lastEmittedPct = -1
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val pct = if (totalBytes > 0) ((downloaded * 100) / totalBytes).toInt() else 0
                        if (pct != lastEmittedPct) {
                            lastEmittedPct = pct
                            emit(UpdateDownloadState.Downloading(pct, downloaded, totalBytes))
                        }
                    }
                }
            }
            emit(UpdateDownloadState.ReadyToInstall(targetFile.absolutePath))
        }
    }.flowOn(Dispatchers.IO)
}
