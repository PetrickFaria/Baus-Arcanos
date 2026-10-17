"""Refine existing facet pixels only, reading the approved 1.0.3 git baseline.

No geometry, UV, texture border, surrounding grain or emissive selection changes.
The seven shared 32px materials retain their original facet segmentation.
"""
from pathlib import Path
import io
import subprocess
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
BASE = 'd46774a7efa67291563cf77fd2c540a38fb632cd'
FOLDER = Path('src/main/resources/assets/bausarcanos/textures/block')
TIERS = ('base', 'ferro', 'ouro', 'diamante', 'esmeralda', 'ender', 'netherita')


def original(tier):
    data = subprocess.check_output(['git', 'show', f'{BASE}:{FOLDER}/accent_{tier}.png'], cwd=ROOT)
    return Image.open(io.BytesIO(data)).convert('RGB')


def facet(source, x, y):
    # Select the original material pixels, rather than approximate the silhouette.
    if not (2 <= x <= 29 and 2 <= y <= 29):
        return None
    if y == 16:
        return None  # Preserve the existing bright bevel pixel for pixel.
    face = (x >= 16, y >= 17)
    seed = (20 if face[0] else 12, 20 if face[1] else 12)
    return face if source.getpixel((x, y)) == source.getpixel(seed) else None


def refine(source, tier):
    result = source.copy()
    for y in range(2, 30):
        for x in range(2, 30):
            face = facet(source, x, y)
            if face is None:
                continue
            # Preserve every original face boundary: detail stays inside faces.
            if any(facet(source, x + dx, y + dy) != face for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1))):
                continue
            right, bottom = face
            # Wide, stepped reflection bands: no random noise or smoothing.
            band = (x + y // 2) % 12
            amount = (0.045 if band in (3, 4) else 0.015 if band in (2, 5) else -0.018)
            if bottom:
                amount -= 0.012 + 0.012 * ((y - 17) // 5)
            elif not right:
                amount += 0.012
            if tier in ('ferro', 'ouro', 'netherita'):
                amount *= 0.7  # Restrained metallic sheen, preserving dark copper.
            rgb = source.getpixel((x, y))
            # Scale original RGB for shadows; tiny neutral reflections keep hue.
            result.putpixel((x, y), tuple(round(c + (255 - c) * amount) if amount >= 0
                                        else round(c * (1 + amount)) for c in rgb))
    return result


if __name__ == '__main__':
    for tier in TIERS:
        source = original(tier)
        result = refine(source, tier)
        result.save(ROOT / FOLDER / f'accent_{tier}.png')
        changed = sum(a != b for a, b in zip(source.get_flattened_data(), result.get_flattened_data()))
        print(f'{tier}: {changed}/1024 pixels refined; 32x32 RGB retained')
