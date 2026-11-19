# Photography units

Kita Studio lets you set everything the way a photographer talks. This page explains each unit and how the program turns it into engine values. All conversions live in the `lights` and `camera` parts (see [Architecture](architecture.md)).

## Stops (light power and exposure)

A stop is a doubling of light. +1 stop is twice as bright, +2 stops is four times, -1 stop is half. In maths: brightness = base brightness x 2^stops (`PhotoUnits.stopsToMultiplier`).

- Each light has a **Power** slider from -4 to +4 stops, in half-stop steps.
- Each kind of equipment has its own brightness at 0 stops (`Equipment`): softbox 2.5, spotlight 3, bare bulb 2, sun 1.2.
- The camera's **Exposure** slider runs from -3 to +3 EV (stops) and multiplies all colours of the finished picture by 2^stops.

## Kelvin (colour of light)

Colour temperature describes the colour of a light in Kelvin (K).

- Low Kelvin is warm, orange light, like a tungsten bulb (about 3200 K).
- About 5500 K is daylight, which is the default for new lights.
- High Kelvin is cool, blue light, like shade.

A light's **Colour** slider runs from 2000 to 10000 K. `PhotoUnits.kelvinToColor` uses Tanner Helland's curve fit of black-body colours, valid from about 1000 K to 40000 K.

## White balance

White balance works as on a real camera: set it to the colour of the light (in Kelvin) and that light looks white. Lower values make the picture cooler (bluer), higher values warmer. The slider on the Camera tab runs from 2500 to 10000 K.

In maths: the picture is divided by the colour of the light it is set for, then scaled back to the same overall brightness, so white balance only changes the tint, not the exposure.

## Tone (Contrast, Highlights, Shadows, Whites, Blacks)

The Tone card on the Camera tab has the five sliders of Lightroom's Light panel, each from -100 to +100; 0 leaves the picture alone. They are finishing touches: the light itself should do the real work.

- **Contrast**: above zero, an S-curve darkens the darks and brightens the brights; below zero, everything moves gently towards middle grey.
- **Highlights** and **Shadows**: brighten or darken the bright and dark middle tones (strongest at two thirds and one third of the way up), without moving pure black or pure white. Highlights down and Shadows up is the classic way to soften a harsh shot.
- **Whites** and **Blacks**: move the ends of the scale. Whites up makes more of the picture pure white; Blacks down makes more of it pure black.

How it is done: after exposure and white balance, in the same pass (`Effect.frag`, mode 0). The picture there is linear light, so each pixel's brightness is converted to the eye's scale (gamma 2.2), the curves are applied, and the colour is scaled by the change, so tints stay as they were. Near black, where there is nothing to scale, the change is added instead. While every slider is at zero the step is skipped.

## Focal length (millimetres)

The lens is set in millimetres, from 14 mm (wide angle, sees more) to 200 mm (telephoto, zooms in); the default is 50 mm. The camera acts like a full-frame camera with a 24 mm tall sensor: the viewing angle is `2 x atan(24 / (2 x focal length))`.

The mouse wheel does not zoom; only the focal length slider changes the lens.

## Aperture and depth of field

The aperture is the lens opening, as an f-number: the focal length divided by the opening's width. The slider steps through the third stops printed on real lenses, from f/1.4 (wide open) to f/22; new scenes start at f/8. Only what is at the focus distance is perfectly sharp; a lower f-number makes everything nearer or farther blur more. The aperture only changes the blur here: brightness stays as set by Exposure, as if the camera adjusted its shutter (aperture priority).

How much blurs depends on the lens and the distances, exactly as with a real camera. A 50 mm lens focused 9 m away keeps roughly 8 to 11 m sharp even at f/1.4, so the background barely softens; move closer or use a longer lens (85 mm at 3 to 6 m is a classic portrait) and it blurs strongly.

The focus distance is in metres along the lens's line of sight. **Focus on selected** aims at the middle of the selected object and focuses where that line first meets its surface, the way a photographer focuses on the eyes, not the middle of the head.

In maths (thin lens, everything in millimetres): a point at distance z, with the lens focused at s, is blurred into a circle `f² / (N × (s − f)) × |z − s| / z` across on the 24 mm tall sensor. `LensBlurFilter` turns that into picture pixels from the camera's actual viewing angle, so a 4K export blurs by the same share of the picture as the preview. The blur's radius stops growing at 8 % of the picture height, enough for an 85 mm f/1.4 portrait's background; only long lenses wide open and close up would blur more on a real camera. The shader (`LensBlur.frag`) averages points spread over each pixel's circle; a nearer point only counts if its own blur reaches that far, so a sharp subject does not smear into the blurred background behind it. The quality setting gives the number of points for a small circle (12, 24 or 48; exports use 48); bigger circles get more, up to four times as many, so they cover the same area per point. Each pixel also turns its pattern by its own random amount, so any gaps left between points show as fine grain instead of overlapping copies of the background.

## Placing lights and objects

Lights are placed the way a photographer describes a light stand:

- **Angle around the subject** in degrees: 0 is beside the camera, negative is camera-left, 180 is behind the subject.
- **Height** above the floor, 0.2 to 6 m.
- **Distance** from the subject, 0.5 to 10 m.
- **Size**: a softbox's or reflector's size in metres (softbox 0.3 to 2 m, reflector 0.5 to 1.5 m), or a spotlight's beam angle in degrees (5 to 45). Bare bulbs and the sun have no size control.

Objects (props) are placed in studio terms: metres left/right and front/back of the set's centre (up to 5 m, as seen from the starting camera), degrees turned around their upright axis, and size as the length of the largest side in metres (0.1 to 4 m).

## Reflectors

A reflector is placed like a light, but has no Power or Colour: it bounces back part of the light that reaches it as soft fill with no shadow. Its surface sets how much and in what colour:

| Surface | Strength | Tint |
|---|---|---|
| White | 1 | None: the everyday fill |
| Silver | 1.6 (about two-thirds of a stop more) | None |
| Gold | 1.3 | Warm (3400 K) |

How it is done (`Lights.applyBounce`): each reflector is a shadowless spotlight aimed at the subject. Its colour is worked out again whenever any light changes, never on every frame. For each real light, the reflector catches the light's colour times the engine's own fall-off with distance, the light's cone edge, and `(1 + cos a) / 2`, where `a` is the angle between "towards the subject" and "towards the light" (the reflector is tilted halfway between them, as an assistant holds it; a light right behind it gives nothing). The total is scaled by `4 × strength × r² / (d² + r²)`, with `r` half the reflector's size and `d` its distance to the subject, then tinted by the surface's Kelvin. A 1 m white reflector 1.5 m away bounces about 2 stops under the light it catches. Limits, kept for speed: one bounce only (reflectors do not light each other), the subject never blocks light going to or from a reflector, and the bounce lights everything in its 55° cone.

## Lighting setups

Classic portrait setups, one click each, on the Lighting page: three-point (key, fill and rim), Rembrandt, butterfly, split and loop. Each is a list of lights with an angle, height, distance and power in stops, as a photographer would describe it. Butterfly uses a real white reflector low in front to fill in under the chin.

## Colour filters

Colour filters copy the coloured glass filters photographers screw onto a lens and the coloured gels they put over lights. The names use the classic Wratten numbers photographers still use:

| Filter | Look |
|---|---|
| Warm 81A | Amber: golden-hour warmth, warmer skin |
| Cool 80A | Blue: cold, moonlit or clinical |
| Red 25 | Strong red: dramatic, darkens blue skies |
| Orange 21 | Sunset and candlelight |
| Yellow 8 | Pale yellow: a sunny, faded look |
| Green 11 | Fresh foliage, or eerie |
| Magenta | Pink-purple: dreamy, neon nights |
| Teal | Blue-green: the film look in shadows |
| Custom | Your own colour from the colour wheel |

A filter lets its own colour through and holds back the rest, so a real filter also darkens the picture. Kita Studio brightens the picture back by the same amount (`PostProcessing.applyColour`), so a filter only changes the colour, not the exposure. That is also why the colour wheel has no brightness control: only hue and strength change what a filter does. Each Custom layer keeps its own colour.

## LUTs

A LUT (look-up table) is a colour grade stored as a table: for a grid of input colours it lists the colour each should become. Colourists build looks in DaVinci Resolve, Photoshop or Affinity Photo and export them as `.cube` files, so a LUT layer brings a grade from those programs into Kita Studio.

- **The file.** A `.cube` file is text: `LUT_3D_SIZE N`, then N × N × N lines of three numbers (red, green, blue), red changing fastest, then green, then blue. `TITLE` names the table (the layer shows it; without one, the file name). `DOMAIN_MIN` / `DOMAIN_MAX`, or Resolve's `LUT_3D_INPUT_RANGE`, give the input range when it is not 0 to 1. Lines starting with `#` are comments. `CubeFile` refuses 1D LUTs (`LUT_1D_SIZE`), tables over 65 steps a side, and files with too few or too many lines, saying which line is wrong.
- **How it is applied.** Mode 11 of `Effect.frag`, after exposure, white balance and tone like the other colour looks. The picture is turned into gamma 2.2 values first, because LUTs are made for ordinary (gamma-encoded) pictures, then looked up in a 3D texture whose filtering blends between the table's steps. Each lookup is offset by half a step so the table's first and last values are hit exactly. Strength blends the graded picture with the one underneath.
- **Cost.** A 33-step table, the most common size, is about 200 KB on the graphics card; one lookup per pixel is cheap even on built-in graphics.

## Effects

Effects are stacked as layers (see [User guide](user-guide.md#effects)), each with a Strength from 0 to 100 %. The **Add an effect** card sorts them under headings, two to a row (a name too long for half the card gets a row of its own):

- **Light**: contact shadows (ambient occlusion), haze, bloom.
- **Lens and film**: lens flare, zoom blur, vignette, film grain, chromatic aberration.
- **Colour**: black & white, sepia.
- **Drawing**: ink outline, cross-hatch, posterize.
- **Retro and print**: dither, halftone, pixelate, scanlines.

The headings only sort the menu; each effect still goes where it works best. Contact shadows, haze, bloom, lens flare, zoom blur and the drawing styles go before exposure and white balance, the colour looks after them, and effects that make their own pixel patterns (chromatic aberration, vignette, film grain and the retro ones) after edge smoothing, so it does not blur them away.

### Effect settings

Besides Strength, most effects have their own sliders. Each starts where the effect was before it had any, so scenes saved before then open with the same settings.

| Effect | Setting | What it does |
|---|---|---|
| Contact shadows | Radius (0.1 to 3 m) | How far apart surfaces can be and still darken each other |
| Haze | Distance (5 to 200 m) | How far away the mist gets thick; longer keeps the near studio clear |
| Bloom | Spread (0.5 to 4) | How wide the glow reaches |
| Lens flare | Ghosts, Streak (0 to 200 %, 0 to 300 %) | How bright the ghosts and the horizontal streak are |
| Chromatic aberration | Edges only (0 to 100 %) | 0 grows the fringes evenly from the middle; higher keeps them to the edges and corners |
| Zoom blur | Length (0.2 to 3) | How long the streaks are |
| Vignette | Clear middle (0 to 90 %) | How far out from the middle the picture stays undarkened |
| Film grain | Grain size (1 to 4 px) | Finer or coarser grain |
| Black & white | Red or blue filter (-100 to +100) | Like a coloured filter on a black-and-white camera: red lightens skin and darkens blue skies, blue does the opposite |
| Sepia | Fade (0 to 100 %) | Lifted blacks and softer highlights, like an old print |
| Ink outline | Darkness (0 to 100 %) | How dark the lines are |
| Cross-hatch | Line thickness (0.5 to 4) | Thinner or bolder pen lines |
| Posterize | Gamma (0.3 to 1.2) | Where the colour steps fall: lower spends more of them on the darks |
| Dither | Dot size (1 to 4 px) | The size of the dot pattern |
| Halftone | Angle (0 to 90°) | Turns the dot grid, as printers angle their screens (45° is the classic) |
| Scanlines | Line spacing (2 to 8 px) | How far apart the lines are |

Pixelate has only Strength, which already sets the block size. Settings are stored with the layer in the units shown and saved in scenes (see [Scene files](scene-files.md#layers)); `PostProcessing.applySettings` turns them into engine values, and the shader effects get theirs through one `Param` uniform in `Effect.frag`.

The picture reaches the effects as linear light, but the eye judges brightness on a gamma 2.2 scale. Vignette, film grain, scanlines, dither and halftone therefore work on that scale (`toGamma` and `toLinear` in `Effect.frag`): a 50 % vignette makes the corners look half as bright, and grain shows as much in the highlights as in the shadows. Worked on linear light they looked faint in bright areas and crushed the dark ones. Halftone also judges each dot's size by the brightness the eye sees and prints near-black ink.

### Lens flare

Flare is light from a lamp bouncing between the glass surfaces of a lens. In Kita Studio it comes from the studio lights themselves, not from bright parts of the picture: a light flares when it shines towards the camera, as a rim or back light often does, and not when it faces away. Each flaring light gets a bright glow with a thin horizontal streak where it is in the picture, and a row of coloured ghosts (the lens's opening reflected inside it) on the line from the light through the middle of the picture, the way real ghosts line up. A light a little outside the frame still flares, fading with distance, and a light hidden behind an object or set gives none. Reflectors are too soft to flare. The flare is added before exposure and white balance, as it happens in the lens; Strength scales it. Light shapes are hidden in exports, but their flare stays.

How it is done: every frame while a lens flare layer is on, `Lights.flareSources` lists the lights that reach the camera (the same fall-off and spotlight cone the engine uses, and a line test against the scene for anything in the way), and `LensFlareFilter` turns their places into picture coordinates for `LensFlare.frag`, which draws the glows and ghosts as shapes, up to eight lights. It reads no other pixels, so it stays cheap.

### Chromatic aberration

A simple lens bends red and blue light by slightly different amounts, so their images are slightly different sizes: red and blue fringes appear on edges, growing towards the corners and absent in the middle. It used to be called "Colour fringe"; scenes saved with it open unchanged.

## Crop shapes

A crop shape (aspect ratio) is the shape of the finished picture, written width:height. The 3D view shows it as a frame with darker bands outside, and exported pictures are cut to exactly that frame.

| Shape | Name | Good for |
|---|---|---|
| Free | Free | Any shape: no crop, the picture keeps the view's shape |
| 1:1 | Square | Social posts |
| 4:5 | Portrait | Head shots |
| 3:2 | Classic | Camera prints |
| 4:3 | Four Thirds | Compact cameras |
| 9:16 | Story | Phone screens |
| 16:9 | Widescreen | Screens |
| 2.39:1 | Cinema | Film scope |

### Custom shapes

You can also type your own width and height in any units (7 and 5, or 2.39 and 1). To stop the crop turning into a thin sliver:

- each side must be between 0.1 and 100;
- the long side may be at most 10 times the short side.

Shapes are shown with up to two decimals (2.39:1, 7:5). `AspectRatio.fit(width, height)` finds the largest rectangle of the shape that fits inside an area, centred, and returns it as x, y, width and height. How custom shapes are saved is in [Scene files](scene-files.md#camera).

## Composition guides

The **Guides** button in the top bar draws one composition guide over the crop, as Lightroom's crop overlays do. Guides help place the subject; they never appear in exports.

| Guide | What it shows | Use it to |
|---|---|---|
| Rule of thirds | Lines a third and two thirds across and up | Put the subject or the horizon on a line or a crossing |
| Golden ratio | The same, at 0.382 and 0.618 (the golden ratio, 1.618…) | A calmer, more centred version of thirds |
| Diagonals | Corner to corner | Line up leading lines and diagonal subjects |
| Golden triangles | One diagonal, and lines from the other two corners meeting it at right angles | Place diagonal subjects along a line and the point of interest where the lines meet |
| Centre cross | The middle | Symmetric, centred shots, such as product photos |
| Golden spiral | Quarter circles in ever smaller golden squares | Lead the eye in to the point where the spiral ends |

The golden triangles and spiral have a direction: **Turn to the next corner** in the menu points them at each corner in turn. The spiral is drawn along the crop's long side and stretched to fit it, as photo editors do. **G** hides the guide and brings the same one back.

In code, `CompositionGuide.lines(turn, aspect)` gives each guide as straight pieces in a unit square, which `FramingOverlay` stretches over the crop as thin turned panels. The golden triangles are worked out on the crop's real shape, so their lines meet the diagonal at right angles on screen.

## Backdrop cropping

A backdrop picture is cropped to cover the view without stretching, like "cover" on a phone wallpaper, and is re-cropped whenever the view changes shape.

## Studio sweep

A sweep is the seamless paper roll of a real studio: the floor curves up into the back wall with no corner, so the background has no visible line. A 3D set can be moved up to 10 m, turned, and scaled from 0.1 to 5 times.

## Quality setting

The Low / Medium / High setting trades how good the live preview looks against how hard the graphics chip works. Low suits laptops with built-in graphics; High suits gaming PCs.

| Quality | Shadow picture size | Smooth shadow edges | Edge smoothing (FXAA) |
|---|---|---|---|
| Low | 1024 px | No | No |
| Medium (default) | 2048 px | Yes | Yes |
| High | 4096 px | Yes | Yes |

Exports always use High. Every shadow is rebuilt when the setting changes, because jMonkeyEngine only lets you choose the shadow picture size when a shadow is created.

**Shadows** (on or off, in the launch window and on the Settings page) switches every light's shadow off in the live preview, so no shadow pictures are drawn at all: the biggest saving on weak graphics. Exports turn them back on for the picture. Lights that never cast shadows, such as reflectors and the fill of a setup, are not affected.
