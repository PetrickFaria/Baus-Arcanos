"""Refine the approved shared iron surfaces and recolor only the Fim accent.

Always reads the exact approved 1.0.4 Git revision; no cumulative filtering,
resizing, random noise, new outlines, UV edits or emissive changes.
"""
from pathlib import Path
from statistics import median
import io
import subprocess
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
BASE = '2b0812d75847aa298c2d6cb13be7c12626505610'
FOLDER = Path('src/main/resources/assets/bausarcanos/textures/block')
METALS = ('panel', 'metal', 'dark')


def original(name):
    data = subprocess.check_output(['git', 'show', f'{BASE}:{FOLDER}/{name}.png'], cwd=ROOT)
    return Image.open(io.BytesIO(data)).convert('RGB')


def eligible(name, x, y):
    # Keep the original outer two pixels and both rows of each existing seam.
    return 2 <= x < 30 and 2 <= y < 30 and not (name == 'panel' and y % 8 in (6, 7))


def iron(source, name):
    result = source.copy()
    reflection = (-3, -1, 3, 7, 11, 12, 9, 5, 1, -3, -5, -4, -2, -1, 0, 1, 0, -1, -2, -2)
    strength = {'metal': 1.0, 'panel': .8, 'dark': .35}[name]
    for y in range(32):
        row_center = median(source.getpixel((x, y))[0] for x in range(2, 30))
        for x in range(32):
            if not eligible(name, x, y):
                continue
            old = source.getpixel((x, y))
            # Controlled two-pixel tonal steps form a wide, soft steel reflection.
            field = reflection[(x + y // 4) // 2]
            if name == 'panel':
                field += (3, 2, 1, 0, -1, -3, 0, 0)[y % 8]
            else:
                field += {2: 3, 3: 2, 28: -1, 29: -3}.get(y, 0)
            # Existing grain remains at half strength; coherent brush marks use
            # just a few gray levels, without wear, rust or extra ornaments.
            grain = round((old[0] - row_center) * .5)
            stroke = (x // 3 + y // 3) % 7
            brush = 3 if y % 3 == 1 and stroke in (1, 2) else -2 if y % 3 == 2 and stroke == 4 else 0
            target = round(row_center + grain + (field + brush) * strength)
            delta = target - old[0]
            result.putpixel((x, y), tuple(c + delta for c in old))
    return result


def luminance(rgb):
    return sum(c * weight for c, weight in zip(rgb, (.2126, .7152, .0722)))


def dark_green(source):
    # Monotone palette substitution retains every original tone/facet/reflection
    # boundary, including highlights whose original green channel was clipped.
    colors = sorted(set(source.get_flattened_data()), key=luminance)
    anchors = ((luminance(colors[0]), (11, 61, 36)),
               (luminance((23, 202, 137)), (23, 107, 58)),
               (luminance(colors[-1]), (41, 150, 83)))
    palette = {}
    previous_green = 0
    for color in colors:
        light = luminance(color)
        left, right = (anchors[0], anchors[1]) if light <= anchors[1][0] else (anchors[1], anchors[2])
        t = (light - left[0]) / (right[0] - left[0])
        r, g, b = (round(a + (z - a) * t) for a, z in zip(left[1], right[1]))
        g = max(g, previous_green + 1)  # Do not collapse any approved subtle tones.
        palette[color] = (r, g, b)
        previous_green = g
    result = source.copy()
    result.putdata([palette[c] for c in source.get_flattened_data()])
    return result


if __name__ == '__main__':
    for name in (*METALS, 'accent_ender'):
        source = original(name)
        result = iron(source, name) if name in METALS else dark_green(source)
        result.save(ROOT / FOLDER / f'{name}.png')
        changed = sum(a != b for a, b in zip(source.get_flattened_data(), result.get_flattened_data()))
        print(f'{name}: {changed}/1024 pixels changed; 32x32 RGB retained')
