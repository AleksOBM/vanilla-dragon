package io.github.aleksobm.vanilladragon.tray

internal class TrayPlaybackActions {
    @Volatile
    var onPlay: () -> Unit = {}

    @Volatile
    var onPause: () -> Unit = {}

    @Volatile
    var onStop: () -> Unit = {}
}
