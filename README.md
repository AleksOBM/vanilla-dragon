# Vanilla Dragon

<img alt="app_icon.png" height="100" src="composeApp/src/jvmMain/composeResources/drawable/app_icon.png" width="100"/>

**Vanilla Dragon is a desktop audio player built with Kotlin and Compose Multiplatform. It plays local
MP3, FLAC, OGG, and WAV files, organizes tracks into playlists, and supports Internet radio.**

## Screenshots

| Light theme | Dark theme |
|---|---|
| <img alt="Vanilla Dragon in light theme" height="400" src=".img/screen-light.png"/> | <img alt="Vanilla Dragon in dark theme" height="400" src=".img/screen-dark.png"/> |

## Download

If Java is not installed, download
[Oracle JDK 21 installer for your system](https://www.oracle.com/java/technologies/javase/jdk21-archive-downloads.html),
or for Windows, install the EXE file instead of the MSI.

Download a ready-made JAR, DEB, MSI, EXE (**EXE includes jdk21 web installer**) from the project's
[Releases](https://github.com/AleksOBM/vanilla-dragon/releases) page when a release is available.
The current release page is
[v1.0.0-alpha](https://github.com/AleksOBM/vanilla-dragon/releases/tag/v1.0.0-alpha).

## Supported platforms

Vanilla Dragon runs as a desktop application on Linux, macOS, and Windows. It also works on Windows 8.
The current build requires Java 21; **the JAR does not include Java**.

## How to use

- Create new playlists by dragging files, folders, and Internet radio links onto the tabs area.
- Add files and links to the active playlist by dragging them onto the track list.
- Copy a track to another playlist by dragging its row from the track list onto that playlist's tab.
- Add multiple radio stations from multiline text or `.txt`, `.url`, `.m3u`, `.m3u8`, and `.pls`
  files.
- Choose the light, dark, or system interface theme in `application.yaml`; the system theme adapts
  to your operating system's theme.
- Customize the application through `application.yaml`; see the
  [configuration guide](.docs/application-config.md) for file locations and available parameters.
- Reorder playlists by dragging their tabs.
- Record a radio stream to a file when FFmpeg is installed.
- Control playback through the system tray menu.

### Radio recording

Radio recording requires FFmpeg and does not work without it. Download FFmpeg from the
[official website](https://ffmpeg.org/download.html), then install it separately or configure
its executable path in `application.yaml`. See the [FFmpeg setup guide](.docs/ffmpeg.md) for
detailed instructions.

### How to add a radio station from a web page
![How to add a radio station from a web page](.img/output.gif)

Radio record stream URLs:
https://gist.github.com/Zoobdude/9777dd47310c55a9606a1ead8e0151f3

## Documentation

- [Features](.docs/features.md)
- [Build and run](.docs/build-and-run.md)
- [Windows installation](.docs/windows-installation.md)
- [Application configuration](.docs/application-config.md)
- [Themes](.docs/theme.md)
- [Tab movement parameters](.docs/tab-movement.md)
- [Architecture](.docs/architecture.md)
- [Radio recording](.docs/radio-recording.md)
- [Radio stream cache](.docs/application-config.md#radio-stream-cache)
- [FFmpeg setup](.docs/ffmpeg.md)

## Acknowledgements

Audio playback is powered by
[`io.github.kdroidfilter:composemediaplayer-audio`](https://mvnrepository.com/artifact/io.github.kdroidfilter/composemediaplayer-audio)  
from [kdroidfilter:composemediaplayer github repository](https://github.com/kdroidFilter/ComposeMediaPlayer).

## License

This project is distributed under the MIT License. See [LICENSE.md](LICENSE.md).
