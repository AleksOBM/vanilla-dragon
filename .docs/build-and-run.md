# Build and run

Vanilla Dragon requires JDK 21. Newer JDK versions may not be supported by the current Kotlin compiler.
Check the installed version with:

```shell
java -version
```

Run these commands from the project root.

## Run the app directly

Linux and macOS:

```shell
./gradlew :composeApp:run
```

Windows:

```powershell
.\gradlew.bat :composeApp:run
```

Gradle builds the app and runs it on the current machine.

## Build a self-contained JAR

Linux and macOS:

```shell
./gradlew :composeApp:packageUberJarForCurrentOS
```

Windows:

```powershell
.\gradlew.bat :composeApp:packageUberJarForCurrentOS
```

The JAR is written to `composeApp/build/compose/jars/vanilla-dragon_1.0.0_uber.jar`.
Run it with:

```shell
java -jar composeApp/build/compose/jars/vanilla-dragon_1.0.0_uber.jar
```

Build on the target operating system to get the matching artifact. A JAR built on Linux is not a
Windows installer.

## Build a native installer

Native installers are specific to the target operating system. The Windows
bootstrapper checks for Java 21 and can install it before the application MSI:

| Target | Command |
|---|---|
| Linux (`.deb`) | `./gradlew :composeApp:packageDeb` |
| Windows (`.msi`) | `.\gradlew.bat :composeApp:packageMsi` |
| macOS (`.dmg`) | `./gradlew :composeApp:packageDmg` |

Installers are written under `composeApp/build/compose/binaries/` with these names:

- Linux: `vanilla-dragon_1.0.0_amd64.deb`
- Windows: `vanilla-dragon_1.0.0_windows-x64.msi`

Packaging and running them have not been verified on every operating system.

The Windows prerequisite installer is compiled separately with Inno Setup from
`installer/VanillaDragon.iss`.
