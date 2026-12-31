/**
 * @fileName App.kt
 */
package io.github.aleksobm.vanilladragon

import androidx.compose.runtime.*
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import io.github.aleksobm.vanilladragon.media.DroppedMedia
import io.github.aleksobm.vanilladragon.media.extractDroppedMedia
import io.github.aleksobm.vanilladragon.playback.PlaybackMode
import io.github.aleksobm.vanilladragon.recording.RadioRecorder
import io.github.aleksobm.vanilladragon.recording.RadioRecordingConfig
import io.github.aleksobm.vanilladragon.radio.RadioStreamCache
import io.github.aleksobm.vanilladragon.radio.RadioStreamLogger
import io.github.aleksobm.vanilladragon.tabs.*
import io.github.aleksobm.vanilladragon.tray.TrayPlaybackActions
import io.github.aleksobm.vanilladragon.track.Track
import io.github.aleksobm.vanilladragon.track.AudioPlaybackErrorLogger
import io.github.aleksobm.vanilladragon.track.TrackDragLogger
import io.github.aleksobm.vanilladragon.track.TrackPlaybackLogger
import io.github.aleksobm.vanilladragon.track.audioExtensions
import io.github.aleksobm.vanilladragon.track.loadTracksFromFolder
import io.github.kdroidfilter.composemediaplayer.audio.AudioPlayerState
import io.github.kdroidfilter.composemediaplayer.audio.ErrorListener
import io.github.kdroidfilter.composemediaplayer.audio.rememberAudioPlayerLiveState
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.net.NetworkInterface
import kotlin.time.Duration.Companion.milliseconds

@Composable
internal fun App(
    tabMovementConfig: TabMovementConfig,
    radioConfig: RadioStreamConfig,
    recordingConfig: RadioRecordingConfig,
    trayPlaybackActions: TrayPlaybackActions
) {
    val audioState = rememberAudioPlayerLiveState()

    var tabs by remember { mutableStateOf<List<PlaylistTab>>(emptyList()) }
    var activeTabIndex by remember { mutableStateOf(-1) }

    LaunchedEffect(Unit) {
        val loadedTabs = loadTabs()
        if (loadedTabs.isNotEmpty()) {
            tabs = loadedTabs
            activeTabIndex = 0
        }
    }

    LaunchedEffect(tabs) {
        saveTabs(tabs)
    }

    var volume by remember { mutableStateOf(1f) }
    var currentTrack by remember { mutableStateOf<Track?>(null) }
    var selectedTrack by remember { mutableStateOf<Track?>(null) }
    var sliderPosition by remember { mutableStateOf(0f) }
    var playbackMode by remember { mutableStateOf(PlaybackMode.REPEAT_PLAYLIST) }
    var manuallyStopped by remember { mutableStateOf(false) }
    var awaitingTrackRestart by remember { mutableStateOf(false) }
    var isSeeking by remember { mutableStateOf(false) }
    var seekDuration by remember { mutableStateOf(0L) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var radioLoading by remember { mutableStateOf(false) }
    var radioPreloading by remember { mutableStateOf(false) }
    var radioDiscontinuityGeneration by remember { mutableIntStateOf(0) }
    var recordingError by remember { mutableStateOf<String?>(null) }
    var recordingJob by remember { mutableStateOf<Job?>(null) }
    val seekScope = rememberCoroutineScope()
    val radioRecorder = remember(recordingConfig) { RadioRecorder(recordingConfig) }
    val radioStreamCache = remember(radioConfig) {
        RadioStreamCache(radioConfig.cacheDuration) {
            radioDiscontinuityGeneration++
        }
    }
    var reconnectJob by remember { mutableStateOf<Job?>(null) }
    var playbackGeneration by remember { mutableIntStateOf(0) }
    val playerState = audioState.state
    val isSeekingState = rememberUpdatedState(isSeeking)
    val awaitingTrackRestartState = rememberUpdatedState(awaitingTrackRestart)
    val isRadioTrackState = rememberUpdatedState(currentTrack?.streamUrl != null)
    val currentTrackState = rememberUpdatedState(currentTrack)

    DisposableEffect(radioStreamCache) {
        onDispose { radioStreamCache.close() }
    }

    LaunchedEffect(radioDiscontinuityGeneration) {
        if (radioDiscontinuityGeneration == 0) return@LaunchedEffect
        val track = currentTrack?.takeIf { it.streamUrl != null } ?: return@LaunchedEffect
        if (manuallyStopped) return@LaunchedEffect

        RadioStreamLogger.log("PLAYER_STOP_FOR_DISCONTINUITY")
        radioLoading = true
        radioPreloading = true
        reconnectJob?.cancel()
        reconnectJob = null
        runCatching { audioState.player.stop() }
        delay(100.milliseconds)
        if (currentTrack?.path != track.path || manuallyStopped) return@LaunchedEffect

        radioStreamCache.start(track.path)
        radioStreamCache.awaitReady()
        if (currentTrack?.path == track.path && !manuallyStopped) {
            radioPreloading = false
            runCatching { audioState.player.play(radioStreamCache.url()) }
        }
    }

    val activeTab = tabs.getOrNull(activeTabIndex)
    val currentTabs = rememberUpdatedState(tabs)
    val currentActiveTabIndex = rememberUpdatedState(activeTabIndex)

    DisposableEffect(audioState.player) {
        audioState.player.setOnErrorListener(object : ErrorListener {
            override fun onError(message: String?) {
                RadioStreamLogger.log("PLAYER_ERROR", "message=$message")
                val track = currentTrackState.value
                if (track?.streamUrl == null && track != null) {
                    AudioPlaybackErrorLogger.log(
                        "PLAYER_ERROR",
                        "path=${track.path}, message=${message ?: "unknown"}"
                    )
                }
                if (!isRadioTrackState.value) {
                    playbackError =
                        "Unable to play this audio file. Please check that the file is accessible and not corrupted."
                }
            }
        })
        onDispose {}
    }

    fun cancelReconnect() {
        reconnectJob?.cancel()
        reconnectJob = null
    }

    fun stopRecording() {
        radioRecorder.stop()
        recordingJob?.cancel()
        recordingJob = null
    }

    fun stopPlayback() {
        TrackPlaybackLogger.log(
            "STOP_REQUEST",
            "currentPath=${currentTrack?.path}, selectedPath=${selectedTrack?.path}, " +
                    "generation=$playbackGeneration, playerState=${audioState.player.currentPlayerState()}"
        )
        stopRecording()
        radioStreamCache.stop()
        radioPreloading = false
        manuallyStopped = true
        playbackGeneration++
        cancelReconnect()
        radioLoading = false
        audioState.player.stop()
        sliderPosition = 0f
    }

    fun toggleRecording() {
        val track = currentTrack ?: return
        if (recordingJob?.isActive == true) {
            stopRecording()
            return
        }
        if (track.streamUrl == null) return

        recordingError = null
        recordingJob = seekScope.launch {
            runCatching {
                radioRecorder.record(radioStreamCache.url(), track.name)
            }.onFailure { exception ->
                if (exception !is CancellationException) {
                    recordingError = exception.message
                        ?: "Unable to record this radio stream."
                }
            }
            recordingJob = null
        }
    }

    fun reconnectRadio(track: Track) {
        if (reconnectJob?.isActive == true) return
        if (radioPreloading) return
        if (audioState.player.currentPlayerState() != AudioPlayerState.IDLE) return

        RadioStreamLogger.log("PLAYER_RECONNECT", "track=${track.path.hashCode()}")
        radioLoading = true
        val generation = playbackGeneration
        reconnectJob = seekScope.launch {
            // A VPN switch can leave the old stream blocked without reporting an error.
            var retryDelay = 1_000L
            while (currentCoroutineContext().isActive &&
                generation == playbackGeneration &&
                currentTrack?.path == track.path &&
                !manuallyStopped
            ) {
                delay(retryDelay.milliseconds)
                radioStreamCache.awaitReady()
                if (!currentCoroutineContext().isActive ||
                    generation != playbackGeneration ||
                    currentTrack?.path != track.path ||
                    manuallyStopped ||
                    audioState.player.currentPlayerState() != AudioPlayerState.IDLE
                ) {
                    break
                }

                runCatching {
                    audioState.player.play(radioStreamCache.url())
                }
                var started = false
                repeat(30) {
                    if (!started) {
                        delay(100.milliseconds)
                        if (audioState.player.currentPlayerState() == AudioPlayerState.PLAYING) {
                            started = true
                        }
                    }
                }
                if (started) break
                retryDelay = (retryDelay * 2).coerceAtMost(10_000L)
            }
            reconnectJob = null
        }
    }

    fun networkSignature(): String = runCatching {
        NetworkInterface.getNetworkInterfaces()
            .asSequence()
            .filter { it.isUp && !it.isLoopback }
            .sortedBy { it.name }
            .joinToString("|") { networkInterface ->
                val addresses = networkInterface.interfaceAddresses
                    .map { it.address.hostAddress }
                    .sorted()
                    .joinToString(",")
                "${networkInterface.name}:$addresses"
            }
    }.getOrDefault("")

    fun playTrack(track: Track) {
        val previousPath = currentTrack?.path
        val previousSelectedPath = selectedTrack?.path
        TrackPlaybackLogger.log(
            "PLAY_REQUEST",
            "requestedPath=${track.path}, previousPath=$previousPath, " +
                    "previousSelectedPath=$previousSelectedPath, generation=$playbackGeneration, " +
                    "playerState=${audioState.player.currentPlayerState()}"
        )
        if (track.streamUrl == null && !track.file.isFile) {
            AudioPlaybackErrorLogger.log(
                "MISSING_FILE",
                "path=${track.path}, previousPath=$previousPath"
            )
            playbackError = "Audio file not found: ${track.path}"
            return
        }
        if (track.streamUrl != null) {
            RadioStreamLogger.log("PLAY_RADIO", "track=${track.path.hashCode()}")
        }
        // Invalidate completion handling before stopping the previous player instance.
        playbackGeneration++
        cancelReconnect()
        stopRecording()
        runCatching { audioState.player.stop() }
        radioStreamCache.stop()
        val isSameTrack = currentTrack?.path == track.path
        currentTrack = track
        selectedTrack = track
        TrackPlaybackLogger.log(
            "PLAY_ASSIGNED",
            "currentPath=${currentTrack?.path}, selectedPath=${selectedTrack?.path}, " +
                    "generation=$playbackGeneration"
        )
        sliderPosition = 0f
        if (!isSameTrack) {
            seekDuration = 0L
        }
        awaitingTrackRestart = true
        isSeeking = false
        manuallyStopped = false
        radioLoading = track.streamUrl != null
        radioPreloading = track.streamUrl != null
        if (track.streamUrl != null) {
            radioStreamCache.start(track.path)
            val generation = playbackGeneration
            seekScope.launch {
                radioStreamCache.awaitReady()
                if (generation == playbackGeneration && currentTrack?.path == track.path && !manuallyStopped) {
                    radioPreloading = false
                    runCatching { audioState.player.play(radioStreamCache.url()) }
                        .onFailure {
                            playbackError =
                                "Unable to play this radio stream. Please check that the link is correct and the stream is available."
                        }
                }
            }
        } else {
            runCatching { audioState.player.play(track.path) }
                .onFailure {
                    AudioPlaybackErrorLogger.log(
                        "PLAY_FAILURE",
                        "path=${track.path}, type=${it::class.simpleName}, " +
                                "message=${it.message ?: "unknown"}"
                    )
                    playbackError =
                        "Unable to play this audio file. Please check that the file is accessible and not corrupted."
                }
        }
    }

    fun isPlayableTrack(track: Track): Boolean {
        if (track.streamUrl != null || track.file.isFile) return true
        TrackPlaybackLogger.log(
            "AUTO_SKIP_MISSING",
            "path=${track.path}"
        )
        return false
    }

    fun seekTrack(ms: Long) {
        val track = currentTrack ?: return
        val duration = if (seekDuration > 0) seekDuration else audioState.duration
        if (duration <= 0L) {
            AudioPlaybackErrorLogger.log(
                "SEEK_IGNORED",
                "path=${track.path}, requestedPosition=$ms, duration=$duration"
            )
            return
        }
        val target = ms.coerceIn(0L, if (duration > 0) duration else ms)
        val wasPaused = audioState.player.currentPlayerState() == AudioPlayerState.PAUSED

        sliderPosition = target.toFloat()
        isSeeking = true

        seekScope.launch {
            val isFlac = track.path.substringAfterLast('.', "").lowercase() == "flac"

            suspend fun awaitSeekReady(): Boolean {
                // Some FLAC files briefly lose their duration while the player is recovering.
                repeat(150) {
                    val state = audioState.player.currentPlayerState()
                    val durationReady = audioState.player.currentDuration()?.let { it > 0 } == true
                    if ((state == AudioPlayerState.PLAYING || state == AudioPlayerState.PAUSED) &&
                        durationReady
                    ) {
                        return true
                    }
                    delay(100.milliseconds)
                }
                return false
            }

            if (isFlac && audioState.player.currentPlayerState() == AudioPlayerState.IDLE) {
                // Restart only when the player is actually idle; keep active playback intact.
                audioState.player.play(track.path)
            }
            if (!awaitSeekReady()) {
                AudioPlaybackErrorLogger.log(
                    "SEEK_IGNORED",
                    "path=${track.path}, requestedPosition=$target, reason=player-not-ready"
                )
                isSeeking = false
                return@launch
            }

            if (isFlac) {
                audioState.player.seekTo(target)
                delay(80.milliseconds)
                audioState.player.seekTo(target)
                if (wasPaused) {
                    audioState.player.pause()
                } else {
                    audioState.player.play()
                }
            } else {
                audioState.player.seekTo(target)
                delay(80.milliseconds)
                audioState.player.seekTo(target)
            }
            sliderPosition = target.toFloat()
            delay(120.milliseconds)
            isSeeking = false
        }
    }

    fun playNext() {
        if (playbackMode == PlaybackMode.REPEAT_TRACK) {
            currentTrack?.let(::playTrack)
            return
        }
        val tracks = activeTab?.tracks ?: return
        if (playbackMode == PlaybackMode.SHUFFLE) {
            val candidates = tracks
                .filter { it.path != currentTrack?.path }
                .filter(::isPlayableTrack)
                .ifEmpty { tracks.filter(::isPlayableTrack) }
            candidates.randomOrNull()?.let(::playTrack)
            return
        }
        val currentIndex = tracks.indexOfFirst { it.path == currentTrack?.path }
        if (currentIndex != -1) {
            val nextTrack = tracks
                .drop(currentIndex + 1)
                .firstOrNull(::isPlayableTrack)
            nextTrack?.let(::playTrack)
        }
    }

    fun playPrevious() {
        if (playbackMode == PlaybackMode.REPEAT_TRACK) {
            currentTrack?.let(::playTrack)
            return
        }
        val tracks = activeTab?.tracks ?: return
        val currentIndex = tracks.indexOfFirst { it.path == currentTrack?.path }
        if (currentIndex > 0) {
            playTrack(tracks[currentIndex - 1])
        }
    }

    LaunchedEffect(
        currentTrack?.path,
        activeTab?.id,
        playbackMode,
        manuallyStopped,
        playbackGeneration
    ) {
        val effectGeneration = playbackGeneration
        val effectTrackPath = currentTrack?.path
        var playbackStarted = false
        var endHandled = false
        var lastRadioPosition: Long? = null
        var radioStalledSince: Long? = null
        var radioElapsedMillis = 0L
        var radioLastPlayingAtNanos: Long? = null
        var lastNetworkCheckAt = 0L
        var lastNetworkSignature: String? = null
        var lastLoggedPlayerState: AudioPlayerState? = null
        while (true) {
            val state = audioState.player.currentPlayerState()
            val currentPosition = audioState.player.currentPosition()
            val position = currentPosition ?: 0L
            val duration = audioState.player.currentDuration() ?: 0L
            val isRadio = currentTrack?.streamUrl != null
            val now = System.nanoTime()

            if (state != lastLoggedPlayerState) {
                RadioStreamLogger.log("PLAYER_STATE", "state=$state")
                TrackPlaybackLogger.log(
                    "PLAYER_STATE",
                    "state=$state, currentPath=${currentTrack?.path}, " +
                            "effectTrackPath=$effectTrackPath, generation=$playbackGeneration, " +
                            "effectGeneration=$effectGeneration, manuallyStopped=$manuallyStopped, " +
                            "playbackStarted=$playbackStarted, position=$position, duration=$duration, " +
                            "selectedPath=${selectedTrack?.path}"
                )
                lastLoggedPlayerState = state
            }

            if (duration > 0 && !isRadio) {
                seekDuration = duration
            }
            if (state == AudioPlayerState.PLAYING) {
                playbackStarted = true
                if (isRadio) {
                    val previousPlayingAtNanos = radioLastPlayingAtNanos
                    if (previousPlayingAtNanos != null) {
                        radioElapsedMillis +=
                            ((now - previousPlayingAtNanos) / 1_000_000L).coerceAtLeast(0L)
                    }
                    radioLastPlayingAtNanos = now
                    sliderPosition = radioElapsedMillis.toFloat()
                    awaitingTrackRestart = false
                } else if (awaitingTrackRestartState.value && position <= 1_000L) {
                    sliderPosition = position.toFloat()
                    awaitingTrackRestart = false
                } else if (!awaitingTrackRestartState.value && !isSeekingState.value) {
                    sliderPosition = position.toFloat()
                }
                if (duration > 0 && position < duration - 1_000) {
                    endHandled = false
                }
            } else if (state == AudioPlayerState.PAUSED &&
                !awaitingTrackRestartState.value && !isSeekingState.value
            ) {
                if (isRadio) {
                    radioLastPlayingAtNanos = null
                    sliderPosition = radioElapsedMillis.toFloat()
                } else {
                    sliderPosition = position.toFloat()
                }
            } else if (isRadio) {
                radioLastPlayingAtNanos = null
            }

            if (isRadio && playbackStarted && !manuallyStopped) {
                if (state == AudioPlayerState.IDLE) {
                    currentTrack?.let(::reconnectRadio)
                } else if (state == AudioPlayerState.PLAYING && currentPosition != null) {
                    if (lastRadioPosition == null) {
                        lastRadioPosition = currentPosition
                    } else if (lastRadioPosition == currentPosition) {
                        if (radioStalledSince == null) {
                            radioStalledSince = System.nanoTime()
                        }
                        val stalledFor = System.nanoTime() - radioStalledSince
                        if (stalledFor >= 8_000_000_000L) {
                            // The local cache continues feeding the player while upstream reconnects.
                            radioStalledSince = null
                        }
                    } else {
                        lastRadioPosition = currentPosition
                        radioStalledSince = null
                        radioLoading = false
                    }
                }
            } else {
                lastRadioPosition = null
                radioStalledSince = null
            }

            if (isRadio && !manuallyStopped && now - lastNetworkCheckAt >= 500_000_000L) {
                val currentNetworkSignature = networkSignature()
                if (lastNetworkSignature != null &&
                    currentNetworkSignature != lastNetworkSignature
                ) {
                    RadioStreamLogger.log(
                        "NETWORK_CHANGED",
                        "from=${lastNetworkSignature.hashCode()} to=${currentNetworkSignature.hashCode()}"
                    )
                    // Network changes can leave the player in PLAYING without receiving data.
                    radioLoading = true
                    // Stop Rodio before discarding a connection that may contain another AAC segment.
                    radioDiscontinuityGeneration++
                }
                lastNetworkSignature = currentNetworkSignature
                lastNetworkCheckAt = now
            } else if (!isRadio || manuallyStopped) {
                lastNetworkSignature = null
                lastNetworkCheckAt = 0L
            }

            // A seek near the end is not completion; advance only after the player becomes idle.
            val playbackFinished =
                state == AudioPlayerState.IDLE &&
                        playbackStarted &&
                        !isSeekingState.value &&
                        duration > 0L &&
                        position >= (duration - 1_000L).coerceAtLeast(0L)
            if (!isRadio && state == AudioPlayerState.IDLE && playbackStarted &&
                !endHandled && !isSeekingState.value && duration <= 0L
            ) {
                TrackPlaybackLogger.log(
                    "COMPLETION_IGNORED",
                    "currentPath=${currentTrack?.path}, position=$position, duration=$duration, " +
                            "generation=$playbackGeneration, effectGeneration=$effectGeneration"
                )
            }
            if (!isRadio && playbackFinished && !endHandled) {
                TrackPlaybackLogger.log(
                    "COMPLETION_CHECK",
                    "currentPath=${currentTrack?.path}, effectTrackPath=$effectTrackPath, " +
                            "generation=$playbackGeneration, effectGeneration=$effectGeneration, " +
                            "manuallyStopped=$manuallyStopped, currentMatchesEffect=" +
                            (currentTrack?.path == effectTrackPath)
                )
            }
            // A lost radio connection must not advance the playlist like a finished file.
            if (!isRadio && !manuallyStopped && playbackStarted && !endHandled &&
                playbackFinished &&
                effectGeneration == playbackGeneration &&
                currentTrack?.path == effectTrackPath
            ) {
                endHandled = true
                val tracks = activeTab?.tracks.orEmpty()
                val currentIndex = tracks.indexOfFirst { it.path == currentTrack?.path }
                val nextTrack = when {
                    playbackMode == PlaybackMode.REPEAT_TRACK -> currentTrack
                    playbackMode == PlaybackMode.SHUFFLE ->
                        tracks
                            .filter { it.path != currentTrack?.path }
                            .filter(::isPlayableTrack)
                            .ifEmpty { tracks.filter(::isPlayableTrack) }
                            .randomOrNull()

                    currentIndex >= 0 -> tracks
                        .drop(currentIndex + 1)
                        .firstOrNull(::isPlayableTrack)

                    else -> null
                }
                if (nextTrack != null) {
                    TrackPlaybackLogger.log(
                        "AUTO_ADVANCE",
                        "fromPath=${currentTrack?.path}, toPath=${nextTrack.path}, " +
                                "mode=$playbackMode, generation=$playbackGeneration"
                    )
                    playbackStarted = false
                    if (playbackMode == PlaybackMode.REPEAT_TRACK) {
                        sliderPosition = 0f
                        awaitingTrackRestart = true
                    }
                    playTrack(nextTrack)
                }
            }
            delay(100.milliseconds)
        }
    }

    fun nextPlaylistNumber(): Int = tabs
        .mapNotNull { tab ->
            Regex("""New playlist (\d+)""")
                .matchEntire(tab.title)
                ?.groupValues
                ?.get(1)
                ?.toIntOrNull()
        }
        .maxOrNull()
        ?.plus(1)
        ?: 1

    fun addTabFromFile(file: File, addToStart: Boolean = false) {
        val newTab = if (file.isDirectory) {
            PlaylistTab.fromFolder(file)
        } else {
            val playlistNumber = nextPlaylistNumber()

            PlaylistTab.fromFile(file)?.copy(
                title = "New playlist $playlistNumber"
            )
        }
        if (newTab != null) {
            tabs = if (addToStart) listOf(newTab) + tabs else tabs + newTab
            activeTabIndex = if (addToStart) 0 else tabs.size - 1
        }
    }

    fun addMediaAsPlaylist(files: List<File>, urls: List<String>) {
        val locations = files
            .filter { it.isFile && it.extension.lowercase() in audioExtensions }
            .map { it.absolutePath } + urls
        val newTab = PlaylistTab.fromLocations(
            locations = locations,
            title = "New playlist ${nextPlaylistNumber()}"
        )
        if (newTab != null) {
            tabs = listOf(newTab) + tabs
            activeTabIndex = 0
        }
    }

    fun addMediaToActivePlaylist(files: List<File>, urls: List<String>): Boolean {
        val tab = tabs.getOrNull(activeTabIndex) ?: return false
        val droppedTracks = files.flatMap { file ->
            if (file.isDirectory) {
                loadTracksFromFolder(file).orEmpty()
            } else if (file.isFile && file.extension.lowercase() in audioExtensions) {
                listOf(Track(file))
            } else {
                emptyList()
            }
        } + urls.mapNotNull { Track.fromUrl(it) }
        if (droppedTracks.isEmpty()) return false

        val tracks = tab.tracks.toMutableList()
        val paths = tracks.mapTo(mutableSetOf()) { it.path }
        for (droppedTrack in droppedTracks) {
            val path = droppedTrack.path
            val duplicateIndex = tracks.indexOfFirst { it.path == path }
            if (duplicateIndex < 0 && paths.add(path)) {
                tracks += droppedTrack
            }
        }

        if (tracks.size != tab.tracks.size) {
            val updatedTab = tab.copy(
                folderPath = null,
                filePath = tracks.firstOrNull()?.path,
                filePaths = tracks.map { it.path },
                tracks = tracks
            )
            tabs = tabs.toMutableList().also { it[activeTabIndex] = updatedTab }
        }
        return true
    }

    fun removeTrackFromActivePlaylist(track: Track) {
        val tab = tabs.getOrNull(activeTabIndex) ?: return
        val remainingTracks = tab.tracks.filterNot { it.path == track.path }
        if (remainingTracks.size == tab.tracks.size) return

        tabs = tabs.toMutableList().also { updatedTabs ->
            updatedTabs[activeTabIndex] = tab.copy(
                folderPath = null,
                filePath = remainingTracks.firstOrNull()?.path,
                filePaths = remainingTracks.map { it.path },
                tracks = remainingTracks
            )
        }
        if (selectedTrack?.path == track.path) {
            selectedTrack = null
        }
    }

    fun copyTrackToPlaylist(targetIndex: Int, sourceTrack: Track) {
        val latestTabs = currentTabs.value
        val sourceTab = latestTabs.getOrNull(currentActiveTabIndex.value)
        val targetTab = latestTabs.getOrNull(targetIndex)
        if (sourceTab == null || targetTab == null) {
            TrackDragLogger.logCopy(
                sourceTrack,
                targetIndex,
                targetTab != null,
                false,
                "missing-source-or-target"
            )
            return
        }
        if (targetTab.id == sourceTab.id) {
            TrackDragLogger.logCopy(sourceTrack, targetIndex,
                targetFound = true,
                copied = false,
                reason = "same-playlist"
            )
            return
        }
        if (targetTab.tracks.any { it.path == sourceTrack.path }) {
            TrackDragLogger.logCopy(sourceTrack, targetIndex,
                targetFound = true,
                copied = false,
                reason = "duplicate-track"
            )
            return
        }

        val updatedTracks = targetTab.tracks + sourceTrack
        tabs = latestTabs.toMutableList().also { updatedTabs ->
            updatedTabs[targetIndex] = targetTab.copy(
                folderPath = null,
                filePath = updatedTracks.firstOrNull()?.path,
                filePaths = updatedTracks.map { it.path },
                tracks = updatedTracks
            )
        }
        activeTabIndex = targetIndex
        TrackDragLogger.logCopy(sourceTrack, targetIndex,
            targetFound = true,
            copied = true,
            reason = "copied"
        )
    }

    val tabsDropHandler = rememberUpdatedState(newValue = { media: DroppedMedia ->
        val droppedFolders = media.files.filter { it.isDirectory }
        droppedFolders.asReversed().forEach { addTabFromFile(it, addToStart = true) }

        val droppedFiles = media.files.filter { it.isFile }
        if (droppedFiles.isNotEmpty() || media.urls.isNotEmpty()) {
            addMediaAsPlaylist(droppedFiles, media.urls)
        }
        droppedFolders.isNotEmpty() || droppedFiles.isNotEmpty() || media.urls.isNotEmpty()
    })
    val tracksDropHandler = rememberUpdatedState(newValue = { media: DroppedMedia ->
        addMediaToActivePlaylist(media.files, media.urls)
    })
    val tabsDropTarget = remember {
        object : DragAndDropTarget {
            override fun onDrop(event: DragAndDropEvent): Boolean {
                val media = extractDroppedMedia(event)
                return tabsDropHandler.value(media)
            }
        }
    }
    val tracksDropTarget = remember {
        object : DragAndDropTarget {
            override fun onDrop(event: DragAndDropEvent): Boolean {
                val media = extractDroppedMedia(event)
                return tracksDropHandler.value(media)
            }
        }
    }

    val trayPlayAction = rememberUpdatedState {
        when (playerState) {
            AudioPlayerState.PLAYING -> Unit
            AudioPlayerState.PAUSED -> audioState.player.play()
            else -> currentTrack?.let(::playTrack)
        }
    }
    val trayPauseAction = rememberUpdatedState {
        if (playerState == AudioPlayerState.PLAYING) {
            audioState.player.pause()
        }
    }
    val trayStopAction = rememberUpdatedState(::stopPlayback)
    DisposableEffect(trayPlaybackActions) {
        trayPlaybackActions.onPlay = { trayPlayAction.value() }
        trayPlaybackActions.onPause = { trayPauseAction.value() }
        trayPlaybackActions.onStop = { trayStopAction.value() }
        onDispose {
            trayPlaybackActions.onPlay = {}
            trayPlaybackActions.onPause = {}
            trayPlaybackActions.onStop = {}
        }
    }

    AppContent(
        tabs = tabs,
        activeTabIndex = activeTabIndex,
        activeTab = activeTab,
        currentTrack = currentTrack,
        selectedTrack = selectedTrack,
        seekDuration = seekDuration,
        sliderPosition = sliderPosition,
        playerState = playerState,
        volume = volume,
        radioLoading = radioLoading,
        playbackMode = playbackMode,
        playbackError = playbackError,
        tabMovementConfig = tabMovementConfig,
        tabsDropTarget = tabsDropTarget,
        tracksDropTarget = tracksDropTarget,
        onSeek = ::seekTrack,
        onPositionChange = { position ->
            isSeeking = true
            sliderPosition = position
        },
        onPlayPause = {
            when (playerState) {
                AudioPlayerState.PLAYING -> audioState.player.pause()
                AudioPlayerState.PAUSED -> audioState.player.play()
                else -> currentTrack?.let { playTrack(it) }
            }
        },
        onNext = ::playNext,
        onPrevious = ::playPrevious,
        onStop = ::stopPlayback,
        onVolumeChange = { value ->
            volume = value
            audioState.player.setVolume(value)
        },
        onToggleShuffle = { playbackMode = PlaybackMode.SHUFFLE },
        onToggleRepeatTrack = { playbackMode = PlaybackMode.REPEAT_TRACK },
        onToggleRepeatPlaylist = { playbackMode = PlaybackMode.REPEAT_PLAYLIST },
        onTabSelected = { activeTabIndex = it },
        onTabClosed = { index ->
            tabs = tabs.filterIndexed { i, _ -> i != index }
            if (activeTabIndex >= tabs.size) {
                activeTabIndex = tabs.size - 1
            } else if (index < activeTabIndex) {
                activeTabIndex--
            }
        },
        onTabRenamed = { index, title ->
            tabs = tabs.mapIndexed { i, tab ->
                if (i == index) tab.copy(title = title) else tab
            }
        },
        onTabMoved = { fromIndex, toIndex ->
            if (fromIndex != toIndex) {
                val activeTabId = tabs.getOrNull(activeTabIndex)?.id
                val updatedTabs = tabs.toMutableList().also { reorderedTabs ->
                    val movedTab = reorderedTabs.removeAt(fromIndex)
                    reorderedTabs.add(toIndex, movedTab)
                }
                tabs = updatedTabs
                // Preserve the selected tab by identity instead of its changing index.
                val newActiveIndex = updatedTabs.indexOfFirst { it.id == activeTabId }
                if (newActiveIndex >= 0) {
                    activeTabIndex = newActiveIndex
                }
            }
        },
        onTrackCopy = ::copyTrackToPlaylist,
        onTrackClick = ::playTrack,
        onTrackRemove = ::removeTrackFromActivePlaylist,
        isRecording = recordingJob?.isActive == true,
        recordingError = recordingError,
        onToggleRecording = ::toggleRecording,
        onDismissRecordingError = { recordingError = null },
        onDismissPlaybackError = { playbackError = null }
    )
}