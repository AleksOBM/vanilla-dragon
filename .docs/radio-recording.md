# Radio recording

VN Music records radio streams through FFmpeg, independently of the player volume and microphone.
The stream is decoded to PCM and encoded to FLAC. During a connection interruption, silence is
written until the stream becomes available again.

FFmpeg must be installed and available as `ffmpeg` in `PATH`.

Configure the destination in `application.yaml`:

```yaml
recording:
  directory: "~/Music/VN Music/Recordings"
  format: flac
```

The recording button is available while an Internet radio track is playing. A new FLAC file is
created for each recording session. The current implementation supports the `flac` format.
