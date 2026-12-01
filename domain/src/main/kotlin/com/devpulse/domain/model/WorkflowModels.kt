package com.devpulse.domain.model

enum class WorkflowStatusFilter {
    ALL,
    FAILED,
    IN_PROGRESS,
    SUCCESS
}

enum class DispatchInputType {
    STRING,
    BOOLEAN,
    CHOICE,
    ENVIRONMENT
}

data class WorkflowDispatchInput(
    val name: String,
    val description: String,
    val required: Boolean,
    val defaultValue: String,
    val type: DispatchInputType,
    val options: List<String> = emptyList()
)

data class WorkflowDefinition(
    val id: Long,
    val name: String,
    val path: String,
    val state: String,
    val htmlUrl: String
)

data class WorkflowRun(
    val id: Long,
    val workflowId: Long,
    val name: String,
    val displayTitle: String,
    val status: String,
    val conclusion: String?,
    val branch: String?,
    val commitSha: String,
    val actorLogin: String?,
    val actorAvatarUrl: String?,
    val event: String,
    val runNumber: Int,
    val createdAt: String,
    val updatedAt: String,
    val htmlUrl: String,
    val repoFullName: String
)

data class WorkflowStep(
    val number: Int,
    val name: String,
    val status: String,
    val conclusion: String?,
    val startedAt: String?,
    val completedAt: String?
)

data class WorkflowJob(
    val id: Long,
    val name: String,
    val status: String,
    val conclusion: String?,
    val startedAt: String?,
    val completedAt: String?,
    val steps: List<WorkflowStep> = emptyList()
)

enum class BuildLogSeverity {
    INFO,
    WARNING,
    ERROR,
    STEP_FAIL
}

data class BuildLogLine(
    val lineNumber: Int,
    val rawText: String,
    val cleanText: String,
    val severity: BuildLogSeverity,
    val detectedFilePath: String? = null,
    val detectedLineNumber: Int? = null
)

data class BuildLogError(
    val logLineNumber: Int,
    val message: String,
    val filePath: String? = null,
    val fileLine: Int? = null,
    val severity: BuildLogSeverity
)

data class BuildLogAnalysis(
    val lines: List<BuildLogLine>,
    val errors: List<BuildLogError>,
    val errorCount: Int,
    val warningCount: Int,
    val firstErrorLineIndex: Int?
)

data class WorkflowArtifact(
    val id: Long,
    val name: String,
    val sizeInBytes: Long,
    val expired: Boolean,
    val archiveDownloadUrl: String,
    val createdAt: String
)
