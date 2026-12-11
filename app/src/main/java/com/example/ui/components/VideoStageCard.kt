package com.example.ui.components

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Forward5
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay5
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.SURFACE_TYPE_SURFACE_VIEW
import com.example.R
import com.example.model.SubtitleCue
import com.example.model.SubtitlePosition
import com.example.model.SubtitleStyle
import com.example.model.SubtitleTimeFormat
import com.example.ui.theme.LocalStudioPalette

@Composable
fun VideoStageCard(
    exoPlayer: ExoPlayer,
    videoUri: Uri?,
    videoTitle: String?,
    currentPositionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    isMuted: Boolean,
    activeCue: SubtitleCue?,
    hasCues: Boolean,
    style: SubtitleStyle,
    onPickVideo: () -> Unit,
    onLoadSample: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekRelative: (Long) -> Unit,
    onToggleMute: () -> Unit,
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
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Subtitles,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = videoTitle ?: stringResource(R.string.stage_preview_label),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (videoUri != null) {
                    OutlinedButton(
                        onClick = onPickVideo,
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("stage_change_video_button")
                    ) {
                        Text(
                            text = stringResource(R.string.action_change_video),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            // Video + Subtitle Overlay Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black)
                    .testTag("video_stage_box"),
                contentAlignment = Alignment.Center
            ) {
                if (videoUri != null) {
                    PlayerSurface(
                        player = exoPlayer,
                        surfaceType = SURFACE_TYPE_SURFACE_VIEW,
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable { onTogglePlayPause() }
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.img_studio_stage_1797023209117),
                        contentDescription = stringResource(R.string.stage_empty_title),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.45f),
                                        Color.Black.copy(alpha = 0.72f)
                                    )
                                )
                            )
                    )
                    if (!hasCues) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.stage_empty_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = stringResource(R.string.stage_empty_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onPickVideo,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.testTag("stage_pick_video_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.UploadFile,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.action_pick_video))
                                }
                                OutlinedButton(
                                    onClick = onLoadSample,
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                                    modifier = Modifier.testTag("stage_load_sample_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_load_sample),
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                // Live Kurdish Subtitle Overlay Layer
                SubtitleOverlayLayer(
                    cue = activeCue,
                    style = style,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Cinema Transport & Timeline Scrubber
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val safeDuration = durationMs.coerceAtLeast(1000L)
                Slider(
                    value = currentPositionMs.coerceIn(0L, safeDuration).toFloat(),
                    onValueChange = { onSeekTo(it.toLong()) },
                    valueRange = 0f..safeDuration.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = palette.border
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("timeline_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${SubtitleTimeFormat.formatClock(currentPositionMs)} / ${SubtitleTimeFormat.formatClock(durationMs)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { onSeekRelative(-5000L) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("seek_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Replay5,
                                contentDescription = stringResource(R.string.action_seek_back),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { onTogglePlayPause() }
                                .testTag("play_pause_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = stringResource(R.string.action_play_pause),
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = { onSeekRelative(5000L) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("seek_forward_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Forward5,
                                contentDescription = stringResource(R.string.action_seek_forward),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        IconButton(
                            onClick = onToggleMute,
                            enabled = videoUri != null,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("mute_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = stringResource(R.string.action_mute_toggle),
                                tint = if (videoUri != null) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubtitleOverlayLayer(
    cue: SubtitleCue?,
    style: SubtitleStyle,
    modifier: Modifier = Modifier
) {
    val alignment = when (style.position) {
        SubtitlePosition.TOP -> Alignment.TopCenter
        SubtitlePosition.MIDDLE -> Alignment.Center
        SubtitlePosition.BOTTOM -> Alignment.BottomCenter
    }

    Box(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = alignment
    ) {
        val displayText = cue?.let { it.kurdishText.ifBlank { it.originalText } }.orEmpty()
        if (displayText.isNotBlank()) {
            val containerColor = if (style.showBackground) {
                Color.Black.copy(alpha = style.bgOpacity)
            } else {
                Color.Transparent
            }
            val shadow = if (style.textOutline) {
                Shadow(
                    color = Color.Black.copy(alpha = 0.95f),
                    offset = Offset(2f, 2f),
                    blurRadius = 6f
                )
            } else {
                null
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(containerColor)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = displayText,
                    style = TextStyle(
                        fontFamily = style.fontChoice.fontFamily,
                        fontSize = style.fontSizeSp.sp,
                        lineHeight = (style.fontSizeSp * 1.4f).sp,
                        fontWeight = FontWeight.SemiBold,
                        color = style.textColor.color,
                        textAlign = TextAlign.Center,
                        shadow = shadow
                    )
                )
            }
        }
    }
}
