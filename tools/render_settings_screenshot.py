#!/usr/bin/env python3
"""Fallback settings screenshot if Robolectric Compose is unavailable."""
from pathlib import Path

try:
    from PIL import Image, ImageDraw, ImageFont
except ImportError:
    import subprocess, sys
    subprocess.check_call([sys.executable, "-m", "pip", "install", "pillow", "-q"])
    from PIL import Image, ImageDraw, ImageFont

out = Path("/opt/cursor/artifacts/settings.png")
img = Image.new("RGB", (1080, 1920), "#F4F1EA")
d = ImageDraw.Draw(img)
try:
    font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 42)
    small = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 28)
    title = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 56)
except Exception:
    font = small = title = ImageFont.load_default()

d.text((48, 64), "Пися Гигарь", fill="#1B1B1B", font=title)
d.text((48, 140), "0.2.21", fill="#666666", font=small)

rows = [
    ("Плавающая кнопка", "Размер, прозрачность, жесты, полоска"),
    ("Запись кнопкой громкости", "Какая кнопка пишет, какая правит"),
    ("Текст", "Точка, заглавная, «э-э», пауза музыки"),
    ("Модель распознавания", "GigaAM v4 по умолчанию, TinyASR на выбор"),
    ("Прятать кнопку в край", "Полоска справа, ползунки ширины и длины"),
    ("Закрепить полоску", "Нельзя сдвинуть или оторвать от края"),
    ("Пауза музыки при диктовке", "Включена по умолчанию"),
]
y = 220
for title_t, sub in rows:
    d.rounded_rectangle((36, y, 1044, y + 150), 28, fill="#FFFFFF")
    d.text((64, y + 28), title_t, fill="#1B1B1B", font=font)
    d.text((64, y + 88), sub, fill="#5C5C5C", font=small)
    y += 170

img.save(out)
print(out)
