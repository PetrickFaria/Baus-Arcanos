"""Paint Conector Arcano and Central Arcana at the chest's 32 px texture scale."""
from PIL import Image, ImageDraw

from chest_models import ROOT

SIZE = (32, 32)
FACES = ('conector_frente', 'conector_lado', 'conector_tampo')
TEXTURES = (*FACES, 'conector_encaixe', 'conector_luz', 'conector_ametista_luz',
            'central_frente', 'central_luz', 'central_carvalho')
STONE = ('#24232e', '#32323d', '#464652', '#50505e', '#5c5d6c',
         '#6c6e7d', '#808390', '#9297a3', '#b0b4bb')

# Pixel silhouettes of the four existing studs at the new scale. Each facet is
# painted separately within the footprint of the existing emissive geometry.
STUDS = (
    (13, 0, ('..###.', '#####.', '######', '######', '######', '.####.')),
    (25, 12, ('..####.', '.######', '#######', '#######', '.#####.', '..###..')),
    (13, 25, ('..##..', '.####.', '######', '######', '######', '#####.', '.###..')),
    (0, 12, ('.####..', '######.', '#######', '######.', '######.', '..###..')),
)


def bevel(draw, x0, y0, x1, y1, light, shade):
    draw.line(((x0, y1 - 1), (x0, y0), (x1 - 1, y0)), fill=light)
    draw.line(((x0, y1), (x1, y1), (x1, y0)), fill=shade)


def oak(variation, colors):
    seam, shadow, base, grain, light = colors
    image = Image.new('RGBA', SIZE, base)
    draw = ImageDraw.Draw(image)
    for row, y in enumerate((0, 5, 11, 17, 23, 28)):
        draw.line((0, y, 31, y), fill=seam)
        draw.line((0, y + 1, 31, y + 1), fill=grain)
        joint = (7 + 13 * row + 4 * variation) % 22 + 4
        depth = 3 if row in (0, 5) else 4
        draw.line((joint, y + 1, joint, y + depth), fill=shadow)
        draw.line((joint + 1, y + 2, joint + 1, y + depth), fill=grain)
        start = (3 * row + 5 * variation) % 10
        draw.line((start, y + 2, start + 5, y + 2), fill=light)
        draw.line((22 - start, y + 3, 28 - start, y + 3), fill=shadow)
    return image


def stone_frame(draw, outer, inner):
    x0, y0, x1, y1 = outer
    draw.rectangle(outer, fill=STONE[1])
    draw.rectangle((x0 + 1, y0 + 1, x1 - 1, y1 - 1), fill=STONE[4])
    bevel(draw, x0 + 1, y0 + 1, x1 - 1, y1 - 1, STONE[6], STONE[2])
    draw.rectangle(inner, fill=STONE[0])


def brackets(draw, low, high, reach):
    for x, sx in ((low, 1), (high, -1)):
        for y, sy in ((low, 1), (high, -1)):
            draw.line(((x + sx, y + sy * reach), (x + sx, y + sy),
                       (x + sx * reach, y + sy)), fill='#07666f')
            draw.line(((x, y + sy * reach), (x, y), (x + sx * reach, y)),
                      fill='#1bcdd4')
            draw.line(((x, y + sy * 2), (x, y), (x + sx * 2, y)), fill='#82f6ed')


def stud_glow():
    mask = Image.new('RGBA', SIZE)
    draw = ImageDraw.Draw(mask)
    facets = ('#421c6a', '#692caa', '#9b40ef', '#dc81ff', '#f3c9ff')
    patterns = (
        '2333322',
        '2344311',
        '2343221',
        '1322211',
        '1222110',
        '0111100',
        '0011000',
    )
    for x, y, rows in STUDS:
        for v, row in enumerate(rows):
            for u, pixel in enumerate(row):
                if pixel == '#':
                    draw.point((x + u, y + v), fill=facets[int(patterns[v][u])])
    return mask


def connector_face(variation, light, studs):
    image = oak(variation, ('#52382a', '#6a4630', '#845638', '#996744', '#a7734c'))
    planks = image.copy()
    draw = ImageDraw.Draw(image)
    stone_frame(draw, (0, 0, 31, 31), (4, 4, 27, 27))
    # The exposed plank area inside the stone rails.
    image.paste(planks.crop((5, 5, 27, 27)), (5, 5))
    for x, y in ((2, 2), (27, 2), (2, 27), (27, 27)):
        draw.rectangle((x, y, x + 3, y + 3), fill=STONE[5])
        bevel(draw, x, y, x + 3, y + 3, STONE[8], STONE[1])
        draw.point((x + 1, y + 1), fill=STONE[7])
    for start, end in ((7, 11), (21, 24)):
        draw.line((start, 2, end, 2), fill=STONE[5])
        draw.line((start, 29, end, 29), fill=STONE[3])
        draw.line((2, start, 2, end), fill=STONE[5])
        draw.line((29, start, 29, end), fill=STONE[3])
    stone_frame(draw, (8, 8, 23, 23), (10, 10, 21, 21))
    draw.rectangle((11, 11, 20, 20), fill='#33241e')
    bevel(draw, 10, 10, 21, 21, STONE[2], STONE[5])
    image.alpha_composite(light)
    image.alpha_composite(studs)
    return image.convert('RGB')


def socket():
    image = oak(2, ('#29201e', '#372820', '#483224', '#573c2b', '#654531'))
    draw = ImageDraw.Draw(image)
    draw.rectangle((10, 10, 21, 21), fill='#2c211e')
    for y in (12, 15, 18, 20):
        draw.line((10, y, 21, y), fill='#463225')
        draw.line((11, y + 1, 20, y + 1), fill='#372821')
    return image.convert('RGB')


def panel_glow():
    mask = Image.new('RGBA', SIZE)
    draw = ImageDraw.Draw(mask)
    brackets(draw, 5, 26, 3)
    for edge, inner in ((4, 8), (27, 23)):
        arm = inner - 1 if inner > edge else inner + 1
        draw.line(((12, arm), (14, arm), (14, inner),
                   (17, inner), (17, arm), (19, arm)), fill='#17abb7')
        draw.line((15, edge, 15, inner), fill='#1bcdd4')
        draw.line((16, edge, 16, inner), fill='#07666f')
        draw.point((15, edge - 1 if inner > edge else edge + 1), fill='#82f6ed')
        draw.point((14, edge), fill='#43e9e4')
        draw.point((16, edge), fill='#43e9e4')
        draw.point((15, edge), fill='#82f6ed')
    return mask


def terminal_face(light):
    image = oak(3, ('#653b24', '#855031', '#a66536', '#bc8447', '#d49957'))
    draw = ImageDraw.Draw(image)
    bevel(draw, 0, 0, 31, 31, '#533225', '#392625')
    bevel(draw, 1, 1, 30, 30, '#daa366', '#774326')
    draw.rectangle((2, 2, 29, 29), outline='#70432d')
    draw.rectangle((3, 3, 28, 28), fill='#392047')
    draw.polygon(((4, 4), (24, 4), (4, 22)), fill='#422450')
    draw.polygon(((27, 10), (27, 18), (17, 27), (9, 27)), fill='#3e2452')
    bevel(draw, 3, 3, 28, 28, '#583766', '#24172e')
    for x, y in ((1, 1), (28, 1), (1, 28), (28, 28)):
        draw.rectangle((x, y, x + 2, y + 2), fill='#ac6f39')
        bevel(draw, x, y, x + 2, y + 2, '#edb77c', '#85502d')
    for x in (10, 14, 19):
        for y in (10, 14, 19):
            draw.rectangle((x, y, x + 3, y + 3), fill='#713894')
            bevel(draw, x, y, x + 3, y + 3, '#8e50ac', '#592977')
    image.alpha_composite(light)
    return image.convert('RGB')


def paint():
    light = Image.new('RGBA', SIZE)
    brackets(ImageDraw.Draw(light), 7, 24, 6)
    studs = stud_glow()
    panel = panel_glow()
    return {
        **{name: connector_face(i, light, studs) for i, name in enumerate(FACES)},
        'conector_encaixe': socket(),
        'conector_luz': light,
        'conector_ametista_luz': studs,
        'central_frente': terminal_face(panel),
        'central_luz': panel,
        'central_carvalho': oak(3, ('#492e24', '#623f2b', '#855332',
                                   '#9c663c', '#b37c49')).convert('RGB'),
    }


if __name__ == '__main__':
    for name, image in paint().items():
        image.save(ROOT / 'textures/block' / f'{name}.png')
