package com.devpulse.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.devpulse.core.theme.LocalDevPulseColors
import com.devpulse.domain.model.RepoVisibility

@Composable
fun VisibilityChip(
    visibility: RepoVisibility,
    modifier: Modifier = Modifier
) {
    val isPrivate = visibility == RepoVisibility.PRIVATE
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (isPrivate) {
            MaterialTheme.colorScheme.tertiaryContainer
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        },
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (isPrivate) Icons.Rounded.Lock else Icons.Rounded.Public,
                contentDescription = null,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = if (isPrivate) "Private" else "Public",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun WorkflowStatusBadge(
    status: String,
    conclusion: String?,
    modifier: Modifier = Modifier
) {
    val colors = LocalDevPulseColors.current
    val (bg, fg, icon, label) = when {
        status == "in_progress" || status == "queued" || status == "waiting" ->
            Quad(colors.runningContainer, colors.running, Icons.Rounded.Sync, status.replace('_', ' '))
        conclusion == "success" ->
            Quad(colors.successContainer, colors.success, Icons.Rounded.CheckCircle, "Success")
        conclusion == "failure" || conclusion == "timed_out" ->
            Quad(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.error, Icons.Rounded.Cancel, "Failed")
        conclusion == "cancelled" || conclusion == "skipped" ->
            Quad(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, Icons.Rounded.Schedule, conclusion.replaceFirstChar { it.uppercase() })
        else ->
            Quad(colors.warningContainer, colors.warning, Icons.Rounded.Schedule, (conclusion ?: status).replaceFirstChar { it.uppercase() })
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        contentColor = fg,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(13.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun LanguageDotChip(
    language: String,
    modifier: Modifier = Modifier
) {
    val dotColor = when (language.lowercase()) {
        "kotlin" -> Color(0xFFA97BFF)
        "java" -> Color(0xFFB07219)
        "typescript" -> Color(0xFF3178C6)
        "javascript" -> Color(0xFFF1E05A)
        "python" -> Color(0xFF3572A5)
        "go" -> Color(0xFF00ADD8)
        "rust" -> Color(0xFFDEA584)
        "dart" -> Color(0xFF00B4AB)
        else -> MaterialTheme.colorScheme.primary
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(language, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
