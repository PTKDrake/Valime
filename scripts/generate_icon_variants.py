"""The per-accent launcher icons are drawn by scripts/generate_brand_art.py.

They used to be recoloured from one flat-coloured PNG; the Valime mark has gradients, a shadow and
a gold star that must not take the accent, so each accent is now drawn rather than recoloured.
Kept so the old command still works:

    python scripts/generate_icon_variants.py
"""

import runpy
from pathlib import Path

if __name__ == "__main__":
    runpy.run_path(str(Path(__file__).with_name("generate_brand_art.py")), run_name="__main__")
