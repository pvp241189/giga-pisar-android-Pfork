#!/usr/bin/env python3
"""Render the pre-glass button and the edge strip the same way the overlay draws them."""
from pathlib import Path

try:
    from PIL import Image, ImageDraw, ImageFont, ImageFilter
except ImportError:
    import subprocess, sys
    subprocess.check_call([sys.executable, "-m", "pip", "install", "pillow", "-q"])
    from PIL import Image, ImageDraw, ImageFont, ImageFilter

OUT = Path("/opt/cursor/artifacts")
OUT.mkdir(parents=True, exist_ok=True)


def button_png():
    scale = 3
    size = 240 * scale
    img = Image.new("RGBA", (size, size), (244, 241, 234, 255))
    overlay = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(overlay)
    cx = cy = size // 2
    r = int(22 * scale * 1.15)
    # shadow
    shadow = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    sd = ImageDraw.Draw(shadow)
    sd.ellipse((cx - r, cy - r + 8, cx + r, cy + r + 8), fill=(0, 0, 0, 90))
    shadow = shadow.filter(ImageFilter.GaussianBlur(10))
    img = Image.alpha_composite(img, shadow)
    # turquoise fill, matching the 0.2.17 gradient approximately
    d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=(31, 163, 214, 235))
    # microphone
    u = 1.45 * scale * 1.15
    def X(v): return cx + (v - 12) * u
    def Y(v): return cy + (v - 12) * u
    d.rounded_rectangle((X(8.5), Y(2.5), X(15.5), Y(14.5)), radius=3.5 * u, fill=(255, 255, 255, 255))
    d.arc((X(5), Y(4), X(19), Y(18)), 0, 180, fill=(255, 255, 255, 255), width=max(2, int(2.2 * u)))
    d.line((X(12), Y(18), X(12), Y(21.5)), fill=(255, 255, 255, 255), width=max(2, int(2.2 * u)))
    d.line((X(8.5), Y(21.5), X(15.5), Y(21.5)), fill=(255, 255, 255, 255), width=max(2, int(2.2 * u)))
    img = Image.alpha_composite(img, overlay)
    img.convert("RGB").save(OUT / "button.png")


def strip_png():
    scale = 3
    w, h = 48 * scale, 120 * scale
    img = Image.new("RGBA", (w, h), (244, 241, 234, 255))
    d = ImageDraw.Draw(img)
    sw, sh = 8 * scale, 90 * scale
    inset = 2 * scale
    x = w - inset - sw
    y = (h - sh) / 2
    d.rounded_rectangle((x, y, x + sw, y + sh), radius=sw / 2, fill=(31, 163, 214, 235), outline=(255, 255, 255, 160))
    img.convert("RGB").save(OUT / "strip.png")


if __name__ == "__main__":
    button_png()
    strip_png()
    print(OUT / "button.png")
    print(OUT / "strip.png")
