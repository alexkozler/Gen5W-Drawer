#!/usr/bin/env python3
"""The drawer's icon: the car's wide screen, lit, with the drawer pulled down from its top edge inside
it (three round shortcuts and the drawer's handle), on a dark rounded square. The colours are EQ
Engine's (app/src/com/gen5w/drawer/Ui.java): the drawer as it looks in the car, the screen in the
accent blue.

Written at 192 x 192 for NEMESIS (descriptor 1.2 `favicon`, also the icon of NEMESIS 1.17.3's
launcher shortcuts) and, with --app <res dir>, as the app's launcher icon in mdpi/hdpi/xhdpi sizes.
Drawn 4x larger and scaled down, for smooth edges.
With --hmgapi <dir>, also HMG-API's four menu-tile pictures (icon, icon_night, icon_disabled,
icon_disabled_night): the same picture as one shape.
Usage: make_favicon.py <out.png> [--app <app/res>] [--hmgapi <dir>]
"""
import os
import sys
from PIL import Image, ImageDraw, ImageFilter

SS = 4
SQUARE_TOP, SQUARE_BOTTOM = (30, 37, 47), (15, 19, 25)
RIM = (58, 68, 82)
BEZEL = (8, 10, 14)
GLASS_TOP, GLASS_BOTTOM = (41, 121, 196), (79, 195, 247)
PANEL = (36, 43, 53)
HANDLE = (156, 166, 178)
# three of the stand-in colours (Letter.COLORS): orange, blue, green
DOTS = [(239, 108, 0), (30, 136, 229), (67, 160, 71)]


def vgrad(size, top, bottom):
    w, h = size
    g = Image.new("RGBA", (1, h))
    for y in range(h):
        t = y / float(max(1, h - 1))
        g.putpixel((0, y), tuple(int(round(top[k] + (bottom[k] - top[k]) * t)) for k in range(3)) + (255,))
    return g.resize((w, h))


def rounded_mask(size, box, r):
    m = Image.new("L", size, 0)
    ImageDraw.Draw(m).rounded_rectangle(box, radius=r, fill=255)
    return m


def draw(size):
    w = size * SS
    im = Image.new("RGBA", (w, w), (0, 0, 0, 0))
    # the icon's own square
    pad = int(w * 0.03)
    sq = [pad, pad, w - pad - 1, w - pad - 1]
    im.paste(vgrad((w, w), SQUARE_TOP, SQUARE_BOTTOM), (0, 0), rounded_mask((w, w), sq, int(w * 0.22)))
    d = ImageDraw.Draw(im)
    d.rounded_rectangle(sq, radius=int(w * 0.22), outline=RIM, width=max(1, int(w * 0.012)))
    # the screen: its bezel, then the glass inside it
    sx0, sx1, sy0, sy1 = int(w * 0.07), int(w * 0.93), int(w * 0.27), int(w * 0.73)
    d.rounded_rectangle([sx0, sy0, sx1, sy1], radius=int(w * 0.07), fill=BEZEL, outline=RIM, width=max(1, int(w * 0.01)))
    b = int(w * 0.035)
    gx0, gy0, gx1, gy1 = sx0 + b, sy0 + b, sx1 - b, sy1 - b
    glass = Image.new("RGBA", (w, w))
    glass.paste(vgrad((gx1 - gx0, gy1 - gy0), GLASS_TOP, GLASS_BOTTOM), (gx0, gy0))
    # the drawer, down from the glass's top edge, and its shadow on the glass
    dx0, dx1 = int(w * 0.27), int(w * 0.73)
    dy0, dy1 = gy0 - int(w * 0.05), gy0 + int(w * 0.235)
    dr = int(w * 0.05)
    shadow = Image.new("L", (w, w), 0)
    ImageDraw.Draw(shadow).rounded_rectangle([dx0, dy0, dx1, dy1 + int(w * 0.02)], radius=dr, fill=150)
    glass.paste((0, 0, 0, 255), (0, 0), shadow.filter(ImageFilter.GaussianBlur(w * 0.02)))
    gd = ImageDraw.Draw(glass)
    gd.rounded_rectangle([dx0, dy0, dx1, dy1], radius=dr, fill=PANEL)
    r = int(w * 0.042)
    cy = gy0 + int(w * 0.095)
    for i, col in enumerate(DOTS):
        cx = int(w * (0.375 + 0.125 * i))
        gd.ellipse([cx - r, cy - r, cx + r, cy + r], fill=col)
    hw, hh = int(w * 0.07), max(2, int(w * 0.014))
    hy = dy1 - int(w * 0.05)
    gd.rounded_rectangle([w // 2 - hw, hy - hh, w // 2 + hw, hy + hh], radius=hh, fill=HANDLE)
    im.paste(glass, (0, 0), rounded_mask((w, w), [gx0, gy0, gx1, gy1], int(w * 0.04)))
    return im.resize((size, size), Image.LANCZOS)


TILE, GLYPH = 99, 58
# HMG-API's menu tiles in the stock style (its docs/mod-reference.md and tools/mkicon.sh): a shape on a
# transparent 99 x 99 tile, filled with a four-corner gradient across the shape's own box (top left,
# top right, bottom left, bottom right), and a flat grey, faint, for "disabled"
DAY = ["#23e4c5", "#32b6ba", "#758cd7", "#8763cc"]
NIGHT = ["#2ab8aa", "#2d9aa3", "#4c61b4", "#4d3fae"]
GREY = "#62797f"


def glyph_mask():
    """The icon as one shape: the screen as an outline, and the drawer hanging from its top edge with
    three round shortcuts and the handle cut out of it. White is the shape; 99 x 99, the shape GLYPH
    px across, centred."""
    w = GLYPH * SS
    m = Image.new("L", (w, w), 0)
    d = ImageDraw.Draw(m)
    y0, y1 = int(w * 0.19), int(w * 0.81)
    t = int(w * 0.085)
    d.rounded_rectangle([0, y0, w - 1, y1], radius=int(w * 0.14), fill=255)
    d.rounded_rectangle([t, y0 + t, w - 1 - t, y1 - t], radius=int(w * 0.07), fill=0)
    dx0, dx1 = int(w * 0.25), int(w * 0.75)
    dy1 = y0 + t + int(w * 0.27)
    d.rounded_rectangle([dx0, y0, dx1, dy1], radius=int(w * 0.07), fill=255)
    r = int(w * 0.052)
    cy = y0 + t + int(w * 0.115)
    for i in range(3):
        cx = int(w * (0.355 + 0.145 * i))
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=0)
    hw, hh = int(w * 0.09), int(w * 0.022)
    hy = dy1 - int(w * 0.07)
    d.rounded_rectangle([w // 2 - hw, hy - hh, w // 2 + hw, hy + hh], radius=hh, fill=0)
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
