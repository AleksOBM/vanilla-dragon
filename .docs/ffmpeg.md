# FFmpeg setup

Radio recording requires FFmpeg. Without FFmpeg, Vanilla Dragon cannot decode radio streams or save
recordings.

## Use FFmpeg from PATH

Leave the default configuration:

```yaml
recording:
  ffmpegPath: ffmpeg
```

On Windows, install FFmpeg from PowerShell:

```powershell
winget install --id Gyan.FFmpeg.Shared -e --accept-source-agreements --accept-package-agreements
```

Alternatively, download it from the
[official FFmpeg download page](https://ffmpeg.org/download.html), extract it, and add its
`bin` directory to the user `PATH`. For example, if it was extracted to `C:\ffmpeg`, run:

```powershell
$ffmpegBin = "C:\ffmpeg\bin"; $userPath = [Environment]::GetEnvironmentVariable("Path", "User"); if (($userPath -split ";") -notcontains $ffmpegBin) { [Environment]::SetEnvironmentVariable("Path", (($userPath.TrimEnd(";") + ";" + $ffmpegBin).Trim(";")), "User") }
```

Restart Vanilla Dragon after changing `PATH`.

### Windows 8

The latest FFmpeg builds may not work on Windows 8. The following archive was verified to work:

```text
ffmpeg-N-118385-g0225fe857d-win64-gpl.zip
```

After extracting it to `C:\Program Files\ffmpeg-N-118385-g0225fe857d-win64-gpl`, configure
Vanilla Dragon directly:

```yaml
recording:
  ffmpegPath: 'C:\Program Files\ffmpeg-N-118385-g0225fe857d-win64-gpl\bin\ffmpeg.exe'
```

## Configure an explicit path

If FFmpeg is not in `PATH`, set its executable path in `application.yaml`:

```yaml
recording:
  ffmpegPath: "C:/ffmpeg/bin/ffmpeg.exe"
```

On Windows, use `/` in a double-quoted path or single quotes for backslashes:

```yaml
recording:
  ffmpegPath: 'C:\ffmpeg\bin\ffmpeg.exe'
```

The path must point to the FFmpeg executable, not only to its containing directory.
