"""Draw the TV launch intro, app/src/main/res/raw/launch_intro.mp4.

4.5 s at 30 fps, 1280x720, on the beats of the audio track it keeps (a whoosh, the impact at
1.5 s, the rush out at 3.3 s): drifting particles; streaks of light spiralling in; a flash in which
the V draws itself stroke by stroke and the star pops; a glint, then the wordmark; a dive into the
play triangle and a warp out to black, where the app takes over.

Built on generate_brand_art.py's drawing, so the mark is the launcher icon's.

    python scripts/generate_launch_intro.py [--audio-from OLD.mp4] [--ffmpeg PATH]

The video is encoded with ffmpeg's libx264 (Main profile, yuv420p, every Android TV and Fire TV
decodes it). By default the audio is taken from the existing launch_intro.mp4 before it is replaced.
"""

from __future__ import annotations

import argparse
import importlib.util
import math
import random
import shutil
import subprocess
import tempfile
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter

HERE = Path(__file__).resolve().parent
_spec = importlib.util.spec_from_file_location("brand", HERE / "generate_brand_art.py")
brand = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(brand)

W, H, FPS, SECONDS = 1280, 720, 30, 4.5
FRAMES = int(FPS * SECONDS)
OUT = HERE.parent / "app" / "src" / "main" / "res" / "raw" / "launch_intro.mp4"
ROSE, GOLD, WHITE = brand._hex(brand.BRAND), brand.STAR, (255, 255, 255)
SPRITE = 2048  # the mark is drawn once at this size and transformed per frame


def ease_out(x: float) -> float:
    x = min(max(x, 0.0), 1.0)
    return 1 - (1 - x) ** 3


def ease_in(x: float) -> float:
    x = min(max(x, 0.0), 1.0)
    return x ** 3


def span(t: float, a: float, b: float) -> float:
    return min(max((t - a) / (b - a), 0.0), 1.0)


def mix(c1, c2, k):
    return tuple(round(c1[i] + (c2[i] - c1[i]) * k) for i in range(3))


# ---- the mark, split so each part can arrive on its own beat --------------------------------
def mark_sprites():
    black = Image.new("RGB", (SPRITE, SPRITE), (0, 0, 0))
    brand.draw_mark(black, brand.BRAND)
    star_c = brand._at(brand.STAR_CENTRE, SPRITE)
    k = SPRITE / 1024 * brand.SCALE
    star_r = brand.STAR_RADIUS * k * 2.2
    star_mask = Image.new("L", black.size, 0)
    ImageDraw.Draw(star_mask).ellipse(
        (star_c[0] - star_r, star_c[1] - star_r, star_c[0] + star_r, star_c[1] + star_r), fill=255
    )
    star_mask = star_mask.filter(ImageFilter.GaussianBlur(star_r * 0.08))
    star = Image.composite(black, Image.new("RGB", black.size), star_mask)
    v = Image.composite(Image.new("RGB", black.size), black, star_mask)
    left, bottom, right = (brand._at(p, SPRITE) for p in (brand.V_LEFT, brand.V_BOTTOM, brand.V_RIGHT))
    centre = brand._at(((brand.V_LEFT[0] + brand.V_RIGHT[0]) / 2, (brand.V_LEFT[1] + brand.V_BOTTOM[1]) / 2), SPRITE)
    play = brand.PLAY
    play_c = brand._at((sum(p[0] for p in play) / 3, sum(p[1] for p in play) / 3), SPRITE)
    return v, star, dict(left=left, bottom=bottom, right=right, star=star_c, centre=(SPRITE / 2, SPRITE / 2),
                         play=play_c, width=brand.V_WIDTH * k, star_r=brand.STAR_RADIUS * k)


def wipe_mask(a, b, progress, width):
    """Reveal of the stroke from a towards b, [progress] of the way, soft-edged."""
    m = Image.new("L", (SPRITE, SPRITE), 0)
    if progress <= 0:
        return m
    end = (a[0] + (b[0] - a[0]) * progress, a[1] + (b[1] - a[1]) * progress)
    d = ImageDraw.Draw(m)
    r = width * 0.9
    d.line([a, end], fill=255, width=round(r * 2))
    for x, y in (a, end):
        d.ellipse((x - r, y - r, x + r, y + r), fill=255)
    return m.filter(ImageFilter.GaussianBlur(width * 0.12))


def place(sprite, scale, pivot, at):
    """[sprite] scaled by [scale] (screen px per sprite px) with sprite point [pivot] at screen [at]."""
    inv = 1 / scale
    return sprite.transform(
        (W, H), Image.AFFINE,
        (inv, 0, pivot[0] - at[0] * inv, 0, inv, pivot[1] - at[1] * inv),
        resample=Image.BILINEAR, fillcolor=(0, 0, 0),
    )


def screen(a: Image.Image, b: Image.Image) -> Image.Image:
    return ImageChops.screen(a, b)


# ---- particles ------------------------------------------------------------------------------
class Stars:
    def __init__(self, n=520, seed=7):
        rnd = random.Random(seed)
        self.p = [[rnd.uniform(-1.6, 1.6), rnd.uniform(-0.9, 0.9), rnd.uniform(0.15, 1.0),
                   rnd.random()] for _ in range(n)]

    def step(self, dt, speed):
        for s in self.p:
            s[2] -= speed * dt
            if s[2] < 0.06:
                s[2] += 0.94

    def draw(self, img, alpha, streak, speed):
        d = ImageDraw.Draw(img)
        f = 420
        for x, y, z, tone in self.p:
            sx, sy = W / 2 + x / z * f, H / 2 + y / z * f
            if not (-40 < sx < W + 40 and -40 < sy < H + 40):
                continue
            near = 1 - z
            b = alpha * (0.45 + 0.9 * near) * (0.6 + 0.4 * tone)
            col = mix((0, 0, 0), mix(WHITE, ROSE if tone < 0.18 else GOLD if tone > 0.9 else WHITE, 0.35), min(1, b))
            r = 0.6 + 2.6 * near ** 2
            if streak > 0:
                z2 = min(z + speed * streak, 1.2)
                tx, ty = W / 2 + x / z2 * f, H / 2 + y / z2 * f
                d.line([(tx, ty), (sx, sy)], fill=col, width=max(1, round(r)))
            else:
                d.ellipse((sx - r, sy - r, sx + r, sy + r), fill=col)


# ---- spiral streaks -------------------------------------------------------------------------
def streaks(t):
    layer = Image.new("RGB", (W, H))
    k = span(t, 0.3, 1.52)
    if k <= 0 or k >= 1:
        return layer
    d = ImageDraw.Draw(layer)
    arms = 7
    head = 640 * (1 - ease_in(k) * 0.7 - 0.3 * k) + 18          # radius of each arm's head
    spin = 2.6 * k + 0.6 * ease_in(k) * 6
    fade = min(1, span(t, 0.3, 0.55) * 1.2) * (1 - span(t, 1.42, 1.52))
    for a in range(arms):
        base = 2 * math.pi * a / arms + spin
        pts = []
        for i in range(40):
            s = i / 39
            rho = head * math.exp(1.25 * s)
            phi = base - 1.9 * s
            pts.append((W / 2 + rho * math.cos(phi), H / 2 + rho * 0.82 * math.sin(phi), s))
        for i in range(len(pts) - 1):
            x0, y0, s = pts[i]
            x1, y1, _ = pts[i + 1]
            bright = fade * (1 - s) ** 1.3
            col = mix((0, 0, 0), mix(GOLD, ROSE, s), bright)
            d.line([(x0, y0), (x1, y1)], fill=col, width=max(1, round(7 * (1 - s) + 1)))
    glow = layer.filter(ImageFilter.GaussianBlur(9))
    return screen(screen(layer, glow), glow)


def flash(t, at):
    layer = Image.new("RGB", (W, H))
    k = span(t, 1.5, 1.95)
    if k <= 0 or k >= 1:
        return layer
    d = ImageDraw.Draw(layer)
    r = 40 + 620 * ease_out(k)
    a = (1 - k) ** 2
    d.ellipse((at[0] - r, at[1] - r, at[0] + r, at[1] + r), outline=mix((0, 0, 0), GOLD, a), width=max(2, round(14 * (1 - k))))
    core = 150 * (1 - k) ** 0.5
    d.ellipse((at[0] - core, at[1] - core, at[0] + core, at[1] + core), fill=mix((0, 0, 0), (255, 214, 170), a * 0.45))
    return layer.filter(ImageFilter.GaussianBlur(28 + 30 * k))


def glint(t, at):
    layer = Image.new("RGB", (W, H))
    k = span(t, 1.95, 2.55)
    if k <= 0 or k >= 1:
        return layer
    a = math.sin(math.pi * k) ** 2
    d = ImageDraw.Draw(layer)
    half = 520 * ease_out(k)
    d.line([(at[0] - half, at[1]), (at[0] + half, at[1])], fill=mix((0, 0, 0), GOLD, a), width=3)
    d.ellipse((at[0] - 26, at[1] - 26, at[0] + 26, at[1] + 26), fill=mix((0, 0, 0), (255, 245, 210), a))
    return screen(layer, layer.filter(ImageFilter.GaussianBlur(10)))


def wordmark_layer():
    letters, star = brand.wordmark(118)
    rgb = Image.new("RGB", letters.size, (0, 0, 0))
    rgb.paste(Image.new("RGB", letters.size, brand.TEXT), (0, 0), letters)
    rgb.paste(star, (0, 0), star)
    alpha = ImageChops.lighter(letters.getchannel("A"), star.getchannel("A"))
    return rgb, alpha


def render(frames_dir: Path):
    v, star, g = mark_sprites()
    word, word_alpha = wordmark_layer()
    stars = Stars()
    mark_px = 380  # on-screen height of the mark at rest
    base_scale = mark_px / (brand.SAFE_RADIUS * 2 * SPRITE / 1024)
    rest = (W / 2, 292)
    for f in range(FRAMES):
        t = f / FPS
        speed = 0.07 + 0.35 * span(t, 0.3, 1.5) * (1 - span(t, 1.5, 1.9)) + 3.2 * ease_in(span(t, 3.55, 4.15))
        stars.step(1 / FPS, speed)
        frame = Image.new("RGB", (W, H))
        star_alpha = span(t, 0.0, 0.35) * (1 - span(t, 4.2, 4.5))
        stars.draw(frame, star_alpha, streak=0.06 * ease_in(span(t, 3.55, 3.9)), speed=speed)
        frame = screen(frame, streaks(t))

        # the mark: drawn in, held, then dived into
        if t >= 1.5:
            zoom = span(t, 3.3, 4.02)
            scale = base_scale * (0.9 + 0.1 * ease_out(span(t, 1.5, 2.0)) + 0.035 * span(t, 2.0, 3.3))
            scale *= math.exp(4.4 * ease_in(zoom) ** 0.9 * 1.0) if zoom > 0 else 1
            pivot = (g["centre"][0] + (g["play"][0] - g["centre"][0]) * ease_out(zoom * 1.6),
                     g["centre"][1] + (g["play"][1] - g["centre"][1]) * ease_out(zoom * 1.6))
            at = (rest[0] + (W / 2 - rest[0]) * ease_out(zoom), rest[1] + (H / 2 - rest[1]) * ease_out(zoom))
            left = wipe_mask(g["left"], g["bottom"], ease_out(span(t, 1.5, 1.72)), g["width"])
            right = wipe_mask(g["right"], g["bottom"], ease_out(span(t, 1.6, 1.84)), g["width"])
            revealed = Image.composite(v, Image.new("RGB", v.size), ImageChops.lighter(left, right))
            layer = place(revealed, scale, pivot, at)
            pop = span(t, 1.8, 2.05)
            if pop > 0:
                s = 1.0 + 0.35 * math.sin(math.pi * pop) * (1 - pop)
                star_at = (at[0] + (g["star"][0] - pivot[0]) * scale, at[1] + (g["star"][1] - pivot[1]) * scale)
                st = place(star, scale * ease_out(pop) * s, g["star"], star_at) if pop < 1 else place(star, scale, pivot, at)
                layer = screen(layer, st)
            fade_out = 1 - span(t, 3.92, 4.08)
            if fade_out < 1:
                layer = Image.blend(Image.new("RGB", (W, H)), layer, fade_out)
            # Opaque where the mark is: stars pass behind it, not through it.
            cover = layer.convert("L").point(lambda p: min(255, p * 3))
            frame = Image.composite(layer, screen(frame, layer), cover)
            star_screen = (at[0] + (g["star"][0] - pivot[0]) * scale, at[1] + (g["star"][1] - pivot[1]) * scale)
            frame = screen(frame, glint(t, star_screen))
            frame = screen(frame, flash(t, at))

        # the wordmark
        wa = ease_out(span(t, 2.05, 2.45)) * (1 - span(t, 3.3, 3.45))
        if wa > 0:
            y = round(rest[1] + 236 + 18 * (1 - ease_out(span(t, 2.05, 2.45))))
            x = round(W / 2 - word.width / 2)
            frame.paste(word, (x, y), word_alpha.point(lambda p: round(p * wa)))
        frame.save(frames_dir / f"f{f:04d}.png")


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--audio-from", type=Path, default=OUT)
    ap.add_argument("--ffmpeg", default=shutil.which("ffmpeg") or "ffmpeg")
    ap.add_argument("--out", type=Path, default=OUT)
    args = ap.parse_args()
    with tempfile.TemporaryDirectory() as tmp:
        tmp = Path(tmp)
        audio = tmp / "audio.m4a"
        has_audio = args.audio_from.exists() and subprocess.run(
            [args.ffmpeg, "-loglevel", "error", "-y", "-i", str(args.audio_from), "-vn", "-c:a", "copy", str(audio)]
        ).returncode == 0
        render(tmp)
        cmd = [args.ffmpeg, "-loglevel", "error", "-y", "-framerate", str(FPS), "-i", str(tmp / "f%04d.png")]
        if has_audio:
            cmd += ["-i", str(audio), "-c:a", "copy", "-shortest"]
        cmd += ["-c:v", "libx264", "-profile:v", "main", "-level", "4.0", "-pix_fmt", "yuv420p", "-crf", "20",
                "-preset", "slow", "-movflags", "+faststart", str(args.out)]
        subprocess.run(cmd, check=True)
    print(f"{args.out} written ({'with' if has_audio else 'without'} audio)")


if __name__ == "__main__":
    main()
