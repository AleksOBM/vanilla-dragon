# Vanilla Dragon

<img alt="app_icon.png" height="100" src="composeApp/src/jvmMain/composeResources/drawable/app_icon.png" width="100"/>

Vanilla Dragon is a desktop audio player built with Kotlin and Compose Multiplatform. It plays local
MP3, FLAC, OGG, and WAV files, organizes tracks into playlists, and supports Internet radio.

## Features

- Add files, folders, and radio stream URLs by dragging them into the app.
- Add multiple radio URLs from multiline text or `.txt`, `.url`, `.m3u`, `.m3u8`, and `.pls` files.
- Drop media on the tabs area to create a playlist or on the track list to add it to the active
  playlist.
- Reorder playlist tabs by dragging them.
- Automatically scroll to newly created playlist tabs.
- Restore the last window position on the next launch.
- Use the system tray icon to keep the player available while the main window is closed.
- Use the supplied high-contrast tray icon consistently on all supported platforms.
- Use native platform tray integration where supported.
- Control playback from the tray menu.
- See a clear playback error when a stream cannot be played.
- Automatically reconnect radio streams after temporary network or VPN interruptions.
- Show a loading indicator while a radio stream is connecting or reconnecting.
- Detect network changes while a stream is playing and show the loading state immediately.
- Animate the recording button while a radio recording is active.

## How to use

Drag audio files or folders into the window to create a playlist. Drag additional files or radio
URLs onto the track list to add them to the active playlist. If a track is already present, VN
Music selects it and scrolls it into view.

Drag a tab left or right to reorder playlists. Neighboring tabs shift to preview the insertion
point, and the order is committed when you release the mouse button. Long tab titles are shortened
with an ellipsis. The dragged tab follows the mouse pointer during the preview and stays above
neighboring tabs. Tabs with different widths use their actual overlap to determine the preview
insertion point. Dragging behavior is configured through `application.yaml` next to the JAR, or in
the installer's `resources` directory;
embedded defaults are used when it is missing or invalid. The same file can select the light,
dark, or system theme.

## Download

Download a ready-made JAR from the project's
[Releases](https://github.com/AleksOBM/vanilla-dragon/releases) page when a release is available.
The current release page is
[v1.0.0-alpha](https://github.com/AleksOBM/vanilla-dragon/releases/tag/v1.0.0-alpha).

## Supported platforms

Vanilla Dragon runs as a desktop application on Linux, macOS, and Windows. The current build requires Java 21; the JAR does not include Java. It also works on Windows 8.

## Radio recording

Radio recording requires FFmpeg and does not work without it. Download FFmpeg from the
[official website](https://ffmpeg.org/download.html), then install it separately or configure
its executable path in `application.yaml`. See the [FFmpeg setup guide](.docs/ffmpeg.md) for
detailed instructions.

## Documentation

- [Build and run](.docs/build-and-run.md)
- [Themes](.docs/theme.md)
- [Tab movement parameters](.docs/tab-movement.md)
- [Architecture](.docs/architecture.md)
- [Radio recording](.docs/radio-recording.md)
- [FFmpeg setup](.docs/ffmpeg.md)

## Screenshots

| Light theme | Dark theme |
|---|---|
| <img alt="Vanilla Dragon in light theme" height="400" src=".img/screen-light.png"/> | <img alt="Vanilla Dragon in dark theme" height="400" src=".img/screen-dark.png"/> |

## How to add a radio station from a web page  
![How to add a radio station from a web page](.img/output.gif)

Radio record stream URLs:
https://gist.github.com/Zoobdude/9777dd47310c55a9606a1ead8e0151f3

## Acknowledgements

Audio playback is powered by
[`io.github.kdroidfilter:composemediaplayer-audio`](https://github.com/kdroidFilter/composeMp3Player).

## License

This project is distributed under the MIT License. See [LICENSE.md](LICENSE.md).
