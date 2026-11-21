# Scene files

Kita Studio saves scenes as `.kitas` files. This page describes the package, every field of `scene.json`, and where the program keeps its settings. Code: `io/SceneFile`, `io/SceneJson`, `io/SceneData`, `io/SceneAssets`, `io/SettingsStore`.

## The .kitas package

Like a Word `.docx`, a `.kitas` file is really a zip archive with a fixed layout:

| Entry | Contents |
|---|---|
| `mimetype` | The text `application/vnd.kitastudio.scene+zip`. It is the first entry and is stored uncompressed, so any program can tell what the file is by reading its first bytes. |
| `scene.json` | The scene: camera, framing, backdrop, 3D set, objects, lights and effects. |
| `thumbnail.png` | A small preview (320 pixels wide), shown next to recent scenes in the launch window. Optional. |
| `assets/models/N/...` | A copy of each imported model (and every file it uses) or cutout picture, once per file however many objects use it; N counts the files in the order their first object appears in the object list. |
| `assets/backdrops/0/...` | A copy of the imported backdrop picture that is showing. |
| `assets/set/...` | A copy of an imported 3D environment and the files it uses. |
| `assets/luts/N/...` | A copy of each LUT a layer uses, once per file however many layers use it. |

Because imported files travel inside the scene, a scene opens on another computer too. Inside `scene.json`, paths of packed files are relative paths inside the archive (for example `assets/models/0/chair.gltf`).

### Saving

- The studio notes the scene down straight away (`SceneSession.capture`), takes a thumbnail from the next frame with the light markers hidden, and writes the package on a separate thread (see [Architecture](architecture.md#threads)).
- The file is first written beside the target as `<name>.kitas.part` and then moved into place (atomically where the system allows), so a failed save never leaves a half-written scene.
- The `mimetype` entry is stored rather than compressed, which means its size and checksum must be written before its contents.
- The save stops with a message if the package would break the limits for opening (2 GB, 10,000 files), so it never writes a scene that cannot be opened again; the old file is left as it was.

### Opening

- The archive must contain the right `mimetype` text and a `scene.json`, otherwise the user is told it is not a Kita Studio scene.
- It is unpacked into a temporary folder (named `kitas-...`), and the paths of packed files become full paths inside that folder.
- Every entry name is checked so a damaged or tampered archive cannot write outside that folder (for example with `../../something`).
- A scene may come from anyone, so opening one is also limited in what it can make the studio do:
  - Paths in `scene.json` (`file`, `backdropFile`, `setFile`, a layer's `lut`) must name a file inside the package. An absolute path, `../..`, a network path or a link is dropped, so a shared scene cannot load the user's own pictures or models, nor have a later save copy them into a package the user passes on. A dropped LUT is reported when the scene opens.
  - It may unpack at most 2 GB in at most 10,000 files, counted as it unpacks (an archive can lie about its sizes). A refused or broken package is deleted from the temporary folder straight away.
  - Pictures, including the thumbnail the launch window shows for recent scenes, are refused above 64 million pixels before they are decoded, since a tiny file can claim to be huge.
  - A `scene.json` with values of the wrong kind (a word where a number belongs) is reported as unreadable instead of stopping the studio.
- Saving writes a fresh `.part` file beside the target (an old one is deleted first, never written through), then moves it into place.
- The temporary folders are deleted when the program ends; if one is left behind, the system clears its temp folder eventually.

### Which files a model needs

`SceneAssets` finds every file a 3D model needs so the package can carry a copy:

- A `.glb` keeps everything inside the one file.
- glTF lists its other files (`.bin` data, textures) as `uri` entries under `buffers` and `images`. They are web-style, so `%20` means a space; embedded `data:` uris need no file.
- OBJ names material files (`.mtl`) on `mtllib` lines, and a material file names its pictures on `map_...` lines (and a few others), relative to the material file's folder.

Paths are kept relative to the model's folder. Files outside that folder (paths starting with `..`) are left out, because they could not be put back in the same place relative to the model.

## scene.json

`scene.json` is plain JSON, readable in any text editor, which makes it easy to check and fix by hand.

- Writing is done by hand (string building), because the scene is small. Reading uses the JSON reader that ships with jMonkeyEngine.
- Numbers are written with four decimals.
- Missing text values are written as an empty string rather than `null`, which the engine's reader handles poorly.
- When reading, any missing or empty value falls back to a sensible default, so older or hand-edited files still open.

`SceneData` holds the same values as plain fields, with no engine objects, so it can be written and read without touching the 3D scene.

### Example (version 1)

```json
{
  "version": 1,
  "app": "Kita Studio",
  "saved": "2026-11-17T10:00:00Z",
  "camera": {
    "position": [0, 2, 9],
    "rotation": [0, 0, 0, 1],
    "focalLength": 50,
    "aperture": 8,
    "focusDistance": 9,
    "locked": false,
    "exposure": 0,
    "whiteBalance": 5500,
    "contrast": 0,
    "highlights": 0,
    "shadows": 0,
    "whites": 0,
    "blacks": 0,
    "aspect": "WIDE",
    "aspectWidth": 16,
    "aspectHeight": 9,
    "guide": "THIRDS",
    "guideTurn": 0
  },
  "stage": {
    "premadeBackdrop": "",
    "backdropFile": "assets/backdrops/0/beach.jpg",
    "floor": true,
    "setKind": "NONE",
    "setName": "",
    "setColour": [0.92, 0.92, 0.92],
    "setFile": "",
    "setPlacement": [0, 0, 0, 1]
  },
  "objects": [
    {"kind": "MODEL", "builtIn": "MARBLE_BUST", "file": "", "text": "", "colour": [1, 1, 1], "x": 0, "y": 0, "z": 0, "turn": 0, "size": 1.8, "locked": false}
  ],
  "lights": [
    {"equipment": "SOFTBOX", "shadows": true, "angle": -45, "height": 3.5, "distance": 4, "stops": 0, "kelvin": 5500, "size": 1, "surface": "", "locked": false}
  ],
  "layers": [
    {"effect": "", "colourFilter": "WARM", "visible": true, "colour": [1, 1, 1], "strength": 0.5, "settings": []}
  ],
  "views": [
    {"name": "Hero", "position": [0, 2, 9], "rotation": [0, 0.9939, 0, -0.1104], "focalLength": 85, "aspect": "PORTRAIT", "aspectWidth": 4, "aspectHeight": 5}
  ],
  "notes": {
    "title": "Morning portrait",
    "photographer": "Siti",
    "copyright": "",
    "description": "Window light from the left",
    "comments": [
      {"authorId": "local:3f2a9c1e-5b7d-4e21-9a0c-6d8e2f41b7a3", "author": "Pak Budi", "email": "budi@example.com", "written": "2026-11-19T14:05", "text": "Lower the key light a little"}
    ]
  }
}
```

### Top level

| Field | Meaning |
|---|---|
| `version` | Format version, currently 1. |
| `app` | Always `Kita Studio`. |
| `saved` | When the scene was saved (UTC time). |

### Camera

| Field | Meaning |
|---|---|
| `position` | x, y, z in metres. |
| `rotation` | A quaternion (x, y, z, w). |
| `focalLength` | Lens in millimetres. |
| `aperture`, `focusDistance` | The f-number and the focus distance in metres. Missing in scenes saved before they existed, which open at f/8 focused at 9 m (where a new scene's camera stands from the subject). |
| `locked` | Tripod lock. |
| `exposure` | Stops. |
| `whiteBalance` | Kelvin. |
| `contrast`, `highlights`, `shadows`, `whites`, `blacks` | The tone sliders, -100 to +100. Missing in scenes saved before they existed, which open with all of them at 0. |
| `aspect` | A crop preset's name (`FREE`, `SQUARE`, `PORTRAIT`, `CLASSIC`, `FOUR_THIRDS`, `STORY`, `WIDE`, `CINEMA`) or `CUSTOM`. |
| `aspectWidth`, `aspectHeight` | The crop's width and height. Only read back when `aspect` is `CUSTOM`; presets are found by name. |
| `guide`, `guideTurn` | The composition guide (`THIRDS`, `GOLDEN_RATIO`, `DIAGONALS`, `GOLDEN_TRIANGLES`, `CENTRE`, `GOLDEN_SPIRAL`, or `NONE`) and which corner it points to (0 to 3). Scenes saved before there were several guides have `"thirds": true` or `false` instead, read as `THIRDS` or `NONE`. |

A `CUSTOM` shape whose width and height break the limits (see [Photography units](photography-units.md#custom-shapes)), or an unknown preset name, opens as Free and is reported as a problem.

### Stage

| Field | Meaning |
|---|---|
| `premadeBackdrop` | Name of a premade backdrop, or empty. |
| `backdropFile` | Path of an imported backdrop picture, or empty. |
| `floor` | Whether the plain studio floor is wanted. |
| `setKind` | `NONE`, `SWEEP` (colour in `setColour`), `BUILT_IN` (name in `setName`, such as `TABLETOP`) or `FILE` (path in `setFile`). |
| `setPlacement` | x and z in metres from the centre, degrees turned, and scale (1 = the set's own size). |

### Objects

`kind` is `MODEL` (a built-in model's name in `builtIn`, such as `MARBLE_BUST`, or a model file in `file`), `TEXT` (words in `text`, letter colour in `colour`) or `CUTOUT` (a picture file in `file`). `x` and `z` are metres from the set's centre, `y` metres above the floor (0 to 5; missing in older scenes, which stand everything on the floor), `turn` is degrees, `size` is the largest side in metres. `locked` keeps the object from being clicked or moved in the 3D view (missing in older scenes: unlocked).

### Lights

Photography terms: `equipment` (`SOFTBOX`, `SPOTLIGHT`, `BARE_BULB`, `SUN`, `REFLECTOR`), `shadows`, `angle` around the subject in degrees, `height` and `distance` in metres, power in `stops`, colour in `kelvin`, and `size`. `surface` is a reflector's covering (`WHITE`, `SILVER`, `GOLD`) and empty for lights; scenes saved before reflectors have none, and a reflector without one is White. A reflector's `stops` and `kelvin` are saved but unused. `locked` works as for objects, and also stops the light keys moving it.

### Layers

The effect stack, bottom layer first. Each is an effect, a colour filter or a LUT: `effect` or `colourFilter` names it (the other is empty), or `lut` holds the packed `.cube` file's path (empty or missing otherwise; scenes from before LUTs have none). `colour` (red, green, blue) is only used for a `CUSTOM` colour filter. `strength` is 0 to 1. `settings` holds an effect's other sliders in the order and units they are shown in (for example `[100, 250]` for a lens flare's Ghosts and Streak); it is empty for colour filters and LUTs. Each effect's list of settings is only ever added to at the end, so a list from an older scene that is shorter (or missing) fills the rest with the starting values.

### Views

The saved views, in the order they were saved. Each has a `name` and the same camera fields as the camera block: `position`, `rotation`, `focalLength`, and the crop as `aspect`, `aspectWidth` and `aspectHeight` (same rules). A view with a broken crop opens as Free and is reported.

A view with its own lights also has a `lights` array, written like the top-level one; the top-level `lights` are then the shared lights that Main and every other view use. A view without the key uses the shared lights (older scenes have none). An empty array means the view has its own lights, and they are no lights at all.

### Notes

The Notes and Comments tabs: `title`, `photographer`, `copyright` and `description` (empty when not filled in), and `comments`, oldest first, each with `authorId` (which account wrote it, `local:` and a random ID per installation; empty or missing in comments saved before there were IDs), `author` and `email` (shown only, never used to decide anything; `email` is empty when the writer set none and missing in comments saved before it existed), `written` (local time as `2026-11-19T14:05`, kept as text, so another format is shown as it is) and `text`. A comment with no text is skipped. Missing in older scenes, which open with empty notes.

## Compatibility rules

- Saved names (crop presets, equipment, effects, filters, kinds) must never change, or old scenes stop opening correctly. New crop presets got new names; the old ones kept theirs.
- New fields are added, never renamed, and get a default when missing. `aspectWidth`, `aspectHeight`, the `views` list and the `notes` block were added this way, so the version stayed 1 and older files without them still open.

## Saved looks

`LookLibrary` keeps the user's looks in a `looks` folder in the per-user data folder: `%APPDATA%\Kita Studio` on Windows, `~/Library/Application Support/Kita Studio` on macOS, otherwise `$XDG_DATA_HOME/kita-studio` (usually `~/.local/share/kita-studio`).

- Each look is one `<name>.kitalook` file: plain JSON with `version`, `app`, `name`, a `tone` block (`contrast`, `highlights`, `shadows`, `whites`, `blacks`) and a `layers` list written exactly like a scene's (`SceneJson.writeLook`). The file name is the look's name in lower case with unusual characters replaced, so two names that differ only in case are the same look.
- LUTs are copied into `looks/luts/`, named by the start of their SHA-256 hash and their file name, so the look keeps working after the original file is moved, and a LUT shared by several looks is stored once. A copy no look uses any more is deleted when a look is saved or deleted.
- A look's `lut` paths are relative (`luts/…`) and must stay inside `looks/luts/`; anything else is treated as missing and reported when the look is used. An unreadable look file is skipped, so it cannot hide the others.

## Content packs

`PackLibrary` keeps installed packs in a `packs` folder in the same per-user data folder, one folder per pack, named after the pack like a look file. A pack holds files only: no code is ever loaded from one. `PackWriter` writes packs for the pack maker: each model or set goes into its own folder under `models/` or `sets/` with the files `SceneAssets` finds it needs, pictures into `backdrops/`, looks into `looks/` and their LUTs (each stored once) into `luts/`, with " 2", " 3"… added to clashing names. It writes beside the target first and refuses a pack without a name, with a missing file or with a look whose LUT is missing.

- A pack file (`.kitapack`, a zip; `.zip` works too) has `pack.json` at its root, or inside one folder at its root, as zipping a folder gives. It is unpacked into a `.adding-…` folder with the same checks as a scene (no entry outside the folder, 2 GB and file-count limits), read, and only then moved into place, replacing a pack with the same name. A broken pack leaves nothing behind.
- `pack.json`:

  ```json
  {
    "format": 1,
    "name": "Moody portraits",
    "author": "Siti",
    "description": "Dark sets and low-key light",
    "models": [{"name": "Chair", "file": "models/chair.glb"}],
    "backdrops": [{"name": "Brick wall", "file": "backdrops/brick.jpg"}],
    "sets": [{"name": "Loft", "file": "sets/loft.glb"}],
    "lightingSetups": [{"name": "Low key", "description": "One hard light from the side",
                        "lights": [{"equipment": "SPOTLIGHT", "angle": -90, "height": 2, "distance": 3, "stops": 0}]}],
    "looks": [{"file": "looks/teal.kitalook"}]
  }
  ```

- Only `name` matters for every pack; every list may be left out. Paths are relative to the pack and use `/`. A missing item `name` becomes the file name.
- Models and sets must be `.gltf`, `.glb` or `.obj` (textures beside them load too), backdrops `.jpg`, `.jpeg` or `.png`, looks `.kitalook` files as the studio saves them, with `lut` paths relative to the pack. Light objects are written like a scene's lights, with the same defaults.
- A file that is missing, of the wrong type or outside the pack (`../`, absolute paths) is left out and logged, so a pack can never point at the user's own files. A LUT outside the pack is treated as missing and reported when the look is used.
- `format` above 1 is refused as made for a newer Kita Studio. A pack folder that cannot be read is named on the Packs page and logged; the others still load.
- Scenes using a pack's model, backdrop, set or LUT save copies in the `.kitas` like any import, so they open without the pack.

## Settings and recent scenes

`SettingsStore` saves the settings between runs: window size, full screen, vertical sync and quality. The launch window and the studio's Settings page both use it, so they always agree. The studio also keeps its own choices there: orbiting, and autosave's switch and interval (`KitaAutosave`, `KitaAutosaveMinutes`).

- The engine's `AppSettings` stores them in Java Preferences, a small per-user store Java provides.
- Loading starts from the engine's defaults, applies the choices saved last time, then the studio's fixed settings: window icon, resizable window, and on Linux Wayland desktops the window runs through XWayland, where keyboard focus and mouse-look are more reliable.
- Window sizes start at 1280 x 720, the smallest that fits the docks and a usable 3D view.
- The list of recent scenes (up to six) is kept in a separate Preferences node, because the engine rewrites its settings node as a whole when it saves.

Autosave (`Workspace.autosave`) writes the same package as Save, to the open scene's file. Before writing, it compares `SceneJson.snapshot` of the scene with the one taken when the scene was opened or last saved, and skips unchanged scenes. Only one save runs at a time, because every save writes the same `.part` file beside the target first; a save that finishes after another scene was opened leaves that scene's file name alone.
