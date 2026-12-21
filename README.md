# Vanilla Dragon

<img alt="app_icon.png" height="100" src="composeApp/src/jvmMain/composeResources/drawable/app_icon.png" width="100"/>

Vanilla Dragon is a desktop audio player built with Kotlin and Compose Multiplatform. It plays local
MP3, FLAC, OGG, and WAV files, organizes tracks into playlists, and supports Internet radio.

## How to use

- Create new playlists by dragging files, folders, and Internet radio links onto the tabs area.
- Add files and links to the active playlist by dragging them onto the track list.
- Add multiple radio stations from multiline text or `.txt`, `.url`, `.m3u`, `.m3u8`, and `.pls`
  files.
- Choose the light, dark, or system interface theme in `application.yaml`; the system theme adapts
  to your operating system's theme.
- Customize the application through `application.yaml`; see the
  [configuration guide](.docs/application-config.md) for file locations and available parameters.
- Reorder playlists by dragging their tabs.
- Record a radio stream to a file when FFmpeg is installed.
- Control playback through the system tray menu.

## Download

Download a ready-made JAR, DEB, MSI, EXE (EXE includes jdk web installer) from the project's
[Releases](https://github.com/AleksOBM/vanilla-dragon/releases) page when a release is available.
The current release page is
[v1.0.0-alpha](https://github.com/AleksOBM/vanilla-dragon/releases/tag/v1.0.0-alpha).

The Windows setup executable (`vanilla-dragon-setup.exe`) requires Java 21.
If Java is not installed, download the
[Oracle JDK 21 Windows x64 installer](https://download.oracle.com/java/21/archive/jdk-21.0.12.1_windows-x64_bin.msi).

## Supported platforms

Vanilla Dragon runs as a desktop application on Linux, macOS, and Windows. 
The current build requires Java 21; the JAR does not include Java. It also works on Windows 8.

## Radio recording

Radio recording requires FFmpeg and does not work without it. Download FFmpeg from the
[official website](https://ffmpeg.org/download.html), then install it separately or configure
its executable path in `application.yaml`. See the [FFmpeg setup guide](.docs/ffmpeg.md) for
detailed instructions.

## Documentation

- [Features](.docs/features.md)
- [Build and run](.docs/build-and-run.md)
- [Windows installation](.docs/windows-installation.md)
- [Application configuration](.docs/application-config.md)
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
