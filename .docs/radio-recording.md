# Radio recording

Vanilla Dragon records radio streams through FFmpeg, independently of the player volume and microphone.
The stream is decoded to PCM and encoded to FLAC. During a connection interruption, silence is
written until the stream becomes available again.

FFmpeg must be installed. By default, Vanilla Dragon searches for `ffmpeg` in `PATH`. A custom
executable path can be configured:

Configure the destination in `application.yaml`:

```yaml
recording:
  directory: "~/Music/Vanilla Dragon/Recordings"
  ffmpegPath: "C:/ffmpeg/bin/ffmpeg.exe"
  format: flac
```

Use `ffmpegPath: ffmpeg` to use the executable from `PATH`. See
[FFmpeg setup](ffmpeg.md) for installation instructions.

The recording button is available while an Internet radio track is playing. A new FLAC file is
created for each recording session. The current implementation supports the `flac` format.

Recording uses the same radio stream cache as playback. When recording starts, the file includes
the currently available cached data (up to the configured cache duration, 3 seconds by default),
including stream data that may already have been played, followed by newly received stream data.

Radio connection diagnostics can be enabled by an administrator in the embedded
`application-defaults.yaml`:

```yaml
logging:
  radioStreamDiagnostics: true
```

The default is `false` for production builds. The option is intentionally not present in the
user `application.yaml` and user configuration cannot override it. When enabled, diagnostics are
written to `~/Vanilla Dragon/radio-stream.log`.
