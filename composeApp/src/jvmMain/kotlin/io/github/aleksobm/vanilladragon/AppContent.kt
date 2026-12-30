/**
 * @fileName AppContent.kt
 */
package io.github.aleksobm.vanilladragon

import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import io.github.aleksobm.vanilladragon.controls.PlayerControls
import io.github.aleksobm.vanilladragon.media.isExternalMediaDrag
import io.github.aleksobm.vanilladragon.playback.PlaybackMode
import io.github.aleksobm.vanilladragon.tabs.PlaylistTabs
import io.github.aleksobm.vanilladragon.tabs.TabMovementConfig
import io.github.aleksobm.vanilladragon.tabs.PlaylistTab
import io.github.aleksobm.vanilladragon.track.Track
import io.github.aleksobm.vanilladragon.track.TrackDragLogger
import io.github.aleksobm.vanilladragon.track.TrackList
import io.github.kdroidfilter.composemediaplayer.audio.AudioPlayerState

@Composable
internal fun AppContent(
    tabs: List<PlaylistTab>,
    activeTabIndex: Int,
    activeTab: PlaylistTab?,
    currentTrack: Track?,
    selectedTrack: Track?,
    seekDuration: Long,
    sliderPosition: Float,
    playerState: AudioPlayerState,
    volume: Float,
    radioLoading: Boolean,
    playbackMode: PlaybackMode,
    playbackError: String?,
    tabMovementConfig: TabMovementConfig,
    tabsDropTarget: DragAndDropTarget,
    tracksDropTarget: DragAndDropTarget,
    onSeek: (Long) -> Unit,
    onPositionChange: (Float) -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onStop: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeatTrack: () -> Unit,
    onToggleRepeatPlaylist: () -> Unit,
    onTabSelected: (Int) -> Unit,
    onTabClosed: (Int) -> Unit,
    onTabRenamed: (Int, String) -> Unit,
    onTabMoved: (Int, Int) -> Unit,
    onTrackCopy: (Int, Track) -> Unit,
    onTrackClick: (Track) -> Unit,
    onTrackRemove: (Track) -> Unit,
    isRecording: Boolean,
    recordingError: String?,
    onToggleRecording: () -> Unit,
    onDismissRecordingError: () -> Unit,
    onDismissPlaybackError: () -> Unit
) {
    var draggedTrack by remember { mutableStateOf<Track?>(null) }
    var dragPosition by remember { mutableStateOf<Offset?>(null) }
    var tabBounds by remember { mutableStateOf<Map<Int, Rect>>(emptyMap()) }
    var rootCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { rootCoordinates = it }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PlayerControls(
                currentTrackName = currentTrack?.name,
                duration = seekDuration,
                position = sliderPosition,
                playerState = playerState,
                volume = volume,
                isRadio = currentTrack?.streamUrl != null,
                radioLoading = radioLoading,
                shuffleEnabled = playbackMode == PlaybackMode.SHUFFLE,
                repeatTrack = playbackMode == PlaybackMode.REPEAT_TRACK,
                repeatPlaylist = playbackMode == PlaybackMode.REPEAT_PLAYLIST,
                hasTracks = activeTab?.tracks?.isNotEmpty() == true,
                onSeek = onSeek,
                onPositionChange = onPositionChange,
                onPlayPause = onPlayPause,
                onNext = onNext,
                onPrevious = onPrevious,
                onStop = onStop,
                onVolumeChange = onVolumeChange,
                onToggleShuffle = onToggleShuffle,
                onToggleRepeatTrack = onToggleRepeatTrack,
                onToggleRepeatPlaylist = onToggleRepeatPlaylist,
                isRecording = isRecording,
                recordingError = recordingError,
                onToggleRecording = onToggleRecording,
                onDismissRecordingError = onDismissRecordingError
            )

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .dragAndDropTarget(
                        shouldStartDragAndDrop = ::isExternalMediaDrag,
                        target = tabsDropTarget
                    ),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant,
                tonalElevation = 2.dp
            ) {
            if (tabs.isNotEmpty()) {
                PlaylistTabs(
                    tabs = tabs,
                    activeTabIndex = activeTabIndex,
                    onTabSelected = onTabSelected,
                    onTabClosed = onTabClosed,
                    onTabRenamed = onTabRenamed,
                    onTabMoved = onTabMoved,
                    onTabBoundsChanged = { index, bounds ->
                        tabBounds = tabBounds + (index to bounds)
                    },
                    tabMovementConfig = tabMovementConfig
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Drop folders or files here",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            playbackError?.let { message ->
                AlertDialog(
                    onDismissRequest = onDismissPlaybackError,
                    title = { Text("Playback error") },
                    text = { Text(message) },
                    confirmButton = {
                        TextButton(onClick = onDismissPlaybackError) {
                            Text("OK")
                        }
                    }
                )
            }
        }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .dragAndDropTarget(
                        shouldStartDragAndDrop = ::isExternalMediaDrag,
                        target = tracksDropTarget
                    ),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant,
                tonalElevation = 2.dp
            ) {
            TrackList(
                tracks = activeTab?.tracks ?: emptyList(),
                selectedTrack = selectedTrack,
                onTrackClick = onTrackClick,
                onTrackRemove = onTrackRemove,
                onTrackDragStart = { track, position ->
                    TrackDragLogger.logStart(track, position, tabBounds.size)
                    draggedTrack = track
                    dragPosition = position
                },
                onTrackDrag = { position -> dragPosition = position },
                onTrackDragEnd = { position ->
                    val track = draggedTrack
                    val targetIndex = tabBounds.entries
                        .firstOrNull { (_, bounds) -> bounds.contains(position) }
                        ?.key
                    if (track != null) {
                        TrackDragLogger.logEnd(
                            track = track,
                            position = position,
                            targetIndex = targetIndex,
                            boundsCount = tabBounds.size
                        )
                        if (targetIndex != null) {
                            onTrackCopy(targetIndex, track)
                        }
                    }
                    draggedTrack = null
                    dragPosition = null
                }
            )
            }
        }

        val track = draggedTrack
        val position = dragPosition
        if (track != null && position != null) {
            val localPosition = rootCoordinates?.windowToLocal(position)
            if (localPosition != null) {
                Surface(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (localPosition.x + 12.dp.toPx()).roundToInt(),
                                (localPosition.y + 12.dp.toPx()).roundToInt()
                            )
                        }
                        .zIndex(10f),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    tonalElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 300.dp)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = track.name,
                            maxLines = 1,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
    }
}
