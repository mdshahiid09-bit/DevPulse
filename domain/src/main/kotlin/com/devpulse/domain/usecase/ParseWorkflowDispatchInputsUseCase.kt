package com.devpulse.domain.usecase

import com.devpulse.domain.model.DispatchInputType
import com.devpulse.domain.model.WorkflowDispatchInput
import javax.inject.Inject

class ParseWorkflowDispatchInputsUseCase @Inject constructor() {

    operator fun invoke(yamlContent: String): List<WorkflowDispatchInput> {
        val lines = yamlContent.lines()
        val dispatchIdx = lines.indexOfFirst { it.trimStart().startsWith("workflow_dispatch:") }
        if (dispatchIdx == -1) return emptyList()

        val dispatchIndent = lines[dispatchIdx].indexOfFirst { !it.isWhitespace() }
        var inputsIdx = -1
        var inputsIndent = -1

        for (i in (dispatchIdx + 1) until lines.size) {
            val line = lines[i]
            if (line.isBlank() || line.trimStart().startsWith("#")) continue
            val indent = line.indexOfFirst { !it.isWhitespace() }
            if (indent <= dispatchIndent) break
            if (line.trim() == "inputs:") {
                inputsIdx = i
                inputsIndent = indent
                break
            }
        }
        if (inputsIdx == -1) return emptyList()

        val result = mutableListOf<WorkflowDispatchInput>()
        var currentName: String? = null
        var currentIndent = -1
        var description = ""
        var required = false
        var defaultValue = ""
        var type = DispatchInputType.STRING
        var options = mutableListOf<String>()
        var inOptionsBlock = false
        var optionsIndent = -1

        fun flushCurrent() {
            val name = currentName ?: return
            result += WorkflowDispatchInput(
                name = name,
                description = description.ifBlank { name },
                required = required,
                defaultValue = defaultValue,
                type = type,
                options = options.toList()
            )
            currentName = null
            description = ""
            required = false
            defaultValue = ""
            type = DispatchInputType.STRING
            options = mutableListOf()
            inOptionsBlock = false
        }

        for (i in (inputsIdx + 1) until lines.size) {
            val line = lines[i]
            if (line.isBlank() || line.trimStart().startsWith("#")) continue
            val indent = line.indexOfFirst { !it.isWhitespace() }
            if (indent <= inputsIndent) break

            val trimmed = line.trim()
            if (currentIndent == -1 || indent == currentIndent) {
                if (trimmed.endsWith(":") && !trimmed.startsWith("-")) {
                    flushCurrent()
                    currentName = trimmed.removeSuffix(":").trim()
                    currentIndent = indent
                    continue
                }
            }

            if (inOptionsBlock && indent > optionsIndent && trimmed.startsWith("- ")) {
                options += trimmed.removePrefix("- ").trim().trim('"', '\'')
                continue
            } else if (indent <= optionsIndent) {
                inOptionsBlock = false
            }

            when {
                trimmed.startsWith("description:") -> {
                    description = trimmed.substringAfter("description:").trim().trim('"', '\'')
                }
                trimmed.startsWith("required:") -> {
                    required = trimmed.substringAfter("required:").trim().equals("true", ignoreCase = true)
                }
                trimmed.startsWith("default:") -> {
                    defaultValue = trimmed.substringAfter("default:").trim().trim('"', '\'')
                }
                trimmed.startsWith("type:") -> {
                    val t = trimmed.substringAfter("type:").trim().trim('"', '\'').lowercase()
                    type = when (t) {
                        "boolean" -> DispatchInputType.BOOLEAN
                        "choice" -> DispatchInputType.CHOICE
                        "environment" -> DispatchInputType.ENVIRONMENT
                        else -> DispatchInputType.STRING
                    }
                }
                trimmed.startsWith("options:") -> {
                    inOptionsBlock = true
                    optionsIndent = indent
                }
            }
        }
        flushCurrent()
        return result
    }
}
