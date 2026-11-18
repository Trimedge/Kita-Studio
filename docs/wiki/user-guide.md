# User guide

How to use Kita Studio, from the launch window to an exported picture. The units behind the sliders are explained in [Photography units](photography-units.md).

## Launch window

The launch window opens before the studio, laid out like the home screens of Illustrator and Inkscape. A sidebar on the left holds the main actions (new scene, open) and switches between two pages:

- **Home**: picture shapes to start a new scene from, in a grid of tiles (Free, Square, Portrait, Classic, Four Thirds, Story, Widescreen, Cinema, and Custom), and your recent scenes with their thumbnails.
- **Settings**: window size, full screen, vertical sync and quality. They are remembered for next time.

The **Custom** tile asks for a width and a height (any units, such as 7 and 5, or 2.39 and 1). If the shape is too thin or out of range, a warning explains why and the question appears again.

On macOS the launch window is skipped; the studio opens with the saved settings (see [Building and releasing](building-and-releasing.md#macos-start-up)).

## Studio layout

The studio is laid out like the docked panels of Krita or Adobe's programs:

- **Top bar** along the top (see below).
- **Left icon rail and library dock**: one big icon per library page. Clicking an icon opens the dock on that page; clicking the icon of the page already open folds the dock away.
- **Right icon rail and inspector dock**: mirrors the left side, with one icon per inspector tab.
- **Status bar** at the bottom: messages ("Saved …", "Added …") and a short reminder of the controls.
- **3D view** in the middle: whatever space the bars and docks leave. Everything rearranges when the window changes size; fold both docks to give the view more room.

## Top bar

From left to right:

- The program name and the open scene's name.
- New scene, open and save a `.kitas` scene.
- **Frame** controls:
  - the **crop shape button**, labelled with the current shape (such as "16:9"). It opens a menu of all shapes; a check marks the current one. The last item, "Custom…", opens a window where you type a width and a height. Commas work as decimal points ("2,39"). Each side must be from 0.1 to 100, and the long side at most 10 times the short side; otherwise a message under the boxes explains what to fix.
  - **Guides**: a menu of composition guides drawn over the crop: rule of thirds, golden ratio, diagonals, golden triangles, centre cross and golden spiral (see [Photography units](photography-units.md#composition-guides)). The button shows the guide's name while one is on. For the spiral and triangles, **Turn to the next corner** points them elsewhere.
  - **Lights**: shows or hides the small shapes that mark where lights stand.
- **Export** (opens the export window, see [Export](#export)), and **Help** at the far right (controls and tips, bug report, credits, About).

## Controls and keys

| Input | What it does |
|---|---|
| Left-click an object or light | Select it; a selected object shows the move gizmo: red, green and blue arrows |
| Left-drag a gizmo arrow | Move the object along that axis only: red left/right (X), green up/down (Y), blue front/back (Z). The arrow turns yellow under the pointer |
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
| Mouse wheel over a list or the right dock's page | Scroll it |
| Drag or double-click a slider | Change it; double-click resets it |

- The mouse wheel does not zoom the camera: zoom belongs to the focal length slider on the Camera tab. With orbiting on, the wheel moves the camera itself closer (a dolly), which changes the perspective as walking closer does.
- Orbiting keeps the camera aimed at the middle of the selected object, at the same distance, never over the top and never below the floor.
- When the tripod is **Locked** (Camera tab), the keys and mouse cannot move or turn the camera, like a camera on a tripod. The focal length can still change, as you can zoom a lens on a tripod.
- While a menu or window (Help, bug report, custom crop shape) is open, typing does not move the camera or a light.
- Light keys move at 60 degrees and 2 metres per second while held.

### Keyboard shortcuts

Ctrl is Cmd on a Mac. Shortcuts do nothing while you type in a text box. Help, then **Keyboard shortcuts** (or F1) shows this list in the studio.

| Keys | What it does |
|---|---|
| Ctrl+Z | Undo |
| Ctrl+Shift+Z, Ctrl+Y | Redo |
| Ctrl+N | New scene |
| Ctrl+O | Open a scene |
| Ctrl+S / Ctrl+Shift+S | Save / save as |
| Ctrl+E | Export the picture |
| Delete, Backspace | Remove the selected object or light |
| Esc | Select nothing |
| G | Show or hide the composition guide (the last one chosen; thirds at first) |
| H | Show or hide the light shapes |
| T | Lock or free the tripod |
| 1 to 9 | Jump to saved view 1 to 9 |
| F1 | This list |

Undo and redo (also the arrow buttons next to Save) cover changes to the scene: objects, lights, backdrop, set, lens, exposure, tone, crop, effects and saved views. Looking around with the camera is not undone. Each pause counts as one step, so a whole slider drag undoes at once. Opening a scene or starting a new one clears the history.

### How dragging feels

Objects slide across the floor under the pointer. Lights move the way a photographer moves a light stand. They hang above eye level, where the floor is not under the pointer, so they follow the mouse's movement rather than its position. For a light behind the subject the turn is flipped, so either way the light goes the way the mouse does.

### Sliders

Sliders (scrubbers) show the name and value on one line and a wide bar below. Click anywhere on the bar to jump there, drag to adjust, double-click to reset, or use the - and + buttons for one step. Values snap to whole steps. The mouse wheel never changes a slider: it scrolls the page, so a slider passing under the pointer is left alone.

When the right dock's page (Scene, Properties, Camera or Effects) is taller than the space under the tabs, it scrolls: use the mouse wheel over it, or drag the purple handle at its right edge.

## Library (left dock)

- **Objects**: built-in models (marble bust, camera, vase, apple), imported 3D models (glTF, GLB or OBJ; textures beside the file load too), 3D text and picture cutouts.
- **Backdrops**: premade studio paper and places, imported pictures, and a "Stage" card with "No backdrop" and the floor switch.
- **3D sets**: studio sweeps (white, grey, black or a custom colour), ready-made sets (room corner, tabletop) and imported environments, plus sliders to place the set.
- **Lighting**: light equipment to add, and classic lighting setups that replace the lights in the scene.
- **Settings**: preview quality (shadow detail and edge smoothing; exports always use High), window size, full screen, vertical sync (applied with "Apply window settings"), what right-drag does in the view (**Look around**, or **Orbit selected**, remembered for next time), and the frame rate counter.

### What each kind of object is

- **Model**: a 3D object. Any number can be added; new ones are placed side by side and get unique names ("Apple", "Apple 2").
- **3D text**: like signage cut from thick board, in the Inter font.
- **Cutout**: a picture standing like a cardboard cutout. A PNG of a person with a transparent background stands as a person-shaped card and casts a person-shaped shadow.
- **Backdrop**: a flat picture behind everything, or none (plain black). Picture effects apply to it too.
- **3D set**: a backdrop built around the subject. A sweep is a seamless paper roll; sweeps and built-in sets bring their own floor. Imported environments keep their own size and the floor as you set it. Only one set is up at a time.
- **Floor**: catches shadows. Hide it when a photo backdrop already shows its own ground.

## Inspector (right dock)

The right dock has four tabs, also on the icon rail at its edge:

- **Scene**: everything in the shot (objects first, then lights), like a layers panel: the selected item is purple, arrows move it within its group, and a bin removes it. Selecting from this list keeps the list open; the Properties tab shows the selected item's settings.
- **Properties** of the selected item: left/right, front/back, height above the floor, turn and size for an object (text also gets its words and colour); power, colour, angle, height, distance and size for a light.
- **Camera**:
  - **Lens**: focal length, aperture (f/1.4 to f/22 in third stops), focus distance, and **Focus on selected**, which focuses on the surface of the selected object the camera sees (the face of a bust). See [Photography units](photography-units.md#aperture-and-depth-of-field).
  - **Exposure**: exposure and white balance.
  - **Tone**: Contrast, Highlights, Shadows, Whites, Blacks, as in Lightroom; see [Photography units](photography-units.md#tone-contrast-highlights-shadows-whites-blacks).
  - The tripod lock and saved views.
- **Effects**: the effect stack.

Selecting something in the 3D view while the Camera or Effects tab is open switches to Properties.

### Saved views

A saved view is a bookmark for the camera: where it stands, where it points, its focal length and the crop shape. On the Camera tab, **Save this view…** asks for a name ("View 1", "View 2"… if you leave it as it is). Click a saved view to jump back to it, even with the tripod locked; the bin forgets it. Exposure, white balance, lights and objects are not part of a view. Saved views are stored in the scene file.

## Lights

Add softboxes, spotlights, bare bulbs and the sun from the Lighting page, or pick a classic setup (three-point, Rembrandt, butterfly, split, loop). Each light shows as a small glowing shape in its own colour: a flat panel for a softbox, a short barrel for a spotlight, a ball for a bulb and a bigger ball for the sun. The shapes cast no shadow and never appear in exported pictures.

## Effects

Effects stack as layers, like a photo editor: each layer is applied on top of the picture made by the layers below, and the same effect can be added more than once. The list shows the top layer first. Drag rows to reorder; each row has an eye to hide it and a bin to remove it. Each layer has a Strength slider.

A layer is either an effect (bloom, sepia, halftone…) or a colour filter. The Custom filter opens a colour wheel beside the dock: the angle picks the hue, the distance from the middle picks the strength (white in the centre, pure colour at the rim). Click elsewhere to close it.

## Export

Click **Export** in the top bar (or press Ctrl+E) to open the export window. Its choices last until the studio closes; they are not saved in scenes.

- **Format**: PNG or JPG. The file gets the format's extension: typing `shoot.png` with JPG chosen saves `shoot.jpg`.
- **JPG quality** (shown when JPG is chosen): 50 to 100 %, 90 % to start with (double-click the slider to reset). Higher is sharper but makes bigger files.
- **Size**:
  - **View** exports what is on screen inside the crop.
  - **HD**, **2K** and **4K** make the long side 1920, 2560 or 3840 pixels, in the crop's shape (HD with 9:16 gives 1080 x 1920).
  - **Custom** shows a box for the long side, from 256 to 3840 pixels. A number outside that range keeps the window open with a message.
- **Shot details**: when included, the file carries the lens, exposure, white balance, crop and every light's power and colour as text (a PNG text entry called Description, or a JPG comment). There are no camera (EXIF) fields.

Then pick what to do with the picture, from the buttons at the bottom (the × at the top closes the window without exporting):

- **Export** asks for a file name and saves the picture.
- **Copy** copies the picture at the chosen size, ready to paste into another program.
- **Saved views (N)** saves one picture per saved view (Camera tab). Pick a base name such as `set.png`; each file adds the view's name (`set - Front.png`, `set - Side.png`), with (2), (3) … when two views share a name. Each view uses its own lens and crop, and the camera goes back to where it was when the batch ends.

Exports always use High quality, and panels and light shapes are never in the picture. While an export runs, saving the scene and jumping to saved views wait until it has finished.

## Saving and opening scenes

Save and open `.kitas` scenes from the top bar. A scene file carries copies of imported models and pictures, so you can take it to another computer and it opens there too. Recent scenes appear on the launch window's Home page. Details are in [Scene files](scene-files.md).

## Reporting a bug

Help, then the bug report, opens a new GitHub issue in your browser with the details filled in. Nothing is sent until you submit it there. You can also copy the report; if no browser can start, the report is copied so it is not lost.
