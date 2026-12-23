package com.example.ui.panels

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.NodeInfo
import com.example.model.RigLabUiState
import com.example.ui.theme.AmberEvent
import com.example.ui.theme.AxisX
import com.example.ui.theme.AxisY
import com.example.ui.theme.AxisZ
import com.example.ui.theme.EmeraldBone
import com.example.ui.theme.JetBrainsMono
import com.example.viewmodel.RigLabViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InspectorPanel(
    state: RigLabUiState,
    viewModel: RigLabViewModel,
    modifier: Modifier = Modifier,
) {
    val insp = state.inspector

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Quick demo switchers so users can compare rigged vs unskinned workflows immediately
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { viewModel.loadDemoModel("demo_skinned") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("demo_skinned_btn"),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.primary,
                    ),
                ) {
                    Text(stringResource(R.string.action_demo_skinned), maxLines = 1)
                }
                OutlinedButton(
                    onClick = { viewModel.loadDemoModel("demo_modular") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("demo_modular_btn"),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = AmberEvent,
                    ),
                ) {
                    Text(stringResource(R.string.action_demo_modular), maxLines = 1)
                }
            }
        }

        // Skin / Bone Detection Banner
        item {
            val ok = insp.hasSkins
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = if (ok) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                else MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
                border = BorderStroke(
                    1.dp,
                    if (ok) EmeraldBone.copy(alpha = 0.45f) else AmberEvent.copy(alpha = 0.55f),
                ),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = if (ok) EmeraldBone else AmberEvent,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (ok) {
                                "${stringResource(R.string.inspector_status_skinned)} (${insp.boneCount} joints)"
                            } else {
                                stringResource(R.string.inspector_status_no_skin)
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = if (ok) EmeraldBone else AmberEvent,
                        )
                    }

                    if (!ok) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.inspector_no_bones_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = state.fallbackMode == "pivots",
                                onClick = { viewModel.setFallbackMode("pivots") },
                                label = { Text(stringResource(R.string.mode_pivots), maxLines = 1) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("fallback_pivots_chip"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                                ),
                            )
                            FilterChip(
                                selected = state.fallbackMode == "virtual_skeleton",
                                onClick = { viewModel.setFallbackMode("virtual_skeleton") },
                                label = { Text(stringResource(R.string.mode_virtual_skeleton), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("fallback_virtual_chip"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = EmeraldBone,
                                ),
                            )
                        }
                    }
                }
            }
        }

        // Geometry Metrics Grid
        item {
            SectionTitle(stringResource(R.string.section_metrics))
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MetricBox(stringResource(R.string.label_triangles), insp.triangles.toString(), Modifier.weight(1f))
                MetricBox(stringResource(R.string.label_vertices), insp.vertices.toString(), Modifier.weight(1f))
                MetricBox(stringResource(R.string.label_bones), insp.boneCount.toString(), Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MetricBox(stringResource(R.string.label_meshes), insp.meshCount.toString(), Modifier.weight(1f))
                MetricBox(stringResource(R.string.label_skins), insp.skinCount.toString(), Modifier.weight(1f))
                MetricBox(stringResource(R.string.label_materials_count), insp.materialCount.toString(), Modifier.weight(1f))
            }
        }

        // Bounding Box
        insp.boundingBox?.let { bb ->
            item {
                SectionTitle(stringResource(R.string.section_bounding_box))
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        AxisStat("W (X)", bb.size.getOrElse(0) { 0f }, AxisX)
                        AxisStat("H (Y)", bb.size.getOrElse(1) { 0f }, AxisY)
                        AxisStat("D (Z)", bb.size.getOrElse(2) { 0f }, AxisZ)
                    }
                }
            }
        }

        // Embedded Animation Clips
        item {
            SectionTitle("${stringResource(R.string.section_animations)} (${insp.animationCount})")
            Spacer(modifier = Modifier.height(6.dp))
            if (insp.animations.isEmpty()) {
                Text(
                    text = stringResource(R.string.empty_animations),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    insp.animations.forEach { clip ->
                        Surface(
                            onClick = { viewModel.playClip(clip.name) },
                            shape = MaterialTheme.shapes.small,
                            color = if (state.sourceMode == "clip" && state.selectedClipName == clip.name) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Movie,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = clip.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontFamily = JetBrainsMono,
                                    )
                                }
                                Text(
                                    text = "${clip.duration}s · ${clip.tracks}t",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Materials
        if (insp.materials.isNotEmpty()) {
            item {
                SectionTitle(stringResource(R.string.section_materials))
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    insp.materials.forEach { matName ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Text(
                                text = matName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }
        }

        // Interactive Bone / Node Hierarchy Tree Viewer
        item {
            SectionTitle("${stringResource(R.string.section_hierarchy)} (${insp.nodes.size})")
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Toca un nodo o hueso para resaltarlo en el visor 3D.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        items(insp.nodes, key = { "${it.name}_${it.depth}" }) { node ->
            NodeTreeRow(
                node = node,
                selected = state.selectedNodeName == node.name,
                onClick = { viewModel.selectNode(node.name) },
            )
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun MetricBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = JetBrainsMono,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AxisStat(label: String, value: Float, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = color)
        Text(
            text = "${"%.2f".format(value)} m",
            style = MaterialTheme.typography.titleSmall,
            fontFamily = JetBrainsMono,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun NodeTreeRow(
    node: NodeInfo,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val accent = when {
        node.isBone -> EmeraldBone
        node.isSkinned -> MaterialTheme.colorScheme.primary
        node.isMesh -> AmberEvent
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.small,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = (10 + node.depth.coerceAtMost(7) * 12).dp, end = 10.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(accent, CircleShape),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = if (node.isBone) Icons.Rounded.AccountTree else Icons.Rounded.Layers,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = node.name,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = JetBrainsMono,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (node.isBone) "BONE" else if (node.isSkinned) "SKIN" else node.type.take(5).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = accent,
            )
        }
    }
}
