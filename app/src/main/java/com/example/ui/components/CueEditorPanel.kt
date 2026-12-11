package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SubtitlesOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.SubtitleCue
import com.example.model.SubtitleTimeFormat
import com.example.ui.theme.LocalStudioPalette

@Composable
fun CueEditorPanel(
    cues: List<SubtitleCue>,
    activeCueId: String?,
    selectedCueId: String?,
    onSelectCue: (SubtitleCue) -> Unit,
    onUpdateCueText: (cueId: String, kurdishText: String, originalText: String) -> Unit,
    onNudgeStart: (cueId: String, deltaMs: Long) -> Unit,
    onNudgeEnd: (cueId: String, deltaMs: Long) -> Unit,
    onAddCue: () -> Unit,
    onDeleteCue: (String) -> Unit,
    onLoadSample: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalStudioPalette.current

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                    Text(
                        text = stringResource(R.string.cues_section_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (cues.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "${cues.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                FilledTonalButton(
                    onClick = onAddCue,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("add_cue_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.action_add_cue))
                }
            }

            if (cues.isEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = palette.panelElevated,
                    border = BorderStroke(1.dp, palette.borderDashed),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SubtitlesOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = stringResource(R.string.cues_empty_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.cues_empty_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onLoadSample,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("cues_load_sample_button")
                        ) {
                            Text(stringResource(R.string.action_load_sample))
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    cues.forEachIndexed { index, cue ->
                        val isActive = cue.id == activeCueId || cue.id == selectedCueId
                        CueItemCard(
                            index = index + 1,
                            cue = cue,
                            isActive = isActive,
                            onSelect = { onSelectCue(cue) },
                            onUpdateText = { ku, orig -> onUpdateCueText(cue.id, ku, orig) },
                            onNudgeStart = { delta -> onNudgeStart(cue.id, delta) },
                            onNudgeEnd = { delta -> onNudgeEnd(cue.id, delta) },
                            onDelete = { onDeleteCue(cue.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CueItemCard(
    index: Int,
    cue: SubtitleCue,
    isActive: Boolean,
    onSelect: () -> Unit,
    onUpdateText: (kurdishText: String, originalText: String) -> Unit,
    onNudgeStart: (Long) -> Unit,
    onNudgeEnd: (Long) -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalStudioPalette.current
    val borderColor = if (isActive) MaterialTheme.colorScheme.primary else palette.border

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.panelElevated,
        border = BorderStroke(if (isActive) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect() }
            .testTag("cue_card_$index")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isActive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ) {
                        Text(
                            text = "#$index",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isActive) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    IconButton(
                        onClick = onSelect,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("cue_seek_$index")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = stringResource(R.string.action_play_pause),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    Text(
                        text = "${SubtitleTimeFormat.formatCompactTimestamp(cue.startMs)} → ${SubtitleTimeFormat.formatCompactTimestamp(cue.endMs)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("cue_delete_$index")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = stringResource(R.string.action_delete_cue),
                        tint = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }

            // Start/End Time Nudge Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TimeNudgeControl(
                    label = stringResource(R.string.cue_start_label),
                    timeText = SubtitleTimeFormat.formatCompactTimestamp(cue.startMs),
                    onMinus = { onNudgeStart(-100L) },
                    onPlus = { onNudgeStart(100L) },
                    modifier = Modifier.weight(1f)
                )
                TimeNudgeControl(
                    label = stringResource(R.string.cue_end_label),
                    timeText = SubtitleTimeFormat.formatCompactTimestamp(cue.endMs),
                    onMinus = { onNudgeEnd(-100L) },
                    onPlus = { onNudgeEnd(100L) },
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = cue.kurdishText,
                onValueChange = { onUpdateText(it, cue.originalText) },
                label = { Text(stringResource(R.string.cue_kurdish_label)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cue_kurdish_input_$index")
            )

            OutlinedTextField(
                value = cue.originalText,
                onValueChange = { onUpdateText(cue.kurdishText, it) },
                label = { Text(stringResource(R.string.cue_original_label)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cue_original_input_$index")
            )
        }
    }
}

@Composable
private fun TimeNudgeControl(
    label: String,
    timeText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalStudioPalette.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, palette.border),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            OutlinedButton(
                onClick = onMinus,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.heightIn(min = 38.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)
            ) {
                Text("-0.1", style = MaterialTheme.typography.labelSmall)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            OutlinedButton(
                onClick = onPlus,
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier.heightIn(min = 38.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)
            ) {
                Text("+0.1", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
