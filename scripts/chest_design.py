"""The approved six-view design, shared by all nine tiers."""
import json
from itertools import product
from math import sqrt

from PIL import Image, ImageDraw

from chest_models import ROOT, PARTS, STONES, DISPLAY, material, box
from terminal_models import DIRECTIONS, fitted_uv
from terminal_materials import oak, stone

SIDES = ('north', 'south', 'west', 'east')
LID_CORNER_EDGE = 2.40625
LID_INLAY_EDGE = .9875
FOOT_HEIGHT = .90
LID_SEAM = 10
BODY_PANEL_INSET = 1.49
LID_PANEL_INSET = 1.38
RAIL_MIN, RAIL_MAX, RAIL_WIDTH = 1.09, 14.91, 1.3
TILES = {'front': (0, 0), 'back': (32, 0), 'side': (0, 32), 'top': (32, 32)}
PANELS = {'north': 'front', 'south': 'back', 'west': 'side', 'east': 'side'}
STRUCTURE = ('frente', 'tras', 'lado', 'tampa', 'fundo', 'pedra', 'vertice', 'moldura', 'dobradica', 'olho')
PANEL_FILES = dict(zip(TILES, STRUCTURE))
STONE = ('#383344', '#454052', '#514b5f', '#5c556a', '#6e657a')
CORNER = ('#575061', '#655d72', '#736982', '#81758f', '#9486a1')


def outline(draw, x0, y0, x1, y1, stepped=False):
    dark, mid, light = '#a66527', '#d48c32', '#f4b55a'
    if stepped:
        draw.polygon(((x0, y0), (x1, y0), (x1, y1 - 2), (x1 - 2, y1 - 2),
                      (x1 - 2, y1), (x0 + 2, y1), (x0 + 2, y1 - 2), (x0, y1 - 2)), outline=dark, width=2)
        draw.line(((x0 + 1, y1 - 3), (x0 + 1, y0 + 1), (x1 - 1, y0 + 1), (x1 - 1, y1 - 3)), fill=light)
        draw.line(((x0 + 1, y1 - 3), (x0 + 3, y1 - 3), (x0 + 3, y1 - 1),
                   (x1 - 3, y1 - 1), (x1 - 3, y1 - 3), (x1 - 1, y1 - 3)), fill=mid)
    else:
        draw.rectangle((x0, y0, x1, y1), outline=dark, width=2)
        draw.line(((x0 + 1, y1 - 1), (x0 + 1, y0 + 1), (x1 - 1, y0 + 1)), fill=light)
        draw.line(((x0 + 2, y1 - 1), (x1 - 1, y1 - 1), (x1 - 1, y0 + 2)), fill=mid)


def timber():
    return oak('#28170f', '#321b10', '#412519', '#4d2c1e', '#553322')


def panel(kind):
    image = timber()
    draw = ImageDraw.Draw(image)
    if kind in ('front', 'back', 'side'):
        outline(draw, 5, 6, 26, 11)
        outline(draw, 5, 13, 26, 28, stepped=True)
    else:
        edging = stone(STONE)
        for bounds in ((0, 0, 32, 4), (0, 28, 32, 32), (0, 4, 4, 28), (28, 4, 32, 28)):
            image.paste(edging.crop(bounds), bounds[:2])
        outline(draw, 4, 4, 27, 27)
        if kind == 'top':
            for bounds in ((15, 5, 16, 14), (15, 17, 16, 26), (5, 15, 14, 16), (17, 15, 26, 16)):
                draw.rectangle(bounds, fill='#ba7b32')
                x, y, x1, y1 = bounds
                draw.line((x, y, x1 if x1 - x > y1 - y else x, y if x1 - x > y1 - y else y1),
                          fill='#e8ac50')
    return image


def rune_sheet(tier):
    colors = ['#' + rgb for rgb in STONES[tier][0].split()]
    if tier == 'vazio':
        colors = ['#24212a', '#38323f', '#51495a']
    atlas = Image.new('RGBA', (64, 64))
    for kind, origin in TILES.items():
        image = Image.new('RGBA', (32, 32))
        draw = ImageDraw.Draw(image)

        def bar(x0, y0, x1, y1, shade=1):
            draw.rectangle((x0, y0, x1, y1), fill=colors[shade])
            if shade == 1:
                draw.line((x0, y0, x1, y0), fill=colors[2])

        if kind == 'front':
            for x in (8, 20):
                bar(x, 8, x + 3, 9)
                bar(x, 17, x + 3, 18)
            bar(10, 21, 14, 22)
            bar(17, 21, 21, 22)
            bar(13, 22, 14, 24)
            bar(17, 22, 18, 24)
            bar(14, 24, 17, 25)
        elif kind == 'back':
            bar(8, 8, 14, 9)
            bar(15, 8, 16, 9, shade=0)
            bar(17, 8, 23, 9)
            bar(11, 16, 20, 17)
            bar(14, 18, 17, 19)
            bar(14, 22, 17, 23)
            bar(11, 24, 20, 25)
        elif kind == 'side':
            bar(8, 8, 23, 9)
            for x, y, length in ((8, 17, 4), (11, 19, 3), (13, 21, 3), (14, 23, 4),
                                 (16, 21, 3), (18, 19, 3), (20, 17, 4)):
                bar(x, y, x + length - 1, y + 1)
            # A separately sampled four-pixel tile for the three corner faces.
            draw.rectangle((0, 28, 3, 31), fill=colors[0])
            draw.rectangle((1, 29, 2, 30), fill=colors[2])
            draw.point((2, 30), fill=colors[1])
        else:
            for x, y, sign, rise in ((8, 8, 1, 1), (23, 8, -1, 1),
                                     (8, 23, 1, -1), (23, 23, -1, -1)):
                u, v = sorted((x, x + 4 * sign))
                a, b = sorted((y, y + 4 * rise))
                bar(u, min(y, y + rise), v, max(y, y + rise))
                bar(min(x, x + sign), a, max(x, x + sign), b)
        atlas.paste(image, origin)
    return atlas


def eye():
    image = Image.new('RGB', (32, 32))
    for u, v in product(range(32), repeat=2):
        # The mounting prism rotates by 45 degrees. The inverse on the
        # texture keeps the slit vertical on the assembled chest.
        x, y = (u - v) / sqrt(2), (u + v - 31) / sqrt(2)
        distance = abs(x) + .65 * abs(y)
        color = '#1c6430' if distance > 12 else '#368d30'
        if abs(y) + abs(x) * .45 < 11:
            color = '#64c33a' if y > 2 else '#a8e74b'
        if abs(x) < (2.55 if abs(y) < 6 else 1.05) and abs(y) < 9.5:
            color = '#100f16'
        if -7 < x < -4.3 and -6 < y < -3.4:
            color = '#dbf79b'
        image.putpixel((u, v), tuple(bytes.fromhex(color[1:])))
    return image


def structure():
    textures = {PANEL_FILES[k]: panel(k) for k in TILES}
    hinge = Image.new('RGB', (32, 32), '#756c80')
    draw = ImageDraw.Draw(hinge)
    for y0, y1, color in ((0, 4, '#ada7b9'), (5, 11, '#8e859e'), (12, 16, '#534d61'),
                          (17, 24, '#81768f'), (25, 31, '#60576e')):
        draw.rectangle((0, y0, 31, y1), fill=color)
    draw.line((1, 1, 1, 30), fill='#b8b1c4', width=2)
    draw.line((30, 1, 30, 31), fill='#484353', width=2)
    textures.update({
        'fundo': panel('bottom'),
        'pedra': stone(STONE),
        'vertice': stone(CORNER),
        'moldura': oak('#946125', '#aa6a2c', '#c08437', '#d79744', '#edb459'),
        'dobradica': hinge,
        'olho': eye(),
    })
    return textures


def world_skin(direction, texture, low, high):
    return material(texture, fitted_uv(direction, low, high))


def volume(name, low, high, texture, directions=DIRECTIONS):
    return box(name, low, high, {d: world_skin(d, texture, low, high) for d in directions})


def surface(direction, kind, low, high):
    x, y = TILES[kind]
    uv = fitted_uv(direction, low, high)
    return {'texture': '#glow', 'uv': [offset / 4 + value / 2 for offset, value in zip((x, y, x, y), uv)]}


def rune(part, direction, kind, y_range=None):
    axis, sign = DIRECTIONS[direction]
    low, high = part['from'].copy(), part['to'].copy()
    if y_range is not None:
        low[1], high[1] = y_range
    plane = (high if sign > 0 else low)[axis] + sign * .043
    low[axis] = high[axis] = plane
    if kind == 'front' and low[1] > 10:
        # The new vertex inlay occupies atlas texels 0..5 in both axes.
        # Exclude that storage tile from the upper front panel's UV window.
        high[1] = 13
    face = surface(direction, kind, low, high)
    return box('rune_' + part['name'] + '_' + direction, low, high, {direction: face})


def rails(y0, y1):
    for x, dx in ((RAIL_MIN, 'west'), (RAIL_MAX - RAIL_WIDTH, 'east')):
        for z, dz in ((RAIL_MIN, 'north'), (RAIL_MAX - RAIL_WIDTH, 'south')):
            yield volume(dx + '_' + dz, [x, y0, z], [x + RAIL_WIDTH, y1, z + RAIL_WIDTH], 'stone', SIDES)


def feet():
    for x, dx in ((1, 'west'), (13.25, 'east')):
        for z, dz in ((1, 'north'), (13.25, 'south')):
            yield volume(f'foot_{dx}_{dz}', [x, 0, z], [x + 1.75, FOOT_HEIGHT, z + 1.75], 'foot')


def lid_corners():
    edge = LID_CORNER_EDGE
    inset = (edge - LID_INLAY_EDGE) / 2
    for x, dx in ((1, 'west'), (15 - edge, 'east')):
        for z, dz in ((1, 'north'), (15 - edge, 'south')):
            key = f'vertex_up_{dx}_{dz}'
            low, high = [x, 15 - edge, z], [x + edge, 15, z + edge]
            yield volume(key, low, high, 'corner')
            # One glow quad per exposed face, centred on the solid cube.
            for direction in (dx, 'up', dz):
                axis, sign = DIRECTIONS[direction]
                mark_low = [c + inset for c in low]
                mark_high = [c - inset for c in high]
                mark_low[axis] = mark_high[axis] = (high if sign > 0 else low)[axis] + sign * .035
                yield box('rune_' + key + '_' + direction, mark_low, mark_high,
                          {direction: material('glow', (0, 0, 1.5, 1.5))})


def panel_piece(direction, y0, y1, inset):
    lo, hi = 2.26, 13.74
    near, far = inset, lo
    low, high, inner = {
        'north': ([lo, y0, near], [hi, y1, far], 'south'),
        'south': ([lo, y0, 16 - far], [hi, y1, 16 - near], 'north'),
        'west': ([near, y0, lo], [far, y1, hi], 'east'),
        'east': ([16 - far, y0, lo], [16 - near, y1, hi], 'west'),
    }[direction]
    part = volume(direction, low, high, 'timber', (inner, 'up'))
    part['faces'][direction] = world_skin(direction, PANELS[direction], low, high)
    return part


def lid_contact(direction):
    # Close only the overhang between the lid and body panels. The strip
    # ends at the body's exposed rim, with no coplanar faces under it.
    axis, sign = DIRECTIONS[direction]
    lo, hi = RAIL_MIN + RAIL_WIDTH, RAIL_MAX - RAIL_WIDTH
    low, high = [lo, LID_SEAM, lo], [hi, LID_SEAM, hi]
    if sign < 0:
        low[axis], high[axis] = LID_PANEL_INSET, BODY_PANEL_INSET
    else:
        low[axis], high[axis] = 16 - BODY_PANEL_INSET, 16 - LID_PANEL_INSET
    return volume('lid_contact_' + direction, low, high, 'timber', ('down',))


def seam_backing():
    # The inset band follows the panels and the four corner rails. It spans
    # the seam without sharing a plane with either exterior mesh.
    corner, shoulder, panel = 1.125, 2.375, 1.53125
    profile = [(corner, corner), (shoulder, corner), (shoulder, panel),
               (16 - shoulder, panel), (16 - shoulder, corner), (16 - corner, corner)]
    for side in ('north', 'east', 'south', 'west'):
        for index, ((x, z), (end_x, end_z)) in enumerate(zip(profile, profile[1:])):
            if x == end_x:
                face = 'east' if end_z > z else 'west'
            else:
                face = 'north' if end_x > x else 'south'
            low = [min(x, end_x), LID_SEAM - .5, min(z, end_z)]
            high = [max(x, end_x), LID_SEAM + .5, max(z, end_z)]
            yield volume(f'seam_backing_{side}_{index}', low, high, 'timber', (face,))
        profile = [(16 - z, x) for x, z in profile]


def hinge(mobile):
    for x in (3.35, 10.6):
        y0, y1 = (10.02, 10.60) if mobile else (9.42, 9.985)
        part = box('hinge_' + str(x), [x, y0, 14.37], [x + 2.05, y1, 15.04], {
            d: material('hinge', (0, 0, 16, 16)) for d in ('south', 'east', 'west', 'up', 'down')
        })
        yield part


def jewel(name, edge, start, end, material_name, top):
    if top:
        center = [8, start, 8]
        low, high = [8-edge, start, 8-edge], [8+edge, end, 8+edge]
        outside, inner, axis = 'up', 'down', 'y'
    else:
        center = [8, 9.56, start]
        low, high = [8-edge, center[1]-edge, start], [8+edge, center[1]+edge, end]
        outside, inner, axis = 'north', 'south', 'z'
    faces = {d: material(material_name, (6, 6, 8, 10)) for d in DIRECTIONS if d != inner}
    faces[outside] = material(material_name, (1, 1, 15, 15))
    if not top and material_name == 'gold':
        faces[inner] = material('gold')
    return box(name, low, high, faces, {'origin': center, 'axis': axis, 'angle': 45})


def empty_setting(setting, opening):
    # Keep the perimeter and texture sampling of the original mount.
    # The cutout follows the former gem's footprint down to the existing wood.
    x, y, z = setting['from']
    X, Y, Z = setting['to']
    a, b = 8 - opening, 8 + opening
    strips = (
        ('north', [x, y, z], [X, Y, a], ('up', 'north', 'west', 'east', 'south')),
        ('south', [x, y, b], [X, Y, Z], ('up', 'south', 'west', 'east', 'north')),
        ('west', [x, y, a], [a, Y, b], ('up', 'west', 'east')),
        ('east', [b, y, a], [X, Y, b], ('up', 'east', 'west')),
    )
    for name, low, high, directions in strips:
        faces = {}
        for direction in directions:
            u, v, U, V = fitted_uv(direction, setting['from'], setting['to'])
            s, t, S, T = fitted_uv(direction, low, high)
            x0, y0, x1, y1 = setting['faces'][direction]['uv']
            us, vs = (x1 - x0) / (U - u), (y1 - y0) / (V - v)
            faces[direction] = material('gold', (
                x0 + (s - u) * us, y0 + (t - v) * vs,
                x0 + (S - u) * us, y0 + (T - v) * vs))
        yield box('setting_top_' + name, low, high, faces, setting['rotation'])


def body():
    base = volume('base_rail', [1.12, .855, 1.12], [14.88, 1.58, 14.88], 'stone', SIDES)
    base['faces']['up'] = material('timber')
    base['faces']['down'] = world_skin('down', 'bottom', base['from'], base['to'])
    yield base
    yield from rails(1.49, LID_SEAM)
    for direction in SIDES:
        part = panel_piece(direction, 1.50, LID_SEAM, BODY_PANEL_INSET)
        yield part
        yield rune(part, direction, PANELS[direction], y_range=(1.50, 9.94))
    yield from feet()
    yield from hinge(False)


def lid(tier):
    roof = volume('roof_rail', [1.12, 13.50, 1.12], [14.88, 14.62, 14.88], 'stone', SIDES)
    roof['faces']['up'] = world_skin('up', 'top', roof['from'], roof['to'])
    yield roof
    yield rune(roof, 'up', 'top')
    yield volume('lining', [1.425, 10.04, 1.425], [14.575, 13.51, 14.575], 'timber', ('down',))
    yield from rails(LID_SEAM, 13.54)
    for direction in SIDES:
        part = panel_piece(direction, LID_SEAM, 13.53, LID_PANEL_INSET)
        part['faces'].pop('up')
        yield part
        yield lid_contact(direction)
        yield rune(part, direction, PANELS[direction], y_range=(10.04, 13.53))
    yield from lid_corners()
    yield from hinge(True)
    setting = jewel('setting_top', 1.43, 14.58, 14.84, 'gold', True)
    gem_edge = 1.10
    if tier == 'vazio':
        yield from empty_setting(setting, gem_edge)
    else:
        yield setting
        yield jewel('gem_top', gem_edge, 14.84, 15.02, 'accent', True)
    yield jewel('setting_front', 1.46, .61, 1.40, 'gold', False)
    yield jewel('gem_front', 1.10, .42, .61, 'eye' if tier == 'ender' else 'accent', False)


def resolved_model(tier, part):
    elements = (list(body()) if part != 'lid' else []) + (list(lid(tier)) if part != 'body' else [])
    if tier != 'vazio':
        for element in elements:
            if all(face['texture'] in ('#glow', '#accent', '#eye') for face in element['faces'].values()):
                element.update(light_emission=15, shade=False, neoforge_data={'ambient_occlusion': False})
    keys = {
        'front': 'bau_frente', 'back': 'bau_tras', 'side': 'bau_lado', 'top': 'bau_tampa',
        'bottom': 'bau_fundo', 'stone': 'bau_pedra', 'corner': 'bau_vertice', 'foot': 'metal',
        'timber': 'conector_frente',
        'gold': 'bau_moldura', 'hinge': 'bau_dobradica', 'eye': 'bau_olho', 'particle': 'bau_pedra',
        'accent': 'accent_' + tier, 'glow': 'inlay_glow_' + tier,
    }
    data = {'ambientocclusion': True, 'render_type': 'minecraft:cutout',
            'textures': {key: 'bausarcanos:block/' + name for key, name in keys.items()}, 'elements': elements}
    if part == 'full':
        elements.extend(seam_backing())
        data['display'] = {name: {'rotation': r, 'translation': t, 'scale': [s] * 3}
                           for name, (r, t, s) in DISPLAY.items()}
        data['display']['gui'] = {'rotation': [28, 150, 0], 'translation': [.08, .34, 0], 'scale': [.62] * 3}
    return data


def model(tier, part):
    data = resolved_model(tier, part)
    if tier in ('base', 'vazio') or (tier == 'ender' and part != 'body'):
        return data
    return {'parent': f'bausarcanos:block/{part}_base',
            'textures': {key: data['textures'][key] for key in ('accent', 'glow')}}


def item_model(tier):
    # Preserve the vanilla 14-unit hand silhouette with the 15-unit casing.
    first = {'rotation': [0, 135, 0], 'translation': [0, -.213333, 0],
             'scale': [.4, .373333333, .4]}
    third = {'rotation': [75, 135, 0], 'translation': [0, 2.448236, -.193185],
             'scale': [.375, .35, .375]}
    return {'parent': f'bausarcanos:block/full_{tier}', 'display': {
        'firstperson_righthand': first, 'firstperson_lefthand': first,
        'thirdperson_righthand': third, 'thirdperson_lefthand': third,
    }}


def generate():
    # The two experimental atlas sets and the supplied top are installed
    # verbatim. Regenerating the shared meshes leaves those textures alone.
    for tier in STONES:
        for part in PARTS:
            (ROOT / f'models/block/{part}_{tier}.json').write_text(json.dumps(model(tier, part), indent=2) + '\n')
        (ROOT / f'models/item/bau_{tier}.json').write_text(json.dumps(item_model(tier), indent=2) + '\n')


if __name__ == '__main__':
    generate()
