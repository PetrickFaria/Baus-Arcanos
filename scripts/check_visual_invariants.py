"""Check the held item poses and gems, preserving the 1.0.6 world models."""
from itertools import combinations, product
import json
import math
from pathlib import Path
import re
import subprocess

from PIL import Image
from chest_models import ROOT, STONES, sheet, model
from gem_sprites import EYE_COLORS, EYE_OFFSET, EYE_ROWS, GEMS, ITEMS, sprite
from check_metal_finish import verify_metal_finish
from check_texture_finish import APPROVED, verify_textures

PREVIOUS = '3d8609d0f4ac0c6c7c20ac3ae6bbbaa9c56850a1'
EIGHT_POINT_RELEASE = '864ffe746db7ef53580da54850113df8d9aaaf92'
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
    changes = subprocess.check_output(['git', 'diff', '--name-only', EIGHT_POINT_RELEASE, '--', 'src'],
                                      cwd=PROJECT, text=True).splitlines()
    assert {PROJECT / name for name in changes} == {ITEMS / 'gema_fim.png'}, changes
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
    coords = set(product(range(32), repeat=2))
    standard = None
    for name, palette in GEMS.items():
        colors = [tuple(bytes.fromhex(color)) + (255,) for color in palette.split()]
        with Image.open(ITEMS / f'gema_{name}.png') as image:
            assert image.size == (32, 32) and image.mode == 'RGBA'
            assert image.tobytes() == sprite(name).tobytes()
            base = image
            if name == 'fim':
                base = sprite(name, with_eye=False)
                assert base.getchannel('A').tobytes() == image.getchannel('A').tobytes()
                left, top = EYE_OFFSET
                for x, y in coords:
                    inside = left <= x < left + 2 * len(EYE_ROWS[0]) and top <= y < top + 2 * len(EYE_ROWS)
                    if not inside:
                        assert image.getpixel((x, y)) == base.getpixel((x, y))
                reduced = image.resize((16, 16), Image.Resampling.NEAREST)
                pupil = {p for p in product(range(16), repeat=2) if reduced.getpixel(p) == EYE_COLORS[-1]}
                assert pupil == set(product((7, 8), range(6, 10)))
            rgba = [base.getpixel((x, y)) for y in range(32) for x in range(32)]
            assert set(rgba) == {*colors, (0, 0, 0, 0)}
            pixels = {p for p in coords if image.getpixel(p)[3]}
            assert len(list(components(pixels))) == len(list(components(coords - pixels))) == 1
            for x, y in coords:
                color = image.getpixel((x, y))
                assert color == image.getpixel((31-x, y)) == image.getpixel((x, 31-y))
                assert base.getpixel((x, y)) == base.getpixel((y, x))
                if (x, y) in pixels:
                    assert 1 <= x <= 30 and 1 <= y <= 30
                    if any(p not in pixels for p in adjacent(x, y)):
                        assert color == colors[0], (name, x, y, 'open outline')
            # The central body is within radius 13. Each connected component
            # outside that radius is one tip, ordered in 45-degree sectors.
            outer = {(x, y) for x, y in pixels if (x-15.5)**2 + (y-15.5)**2 > 13**2}
            tips = list(components(outer))
            sectors = set()
            for tip in tips:
                dx = sum(x-15.5 for x, _ in tip)
                dy = sum(y-15.5 for _, y in tip)
                sectors.add(round(math.atan2(dy, dx) / (math.pi / 4)) % 8)
            expected = list(range(0, 8, 2)) if name == 'ametista' else list(range(8))
            assert len(tips) == len(expected) and sectors == set(expected), (name, sectors)
            if name != 'ametista':
                # Compare every pixel after replacing its color by its palette index.
                indexes = tuple(colors.index(color) if color[3] else -1
                                for color in rgba)
                if standard is None:
                    standard = indexes
                assert indexes == standard, name
    print('PASS: shared eight-point base, central Fim eye at 16 px, four-point amethyst, symmetry and outlines')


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
