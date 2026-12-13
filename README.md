# Kita Studio

[![Release build](https://github.com/Trimedge/Kita-Studio/actions/workflows/release.yml/badge.svg)](https://github.com/Trimedge/Kita-Studio/actions/workflows/release.yml)
[![Latest release](https://img.shields.io/github/v/release/Trimedge/Kita-Studio?include_prereleases&sort=semver)](https://github.com/Trimedge/Kita-Studio/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/Trimedge/Kita-Studio/total)](https://github.com/Trimedge/Kita-Studio/releases)
![Platforms](https://img.shields.io/badge/platforms-Windows%20%7C%20macOS%20%7C%20Linux-informational)
![Java 21](https://img.shields.io/badge/Java-21-orange?logo=openjdk)
[![jMonkeyEngine 3.9](https://img.shields.io/badge/jMonkeyEngine-3.9-blue)](https://jmonkeyengine.org)
![Gradle](https://img.shields.io/badge/build-Gradle-02303A?logo=gradle)
[![Last commit](https://img.shields.io/github/last-commit/Trimedge/Kita-Studio)](https://github.com/Trimedge/Kita-Studio/commits/main)

A desktop virtual photo studio. Put 3D models in front of a backdrop, light them with real photography gear (softboxes, spotlights, sun), frame the shot with a virtual camera, and export a picture.

Lights are set the way photographers talk: power in stops, colour in Kelvin, lenses in millimetres.

## Website

The landing page is in [`site`](site): a short tour, the included backdrops and the download links. The `Website` workflow publishes it to <https://trimedge.github.io/Kita-Studio/> once Pages is enabled for the repository.

## Features

- Built-in models (marble bust, camera, vase, apple) and your own glTF / GLB / OBJ files
- 3D text with real depth, and picture cutouts (PNGs stand as cardboard-like cards with matching shadows)
- 3D sets: a seamless studio sweep in any colour, a room corner or a tabletop, or your own 3D environment
- Premade and imported backdrops, on a shadowed floor
- Softbox, spotlight and sun lights, plus a three-point lighting preset
- Focal length, exposure, white balance and crop shapes (1:1, 4:5, 3:2, 4:3, 9:16, 16:9, 2.39:1, or your own width : height)
- Saved views: bookmark the camera position, lens and crop, and jump back to them
- Effect layers, stacked like in a photo editor: 16 effects and colour filters (81A warm, 80A cool, red 25…, or any colour from a colour wheel)
- LUT layers that apply `.cube` colour grades from Photoshop, Resolve and other editors
- Saved looks: keep a stack of layers and tone sliders under a name and use it in any scene
- PNG or JPG export at view size, HD, 2K, 4K or a custom size, with the shot's settings stored in the file; copy to the clipboard, or export every saved view at once
- Scenes saved as `.kitas` files that bundle their models and pictures

## Running

Needs Java 21. On Linux, macOS or Windows:

```sh
./gradlew run      # start the studio
./gradlew build    # compile and test
```

## Releases

Pushing a version tag builds the program and publishes it as a GitHub release (`.github/workflows/release.yml`):

```sh
git tag v0.2.0
git push origin v0.2.0
```

Each release has installers that bring their own Java, so nothing else is needed:

| System | File | First start |
|---|---|---|
| Windows | `KitaStudio-…-windows.exe` | Not signed: Windows may say "unknown publisher"; choose More info → Run anyway |
| macOS | `KitaStudio-…-macos.dmg` | Not signed: right-click the app → Open the first time. Untested; starts without the launch window |
| Debian / Ubuntu | `KitaStudio-…-linux.deb` | `sudo apt install ./KitaStudio-…-linux.deb` |
| Fedora / openSUSE | `KitaStudio-…-linux.rpm` | `sudo dnf install ./KitaStudio-…-linux.rpm` (openSUSE: `sudo zypper install ./KitaStudio-…-linux.rpm`) |

There is also a `.zip` and a `.tar` of the plain program for any system with Java 21: unpack one and run `bin/KitaStudio`. Tags with a dash, such as `v0.2.0-beta`, become pre-releases.

## Controls

| Input | Action |
|---|---|
| Drag an object | Slide it across the floor |
| Drag a light | Sideways to walk it around the subject, up or down to raise or lower it (lights show as small glowing shapes) |
| Right-drag / arrow keys | Look around |
| W A S D, Q Z | Move the camera |
| J L I K U O | Move the selected light |
| Ctrl+Z / Ctrl+Shift+Z | Undo / redo |
| Ctrl+S, Ctrl+O, Ctrl+N, Ctrl+E | Save, open, new scene, export |
| Delete, Esc | Remove the selected item, select nothing |
| G, H, T, 1–9 | Thirds grid, light shapes, tripod lock, saved views |
| - / =, [ / ], F | Shorter or longer lens, wider or narrower aperture, focus on the selection |
| Tab | Hide or show both docks |
| F1 | All keyboard shortcuts |

## Built with

Java 21, [jMonkeyEngine](https://jmonkeyengine.org) 3.9, [Lemur](https://github.com/jMonkeyEngine-Contributions/Lemur) for the interface, [FlatLaf](https://www.formdev.com/flatlaf/) for the launch and file windows, [Lucide](https://lucide.dev) icons, the Inter font, and CC0 models and backdrops from [Poly Haven](https://polyhaven.com).

The plan and feature list are in [`docs/product-spec.md`](docs/product-spec.md).
