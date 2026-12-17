"""Check the held item poses and gems, preserving the 1.0.6 world models."""
from itertools import combinations, product
import json
import math
from pathlib import Path
import re
import subprocess

from PIL import Image
from chest_models import ROOT, STONES, sheet, model
from gem_sprites import GEMS, ITEMS, PUPIL, SIZE, sprite
from check_metal_finish import verify_metal_finish
from check_texture_finish import APPROVED, verify_textures

PREVIOUS = '3d8609d0f4ac0c6c7c20ac3ae6bbbaa9c56850a1'
FACETED_RELEASE = '7b655587888fa7c35553b6263d82e78ae64d27b4'
BASE = 'f2b0132757e36644be4a92d54b33d534d656d347'
PROJECT = Path(__file__).resolve().parents[1]
MODELS = ROOT / 'models/block'
JAVA = PROJECT / 'src/main/java/br/com/petrick/bausarcanos'
AXES = [('west', 'east'), ('down', 'up'), ('north', 'south')]
EPS = 1e-7


def check_scope():
    # Keep the 1.0.7 poses and all other assets outside the seven gem PNGs.
    tracked = subprocess.check_output(['git', 'ls-tree', '-r', '--name-only', BASE, 'src'],
                                      cwd=PROJECT, text=True).splitlines()
    expected = {PROJECT / name for name in tracked}
    assert expected == {p for p in (PROJECT / 'src').rglob('*') if p.is_file()}
    changes = subprocess.check_output(['git', 'diff', '--name-only', BASE, '--', 'src'],
                                      cwd=PROJECT, text=True).splitlines()
    allowed = {ROOT / f'models/item/bau_{t}.json' for t in STONES}
    allowed.update(ITEMS / f'gema_{name}.png' for name in GEMS)
    assert {PROJECT / name for name in changes} == allowed, changes
    changes = subprocess.check_output(['git', 'diff', '--name-only', PREVIOUS, '--', 'src'],
                                      cwd=PROJECT, text=True).splitlines()
    assert {PROJECT / name for name in changes} == {ITEMS / f'gema_{name}.png' for name in GEMS}
    changes = subprocess.check_output(['git', 'diff', '--name-only', FACETED_RELEASE, '--', 'src'],
                                      cwd=PROJECT, text=True).splitlines()
    assert {PROJECT / name for name in changes} == {ITEMS / f'gema_{name}.png' for name in GEMS}, changes
    assert 'return RenderShape.INVISIBLE;' in (JAVA / 'ArcaneBlock.java').read_text()


def check_hands(item, tier):
    assert set(item) == {'parent', 'display'}
    assert item['parent'] == 'bausarcanos:block/full_' + tier
    display = item['display']
    assert len(display) == 4  # inherit GUI, ground and fixed unchanged
    # Vanilla 1.19.2 renders the item facing south. Our clasp points north.
    # Match the bottom and top of the casing around the 8-unit item pivot.
    # Minecraft mirrors yaw automatically on the left.
    # VerifyVisualModels tests the actual transformations against client.jar.
    for view in ('firstperson', 'thirdperson'):
        assert display[view + '_righthand'] == display[view + '_lefthand']


def adjacent(x, y):
    return ((x-1, y), (x+1, y), (x, y-1), (x, y+1))


def components(pixels):
    unseen = set(pixels)
    while unseen:
        current = {unseen.pop()}
        pending = list(current)
        while pending:
            for pixel in adjacent(*pending.pop()):
                if pixel in unseen:
                    unseen.remove(pixel)
                    current.add(pixel)
                    pending.append(pixel)
        yield current


def check_gems():
    coords = list(product(range(SIZE), repeat=2))
    center = (SIZE - 1) / 2
    standard = None
    for name, palette in GEMS.items():
        colors = [tuple(bytes.fromhex(color)) + (255,) for color in palette.split()]
        with Image.open(ITEMS / f'gema_{name}.png') as image:
            assert image.size == (128, 128) and image.mode == 'RGBA'
            base = sprite(name, with_eye=False)
            assert image.tobytes() == sprite(name).tobytes()
            assert image.getchannel('A').tobytes() == base.getchannel('A').tobytes()
            reduced = image.resize((16, 16), Image.Resampling.NEAREST)
            pupil = {p for p in product(range(16), repeat=2) if reduced.getpixel(p) == PUPIL}
            if name == 'fim':
                assert set(product((7, 8), (7, 8))) <= pupil
                assert len(list(components(pupil))) == 1
                assert pupil <= set(product((7, 8), range(6, 10)))
                for x, y in coords:
                    if image.getpixel((x, y)) != base.getpixel((x, y)):
                        assert 30 <= x <= 97 and 44 <= y <= 83, (x, y)
            else:
                assert not pupil
                assert image.tobytes() == base.tobytes()
            rgba = [base.getpixel(p) for p in coords]
            assert set(rgba) <= {*colors, (0, 0, 0, 0)}
            assert {a for _, a in image.getchannel('A').getcolors()} == {0, 255}
            pixels = {p for p in coords if image.getpixel(p)[3]}
            assert len(list(components(pixels))) == len(list(components(set(coords) - pixels))) == 1
            for x, y in coords:
                opaque = (x, y) in pixels
                assert opaque == ((SIZE-1-x, y) in pixels) == ((x, SIZE-1-y) in pixels)
                assert opaque == ((y, x) in pixels)
                if opaque:
                    assert 4 <= x < SIZE-4 and 4 <= y < SIZE-4
                    if any(p not in pixels for p in adjacent(x, y)):
                        assert image.getpixel((x, y)) == colors[0], (name, x, y, 'open outline')
            # Each connected silhouette region beyond the core is one tip.
            outer = {(x, y) for x, y in pixels if (x-center)**2 + (y-center)**2 > 51**2}
            tips = list(components(outer))
            sectors = set()
            for tip in tips:
                dx = sum(x-center for x, _ in tip)
                dy = sum(y-center for _, y in tip)
                sectors.add(round(math.atan2(dy, dx) / (math.pi / 4)) % 8)
            expected = set(range(0, 8, 2)) if name == 'ametista' else set(range(8))
            assert len(tips) == len(expected) and sectors == expected, (name, sectors)
            if name != 'ametista':
                indexes = tuple(colors.index(color) if color[3] else -1 for color in rgba)
                if standard is None:
                    standard = indexes
                assert indexes == standard, name
    print('PASS: 128 px gem stars, shared eight-point facets, four-point amethyst and Fim-only pupil at 16 px')


def vertices(e):
    for point in product(*zip(e['from'], e['to'])):
        r = e.get('rotation')
        if not r:
            yield point
            continue
        assert not r.get('rescale')
        i, j = {'y': (2, 0), 'z': (0, 1)}[r['axis']]
        a = math.radians(r['angle'])
        o = r['origin']
        u, v = point[i] - o[i], point[j] - o[j]
        result = list(point)
        result[i] = o[i] + u * math.cos(a) - v * math.sin(a)
        result[j] = o[j] + u * math.sin(a) + v * math.cos(a)
        yield result


def bounds(e):
    return [(min(v), max(v)) for v in zip(*vertices(e))]


def check_pair(a, b):
    # Conservative: even the enclosing boxes of the cut stones must not
    # intersect. Contacts must be on an unrotated axis with only one face
    # (or none) at the joint. Edge-only contacts share no area.
    contacts = []
    for i, ((lo, hi), (low, high)) in enumerate(zip(bounds(a), bounds(b))):
        if hi < low - EPS or high < lo - EPS:
            return
        if abs(hi - low) < EPS:
            contacts.append((i, a, b))
        if abs(high - lo) < EPS:
            contacts.append((i, b, a))
    assert contacts, ('overlap', a['name'], b['name'])
    if len(contacts) == 1:
        i, before, after = contacts[0]
        assert all('rotation' not in part or part['rotation']['axis'] == 'xyz'[i]
                   for part in (a, b))
        minus, plus = AXES[i]
        assert plus not in before['faces'] or minus not in after['faces'], (
            'coplanar faces', before['name'], after['name'])


def check_motion(body, lid):
    source = (JAVA / 'LidMotion.java').read_text()
    hy, hz = (float(re.search(r'HINGE_' + axis + r'=([.0-9]+)f/16f', source)[1])
              for axis in 'YZ')
    roof = max(e['to'][1] for e in body)
    front = min(e['from'][2] for e in body)
    assert roof < hy
    for e in lid:
        (_, _), (bottom, _), (_, back) = bounds(e)
        # For 0..90 degrees, points at/above hinge height never descend
        # below that height. Below it, z only decreases until y reaches hy.
        assert back <= hz and (bottom >= hy or back <= front), e['name']
        for degree in range(91):
            a = math.radians(degree)
            for _, y, z in vertices(e):
                dy, dz = y - hy, z - hz
                new_y = hy + dy*math.cos(a) - dz*math.sin(a)
                new_z = hz + dy*math.sin(a) + dz*math.cos(a)
                assert new_y > roof or new_z <= front, (degree, e['name'])


def check_tier(tier):
    with Image.open(ROOT / f'textures/block/inlay_{tier}.png') as atlas:
        assert atlas.size == (32, 32) and atlas.mode == 'RGB'
        assert atlas.tobytes() == sheet(tier).tobytes()
    parts = {}
    for key in ('body', 'lid', 'full'):
        data = json.loads((MODELS / f'{key}_{tier}.json').read_text())
        assert data == model(tier, key), (tier, key, 'regenerate assets')
        parts[key] = data['elements']
        for e in parts[key]:
            assert all(0 <= lo < hi <= 16 for lo, hi in bounds(e))
            for face in e['faces'].values():
                sprite = data['textures'][face['texture'][1:]].split(':')[1]
                assert (ROOT / f'textures/{sprite}.png').is_file()
                x, y, u, v = face['uv']
                assert 0 <= x < u <= 16 and 0 <= y < v <= 16
                if sprite.startswith('block/accent_'):
                    assert sprite == 'block/accent_' + tier
                    assert e['name'] in ('setting', 'crown', 'gem')
    assert parts['full'] == parts['body'] + parts['lid']
    item = json.loads((ROOT / f'models/item/bau_{tier}.json').read_text())
    check_hands(item, tier)
    states = json.loads((ROOT / f'blockstates/bau_{tier}.json').read_text())['variants']
    for i, side in enumerate(('north', 'east', 'south', 'west')):
        assert states[f'facing={side},tier={tier}'] == dict(model=item['parent'], y=i*90)
    names = [e['name'] for e in parts['lid']]
    assert ('gem' in names) == (tier != 'vazio')
    assert ('eye' in names) == ('pupil' in names) == (tier == 'ender')
    assert 'setting' in names and 'crown' in names
    for a, b in combinations(parts['full'], 2):
        check_pair(a, b)
    check_motion(parts['body'], parts['lid'])
    print(f"PASS {tier}: {len(parts['full'])} parts, all contacts, opening 0..90°, four facings, item")


if __name__ == '__main__':
    check_scope()
    check_gems()
    for tier in STONES:
        check_tier(tier)
    verify_textures(APPROVED)
    verify_metal_finish()
