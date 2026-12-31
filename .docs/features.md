# Features

- Add audio files and folders to playlists.
- Add radio stations from stream URLs, multiline text, or `.txt`, `.url`, `.m3u`, `.m3u8`, and
  `.pls` files.
- Create playlists by dropping media onto the tabs area.
- Add media to the active playlist by dropping it onto the track list.
- Copy tracks between playlists by dragging a track row onto another playlist tab.
- Track drag previews appear only after the pointer moves beyond the click threshold.
- Selecting a track stops the previous track without advancing to an unrelated next track.
- A track that stops before its duration is known is not treated as normally completed.
- Missing audio files do not interrupt the currently playing track.
- Missing files are skipped during automatic playback transitions.
- Missing-track search stops at the end of the playlist without wrapping around.
- Seeking waits for a recovering audio player instead of failing while duration is unavailable.
- Select an existing track and scroll it into view.
- Reorder playlist tabs by dragging them.
- Automatically scroll to newly created playlist tabs.
- Restore the last window position on the next launch.
- Keep the player available from the system tray when the main window is closed.
- Use native platform tray integration and a high-contrast tray icon where supported.
- Control playback from the tray menu.
- See a clear playback error when a stream cannot be played.
- Automatically reconnect radio streams after temporary network or VPN interruptions.
- See a loading indicator while a radio stream is connecting or reconnecting.
- See the loading state immediately when the network changes during playback.
- Record radio streams.
- See the recording button animate while a radio recording is active.
- Configure the light, dark, or system theme.

## Behavior details

Long tab titles are shortened with an ellipsis. The dragged tab follows the mouse pointer during
the preview and stays above neighboring tabs. Neighboring tabs shift to preview the insertion
point, and the order is committed when you release the mouse button. Tabs with different widths
use their actual overlap to determine the preview insertion point.

Dragging behavior is configured through `application.yaml` next to the JAR, or in the installer's
`resources` directory. Embedded defaults are used when it is missing or invalid.
