# Look: Noteri blue and the ink desk

## Noteri blue
Ink still wet in the bottle: OKLCH 0.42 0.19 268. Deeper and less electric than a link blue, not yet violet.

| Tone | Accent | On accent |
|---|---|---|
| Sáng | `#243BB2` (`SignatureBlue`) | `#FFFFFF` |
| Dịu | `#B9CDFF` | near-black ink |
| Tối | `#93B0FE` | `#0E1430` |

The ink itself has two pigments: near the drop it is blue-violet, at the drying line turquoise.

## The desk
The library, folders, search, calendar, settings and permissions stand on a sheet with one ink wash bleeding in from the top right corner:
nested drying rims, dense pigment near the drop, clean paper on the left and below. The left edge and the bottom stay empty so titles and
covers lead. No motion. The editor, text documents and calibration keep the plain colour: nothing lies behind writing.

- Art: `assets-src/desk/ink.py` → `res/drawable-nodpi/desk_ink.webp`, two grey masks (edge above, core below), 720×1200 each.
- `DeskInk.of(accent, tone, level)` derives both pigments from the current accent in OKLCH. `turn()` sends the edge pigment to the nearest
  light hue (turquoise for cool accents, yellow for warm ones), at most 48°. Every palette and the pure-hue slider get their own ink.
- `NoteriColors.on(ink)`: `ink2` keeps its plain-desk contrast on the densest ink (in Dịu it may at most reach the main text colour), accent and
  danger keep 4.5:1, `surface2` leans to the ink hue. Main text gives up surplus; on the densest ink it still has
  about 10:1 / 8:1 (Sáng Nhẹ / Rõ), 6.7:1 / 5.6:1 (Dịu), 12.6:1 / 10:1 (Tối).
- `DeskInk.PEAKS` are the corners of the mask values that occur together; update them when the art changes (`P42LookTest` compares).

## Drawing
- `Desk { }` paints the ground once; a desk inside a desk paints nothing, so home pages and settings pages move over one still picture.
- `Modifier.deskFill()` fills a bar over scrolling content with the piece of desk behind it. `LocalDeskShift` corrects it while a home page slides.
- `deskField()` is the fill of fields and chips that stand directly on the desk.
- `DeskArt.warm` runs while the splash is up: decodes the masks and mixes one opaque, dithered 720×1200 picture for the look. A frame then costs one
  colour fill and one texture. After a colour change the two masks are tinted by the GPU until the new picture is ready (250 ms after the last change).

## Setting
Giao diện > Nền: Phẳng, Nhẹ (default), Rõ, as three live previews in the current palette. Stored in `AppPrefs.desk` (0..2), in backups as `desk`,
found in the settings search. The old line, grid, dot and hatch patterns of the palettes are gone.
