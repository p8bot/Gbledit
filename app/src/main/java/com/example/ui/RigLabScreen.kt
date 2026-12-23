package com.example.ui

import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RunCircle
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.LogLevel
import com.example.model.RigLabUiState
import com.example.model.StudioTab
import com.example.ui.components.ThreeViewport
import com.example.ui.panels.AnimatePanel
import com.example.ui.panels.ConsolePanel
import com.example.ui.panels.ExportPanel
import com.example.ui.panels.InspectorPanel
import com.example.ui.panels.MappingPanel
import com.example.ui.theme.AmberEvent
import com.example.viewmodel.RigLabViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun RigLabScreen(viewModel: RigLabViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Zero-permission SAF picker for loading local .glb / .gltf models
    val openGlbLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val filename = resolveDisplayName(context, uri) ?: "modelo.glb"
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("No se pudo leer el archivo seleccionado")
                    Base64.encodeToString(bytes, Base64.NO_WRAP)
                }
            }
            result.onSuccess { b64 ->
                viewModel.loadGlbBase64(filename, b64)
            }.onFailure { err ->
                viewModel.appendLog(LogLevel.ERROR, "IO", "Error leyendo archivo: ${err.message}")
                Toast.makeText(context, "No se pudo abrir el archivo .glb", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Zero-permission SAF saver for exporting JSON / .glb
    val createJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        val pending = state.pendingExport
        viewModel.consumePendingExport()
        if (uri == null || pending?.textContent == null) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(pending.textContent.toByteArray(Charsets.UTF_8)) }
            }.onSuccess {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "JSON guardado correctamente", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val createGlbLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("model/gltf-binary"),
    ) { uri: Uri? ->
        val pending = state.pendingExport
        viewModel.consumePendingExport()
        if (uri == null || pending?.binaryBase64 == null) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            runCatching {
                val bytes = Base64.decode(pending.binaryBase64, Base64.DEFAULT)
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            }.onSuccess {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Archivo .glb guardado correctamente", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    LaunchedEffect(state.pendingExport) {
        val pending = state.pendingExport ?: return@LaunchedEffect
        if (pending.mimeType == "application/json") {
            createJsonLauncher.launch(pending.filename)
        } else {
            createGlbLauncher.launch(pending.filename)
        }
    }

    val onUploadClick = {
        openGlbLauncher.launch(arrayOf("*/*"))
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding(),
        ) {
            val isWide = maxWidth >= 720.dp

            Column(modifier = Modifier.fillMaxSize()) {
                StudioTopBar(
                    state = state,
                    onUpload = onUploadClick,
                    onTogglePlay = { viewModel.togglePlayPause() },
                )

                if (state.isLoadingFile) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }

                // Dismissible warning/status strip
                state.statusBanner?.let { banner ->
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.8f),
                        border = BorderStroke(0.5.dp, AmberEvent.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = banner,
                                style = MaterialTheme.typography.bodySmall,
                                color = AmberEvent,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { viewModel.dismissBanner() }) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Cerrar aviso",
                                    tint = AmberEvent,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                if (isWide) {
                    // Canonical Supporting Pane Layout for Tablets / Landscape
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .navigationBarsPadding(),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(0.58f)
                                .fillMaxHeight(),
                        ) {
                            ThreeViewport(state = state, viewModel = viewModel)
                        }
                        VerticalDivider(color = MaterialTheme.colorScheme.outline)
                        Column(
                            modifier = Modifier
                                .weight(0.42f)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.surface),
                        ) {
                            TabRow(
                                selectedTabIndex = state.selectedTab.ordinal,
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.primary,
                            ) {
                                StudioTab.entries.forEach { tab ->
                                    Tab(
                                        selected = state.selectedTab == tab,
                                        onClick = { viewModel.selectTab(tab) },
                                        text = {
                                            Text(
                                                text = tab.label,
                                                maxLines = 1,
                                                style = MaterialTheme.typography.labelMedium,
                                            )
                                        },
                                        modifier = Modifier.testTag("tab_${tab.name.lowercase()}"),
                                    )
                                }
                            }
                            PanelContent(state = state, viewModel = viewModel, modifier = Modifier.weight(1f))
                        }
                    }
                } else {
                    // Compact Handheld Split Layout: Live 3D viewport above + Docked Workstation Panel below
                    Box(
                        modifier = Modifier
                            .weight(if (state.panelExpanded) 0.44f else 0.90f)
                            .fillMaxWidth(),
                    ) {
                        ThreeViewport(state = state, viewModel = viewModel)
                    }

                    // Slim drag/toggle header dividing 3D scene & inspector panel
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = state.selectedTab.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            IconButton(
                                onClick = { viewModel.togglePanelExpanded() },
                                modifier = Modifier.testTag("toggle_panel_btn"),
                            ) {
                                Icon(
                                    imageVector = if (state.panelExpanded) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                                    contentDescription = stringResource(R.string.cd_toggle_panel),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    if (state.panelExpanded) {
                        Box(
                            modifier = Modifier
                                .weight(0.56f)
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface),
                        ) {
                            PanelContent(state = state, viewModel = viewModel)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                        modifier = Modifier.navigationBarsPadding(),
                    ) {
                        StudioTab.entries.forEach { tab ->
                            val selected = state.selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab),
                                        contentDescription = tab.label,
                                        modifier = Modifier.size(20.dp),
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioTopBar(
    state: RigLabUiState,
    onUpload: () -> Unit,
    onTogglePlay: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = stringResource(R.string.tagline),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
            }

            IconButton(
                onClick = onTogglePlay,
                modifier = Modifier.testTag("topbar_play_pause_btn"),
            ) {
                Icon(
                    imageVector = if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.cd_play_pause),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            Button(
                onClick = onUpload,
                modifier = Modifier.testTag("upload_glb_btn"),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Icon(
                    Icons.Rounded.FileUpload,
                    contentDescription = stringResource(R.string.cd_upload),
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.action_upload_glb),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun PanelContent(
    state: RigLabUiState,
    viewModel: RigLabViewModel,
    modifier: Modifier = Modifier,
) {
    when (state.selectedTab) {
        StudioTab.INSPECTOR -> InspectorPanel(state, viewModel, modifier)
        StudioTab.MAPPING -> MappingPanel(state, viewModel, modifier)
        StudioTab.ANIMATE -> AnimatePanel(state, viewModel, modifier)
        StudioTab.EXPORT -> ExportPanel(state, viewModel, modifier)
        StudioTab.CONSOLE -> ConsolePanel(state, viewModel, modifier)
    }
}

private fun tabIcon(tab: StudioTab): ImageVector = when (tab) {
    StudioTab.INSPECTOR -> Icons.Rounded.Info
    StudioTab.MAPPING -> Icons.Rounded.Tune
    StudioTab.ANIMATE -> Icons.Rounded.RunCircle
    StudioTab.EXPORT -> Icons.Rounded.Download
    StudioTab.CONSOLE -> Icons.Rounded.Terminal
}

private fun resolveDisplayName(context: android.content.Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()
}
