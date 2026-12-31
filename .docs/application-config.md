# Configuration via `application.yaml`

Vanilla Dragon loads user settings from the external `application.yaml` file. If the
file is missing or contains invalid YAML, the application uses its built-in defaults.

## File location

The location depends on the installation method:

| System | Location |
|---|---|
| Windows (MSI) | `resources\application.yaml` inside the installation directory, usually `C:\Program Files\Vanilla Dragon\resources\application.yaml` |
| Linux (DEB) | `resources/application.yaml` inside the installation directory, usually `/opt/vanilla-dragon/resources/application.yaml` |
| macOS (DMG) | `Vanilla Dragon.app/Contents/app/resources/application.yaml`, usually inside `/Applications` |
| Standalone JAR | Next to the JAR file: `application.yaml`; you can also use a `resources` directory next to the JAR |

For installed applications, the file in the `resources` directory is used first.
When running a standalone JAR, `resources/application.yaml` takes precedence if
that directory exists; otherwise, `application.yaml` next to the JAR is used.

## User settings

### Interface

| Parameter | Default | Description |
|---|---:|---|
| `theme` | `system` | Interface theme: `light`, `dark`, `system`, `blue`, `sepia`, `dracula`, `nord`, or `amoled`. |

### Radio recording

| Parameter | Default | Description |
|---|---:|---|
| `recording.directory` | `~/Music/Vanilla Dragon/Recordings` | Directory where recordings are saved. |
| `recording.ffmpegPath` | `ffmpeg` | Path to the FFmpeg executable or a command name available in `PATH`. |
| `recording.format` | `flac` | Recording format. The current version supports `flac`. |

### Radio stream cache

| Parameter | Default | Description |
|---|---:|---|
| `radio.streamCacheSeconds` | `3` | Live stream cache size in seconds. The cache is cleared when the station or track changes. |

Minimal user configuration example:

```yaml
theme: dark
radio:
  streamCacheSeconds: 3
recording:
  directory: "~/Music/Vanilla Dragon/Recordings"
  ffmpegPath: ffmpeg
  format: flac
```

## Additional developer settings

These settings are intended for diagnostics and fine-tuning tab behavior. They
usually do not need to be changed during normal application use.

### `logging`

| Parameter | Default | Description |
|---|---:|---|
| `logging.tabMovement` | `true` | Enables diagnostic tab movement logging. The log is written to `~/Vanilla Dragon/tab-movement.log`. |
| `logging.trackDrag` | `false` | Enables track drag diagnostics. The log is written to `~/Vanilla Dragon/track-drag.log`. |
| `logging.trackPlayback` | `false` | Enables track selection and playback diagnostics. The log is written to `~/Vanilla Dragon/track-playback.log`. |
| `logging.audioPlaybackErrors` | `false` | Enables local audio playback error logging. The log is written to `~/Vanilla Dragon/audio-playback-errors.log`. |

### `tabs`

| Parameter | Default | Description |
|---|---:|---|
| `tabs.allowMoveLeft` | `true` | Allows preliminary movement of a tab to the left. |
| `tabs.allowMoveRight` | `true` | Allows preliminary movement of a tab to the right. |
| `tabs.maxTabWidthDp` | `280` | Maximum tab width in dp. |
| `tabs.leftCompensationPx` | `0` | Scroll compensation when moving left. |
| `tabs.rightCompensationPx` | `0` | Scroll compensation when moving right. |
| `tabs.autoScrollEdgePx` | `48` | Distance from the window edge that enables automatic scrolling. |
| `tabs.autoScrollHiddenThreshold` | `0.3` | Minimum hidden portion of a neighboring tab required to start scrolling. |
| `tabs.reorderOverlapPx` | `10` | Required overlap with a neighboring tab to change the preview. |
| `tabs.placementAnimationDurationMillis` | `600` | Duration of the neighboring-tab repositioning animation in milliseconds. |
| `tabs.reorderPause` | `1080` | Pause between preview and scrolling steps in milliseconds. |
| `tabs.scrollWheelStepPx` | `50` | Distance the tab row scrolls per mouse-wheel event. |

Complete additional settings example:

```yaml
logging:
  tabMovement: false
  trackDrag: false
  trackPlayback: false
  audioPlaybackErrors: false
tabs:
  allowMoveLeft: true
  allowMoveRight: true
  maxTabWidthDp: 280
  leftCompensationPx: 0
  rightCompensationPx: 0
  autoScrollEdgePx: 48
  autoScrollHiddenThreshold: 0.3
  reorderOverlapPx: 10
  placementAnimationDurationMillis: 600
  reorderPause: 1080
  scrollWheelStepPx: 50
```
