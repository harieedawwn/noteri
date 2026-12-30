#!/usr/bin/env python3
"""Pictures of the launcher's widget picker, from the real widgets: python3 tools/widget_previews.py <folder with pv_*.png>
(the PNGs come from P41WidgetTest pickerDay/pickerNight; see CLAUDE.md "Look loop")."""
import sys, pathlib
from PIL import Image, ImageDraw
src = pathlib.Path(sys.argv[1]); res = pathlib.Path(__file__).parent.parent / 'app/src/main/res'
for f in sorted(src.glob('pv_*.png')):
    night = f.stem.endswith('_night'); name = f.stem.removesuffix('_night')
    d = res / ('drawable-night-nodpi' if night else 'drawable-nodpi'); d.mkdir(exist_ok=True)
    im = Image.open(f).convert('RGBA')
    # The test draws on a light window: cut that window away from the rounded corners.
    if name == 'pv_folder':
        for c in ((0, 0), (im.width - 1, 0), (0, im.height - 1), (im.width - 1, im.height - 1)): ImageDraw.floodfill(im, c, (0, 0, 0, 0), thresh=24)
    else:
        m = Image.new('L', (im.width * 2, im.height * 2), 0); ImageDraw.Draw(m).rounded_rectangle((0, 0, m.width - 1, m.height - 1), 24 * 3 * 2, 255)
        im.putalpha(m.resize(im.size, Image.LANCZOS))
    im.thumbnail((720, 720), Image.LANCZOS)
    im.save(d / f'widget_{name}.webp', quality=88, method=6); print(d.name, name, im.size)
