#!/usr/bin/env python3
"""The drawer's icon, in EQ Engine's colours (app/src/com/gen5w/drawer/Ui.java): a dark rounded
square with a panel pulled down from its top edge, holding three round shortcut icons, and the
panel's handle below them.

Written at 192 x 192 for NEMESIS (descriptor 1.2 `favicon`; NEMESIS Manager decodes it down to about
96 px) and, with --app <res dir>, as the app's launcher icon in mdpi/hdpi/xhdpi sizes.
Drawn 4x larger and scaled down, for smooth edges.
With --hmgapi <dir>, also HMG-API's four menu-tile pictures (icon, icon_night, icon_disabled, icon_disabled_night).
Usage: make_favicon.py <out.png> [--app <app/res>] [--hmgapi <dir>]
"""
import os
import sys
from PIL import Image, ImageDraw

SS = 4
SURFACE = (24, 29, 36)
OUTLINE = (52, 61, 73)
PANEL = (43, 50, 61)
PRIMARY = (79, 195, 247)
HANDLE = (156, 166, 178)
# three of the stand-in colours (Letter.COLORS): orange, blue, green
DOTS = [(239, 108, 0), (30, 136, 229), (56, 142, 60)]
WHITE = (255, 255, 255)


def draw(size):
    w = size * SS
    im = Image.new("RGBA", (w, w), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    pad = int(w * 0.04)
    d.rounded_rectangle([pad, pad, w - pad, w - pad], radius=int(w * 0.20), fill=SURFACE, outline=OUTLINE,
                        width=max(1, int(w * 0.012)))
    # the panel, pulled down from the top edge
    top, bottom = pad, int(w * 0.66)
    left, right = int(w * 0.12), int(w * 0.88)
    d.rounded_rectangle([left, top - int(w * 0.1), right, bottom], radius=int(w * 0.10), fill=PANEL)
    # three round shortcuts
    r = int(w * 0.095)
    cy = int(w * 0.36)
    for i, col in enumerate(DOTS):
        cx = int(w * (0.30 + 0.20 * i))
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=col)
    # the handle
    hw, hh = int(w * 0.16), max(2, int(w * 0.028))
    hy = int(w * 0.56)
    d.rounded_rectangle([w // 2 - hw, hy - hh, w // 2 + hw, hy + hh], radius=hh, fill=HANDLE)
    # the finger's pull: an arrow below the panel
    ax, ay0, ay1 = w // 2, int(w * 0.72), int(w * 0.86)
    lw = max(2, int(w * 0.035))
    d.line([ax, ay0, ax, ay1], fill=PRIMARY, width=lw)
    a = int(w * 0.06)
    d.line([ax - a, ay1 - a, ax, ay1], fill=PRIMARY, width=lw)
    d.line([ax + a, ay1 - a, ax, ay1], fill=PRIMARY, width=lw)
    return im.resize((size, size), Image.LANCZOS)


TILE, GLYPH = 99, 58
# HMG-API's menu tiles in the stock style (its docs/mod-reference.md and tools/mkicon.sh): a shape on a
# transparent 99 x 99 tile, filled with a four-corner gradient across the shape's own box (top left,
# top right, bottom left, bottom right), and a flat grey, faint, for "disabled"
DAY = ["#23e4c5", "#32b6ba", "#758cd7", "#8763cc"]
NIGHT = ["#2ab8aa", "#2d9aa3", "#4c61b4", "#4d3fae"]
GREY = "#62797f"


def glyph_mask():
    """The drawer as one shape: a panel hanging from the top with three round shortcuts and a handle cut
    out of it, and an arrow below it. White is the shape; 99 x 99, the shape GLYPH px across, centred."""
    w = GLYPH * SS
    m = Image.new("L", (w, w), 0)
    d = ImageDraw.Draw(m)
    d.rounded_rectangle([0, 0, w - 1, int(w * 0.60)], radius=int(w * 0.13), fill=255)
    r = int(w * 0.105)
    for i in range(3):
        cx, cy = int(w * (0.21 + 0.29 * i)), int(w * 0.27)
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=0)
    hw, hh = int(w * 0.17), int(w * 0.03)
    d.rounded_rectangle([w // 2 - hw, int(w * 0.49) - hh, w // 2 + hw, int(w * 0.49) + hh], radius=hh, fill=0)
    lw = int(w * 0.10)
    ax, ay0, ay1 = w // 2, int(w * 0.68), w - lw // 2 - 1
    d.line([ax, ay0, ax, ay1 - lw // 3], fill=255, width=lw)
    a = int(w * 0.17)
    d.polygon([(ax - a, ay1 - a), (ax + a, ay1 - a), (ax, ay1)], fill=255)
    m = m.resize((GLYPH, GLYPH), Image.LANCZOS)
    tile = Image.new("L", (TILE, TILE), 0)
    off = (TILE - GLYPH) // 2
    tile.paste(m, (off, off))
    return tile


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))


def gradient_tile(mask, corners):
    box = mask.point(lambda v: 255 if v >= 128 else 0).getbbox()
    x0, y0, x1, y1 = box[0], box[1], box[2] - 1, box[3] - 1
    tl, tr, bl, br = [rgb(c) for c in corners]
    im = Image.new("RGBA", (TILE, TILE), (0, 0, 0, 0))
    px, mk = im.load(), mask.load()
    for y in range(TILE):
        v = min(1.0, max(0.0, (y - y0) / float(max(1, y1 - y0))))
        for x in range(TILE):
            a = mk[x, y]
            if not a:
                continue
            u = min(1.0, max(0.0, (x - x0) / float(max(1, x1 - x0))))
            c = [round((1 - u) * (1 - v) * tl[k] + u * (1 - v) * tr[k] + (1 - u) * v * bl[k] + u * v * br[k]) for k in range(3)]
            px[x, y] = (c[0], c[1], c[2], a)
    return im


def flat_tile(mask, opacity):
    im = Image.new("RGBA", (TILE, TILE), rgb(GREY) + (0,))
    im.putalpha(mask.point(lambda v: int(round(v * opacity))))
    return im


def hmgapi_icons(out):
    os.makedirs(out, exist_ok=True)
    m = glyph_mask()
    gradient_tile(m, DAY).save(os.path.join(out, "icon.png"), optimize=True)
    gradient_tile(m, NIGHT).save(os.path.join(out, "icon_night.png"), optimize=True)
    flat_tile(m, 0.2).save(os.path.join(out, "icon_disabled.png"), optimize=True)
    flat_tile(m, 0.4).save(os.path.join(out, "icon_disabled_night.png"), optimize=True)


def main():
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    draw(192).save(sys.argv[1], optimize=True)
    if "--app" in sys.argv:
        res = sys.argv[sys.argv.index("--app") + 1]
        for folder, px in (("drawable-mdpi", 48), ("drawable-hdpi", 72), ("drawable-xhdpi", 96)):
            os.makedirs(os.path.join(res, folder), exist_ok=True)
            draw(px).save(os.path.join(res, folder, "ic_launcher.png"), optimize=True)
    if "--hmgapi" in sys.argv:
        hmgapi_icons(sys.argv[sys.argv.index("--hmgapi") + 1])


if __name__ == "__main__":
    main()
