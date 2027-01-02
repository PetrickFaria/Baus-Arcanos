"""Check the chest assets and the Central Arcana model boundaries."""
import argparse
from itertools import product
import json
import math
from pathlib import Path
import re
import subprocess
from zipfile import ZipFile

from PIL import Image
from chest_models import ROOT, STONES, PARTS
from chest_design import FOOT_HEIGHT, LID_CORNER_EDGE, LID_INLAY_EDGE, LID_SEAM, SIDES, model, resolved_model
from chest_texture_finish import reference
from copper_textures import recolor_amethyst
from check_metal_finish import verify_metal_finish
from check_texture_finish import APPROVED, verify_textures
from terminal_materials import TEXTURES, paint
from terminal_models import (BLOCKS, DIRECTIONS, connector, terminal, mounted_terminal,
                             connector_infill, connector_states, terminal_states)

PROJECT = Path(__file__).resolve().parents[1]
MODELS = ROOT / 'models/block'
ITEMS = ROOT / 'textures/item'
BLOCK_TEXTURES = ROOT / 'textures/block'
GEMS = ('ametista', 'ferro', 'ouro', 'esmeralda', 'diamante', 'netherita', 'fim')
SPRITE_SIZE = 64
JAVA = PROJECT / 'src/main/java/br/com/petrick/bausarcanos'
EPS = 1e-7
RELEASE_BASE = 'c706bc5025c62e7a85789925dba68d0c638d7932'


def check_scope():
    assets = ROOT.relative_to(PROJECT)
    allowed = {str((JAVA / name).relative_to(PROJECT)) for name in (
        'ArcaneScreen.java', 'ArcaneTerminalScreen.java', 'SlotCountText.java',
        'ArcaneTerminalMenu.java', 'TerminalPackets.java', 'TerminalGameTests.java')}
    allowed.update(str(assets / 'lang' / name) for name in ('en_us.json', 'pt_br.json'))
    last_release = 'eacdfa3d502a443d55f67d67304c6c1651a07d1e'
    changed = subprocess.check_output(['git', 'diff', '--name-only', last_release, '--', 'src'],
                                      cwd=PROJECT, text=True).splitlines()
    assert set(changed) <= allowed, set(changed) - allowed
    assert not (MODELS / 'stack_feet.json').exists()
    pt_br = f'{assets}/lang/pt_br.json'
    translations = json.loads(subprocess.check_output(['git', 'show', f'{RELEASE_BASE}:{pt_br}'], cwd=PROJECT))
    translations['item.bausarcanos.gema_cobre'] = 'Gema de Cobre'
    translations['tooltip.bausarcanos.stack_total'] = 'Quantidade total: %s'
    assert json.loads((PROJECT / pt_br).read_text()) == translations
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


def check_motion(body, lid):
    source = (JAVA / 'LidMotion.java').read_text()
    hy, hz = (float(re.search(r'HINGE_' + axis + r'=([.0-9]+)f/16f', source)[1]) for axis in 'YZ')
    assert LID_SEAM == hy
    # Only the front diamond extends below the split. It begins outside
    # the inset front skin and must keep clearing that skin while it rises.
    apron = [p for p in body if p['name'] in ('north', 'rune_north_north')]
    front = min(p['from'][2] for p in apron)
    roof = max(p['to'][1] for p in body)
    for element in lid:
        for _, y, z in vertices(element):
            assert z <= hz
            if y < hy - EPS:
                assert element['name'] in ('gem_front', 'setting_front')
                assert z < front
            for degree in range(91):
                angle = math.radians(degree)
                dy, dz = y - hy, z - hz
                rotated_y = hy + dy * math.cos(angle) - dz * math.sin(angle)
                rotated_z = hz + dy * math.sin(angle) + dz * math.cos(angle)
                assert rotated_y >= roof - EPS or rotated_z < front, (degree, element['name'])


def check_chest_surfaces():
    before = reference('bau_tampa', RELEASE_BASE).convert('RGBA')
    with Image.open(BLOCK_TEXTURES / 'bau_tampa.png') as top:
        assert top.size == before.size == (32, 32)
        assert top.tobytes() != before.tobytes()
        assert top.getchannel('A').getextrema() == (255, 255)
        for x, y in product(range(32), repeat=2):
            if not (10 <= x < 22 and 10 <= y < 22):
                assert top.getpixel((x, y)) == before.getpixel((x, y))
    common_mask = None
    for tier in STONES:
        stem = f'inlay_glow_{tier}.png'
        with Image.open(BLOCK_TEXTURES / stem) as texture:
            squares = texture.convert('RGBA')
        assert squares.size == (64, 64)
        alpha = squares.getchannel('A')
        if common_mask is None:
            common_mask = alpha
        assert alpha.tobytes() == common_mask.tobytes()
        corner = squares.crop((0, 0, 6, 6))
        assert len(corner.getcolors()) == 3
        for x, y in product((0, 2, 4), repeat=2):
            assert len(corner.crop((x, y, x + 2, y + 2)).getcolors()) == 1
        assert max(corner.getpixel((2, 2))[:3]) > max(corner.getpixel((0, 2))[:3]) > max(corner.getpixel((0, 0))[:3])

    for u, v in ((7, 15), (39, 15), (7, 47)):
        symbol = common_mask.crop((u, v, u + 18, v + 12))
        points = {(x, y) for x, y in product(range(18), range(12)) if symbol.getpixel((x, y))}
        assert len(list(components(points))) == 1
        assert points == {(17 - x, y) for x, y in points}
    lid = {(x, y) for x, y in product(range(32, 64), repeat=2) if common_mask.getpixel((x, y))}
    assert len(list(components(lid))) == 4
    assert lid == {(95 - x, y) for x, y in lid} == {(x, 95 - y) for x, y in lid}
    print('PASS: shared masks, lower symbols, matching three-tone corner inlays and preserved outer frame')


def check_tier(tier):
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
        parts[key] = data['elements']
        for part in data['elements']:
            for face in part['faces'].values():
                sprite = data['textures'][face['texture'][1:]].split(':')[1]
                assert (ROOT / f'textures/{sprite}.png').is_file()
                x, y, u, v = face['uv']
                assert 0 <= x < u <= 16 and 0 <= y < v <= 16
                expected = 15 if tier != 'vazio' and face['texture'] in ('#accent', '#glow', '#eye') else 0
                assert part.get('light_emission', 0) == expected
    moving_parts = parts['body'] + parts['lid']
    assert parts['full'][:len(moving_parts)] == moving_parts
    check_seam_backing(parts['full'][len(moving_parts):])
    item = json.loads((ROOT / f'models/item/bau_{tier}.json').read_text())
    check_hands(item, tier)
    states = json.loads((ROOT / f'blockstates/bau_{tier}.json').read_text())['variants']
    for i, side in enumerate(('north', 'east', 'south', 'west')):
        assert states[f'facing={side},tier={tier}'] == dict(model=item['parent'], y=i*90)
    feet = [p for p in parts['body'] if p['name'].startswith('foot_')]
    assert len(feet) == 4
    for foot in feet:
        assert foot['from'][1] == 0 and foot['to'][1] == FOOT_HEIGHT
        assert all(face['texture'] == '#foot' for face in foot['faces'].values())
        assert foot.get('light_emission', 0) == 0
    assert not any(p['name'].startswith(('vertex_', 'rune_vertex_')) for p in parts['body'])
    base = next(p for p in parts['body'] if p['name'] == 'base_rail')
    assert math.isclose(base['from'][1], (.13 + 1.58) / 2) and base['to'][1] == 1.58
    corners = [p for p in parts['lid'] if p['name'].startswith('vertex_up_')]
    assert len(corners) == 4
    for p in corners:
        assert p['to'][1] == 15
        assert all(math.isclose(b - a, LID_CORNER_EDGE) for a, b in zip(p['from'], p['to']))
        marks = [mark for mark in parts['lid'] if mark['name'].startswith('rune_' + p['name'] + '_')]
        assert len(marks) == 3
        for mark in marks:
            direction, face = next(iter(mark['faces'].items()))
            axis, sign = DIRECTIONS[direction]
            assert face['uv'] == [0, 0, 1.5, 1.5]
            assert math.isclose(mark['from'][axis], (p['to'] if sign > 0 else p['from'])[axis] + sign * .035)
            for i in range(3):
                if i != axis:
                    assert math.isclose(mark['to'][i] - mark['from'][i], LID_INLAY_EDGE)
                    assert math.isclose(mark['to'][i] + mark['from'][i], p['to'][i] + p['from'][i])
    above_front = next(p for p in parts['lid'] if p['name'] == 'rune_north_north')
    assert above_front['faces']['north']['uv'][1] == 1.5  # begins below the vertex tile
    assert not any(p['name'].startswith(('gem_', 'setting_')) for p in parts['body'])
    for name in ('gem_top', 'setting_top'):
        assert sum(p['name'] == name for p in parts['lid']) == (0 if tier == 'vazio' else 1)
    if tier == 'vazio':
        frame = [p for p in parts['lid'] if p['name'].startswith('setting_top_')]
        original = next(p for p in resolved_model('base', 'lid')['elements'] if p['name'] == 'setting_top')
        assert len(frame) == 4
        for axis in range(3):
            assert min(p['from'][axis] for p in frame) == original['from'][axis]
            assert max(p['to'][axis] for p in frame) == original['to'][axis]
        assert all(p['rotation'] == original['rotation'] for p in frame)
        assert all(not (p['from'][0] < 9.10 and p['to'][0] > 6.90
                        and p['from'][2] < 9.10 and p['to'][2] > 6.90) for p in frame)
        roof = next(p for p in parts['lid'] if p['name'] == 'roof_rail')
        assert (roof['from'][0] < 6.90 and roof['to'][0] > 9.10
                and frame[0]['from'][1] < roof['to'][1] < frame[0]['to'][1])
    front = next(p for p in parts['lid'] if p['name'] == 'gem_front')
    assert front['faces']['north']['texture'] == ('#eye' if tier == 'ender' else '#accent')
    check_parallel_faces(tier, parts['full'])
    check_lid_contact(parts['body'], parts['lid'])
    check_motion(parts['body'], parts['lid'])
    print(f'PASS {tier}: moving gems, four resized cubes and four neutral feet, clean lid motion')


def check_lid_contact(body, lid):
    fixed = {part['name']: part for part in body}
    moving = {part['name']: part for part in lid}
    for direction in SIDES:
        base, lid_panel = fixed[direction], moving[direction]
        strip = moving['lid_contact_' + direction]
        normal, sign = DIRECTIONS[direction]
        tangent = 2 - normal
        assert base['to'][1] == lid_panel['from'][1] == strip['from'][1] == strip['to'][1] == LID_SEAM
        assert set(strip['faces']) == {'down'}
        outside = 'from' if sign < 0 else 'to'
        assert (strip['from'][normal], strip['to'][normal]) == tuple(sorted(
            (base[outside][normal], lid_panel[outside][normal])))
        adjacent_rails = [fixed[f'{x}_{z}'] for x, z in product(('west', 'east'), ('north', 'south'))
                          if direction in (x, z)]
        left, right = sorted(adjacent_rails, key=lambda p: p['from'][tangent])
        assert strip['from'][tangent] == left['to'][tangent]
        assert strip['to'][tangent] == right['from'][tangent]
        for rail in adjacent_rails:
            upper = moving[rail['name']]
            assert rail['to'][1] == upper['from'][1] == LID_SEAM
            for corner in ('from', 'to'):
                assert rail[corner][::2] == upper[corner][::2]


def check_seam_backing(parts):
    # A continuous closed loop means the join has no exposed end at a corner.
    # Its faces are on independent depth planes and cover both sides of y=10.
    edges = {}
    assert len(parts) == 20
    for part in parts:
        assert part['name'].startswith('seam_backing_')
        assert part['from'][1] == LID_SEAM - .5 and part['to'][1] == LID_SEAM + .5
        assert len(part['faces']) == 1
        direction, face = next(iter(part['faces'].items()))
        assert direction in SIDES and face['texture'] == '#timber'
        assert all(1.09 < value < 14.91 for value in part['from'][::2] + part['to'][::2])
        axis, sign = DIRECTIONS[direction]
        assert part['from'][axis] == part['to'][axis]
        ends = part['from'][::2], part['to'][::2]
        start, end = ends if (axis == 0) == (sign > 0) else ends[::-1]
        assert start != end and tuple(start) not in edges
        edges[tuple(start)] = tuple(end)

    start = current = next(iter(edges))
    for _ in parts:
        current = edges.pop(current)
    assert current == start and not edges


def check_parallel_faces(name, elements):
    planes = {}
    for part in elements:
        if 'rotation' in part:
            continue
        low, high = part['from'], part['to']
        for direction in part['faces']:
            axis, sign = DIRECTIONS[direction]
            # A shared plane is safe only when the exposed rectangles do
            # not share any area, regardless of winding.
            plane = axis, (low if sign < 0 else high)[axis]
            rect = [(low[i], high[i]) for i in range(3) if i != axis]
            for other in planes.setdefault(plane, []):
                assert not all(min(b, d) - max(a, c) > EPS for (a, b), (c, d) in zip(rect, other)), (
                    name, direction, plane, rect, other)
            planes[plane].append(rect)


def check_network_art():
    for name, expected in zip(BLOCKS, (connector(), terminal())):
        block = json.loads((MODELS / f'{name}.json').read_text())
        assert block == expected
        check_parallel_faces(name, block['elements'])
        item = json.loads((MODELS.parent / 'item' / f'{name}.json').read_text())
        assert item['parent'] == f'bausarcanos:block/{name}' and 'elements' not in item
        for view in ('firstperson', 'thirdperson'):
            assert item['display'][view + '_righthand'] == item['display'][view + '_lefthand']
        # Both item meshes are symmetric around x=8/y=8. The GUI
        # transforms must project their material bounding centres to 0, 0.
        gui = item['display']['gui']
        pitch, yaw, roll = map(math.radians, gui['rotation'])
        assert roll == 0
        parts = block['elements']
        depth = (min(p['from'][2] for p in parts) + max(p['to'][2] for p in parts)) / 2 - 8
        x = depth * math.sin(yaw)
        y = -depth * math.cos(yaw) * math.sin(pitch)
        assert all(abs(offset + actual * scale) < .001
                   for offset, actual, scale in zip(gui['translation'], (x, y), gui['scale']))
        if name == 'conector_arcano':
            diamonds = [p for p in parts if 'rotation' in p]
            assert len(diamonds) == 20
            for face in ('north', 'east', 'south', 'west', 'up', 'down'):
                crystals = sum(p['faces'].get(face, {}).get('texture') == '#amethyst' for p in parts)
                lights = sum(p['faces'].get(face, {}).get('texture') == '#light' for p in parts)
                assert (crystals, lights) == ((0, 0) if face == 'down' else (4, 8))
            for axis in range(3):
                assert min(p['from'][axis] for p in parts) == 0
                assert max(p['to'][axis] for p in parts) == 16
        else:
            corners = [p for p in parts if p['faces'].get('north', {}).get('texture') == '#corner']
            assert len(corners) == 4 and all(p['from'][2] == 14.4 and p['to'][2] == 16 for p in corners)
            assert all(min(p['from'][axis] for p in parts) == 2.5 for axis in (0, 1))
            assert all(max(p['to'][axis] for p in parts) == 13.5 for axis in (0, 1))
            assert sum(p['faces'].get('north', {}).get('texture') == '#square' for p in parts) == 9
            assert sum(p['faces'].get('north', {}).get('texture') == '#light' for p in parts) == 8

    installed = json.loads((MODELS / 'central_arcana_instalada.json').read_text())
    assert installed == mounted_terminal()
    original = terminal()['elements']
    visible_parts = []
    for element in original:
        faces = {direction: face for direction, face in element['faces'].items() if direction != 'south'}
        if faces:
            visible_parts.append(element | {'faces': faces})
    assert installed['elements'] == visible_parts
    check_parallel_faces('central_arcana_instalada', installed['elements'])

    infill = json.loads((MODELS / 'conector_arcano_preenchimento.json').read_text())
    assert infill == connector_infill() and len(infill['elements']) == 1
    contact, = infill['elements']
    assert set(contact['faces']) == {'north', 'west', 'east', 'up', 'down'}
    assert contact['from'] == [2.5, 2.5, 0] and contact['to'] == [13.5, 13.5, .89]
    assert all(2.5 <= value <= 13.5 for part in installed['elements'] for value in part['from'][:2] + part['to'][:2])
    assert max(part['to'][2] for part in installed['elements']) == 16
    assert not any(part.get('light_emission') for part in infill['elements'])
    assert json.loads((ROOT / 'blockstates/conector_arcano.json').read_text()) == connector_states()
    assert json.loads((ROOT / 'blockstates/central_arcana.json').read_text()) == terminal_states()
    check_parallel_faces('conector com preenchimento', connector()['elements'] + infill['elements'])

    expected = paint()
    with Image.open(BLOCK_TEXTURES / 'inlay_base.png') as amethyst:
        assert amethyst.size == (32, 32)
        for name in TEXTURES:
            with Image.open(BLOCK_TEXTURES / f'{name}.png') as texture:
                assert texture.size == amethyst.size and texture.mode == 'RGB'
                assert texture.tobytes() == expected[name].tobytes()
    print('PASS: 32 px textures, shared block and item meshes, isolated lights and nonoverlapping faces')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--sprites-zip', type=Path, help='compare PNG bytes against the supplied ZIP')
    args = parser.parse_args()
    check_scope()
    check_gems(args.sprites_zip)
    check_copper_palette()
    check_network_art()
    check_chest_surfaces()
    for tier in STONES:
        check_tier(tier)
    verify_textures(APPROVED)
    verify_metal_finish()
