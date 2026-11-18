# Building and releasing

## Commands

Kita Studio needs Java 21. Always use the Gradle wrapper:

| Command | What it does |
|---|---|
| `./gradlew run` | Starts the program (launch window, then the studio). |
| `./gradlew build` | Compiles and runs the tests. |
| `./gradlew test` | Runs the tests only (JUnit, in `src/test`). |

## Version number

The version is set in `build.gradle.kts` (the release workflow passes it with `-PappVersion=...`). When Gradle builds the program it writes the version into a `kitastudio.properties` resource, which `AppInfo` reads at start-up and shows in the studio's About window and on the launch window's About page. If that file is missing (for example when running from an IDE without Gradle), the version shows as "unknown". `AppInfo` also holds the GitHub repository address and its "new issue" page used by the bug report, and the one-line description and credits list that both About screens show, so they cannot drift apart.

## Making a release

Pushing a version tag builds the program and publishes a GitHub release (`.github/workflows/release.yml`):

```sh
git tag v0.2.0
git push origin v0.2.0
```

Tags with a dash, such as `v0.2.0-beta`, become pre-releases.

The workflow:

1. Builds each installer on its own system, side by side, one job each. One failing does not stop the others.
2. Reads the version from the tag: `v0.2.0-beta` becomes `0.2.0-beta` for the program and `0.2.0` for the installer, which only accepts plain numbers. macOS refuses a first number of 0, so 0.x versions are labelled 1.0.0 inside the Mac app; the `.dmg` file name still shows the real version.
3. Runs jpackage (part of Java), which bundles the program's jars with a copy of Java.
4. Names every installer the same way: `KitaStudio-<version>-<system>.<type>`.
5. A last job runs `./gradlew build distZip distTar`, collects the installers and publishes the release with a `.zip` and a `.tar` of the plain program.

## Installers

Each installer brings its own Java, so nothing else is needed.

| System | File | First start |
|---|---|---|
| Windows | `KitaStudio-…-windows.exe` | Not signed: choose More info, then Run anyway. Built with the WiX Toolset 3. |
| macOS | `KitaStudio-…-macos.dmg` | Not signed: right-click the app and choose Open the first time. Untested. |
| Debian / Ubuntu | `KitaStudio-…-linux.deb` | `sudo apt install ./KitaStudio-…-linux.deb` |
| Fedora / openSUSE | `KitaStudio-…-linux.rpm` | `sudo dnf install ./KitaStudio-…-linux.rpm` (openSUSE: `sudo zypper install ./…`) |

The plain `.zip` or `.tar` runs on any system with Java 21: unpack it and run `bin/KitaStudio`.

### macOS start-up

On macOS the 3D window must own the program's first thread, so the installer starts Java with `-XstartOnFirstThread`. A Swing window opened before it cannot share that thread, so on macOS the launch window is skipped and the studio opens straight away with the saved settings. They can still be changed on the studio's Settings page.

### The rpm caveat

The `.rpm` is built on an Ubuntu runner after installing the `rpm` tools (jpackage needs `rpmbuild`, which Ubuntu lacks). Because rpm is not the usual package type there, jpackage does not list the system libraries the package needs. Every desktop Fedora or openSUSE already has them, so this is accepted.

## Licences and credits

- **Models and backdrop photos**: Poly Haven (polyhaven.com), CC0, so they can be shipped and used freely. The 1k-texture versions keep the studio light for laptops with built-in graphics. The marble bust stands in for the mannequin head from the spec. Studio paper backdrops are painted by the program; the photos are cropped from Poly Haven panoramas to a normal lens view.
- **Icons**: Lucide (lucide.dev), ISC licence.
- **Font**: Inter.
- **Libraries**: jMonkeyEngine 3.9, Lemur (studio interface), FlatLaf (launch and file windows).

The Help menu's Credits window lists these inside the program.
