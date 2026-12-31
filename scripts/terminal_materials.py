"""Paint the Arcane Connector and Terminal materials at 32 px per block."""
from PIL import Image, ImageDraw

from chest_models import ROOT

SIZE = (32, 32)
TEXTURES = (
    'conector_frente', 'conector_lado', 'conector_tampo', 'conector_encaixe',
    'conector_luz', 'conector_ametista_luz', 'conector_ametista_lateral',
    'central_frente', 'central_luz', 'central_carvalho', 'central_canto', 'central_quadrado',
)


def oak(seam, shadow, base, grain, highlight):
    image = Image.new('RGB', SIZE, base)
    draw = ImageDraw.Draw(image)
    for row, y in enumerate((0, 5, 11, 16, 21, 27)):
        draw.line((0, y, 31, y), fill=seam)
        draw.line((0, y + 1, 31, y + 1), fill=grain)
        joint = (8 + 13 * row) % 24
        draw.line((joint, y + 1, joint, y + 3), fill=shadow)
        draw.line((joint + 1, y + 2, joint + 1, y + 4), fill=grain)
        start = (5 + 7 * row) % 19
        draw.line((start, y + 2, start + 6, y + 2), fill=highlight)
        draw.line((21 - start, y + 4, 29 - start, y + 4), fill=shadow)
    return image


def stone(palette):
    image = Image.new('RGB', SIZE, palette[1])
    draw = ImageDraw.Draw(image)
    for row, y in enumerate(range(0, 32, 4)):
        for col, x in enumerate(range(-2 * (row % 2), 32, 4)):
            color = palette[(3 * col + 7 * row + col // 3) % len(palette)]
            draw.rectangle((x, y, x + 3, y + 3), fill=color)
    return image


def bevel(base, shade, light, inner=None):
    image = Image.new('RGB', SIZE, base)
    draw = ImageDraw.Draw(image)
    draw.line(((0, 29), (0, 0), (29, 0)), fill=light, width=3)
    draw.line(((2, 31), (31, 31), (31, 2)), fill=shade, width=3)
    if inner:
        draw.rectangle((6, 6, 25, 25), fill=inner)
        draw.line((6, 6, 25, 6), fill=light)
        draw.line((6, 25, 25, 25), fill=shade)
    return image


def crystal():
    image = Image.new('RGB', SIZE, '#8c2dea')
    draw = ImageDraw.Draw(image)
    draw.polygon(((0, 0), (31, 0), (16, 16)), fill='#c25aff')
    draw.polygon(((0, 0), (16, 16), (0, 31)), fill='#a143f4')
    draw.polygon(((31, 0), (31, 31), (16, 16)), fill='#7520d2')
    draw.polygon(((16, 16), (31, 31), (0, 31)), fill='#6617c5')
    draw.polygon(((0, 0), (19, 0), (16, 16)), fill='#e293ff')
    draw.polygon(((0, 0), (14, 0), (7, 7)), fill='#f8d8ff')
    return image


def panel():
    image = Image.new('RGB', SIZE, '#1d1327')
    draw = ImageDraw.Draw(image)
    draw.polygon(((0, 0), (25, 0), (0, 23)), fill='#24182e')
    draw.polygon(((31, 18), (31, 28), (26, 31), (15, 31)), fill='#21162d')
    draw.line(((0, 31), (0, 0), (31, 0)), fill='#2c1e36')
    draw.line(((1, 31), (31, 31), (31, 1)), fill='#140e1d')
    return image


def paint():
    return {
        'conector_frente': oak('#301e16', '#3b2619', '#4a3020', '#563a27', '#60412a'),
        'conector_lado': stone(('#272531', '#2f2c38', '#34313e', '#3a3744', '#423e4b')),
        'conector_tampo': stone(('#383542', '#413d4a', '#4b4754', '#514c59', '#5c5764')),
        'conector_encaixe': bevel('#22172d', '#100c16', '#2b1c38'),
        'conector_luz': Image.new('RGB', SIZE, '#08e0e8'),
        'conector_ametista_luz': crystal(),
        'conector_ametista_lateral': bevel('#671cca', '#4e129e', '#9650ed'),
        'central_frente': panel(),
        'central_luz': Image.new('RGB', SIZE, '#0de4eb'),
        'central_carvalho': oak('#946025', '#a96a2d', '#bd8036', '#ca8c42', '#d79c53'),
        'central_canto': bevel('#bd843d', '#9a5e27', '#e7b666', '#edb764'),
        'central_quadrado': bevel('#7520d1', '#6415b8', '#9435e6', '#822bdd'),
    }


if __name__ == '__main__':
    for name, image in paint().items():
        image.save(ROOT / 'textures/block' / f'{name}.png')
