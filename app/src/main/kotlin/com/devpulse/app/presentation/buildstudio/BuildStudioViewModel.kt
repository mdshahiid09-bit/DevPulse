package com.devpulse.app.presentation.buildstudio

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devpulse.data.local.AccountStore
import com.devpulse.domain.model.CommitPushRequest
import com.devpulse.domain.model.FileEditChange
import com.devpulse.domain.model.RepoBranch
import com.devpulse.domain.model.Repository
import com.devpulse.domain.model.WorkflowArtifact
import com.devpulse.domain.model.WorkflowDefinition
import com.devpulse.domain.model.WorkflowRun
import com.devpulse.domain.repository.DeveloperToolsRepository
import com.devpulse.domain.repository.RepoRepository
import com.devpulse.domain.repository.WorkflowRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.zip.ZipInputStream
import javax.inject.Inject

data class AndroidProjectDetection(
    val hasGradleWrapper: Boolean = false,
    val hasAppModule: Boolean = false,
    val applicationId: String? = null,
    val versionName: String? = null,
    val hasExistingBuildWorkflow: Boolean = false,
    val existingWorkflowPath: String? = null
)

data class DownloadedApkInfo(
    val localPath: String,
    val fileName: String,
    val sizeBytes: Long,
    val packageId: String?,
    val versionName: String?
)

enum class BuildTargetType(val label: String, val gradleTask: String, val isSignedRelease: Boolean) {
    DEBUG_APK("Debug APK", "assembleDebug", false),
    RELEASE_APK("Release APK (Signed)", "assembleRelease", true),
    RELEASE_AAB("Release AAB (Signed)", "bundleRelease", true)
}

data class BuildStudioUiState(
    val repos: List<Repository> = emptyList(),
    val selectedRepo: Repository? = null,
    val branches: List<RepoBranch> = emptyList(),
    val selectedBranch: String = "main",
    val detection: AndroidProjectDetection? = null,
    val workflows: List<WorkflowDefinition> = emptyList(),
    val runs: List<WorkflowRun> = emptyList(),
    val selectedTarget: BuildTargetType = BuildTargetType.DEBUG_APK,
    val customGradleTask: String = "",
    val artifactsForRun: Map<Long, List<WorkflowArtifact>> = emptyMap(),
    val downloadedApk: DownloadedApkInfo? = null,
    val isDetecting: Boolean = false,
    val isBusy: Boolean = false,
    val configuredSecrets: Set<String> = emptySet(),
    val snackbarMessage: String? = null
)

@HiltViewModel
class BuildStudioViewModel @Inject constructor(
    private val context: Context,
    private val repoRepository: RepoRepository,
    private val workflowRepository: WorkflowRepository,
    private val devToolsRepository: DeveloperToolsRepository,
    private val okHttpClient: OkHttpClient,
    private val accountStore: AccountStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(BuildStudioUiState())
    val uiState: StateFlow<BuildStudioUiState> = _uiState.asStateFlow()

    init {
        loadRepos()
    }

    fun loadRepos() {
        viewModelScope.launch {
            val repos = repoRepository.fetchRepositories(perPage = 40).getOrElse {
                repoRepository.observeCachedRepositories().first()
            }
            _uiState.update { it.copy(repos = repos) }
            if (_uiState.value.selectedRepo == null && repos.isNotEmpty()) {
                val androidLikely = repos.firstOrNull {
                    it.language.equals("Kotlin", true) || it.language.equals("Java", true)
                } ?: repos.first()
                selectRepo(androidLikely)
            }
        }
    }

    fun selectRepo(repo: Repository) {
        _uiState.update {
            it.copy(
                selectedRepo = repo,
                selectedBranch = repo.defaultBranch,
                detection = null,
                runs = emptyList(),
                workflows = emptyList(),
                downloadedApk = null
            )
        }
        viewModelScope.launch {
            val branches = repoRepository.getBranches(repo.ownerLogin, repo.name).getOrDefault(emptyList())
            _uiState.update { it.copy(branches = branches) }
            inspectAndroidProject(repo, repo.defaultBranch)
            refreshBuilds()
        }
    }

    fun selectBranch(branch: String) {
        val repo = _uiState.value.selectedRepo ?: return
        _uiState.update { it.copy(selectedBranch = branch) }
        viewModelScope.launch {
            inspectAndroidProject(repo, branch)
        }
    }

    fun selectTarget(target: BuildTargetType) {
        _uiState.update { it.copy(selectedTarget = target) }
    }

    fun onCustomTaskChange(task: String) {
        _uiState.update { it.copy(customGradleTask = task) }
    }

    private suspend fun inspectAndroidProject(repo: Repository, branch: String) {
        _uiState.update { it.copy(isDetecting = true) }
        val rootItems = repoRepository.getContents(repo.ownerLogin, repo.name, "", branch).getOrDefault(emptyList())
        val hasWrapper = rootItems.any { it.name == "gradlew" }
        val hasApp = rootItems.any { it.isDirectory && it.name == "app" }

        var appId: String? = null
        var versionName: String? = null
        if (hasApp) {
            val appGradle = repoRepository.getFileContent(repo.ownerLogin, repo.name, "app/build.gradle.kts", branch)
                .getOrNull()?.content
                ?: repoRepository.getFileContent(repo.ownerLogin, repo.name, "app/build.gradle", branch)
                    .getOrNull()?.content
            if (appGradle != null) {
                appId = Regex("""applicationId\s*=?\s*["']([^"']+)["']""").find(appGradle)?.groupValues?.getOrNull(1)
                versionName = Regex("""versionName\s*=?\s*["']([^"']+)["']""").find(appGradle)?.groupValues?.getOrNull(1)
            }
        }

        val workflowFiles = repoRepository.getContents(repo.ownerLogin, repo.name, ".github/workflows", branch)
            .getOrDefault(emptyList())
        val existing = workflowFiles.firstOrNull {
            it.name.contains("android", ignoreCase = true) ||
                it.name.contains("ci", ignoreCase = true) ||
                it.name.contains("build", ignoreCase = true)
        }
        val secrets = repoRepository.getActionsSecrets(repo.ownerLogin, repo.name)
            .getOrDefault(emptyList())
            .map { it.name }
            .toSet()

        _uiState.update {
            it.copy(
                isDetecting = false,
                configuredSecrets = secrets,
                detection = AndroidProjectDetection(
                    hasGradleWrapper = hasWrapper,
                    hasAppModule = hasApp,
                    applicationId = appId,
                    versionName = versionName,
                    hasExistingBuildWorkflow = existing != null,
                    existingWorkflowPath = existing?.path
                )
            )
        }
    }

    fun refreshBuilds() {
        val repo = _uiState.value.selectedRepo ?: return
        viewModelScope.launch {
            val workflows = workflowRepository.getWorkflows(repo.ownerLogin, repo.name).getOrDefault(emptyList())
            val runs = workflowRepository.getWorkflowRuns(repo.ownerLogin, repo.name).getOrDefault(emptyList())
            _uiState.update { it.copy(workflows = workflows, runs = runs.take(15)) }
        }
    }

    fun installBuildWorkflowAndTrigger() {
        val repo = _uiState.value.selectedRepo ?: return
        val branch = _uiState.value.selectedBranch
        val target = _uiState.value.selectedTarget
        val task = _uiState.value.customGradleTask.trim().ifBlank { target.gradleTask }

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val workflowPath = ".github/workflows/devpulse-android-build.yml"
            val yaml = buildAndroidWorkflowYaml(defaultTask = task)
            val commitRes = repoRepository.commitAndPush(
                CommitPushRequest(
                    owner = repo.ownerLogin,
                    repo = repo.name,
                    baseBranch = branch,
                    targetBranch = branch,
                    createNewBranch = false,
                    commitMessage = "ci: configure DevPulse Android cloud build workflow",
                    changes = listOf(FileEditChange(path = workflowPath, newContent = yaml))
                )
            )
            if (commitRes.isFailure) {
                _uiState.update {
                    it.copy(isBusy = false, snackbarMessage = commitRes.exceptionOrNull()?.message ?: "Failed to commit workflow")
                }
                return@launch
            }

            // Refresh workflows to find the new workflow ID and dispatch
            val workflows = workflowRepository.getWorkflows(repo.ownerLogin, repo.name).getOrDefault(emptyList())
            val buildWf = workflows.firstOrNull { it.path == workflowPath } ?: workflows.firstOrNull()
            if (buildWf != null) {
                workflowRepository.triggerWorkflowDispatch(
                    owner = repo.ownerLogin,
                    repo = repo.name,
                    workflowId = buildWf.id,
                    ref = branch,
                    inputs = mapOf("gradle_task" to task)
                ).onSuccess {
                    _uiState.update {
                        it.copy(isBusy = false, snackbarMessage = "Cloud build triggered ($task) on $branch")
                    }
                    refreshBuilds()
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(isBusy = false, snackbarMessage = "Workflow committed, but dispatch failed: ${err.message}")
                    }
                }
            } else {
                _uiState.update {
                    it.copy(isBusy = false, snackbarMessage = "Workflow committed. Tap Refresh to trigger.")
                }
                refreshBuilds()
            }
        }
    }

    fun triggerExistingBuild() {
        val repo = _uiState.value.selectedRepo ?: return
        val branch = _uiState.value.selectedBranch
        val target = _uiState.value.selectedTarget
        val task = _uiState.value.customGradleTask.trim().ifBlank { target.gradleTask }
        val wf = _uiState.value.workflows.firstOrNull {
            it.path.contains("devpulse-android-build") || it.path.contains("android") || it.path.contains("ci")
        } ?: _uiState.value.workflows.firstOrNull()

        if (wf == null) {
            installBuildWorkflowAndTrigger()
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            val inputs = if (wf.path.contains("devpulse-android-build")) mapOf("gradle_task" to task) else emptyMap()
            workflowRepository.triggerWorkflowDispatch(repo.ownerLogin, repo.name, wf.id, branch, inputs)
                .onSuccess {
                    _uiState.update { it.copy(isBusy = false, snackbarMessage = "Triggered ${wf.name} on $branch") }
                    refreshBuilds()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, snackbarMessage = err.message ?: "Failed to dispatch build") }
                }
        }
    }

    fun saveSigningSecret(name: String, value: String) {
        val repo = _uiState.value.selectedRepo ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            devToolsRepository.putActionsSecret(repo.ownerLogin, repo.name, name, value)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            configuredSecrets = it.configuredSecrets + name.trim().uppercase(),
                            snackbarMessage = "Encrypted & saved secret ${name.trim().uppercase()}"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, snackbarMessage = err.message) }
                }
        }
    }

    fun loadArtifactsForRun(runId: Long) {
        val repo = _uiState.value.selectedRepo ?: return
        viewModelScope.launch {
            workflowRepository.getRunArtifacts(repo.ownerLogin, repo.name, runId)
                .onSuccess { list ->
                    _uiState.update { it.copy(artifactsForRun = it.artifactsForRun + (runId to list)) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(snackbarMessage = err.message) }
                }
        }
    }

    fun downloadAndInspectArtifact(artifact: WorkflowArtifact) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, snackbarMessage = "Downloading ${artifact.name}...") }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val token = accountStore.getActiveToken()
                        ?: throw IllegalStateException("Authentication required to download artifacts")
                    val req = Request.Builder()
                        .url(artifact.archiveDownloadUrl)
                        .header("Authorization", "Bearer $token")
                        .header("Accept", "application/vnd.github+json")
                        .build()
                    val resp = okHttpClient.newCall(req).execute()
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("Artifact download failed (${resp.code})")
                    }
                    val outDir = File(context.cacheDir, "build_apks").apply { mkdirs() }
                    var extractedApk: File? = null
                    resp.body!!.byteStream().use { rawIn ->
                        ZipInputStream(rawIn).use { zis ->
                            var entry = zis.nextEntry
                            while (entry != null) {
                                if (!entry.isDirectory && entry.name.endsWith(".apk", ignoreCase = true)) {
                                    val cleanName = File(entry.name).name
                                    val outFile = File(outDir, cleanName)
                                    outFile.outputStream().use { out -> zis.copyTo(out) }
                                    extractedApk = outFile
                                    break
                                }
                                entry = zis.nextEntry
                            }
                        }
                    }
                    val apkFile = extractedApk
                        ?: throw IllegalStateException("No .apk file found inside artifact '${artifact.name}'")
                    val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(0))
                    } else {
                        @Suppress("DEPRECATION")
                        context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, 0)
                    }
                    DownloadedApkInfo(
                        localPath = apkFile.absolutePath,
                        fileName = apkFile.name,
                        sizeBytes = apkFile.length(),
                        packageId = pkgInfo?.packageName,
                        versionName = pkgInfo?.versionName
                    )
                }
            }
            result.onSuccess { info ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        downloadedApk = info,
                        snackbarMessage = "Ready to install: ${info.fileName}"
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isBusy = false, snackbarMessage = err.message) }
            }
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun buildAndroidWorkflowYaml(defaultTask: String): String = """
name: DevPulse Android Build

on:
  workflow_dispatch:
    inputs:
      gradle_task:
        description: 'Gradle build task'
        required: true
        default: '$defaultTask'
        type: string

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - name: Checkout
        uses: actions/checkout@v4

      - name: Set up JDK 17
        uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '17'

      - name: Set up Gradle
        uses: gradle/actions/setup-gradle@v4

      - name: Grant gradlew execute permission
        run: chmod +x gradlew

      - name: Build Android Artifact
        env:
          KEYSTORE_PASSWORD: ${'$'}{{ secrets.KEYSTORE_PASSWORD }}
          KEY_ALIAS: ${'$'}{{ secrets.KEY_ALIAS }}
          KEY_PASSWORD: ${'$'}{{ secrets.KEY_PASSWORD }}
        run: ./gradlew ${'$'}{{ inputs.gradle_task || '$defaultTask' }} --stacktrace

      - name: Upload Build Output
        uses: actions/upload-artifact@v4
        with:
          name: android-build-output
          path: |
            app/build/outputs/apk/**/*.apk
            app/build/outputs/bundle/**/*.aab
    """.trimIndent()
}
