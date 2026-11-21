# Architecture

How the code fits together. Read [AGENTS.md](../../AGENTS.md) for the short rules and the [product spec](../product-spec.md) for what to build.

## The six parts

Code lives in `src/main/java/com/kitastudio`, split into six parts. Keep them separate.

| Part | Holds |
|---|---|
| `scene` | Objects in a shot and their positions: props, backdrop, floor, 3D sets |
| `lights` | Photography equipment mapped onto engine lights |
| `camera` | Focal length, exposure, crop and picture processing mapped onto the engine camera |
| `ui` | The Swing launcher and the Lemur studio interface |
| `io` | Import, export, save and load |
| `match` | Photo matching (version 1.1, not started) |

## Rules

1. **The interface only calls the other parts.** `ui` calls methods like `lights.setPower(softbox, 2.0)` and never touches engine lights, nodes or materials.
2. **Photography units live in `lights` and `camera`.** Conversion to engine values happens in one place only (see [Photography units](photography-units.md)).
3. **No new objects in per-frame code.** Reuse `Vector3f`, `Quaternion` and similar inside `update` loops and controls.
4. **Swing never changes the scene directly.** Go through `app.enqueue(...)`.
5. **Respect the quality setting.** Exports always render at full quality.
6. **Keep it light.** It must run on integrated graphics.

A common pattern follows rule 1: a plain object that other parts only read (`StudioLight`, `Prop`, `EffectLayer`) and a manager that makes all changes and keeps the engine object in step (`Lights`, `Props`, `PostProcessing`).

## Start-up

`Main` first shows the Swing launch window, which returns the chosen settings and either a saved scene or the picture shape for a new scene. Then it builds the stage (floor, backdrop, 3D set, props, with the marble bust added first as the model for portrait practice), the picture processing, the photo exporter, the camera and the lights, and hands them all to `Workspace`, which runs the studio from then on. On macOS the launch window is skipped (see [Building and releasing](building-and-releasing.md#macos-start-up)).

Starting the engine and building the studio takes a few seconds (about 4 on the dev machine), and the engine's window shows nothing until its first frame. So once the launcher closes, `Main` shows `LoadingWindow`, a small always-on-top Swing window with the logo, what is happening ("Opening my-scene.kitas…", "Building the studio…") and a moving bar. Swing runs on its own thread, so the bar keeps moving while the engine thread is busy. The engine thread closes it from `simpleUpdate` on the second frame, the first moment the studio is really on screen. `destroy` and `handleError` close it too, so a failed start never leaves it up or hides the error message. It is not shown on macOS, where no Swing window may appear before the 3D window.

## Threads

The engine runs on its own thread; Swing runs on another.

- The launch window runs before the engine starts. `LaunchWindow.choose()` is called from the main thread, waits until the user opens the studio or quits, and returns the choice (or null). `Main.main` loops: when the studio window closes, `Main.destroy` (on the engine thread) opens a latch, even if shutting down throws, `main` waits for that engine thread to finish shutting its window system down, then shows the launch window again. Each studio is a new `Main` with its own asset manager and Lemur set-up; the icon and swatch textures cached in static maps are re-uploaded by the new renderer, because the engine resets every texture it deletes when a window closes.
- The window's close button reaches `Main.requestClose`, which the engine calls every frame while GLFW's close flag is set. `Main` clears the flag and hands over to `Workspace.requestClose`: it calls `stop()` at once when the scene matches the last saved, opened or started snapshot, and otherwise opens the "Save before closing?" window. Its Save passes `stop()` to the save as a follow-up, which runs once the file is written; a failed or cancelled save leaves the studio open.
- File dialogs (`FileDialogs`) run on the Swing thread and hand the chosen file back with `app.enqueue`, so every callback (`openImage`, `openModel`, `openScene`, `savePhoto`, `saveScene`) runs on the engine thread.
- The bug report's browser and clipboard calls belong to the operating system and can be slow, so they run on their own thread; the result is shown back on the engine thread.
- **Saving a scene** runs in three steps: capture the scene straight away, take a thumbnail from the next frame (light markers hidden), then write the `.kitas` package on a separate thread. The result comes back with `enqueue`.
- **Exporting**: pixels are read on the engine thread once per export; turning them into a picture and writing the file (or putting it on the clipboard) happens on a separate, non-daemon thread, so the studio stays responsive and closing it mid-export still lets the file finish. `PhotoExporter` holds one request at a time, so `Workspace` sets `takingPicture` while an export runs and refuses scene saves (their thumbnail would replace the request), undo, redo and saved-view jumps until the studio is back to normal; undo snapshots wait too. Exporting all saved views is a chain: each view's picture is asked for only after the previous frame was captured and the studio restored. If any view has its own lights, each view's lights (or the shared ones) are swapped in before its picture, and the lights the open tab showed are put back at the end.

## Logging and errors

- **Logging** is java.util.logging, which the engine already uses, so no library is added. `AppLog.start` runs first thing in `main`: one format for every line (time, level, thread, logger, message, then any stack trace), a rotating file in the per-user data folder (`logs/kita-studio-%g.log`, three files of up to 2 MB, a new file each run), and a handler keeping the last 1,000 lines for the Logs window. Each class that logs has its own `Logger` named after it; use it instead of `System.err`. Debug mode sets the `com.kitastudio` logger to FINE, so Kita Studio's own details (every status message) are logged while the engine stays at INFO. `AppLog.setDebug` changes it while running (the launcher's switch).
- **Errors the user caused or can fix** (a file that will not open or save) are caught where they happen and passed to `Workspace.showError(headline, message, error)`, which logs a warning and opens `ProblemDialogs.showError` (a Lemur window on the engine thread). Autosave failures are logged and only put in the status bar.
- **Errors nobody caught** reach `AppLog`'s listener, which `Workspace` sets while the studio runs and `ErrorWindow.showUnexpected` (Swing) otherwise: from any thread through the default uncaught-exception handler, and from tasks given to `app.enqueue`, which the engine catches and logs itself (`AppLog` watches the engine's `com.jme3.app.AppTask` logger for those; it keeps a strong reference to it, because the logging system holds loggers only weakly and would otherwise drop the handler). The studio's listener re-enqueues to the engine thread and only logs a failure while showing the window, so one error cannot set off a loop of them.
- **Errors that stop the engine** (in the frame loop or start-up) reach `Main.handleError`, which logs them, shows `ErrorWindow` ("Kita Studio has to close", a modal Swing window, waited for on the engine thread) and stops the studio; the launcher then comes back as after a normal close.

## Popups

Menus and windows are Lemur popups, shown above everything else. Windows (modal popups) also dim the studio and ignore clicks behind them until closed; clicking outside a menu closes it. `Widgets.showDialog` builds a window with a title, a close button and the caller's content; the Help windows and the custom crop window use it.

**Scrolling dock pages.** Lemur cannot clip, so a page taller than the dock would spill out. Each dock has a `ScrollingPage` (the library's under its header, the inspector's under its tabs) that draws the page in a view of its own, cut to that space, and scrolls it by moving the page inside that view; it notices every frame whether the page is taller than the space and shows the scroll handle only then. Its camera is set so that world units are screen pixels, as in the interface, so the page's own code (row positions, the colour wheel's placement, slider drags) works unchanged. The page holder has a background in the dock's grey, so the gaps between cards catch the wheel, and it consumes clicks so they never reach the 3D view. Views draw in the order they are made, and Lemur tries the most recently added pick root first, which sets this order:

1. The 3D view and its picture processing.
2. The interface (`guiNode`): bars and docks.
3. `ScrollingPage`: the page, drawn over its dock's background. It renders like the interface: a parallel camera, drawn back to front by depth (`GuiComparator`).
4. `PopupLayer`: Lemur's `PopupState` puts every menu and window in this node (`setGuiNode`), so they stay above the page and a window's dimming covers it too.

`PopupLayer` must therefore be created after every `ScrollingPage`. Every extra view needs a camera of its own, even one the same size as the interface's: Lemur keeps one pick ray per camera, built from the depth of the first root it checks, so a shared camera would hand the interface a ray made for another layer and every click would miss. Nodes in these extra views are updated by `Workspace` (logic in `update`, positions in `render`), since the engine only updates its own root and interface nodes. Sliders no longer react to the mouse wheel, because a slider passing under the pointer would catch the scroll.

**Popup key guard.** While a popup is open, typing must not move the camera or a light. Text boxes see each key first, because Lemur listens before the studio; leftover key presses are stopped by a small raw input listener. Key releases still pass, so a key held when the window opened is not left stuck.

## Input order

The engine hands every mouse event first to raw listeners, in the order they were added, then to the camera's controls; a consumed event goes no further.

1. Lemur adds its listener first (in `GuiGlobals.initialize`), so a click on a panel is consumed there. Every panel's mouse listener consumes releases as well as presses.
2. `ViewDragging` therefore only sees presses in the 3D view. A left press on an object or light starts dragging it; a right press starts looking around (pointer hidden, ignored on a locked tripod). Both consume the press.
3. The fly camera (W A S D) and `CameraKeys` (arrow keys) get the rest.

**Drags and the interface.** The release of a drag can happen anywhere: over a dock, or, while looking around, wherever the hidden pointer has drifted (the engine keeps moving it, even off the window). If Lemur saw that release over a panel it would consume it, and the drag would never end: the pointer stays hidden, or the object keeps following the mouse. So while a drag or look runs, `ViewDragging` switches Lemur's mouse handling off (`GuiGlobals.setCursorEventsEnabled(false, true)`) and back on at the release. Lemur hides the pointer when switched off, so `ViewDragging` puts its visibility back. Opening a Lemur popup switches Lemur back on, so keyboard shortcuts wait until the drag ends (`Workspace.isDraggingInView`). If a press arrives while a drag still runs, its release was lost; the press only ends the drag.

Looking around is `ViewDragging`'s, not the fly camera's: `CameraKeys` deletes the fly camera's drag-to-look mapping, which ignored releases while the tripod was locked and so could leave the view turning with no button held. `CameraKeys` also takes the arrow keys from the fly camera (whose arrow look only works while a button is held, because the pointer stays free for the interface) and removes wheel zoom, which would change the field of view behind the focal length slider's back. The fly camera registers its inputs when its own app state starts, after `simpleInitApp`, so `CameraKeys` must be an app state attached after it, or the fly camera would put its mappings back.

**Lifting and orbiting.** `ViewDragging` tracks Shift itself (it sees key events before the shortcuts). While dragging an object it either slides it on the level plane at the object's own height, or, with Shift held, lifts it on an upright plane through the object that faces the camera, so the object follows the pointer up and down. Each time Shift changes mid-drag the offset to the pointer is taken again, so the object never jumps. With **Orbit selected** on (`Workspace.isOrbitOn`, stored with the window settings as `KitaOrbitSelected`) and an object selected, a right-drag calls `StudioCamera.orbit` around the object's middle instead of `turn`, and the wheel over the 3D view (`Workspace.isOverView`, no popup open) calls `dolly`. The wheel's raw events reach `ViewDragging` wherever the pointer is, because Lemur only handles the wheel later, which is why the pointer is checked against the view. `orbit` works in heading, elevation and distance around the target: the distance never changes, the elevation stops at about 85° and never takes the camera below 5 cm above the floor. `dolly` keeps 90 % of the distance per wheel click and moves the focus by the same amount.

## Keyboard shortcuts

`Shortcuts` is a raw input listener added after the popup key guard. The engine reports single keys, so it tracks Ctrl (or Cmd) and Shift itself. It skips key presses already consumed (a popup is open) and presses while a text box has focus, and it consumes the presses it handles, so Ctrl+S does not also step the camera back. Escape no longer closes the program: the engine's exit mapping is removed and Escape selects nothing instead. The full list is in the [user guide](user-guide.md#keyboard-shortcuts).

## Undo and redo

Undo works on snapshots, not on a list of commands, so every change is covered without each control knowing about undo.

- A snapshot is the scene as `scene.json` text (`SceneSession.capture`, then `SceneJson.snapshot`), without the save time and with the camera's position and direction left out: looking around is not an edit. Lens, exposure, white balance, tone, crop, composition guide, tripod lock, effects and saved views (with their own lights) are included. When the open tab shows its own lights, the snapshot's top-level lights are the shared ones kept aside and the lights shown go into that view; `SceneSession.restore` shows the open tab's own lights again, found by name.
- `Shortcuts` calls `Workspace.noteActivity()` on every mouse release and key release; Swing results arriving through `enqueue` call it through `status` or `sceneChanged`. 0.4 seconds after the last activity, the workspace takes a snapshot, and `UndoHistory` keeps it as a step if it differs from the last one. A slider drag or a typed word therefore becomes one step. Undo first records anything still waiting, so a change made just before Ctrl+Z is not lost.
- `UndoHistory` holds up to 100 steps. A new step clears redo; opening a scene or starting a new one clears both.
- `SceneSession.restore` puts a snapshot back. Unlike opening a scene, it keeps the camera where it is and only rebuilds what differs: if the same objects and lights are there in the same order, it just moves and adjusts them, so undoing a slider does not load every model again. Added, removed or reordered items rebuild that list; the 3D set is rebuilt only when it changed; imported backdrops stay in the library. The selection is kept by its position in the list.
- Showing or hiding the light shapes is a view setting and is not part of undo.
- The Getting started checklist (`GettingStarted`) rides on the same snapshots: each recorded step is compared with the scene as it was opened (objects, lights, lens and crop), so it sees every way of changing the scene without checks each frame or hooks in each control. Only exports tick from a direct call. Its "closed for good" flag is `KitaGettingStartedDone` in `SettingsStore`.

## Picture pipeline

`PostProcessing` is everything done after the 3D scene is drawn, like the processing inside a camera. The engine applies it as a list of filters, rebuilt whenever something changes:

1. Shadows first (they belong to the scene).
2. Lens blur (depth of field): the lens blurs the light before the sensor records it, so before any effect or grading. `StudioCamera` passes its focal length, aperture and focus distance on through `PostProcessing.setLens`.
3. The visible effect layers, from the bottom of the stack to the top.
4. Exposure, white balance and the tone sliders (one grade filter), slotted in before the first colour look or finishing effect.
5. Edge smoothing (FXAA), slotted in before the first layer that makes its own pixel pattern. Finishing effects must come after it, or it would blur their pattern away.

Effects with a shader mode number are drawn by Kita Studio's own shader (`MatDefs/Effects/Effect.frag`, via `ShaderEffectFilter`); the others use jMonkeyEngine's ready-made filters. Every layer has its own engine filter, so an effect can be stacked twice. Colour filters (mode 10) and LUTs (mode 11) also use the shader; a LUT layer's filter is given the table's 3D texture (`LookUpTable`) when it is made.

**Shadows.** In jMonkeyEngine shadows are a post-processing step, because they must be added before effects like bloom. `lights` creates the shadows, `camera` owns the processing; the small `ShadowHost` interface (implemented by `PostProcessing`) connects them.

**Changing the view (`changeView`).** When the 3D view moves, resizes or points at another picture (for an export), the caller passes code that sets the new view rectangle and target. The engine's post-processor reads these only when it first starts and puts the old rectangle back when reshaped. So the processor is removed, the change applied, and a fresh processor with the same filters put in its place and started. Processors after it (such as the exporter) are put back after it so they still see the finished picture. Starting a processor resets the lens's picture shape, so the focal length is set again afterwards.

**Exporting.** `PhotoExporter` copies the pixels after the scene, shadows and effects are drawn but before the interface, so panels never appear. It must be added after the post-processing. `attachTo` must run before the first frame: once effects run, the view draws into the effects' buffer and only their last step draws to the real target, so the real target is remembered at attach time. Exports larger than the window draw into an off-screen sRGB picture of the export size; for that frame `StudioCamera.beginExportFrame` narrows the viewing angle to match the crop's height share, and `endExportFrame` puts it back. During that frame the 3D camera has a different size, so the window size is always read from the interface's camera. JPG exports use plain RGB. The same mechanism captures scene thumbnails.

## Styling

- **StudioStyle**: modelled on clean dashboards such as krepling.com: white bars, light grey docks, white rounded cards, black Inter text, grey switches with the pick in white or purple, a black pill for the main action, purple for selection. Lemur looks styles up by element name, so `StudioStyle.apply` must run before the interface is built. Names match from the end: "primary.button" gets everything "button" has, then its own changes. Colours are written in hex (sRGB) and converted to linear, otherwise black text would come out grey.
- **LaunchStyle** and **SwingLook**: the Swing windows use FlatLaf with the same colours and font, so the program looks the same before and after the studio opens.
- **FontFactory**: the engine only draws bitmap fonts (one atlas picture plus a table of letter positions). At start-up the Inter letters are drawn in white into an atlas per text size, so text is sharp and can be tinted. The atlas holds ASCII, Latin-1 (accented letters, ©, °, ×) and a few symbols; other letters typed by users are kept but not drawn.
- **Icon / Icons**: Lucide icons are letters in the Lucide font, codes in `Icons/lucide-codepoints.properties`. Each is drawn once, white and larger than screen size, then tinted.
- **RoundedShapes**: Lemur only draws square backgrounds. A small white rounded rectangle is cut by Lemur's "three by three" background into nine pieces: corners keep their size, edges and middle stretch, so one picture fits any size and tints to any colour.

## Class notes

### camera

- **AspectRatio**: crop shape presets plus custom shapes, with the limits and `fit`. Preset ids are saved in scenes and must not change.
- **CompositionGuide**: the composition guides as straight pieces in a unit square; see [Photography units](photography-units.md#composition-guides). Ids are saved in scenes and must not change.
- **LookUpTable**: a LUT's colours as a half-float 3D texture, with its input range. One table can back several layers. `Workspace.loadLut` keeps the six most recently used tables, so undo and looks do not read a file again; older ones are dropped, and once no layer holds a table the engine frees its texture. See [Photography units](photography-units.md#luts).
- **ColourFilter**, **Effect**, **EffectLayer**: see [Photography units](photography-units.md#colour-filters).
- **PostProcessing**: the picture pipeline above.
- **LensBlurFilter**: depth of field; see [Photography units](photography-units.md#aperture-and-depth-of-field). It reads the camera's projection every frame, so an export frame (with its narrowed viewing angle and larger picture) blurs by the same share of the picture as the preview.
- **Quality**: Low / Medium / High preview settings: shadow detail, edge smoothing and depth-of-field samples.
- **ToneControl**: the five tone sliders; `PostProcessing.setTone` passes them to the grade filter. See [Photography units](photography-units.md#tone-contrast-highlights-shadows-whites-blacks).
- **StudioCamera**: the 3D view only uses the part of the window the docks leave free; each edge is a share from 0 to 1, and `setViewArea` must be called again after a resize. `rayThrough` gives the line from the camera through a screen point (pixels from the bottom left) for picking. The camera turns like a head: positive pan looks left, positive tilt up (radians); turning and moving do nothing while locked. It also holds the aperture and focus distance and hands the lens to the picture processing whenever any of them changes.

### lights

- **Equipment**: kinds of light with display name, brightness at 0 stops and the meaning of the size control. `REFLECTOR` is not a light: it bounces the others.
- **LightingSetup**: classic portrait setups as lists of light placements.
- **Lights**: the manager; translates photography terms into engine lights and shadows, and rebuilds every shadow when quality changes. Works out every reflector's bounce again whenever any light changes (see [Photography units](photography-units.md#reflectors)).
- **LightMarker**: the glowing shape for each light; no shadow, hidden in exports.
- **PhotoUnits**: stops and Kelvin conversions.
- **ReflectorSurface**: White, Silver, Gold: how strongly a reflector bounces, its tint and its marker colour.
- **ShadowHost**: see Shadows above.
- **StudioLight**: one light, placed by angle, height and distance.

### scene

- **Backdrop**: drawn in the "sky" layer behind every object, so effects apply; cover-cropped and re-cropped when the view changes shape.
- **BuiltInModel**, **PremadeBackdrop**, **BuiltInSet**: starter content (credits in [Building and releasing](building-and-releasing.md#licences-and-credits)).
- **Floor**: catches shadows. A 3D set covers it while up without changing whether the user wants it; it returns when the set comes down.
- **Prop / Props**: models arrive in any unit, so each shape is first scaled to exactly 1 m and stood on the floor (centred, lowest point at 0); after that a prop's size in metres is simply its scale. New props are placed centre, right, left, further right… and named uniquely. The shape's footprint at 1 m is measured then too (before it is attached, while its world bound is its own), so the studio plan can draw its outline at any size.
- **StageSet**: a sweep is one long strip: flat floor, a quarter circle bending up, then the back wall. The set's floor stays at height 0 when moved, turned or scaled, so objects keep standing on it.
- **TextShape**: Java gives the text outline; every short piece becomes a wall as deep as the letters. The front and back are flat panels with a picture of the text, cut away outside the letters, which avoids triangulating letters with holes ("o", "B"). Sizes are in em (one unit = the font size).
- **CutoutShape / FlatFaces**: a thin card with the picture on the front (mirrored on the back). Pixels more than half see-through are cut away, also when drawing shadows, so the shadow has the picture's shape.
- **ModelFiles**: loads glTF, GLB and OBJ from anywhere on disk. The asset manager reads from the file's disk root and uses the full path as the name, so two files called `model.glb` never mix up. Broken files are reported, not fatal.

### io

- **SceneFile**, **SceneJson**, **SceneData**, **SceneAssets**, **SettingsStore**, **LookLibrary**, **LookData**, **PackLibrary**, **PackData**: see [Scene files](scene-files.md). Packs are unpacked on a `PackInstall` thread and handed back with `enqueue`; using a pack item goes through the same calls as importing the file by hand.
- **CubeFile**: reads `.cube` LUTs; see [Photography units](photography-units.md#luts).
- **PhotoExporter**: see Exporting above. Writes PNG or JPG (with the chosen JPG quality) through ImageIO, replacing any old file. Details (`PictureDetails`: the Notes tab's title, photographer, copyright and description, plus the shot's settings) go into PNG text entries, `Title`, `Author`, `Copyright` and `Description` as UTF-8 `iTXt` and `Software` and the shot settings (`Comment`) as `tEXt`, or one JPG comment (`COM` segment) written as UTF-8 bytes, since ImageIO's own comment text is Latin-1; plain ImageIO cannot write EXIF, and no extra library is used.
- **PictureFormat**, **ExportOptions**: the export format with its extensions and file naming (including batch names per saved view), and the format plus JPG quality.
- **ImageImporter**: reads a JPG or PNG from anywhere on disk into an engine image.

### ui

- **Workspace**: the app state that builds and runs the studio and is the only place that knows where things go on screen; on resize it places every bar and dock again and fits the 3D view into what is left. Docks reach other parts through its fields and small shared methods (`status`, `select`, `sceneChanged`, `setFraming`, `setAspect`, `setQuality`). Every top-bar control is stretched to the bar's inner height so text lines up; the bar is a little taller than its buttons to separate it from the docks. The crop and guide buttons and the Lights toggle each live in their own slot container, so they can be rebuilt in place.
- **FramingMenu**: the crop shape menu and the custom shape window.
- **FramingOverlay**: draws the crop bands and the composition guide, and gives the crop to exports.
- **MoveGizmo**: the selected object's or light's move arrows. They are drawn with the interface (plain quads in the GUI node, between the framing aids and the docks), not in the scene, so they keep one size on screen, are never blurred or tinted by the picture processing, and never appear in exports. Every frame `Workspace` passes the object's middle (`Props.centreOf`) or the light's position (`Lights.positionOf`, where its marker stands); the arrows are as long as 90 pixels would be across the view at that distance (`StudioCamera.pixelsPerMetreAt`), foreshortened along their axis, and hidden when shorter than 14 pixels (pointing at the viewer). `ViewDragging` checks the arrows before picking objects and lights: a press within 9 pixels of one starts an axis drag, which moves the item by how far the pointer's line of sight has travelled along that axis (`MoveGizmo.along`, the nearest points of two lines). A light is moved with `Lights.placeAt`, which turns the point back into angle, height and distance, so it keeps aiming at the subject and its limits still apply (crossing the 0.5 m circle round the subject swings it to the other side).
- **TurnSizeHandles**: the selected object's turn ring and size knob, drawn the same way as the move arrows (and sharing their stroke and hit-test helpers). Objects only: a light's turn follows the subject and it has no size. The ring is a level circle round the object's middle, with a radius that shows as 110 pixels at that distance (outside the arrows), projected point by point as 48 strokes; it is hidden when its area on screen is under a tenth of a full circle (seen nearly edge-on). The sign of that area tells whether the camera sees it from above or below. The knob is a square 64 pixels up-right of the middle. `ViewDragging` checks them after the arrows and before picking: dragging the ring turns the object by how far the pointer has gone round the middle on screen (summed step by step, so it never jumps at ±180°; flipped when seen from below, so the object follows the pointer), and dragging the knob scales the object by the pointer's distance from the middle compared with where the drag started (`Props.setPlacement` clamps it to 0.1–4 m). Both use the middle from the press, since the middle rises as the object grows. Turning is around the vertical only.
- **GuideMenu**: the Guides button's menu.
- **ExportDialog**: the export window the Export button opens (format, JPG quality, size, shot details; export, copy, or export all saved views). It shows or hides the JPG slider and custom size box, then sizes and centres itself again.
- **ShotDetails**: the shot's settings as text for exported files.
- **StudioPlan**: the Plan panel (top bar's Plan button), a card in the top-right corner of the 3D view placed by every layout, like the Getting started card. Its drawing is a Lemur panel whose background is a texture made from a Java `BufferedImage`: one picture, byte buffer and engine image per panel size, drawn into again and copied bottom row first (engine pictures start at the bottom), then marked for upload. While open, it works out a fingerprint of everything shown each frame (lights, objects, camera, lens, crop, selection), making no new objects; read-only lists from `Lights.getAll` and `Props.getAll` are kept views, not new wrappers. It redraws only when the fingerprint changes, at most 20 times a second, and not during export frames, which narrow the lens. Clicks use Lemur's cursor capture, so a drag keeps its moves and release off the panel; lights move through `Lights.placeAt` at their own height, objects through `Props.setPlacement`, and the release selects the item and calls `noteActivity` for one undo step. While a plan drag runs, `Workspace.isDraggingInView` is true, so shortcuts and undo wait. Lemur does not consume wheel events, so `Workspace.isOverView` leaves the panel out and the wheel over it never dollies the camera; the wheel reaches the drawing as the cursor event's scroll change (120 a click) and zooms by 1.2 a click around the pointer, between 8 and 400 pixels per metre. Once zoomed (`zoomed`), the view keeps its own middle and scale instead of fitting the scene on each redraw, until the header's Fit button. During a drag the plan's scale stays fixed, so the item stays under the pointer.
- **PlanDrawing**: draws the plan with Java 2D from a `Plan` record of plain values (`capture` in `StudioPlan`), so the export can draw on a background thread. `fit` centres on the subject and scales to the lights and objects (at least 3 m round it); a camera further than 1.6 times that is left out of the fit and drawn pinned to the edge on the line from the subject. Labels try the side away from the subject, then below, above and the near side, and take the first spot inside the plan that covers no earlier label or object name; with none free the label is left out, except the selected light's. Grid squares are the finest of 0.1 to 10 m that stay 14 pixels apart. `picture` makes the exported PNG at twice size: the diagram beside lists of lights, camera and objects, written by `PhotoExporter.write`. `lightAt` and `propAt` find what a click hits, undoing an object's turn to test its footprint.
- **SceneSession**: turns the studio into `SceneData` and back.
- **InspectorDock**: the right dock; its five tabs are in the [User guide](user-guide.md#inspector-right-dock) and open from the icon rail only, like the left dock's pages. The Scene tab holds the list and, below it, the selected item's settings (`propertiesPage`, rebuilt on every selection); picking something on the Camera or Effects tab switches to Scene. **LibraryDock**: see the [User guide](user-guide.md).
- **NotesPage** and **CommentsPage**: the Notes and Comments tabs, both editing `SceneNotes` (in `scene`). `SceneSession` copies the notes into `SceneData` and back, so saving, autosave, the unsaved-changes check and undo cover them with no extra code. `NotesPage.refresh()` only sets a field whose text differs, so the cursor stays put; `CommentsPage` rebuilds its list only when the comments changed. Comments are signed with the local account: `KitaAccountName` and `KitaAccountEmail` in the settings (set on the launcher's Settings page, read through `Workspace.accountName()` and `accountEmail()`) for display, and `KitaAccountId` (`Workspace.accountId()`, `local:` and a random UUID made on first use) for ownership. A comment is yours when its `authorId` equals that ID; deleting anyone else's asks first. The account is not part of the scene, and there is no sign-in or server; the prefix leaves room for online accounts, planned in the [product spec](../product-spec.md).
- **HelpMenu**: the top bar's menu (☰; it holds more than help, so not a question mark) and its windows. Dialog action buttons go through `Widgets.buttonRow`, which gives them equal widths spanning the dialog, so their edges line up with the text boxes and switches above; two-column lists (keys, credits) use a fixed first column so the descriptions line up.
- **ViewDragging**, **CameraKeys**, **LightKeyControls**: see Input order and the [User guide](user-guide.md#controls-and-keys).
- **ColourWheel**: opens in a popup beside a dock, level with its row but never off the bottom of the window. The callback gets the same colour object on every step, so callers must copy it.
- **ScrollingList**: Lemur has no scrolling list, so this builds one from a column of rows and a slider. Lemur sends a mouse event to the nearest listening part, and buttons listen, so the list's wheel and drag listener is added to every listening part inside it.
- **Scrubber**: a value set elsewhere is shown without being reported back as a change.
- **ScrollingPage**, **PopupLayer**: see Scrolling dock pages above.
- **CameraTabs**: the strip of camera tabs over the 3D view (Main, one per saved view, +); `Workspace` places it, and the 3D view starts under it. Each tab is its own camera, but nothing is written while one is open: `Workspace.showCamera` stores the camera in the tab being left (`SavedViews.update`, or a private Main pose) and moves the camera to the new one. Saving, autosave, the close question and "export every saved view" bring the open tab up to date first (`fileCapture`), and the file's own camera is Main's. `SavedView` is immutable, so each update replaces the list entry: the open tab's rename (`renameOpenCamera`) and cross (`removeOpenCamera`) act on `Workspace.openCamera()` when clicked, never on the view the tab was built with. Undo snapshots keep the views as last stored and find the open tab again by name after restoring.
- **Own lights per view**: a `SavedView` may carry its own lights as a list of `LightSettings` (plain values; null means it uses the shared lights). The engine only ever has one set of lights. While the open tab has its own, `Workspace.sharedLights` holds the shared set aside, and it is null otherwise. Opening a tab stores the shown lights in the tab left (`syncOpenCamera`), then rebuilds the lights from the new tab's own set or from the shared one (`Lights.replaceAll`), keeping a selected light by its place in the list. Light edits and Classic setups act on the lights shown, so they never need to know which set that is. The switch is the "Lights for this camera" card on the Camera tab (`Workspace.setOwnLights`), and such tabs show a lightbulb.
- **Widgets**: shared cards, icon buttons, rows, colour chips, option switches and `showDialog`. Lemur labels never wrap or shorten on their own, so text is fitted to the narrowest card contents (`CARD_TEXT_WIDTH`, the library dock's 248 px): hints and buttons shared two to a row wrap (`wrap`), card titles and list-row names end in "…" (`shorten`). Both measure the whole label, icon and Lemur's hidden 1-px text shadow included. Colour chips (38 px each) wrap onto as few even rows as fit that width: the nine colour filter chips go five and four.
- **DockGrip**: the 8-px strip on each dock's inner edge. Lemur keeps sending pointer moves to the strip while its button is held (capture), so the drag follows the pointer off the strip. `Workspace` turns the pointer's x into a width between the dock's starting width and the smaller of 640 px and what leaves the 3D view 400 px, lays out once per frame while dragging, and stores the widths (`KitaLibraryWidth`, `KitaInspectorWidth`) when the button is let go. Docks only grow, never shrink below their start: every card is laid out for the narrowest width, so wider docks only add room.
- **PackMaker**: the pack maker, a Swing window opened from the launcher or the Packs page (through `invokeLater`). It edits a `PackData` and writes it with `PackWriter` on a `PackMaker` thread. Opened from the studio, it gets the shown lights by asking `LibraryDock` through `enqueue` (`SceneSession.lightItems`), and tells it to read the packs again after adding one.
- **LaunchWindow**: the Swing launcher. **LaunchTile** is a self-painted card whose picture is cover-cropped (plain grey without one). **PillButton** is a self-painted rounded button (PRIMARY, SOFT, CHOSEN, QUIET). **RoundedPanel** paints rounded white cards. **SlimScrollBarUI** is a thin handle-only scroll bar. **Logo** loads `Branding/logo.png` and supplies window and taskbar icon sizes.
- **FileDialogs**: see Threads.
