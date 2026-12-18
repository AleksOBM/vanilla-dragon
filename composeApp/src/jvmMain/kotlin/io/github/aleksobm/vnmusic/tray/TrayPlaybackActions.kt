package io.github.aleksobm.vnmusic.tray

internal class TrayPlaybackActions {
    @Volatile
    var onPlay: () -> Unit = {}

    @Volatile
    var onPause: () -> Unit = {}

    @Volatile
    var onStop: () -> Unit = {}
}
