"""Cosmica App Store screenshots, 4.0 holiday set (4.0.10, 2026-12-10).

Same frame as the 3.3 set (cosmica_screenshots.py: purple starfield, white headline, lavender subhead,
glowing rounded game screen). Raw captures are native 1320x2868 from the iPhone Pro Max simulator, taken by
the `store-shots-410` branch workflow (demo save, clock inside the Winter Solstice Trail window, 9:41 status bar);
they are published to the `store-shots-out` branch. Captions name only features that are live in 4.0.x; no prices.

Usage: python cosmica_screenshots_40.py   (writes OUT/6.9in and OUT/6.5in)
"""
import os
import cosmica_screenshots as base

base.RAW = r"P:\digital products\Cosmica App Store 4.0.10\raw"
base.OUT = OUT = r"P:\digital products\Cosmica App Store 4.0.10"

# (output name, raw file, crop in raw pixels (tab bar cropped off), headline, subhead)
FRAMES = [
    ("01-no-ceiling", "s01-observatory.png", (0, 180, 1320, 2590),
     "A universe with no ceiling", "Tap, idle and climb past 1e308"),
    ("02-seasonal-trails", "s02-trail.png", (0, 180, 1320, 2600),
     "Seasonal Trails", "Limited-time goals and event-only orbs"),
    ("03-omniverse", "s20-omniverse.png", (0, 160, 1320, 2590),
     "Collapse the Omniverse", "Echoes multiply everything you earn"),
    ("04-rifts", "s22-rifts.png", (0, 160, 1320, 2590),
     "Rifts: one rule per run", "Beat the goal, keep the reward forever"),
    ("05-big-bang", "s05-bigbang.png", (0, 330, 1320, 2440),
     "Big Bang.\nCome back stronger.", "Trade your universe for permanent power"),
    ("06-multiverse", "s1x-multiverse.png", (0, 160, 1320, 2590),
     "Layers beyond layers", "True Cosmos, Multiverse, Omniverse"),
    ("07-cosmic-tree", "s1x-cosmic-tree.png", (0, 160, 1320, 2590),
     "Grow the Cosmic Tree", "Stellar ranks multiply forever"),
]

if __name__ == "__main__":
    for folder in ("6.9in", "6.5in"):
        os.makedirs(os.path.join(OUT, folder), exist_ok=True)
    for i, (name, raw, crop, head, sub) in enumerate(FRAMES):
        big = base.render(raw, crop, head, sub, seed=i + 40)
        assert big.size == (1320, 2868) and big.mode == "RGB"
        big.save(os.path.join(OUT, "6.9in", name + ".png"))
        small = base.to_65(big)
        assert small.size == (1284, 2778)
        small.save(os.path.join(OUT, "6.5in", name + ".png"))
        print("wrote", name)
