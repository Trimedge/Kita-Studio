# Kita Studio: Product Spec

Nov 17, 2026 · @Shava Jaya

## Summary

Kita Studio is a desktop program that lets people take photographs without a camera. The user imports 3D objects and background images, places lights, sets up a virtual camera, and exports a finished picture.

It differs from existing 3D software in two ways. It uses the language of photography (softboxes, f-stops, classic lighting setups) instead of 3D jargon. And it helps place a 3D object into a real photo so the lighting and perspective match.

The name comes from the Indonesian word "kita", meaning "us" or "our": a studio for everyone.

## Problem and audience

Tools like Blender and KeyShot can already produce photorealistic images, but they are built for 3D artists. A photographer or shop owner who opens one faces hundreds of controls named in terms they have never used. Matching a 3D object to a background photo takes manual trial and error.

The program serves three groups, in priority order:

| Audience | What they want | What stops them today |
| --- | --- | --- |
| Photographers and hobbyists | Plan or create shots using the lighting knowledge they already have | 3D tools ignore photography terms and habits |
| Photography students | See how moving a light changes a picture | Real studio time and equipment are expensive |
| Small online sellers | Clean product pictures without a studio | 3D software takes months to learn |

Version 1 is built for the first group. The other two are served by later releases on the same core.

## Goals and non-goals

Version 1 succeeds if a photographer with no 3D experience can produce a convincing image in under 10 minutes on first use.

Goals:

- Load a 3D model and a background image, light the scene, and export a picture
- Name every control in photography terms
- Show lighting changes instantly, with no waiting for a render
- Run on Windows, macOS and Linux from one codebase, including laptops with built-in graphics

Non-goals for version 1:

- 3D modeling or sculpting. Users bring finished models.
- Rigging: building or editing a model's skeleton, automatically or by hand, and painting skin weights. Models without a skeleton can be rigged for free elsewhere (for example Mixamo) and then imported.
- Animation or video. A still pose taken from a model's skeleton is fine; playback and video export are not.
- Matching the render quality of Blender or KeyShot. The program competes on ease, not realism.
- Fully automatic photo matching. Version 1.x uses a guided, semi-automatic method.
- Mobile or web versions

## Core workflow

Every session follows the same six steps, and the interface is laid out in this order.

1. **Set the stage.** Import a background image, or pick a built-in studio backdrop.
2. **Place the subject.** Import a 3D model, then move, rotate and scale it.
3. **Light it.** Add lights from a shelf of photography equipment, or apply a preset setup. Drag lights around and watch the result update live.
4. **Frame the shot.** Choose a focal length, aperture and camera position.
5. **Take the picture.** Export a high-resolution image.
6. **Save the scene.** Reopen it later to adjust or reshoot.

## Features

Version 1.0 covers the full core workflow. The four later releases each add one differentiating feature on top of it.

| Area | Feature | Release |
| --- | --- | --- |
| Scene | Import 3D models (glTF and GLB first, OBJ second) | 1.0 |
| Scene | Import a background image (JPG, PNG) | 1.0 |
| Scene | Built-in model library: a starter set of free-to-use models on a shelf, including a head for portrait lighting practice (a CC0 marble bust from Poly Haven stands in for a mannequin head), alongside the user's own imports | 1.0 |
| Scene | Built-in backdrops: white sweep, grey, black | 1.0 |
| Scene | Move, rotate and scale objects with on-screen handles | 1.0 |
| Scene | Floor that receives shadows | 1.0 |
| Lights | Equipment shelf: softbox, bare bulb, spotlight, sun | 1.0 |
| Lights | Controls in photography units: power in stops, color in Kelvin, size, height, distance | 1.0 |
| Lights | One-click setups: Rembrandt, butterfly, split, loop, three-point | 1.0 |
| Lights | Live preview with shadows while dragging | 1.0 |
| Performance | Quality setting (Low, Medium, High) for the live preview: shadow detail, smoothing and preview resolution. Exports always render at full quality, just more slowly on weaker machines. | 1.0 |
| Camera | Focal length in mm, aperture in f-stops with background blur | 1.0 |
| Camera | Exposure and white balance | 1.0 |
| Camera | Framing aids: rule-of-thirds grid, crop to a picture shape (Free, 1:1, 4:5, 3:2, 4:3, 9:16, 16:9, 2.39:1) or a custom width : height | 1.0 |
| Camera | Saved views: name the current camera position, lens and crop, and jump back to it later; stored in the scene | 1.0 |
| Output | Export PNG or JPG at up to 4K | 1.0 |
| Output | Save and reopen scenes | 1.0 |
| Editing | Undo and redo, and keyboard shortcuts (save, open, new, export, remove, grid, light shapes, tripod, saved views) | 1.0 |
| Photo match | Perspective: user marks two pairs of parallel lines in the photo; program sets camera angle and focal length | 1.1 |
| Photo match | Light direction: user drags a marker until the preview shadow matches shadows in the photo | 1.1 |
| Photo match | Object casts its shadow onto the photo | 1.1 |
| Photo match | Light color taken from the photo's overall tint | 1.1 |
| Photo match | 360° environment images that light the scene | 1.1 |
| Shoot planner | Top-down lighting diagram with distances, heights and angles | 1.2 (brought forward) |
| Shoot planner | Export the diagram and an equipment list as an image | 1.2 (brought forward) |
| Lessons | Guided lessons that change one light at a time and explain the result | 1.3 |
| Product presets | Ready-made scenes for sellers: white studio, tabletop, dark and moody | 1.4 |
| Posing | Pose a model that has a skeleton by choosing one of its ready-made poses (the moments in its built-in animations, held still); the chosen pose is saved in the scene. Controls say "Pose", not animation terms | Future |
| Posing | Built-in posable mannequin body with a few ready-made poses (standing, sitting, three-quarter turn), alongside the portrait head | Future |
| Posing | Own pose per camera tab: a tab can switch on its own pose for each model; otherwise it uses the shared pose. "Export every saved view" uses each tab's pose | Future |
| Posing | Own lighting per camera tab: a tab can switch on its own copy of the lights; otherwise it uses the shared lights | Future (brought forward) |
| Desktop | KDE Plasma global menu: the studio's menus (File, Edit, View, Help) shown in Plasma's global menu bar. Linux only; needs a D-Bus library and, under Wayland, either XWayland or native Wayland glue | Future |
| Sharing | Notes on a scene (title, photographer, copyright, description, also written into exported pictures) and comments signed with a local account: a name, an optional email and a random ID per installation, kept on the computer, with no sign-in | 1.0 (brought forward) |
| Sharing | Online accounts: sign in so comments are signed with an account others can check, on any computer. See Future: online accounts | Future |
| Extending | Content packs: a `.kitapack` file adds models, backdrops, 3D sets, lighting setups and looks to the library. Files only, no code. A pack maker window (launcher and studio) builds packs without writing JSON | 1.0 (brought forward) |
| Extending | Code plugins: Java plugins loaded from a plugins folder through a small public API (for example new light types, effects or library pages). Needs a stable, versioned API kept working across releases, and a clear warning that plugins run with the user's full rights (Java 21 has no sandbox). Only after content packs prove what users want that data cannot do | Future |

## Technical approach

The program is a Java desktop application built on jMonkeyEngine, which supplies model loading, materials, lights, shadows and camera effects. The project's own code is the photography layer on top.

| Part | Choice | Why |
| --- | --- | --- |
| Language | Java 21 | Already installed and known; the newest version jMonkeyEngine supports (Java 11 to 21). New parts can be written in Kotlin later, in the same project. |
| 3D engine | [jMonkeyEngine](https://jmonkeyengine.org/) 3.9.0-stable | Latest stable release (January 2026); free under the BSD-3 license. Version 3.10 is in beta, so stay on 3.9 until it is stable. |
| Build tool | Gradle | The engine's standard; handles libraries automatically |
| Interface | Hybrid: a Swing launcher window (quality, resolution, recent projects) before the studio opens; Lemur for everything inside the studio | The 3D view is never embedded in Swing, which avoids the shaky Swing bridge on macOS and its possible slowdown. The launcher is built (window size, full screen, vertical sync, quality, recent scenes and the picture shape for a new scene) and replaces the engine's built-in settings window. On macOS the studio opens straight away with the saved settings, because the 3D window must own the first thread there. |
| Model format | glTF and GLB | The engine's best-supported format, and what Blender exports |
| Scene files | JSON | Readable, easy to debug, simple to version |
| Installers | jpackage (ships with Java): .exe for Windows, .dmg for macOS, .deb for Debian and Ubuntu, .rpm for Fedora and openSUSE; built by a GitHub workflow when a version tag is pushed | Users install the program without installing Java |

The code is split into six parts so that each can be built and tested on its own:

- **scene**: the objects in a shot and their positions
- **lights**: photography equipment mapped onto engine lights
- **camera**: focal length, aperture and exposure mapped onto the engine camera
- **ui**: panels, the equipment shelf, on-screen handles
- **io**: import, export, save and load
- **match**: photo-matching math, added in 1.1

Four design decisions matter early:

- **Softboxes are approximated.** The engine's built-in lights are directional, point and spot. A softbox becomes a spotlight with softened shadow edges, or a small cluster of lights. It will look plausible, not physically exact.
- **The lights layer is a translator.** The user sets "softbox, 2 stops, 5500 K". The lights layer converts that to engine values. Keeping this translation in one place is what makes the photography language possible.
- **The interface only calls the other parts.** A slider calls something like `lights.setPower(softbox, 2.0)` and never touches the engine directly. That keeps the door open to another interface library or Kotlin later without rewriting the core.
- **No new objects in per-frame code.** Reuse vectors and other objects inside the update loop instead of creating them each frame. This is the most common cause of stutter in Java 3D programs.

## Release plan

Six releases, built strictly in order. Each one has a finish line, and the next does not start until it is met.

&#91;embedded content: release roadmap · 6 releases, each with its finish line\]

No dates are set. As a rough guide for a solo beginner, the prototype is a weekend or two, and 1.0 is likely a few months of part-time work. Releases 1.2 to 1.4 can be reordered freely, since each depends only on 1.0.

### Assignment scope, due Nov 30, 2026

The assignment covers the prototype plus a thin slice of 1.0, about two weeks of work. The goal is one working demo: load a model, light it with photography-style controls, and save a picture.

Week 1, 16 to 22 November: the prototype

- [ ] Set up a Gradle project with jMonkeyEngine 3.9
- [ ] Load one glTF model onto a floor that shows shadows
- [ ] Add one light and move it with the keyboard

Week 2, 23 to 29 November: the 1.0 slice

- [ ] Background image behind the model
- [ ] Three light types named as equipment: softbox, spotlight, sun
- [ ] A power slider in stops and a color slider in Kelvin
- [ ] One preset: three-point lighting
- [ ] Focal length control for the camera
- [ ] Export the view as a PNG

30 November: buffer day for bugs, the write-up and a demo run.

Cut from the assignment, kept for later: on-screen move handles (use the keyboard, sliders and dragging in the view instead), aperture blur, and everything from 1.1 on.

Brought forward into the assignment on request: saving scenes as `.kitas` packages (scene.json, a thumbnail and copies of imported files), dragging objects and lights in the 3D view, the Swing launcher, installers for every system, more crop shapes with a custom shape, saved views, own lights per camera tab, content packs, undo, redo and keyboard shortcuts, and the 1.2 shoot planner (the top-down lighting diagram and its export with an equipment list). Added beyond the feature list: 3D text props, picture cutouts, and 3D sets (studio sweeps from 1.0, built-in sets and imported environments), and scene notes and comments with a local account.

## Future: online accounts

Not planned for a release yet. This section records how local accounts were built so that online accounts can be added without breaking saved scenes.

**What exists now (local accounts).** Each installation makes a random ID once, written as `local:` followed by the ID, and keeps it in the settings with the name and email from the launcher's Settings page. Every comment stores that ID as `authorId`, plus the name and email as plain text. The program decides whether a comment is yours by comparing IDs only; names and emails are only shown. Anyone who edits the file can change any of these, so a local account tells comments apart but proves nothing.

**What online accounts add.** A server that says who someone is, so a comment can be checked on another computer and cannot be passed off as someone else's.

- The ID keeps its form, with a prefix for where it comes from: `kita:` for an account on a Kita Studio server, or the sign-in provider (for example a Google or GitHub login through OpenID Connect, written as the provider and its user ID). Local and online IDs live side by side in the same file, so older scenes keep working.
- Signing in on a computer can claim its local ID, so comments written before signing in still count as yours.

**The main choice: where comments live.**

| | Comments stay in the `.kitas` file | Comments live on a server |
| --- | --- | --- |
| Works offline and when the file is sent by email or USB | Yes | Read-only, or not at all |
| Proving who wrote a comment | Each account has a key pair; the public key is registered with the server, and each comment carries a signature the program checks | The server knows who posted |
| Stopping changes to other people's comments | Changes can be detected (the signature breaks) but not prevented | The server refuses them |
| What has to be run | An account and key directory | A full backend: storage, sync, backups, moderation |

The first fits how the program works today (offline, files passed around) and is the preferred direction. Comments would gain an optional `signature` field, and a comment shows as verified only when its signature checks out against the server's key for its `authorId`. The second turns comments into an online feature and starts down the road to shared editing, which is not a goal.

**Before starting.**

- Online accounts collect personal data (names, emails, sign-in records). That brings duties under privacy law, such as Indonesia's personal data protection law (UU PDP) and the GDPR for users in Europe: a privacy notice, a way to delete an account, and secure storage.
- Someone has to run and pay for the server. Using an existing sign-in provider (OpenID Connect) avoids storing passwords.
- Losing a key or moving to a new computer must not lose the account: keys need a recovery or re-registration path.
- The program must keep working fully offline and without an account, as it does now.

## Risks and open questions

The biggest risk is scope: five differentiating ideas on one beginner developer. The release order exists to manage that, and nothing after 1.0 should start until 1.0 feels good to use.

| Risk | Why it matters | Response |
| --- | --- | --- |
| Scope grows before the core is solid | The project stalls with many half-built features | Finish each release before starting the next; keep the non-goals list |
| Learning curve of 3D programming | Early progress is slow and discouraging | The prototype milestone is deliberately tiny; follow the engine's beginner tutorials first |
| Images look less realistic than Blender's | Users compare results directly | Compete on speed and ease; add 360° environment lighting in 1.1 to close part of the gap |
| Photo matching is harder than expected | It is the main differentiator | Ship the guided version first; treat full automation as research for after 1.4 |
| Imported models look wrong | Models from the internet vary in scale, orientation and materials | Support glTF first; add auto-scale and a "reset orientation" button |
| Swing and the engine clash at runtime | A Swing window opened while the studio runs (such as a file picker) works on a different thread from the engine | Hand every scene change from Swing to the engine with app.enqueue(...); keep Swing to the launcher where possible |

Open questions:

- [ ] What is the product's real name? Decided: Kita Studio. Check trademarks and domains only if it goes public.
- [ ] Is this a learning project, a free tool, or something to sell? Answered: a learning project for a campus assignment first, with genuine interest in virtual photography beyond it. 1.0 needs to work well for the assignment, not be polished for sale. Due at the end of November 2026; the scope is under Release plan.
- [ ] Where do users get 3D models? Decided: the program ships with a built-in set of models, and users can import their own.
- [ ] Should 1.0 include a mannequin model for portrait lighting practice? Decided: yes, as part of the built-in model library. A CC0 marble bust stands in for the mannequin head.
- [ ] Which computer is the minimum target? Decided: keep the app light, with a quality setting so it runs on everything from laptops with built-in graphics to gaming PCs.
