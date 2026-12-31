"""Check the chest assets and the Central Arcana model boundaries."""
import argparse
from itertools import combinations, product
from io import BytesIO
import json
import math
from pathlib import Path
import re
import subprocess
from zipfile import ZipFile

from PIL import Image
from chest_models import ROOT, STONES, STANDARD, PARTS, glow_sheet, sheet, model, resolved_model
from copper_textures import recolor_amethyst
from check_metal_finish import verify_metal_finish
from check_texture_finish import APPROVED, verify_textures
from terminal_materials import FACES, TEXTURES

PREVIOUS_RELEASE = 'ad671d0e4343083dc40754f900e22b12ede661a5'
MIGRATION_BASE = 'bfb0833fff27846102b5b6f66ad006c1b0345d0c'
MATERIALS_BASE = '61ac3f9a69f8f326fe36361f5315316bf89792d7'
PROJECT = Path(__file__).resolve().parents[1]
MODELS = ROOT / 'models/block'
ITEMS = ROOT / 'textures/item'
BLOCK_TEXTURES = ROOT / 'textures/block'
GEMS = ('ametista', 'ferro', 'ouro', 'esmeralda', 'diamante', 'netherita', 'fim')
SPRITE_SIZE = 64
JAVA = PROJECT / 'src/main/java/br/com/petrick/bausarcanos'
AXES = [('west', 'east'), ('down', 'up'), ('north', 'south')]
EPS = 1e-7


def previous_resource(path):
    name = path.relative_to(PROJECT).as_posix()
    return subprocess.check_output(['git', 'show', f'{PREVIOUS_RELEASE}:{name}'], cwd=PROJECT)


def without_overlay_depth_offset(part):
    """Reverse only the 0.075 model unit translation of the emissive overlays."""
    if part.get('light_emission') != 15:
        return part
    direction, face = next(iter(part['faces'].items()))
    assert len(part['faces']) == 1 and face['texture'] in ('#amethyst', '#light')
    axis = next(i for i, pair in enumerate(AXES) if direction in pair)
    delta = -.075 if direction == AXES[axis][0] else .075
    restored = part.copy()
    for key in ('from', 'to'):
        restored[key] = part[key].copy()
        restored[key][axis] = round(part[key][axis] - delta, 4)
    return restored


def check_scope():
    assets = ROOT.relative_to(PROJECT)
    paths = subprocess.check_output(['git', 'ls-tree', '-r', '--name-only', MIGRATION_BASE, str(assets)],
                                    cwd=PROJECT, text=True).splitlines()
    for name in paths:
        path = PROJECT / name
        if path.parent == BLOCK_TEXTURES and path.stem in TEXTURES:
            continue
        previous = subprocess.check_output(['git', 'show', f'{MIGRATION_BASE}:{name}'], cwd=PROJECT)
        if path.parent == ROOT / 'blockstates' and path.stem.startswith('bau_'):
            blockstate = json.loads(path.read_text())
            for i, side in enumerate(('north', 'east', 'south', 'west')):
                assert blockstate['variants'].pop(f'facing={side},tier=cobre') == {
                    'model': 'bausarcanos:block/full_cobre', 'y': i * 90}
            assert blockstate == json.loads(previous), name
            continue
        if path.parent == ROOT / 'lang':
            lang = json.loads(path.read_text())
            for key in ('block.bausarcanos.bau_cobre', 'item.bausarcanos.gema_cobre'):
                assert lang.pop(key).strip()
            source = json.loads(previous)
            assert 'Ameth' in lang['block.bausarcanos.bau_base'] or 'Ametista' in lang['block.bausarcanos.bau_base']
            source['block.bausarcanos.bau_base'] = lang['block.bausarcanos.bau_base']
            assert lang == source, name
            continue
        if path.parent != MODELS:
            assert previous == path.read_bytes(), name
            continue
        source = json.loads(previous)
        target = json.loads(path.read_text())
        if path.stem in ('conector_arcano', 'central_arcana'):
            target['elements'] = [without_overlay_depth_offset(part) for part in target['elements']]
        for model in (source, target):
            for part in model.get('elements', []):
                if 'neoforge_data' in part:
                    assert path.stem in ('conector_arcano', 'central_arcana') and part['light_emission'] == 15
                    assert part.pop('neoforge_data') == {'ambient_occlusion': False}
                part.pop('light_emission', None)
                for face in part['faces'].values():
                    face.pop('emissivity', None)
        assert source == target, f'{name}: model geometry or materials changed'
    for path in (ROOT / 'models/item').glob('*.json'):
        definition = json.loads((ROOT / 'items' / path.name).read_text())
        assert definition['model'] == {'type': 'minecraft:model', 'model': f'bausarcanos:item/{path.stem}'}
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


def check_gems(source_zip):
    coords = set(product(range(SPRITE_SIZE), repeat=2))
    center = (SPRITE_SIZE - 1) / 2
    shared_alpha = None
    if source_zip:
        with ZipFile(source_zip) as archive:
            for name in GEMS:
                filename = f'gema_{name}.png'
                assert (ITEMS / filename).read_bytes() == archive.read(filename), name
        print('PASS: all seven installed PNGs match the supplied ZIP bytes')

    for name in (*GEMS, 'cobre'):
        with Image.open(ITEMS / f'gema_{name}.png') as image:
            assert image.format == 'PNG' and image.mode == 'RGBA'
            assert image.size == (SPRITE_SIZE, SPRITE_SIZE)
            alpha = image.getchannel('A')
            assert {a for _, a in alpha.getcolors()} == {0, 255}
            pixels = {p for p in coords if alpha.getpixel(p)}
            assert len(list(components(pixels))) == 1, (name, 'stray opaque pixels')
            assert len(list(components(coords - pixels))) == 1, (name, 'holes')
            # The tips separate beyond radius 19 on the approved silhouette.
            outer = {(x, y) for x, y in pixels if (x-center)**2 + (y-center)**2 > 19**2}
            tips = list(components(outer))
            sectors = set()
            for tip in tips:
                dx = sum(x-center for x, _ in tip)
                dy = sum(y-center for _, y in tip)
                sectors.add(round(math.atan2(dy, dx) / (math.pi / 4)) % 8)
            assert len(tips) == 8 and sectors == set(range(8)), (name, sectors)
            if shared_alpha is None:
                shared_alpha = alpha.tobytes()
            assert alpha.tobytes() == shared_alpha, name
    print('PASS: eight 64 px textures with identical eight-point silhouettes and transparent backgrounds')


def check_copper_palette():
    for folder, source, copper in (
        (ITEMS, 'gema_ametista', 'gema_cobre'),
        (ROOT / 'textures/block', 'accent_base', 'accent_cobre'),
    ):
        with Image.open(folder / f'{source}.png') as amethyst, Image.open(folder / f'{copper}.png') as texture:
            assert texture.tobytes() == recolor_amethyst(amethyst).tobytes()
    print('PASS: copper gem and chest accent differ from the Amethyst artwork by palette only')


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


def visible_parts(parts):
    # The glow is a transparent decal hovering immediately over the original surface.
    result = json.loads(json.dumps([part for part in parts if not part['name'].startswith('rune_')]))
    for part in result:
        part.pop('light_emission', None)
        for face in part['faces'].values():
            face.pop('emissivity', None)
    return result


def check_tier(tier):
    with Image.open(ROOT / f'textures/block/inlay_{tier}.png') as atlas:
        assert atlas.size == (32, 32) and atlas.mode == 'RGB'
        assert atlas.tobytes() == sheet(tier).tobytes()
        if tier != 'vazio':
            with Image.open(ROOT / f'textures/block/inlay_glow_{tier}.png') as glow:
                assert glow.mode == 'RGBA' and glow.size == atlas.size
                assert glow.tobytes() == glow_sheet(tier).tobytes()
                source = 'base' if tier in STANDARD else tier
                approved = Image.open(BytesIO(previous_resource(ROOT / f'textures/block/inlay_{source}.png')))
                palette = {tuple(bytes.fromhex(color)) for color in STONES[source][0].split()}
                for old_rgb, rgb, (r, g, b, alpha) in zip(
                    approved.get_flattened_data(), atlas.get_flattened_data(), glow.get_flattened_data()
                ):
                    assert alpha == (255 if old_rgb in palette else 0)
                    assert rgb == ((r, g, b) if alpha else old_rgb)
    parts = {}
    for key in PARTS:
        path = MODELS / f'{key}_{tier}.json'
        data = json.loads(path.read_text())
        assert data == model(tier, key), (tier, key, 'regenerate assets')
        if 'parent' in data:
            assert data['parent'] == f'bausarcanos:block/{key}_base'
            parent = json.loads((MODELS / f'{key}_base.json').read_text())
            data = parent | {'textures': parent['textures'] | data['textures']}
        assert data == resolved_model(tier, key)
        parts[key] = visible_parts(data['elements'])
        source = 'base' if tier in STANDARD else tier
        previous = json.loads(previous_resource(MODELS / f'{key}_{source}.json'))
        assert parts[key] == visible_parts(previous['elements']), f'{tier} {key} geometry drifted from {source}'
        for part in data['elements']:
            for face in part['faces'].values():
                sprite = data['textures'][face['texture'][1:]].split(':')[1]
                assert (ROOT / f'textures/{sprite}.png').is_file()
                x, y, u, v = face['uv']
                assert 0 <= x < u <= 16 and 0 <= y < v <= 16
                if face['texture'] == '#accent':
                    assert sprite == 'block/accent_' + tier
                    assert part['name'] in ('setting', 'crown', 'gem')
                expected = 15 if tier != 'vazio' and face['texture'] in ('#accent', '#glow') else 0
                assert part.get('light_emission', 0) == expected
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


def check_terminal_art():
    path = MODELS / 'central_arcana.json'
    central = json.loads(path.read_text())
    placed = [e for e in central['elements'] if not e.get('light_emission')]
    actual = [(min(e['from'][i] for e in placed), max(e['to'][i] for e in placed)) for i in range(3)]
    assert actual == [(1.16, 14.84), (1.16, 14.84), (14.42, 16)], actual

    for name in ('conector_arcano', 'central_arcana'):
        for path in (MODELS / f'{name}.json', MODELS.parent / 'item' / f'{name}.json'):
            original = subprocess.check_output(
                ['git', 'show', f'{MATERIALS_BASE}:{path.relative_to(PROJECT).as_posix()}'], cwd=PROJECT)
            assert original == path.read_bytes(), f'{name}: approved model or offsets changed'
        item = json.loads((MODELS.parent / 'item' / f'{name}.json').read_text())
        rotation = item['display']['gui']['rotation']
        scale = item['display']['gui']['scale']
        move = item['display']['gui']['translation']
        assert rotation[2] == 0
        a, b = map(math.radians, rotation[:2])
        elements = item.get('elements', json.loads((MODELS / f'{name}.json').read_text())['elements'])
        projected = [[], []]
        for element in elements:
            assert 'rotation' not in element
            for x, y, z in product(*zip(element['from'], element['to'])):
                x, y, z = x - 8, y - 8, z - 8
                dx = x * math.cos(b) + z * math.sin(b)
                dz = -x * math.sin(b) + z * math.cos(b)
                dy = y * math.cos(a) - dz * math.sin(a)
                for axis, value in enumerate((dx, dy)):
                    projected[axis].append(value * scale[axis] + move[axis])
        # One model unit equals one unscaled GUI pixel. Allow rounding below 0.02 pixels.
        for edge in projected:
            assert abs(min(edge) + max(edge)) < .04, (name, min(edge), max(edge))
    print('PASS: installed panel casing and both projected item silhouettes are unchanged')


def check_network_textures():
    textures = {name: Image.open(BLOCK_TEXTURES / f'{name}.png') for name in TEXTURES}
    with Image.open(BLOCK_TEXTURES / 'inlay_base.png') as amethyst:
        assert amethyst.size == (32, 32)
        assert all(texture.size == amethyst.size for texture in textures.values())

    masks = {}
    for name, bases, motifs in (
            ('conector_luz', FACES, 4),
            ('conector_ametista_luz', FACES, 4),
            ('central_luz', ('central_frente',), 6)):
        texture = textures[name]
        assert texture.mode == 'RGBA' and set(texture.getchannel('A').get_flattened_data()) == {0, 255}
        active = {(x, y): texture.getpixel((x, y))[:3]
                  for x, y in product(range(32), repeat=2) if texture.getpixel((x, y))[3]}
        assert len(set(active.values())) >= 3
        for base in bases:
            assert all(textures[base].getpixel(pixel) == rgb for pixel, rgb in active.items())
        masks[name] = active
        # Each illuminated detail occupies one isolated, connected group of texels.
        remaining = set(active)
        groups = 0
        while remaining:
            groups += 1
            pending = [remaining.pop()]
            while pending:
                x, y = pending.pop()
                neighbours = remaining & {(x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)}
                remaining.difference_update(neighbours)
                pending.extend(neighbours)
        assert groups == motifs, (name, groups)
    assert masks['conector_luz'].keys().isdisjoint(masks['conector_ametista_luz'])
    print('PASS: 32 px materials, isolated luminous motifs and pixel-aligned masks')


def check_connector_amethyst():
    path = MODELS / 'conector_arcano.json'
    original = json.loads(previous_resource(path))
    current = json.loads(path.read_text())
    for before, after in zip(original['elements'], current['elements']):
        after = without_overlay_depth_offset(after)
        assert before == {key: value for key, value in after.items() if key not in ('light_emission', 'neoforge_data')}
    for name, key in original['textures'].items():
        assert current['textures'][name] == key
    extra = current['elements'][len(original['elements']):]
    assert extra and {direction for part in extra for direction in part['faces']} == {
        direction for pair in AXES for direction in pair
    }
    for part in extra:
        assert len(part['faces']) == 1
        for face in part['faces'].values():
            assert face['texture'] == '#amethyst' and part['light_emission'] == 15
    print('PASS: all six connector faces retain their localized amethyst geometry')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--sprites-zip', type=Path, help='compare PNG bytes against the supplied ZIP')
    args = parser.parse_args()
    check_scope()
    check_gems(args.sprites_zip)
    check_copper_palette()
    check_terminal_art()
    check_network_textures()
    check_connector_amethyst()
    for tier in STONES:
        check_tier(tier)
    verify_textures(APPROVED)
    verify_metal_finish()
