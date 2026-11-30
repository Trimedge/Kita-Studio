# AGENTS.md

Instructions for AI coding agents (Claude Code, Codex, Copilot and similar) working in this repository.

## Project

Kita Studio is a desktop virtual photography program. Users import 3D models and background images, place lights using photography terms (softboxes, stops, Kelvin), frame a shot with a virtual camera, and export a picture.

The developer is a student with basic Java and basic 3D experience. This started as a campus assignment due 30 November 2026 and will continue afterwards.

## Product spec

The full product spec is in [`docs/product-spec.md`](docs/product-spec.md). Read it before planning or reviewing any feature. It covers the audience, goals and non-goals, the core workflow, every feature with its release, the technical choices, the release plan with the assignment scope, and decisions already made.

- If a request conflicts with the spec, point out the conflict and ask before going ahead.
- Features belong to a release (0.1, 1.0, 1.1 and so on). Do not build anything from a later release than the one in progress.
- `docs/product-spec.md` is a snapshot. The live spec is a Claude Doc at https://claude.ai/artifact/PHtUhJAMqKZBDw89MFhW13, which agents usually cannot open. If the snapshot looks out of date, say so instead of guessing.
- This file (AGENTS.md) repeats the parts of the spec that affect code. If the two disagree, the spec wins.

## Stack

| Part | Choice |
| --- | --- |
| Language | Java 21. Kotlin may be added later, file by file; not before the assignment is handed in. |
| 3D engine | jMonkeyEngine 3.9.0-stable (do not upgrade to 3.10 while it is in beta) |
| Build | Gradle (use the wrapper: `./gradlew`) |
| Studio interface | Lemur, drawn inside the 3D window |
| Launcher | Swing, before the engine starts (`ui/LaunchWindow`): window size, full screen, vertical sync, quality, recent scenes. The engine's built-in settings window is no longer used. |
| Models | glTF / GLB first, OBJ second |
| Scene files | JSON |
| Installers | jpackage |
| Dev machine | Linux. Must also run on modest laptops with built-in graphics. |

## Commands

- Run: `./gradlew run`
- Build: `./gradlew build`
- Test: `./gradlew test`

## Code structure

Code is split into six parts. Keep them separate.

- `scene`: objects in a shot and their positions
- `lights`: photography equipment mapped onto engine lights
- `camera`: focal length, aperture and exposure mapped onto the engine camera
- `ui`: Lemur panels, the equipment shelf, on-screen controls
- `io`: import, export, save and load
- `match`: photo matching (version 1.1, not part of the assignment)

## Rules

1. **The interface only calls the other parts.** Code in `ui` calls methods like `lights.setPower(softbox, 2.0)`. It never touches engine objects (lights, nodes, materials) directly.
2. **Photography units live in `lights` and `camera`.** Users set stops, Kelvin, millimetres and f-stops. Conversion to engine values happens in one place only.
3. **No new objects in per-frame code.** Inside `update` loops and controls, reuse `Vector3f`, `Quaternion` and similar objects instead of creating them each frame.
4. **Swing never changes the scene directly.** Anything from a Swing window that affects the scene goes through `app.enqueue(...)`, because Swing and the engine run on different threads.
5. **Respect the quality setting.** Shadow detail, anti-aliasing and preview resolution follow the Low / Medium / High setting. Exports always render at full quality.
6. **Keep it light.** Prefer simple solutions that run on integrated graphics over impressive ones that do not.

## Assignment scope (due 30 November 2026)

In scope: load a glTF model onto a shadowed floor, a background image, softbox / spotlight / sun lights with power (stops) and color (Kelvin) controls, a three-point lighting preset, focal length control, PNG export, a small built-in model set including a head for portrait practice (the marble bust stands in for the spec's mannequin head).

Out of scope until after the deadline: everything from version 1.1 onward (photo matching, lessons, product presets), online accounts (planned under "Future: online accounts" in the spec; no sign-in, server or network code), and code plugins (spec Future; no loading of Java or any other code from outside the program). Do not start these unless asked. Brought forward on request: saving scenes, as `.kitas` files (`io/SceneFile`), zip packages holding `scene.json`, a thumbnail and copies of imported assets; dragging objects and lights in the 3D view (`ui/ViewDragging`, light markers in `lights/LightMarker`), including lifting objects off the floor (Shift + drag, and a Height slider); on-screen move handles: Blender-style axis arrows on the selected object or light (`ui/MoveGizmo`, spec 1.0; lights move through `Lights.placeAt`); on-screen turn and size handles: a ring turns the selected object around the vertical and a square knob scales it (`ui/TurnSizeHandles`, spec 1.0); installers built by the release workflow (`.github/workflows/release.yml`) for .exe, .dmg, .deb and .rpm; more crop shapes and a custom shape (`camera/AspectRatio`); saved views (`camera/SavedViews`, Camera tab); own lights per saved view (spec Future: a tab switched to Own keeps its own copy of the lights as `lights/LightSettings` in `SavedView`, swapped in by `Workspace` when its tab opens and for "Export every saved view"; posing and rigging stay out); content packs, files only and never code: `.kitapack` zips with a `pack.json` adding models, backdrops, 3D sets, lighting setups and looks (`io/PackLibrary`, `io/PackData`, Packs page of the library dock), made by hand or in the Swing pack maker opened from the launcher and the Packs page (`ui/PackMaker`, written by `io/PackWriter`); undo and redo (`ui/UndoHistory`, snapshots restored by `SceneSession.restore`) and keyboard shortcuts (`ui/Shortcuts`); aperture and depth of field (spec 1.0: f-stops, focus distance and background blur, set through `camera/StudioCamera` and drawn by `camera/LensBlurFilter`); the shoot planner (spec 1.2): a Plan panel over the 3D view showing the studio from above with each light's distance, height and angle, where lights and objects can be dragged, exported as a PNG with an equipment list (`ui/StudioPlan`, `ui/PlanDrawing`); and, not in the spec, 3D text props (`scene/TextShape`), picture cutouts (`scene/CutoutShape`) and 3D sets: studio sweeps (spec 1.0), built-in sets and imported environments, which can be moved, turned and scaled (`scene/StageSet`); export options (`ui/ExportDialog`: JPG quality, 2K and custom sizes, shot details in the file, copy to clipboard, export every saved view); Notes and Comments tabs in the right dock's rail: the scene's title, photographer, copyright and description (also written into exported pictures), and a list of signed, dated comments, both saved in the scene file (`scene/SceneNotes`, `ui/NotesPage`, `ui/CommentsPage`, `io/PictureDetails`), with a local account (Account card in the launcher's Settings; `Workspace.accountId()` is `local:` plus a random ID per installation and decides which comments are yours; names and emails are display only); Lightroom-style tone sliders, Contrast, Highlights, Shadows, Whites and Blacks only, with no curve editor (`camera/ToneControl`, applied in the colour grade of `MatDefs/Effects/Effect.frag`); composition guides besides the spec's thirds grid: golden ratio, diagonals, golden triangles, centre cross and golden spiral (`camera/CompositionGuide`, Guides menu in the top bar); reflectors (White, Silver, Gold) that bounce the lights reaching them as shadowless fill (`lights/ReflectorSurface`, `Equipment.REFLECTOR`, bounce in `Lights`), also used by the Butterfly setup; autosave of the open scene to its own file, switched in the top bar, interval on the Settings page (`Workspace.autosave`); docks the user can drag wider by their inner edge (`ui/DockGrip`); a lens flare effect layer driven by the studio lights that shine into the lens (`camera/LensFlareFilter`, `Lights.flareSources`, `MatDefs/Effects/LensFlare.frag`); an orbit setting, where right-drag circles the selected object and the wheel moves closer (`StudioCamera.orbit` and `dolly`, Settings page); saved looks, the effect layers and tone sliders kept under a name per user (`io/LookLibrary`, Looks card on the Effects tab); LUT layers that apply `.cube` colour grades from other programs (`io/CubeFile`, `camera/LookUpTable`, mode 11 of `Effect.frag`); a loading window between the launcher and the studio (`ui/LoadingWindow`); a first-run Getting started checklist that ticks itself off from undo snapshots (`ui/GettingStarted`, also in the Help menu); and tray mode, a setting that hides the closed or minimised window in the system tray, where an icon takes a quick photo into Pictures/KitaStudio and the clipboard (`ui/TrayMode`, `ui/WindowControl`, `Workspace.quickPhoto`, `io/QuickPhotos`; Ctrl+P does the same while the window is focused; no global hotkey; the Linux tray uses the D-Bus library dbus-java, `ui/StatusNotifierTray`). No custom shader effects, node editor, guided tour or separate first-run wizard.

## Style

- Standard Java naming; one public class per file.
- Short methods with clear names over clever code.
- Comment why, not what, and keep comments short: a one-line class summary and brief notes on non-obvious reasons, warnings and thread rules. Longer explanations (how parts fit together, file formats, photography background) belong in the wiki at [`docs/wiki`](docs/wiki/README.md); update it when behaviour changes.
- Log with a `java.util.logging.Logger` named after the class, never `System.err` (`io/AppLog` sets up the file, debug mode and the Logs window). A failure the user should know about goes to `Workspace.showError`, which logs it and shows a window; see "Logging and errors" in the wiki's architecture page.
- Do not add libraries without asking first.