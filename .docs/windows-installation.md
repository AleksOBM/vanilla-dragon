# Windows installation

The Windows installer is `installer\VanillaDragon.iss`. It provides a native
Windows setup page with Java and FFmpeg component information.

Compile it with [Inno Setup](https://jrsoftware.org/isinfo.php) on Windows.
You can install it from `cmd` using Windows Package Manager:

```cmd
winget install --id JRSoftware.InnoSetup6 -e
```

Alternatively, download it from the [official Inno Setup
page](https://jrsoftware.org/isinfo.php). The application MSI must already be
available at:

```text
composeApp\build\compose\binaries\main\msi\vanilla-dragon_1.0.0_windows-x64.msi
```

If Inno Setup is installed in its default location, run this command from the
repository root:

```cmd
"C:\Program Files (x86)\Inno Setup 6\ISCC.exe" installer\VanillaDragon.iss
```

Alternatively, add the Inno Setup directory to `PATH` and run
`iscc.exe installer\VanillaDragon.iss`.

The generated installer is saved to
`build\installer\vanilla-dragon_1.0.0_windows-x64.exe`.

The installer checks for Java 21 x64. If Java is missing, it downloads the
Oracle JDK MSI after user confirmation, verifies its SHA-256 checksum, installs
it with administrator privileges, and only then starts the application MSI.

The FFmpeg checkbox is intentionally disabled and unchecked. The installer
shows links to the official FFmpeg download page and the project setup guide.
