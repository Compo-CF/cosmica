"""Cosmica Comet Chase In-App Event media (CHALLENGE, Feb 15 - Mar 17 2027, the third Seasonal Trail).

Same specs and layout rules as cosmica_event_art_binary.py (card 16:9, details 9:16, rendered at 2x,
no headline, dark bottom for Apple's overlay). The idea: a bright comet streaking across the sky,
its teal-and-gold tail behind it, with five waypoints (the five goals) racing after it.

Writes full-res PNGs to P:\\digital products\\Cosmica In-App Event Comet Chase, upload copies next to
event-comet/event.json, and previews.
"""
import math, os, random
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

from cosmica_store_art import add_light, background, finish, sparkle, stars

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = r"P:\digital products\Cosmica In-App Event Comet Chase"
SPEC_DIR = os.path.join(HERE, "event-comet")
TEAL = np.array([110, 245, 220], np.float32)
GOLD = np.array([255, 170, 80], np.float32)


def star(base, cx, cy, R, col, strength=1.0):
    H, W = base.shape[:2]
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    d = np.sqrt((xx - cx) ** 2 + (yy - cy) ** 2) / R
    base += np.exp(-d ** 2 * 0.5)[:, :, None] * col * 0.45 * strength
    base += np.exp(-d ** 2 * 4)[:, :, None] * col * 0.9 * strength
    base += np.exp(-d ** 2 * 18)[:, :, None] * np.array([255, 245, 250], np.float32) * 1.1 * strength


def bottom_fade(base, start, strength):
    H = base.shape[0]
    y = np.linspace(0, 1, H, dtype=np.float32)
    k = np.clip((y - start) / (1 - start), 0, 1) ** 1.4 * strength
    base *= (1 - k)[:, None, None]


def cool(base):
    """Push the night toward deep teal at the top, indigo below."""
    H = base.shape[0]
    y = np.linspace(0, 1, H, dtype=np.float32)[:, None, None]
    tint = np.array([6, 30, 36], np.float32) * (1 - y) + np.array([6, 4, 22], np.float32) * y
    base[:] = base * 0.7 + tint * 0.8


def comet(base, hx, hy, ang, length, width):
    """Comet head at (hx, hy); the tail fans out along angle ang (radians), teal ion tail + gold dust tail."""
    H, W = base.shape[:2]
    for col, spread, k in (((120, 250, 225), 0.0, 1.0), ((255, 175, 90), 0.10, 0.75)):
        layer = Image.new("RGB", (W, H))
        d = ImageDraw.Draw(layer)
        a = ang + spread
        for i in range(60):
            t = i / 60
            x = hx + math.cos(a) * length * t
            y = hy + math.sin(a) * length * t + (spread * length * 0.6) * t * t
            r = width * (0.35 + 1.6 * t)
            c = tuple(int(v * (1 - t) ** 1.3) for v in col)
            d.ellipse([x - r, y - r, x + r, y + r], fill=c)
        layer = layer.filter(ImageFilter.GaussianBlur(width * 0.6))
        add_light(base, layer, ((0, 0.9 * k), (int(width), 0.8 * k), (int(width * 4), 0.5 * k)))
    star(base, hx, hy, width * 1.6, np.array([200, 255, 240], np.float32), 1.3)


def waypoint(base, x, y, r, k):
    H, W = base.shape[:2]
    layer = Image.new("RGB", (W, H))
    d = ImageDraw.Draw(layer)
    d.ellipse([x - r * 0.5, y - r * 0.5, x + r * 0.5, y + r * 0.5], fill=(150, 250, 230))
    sparkle(d, x, y, r * 1.2, (255, 235, 200))
    add_light(base, layer, ((0, 0.9 * k), (int(r / 3), 1.0 * k), (int(r), 0.6 * k)))


def path(base, pts, sizes):
    H, W = base.shape[:2]
    lay = Image.new("RGB", (W, H))
    pd = ImageDraw.Draw(lay)
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        for i in range(1, 14):
            t = i / 14
            x, y = x0 + (x1 - x0) * t, y0 + (y1 - y0) * t
            r = 5 + 3 * t
            pd.ellipse([x - r, y - r, x + r, y + r], fill=(150, 225, 215))
    add_light(base, lay, ((0, 0.7), (10, 0.8)))
    for i, ((x, y), r) in enumerate(zip(pts, sizes)):
        waypoint(base, x, y, r, 0.65 + 0.35 * i / (len(pts) - 1))


def card(path_out):
    W, H = 3840, 2160
    base = background(W, H, 91)
    cool(base)
    add_light(base, stars(W, H, 1300, 51, big=16, avoid=(400, 300, 3500, 1700)), ((0, 0.9), (3, 0.5)))
    comet(base, W * 0.80, H * 0.24, math.radians(200), W * 0.55, 34)
    pts = [(W * 0.10, H * 0.72), (W * 0.21, H * 0.62), (W * 0.33, H * 0.66), (W * 0.44, H * 0.54), (W * 0.56, H * 0.47)]
    path(base, pts, (34, 40, 46, 52, 60))
    bottom_fade(base, 0.72, 0.85)
    return finish(base, path_out)


def details(path_out):
    W, H = 2160, 3840
    base = background(W, H, 93)
    cool(base)
    add_light(base, stars(W, H, 1400, 53, big=18, avoid=(150, 300, 2010, 2900)), ((0, 0.9), (3, 0.5)))
    comet(base, W * 0.74, H * 0.17, math.radians(215), W * 0.95, 36)
    pts = [(W * 0.30, H * 0.71), (W * 0.66, H * 0.645), (W * 0.36, H * 0.575), (W * 0.62, H * 0.505), (W * 0.5, H * 0.43)]
    path(base, pts, (38, 44, 50, 56, 62))
    bottom_fade(base, 0.70, 0.88)
    return finish(base, path_out)


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    os.makedirs(SPEC_DIR, exist_ok=True)
    prev = os.path.join(HERE, "previews")
    os.makedirs(prev, exist_ok=True)
    jobs = ((card, "event-card-16x9.png", "comet_card_1920x1080.png", (1920, 1080)),
            (details, "event-details-9x16.png", "comet_details_1080x1920.png", (1080, 1920)))
    for fn, full, upload, size in jobs:
        im = fn(os.path.join(OUT, full))
        im.resize(size, Image.LANCZOS).save(os.path.join(SPEC_DIR, upload), optimize=True)
        im.resize((im.width // 3, im.height // 3)).save(
            os.path.join(prev, "comet-" + full.replace(".png", ".jpg")), quality=85)
    print("done")
