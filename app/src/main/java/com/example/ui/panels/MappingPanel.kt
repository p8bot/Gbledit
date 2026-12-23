package com.example.ui.panels

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.RigLabUiState
import com.example.model.RigSlot
import com.example.model.SlotMapping
import com.example.ui.theme.AxisX
import com.example.ui.theme.AxisY
import com.example.ui.theme.AxisZ
import com.example.ui.theme.EmeraldBone
import com.example.ui.theme.JetBrainsMono
import com.example.viewmodel.RigLabViewModel
import kotlin.math.roundToInt

@Composable
fun MappingPanel(
    state: RigLabUiState,
    viewModel: RigLabViewModel,
    modifier: Modifier = Modifier,
) {
    val nodeOptions = state.availableNodeNames

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.mapping_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.mapping_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { viewModel.autoSuggestMapping() },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("auto_suggest_mapping_btn"),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                ) {
                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.mapping_auto_suggest))
                }
                OutlinedButton(
                    onClick = { viewModel.clearAllMappings() },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("clear_mapping_btn"),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                ) {
                    Icon(Icons.Rounded.ClearAll, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.mapping_clear_all))
                }
            }
        }

        items(RigSlot.entries, key = { it.key }) { slot ->
            val cfg = state.mapping[slot] ?: SlotMapping()
            val expanded = state.expandedSlot == slot

            SlotMappingCard(
                slot = slot,
                mapping = cfg,
                expanded = expanded,
                nodeOptions = nodeOptions,
                onToggleExpand = { viewModel.toggleExpandedSlot(slot) },
                onUpdate = { transform -> viewModel.updateSlotMapping(slot, transform) },
            )
        }
    }
}

@Composable
private fun SlotMappingCard(
    slot: RigSlot,
    mapping: SlotMapping,
    expanded: Boolean,
    nodeOptions: List<String>,
    onToggleExpand: () -> Unit,
    onUpdate: ((SlotMapping) -> SlotMapping) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val assigned = mapping.nodeName.isNotBlank()

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            1.dp,
            if (expanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
            else MaterialTheme.colorScheme.outline,
        ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Card Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = slot.displayLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = JetBrainsMono,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.width(96.dp),
                )
                Text(
                    text = if (assigned) mapping.nodeName else stringResource(R.string.mapping_slot_unassigned),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = JetBrainsMono,
                    color = if (assigned) EmeraldBone else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Node / Bone Dropdown Selector
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            onClick = { menuOpen = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("slot_picker_${slot.key}"),
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = if (assigned) mapping.nodeName else stringResource(R.string.mapping_slot_unassigned),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = JetBrainsMono,
                                    color = if (assigned) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(Icons.Rounded.ExpandMore, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }

                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("— ${stringResource(R.string.mapping_slot_unassigned)} —") },
                                onClick = {
                                    menuOpen = false
                                    onUpdate { it.copy(nodeName = "") }
                                },
                            )
                            nodeOptions.forEach { name ->
                                DropdownMenuItem(
                                    text = { Text(name, fontFamily = JetBrainsMono, style = MaterialTheme.typography.bodySmall) },
                                    onClick = {
                                        menuOpen = false
                                        onUpdate { it.copy(nodeName = name) }
                                    },
                                )
                            }
                        }
                    }

                    // Axis Polarity (±1) toggles
                    Text(
                        text = stringResource(R.string.mapping_axis_sign),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AxisSignChip("X", mapping.signX, AxisX, Modifier.weight(1f)) {
                            onUpdate { it.copy(signX = -it.signX) }
                        }
                        AxisSignChip("Y", mapping.signY, AxisY, Modifier.weight(1f)) {
                            onUpdate { it.copy(signY = -it.signY) }
                        }
                        AxisSignChip("Z", mapping.signZ, AxisZ, Modifier.weight(1f)) {
                            onUpdate { it.copy(signZ = -it.signZ) }
                        }
                    }

                    // Rotation Offset Sliders (deg)
                    Text(
                        text = stringResource(R.string.mapping_rot_offset),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    AxisSlider("RX", mapping.rotX, -180f..180f, AxisX, "${mapping.rotX.roundToInt()}°") { v ->
                        onUpdate { it.copy(rotX = v) }
                    }
                    AxisSlider("RY", mapping.rotY, -180f..180f, AxisY, "${mapping.rotY.roundToInt()}°") { v ->
                        onUpdate { it.copy(rotY = v) }
                    }
                    AxisSlider("RZ", mapping.rotZ, -180f..180f, AxisZ, "${mapping.rotZ.roundToInt()}°") { v ->
                        onUpdate { it.copy(rotZ = v) }
                    }

                    // Position Offset Sliders (m)
                    Text(
                        text = stringResource(R.string.mapping_pos_offset),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    AxisSlider("PX", mapping.posX, -1f..1f, AxisX, "${"%.2f".format(mapping.posX)}m") { v ->
                        onUpdate { it.copy(posX = v) }
                    }
                    AxisSlider("PY", mapping.posY, -1f..1f, AxisY, "${"%.2f".format(mapping.posY)}m") { v ->
                        onUpdate { it.copy(posY = v) }
                    }
                    AxisSlider("PZ", mapping.posZ, -1f..1f, AxisZ, "${"%.2f".format(mapping.posZ)}m") { v ->
                        onUpdate { it.copy(posZ = v) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AxisSignChip(
    axis: String,
    sign: Int,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = sign < 0,
        onClick = onClick,
        label = {
            Text(
                text = if (sign >= 0) "+$axis" else "-$axis",
                fontFamily = JetBrainsMono,
                style = MaterialTheme.typography.labelSmall,
            )
        },
        modifier = modifier,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = color.copy(alpha = 0.22f),
            selectedLabelColor = color,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = sign < 0,
            borderColor = color.copy(alpha = 0.45f),
            selectedBorderColor = color,
        ),
    )
}

@Composable
private fun AxisSlider(
    axisLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    color: Color,
    formattedValue: String,
    onValueChange: (Float) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = axisLabel,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.width(26.dp),
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(
                thumbColor = color,
                activeTrackColor = color,
                inactiveTrackColor = MaterialTheme.colorScheme.outline,
            ),
        )
        Text(
            text = formattedValue,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(50.dp),
        )
    }
}
