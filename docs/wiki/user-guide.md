# User guide

How to use Kita Studio, from the launch window to an exported picture. The units behind the sliders are explained in [Photography units](photography-units.md).

## Launch window

The launch window opens before the studio, laid out like the home screens of Illustrator and Inkscape. A sidebar on the left holds the main actions (new scene, open, **Make a pack…**, which opens the [pack maker](#pack-maker)) and switches between three pages:

- **Home**: picture shapes to start a new scene from, in a grid of tiles (Free, Square, Portrait, Classic, Four Thirds, Story, Widescreen, Cinema, and Custom), and your recent scenes with their thumbnails.
- **Settings**: your **Account** (a name and an optional email, kept on this computer only, with no sign-in; comments you write in the studio are signed with it, and an address that does not look like an email gets a warning but is kept), window size, full screen, vertical sync, quality, shadows (on or off), autosave (on or off, and every 1, 2, 5 or 10 minutes; the same choices as the studio's Autosave button and Settings page), and **Debug mode** with an **Open log folder** button (see [When something goes wrong](#when-something-goes-wrong)). They are remembered once you open the studio.
- **About**: the version, the engine and Java versions, a link to the project page, and the credits.

The **Custom** tile asks for a width and a height (any units, such as 7 and 5, or 2.39 and 1). If the shape is too thin or out of range, a warning explains why and the question appears again.

After you start or open a scene, a small loading window shows what the studio is doing until the studio appears.

Closing the studio window brings the launch window back, with the recent scenes up to date, so you can start or open another scene; **Quit** or closing the launch window ends the program. If the scene changed since it was opened or last saved (moving the camera counts, as the scene file keeps where it stands), the studio first asks **Save before closing?**: **Save** writes the scene (asking for a file name if it has none) and closes once it is written, **Don't save** closes and loses the changes, and **Cancel** keeps working.

On macOS the launch window is skipped; the studio opens with the saved settings, and closing it quits (see [Building and releasing](building-and-releasing.md#macos-start-up)).

## Studio layout

The studio is laid out like the docked panels of Krita or Adobe's programs:

- **Top bar** along the top (see below).
- **Left icon rail and library dock**: one big icon per library page. Clicking an icon opens the dock on that page; clicking the icon of the page already open folds the dock away. **Sidebar icons** on the Settings page can show each page's name under its icon on both rails, which makes the rails a little wider.
- **Right icon rail and inspector dock**: mirrors the left side, with one icon per inspector tab.
- **Status bar** at the bottom: messages ("Saved …", "Added …") and a short reminder of the controls.
- **3D view** in the middle: whatever space the bars and docks leave. Everything rearranges when the window changes size; fold both docks to give the view more room.

Drag a dock's inner edge (it turns purple under the pointer) to make the dock wider, up to 640 px, as long as the 3D view keeps at least 400 px. Docks cannot be made narrower than they start, because their contents are laid out for that width. The widths are remembered for next time; in a smaller window, docks give back the extra width the view needs.

### Getting started

The first time the studio opens, a **Getting started** card sits in the bottom-left corner of the 3D view with four steps: place a model, move a light, set the lens or crop, and export the picture. Each step ticks itself off when you do it, however you do it (dragging, sliders, keys or undo all count), and only the next step shows its tip. Close it with the cross, or finish all four; either way it stays away next time. The menu (☰) at the top right brings it back with **Getting started**. Steps count changes from the scene as it was opened, so opening another scene keeps the ticks you have.

## Top bar

From left to right:

- The program name and the open scene's name.
- New scene, open and save a `.kitas` scene, undo and redo.
- **Autosave**: switches autosave on or off (see [Saving and opening scenes](#saving-and-opening-scenes)).
- **Frame** controls:
  - the **crop shape button**, labelled with the current shape (such as "16:9"). It opens a menu of all shapes; a check marks the current one. The last item, "Custom…", opens a window where you type a width and a height. Commas work as decimal points ("2,39"). Each side must be from 0.1 to 100, and the long side at most 10 times the short side; otherwise a message under the boxes explains what to fix.
  - **Guides**: a menu of composition guides drawn over the crop: rule of thirds, golden ratio, diagonals, golden triangles, centre cross and golden spiral (see [Photography units](photography-units.md#composition-guides)). The button shows the guide's name while one is on. For the spiral and triangles, **Turn to the next corner** points them elsewhere.
  - **Lights**: shows or hides the small shapes that mark where lights stand.
  - **Plan**: opens the studio plan over the 3D view (purple while open); see [Studio plan](#studio-plan).
- **Export** (opens the export window, see [Export](#export)), and the **menu** (☰) at the far right: Getting started, controls and tips, keyboard shortcuts, bug report, credits and About.

## Controls and keys

| Input | What it does |
|---|---|
| Left-click an object or light | Select it; a selected object or light shows the move gizmo: red, green and blue arrows. An object also shows a grey ring round it and a grey square up-right of its middle |
| Left-drag a gizmo arrow | Move the object or light along that axis only: red left/right (X), green up/down (Y), blue front/back (Z). The arrow turns yellow under the pointer. A light keeps facing the subject and stays at least 0.5 m from it along the floor |
| Left-drag the ring | Turn the object around the vertical, following the pointer round its middle. The ring turns yellow under the pointer, and is hidden when the camera is level with the object's middle |
| Left-drag the square | Make the object bigger (away from the middle) or smaller (towards it), between 0.1 m and 4 m |
| Left-drag an object | Slide it across the floor (or at the height it is lifted to) under the pointer |
| Shift + left-drag an object | Lift it or lower it; it follows the pointer up and down. Shift can be pressed or let go mid-drag |
| Left-drag a light | Sideways: walk it around the subject; up/down: raise or lower it |
| Right-drag, or arrow keys | Look around; with **Orbit selected** on (Settings) and an object selected, right-drag circles the camera round that object instead |
| Mouse wheel over the 3D view | With **Orbit selected** on and an object selected: move the camera closer or farther (the focus moves with it) |
| W A S D | Move the camera |
| Q / Z | Move the camera up / down |
| J / L | Circle the selected light left / right |
| I / K | Move the selected light closer / farther |
| U / O | Raise / lower the selected light |
| Mouse wheel over a list or a dock's page | Scroll it |
| Drag or double-click a slider | Change it; double-click resets it |

- The mouse wheel does not zoom the camera: zoom belongs to the focal length slider on the Camera tab. With orbiting on, the wheel moves the camera itself closer (a dolly), which changes the perspective as walking closer does.
- Orbiting keeps the camera aimed at the middle of the selected object, at the same distance, never over the top and never below the floor.
- When the tripod is **Locked** (Camera tab), the keys and mouse cannot move or turn the camera, like a camera on a tripod. The focal length can still change, as you can zoom a lens on a tripod.
- **Flat (2D)** view (Camera tab, View card, or P) drops perspective: things keep their size at any distance. Lights and shadows still work; Depth blur, Contact shadows and Haze are off while it is on (the layers stay and come back in perspective). Focus distance zooms, and so does the wheel with orbiting on. It is a session view mode: not saved in scenes, saved views or undo.
- **Roll** (Camera tab, or , . and R) tilts the camera around the lens, 5 degrees a step; right-drag, arrows, orbit and the wheel keep the tilt. Saved views and scene files keep it, since they store the full orientation. A locked tripod blocks it.
- While a menu or window (Help, bug report, custom crop shape) is open, typing does not move the camera or a light.
- Light keys move at 60 degrees and 2 metres per second while held.

### Keyboard shortcuts

Ctrl is Cmd on a Mac. Shortcuts do nothing while you type in a text box. The menu (☰), then **Keyboard shortcuts** (or F1) shows this list in the studio.

| Keys | What it does |
|---|---|
| Ctrl+Z | Undo |
| Ctrl+Shift+Z, Ctrl+Y | Redo |
| Ctrl+N | New scene |
| Ctrl+O | Open a scene |
| Ctrl+S / Ctrl+Shift+S | Save / save as |
| Ctrl+E | Export the picture |
| Ctrl+Shift+E | Export every saved view |
| Ctrl+Shift+C | Copy the picture (plain Ctrl+C still copies text in a box) |
| Delete, Backspace | Remove the selected object or light |
| Ctrl+L | Lock or unlock the selected object or light |
| Esc | Select nothing |
| - / = | Step to a shorter / longer lens: 14, 24, 35, 50, 85, 135, 200 mm |
| [ / ] | Open / close the aperture by a third stop |
| F | Focus on the selected object (as Focus on selected) |
| Tab | Hide both docks for a bigger view, or bring them back |
| G | Show or hide the composition guide (the last one chosen; thirds at first) |
| H | Show or hide the light shapes |
| T | Lock or free the tripod |
| P | Flat (2D) view or perspective |
| , and . | Roll the camera 5 degrees left or right |
| R | Level the horizon |
| 0 | Open the Main camera tab |
| 1 to 9 | Open camera tab 1 to 9 (saved views 1 to 9) |
| F1 | This list |

Undo and redo (also the arrow buttons next to Save) cover changes to the scene: objects, lights, backdrop, set, lens, exposure, tone, crop, effects and saved views. Looking around with the camera is not undone. Each pause counts as one step, so a whole slider drag undoes at once. Opening a scene or starting a new one clears the history.

### How dragging feels

Objects slide across the floor under the pointer. Lights move the way a photographer moves a light stand. They hang above eye level, where the floor is not under the pointer, so they follow the mouse's movement rather than its position. For a light behind the subject the turn is flipped, so either way the light goes the way the mouse does.

### Sliders

Sliders (scrubbers) show the name and value on one line and a wide bar below. Click anywhere on the bar to jump there, drag to adjust, double-click to reset, or use the - and + buttons for one step. Values snap to whole steps. The mouse wheel never changes a slider: it scrolls the page, so a slider passing under the pointer is left alone.

When a dock's page is taller than the space for it (more so in a small window), it scrolls: use the mouse wheel over it, or drag the purple handle at its right edge. This works the same on both sides.

## Library (left dock)

- **Objects**: built-in models (marble bust, camera, vase, apple), imported 3D models (glTF, GLB or OBJ; textures beside the file load too), 3D text and picture cutouts.
- **Backdrops**: premade studio paper and places, imported pictures, and a "Stage" card with "No backdrop" and the floor switch.
- **3D sets**: studio sweeps (white, grey, black or a custom colour), ready-made sets (room corner, tabletop) and imported environments, plus sliders to place the set.
- **Lighting**: light equipment to add, and classic lighting setups that replace the lights in the scene.
- **Packs**: content packs you have added. **Add pack…** takes a `.kitapack` (or `.zip`) file; each pack gets a card listing what it holds, and a click uses that item: a model is added to the scene, a backdrop or 3D set is shown, a lighting setup replaces the lights (only the open camera's, if it has its own), and a look replaces the effect layers and tone sliders. Adding a pack with the same name again updates it. **Remove pack…** asks first, and is refused while anything from the pack is in the open scene or in Your pictures. Packs hold files only, never programs, so a pack cannot harm your computer. **Make a pack…** opens the [pack maker](#pack-maker); to write `pack.json` by hand, see [Scene files](scene-files.md#content-packs).
- **Settings**: preview quality (shadow detail and edge smoothing; exports always use High), shadows on or off for the preview (off is fastest on laptops; exports always have shadows; remembered for next time), window size, full screen, vertical sync (applied with "Apply window settings"), what right-drag does in the view (**Look around**, or **Orbit selected**, remembered for next time), names under the sidebar icons (**Icons only** or **With names**, remembered for next time), how often autosave saves (1, 2, 5 or 10 minutes; 5 to start with), and the frame rate counter (shown at the right end of the status bar, updated twice a second; off each time the studio opens).

### Pack maker

The pack maker is a window for making a content pack without writing any JSON. Open it from **Make a pack…** in the launcher's sidebar or on the studio's Packs page; only one is open at a time.

- **Start from**: a new, empty pack, or one of the packs you have added, to change it.
- **About the pack**: the name (needed), author and description.
- **Models**, **Backdrops** and **3D sets**: add files from anywhere on your computer (several at once); each gets a name you can change. Textures and other files a model needs come along.
- **Lighting setups**: **Add the lights in the studio now** copies the lights the studio shows (the open camera's) as a new setup and asks for its name. Only when opened from the studio; the launcher has no scene.
- **Looks**: pick any look you saved on the Effects tab; its LUTs come along.
- **Save pack file…** writes a `.kitapack` to share. **Add to my packs** adds it straight to the Packs page (the studio's list updates when it was opened from there; otherwise the next time the studio opens). Adding a pack you changed updates it; a renamed pack is added as a new one beside the old.

Writing copies every file, so big packs take a moment; the window says when it is done. Closing it with unsaved changes asks first.

### What each kind of object is

- **Model**: a 3D object. Any number can be added; new ones are placed side by side and get unique names ("Apple", "Apple 2").
- **3D text**: like signage cut from thick board, in the Inter font.
- **Cutout**: a picture standing like a cardboard cutout. A PNG of a person with a transparent background stands as a person-shaped card and casts a person-shaped shadow.
- **Backdrop**: a flat picture behind everything, or none (plain black). Picture effects apply to it too.
- **3D set**: a backdrop built around the subject. A sweep is a seamless paper roll; sweeps and built-in sets bring their own floor. Imported environments keep their own size and the floor as you set it. Only one set is up at a time.
- **Floor**: catches shadows. Hide it when a photo backdrop already shows its own ground.

## Inspector (right dock)

The right dock has five tabs, opened from the icon rail at its edge:

- **Scene**: everything in the shot at the top, with the selected item's settings below it.
  - The list shows objects first, then lights, like a layers panel: the selected item is purple, dragging a row onto another moves it within its group, and a bin removes it. It shows six rows at a time and scrolls for more. The padlock locks an item: a locked object or light (closed purple padlock) cannot be clicked, dragged or moved by the J L I K U O keys in the 3D view, shows no move arrows, and is not removed by the Delete key; clicks go through it to whatever is behind. Locks are saved in the scene and undone like any change.
  - Under the list: left/right, front/back, height above the floor, turn and size for an object (text also gets its words and colour); power, colour, angle, height, distance and size for a light.
- **Camera**:
  - **Lens**: focal length, aperture (f/1.4 to f/22 in third stops), focus distance, and **Focus on selected**, which focuses on the surface of the selected object the camera sees (the face of a bust). See [Photography units](photography-units.md#aperture-and-depth-of-field).
  - **Exposure**: exposure and white balance.
  - **Tone**: Contrast, Highlights, Shadows, Whites, Blacks, as in Lightroom; see [Photography units](photography-units.md#tone-contrast-highlights-shadows-whites-blacks).
  - The tripod lock. Saved views live in the camera tabs above the 3D view.
- **Effects**: the effect stack.
- **Notes**: the scene's Title, Photographer, Copyright and Description. They are saved in the scene file, typing is undone like any change, and exports can carry them (see Export).
- **Comments**: write a comment and press **Add comment**. It is signed with the name and email from the launcher's Settings page (your computer's user name and no email until you set them; on macOS, which skips the launcher, always those) and with this installation's account ID. Comments show newest first with the name, time and email; yours say "(you)". The bin deletes your own comments straight away; for anyone else's, and for comments saved before there were account IDs, it asks first. They are saved in the scene file, so someone you send the `.kitas` file to can read them, reply by email, and add their own; adding and removing is undone like any change. Comments are never put in exported pictures. The account ID only tells your comments apart from other people's: anyone who edits the file can change it, so it is not proof of who wrote a comment.

Letters with accents and © show on screen in both; other scripts are saved and exported but not drawn.

Selecting something in the 3D view while the Camera or Effects tab is open switches to Scene.

### Camera tabs and saved views

A row of tabs runs across the top of the 3D view, one per camera, like the cameras of a 3D program. **Main** is the scene's own camera; every saved view is another tab, and **+** adds a new camera ("View 1", "View 2"…) where the current one stands, ready to move to a new angle. Each tab is its own camera: move, zoom or change the crop while a tab is open and that tab keeps it, so switching back and forth shows each angle as you left it. The open tab is purple: click its name again to rename it (names are unique, up to 30 characters), or its cross to remove it and go back to Main (Main cannot be renamed or removed). Tabs switch even with the tripod locked. Keys 0 (Main) and 1 to 9 open tabs from the keyboard.

A saved view is that same camera seen as a bookmark: where it stands, where it points, its focal length and the crop shape. Exposure, white balance and objects are shared by all cameras, and so are the lights unless a view has its own (below). Saved views are stored in the scene file, and the scene's own camera is always Main's, whichever tab was open when it was saved. Only one camera is shown at a time, so extra cameras cost nothing to draw.

A saved view can also have its own lights. Open its tab and, on the Camera tab under **Lights for this camera**, pick **Own**: the view starts with a copy of the shared lights, and from then on moving, adding or removing lights, or picking a Classic setup, changes only that view's copy. Main and every view left on **Shared** keep the shared lights. Tabs with their own lights show a lightbulb instead of a camera, and opening one says "with its own lights". Picking **Shared** again drops the view's own lights; Undo brings them back. Own lights are saved in the scene file.

## Lights

Add softboxes, spotlights, bare bulbs, the sun and reflectors from the Lighting page, or pick a classic setup (three-point, Rembrandt, butterfly, split, loop). Each light shows as a small glowing shape in its own colour: a flat panel for a softbox, a short barrel for a spotlight, a ball for a bulb, a bigger ball for the sun and a disc for a reflector. The shapes cast no shadow and never appear in exported pictures.

A reflector has no Power or Colour. Pick its surface (White, Silver or Gold) in Properties and move it like a light: it bounces the lights that reach it back at the subject as soft fill, brighter when it is bigger or closer, and its disc tilts towards the brightest light. See [Photography units](photography-units.md#reflectors).

### Studio plan

**Plan** in the top bar opens a lighting diagram in the top-right corner of the 3D view: the studio seen from above, as photographers draw it, with the starting camera's side at the bottom. It shows:

- every light as its equipment symbol (a softbox panel, a spotlight with its beam, a bulb, the sun with an arrow, a reflector in its surface colour) facing the subject, with a dashed line to the subject and a label: how far away it stands along the floor, how high it is and its angle around the subject (0° beside the camera, negative on the camera's left), the same numbers as its sliders. The sun's distance only sets its direction, so it shows its angle and how many degrees up it stands instead;
- every object as its outline from above, turned as it is in the scene;
- the camera with its lens, aperture, distance and height, and two dashed lines for what the picture takes in side to side (with the crop and focal length). A camera much further away than the lights is pinned to the plan's edge in its direction, so the lights stay big enough to read;
- a grid with a scale bar (0.1 to 10 m squares, depending on how much the plan shows).

The plan fits itself round the lights and objects, and redraws whenever something changes, whether you use the sliders, drag in the 3D view or move the camera. Scroll over it to zoom in or out around the pointer, from about 60 m across down to a tabletop; while zoomed, the plan keeps that view instead of fitting itself, and a **Fit** button in its header goes back to showing the whole scene. Labels that have no free spot (zoomed far out) are left out until you zoom in, except the selected light's. Click a light or object on the plan to select it, or drag it to move it: lights keep their height and keep facing the subject; objects keep their height, turn and size. Locked items are selected but not moved. Each drag is one undo step. The exported plan always shows the whole scene.

The download button on the plan saves it as a PNG: the diagram, plus a list of the lights (equipment and size, power, colour, distance, height, angle), the camera and the objects, titled with the scene's title from the Notes tab (or its file name). With **Shot details** on in the export window, the Notes tab's details go into the file as they do for exported pictures.

## Effects

Effects stack as layers, like a photo editor: each layer is applied on top of the picture made by the layers below, and the same effect can be added more than once. The list shows the top layer first. Drag rows to reorder; each row has an eye to hide it and a bin to remove it. Each layer has a Strength slider, and most effects have one or two more sliders under it (listed in [Photography units](photography-units.md#effect-settings)); double-click one to put it back to where it started.

A layer is an effect (bloom, sepia, halftone…), a colour filter or a LUT. The Custom filter opens a colour wheel beside the dock: the angle picks the hue, the distance from the middle picks the strength (white in the centre, pure colour at the rim). Click elsewhere to close it.

**LUTs.** At the bottom of **Add an effect**, **Import a LUT (.cube)…** adds a colour grade made in another program: Photoshop (File › Export › Color Lookup Tables), DaVinci Resolve, Affinity Photo, or one of the many free `.cube` looks online. A LUT layer starts at full strength; lower it to blend the grade with the picture underneath. Only 3D LUTs up to 65 steps a side open; 1D LUTs are refused with a message. Saved scenes carry a copy of each LUT. See [Photography units](photography-units.md#luts).

**Looks.** The **Looks** card at the top of the Effects tab saves the whole layer stack and the five tone sliders under a name (**Save look…**), for any scene. Click a look to use it: it replaces the layers and tone, and Undo takes it back. Exposure and white balance are not part of a look, because they belong to the lighting of each shot. Saving under a name that already exists replaces that look; the bin deletes one. Looks are kept per user, outside any scene (see [Scene files](scene-files.md#saved-looks)).

## Export

Click **Export** in the top bar (or press Ctrl+E) to open the export window. Its choices last until the studio closes; they are not saved in scenes.

- **Format**: PNG or JPG. The file gets the format's extension: typing `shoot.png` with JPG chosen saves `shoot.jpg`.
- **JPG quality** (shown when JPG is chosen): 50 to 100 %, 90 % to start with (double-click the slider to reset). Higher is sharper but makes bigger files.
- **Size**:
  - **View** exports what is on screen inside the crop.
  - **HD**, **2K** and **4K** make the long side 1920, 2560 or 3840 pixels, in the crop's shape (HD with 9:16 gives 1080 x 1920).
  - **Custom** shows a box for the long side, from 256 to 3840 pixels. A number outside that range keeps the window open with a message.
- **Details in the file**: when included, the file carries the Title, Photographer, Copyright and Description from the Notes tab (blank ones are left out), and the lens, exposure, white balance, crop and every light's power and colour as text. In a PNG these are the standard text entries Title, Author, Copyright and Description (stored as UTF-8 `iTXt`), with the shot's settings under Comment; a JPG gets one comment holding all of it. Comments from the Notes tab are never exported. There are no camera (EXIF) fields.

Then pick what to do with the picture, from the buttons at the bottom (the × at the top closes the window without exporting):

- **Export** asks for a file name and saves the picture.
- **Copy** copies the picture at the chosen size, ready to paste into another program.
- **All views (N)** (or Ctrl+Shift+E) saves one picture per saved view (camera tab). Pick a base name such as `set.png`; each file adds the view's name (`set - Front.png`, `set - Side.png`), with (2), (3) … when two views share a name. Each view uses its own lens and crop, and its own lights if it has them; the camera and lights go back to how they were when the batch ends.

Exports always use High quality, and panels and light shapes are never in the picture. While an export runs, saving the scene, undo and redo, and jumping to saved views wait until it has finished.

## Saving and opening scenes

Save and open `.kitas` scenes from the top bar. A scene file carries copies of imported models and pictures, so you can take it to another computer and it opens there too. Recent scenes appear on the launch window's Home page. Details are in [Scene files](scene-files.md).

**Autosave** in the top bar (purple while on) saves the open scene to its own file every few minutes, as set on the Settings page. It only saves when something changed since the last save, and the status bar shows the time it last saved. A new scene has no file yet, so autosave starts after you save it once. If an export, a save or a drag is under way when autosave is due, it tries again a few seconds later. The switch and the interval are remembered for next time.

## Tray mode

Turn **Tray mode** on in the launcher's or the studio's Settings. Closing or minimising the studio window then hides it in the system tray instead of quitting; the studio keeps running. The tray icon's menu has **Take photo**, **Show studio** and **Quit Kita Studio** (a click on the icon also shows the studio). **Take photo**, and **Ctrl+P** while the window is focused, save the current shot as a PNG in `Pictures/KitaStudio` (named by date and time) and copy it to the clipboard, at the Export window's size. There is no global hotkey: Wayland blocks them. Not available on macOS, or where the system has no tray. On Linux the icon uses the desktop's own tray protocol (StatusNotifierItem), so it works on KDE Plasma too; a notice such as "Still running in the tray" shows as a desktop notification.

## Reporting a bug

The menu (☰), then **Report a bug**, opens a new GitHub issue in your browser with the details filled in. Nothing is sent until you submit it there. You can also copy the report; if no browser can start, the report is copied so it is not lost.

## When something goes wrong

- **A window explains it.** When opening, saving, exporting or importing fails, a window says what failed and why. **Copy details** copies the message, the program and system versions and the technical details, ready to paste into a bug report; **Log folder** opens the folder with the log files. Autosave failures only show in the status bar, so a full disk does not open a window every few minutes.
- **Unexpected problems** (an error nobody planned for) open a "Something went wrong" window, and the studio carries on. Saving under a new name is the safe next step.
- **If the studio cannot carry on**, a "Kita Studio has to close" window appears before it closes, with the same buttons. Saved scenes are safe; changes since the last save or autosave are lost.
- **Log files.** Every run writes a log: `%APPDATA%\Kita Studio\logs` on Windows, `~/Library/Application Support/Kita Studio/logs` on macOS, otherwise `~/.local/share/kita-studio/logs`. `kita-studio-0.log` is the current run, `-1` and `-2` the two before; each file stops growing at 2 MB.
- **Debug mode**, for developers: turn it on in the launcher's Settings (it applies straight away and is remembered), or start the program with `--debug` for one run (for example `./gradlew run --args=--debug`). The log then also records everything the status bar says, error windows show the first lines of the stack trace, and the menu (☰) gains **Logs**, which shows this run's latest log lines with **Copy log** (everything kept in memory, up to 1,000 lines), **Open log folder** and **Refresh**.
