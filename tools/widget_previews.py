#!/usr/bin/env python3
"""Pictures of the launcher's widget picker, from the real widgets: python3 tools/widget_previews.py <folder with pv_*.png>
(the PNGs come from P41WidgetTest pickerDay/pickerNight; see CLAUDE.md "Look loop")."""
import sys, pathlib
from PIL import Image
src = pathlib.Path(sys.argv[1]); res = pathlib.Path(__file__).parent.parent / 'app/src/main/res'
for f in sorted(src.glob('pv_*.png')):
    night = f.stem.endswith('_night'); name = f.stem.removesuffix('_night')
    d = res / ('drawable-night-nodpi' if night else 'drawable-nodpi'); d.mkdir(exist_ok=True)
    im = Image.open(f).convert('RGBA'); im.thumbnail((720, 720), Image.LANCZOS)
    im.save(d / f'widget_{name}.webp', quality=88, method=6); print(d.name, name, im.size)
