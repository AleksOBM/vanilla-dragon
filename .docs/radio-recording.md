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
