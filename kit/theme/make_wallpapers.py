"""Warm, grainy, analog-film wallpapers drawn in code (CC0). Usage: analog_wallpapers.py <out dir>"""
import os
import random
import sys

from PIL import Image, ImageChops, ImageDraw, ImageFilter

W, H = 1920, 1080
# name: (base dark, base mid, [light-leak colours])
PALETTES = {
    "01-amber-dusk": ((18, 10, 6), (58, 30, 14), [(214, 120, 40), (240, 168, 80), (150, 60, 25)]),
    "02-oxblood": ((16, 6, 7), (60, 16, 18), [(170, 40, 35), (220, 110, 60), (110, 20, 30)]),
    "03-tobacco": ((17, 12, 8), (52, 36, 22), [(176, 118, 62), (210, 160, 96), (120, 74, 38)]),
    "04-rust": ((19, 9, 5), (66, 26, 12), [(200, 84, 34), (236, 140, 70), (140, 48, 20)]),
    "05-golden-olive": ((13, 12, 6), (44, 40, 18), [(190, 150, 60), (226, 190, 110), (110, 100, 40)]),
    "06-sepia": ((16, 12, 10), (56, 42, 32), [(186, 140, 100), (226, 190, 150), (120, 88, 64)]),
}


def gradient(dark, mid):
    """Diagonal gradient, darker at the bottom where the tiles sit."""
    g = Image.new("RGB", (W, H))
    px = g.load()
    for y in range(H):
        for x in range(0, W, 4):
            t = max(0.0, min(1.0, 0.65 * (1 - y / H) + 0.35 * (x / W)))
            c = tuple(int(dark[i] + (mid[i] - dark[i]) * t) for i in range(3))
            for dx in range(4):
                if x + dx < W:
                    px[x + dx, y] = c
    return g


def light_leaks(colours, rnd):
    layer = Image.new("RGB", (W, H), (0, 0, 0))
    d = ImageDraw.Draw(layer)
    for i in range(5):
        c = colours[i % len(colours)]
        r = rnd.randint(260, 620)
        # leaks enter from the top and the edges, like a film camera's light leak
        cx = rnd.choice([rnd.randint(-200, 500), rnd.randint(1400, 2100), rnd.randint(500, 1400)])
        cy = rnd.randint(-250, 520)
        k = rnd.uniform(0.35, 0.7)
        d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=tuple(int(v * k) for v in c))
    return layer.filter(ImageFilter.GaussianBlur(220))


def vignette():
    m = Image.new("L", (W, H), 0)
    ImageDraw.Draw(m).ellipse((-W * 0.15, -H * 0.35, W * 1.15, H * 1.25), fill=255)
    return m.filter(ImageFilter.GaussianBlur(260))


def grain(amount, seed):
    random.seed(seed)
    n = Image.effect_noise((W, H), 64).convert("L")       # gaussian luminance noise around 128
    fine = n.filter(ImageFilter.GaussianBlur(0.6))         # film grain is soft, not digital salt-and-pepper
    return Image.merge("RGB", (fine, fine, fine)), amount


def make(name, pal, out):
    dark, mid, leaks = pal
    rnd = random.Random(name)
    img = gradient(dark, mid)
    img = ImageChops.screen(img, light_leaks(leaks, rnd))
    # halation: a soft warm bloom of the brightest parts
    bloom = img.filter(ImageFilter.GaussianBlur(40)).point(lambda v: max(0, v - 30))
    img = ImageChops.add(img, bloom, scale=2.2)
    # vignette towards near-black
    img = Image.composite(img, Image.new("RGB", (W, H), dark), vignette())
    # grain: overlay-ish blend around mid grey
    g, amt = grain(0.11, name)
    img = Image.blend(img, ImageChops.overlay(img, g), amt * 3)
    # keep the top-left (clock) and lower half calm and dark for white text
    img = img.point(lambda v: int(v * 0.92))
    img.save(os.path.join(out, name + ".jpg"), quality=92, subsampling=0)


if __name__ == "__main__":
    out = sys.argv[1]
    os.makedirs(out, exist_ok=True)
    for name, pal in PALETTES.items():
        make(name, pal, out)
        print("wrote", name)
