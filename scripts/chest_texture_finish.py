"""Transfer the pre-redesign chest finishes to the approved 2.3.3 UV layouts."""
from functools import cache
from io import BytesIO
from itertools import product
from pathlib import Path
from subprocess import check_output

from PIL import Image

from chest_design import TILES, rune_sheet, structure, timber
from chest_models import ROOT, STONES
from copper_textures import recolor_amethyst

PRE_REDESIGN = 'b5ae77a8abcd2337882f6debbe90464a240ba4b4'
APPROVED_LAYOUT = '22812afc85035365fe523bae26ba3dba997cd5c2'
PROJECT = Path(__file__).resolve().parents[1]
TEXTURE_DIR = ROOT / 'textures/block'


@cache
def reference(name, revision=PRE_REDESIGN):
    path = (TEXTURE_DIR / f'{name}.png').relative_to(PROJECT).as_posix()
    data = check_output(['git', 'show', f'{revision}:{path}'], cwd=PROJECT)
    with Image.open(BytesIO(data)) as image:
        return image.copy()


def limit(value, low, high):
    return max(low, min(value, high))


def tone(rgb, change):
    """Change brightness while preserving the approved hue and saturation."""
    value = max(rgb)
    if value == 0:
        return rgb
    multiplier = limit(value + change, 0, 255) / value
    return tuple(round(channel * multiplier) for channel in rgb)


def sample(texture, x, y):
    return texture.getpixel((x % 32, y % 32))[0]


def stone_detail(rgb, x, y, bevel=0):
    metal = sample(reference('metal'), x, y)
    dark = sample(reference('dark'), x, y)
    # Retain the milled stone highlights and their subdued grain.
    return tone(rgb, (metal - 119) * 1.08 + (dark - 36) * .37 + bevel)


def wood_detail(rgb, x, y):
    panel = sample(reference('panel'), x + 6 * (y // 6), y)
    dark = sample(reference('dark'), x, y)
    # The old panels supply the grain and seams. The new oak colors still
    # set the plank heights, surface tint and separation between boards.
    return tone(rgb, .91 * (panel - 60) + .40 * (dark - 36) + 1)


def gold_detail(rgb, x, y):
    brass = sample(reference('gold'), x, y)
    rim = sample(reference('inlay_base'), x, y)
    return tone(rgb, 2.35 * (brass - 214) + .19 * limit(rim - 75, -42, 40))


def bevel_light(x, y):
    # The meeting faces of the stone have a lighter edge and a darker return.
    # These texels line up with the outer UV cuts of the pillars and rails.
    left = 12 if x in (2, 27) else -7 if x in (4, 29) else 0
    top = 13 if y in (2, 28) else -6 if y in (4, 30) else 0
    return limit(left + top, -10, 16)


def repaint_structure():
    textures = structure()
    wood = set(timber().get_flattened_data())
    sides = {'frente', 'tras', 'lado'}
    flats = {'tampa', 'fundo'}
    panels = sides | flats
    for name, image in textures.items():
        base = image.copy()
        for y, x in product(range(32), repeat=2):
            rgb = base.getpixel((x, y))
            if name in panels:
                if name in flats and (x < 4 or x >= 28 or y < 4 or y >= 28):
                    pixel = stone_detail(rgb, x, y, bevel_light(x, y))
                elif rgb in wood:
                    pixel = wood_detail(rgb, x, y)
                    # The narrow occlusion next to the wood trim stays
                    # inside the planks. The drawn frame keeps its outline.
                    neighbours = ((x + 1, y), (x, y - 1))
                    if any(0 <= u < 32 and 0 <= v < 32 and base.getpixel((u, v)) not in wood
                           for u, v in neighbours):
                        pixel = tone(pixel, -6)
                else:
                    pixel = gold_detail(rgb, x, y)
            elif name == 'moldura':
                pixel = gold_detail(rgb, x, y)
            elif name in ('pedra', 'vertice'):
                pixel = stone_detail(rgb, x, y, bevel_light(x, y))
            elif name == 'dobradica':
                pixel = stone_detail(rgb, x, y)
            else:
                # The dark slit and the eye's highlight are part of the
                # approved drawing. Recover the crystal texture around them.
                if rgb in ((16, 15, 22), (219, 247, 155)):
                    continue
                facet = max(reference('accent_base').getpixel((x, y)))
                gloss = sample(reference('eye_white'), x, y)
                pixel = tone(rgb, .20 * (facet - 221) + .87 * (gloss - 228))
            image.putpixel((x, y), pixel)
    return {f'bau_{name}': image for name, image in textures.items()}


def crystal(tier):
    base = reference('accent_' + tier)
    if tier == 'vazio':
        return base
    if tier == 'cobre':
        return recolor_amethyst(crystal('base'))
    result = base.copy()
    amethyst = reference('accent_base')
    for y, x in product(range(32), repeat=2):
        # Retain the outline and the exact cuts from the earlier crystal.
        # Add shallow planes of light inside each cut and bring back the
        # highlights on the broad facets.
        if not (3 <= x <= 28 and 3 <= y <= 28):
            continue
        facet = max(amethyst.getpixel((x, y)))
        specular = sample(reference('eye_white'), x, y) - 228
        d = abs(x - 15.5) + abs(y - 15.5)
        light = .10 * (facet - 230) + .52 * specular + (4 if d < 9 else -2)
        result.putpixel((x, y), tone(base.getpixel((x, y)), light))
    return result


def runes(tier):
    original = rune_sheet(tier)
    older = reference('accent_base')
    brass = reference('gold')
    image = original.copy()
    # The previous gem's highlights and tint changes become reflections
    # inside the current runes, including the small vertex squares.
    for i, (ox, oy) in enumerate(TILES.values()):
        for y, x in product(range(32), repeat=2):
            coords = (x + ox, y + oy)
            *rgb, alpha = original.getpixel(coords)
            if not alpha:
                continue
            u, v = (x + 5 * i) % 32, (y + 7 * i) % 32
            reflection = (max(older.getpixel((u, v))) - 225) * .19
            grain = (sample(brass, x, y) - 214) * 1.1
            detail = limit(reflection + grain, -19, 14)
            change = detail * .32 if tier == 'vazio' else detail
            image.putpixel(coords, (*tone(rgb, change), alpha))
    return image


def textures():
    images = repaint_structure()
    for tier in STONES:
        images[f'inlay_glow_{tier}'] = runes(tier)
        if tier != 'vazio':
            images[f'accent_{tier}'] = crystal(tier)
    return images


def generate():
    for name, image in textures().items():
        image.save(TEXTURE_DIR / f'{name}.png')


if __name__ == '__main__':
    generate()
