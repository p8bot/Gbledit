package com.example.ui.panels

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ConsoleLog
import com.example.model.LogLevel
import com.example.model.RigLabUiState
import com.example.ui.theme.AmberEvent
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldBone
import com.example.ui.theme.JetBrainsMono
import com.example.viewmodel.RigLabViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ConsolePanel(
    state: RigLabUiState,
    viewModel: RigLabViewModel,
    modifier: Modifier = Modifier,
) {
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss.SSS", Locale.US) }
    val filteredLogs = remember(state.logs, state.logFilter) {
        if (state.logFilter == null) state.logs else state.logs.filter { it.level == state.logFilter }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Filter Chips & Clear Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = state.logFilter == null,
                    onClick = { viewModel.setLogFilter(null) },
                    label = { Text("ALL (${state.logs.size})", fontFamily = JetBrainsMono, style = MaterialTheme.typography.labelSmall) },
                )
                LogLevel.entries.forEach { lvl ->
                    FilterChip(
                        selected = state.logFilter == lvl,
                        onClick = { viewModel.setLogFilter(if (state.logFilter == lvl) null else lvl) },
                        label = { Text(lvl.tag, fontFamily = JetBrainsMono, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }
            IconButton(
                onClick = { viewModel.clearLogs() },
                modifier = Modifier.testTag("clear_console_btn"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.action_clear_logs),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        if (filteredLogs.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        Icons.Rounded.Terminal,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        text = stringResource(R.string.console_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(filteredLogs, key = { it.id }) { entry ->
                    ConsoleLogRow(entry = entry, timeFmt = timeFmt)
                }
            }
        }
    }
}

@Composable
private fun ConsoleLogRow(entry: ConsoleLog, timeFmt: SimpleDateFormat) {
    val accent = when (entry.level) {
        LogLevel.EVENT -> EmeraldBone
        LogLevel.INFO -> MaterialTheme.colorScheme.primary
        LogLevel.WARN -> AmberEvent
        LogLevel.ERROR -> CoralError
    }
    val timeStr = remember(entry.timestampMs) { timeFmt.format(Date(entry.timestampMs)) }

    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "[${entry.level.tag}] ${entry.tag}",
                    fontFamily = JetBrainsMono,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                )
                Text(
                    text = timeStr,
                    fontFamily = JetBrainsMono,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = entry.message,
                fontFamily = JetBrainsMono,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
