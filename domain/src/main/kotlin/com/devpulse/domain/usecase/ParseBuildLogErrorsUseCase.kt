package com.devpulse.domain.usecase

import com.devpulse.domain.model.BuildLogAnalysis
import com.devpulse.domain.model.BuildLogError
import com.devpulse.domain.model.BuildLogLine
import com.devpulse.domain.model.BuildLogSeverity
import javax.inject.Inject

class ParseBuildLogErrorsUseCase @Inject constructor() {

    private val ansiRegex = Regex("\u001B\\[[;\\d]*[ -/]*[@-~]")
    private val timestampPrefixRegex = Regex("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(?:\\.\\d+)?Z\\s*")
    private val kotlinCompilerRegex = Regex("""(?:e:\s*file:///[^:]+/([^\s:]+\.[a-zA-Z0-9]+):(\d+)(?::\d+)?|([a-zA-Z0-9_./-]+\.(?:kt|java|xml|kts|gradle|ts|js|py|yml|yaml)):(\d+)(?::\d+)?)""")
    private val gradleLineRegex = Regex("""(?:Execution failed for task|FAILURE: Build failed|Compilation error|Unresolved reference|Type mismatch|What went wrong:|##\[error\]|Process completed with exit code [1-9]\d*)""", RegexOption.IGNORE_CASE)
    private val warningRegex = Regex("""(?:##\[warning\]|\bw:\s|\bwarning:\s|\bdeprecated\b)""", RegexOption.IGNORE_CASE)
    private val genericErrorRegex = Regex("""(?:\berror:\s|\bfatal:\s|\bException\b|\bAssertionError\b|\bFAILED\b)""", RegexOption.IGNORE_CASE)

    operator fun invoke(rawLog: String): BuildLogAnalysis {
        if (rawLog.isBlank()) {
            return BuildLogAnalysis(
                lines = emptyList(),
                errors = emptyList(),
                errorCount = 0,
                warningCount = 0,
                firstErrorLineIndex = null
            )
        }

        val rawLines = rawLog.lines()
        val parsedLines = ArrayList<BuildLogLine>(rawLines.size)
        val errors = mutableListOf<BuildLogError>()
        var warningCount = 0
        var firstErrorIndex: Int? = null

        rawLines.forEachIndexed { index, raw ->
            val noAnsi = ansiRegex.replace(raw, "")
            val clean = timestampPrefixRegex.replace(noAnsi, "")
            val lineNum = index + 1

            val locationMatch = kotlinCompilerRegex.find(clean)
            val filePath = locationMatch?.let { m ->
                m.groupValues[1].ifBlank { m.groupValues[3] }.ifBlank { null }
            }
            val fileLine = locationMatch?.let { m ->
                m.groupValues[2].ifBlank { m.groupValues[4] }.toIntOrNull()
            }

            val severity = when {
                clean.contains("##[error]") ||
                    clean.contains("Process completed with exit code", ignoreCase = true) && !clean.contains("exit code 0") ->
                    BuildLogSeverity.STEP_FAIL
                gradleLineRegex.containsMatchIn(clean) ||
                    (genericErrorRegex.containsMatchIn(clean) && !clean.contains("0 errors", ignoreCase = true)) ->
                    BuildLogSeverity.ERROR
                warningRegex.containsMatchIn(clean) ->
                    BuildLogSeverity.WARNING
                else -> BuildLogSeverity.INFO
            }

            if (severity == BuildLogSeverity.WARNING) {
                warningCount++
            }
            if (severity == BuildLogSeverity.ERROR || severity == BuildLogSeverity.STEP_FAIL) {
                if (firstErrorIndex == null) firstErrorIndex = index
                errors += BuildLogError(
                    logLineNumber = lineNum,
                    message = clean.removePrefix("##[error]").trim().ifBlank { "Build failure detected" },
                    filePath = filePath,
                    fileLine = fileLine,
                    severity = severity
                )
            }

            parsedLines += BuildLogLine(
                lineNumber = lineNum,
                rawText = raw,
                cleanText = clean,
                severity = severity,
                detectedFilePath = filePath,
                detectedLineNumber = fileLine
            )
        }

        return BuildLogAnalysis(
            lines = parsedLines,
            errors = errors,
            errorCount = errors.size,
            warningCount = warningCount,
            firstErrorLineIndex = firstErrorIndex
        )
    }
}
