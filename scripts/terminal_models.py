"""Build the Arcane Connector and Terminal models on Minecraft's 16-unit grid."""
import json
from itertools import product
from math import cos, radians, sin

from chest_models import ROOT

BLOCKS = ('conector_arcano', 'central_arcana')
DIRECTIONS = {
    'west': (0, -1), 'east': (0, 1), 'down': (1, -1),
    'up': (1, 1), 'north': (2, -1), 'south': (2, 1),
}
# World axes of the right, up and inward axes of a viewer facing each side.
ORIENTATIONS = {
    'north': ((0, -1), (1, 1), (2, 1)),
    'east': ((2, -1), (1, 1), (0, -1)),
    'south': ((0, 1), (1, 1), (2, -1)),
    'west': ((2, 1), (1, 1), (0, 1)),
    'up': ((0, 1), (2, 1), (1, -1)),
    'down': ((0, 1), (2, -1), (1, 1)),
}
STONE_EDGE = 2.125
CONNECTOR_RIM_DEPTH = .64
PLATE_MIN, PLATE_MAX = 2.5, 13.5
PLATE_FRONT = 14.4


def point(local, mapping):
    world = [0, 0, 0]
    for value, (axis, sign) in zip(local, mapping):
        world[axis] = value if sign == 1 else 16 - value
    return world


def fitted_uv(direction, low, high):
    x, y, z = low
    X, Y, Z = high
    return {
        'west': [z, 16 - Y, Z, 16 - y],
        'east': [16 - Z, 16 - Y, 16 - z, 16 - y],
        'down': [x, 16 - Z, X, 16 - z],
        'up': [x, z, X, Z],
        'north': [16 - X, 16 - Y, 16 - x, 16 - y],
        'south': [x, 16 - Y, X, 16 - y],
    }[direction]


def element(low, high, material, faces, *, fitted=False, light=False, cull=False):
    low = list(low)
    high = list(high)
    directions = {
        direction: {'uv': fitted_uv(direction, low, high) if fitted else [0, 0, 16, 16],
                    'texture': '#' + material}
        for direction in faces
    }
    part = {'from': low, 'to': high, 'faces': directions}
    if cull:
        for direction, face in directions.items():
            axis, sign = DIRECTIONS[direction]
            if (low[axis] if sign < 0 else high[axis]) == (0 if sign < 0 else 16):
                face['cullface'] = direction
    if light:
        part.update(shade=False, light_emission=15, neoforge_data={'ambient_occlusion': False})
    return part


def oriented(side, bounds, material, faces=('north',), **options):
    x0, y0, x1, y1, near, far = bounds
    mapping = ORIENTATIONS[side]
    ends = [point(corner, mapping) for corner in ((x0, y0, near), (x1, y1, far))]
    inverse = {axis_sign: direction for direction, axis_sign in DIRECTIONS.items()}
    rotated_faces = []
    for face in faces:
        axis, sign = DIRECTIONS[face]
        world_axis, orientation = mapping[axis]
        rotated_faces.append(inverse[world_axis, sign * orientation])
    return element([min(e) for e in zip(*ends)], [max(e) for e in zip(*ends)],
                   material, rotated_faces, **options)


def stone_casing():
    cells = ((0, STONE_EDGE), (STONE_EDGE, 16 - STONE_EDGE), (16 - STONE_EDGE, 16))
    for coords in product(range(3), repeat=3):
        middle = coords.count(1)
        if middle > 1:
            continue
        low, high = (list(values) for values in zip(*(cells[i] for i in coords)))
        faces = list(DIRECTIONS)
        if middle:
            long_axis = coords.index(1)
            faces = [name for name, (axis, _) in DIRECTIONS.items() if axis != long_axis]
            for axis, index in enumerate(coords):
                if index == 0:
                    low[axis] += .1875
                if index == 2:
                    high[axis] -= .1875
        yield element(low, high, 'stone' if middle else 'corner', faces, fitted=True, cull=True)


def rim(x0, y0, x1, y1, inset, near, far, *, outside=True):
    # Four bars meeting without overlapping faces. Include the visible rims
    # on the inside and outside, leaving the shared ends unbaked.
    exposed = ('north', 'west', 'east', 'up', 'down')
    yield (x0, y0, x0 + inset, y1, near, far), exposed if outside else ('north', 'east')
    yield (x1 - inset, y0, x1, y1, near, far), exposed if outside else ('north', 'west')
    yield (x0 + inset, y0, x1 - inset, y0 + inset, near, far), (
        ('north', 'up', 'down') if outside else ('north', 'up'))
    yield (x0 + inset, y1 - inset, x1 - inset, y1, near, far), (
        ('north', 'up', 'down') if outside else ('north', 'down'))


def brackets(side, low, high, arm, width, near, far):
    for x, y in product((low, high - width), repeat=2):
        run_start, run_end = (x + width, x + arm) if x == low else (x + width - arm, x)
        rise_start, rise_end = (y, y + arm) if y == low else (y + width - arm, y + width)
        yield oriented(side, (x, rise_start, x + width, rise_end, near, far),
                       'light', light=True)
        yield oriented(side, (run_start, y, run_end, y + width, near, far),
                       'light', light=True)


def diamond(side, x, y):
    half = .77
    part = oriented(side, (x - half, y - half, x + half, y + half, .52, .89),
                    'amethyst_edge', ('north', 'west', 'east', 'up', 'down'), light=True)
    front = part['faces'][side]
    front['texture'] = '#amethyst'
    axis, sign = ORIENTATIONS[side][2]
    part['rotation'] = {'origin': point((x, y, .52), ORIENTATIONS[side]),
                        'axis': 'xyz'[axis], 'angle': 45 * sign}
    return part


def connector():
    parts = list(stone_casing())
    lo, hi = STONE_EDGE, 16 - STONE_EDGE
    for side in ORIENTATIONS:
        if side == 'down':
            parts.append(oriented(side, (lo, lo, hi, hi, .89, 2.2), 'oak', fitted=True))
            continue
        # Dark oak behind the arcane inlays. The opening between the four
        # planks remains empty until the back of the socket.
        for x0, y0, x1, y1 in ((lo, lo, hi, 6.125), (lo, 9.875, hi, hi),
                                (lo, 6.125, 6.125, 9.875), (9.875, 6.125, hi, 9.875)):
            parts.append(oriented(side, (x0, y0, x1, y1, .89, 2.2), 'oak', fitted=True))
        for extents, faces in rim(lo, lo, hi, hi, .58, CONNECTOR_RIM_DEPTH, .89, outside=False):
            parts.append(oriented(side, extents, 'gold', faces, fitted=True))
        for extents, faces in rim(5.125, 5.125, 10.875, 10.875, 1, .50, 2.2):
            part = oriented(side, extents, 'gold', faces, fitted=True)
            for direction, face in part['faces'].items():
                if direction != side:
                    face['texture'] = '#oak'
            parts.append(part)
        parts.append(oriented(side, (6.125, 6.125, 9.875, 9.875, 2.2, 2.25), 'socket'))
        parts.extend(brackets(side, 3.28, 12.72, 3.12, .76, .78, .89))
        parts.extend(diamond(side, x, y) for x, y in ((8, 3.63), (8, 12.37), (3.63, 8), (12.37, 8)))
    return model({
        'stone': 'conector_lado', 'corner': 'conector_tampo', 'oak': 'conector_frente',
        'socket': 'conector_encaixe', 'amethyst': 'conector_ametista_luz',
        'amethyst_edge': 'conector_ametista_lateral', 'light': 'conector_luz',
        'gold': 'central_carvalho', 'particle': 'conector_lado',
    }, parts)


def terminal():
    parts = []
    lo, hi, corner = PLATE_MIN, PLATE_MAX, 1.55
    for x, y in product((lo, hi - corner), repeat=2):
        parts.append(oriented('north', (x, y, x + corner, y + corner, PLATE_FRONT, 16),
                              'corner', DIRECTIONS))
    bar0, bar1 = lo + .19, hi - .19
    for y in (bar0, bar1 - .88):
        parts.append(oriented('north', (lo + corner, y, hi - corner, y + .88, 14.81, 16),
                              'wood', ('north', 'up', 'down', 'south'), fitted=True))
    for x in (bar0, bar1 - .88):
        parts.append(oriented('north', (x, lo + corner, x + .88, hi - corner, 14.81, 16),
                              'wood', ('north', 'west', 'east', 'south'), fitted=True))
    panel0, panel1 = bar0 + .88, bar1 - .88
    parts.append(oriented('north', (panel0, panel0, panel1, panel1, 15.18, 16), 'panel'))
    # Clip the back at the bolts to avoid overlapping rear surfaces when the
    # plate is viewed as a held item or from the back.
    for x0, y0, x1, y1 in ((lo + corner, panel0, hi - corner, lo + corner),
                            (panel0, lo + corner, panel1, hi - corner),
                            (lo + corner, hi - corner, hi - corner, panel1)):
        parts.append(oriented('north', (x0, y0, x1, y1, 15.18, 16), 'panel', ('south',), fitted=True))
    parts.extend(brackets('north', 3.94, 12.06, 1.43, .56, 15.04, 15.18))
    for x, y in product((5.94, 8, 10.06), repeat=2):
        parts.append(oriented('north', (x - .65, y - .65, x + .65, y + .65, 14.98, 15.18),
                              'square', ('north', 'west', 'east', 'up', 'down'), light=True))
    return model({
        'wood': 'central_carvalho', 'corner': 'central_canto', 'panel': 'central_frente',
        'light': 'central_luz', 'square': 'central_quadrado', 'particle': 'central_carvalho',
    }, parts)


def mounted_terminal():
    installed = terminal()
    # The connector now reaches the back of the panel. Omit the hidden rear
    # faces so they cannot compete with the connector's contact surface.
    for part in installed['elements']:
        part['faces'].pop('south', None)
    installed['elements'] = [part for part in installed['elements'] if part['faces']]
    return installed


def connector_infill():
    contact = oriented('north', (PLATE_MIN, PLATE_MIN, PLATE_MAX, PLATE_MAX, 0, .89),
                       'wood', ('north', 'west', 'east', 'up', 'down'), fitted=True)
    return model({'wood': 'conector_frente', 'particle': 'conector_frente'}, [contact])


FACE_ROTATIONS = {
    'north': {}, 'east': {'y': 90}, 'south': {'y': 180}, 'west': {'y': 270},
    'up': {'x': 270}, 'down': {'x': 90},
}


def connector_states():
    return {'multipart': [{'apply': {'model': 'bausarcanos:block/conector_arcano'}}] + [
        {'when': {'mounted_' + face: 'true'},
         'apply': {'model': 'bausarcanos:block/conector_arcano_preenchimento', **rotation}}
        for face, rotation in FACE_ROTATIONS.items()
    ]}


def terminal_states():
    return {'variants': {
        'facing=' + face: {'model': 'bausarcanos:block/central_arcana_instalada', **rotation}
        for face, rotation in FACE_ROTATIONS.items()
    }}


def model(textures, parts):
    return {
        'parent': 'minecraft:block/block',
        'render_type': 'minecraft:cutout',
        'textures': {key: 'bausarcanos:block/' + value for key, value in textures.items()},
        'elements': parts,
    }


def item_model(name, panel=False):
    def view(x, y, scale, lift=0):
        # Move the placement model's depth centre to the item pivot before
        # rotating it. The item continues to inherit the block's exact mesh.
        depth = (PLATE_FRONT + 16) / 2 - 8 if panel else 0
        pitch, yaw = radians(x), radians(y)
        offset = (-depth * sin(yaw), depth * cos(yaw) * sin(pitch), -depth * cos(yaw) * cos(pitch))
        return {'rotation': [x, y, 0], 'translation': [
            round(scale * shift + base, 4) for shift, base in zip(offset, (0, lift, 0))],
            'scale': [scale] * 3}

    right_first = view(0, 158 if panel else 146, .48 if panel else .40)
    right_third = view(65, 150, .42 if panel else .375, 2.5)
    return {'parent': 'bausarcanos:block/' + name, 'display': {
        'gui': view(16 if panel else 28, 160 if panel else 142, .96 if panel else .62),
        'firstperson_righthand': right_first,
        'firstperson_lefthand': right_first,
        'thirdperson_righthand': right_third,
        'thirdperson_lefthand': right_third,
        'fixed': view(0, 180, .67 if panel else .5),
        'ground': view(0, 180, .39 if panel else .25, 3),
    }}


if __name__ == '__main__':
    for name, block in zip(BLOCKS, (connector(), terminal())):
        for kind, data in (('block', block), ('item', item_model(name, name == BLOCKS[1]))):
            path = ROOT / 'models' / kind / (name + '.json')
            path.write_text(json.dumps(data, indent=2) + '\n')
    outputs = {
        'models/block/central_arcana_instalada': mounted_terminal(),
        'models/block/conector_arcano_preenchimento': connector_infill(),
        'blockstates/conector_arcano': connector_states(),
        'blockstates/central_arcana': terminal_states(),
    }
    for name, data in outputs.items():
        (ROOT / (name + '.json')).write_text(json.dumps(data, indent=2) + '\n')
