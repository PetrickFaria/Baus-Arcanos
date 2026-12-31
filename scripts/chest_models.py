"""Build the Minecraft chest models and their matching pixel-art UV sheets.

Run with Python 3 + Pillow. All coordinates are in sixteenths of a block.
The colored Overworld chests share the Amethyst mesh.
"""
from pathlib import Path
import json
from PIL import Image

ROOT = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/bausarcanos'

# Palettes for the dark, middle and bright rune texels. The original cuts and
# glyphs are retained here as regression references for the previous models.
STONES = {
    'vazio': ('373740 696976 858592', (2, 2, 45), ['.++++.', '+....+', '+....+', '.++++.']),
    'base': ('652e9e 9b40ef ce8aff', (2, 2, 45), ['..++..', '.+..+.', '+.**.+', '.+..+.', '..++..']),
    'cobre': ('a4461c f47822 ffc381', (2, 2, 45), ['..++..', '.+..+.', '+.**.+', '.+..+.', '..++..']),
    'ferro': ('8897a6 c0ced6 e0e7ec', (2.5, 1.75, 0), ['++++++', '.+..+.', '.+..+.', '++++++']),
    'ouro': ('ac651b ffc32e ffe984', (2.5, 2, 0), ['..**..', '+.++.+', '++++++', '.+..+.', '.++++.']),
    'esmeralda': ('12664a 24dc89 83ffba', (1.75, 2.75, 0), ['..++..', '.+**+.', '.+..+.', '.+..+.', '..++..']),
    'diamante': ('16788c 20dcef 92ffff', (2.25, 2.25, 45), ['.++++.', '+.**.+', '.+..+.', '..++..']),
    'netherita': ('884432 d27a45 ffac63', (2.75, 2.25, 0), ['+....+', '.+..+.', '..**..', '.+..+.', '+....+']),
    'ender': ('0e452e 176b3a 39b872', (3, 2, 0), ['..++..', '.+**+.', '+*..*+', '.+**+.', '..++..']),
}

# Dark timber, tempered steel and brass. The rows below are literal texels,
# not gradients. Keep material boundaries aligned with the voxel cut lines.
PALETTE = dict(zip('0123456789abgGHI', (
    '181821 24232e 32323d 3b3b47 464652 50505e 5c5d6c 6c6e7d 808390 '
    '9297a3 b0b4bb c6cad0 764021 ad6829 d89a38 f9d16c'
).split()))
FRONT = [
    '64111111111146',
    'a7GHIIHHHHHG79',
    '87121111112178',
    '76*+344443+*67',
    '87245545544278',
    '76133323333167',
    '76245444454267',
    '86GHHHGHHHHG68',
    '9b7333333337b9',
    '65111111111156',
]
LID = [
    '88655555555688',
    'a9GHHHHHHHHG9a',
    '87-++****++-78',
    '76gGGGGGGGGg67',
    '43100000000134',
]
BACK_LID = [
    '88655555555688',
    'a9GHHHHHHHHG9a',
    '87-*+----+*-78',
    '760990gg099067',
    '43066000066034',
]
TOP = [
    '78866666666887',
    '8*aGGHHHHGGa*8',
    '8a7222222227a8',
    '6G25gGHHGg42G6',
    '6G2gH1111Hg2G6',
    '6H2G1----1G2H6',
    '6H2H1-00-1H2H6',
    '6H2H1-00-1H2H6',
    '6H2G1----1G2H6',
    '6G2gH1111Hg2G6',
    '6G24gGHHGg32G6',
    '8a7222222227a8',
    '8*aGGHHHHGGa*8',
    '78866666666887',
]
LINING = [
    '76555555555567',
    '61111111111116',
    '51222222222215',
    '51233333233315',
    '51233333323315',
    '51222222222215',
    '51233323333315',
    '51233333333315',
    '51222222222215',
    '51233333323315',
    '51233233333315',
    '51222222222215',
    '61111111111116',
    '76555555555567',
]


STANDARD = ('base', 'cobre', 'ferro', 'ouro', 'esmeralda', 'diamante', 'netherita')
PARTS = ('body', 'lid', 'full')


def sheet(tier, original=False):
    colors, _, rune = STONES[tier]
    if tier in STANDARD and not original:
        rune = STONES['base'][2]
    palette = PALETTE | dict(zip('-+*', colors.split()))
    side = [list(row) for row in FRONT]
    for y in range(2, 7):
        side[y][2:12] = '1233333321'
    for y, row in enumerate(rune, 2):
        assert len(row) == 6
        for x, letter in enumerate(row, 4):
            if letter != '.':
                side[y][x] = letter
    # Each column occupies 16 pixels. Pad unused texels with the closest edge.
    tiles = [TOP + [TOP[-1]] * 2 + FRONT + LID + [LID[-1]],
             LINING + [LINING[-1]] * 2 + side + BACK_LID + [BACK_LID[-1]]]
    image = Image.new('RGB', (32, 32))
    for column, tile in enumerate(tiles):
        assert len(tile) == 32
        for y, row in enumerate(tile):
            assert len(row) == 14, row
            for x in range(16):
                rgb = palette[row[min(x, 13)]]
                image.putpixel((column * 16 + x, y), tuple(bytes.fromhex(rgb)))
    return image


def uv(x, y, w, h):
    return {'texture': '#inlay', 'uv': [x / 2, y / 2, (x + w) / 2, (y + h) / 2]}


def material(name, rect=(2, 2, 14, 14)):
    return {'texture': '#' + name, 'uv': list(rect)}


def box(name, low, high, faces, rotation=None):
    part = dict(name=name, **{'from': low}, to=high, faces=faces)
    if rotation:
        part['rotation'] = rotation
    return part


def body():
    # Separate panels and posts, leaving the inside genuinely hollow. Panel
    # ends and post bottoms abut their neighbours and have no contact faces.
    faces = {d: uv(0, 24, 14, 2) for d in ('north', 'south', 'east', 'west')}
    faces.update(up=uv(16, 0, 14, 14), down=material('dark'))
    parts = [box('plinth', [1, 0, 1], [15, 2, 15], faces)]
    for x, dx in [(1, 'west'), (13, 'east')]:
        for z, dz in [(1, 'north'), (13, 'south')]:
            faces = {d: material('metal', (5, 2, 8, 14)) for d in ('north', 'south', 'west', 'east')}
            for d in (dx, dz):
                faces[d] = uv(0 if d in ('north', 'east') else 12, 16, 2, 8)
            faces['up'] = material('metal')
            parts.append(box(dx + '_' + dz, [x, 2, z], [x + 2, 9.98, z + 2], faces))
    for d, inner, low, high, u in [
        ('north', 'south', [3, 2, 1.25], [13, 9.98, 3], 2),
        ('south', 'north', [3, 2, 13], [13, 9.98, 14.75], 2),
        ('west', 'east', [1.25, 2, 3], [3, 9.98, 13], 18),
        ('east', 'west', [13, 2, 3], [14.75, 9.98, 13], 18),
    ]:
        parts.append(box(d, low, high, {d: uv(u, 16, 10, 8), inner: material('panel'),
                                        'up': material('metal', (2, 6, 14, 9))}))
    return parts


def jewel(name, center, w, h, start, end, angle, front):
    # The display face uses the old faceted cut. Narrow edges sample a
    # small dark patch instead of repeating a whole gem on each edge.
    x, y, z = center
    if front:
        low, high = [x-w/2, y-h/2, start], [x+w/2, y+h/2, end]
        axis, visible, hidden = 'z', 'north', 'south'
    else:
        low, high = [x-w/2, start, z-h/2], [x+w/2, end, z+h/2]
        axis, visible, hidden = 'y', 'up', 'down'
    faces = {d: material('accent', (8, 10, 10, 12))
             for d in ('north', 'south', 'west', 'east', 'up', 'down') if d != hidden}
    faces[visible] = material('accent', (1, 1, 15, 15))
    rotation = dict(origin=center, axis=axis, angle=angle) if angle else None
    return box(name, low, high, faces, rotation)


def lid(tier):
    _, (w, h, angle), _ = STONES[tier]
    faces = {d: uv(0, 26, 14, 5) for d in ('north', 'east', 'west')}
    faces.update(up=uv(0, 0, 14, 14), down=uv(16, 0, 14, 14), south=uv(16, 26, 14, 5))
    parts = [box('lid', [1, 10, 1], [15, 14.5, 15], faces)]
    # Step the crown up from its brass setting. Even the empty tier has
    # the two inactive facets. Both tiers stay within the collision height.
    for name, scale, low, high in [('setting', 1.25, 14.5, 14.75), ('crown', .875, 14.75, 15)]:
        parts.append(jewel(name, [8, low, 8], w*scale, h*scale, low, high, angle, False))

    # Split the latch at the lid line. Only the hanging half needs a back.
    # It swings away from the recessed front (z=1.25) even at the first tick.
    def plate(name, width, bottom, top, near, far, texture, omit='south'):
        faces = {d: material(texture) for d in ('north', 'south', 'west', 'east', 'up', 'down')
                 if d not in omit.split()}
        parts.append(box(name, [8-width/2, bottom, near], [8+width/2, top, far], faces))

    plate('hasp', 4, 10, 12.5, .625, 1, 'gold', 'south down')
    plate('catch', 4, 7.5, 10, .625, 1, 'gold', 'up')
    plate('socket', 3.5, 8, 12, .375, .625, 'dark')
    if tier != 'vazio':
        parts.append(jewel('gem', [8, 10, .375], w, h, .125, .375, angle, True))
    if tier == 'ender':
        plate('eye', 2.5, 9.375, 10.625, .0625, .125, 'eye_white')
        plate('pupil', .75, 9.375, 10.625, 0, .0625, 'black')
    return parts


DISPLAY = {
    'gui': ([30, 225, 0], [0, 0, 0], .625),
    'ground': ([0, 0, 0], [0, 3, 0], .25),
    'fixed': ([0, 180, 0], [0, 0, 0], .5),
    'thirdperson_righthand': ([75, 45, 0], [0, 2.5, 0], .375),
    'firstperson_righthand': ([0, 180, 0], [0, 3.5, -1], .3125),
}


def original_model(tier, part):
    elements = (body() if part != 'lid' else []) + (lid(tier) if part != 'body' else [])
    materials = {f['texture'][1:] for e in elements for f in e['faces'].values()}
    textures = {k: 'bausarcanos:block/' + (k+'_'+tier if k in ('accent', 'inlay') else k)
                for k in sorted(materials)}
    textures['particle'] = 'bausarcanos:block/metal'
    result = dict(ambientocclusion=True, textures=textures, elements=elements)
    if part == 'full':
        result['display'] = {k: dict(rotation=r, translation=t, scale=[s]*3)
                             for k, (r, t, s) in DISPLAY.items()}
    return result


def glow_sheet(tier):
    palette = {tuple(bytes.fromhex(color)) for color in STONES[tier][0].split()}
    diffuse = sheet(tier).convert('RGBA')
    glow = Image.new('RGBA', diffuse.size)
    glow.putdata([(r, g, b, 255) if (r, g, b) in palette else (0, 0, 0, 0)
                  for r, g, b, _ in diffuse.get_flattened_data()])
    return glow


def glowing_inlay(elements, tier):
    alpha = glow_sheet(tier).getchannel('A')
    axes = dict(west=(0, -1), east=(0, 1), down=(1, -1), up=(1, 1), north=(2, -1), south=(2, 1))
    for element in elements:
        for direction, face in element['faces'].items():
            if face['texture'] != '#inlay':
                continue
            atlas_region = tuple(round(coord * 2) for coord in face['uv'])
            if not alpha.crop(atlas_region).getbbox():
                continue
            axis, sign = axes[direction]
            # Offset the decorative quad only. The Amethyst surfaces stay
            # intact and the small separation prevents depth interference.
            low, high = element['from'].copy(), element['to'].copy()
            low[axis] = round(low[axis] + sign * .008, 4)
            high[axis] = round(high[axis] + sign * .008, 4)
            yield box(f"rune_{element['name']}_{direction}", low, high,
                      {direction: {**face, 'texture': '#glow'}}) | {'light_emission': 15}


def resolved_model(tier, part):
    data = original_model('base' if tier in STANDARD else tier, part)
    if tier == 'vazio':
        return data
    inlay = list(glowing_inlay(data['elements'], tier))
    for element in data['elements']:
        if all(face['texture'] == '#accent' for face in element['faces'].values()):
            element['light_emission'] = 15
    if part == 'full':
        # Keep the cutout layer in the inventory and in both hand perspectives.
        data['render_type'] = 'minecraft:cutout'
    for material in ('accent', 'inlay'):
        if material in data['textures']:
            data['textures'][material] = f'bausarcanos:block/{material}_{tier}'
    data['textures']['glow'] = f'bausarcanos:block/inlay_glow_{tier}'
    data['elements'] += inlay
    return data


def model(tier, part):
    data = resolved_model(tier, part)
    if tier not in STANDARD or tier == 'base':
        return data
    return {
        'parent': f'bausarcanos:block/{part}_base',
        'textures': {name: data['textures'][name]
                     for name in ('accent', 'inlay', 'glow') if name in data['textures']}
    }


if __name__ == '__main__':
    for tier in STONES:
        sheet(tier).save(ROOT / f'textures/block/inlay_{tier}.png')
        if tier != 'vazio':
            glow_sheet(tier).save(ROOT / f'textures/block/inlay_glow_{tier}.png')
        for part in PARTS:
            path = ROOT / f'models/block/{part}_{tier}.json'
            path.write_text(json.dumps(model(tier, part), indent=2) + '\n')
