"""Draw Valime's mark and everything built on it.

The design: a "V" of two thick rounded strokes, the right one laid over the left with a soft
shadow, a play triangle cut where they meet, and a gold five-point star off the V's right tip. The
V takes the accent colour (one icon per accent preset, see IconVariants.kt); the star stays gold.
The wordmark is "Valime" in Nunito ExtraBold with the star for the dot of its i.

Everything is drawn here from one geometry, with Pillow, so a tweak is one edit and a re-run:

    python scripts/generate_brand_art.py

Outputs (file names keep their old "valime_" prefix so no layout or manifest has to change):
    app/src/main/res/drawable/valime_launcher.png              default adaptive foreground
    app/src/main/res/mipmap-*/ic_launcher{,_round}.png          default pre-Oreo icons
    app/src/mobile/res/drawable-nodpi/valime_launcher_<accent>.png   per-accent foregrounds
    app/src/mobile/res/mipmap-*/ic_launcher{,_round}_<accent>.png      per-accent pre-Oreo icons
    app/src/mobile/res/mipmap-anydpi-v26/ic_launcher{,_round}_<accent>.xml
    app/src/main/res/drawable/ic_launcher_foreground.xml        themed (monochrome) icon
    app/src/main/res/drawable-nodpi/valime_header_wordmark.png      wordmark letters (tinted in app)
    app/src/main/res/drawable-nodpi/valime_header_wordmark_star.png the wordmark's star (kept gold)
    app/src/main/res/drawable-nodpi/tv_banner_art.png           Android TV banner
    app/src/tv/res/drawable-nodpi/tv_launcher_icon.png          Fire TV icon
    valime-logo.png                                            repository logo, Discord's source

Nunito is under the SIL Open Font License; the font and its licence sit in scripts/fonts/.
"""

from __future__ import annotations

import math
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "app" / "src"
RES = SRC / "main" / "res"
MOBILE = SRC / "mobile" / "res"
FONT = Path(__file__).resolve().parent / "fonts" / "Nunito[wght].ttf"
DOTLESS_I = chr(0x131)

SS = 4  # supersampling
BACKGROUND = (17, 17, 21)
BRAND = 0xE11D48  # the design's rose red: the default icon
STAR_LIGHT, STAR = (253, 230, 138), (250, 204, 21)
TEXT = (245, 243, 240)

# Keys mirror ThemeAccent in ThemeSettings.kt; "monochrome" is Midnight's black and white.
ACCENTS = {
    "monochrome": 0xE4E4E7,
    "purple": 0x8B5CF6,
    "neon_green": 0x39FF14,
    "blood_red": 0xD1102B,
    "ocean_blue": 0x3B82F6,
    "cyan": 0x22D3EE,
    "sakura_pink": 0xF472B6,
    "sunset_orange": 0xF97316,
    "gold": 0xFACC15,
    "emerald": 0x10B981,
}
DENSITIES = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}

# ---- geometry, in the design's 1024 space -------------------------------------------------------
V_LEFT, V_BOTTOM, V_RIGHT = (360.0, 378.0), (500.0, 714.0), (640.0, 378.0)
V_WIDTH = 112.0
PLAY = [(482.0, 602.0), (482.0, 670.0), (540.0, 636.0)]
PLAY_SCALE = 1.35  # larger than drawn, so it survives at launcher sizes
STAR_CENTRE, STAR_RADIUS, STAR_INNER, STAR_TILT = (694.0, 296.0), 52.0, 0.5, -76.0
# Everything is fitted inside this radius of the canvas centre: an adaptive icon shows only the
# middle 72 of its 108 units, and a circular mask leaves a 33-unit radius of that (313 px here).
SAFE_RADIUS = 296.0


def _star_points(cx: float, cy: float, r: float) -> list[tuple[float, float]]:
    points = []
    for i in range(10):
        radius = r if i % 2 == 0 else r * STAR_INNER
        angle = math.radians(STAR_TILT + i * 36)
        points.append((cx + radius * math.cos(angle), cy + radius * math.sin(angle)))
    return points


def _fit():
    """Scale and offset that put the whole mark inside SAFE_RADIUS of the centre."""
    extremes = list(_star_points(*STAR_CENTRE, STAR_RADIUS + 7))
    r = V_WIDTH / 2
    for x, y in (V_LEFT, V_BOTTOM, V_RIGHT):
        for a in range(0, 360, 15):
            extremes.append((x + r * math.cos(math.radians(a)), y + r * math.sin(math.radians(a))))
    xs, ys = [p[0] for p in extremes], [p[1] for p in extremes]
    cx, cy = (min(xs) + max(xs)) / 2, (min(ys) + max(ys)) / 2
    reach = max(math.hypot(x - cx, y - cy) for x, y in extremes)
    return SAFE_RADIUS / reach, cx, cy


SCALE, CX, CY = _fit()


def _at(p, size):
    k = size / 1024
    return ((512 + (p[0] - CX) * SCALE) * k, (512 + (p[1] - CY) * SCALE) * k)


# ---- drawing helpers ----------------------------------------------------------------------------
def _hex(c: int):
    return ((c >> 16) & 255, (c >> 8) & 255, c & 255)


def _mix(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


def _stroke_mask(size, a, b, width):
    mask = Image.new("L", (size, size), 0)
    d = ImageDraw.Draw(mask)
    d.line([a, b], fill=255, width=round(width))
    for x, y in (a, b):
        d.ellipse((x - width / 2, y - width / 2, x + width / 2, y + width / 2), fill=255)
    return mask


def _rounded_polygon_mask(size, points, corner):
    """A polygon with its corners rounded by [corner] (the design's round-joined stroke)."""
    w, h = (size, size) if isinstance(size, int) else size
    mask = Image.new("L", (w, h), 0)
    d = ImageDraw.Draw(mask)
    d.polygon(points, fill=255)
    for i, p in enumerate(points):
        q = points[(i + 1) % len(points)]
        d.line([p, q], fill=255, width=max(1, round(corner * 2)))
        d.ellipse((p[0] - corner, p[1] - corner, p[0] + corner, p[1] + corner), fill=255)
    return mask


def _gradient(size, colour_at):
    """A smooth field: [colour_at](x, y) sampled on a coarse grid and scaled up."""
    w, h = (size, size) if isinstance(size, int) else size
    n = 128
    small = Image.new("RGB", (n, n))
    px = small.load()
    for j in range(n):
        for i in range(n):
            px[i, j] = colour_at((i + .5) * w / n, (j + .5) * h / n)
    return small.resize((w, h), Image.BILINEAR)


def _linear(size, a, b, ca, cb):
    ax, ay = a
    dx, dy = b[0] - ax, b[1] - ay
    length2 = dx * dx + dy * dy
    return _gradient(size, lambda x, y: _mix(ca, cb, max(0.0, min(1.0, ((x - ax) * dx + (y - ay) * dy) / length2))))


def _radial(size, centre, radius, ci, co):
    return _gradient(size, lambda x, y: _mix(ci, co, min(1.0, math.hypot(x - centre[0], y - centre[1]) / radius)))


def _paint(base: Image.Image, colour, mask: Image.Image, opacity: float = 1.0):
    layer = colour if isinstance(colour, Image.Image) else Image.new("RGB", base.size, colour)
    if opacity < 1:
        mask = mask.point(lambda v: round(v * opacity))
    base.paste(layer, (0, 0), mask)


def draw_mark(base: Image.Image, accent: int, glow: bool = True) -> None:
    """The mark on [base] (RGB, square), the V in [accent]."""
    size = base.size[0]
    k = size / 1024 * SCALE
    colour = _hex(accent)
    light, dark = _mix(colour, (255, 255, 255), .16), _mix(colour, (0, 0, 0), .16)
    shadow = _mix(colour, (0, 0, 0), .72)
    left, bottom, right = (_at(p, size) for p in (V_LEFT, V_BOTTOM, V_RIGHT))
    width = V_WIDTH * k
    left_mask = _stroke_mask(size, left, bottom, width)
    right_mask = _stroke_mask(size, right, bottom, width)

    if glow:
        halo = ImageChops.lighter(left_mask, right_mask).filter(ImageFilter.GaussianBlur(30 * k))
        _paint(base, light, halo, .32)
    _paint(base, _linear(size, (left[0], left[1] - width / 2), bottom, colour, dark), left_mask)
    # The right stroke lies over the left: its shadow falls down and to the left.
    drop = right_mask.transform(right_mask.size, Image.AFFINE, (1, 0, 8 * k, 0, 1, -6 * k))
    _paint(base, shadow, drop.filter(ImageFilter.GaussianBlur(9 * k)), .6)
    _paint(base, _linear(size, (right[0], right[1] - width / 2), bottom, light, colour), right_mask)
    _paint(base, (255, 255, 255), _stroke_mask(size, _at((628.0, 388.0), size), _at((548.0, 580.0), size), 18 * k), .14)

    centre = (sum(p[0] for p in PLAY) / 3, sum(p[1] for p in PLAY) / 3)
    play = [_at((centre[0] + (x - centre[0]) * PLAY_SCALE, centre[1] + (y - centre[1]) * PLAY_SCALE), size) for x, y in PLAY]
    _paint(base, BACKGROUND, _rounded_polygon_mask(size, play, 7 * k * PLAY_SCALE))

    star_centre = _at(STAR_CENTRE, size)
    star_mask = _rounded_polygon_mask(size, _star_points(*star_centre, STAR_RADIUS * k), 7 * k)
    if glow:
        spot = Image.new("L", base.size, 0)
        r = STAR_RADIUS * 1.15 * k
        ImageDraw.Draw(spot).ellipse((star_centre[0] - r, star_centre[1] - r, star_centre[0] + r, star_centre[1] + r), fill=255)
        _paint(base, STAR, spot.filter(ImageFilter.GaussianBlur(16 * k)), .55)
    hot = (star_centre[0] - .2 * STAR_RADIUS * k, star_centre[1] - .3 * STAR_RADIUS * k)
    _paint(base, _radial(size, hot, STAR_RADIUS * 1.5 * k, STAR_LIGHT, STAR), star_mask)


def icon(size: int, accent: int, background=BACKGROUND) -> Image.Image:
    big = Image.new("RGB", (size * SS, size * SS), background)
    draw_mark(big, accent)
    return big.resize((size, size), Image.LANCZOS)


def legacy(size: int, accent: int, shape: str) -> Image.Image:
    """A pre-Oreo launcher icon: the central 76 of 108 units, masked to its shape."""
    whole = round(size * 108 / 76)
    art = icon(whole, accent)
    cut = (whole - size) // 2
    art = art.crop((cut, cut, cut + size, cut + size)).convert("RGBA")
    mask = Image.new("L", (size * SS, size * SS), 0)
    box = (0, 0, size * SS - 1, size * SS - 1)
    if shape == "round":
        ImageDraw.Draw(mask).ellipse(box, fill=255)
    else:
        ImageDraw.Draw(mask).rounded_rectangle(box, radius=size * SS * .2, fill=255)
    art.putalpha(mask.resize((size, size), Image.LANCZOS))
    return art


ADAPTIVE = (
    '<?xml version="1.0" encoding="utf-8"?>\r\n'
    "<!-- Generated by scripts/generate_brand_art.py; edit the script, not this file. -->\r\n"
    '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\r\n'
    '    <background android:drawable="@color/ic_launcher_background" />\r\n'
    '    <foreground android:drawable="@drawable/valime_launcher_{key}" />\r\n'
    '    <monochrome android:drawable="@drawable/ic_launcher_foreground" />\r\n'
    "</adaptive-icon>\r\n"
)


def launcher_icons() -> None:
    default = icon(1254, BRAND)
    default.save(RES / "drawable" / "valime_launcher.png", optimize=True)
    default.save(ROOT / "valime-logo.png", optimize=True)
    for density, size in DENSITIES.items():
        legacy(size, BRAND, "square").save(RES / f"mipmap-{density}" / "ic_launcher.png", optimize=True)
        legacy(size, BRAND, "round").save(RES / f"mipmap-{density}" / "ic_launcher_round.png", optimize=True)
    for key, accent in ACCENTS.items():
        icon(432, accent).save(MOBILE / "drawable-nodpi" / f"valime_launcher_{key}.png", optimize=True)
        for name, shape in (("ic_launcher", "square"), ("ic_launcher_round", "round")):
            (MOBILE / "mipmap-anydpi-v26" / f"{name}_{key}.xml").write_bytes(ADAPTIVE.format(key=key).encode())
            for density, size in DENSITIES.items():
                legacy(size, accent, shape).save(MOBILE / f"mipmap-{density}" / f"{name}_{key}.png", optimize=True)
    # Fire TV draws this one bare on a grey tile: the central part, so the mark fills it.
    whole = icon(round(320 * 108 / 80), BRAND)
    cut = (whole.width - 320) // 2
    whole.crop((cut, cut, cut + 320, cut + 320)).save(SRC / "tv" / "res" / "drawable-nodpi" / "tv_launcher_icon.png", optimize=True)


def monochrome_vector() -> None:
    """The themed icon: the V and the star in one colour, in the 108dp canvas."""
    def dp(p):
        x, y = _at(p, 1024)
        return f"{x * 108 / 1024:.2f},{y * 108 / 1024:.2f}"

    v = f"M{dp(V_LEFT)} L{dp(V_BOTTOM)} L{dp(V_RIGHT)}"
    star = _star_points(*_at(STAR_CENTRE, 1024), STAR_RADIUS * SCALE)
    star_path = " ".join(
        f"{'M' if i == 0 else 'L'}{x * 108 / 1024:.2f},{y * 108 / 1024:.2f}" for i, (x, y) in enumerate(star)
    ) + " Z"
    width = V_WIDTH * SCALE * 108 / 1024
    xml = f"""<?xml version="1.0" encoding="utf-8"?>
<!-- Generated by scripts/generate_brand_art.py; edit the script, not this file.
     Themed-icon foreground: the Valime V and star inside the safe zone of the 108dp canvas. -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:strokeColor="@color/miruro_accent"
        android:strokeWidth="{width:.2f}"
        android:strokeLineCap="round"
        android:strokeLineJoin="round"
        android:pathData="{v}" />
    <path
        android:fillColor="@color/miruro_accent"
        android:strokeColor="@color/miruro_accent"
        android:strokeWidth="1.2"
        android:strokeLineJoin="round"
        android:pathData="{star_path}" />
</vector>
"""
    (RES / "drawable" / "ic_launcher_foreground.xml").write_bytes(xml.replace("\n", "\r\n").encode())


# ---- wordmark -----------------------------------------------------------------------------------
def wordmark(height: int) -> tuple[Image.Image, Image.Image]:
    """'Valime' with the star over a dotless i, [height] px tall and cropped to the ink:
    (the letters as a white mask, the star in colour), the same size so they stack."""
    s = height * SS
    font = ImageFont.truetype(str(FONT), round(s * .74))
    font.set_variation_by_axes([800])
    text = "Val" + DOTLESS_I + "me"
    left, top, right, bottom = font.getbbox(text)
    pad = round(s * .04)
    width = right - left + 2 * pad
    letters = Image.new("L", (width, s), 0)
    y = s - pad - bottom
    ImageDraw.Draw(letters).text((pad - left, y), text, font=font, fill=255)
    # The star sits where the i's dot would, centred over the stem.
    cx = pad - left + font.getlength("Val") + font.getlength(DOTLESS_I) / 2
    stem_top = y + font.getbbox(DOTLESS_I)[1]
    r = s * .13
    cy = stem_top - r * 1.05
    mask = _rounded_polygon_mask((width, s), _star_points(cx, cy, r), r * .14)
    star = Image.new("RGBA", (width, s), (0, 0, 0, 0))
    star.paste(_radial((width, s), (cx - r * .2, cy - r * .3), r * 1.5, STAR_LIGHT, STAR), (0, 0), mask)
    ink = ImageChops.lighter(letters, mask).getbbox()
    box = (max(0, ink[0] - pad), max(0, ink[1] - pad), min(width, ink[2] + pad), min(s, ink[3] + pad))
    out = (round((box[2] - box[0]) / SS), round((box[3] - box[1]) / SS))
    white = Image.new("RGBA", (width, s), (255, 255, 255, 0))
    white.putalpha(letters)
    return white.crop(box).resize(out, Image.LANCZOS), star.crop(box).resize(out, Image.LANCZOS)


def header_wordmark() -> None:
    letters, star = wordmark(130)
    letters.save(RES / "drawable-nodpi" / "valime_header_wordmark.png", optimize=True)
    star.save(RES / "drawable-nodpi" / "valime_header_wordmark_star.png", optimize=True)


def lockup(width: int, height: int, background=BACKGROUND) -> Image.Image:
    """The mark beside the wordmark on a soft glow: the TV banner and Discord's cover."""
    canvas = Image.new("RGB", (width, height), background)
    glow = Image.new("L", (width, height), 0)
    ImageDraw.Draw(glow).ellipse((width * .2, height * .1, width * .8, height * .9), fill=255)
    _paint(canvas, _hex(BRAND), glow.filter(ImageFilter.GaussianBlur(height * .22)), .2)
    side = round(height * 1.0)
    mark = icon(side, BRAND, background=(0, 0, 0))
    mark_mask = mark.convert("L").point(lambda v: min(255, v * 3))
    letters, star = wordmark(round(height * .4))
    # The mark's ink spans roughly its middle 58%; lay the pair out by ink, not by canvas.
    ink = side * .58
    gap = round(height * .1)
    total = ink + gap + letters.width
    x0 = round((width - total) / 2 - (side - ink) / 2)
    canvas.paste(mark, (x0, (height - side) // 2), mark_mask)
    tx = round(x0 + (side + ink) / 2 + gap)
    ty = (height - letters.height) // 2 + round(height * .03)
    canvas.paste(Image.new("RGB", letters.size, TEXT), (tx, ty), letters)
    canvas.paste(star, (tx, ty), star)
    return canvas


if __name__ == "__main__":
    launcher_icons()
    monochrome_vector()
    header_wordmark()
    lockup(1280, 720).resize((320, 180), Image.LANCZOS).save(RES / "drawable-nodpi" / "tv_banner_art.png", optimize=True)
    print("brand art written")
