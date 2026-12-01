package com.devpulse.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.devpulse.core.theme.LocalDevPulseColors
import com.devpulse.core.theme.MonospaceCodeStyle
import com.devpulse.domain.model.BuildLogAnalysis
import com.devpulse.domain.model.BuildLogError
import com.devpulse.domain.model.BuildLogLine
import com.devpulse.domain.model.BuildLogSeverity

@Composable
fun BuildErrorSummaryCard(
    analysis: BuildLogAnalysis,
    onJumpToFirstError: () -> Unit,
    onOpenFileAtLine: (String, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val devColors = LocalDevPulseColors.current
    if (analysis.errorCount == 0 && analysis.warningCount == 0) return

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (analysis.errorCount > 0) {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
            } else {
                devColors.warningContainer
            }
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (analysis.errorCount > 0) Icons.Rounded.Error else Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = if (analysis.errorCount > 0) MaterialTheme.colorScheme.error else devColors.warning
                    )
                    Text(
                        text = "${analysis.errorCount} Errors • ${analysis.warningCount} Warnings",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (analysis.firstErrorLineIndex != null) {
                    TextButton(onClick = onJumpToFirstError) {
                        Text("Jump to Error")
                    }
                }
            }

            analysis.errors.take(5).forEach { error: BuildLogError ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Line ${error.logLineNumber}: ${error.message}",
                            style = MonospaceCodeStyle.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!error.filePath.isNullOrBlank()) {
                            Row(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clickable {
                                        onOpenFileAtLine(error.filePath!!, error.fileLine ?: 1)
                                    }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Code,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Fix in Editor: ${error.filePath}:${error.fileLine ?: 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BuildLogLineRow(
    line: BuildLogLine,
    isHighlighted: Boolean,
    onOpenFile: ((String, Int) -> Unit)? = null
) {
    val devColors = LocalDevPulseColors.current
    val bgColor = when {
        isHighlighted -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
        line.severity == BuildLogSeverity.ERROR || line.severity == BuildLogSeverity.STEP_FAIL ->
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f)
        line.severity == BuildLogSeverity.WARNING ->
            devColors.warningContainer.copy(alpha = 0.35f)
        else -> Color.Transparent
    }
    val textColor = when (line.severity) {
        BuildLogSeverity.ERROR, BuildLogSeverity.STEP_FAIL -> MaterialTheme.colorScheme.error
        BuildLogSeverity.WARNING -> devColors.warning
        BuildLogSeverity.INFO -> MaterialTheme.colorScheme.onSurface
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor)
            .let { mod ->
                if (!line.detectedFilePath.isNullOrBlank() && onOpenFile != null) {
                    mod.clickable {
                        onOpenFile(line.detectedFilePath!!, line.detectedLineNumber ?: 1)
                    }
                } else {
                    mod
                }
            }
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = line.lineNumber.toString().padStart(4, ' '),
            style = MonospaceCodeStyle,
            color = devColors.codeLineNumber,
            modifier = Modifier.width(40.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = line.cleanText,
            style = MonospaceCodeStyle,
            color = textColor,
            modifier = Modifier.horizontalScroll(rememberScrollState())
        )
    }
}
