package com.example.ui.panels

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Anchor
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ProceduralMode
import com.example.model.RigLabUiState
import com.example.ui.theme.AmberEvent
import com.example.ui.theme.AxisX
import com.example.ui.theme.AxisY
import com.example.ui.theme.AxisZ
import com.example.ui.theme.JetBrainsMono
import com.example.viewmodel.RigLabViewModel
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnimatePanel(
    state: RigLabUiState,
    viewModel: RigLabViewModel,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Source switch: Procedural vs GLB Clips
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = state.sourceMode == "procedural",
                    onClick = { viewModel.setSourceMode("procedural") },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("source_procedural_btn"),
                ) {
                    Text(stringResource(R.string.anim_source_procedural))
                }
                SegmentedButton(
                    selected = state.sourceMode == "clip",
                    onClick = { viewModel.setSourceMode("clip") },
                    enabled = state.inspector.animations.isNotEmpty(),
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("source_clip_btn"),
                ) {
                    Text("${stringResource(R.string.anim_source_clip)} (${state.inspector.animationCount})")
                }
            }
        }

        // Mode Tabs (8 Procedural Presets) OR Embedded Clips
        item {
            if (state.sourceMode == "procedural") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ProceduralMode.entries.forEach { mode ->
                        val isGrapple = mode == ProceduralMode.GRAPPLE
                        val selected = state.proceduralMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.setProceduralMode(mode) },
                            label = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (isGrapple) {
                                        Icon(
                                            Icons.Rounded.Anchor,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                    Text(
                                        text = mode.label,
                                        fontFamily = JetBrainsMono,
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                }
                            },
                            modifier = Modifier.testTag("anim_mode_${mode.id.lowercase()}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (isGrapple) MaterialTheme.colorScheme.tertiaryContainer
                                else MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = if (isGrapple) AmberEvent
                                else MaterialTheme.colorScheme.primary,
                            ),
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.inspector.animations.forEach { clip ->
                        val selected = state.selectedClipName == clip.name
                        Surface(
                            onClick = { viewModel.playClip(clip.name) },
                            shape = MaterialTheme.shapes.small,
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.Rounded.Movie, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    Text(clip.name, fontFamily = JetBrainsMono, style = MaterialTheme.typography.bodyMedium)
                                }
                                Text("${clip.duration}s", fontFamily = JetBrainsMono, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // Grapple Target 3D Controls (shown when GRAPPLE is active)
        item {
            AnimatedVisibility(visible = state.sourceMode == "procedural" && state.proceduralMode == ProceduralMode.GRAPPLE) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, AmberEvent.copy(alpha = 0.5f)),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Anchor, contentDescription = null, tint = AmberEvent, modifier = Modifier.size(16.dp))
                            Text(
                                text = stringResource(R.string.anim_grapple_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = AmberEvent,
                            )
                        }
                        Text(
                            text = stringResource(R.string.anim_grapple_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                        )
                        CoordSlider("X", state.grappleX, -3.5f..3.5f, AxisX) { viewModel.updateGrappleTarget(x = it) }
                        CoordSlider("Y", state.grappleY, 0.3f..4.0f, AxisY) { viewModel.updateGrappleTarget(y = it) }
                        CoordSlider("Z", state.grappleZ, -3.5f..3.5f, AxisZ) { viewModel.updateGrappleTarget(z = it) }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.updateGrappleTarget(-1.35f, 2.15f, 0.85f) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(6.dp),
                            ) {
                                Text("Alto Izq", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = { viewModel.updateGrappleTarget(0f, 3.1f, 1.4f) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(6.dp),
                            ) {
                                Text("Techo", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = { viewModel.updateGrappleTarget(1.5f, 1.8f, 1.2f) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(6.dp),
                            ) {
                                Text("Lateral", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        // Playback Sliders: Speed, Amplitude, Lean
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ParamSlider(
                        label = stringResource(R.string.anim_speed),
                        value = state.speed,
                        range = 0.1f..2.5f,
                        formatted = "${"%.2f".format(state.speed)}x",
                        onValueChange = { viewModel.updateAnimParams(speed = it) },
                    )
                    ParamSlider(
                        label = stringResource(R.string.anim_amplitude),
                        value = state.amplitude,
                        range = 0.0f..1.8f,
                        formatted = "${"%.2f".format(state.amplitude)}",
                        onValueChange = { viewModel.updateAnimParams(amplitude = it) },
                    )
                    ParamSlider(
                        label = stringResource(R.string.anim_lean),
                        value = state.lean,
                        range = -35f..35f,
                        formatted = "${state.lean.roundToInt()}°",
                        onValueChange = { viewModel.updateAnimParams(lean = it) },
                    )
                }
            }
        }

        // Transport Buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { viewModel.togglePlayPause() },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("anim_play_pause_btn"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Icon(
                        imageVector = if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(if (state.playing) R.string.action_pause else R.string.action_play))
                }
                OutlinedButton(
                    onClick = { viewModel.resetPose() },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("anim_reset_pose_btn"),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_reset_pose))
                }
            }
        }
    }
}

@Composable
private fun ParamSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    formatted: String,
    onValueChange: (Float) -> Unit,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(text = formatted, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.outline,
            ),
        )
    }
}

@Composable
private fun CoordSlider(
    axis: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    color: Color,
    onValueChange: (Float) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(axis, style = MaterialTheme.typography.labelSmall, color = color, modifier = Modifier.width(18.dp))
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
            "${"%.2f".format(value)}m",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(46.dp),
        )
    }
}
