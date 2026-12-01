package com.devpulse.data.git

import android.content.Context
import com.devpulse.data.local.AccountStore
import com.devpulse.domain.model.GitOperationProgress
import com.devpulse.domain.model.GitStatusSummary
import com.devpulse.domain.model.LocalFileEntry
import com.devpulse.domain.model.LocalGitCommit
import com.devpulse.domain.model.LocalGitWorkspace
import com.devpulse.domain.repository.LocalGitRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import org.eclipse.jgit.api.CreateBranchCommand
import org.eclipse.jgit.api.Git
import org.eclipse.jgit.api.ListBranchCommand
import org.eclipse.jgit.api.MergeResult
import org.eclipse.jgit.api.ResetCommand
import org.eclipse.jgit.api.errors.CheckoutConflictException
import org.eclipse.jgit.diff.DiffFormatter
import org.eclipse.jgit.lib.ProgressMonitor
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalGitRepositoryImpl @Inject constructor(
    private val context: Context,
    private val accountStore: AccountStore
) : LocalGitRepository {

    private val workspacesRoot: File
        get() = File(context.filesDir, "git_workspaces").apply { mkdirs() }

    private suspend fun credentialsProvider(): UsernamePasswordCredentialsProvider? {
        val token = accountStore.getActiveToken() ?: return null
        return UsernamePasswordCredentialsProvider("x-access-token", token)
    }

    private fun safeWorkspaceFile(workspacePath: String, relativePath: String): File {
        val root = File(workspacePath).canonicalFile
        val target = if (relativePath.isBlank()) root else File(root, relativePath).canonicalFile
        require(target.path == root.path || target.path.startsWith(root.path + File.separator)) {
            "Invalid path outside workspace"
        }
        return target
    }

    override suspend fun listWorkspaces(): List<LocalGitWorkspace> = withContext(Dispatchers.IO) {
        val dirs = workspacesRoot.listFiles()?.filter { it.isDirectory && File(it, ".git").exists() } ?: return@withContext emptyList()
        dirs.mapNotNull { dir ->
            runCatching {
                Git.open(dir).use { git ->
                    val branch = git.repository.branch ?: "HEAD"
                    val status = git.status().call()
                    val changed = status.added.size + status.changed.size + status.modified.size +
                        status.removed.size + status.missing.size + status.untracked.size + status.conflicting.size
                    val parts = dir.name.split("__", limit = 2)
                    val owner = if (parts.size == 2) parts[0] else null
                    val repoName = if (parts.size == 2) parts[1] else dir.name
                    LocalGitWorkspace(
                        id = dir.name,
                        name = if (owner != null) "$owner/$repoName" else dir.name,
                        owner = owner,
                        repoName = repoName,
                        path = dir.absolutePath,
                        currentBranch = branch,
                        changedFilesCount = changed,
                        sizeBytes = dir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
                    )
                }
            }.getOrNull()
        }.sortedBy { it.name }
    }

    override fun cloneRepository(
        owner: String,
        repo: String,
        cloneUrl: String,
        branch: String?
    ): Flow<GitOperationProgress> = channelFlow {
        val safeName = "${owner.replace(Regex("[^A-Za-z0-9._-]"), "_")}__${repo.replace(Regex("[^A-Za-z0-9._-]"), "_")}"
        val targetDir = File(workspacesRoot, safeName)
        if (targetDir.exists()) {
            targetDir.deleteRecursively()
        }
        try {
            send(GitOperationProgress.InProgress("Connecting to GitHub...", 5))
            val creds = credentialsProvider()
            val cmd = Git.cloneRepository()
                .setURI(cloneUrl)
                .setDirectory(targetDir)
                .setCredentialsProvider(creds)
                .setProgressMonitor(object : ProgressMonitor {
                    private var currentTask = "Cloning"
                    private var totalWork = 100
                    private var completed = 0
                    override fun start(totalTasks: Int) {}
                    override fun beginTask(title: String?, totalWork: Int) {
                        currentTask = title ?: "Cloning"
                        this.totalWork = totalWork.coerceAtLeast(1)
                        completed = 0
                        trySend(GitOperationProgress.InProgress(currentTask, 10))
                    }
                    override fun update(work: Int) {
                        completed += work
                        val pct = ((completed * 100f) / totalWork).toInt().coerceIn(5, 99)
                        trySend(GitOperationProgress.InProgress(currentTask, pct))
                    }
                    override fun endTask() {}
                    override fun isCancelled(): Boolean = false
                    override fun showDuration(enabled: Boolean) {}
                })
            if (!branch.isNullOrBlank()) {
                cmd.setBranch(branch)
            }
            cmd.call().use { }
            send(GitOperationProgress.Completed("Cloned $owner/$repo"))
        } catch (e: Exception) {
            targetDir.deleteRecursively()
            send(GitOperationProgress.Failed(e.message ?: "Clone failed"))
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun initRepository(name: String): Result<LocalGitWorkspace> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = name.trim().replace(Regex("[^A-Za-z0-9._-]"), "_")
            require(clean.isNotBlank()) { "Repository name cannot be empty" }
            val dir = File(workspacesRoot, clean)
            require(!dir.exists()) { "Workspace '$clean' already exists" }
            Git.init().setDirectory(dir).setInitialBranch("main").call().use { }
            LocalGitWorkspace(
                id = clean,
                name = clean,
                owner = null,
                repoName = clean,
                path = dir.absolutePath,
                currentBranch = "main",
                changedFilesCount = 0,
                sizeBytes = 0L
            )
        }
    }

    override suspend fun deleteWorkspace(workspacePath: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(workspacePath).canonicalFile
            val root = workspacesRoot.canonicalFile
            require(dir.path.startsWith(root.path + File.separator)) { "Cannot delete outside workspace root" }
            check(dir.deleteRecursively()) { "Failed to delete workspace" }
        }
    }

    override suspend fun getStatus(workspacePath: String): Result<GitStatusSummary> = withContext(Dispatchers.IO) {
        runCatching {
            Git.open(File(workspacePath)).use { git ->
                val status = git.status().call()
                GitStatusSummary(
                    branch = git.repository.branch ?: "HEAD",
                    staged = (status.added + status.changed + status.removed).sorted(),
                    modified = (status.modified + status.missing).sorted(),
                    untracked = status.untracked.sorted(),
                    conflicting = status.conflicting.sorted()
                )
            }
        }
    }

    override suspend fun stageFile(workspacePath: String, relativePath: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            Git.open(File(workspacePath)).use { git ->
                git.add().addFilepattern(relativePath).call()
            }
            Unit
        }
    }

    override suspend fun stageAll(workspacePath: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            Git.open(File(workspacePath)).use { git ->
                git.add().addFilepattern(".").call()
            }
            Unit
        }
    }

    override suspend fun unstageFile(workspacePath: String, relativePath: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            Git.open(File(workspacePath)).use { git ->
                git.reset().setMode(ResetCommand.ResetType.MIXED).addPath(relativePath).call()
            }
            Unit
        }
    }

    override suspend fun commit(
        workspacePath: String,
        message: String,
        authorName: String,
        authorEmail: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(message.isNotBlank()) { "Commit message cannot be empty" }
            val name = authorName.ifBlank { "DevPulse Developer" }
            val email = authorEmail.ifBlank { "devpulse@users.noreply.github.com" }
            Git.open(File(workspacePath)).use { git ->
                val rev = git.commit()
                    .setMessage(message.trim())
                    .setAuthor(name, email)
                    .setCommitter(name, email)
                    .call()
                rev.id.abbreviate(7).name()
            }
        }
    }

    override suspend fun fetch(workspacePath: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val creds = credentialsProvider()
            Git.open(File(workspacePath)).use { git ->
                val res = git.fetch().setCredentialsProvider(creds).call()
                res.messages.ifBlank { "Fetched latest refs from origin" }
            }
        }
    }

    override suspend fun pull(workspacePath: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val creds = credentialsProvider()
            Git.open(File(workspacePath)).use { git ->
                val res = git.pull().setCredentialsProvider(creds).call()
                if (!res.isSuccessful) {
                    val mergeStatus = res.mergeResult?.mergeStatus
                    if (mergeStatus == MergeResult.MergeStatus.CONFLICTING) {
                        throw IllegalStateException("Pull resulted in merge conflicts. Resolve conflicts before committing.")
                    }
                    throw IllegalStateException("Pull failed: ${mergeStatus ?: "unknown error"}")
                }
                "Pulled (${res.mergeResult?.mergeStatus ?: "OK"})"
            }
        }
    }

    override suspend fun push(workspacePath: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val creds = credentialsProvider()
                ?: throw IllegalStateException("No active GitHub token for push")
            Git.open(File(workspacePath)).use { git ->
                val results = git.push().setCredentialsProvider(creds).call()
                val updates = results.flatMap { it.remoteUpdates }
                val failed = updates.firstOrNull {
                    it.status != org.eclipse.jgit.transport.RemoteRefUpdate.Status.OK &&
                        it.status != org.eclipse.jgit.transport.RemoteRefUpdate.Status.UP_TO_DATE
                }
                if (failed != null) {
                    throw IllegalStateException("Push rejected (${failed.status}): ${failed.message ?: failed.remoteName}")
                }
                "Pushed to origin"
            }
        }
    }

    override suspend fun getBranches(workspacePath: String): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            Git.open(File(workspacePath)).use { git ->
                git.branchList().setListMode(ListBranchCommand.ListMode.LOCAL).call()
                    .map { it.name.removePrefix("refs/heads/") }
                    .sorted()
            }
        }
    }

    override suspend fun createBranch(workspacePath: String, branchName: String, checkout: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = branchName.trim()
            require(clean.isNotBlank()) { "Branch name cannot be empty" }
            Git.open(File(workspacePath)).use { git ->
                git.branchCreate().setName(clean).call()
                if (checkout) {
                    git.checkout().setName(clean).call()
                }
            }
            Unit
        }
    }

    override suspend fun checkoutBranch(workspacePath: String, branchName: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            Git.open(File(workspacePath)).use { git ->
                try {
                    git.checkout().setName(branchName).call()
                } catch (e: CheckoutConflictException) {
                    throw IllegalStateException("Uncommitted changes conflict with checkout: ${e.conflictingPaths.joinToString()}")
                }
            }
            Unit
        }
    }

    override suspend fun deleteBranch(workspacePath: String, branchName: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            Git.open(File(workspacePath)).use { git ->
                git.branchDelete().setBranchNames(branchName).setForce(false).call()
            }
            Unit
        }
    }

    override suspend fun mergeBranch(workspacePath: String, branchName: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            Git.open(File(workspacePath)).use { git ->
                val ref = git.repository.findRef(branchName)
                    ?: throw IllegalStateException("Branch '$branchName' not found")
                val res = git.merge()
                    .include(ref)
                    .setFastForward(org.eclipse.jgit.api.MergeCommand.FastForwardMode.FF)
                    .call()
                if (res.mergeStatus == MergeResult.MergeStatus.CONFLICTING) {
                    "Conflicts in: ${res.conflicts?.keys?.joinToString() ?: "files"}"
                } else {
                    "Merge ${res.mergeStatus}"
                }
            }
        }
    }

    override suspend fun resolveConflict(workspacePath: String, relativePath: String, useOurs: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            Git.open(File(workspacePath)).use { git ->
                val stage = if (useOurs) {
                    org.eclipse.jgit.api.CheckoutCommand.Stage.OURS
                } else {
                    org.eclipse.jgit.api.CheckoutCommand.Stage.THEIRS
                }
                git.checkout().addPath(relativePath).setStage(stage).call()
                git.add().addFilepattern(relativePath).call()
            }
            Unit
        }
    }

    override suspend fun getLog(workspacePath: String, maxCount: Int): Result<List<LocalGitCommit>> = withContext(Dispatchers.IO) {
        runCatching {
            Git.open(File(workspacePath)).use { git ->
                git.log().setMaxCount(maxCount).call().map { rev ->
                    LocalGitCommit(
                        sha = rev.name,
                        shortSha = rev.abbreviate(7).name(),
                        message = rev.shortMessage,
                        authorName = rev.authorIdent?.name ?: "Unknown",
                        timeEpochSec = rev.commitTime.toLong()
                    )
                }
            }
        }
    }

    override suspend fun getWorkingDiff(workspacePath: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            Git.open(File(workspacePath)).use { git ->
                val out = ByteArrayOutputStream()
                DiffFormatter(out).use { df ->
                    df.setRepository(git.repository)
                    val diffs = git.diff().call()
                    for (entry in diffs) {
                        df.format(entry)
                    }
                }
                out.toString(Charsets.UTF_8.name()).ifBlank { "No unstaged diff." }
            }
        }
    }

    override suspend fun listFiles(workspacePath: String, relativePath: String): Result<List<LocalFileEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = safeWorkspaceFile(workspacePath, relativePath)
            val root = File(workspacePath).canonicalFile
            val children = dir.listFiles()
                ?.filter { it.name != ".git" }
                ?.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() })
                ?: emptyList()
            children.map { f ->
                val rel = f.canonicalFile.relativeTo(root).path.replace(File.separatorChar, '/')
                LocalFileEntry(
                    name = f.name,
                    relativePath = rel,
                    isDirectory = f.isDirectory,
                    sizeBytes = if (f.isFile) f.length() else 0L
                )
            }
        }
    }

    override suspend fun readFile(workspacePath: String, relativePath: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val file = safeWorkspaceFile(workspacePath, relativePath)
            require(file.isFile) { "File not found: $relativePath" }
            require(file.length() <= 1_500_000L) { "File too large to edit (>1.5 MB)" }
            file.readText(Charsets.UTF_8)
        }
    }

    override suspend fun writeFile(workspacePath: String, relativePath: String, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val file = safeWorkspaceFile(workspacePath, relativePath)
            file.parentFile?.mkdirs()
            file.writeText(content, Charsets.UTF_8)
        }
    }

    override suspend fun createFileOrDir(workspacePath: String, relativePath: String, isDir: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val file = safeWorkspaceFile(workspacePath, relativePath)
            if (isDir) {
                file.mkdirs()
            } else {
                file.parentFile?.mkdirs()
                file.createNewFile()
            }
            Unit
        }
    }

    override suspend fun renameFile(workspacePath: String, oldRelativePath: String, newRelativePath: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val src = safeWorkspaceFile(workspacePath, oldRelativePath)
            val dst = safeWorkspaceFile(workspacePath, newRelativePath)
            dst.parentFile?.mkdirs()
            check(src.renameTo(dst)) { "Failed to rename $oldRelativePath" }
        }
    }

    override suspend fun deleteFile(workspacePath: String, relativePath: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val target = safeWorkspaceFile(workspacePath, relativePath)
            check(target.deleteRecursively()) { "Failed to delete $relativePath" }
        }
    }
}
