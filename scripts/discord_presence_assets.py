"""Draws the Rich Presence art assets uploaded to the Discord application.

Discord caches an asset key forever — the portal says so itself: "asset keys are not editable once
they are saved" — so the art behind a key can only be changed by deleting it and re-uploading. That
makes a checked-in generator worth more than a checked-in PNG: the next person to want a tweak gets
the source of the thing rather than a binary nobody can edit.

The invite cover is the application's fixed 16:9 face in Discord's developer portal. It pairs the
app's existing icon with the wordmark used in the app header, without asking Discord to scale a
square icon into a wide slot.

Two asset keys are referenced at runtime, and they share one slot: the small circular badge in the
corner of the episode cover art, at roughly 32 px on a phone — which is what every decision below
is really about.
`icon` (APP_ICON_ASSET_KEY) is shown while an episode plays, so the card says who is playing it;
`paused` (PAUSED_ASSET_KEY) replaces it when the episode stops.

    python scripts/discord_presence_assets.py [--out DIR]
"""

from __future__ import annotations

import argparse
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw

# Discord recommends 1024x1024 and refuses anything under 512x512.
SIZE = 1024
INVITE_SIZE = (1024, 576)

# Valime's brand colours (scripts/generate_brand_art.py), so the paused badge reads as the same
# mark as the playing one.
PANEL = (17, 17, 21)  # the icon's background #111115
HOVER = (24, 22, 28)
PURPLE = (225, 29, 72)  # the V's rose #E11D48 (name kept: it is the rim colour)
TEXT = (245, 243, 240)  # the wordmark's off-white #F5F3F0

# Drawn at 4x and downsampled. Pillow's shape drawing has no antialiasing of its own, so a circle
# drawn at final size comes out visibly stepped — supersampling is what makes the edge clean.
SCALE = 4


def _rounded_bar(draw: ImageDraw.ImageDraw, x: int, y: int, w: int, h: int, fill) -> None:
    draw.rounded_rectangle([x, y, x + w, y + h], radius=w // 2.6, fill=fill)


def draw_paused(size: int = SIZE) -> Image.Image:
    """A pause glyph on a dark disc, with a purple rim.

    Transparent outside the circle rather than a filled square: Discord masks the small image to a
    circle in most surfaces but not all of them, and a disc that is already round survives both.
    """
    canvas = size * SCALE
    image = Image.new("RGBA", (canvas, canvas), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)

    # The disc. A vertical gradient would be nicer, but it is invisible at 32 px and costs the
    # clean edge, so this is flat on purpose.
    draw.ellipse([0, 0, canvas - 1, canvas - 1], fill=(*PANEL, 255))

    # A slightly lighter inner face keeps the rim from reading as a flat outline. The rim is kept
    # near the edge on purpose: an inset that looks balanced at full size becomes a muddy dark
    # halo once the whole badge is 32 px across, and eats the contrast that separates it from
    # whatever cover art sits behind.
    inset = int(canvas * 0.028)
    draw.ellipse(
        [inset, inset, canvas - 1 - inset, canvas - 1 - inset],
        fill=(*HOVER, 255),
        outline=(*PURPLE, 255),
        width=int(canvas * 0.030),
    )

    # Two bars, sized so their corners stay well inside the rim. Chunky deliberately: a thin pause
    # glyph disappears at badge size, which is the only size this is ever seen at.
    bar_w = int(canvas * 0.166)
    bar_h = int(canvas * 0.459)
    gap = int(canvas * 0.117)
    top = (canvas - bar_h) // 2
    left = (canvas - (bar_w * 2 + gap)) // 2

    _rounded_bar(draw, left, top, bar_w, bar_h, (*TEXT, 255))
    _rounded_bar(draw, left + bar_w + gap, top, bar_w, bar_h, (*TEXT, 255))

    return image.resize((size, size), Image.LANCZOS)


import importlib.util

_spec = importlib.util.spec_from_file_location("brand", Path(__file__).with_name("generate_brand_art.py"))
brand = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(brand)

# How much of the badge's circle the mark's own circle fills.
MARK_FILL = 0.84


def draw_icon(size: int = SIZE) -> Image.Image:
    """The launcher mark, cropped so it fills Discord's circular badge.

    Drawn by generate_brand_art.py rather than cut out of a PNG, so the badge is the launcher icon
    exactly, star and all, just closer in.
    """
    whole = 2048
    art = brand.icon(whole, brand.BRAND)
    reach = brand.SAFE_RADIUS * whole / 1024  # the mark's radius on this canvas
    side = round(2 * reach / MARK_FILL)
    cut = (whole - side) // 2
    return art.crop((cut, cut, cut + side, cut + side)).resize((size, size), Image.LANCZOS)


def draw_invite() -> Image.Image:
    """The 16:9 image shown above Discord Rich Presence chat invites: the mark beside the
    wordmark, the same lockup as the Android TV banner."""
    return brand.lockup(*INVITE_SIZE)


ASSETS = {
    "invite-cover": (draw_invite, INVITE_SIZE, "Rich Presence Invite Image"),
    "icon": (draw_icon, (SIZE, SIZE), "Rich Presence asset key: icon"),
    "paused": (draw_paused, (SIZE, SIZE), "Rich Presence asset key: paused"),
}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--out",
        type=Path,
        default=Path("design/discord-presence"),
        help="where the PNGs are written (default: design/discord-presence)",
    )
    args = parser.parse_args()
    args.out.mkdir(parents=True, exist_ok=True)

    for key, (render, expected_size, destination) in ASSETS.items():
        path = args.out / f"{key}.png"
        image = render()
        if image.size != expected_size:
            raise ValueError(f"{key} rendered at {image.size}, expected {expected_size}")
        # Do not churn a checked-in PNG merely because a different Pillow build chooses different
        # compression bytes for the same pixels.
        unchanged = False
        if path.exists():
            with Image.open(path) as existing:
                comparable = existing.convert(image.mode)
                # Byte for byte: ImageChops.difference(...).getbbox() looks only at the alpha band
                # of an RGBA image, so a recoloured badge on the same disc read as "unchanged".
                unchanged = comparable.size == image.size and comparable.tobytes() == image.tobytes()
        if not unchanged:
            image.save(path, "PNG")
        width, height = image.size
        print(f"{path}  ({width}x{height})  {destination}")


if __name__ == "__main__":
    main()
