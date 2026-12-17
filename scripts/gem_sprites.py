"""Draw the two original gem shapes on the existing 32 × 32 texture grid."""
from pathlib import Path

from PIL import Image

ITEMS = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/bausarcanos/textures/item'

# Each row is half of the corresponding quadrant row, from the diagonal
# toward the right edge. Reflect it across the diagonal and the two axes.
# Digits index the palette. The transparent cells lie outside these rows.
EIGHT_POINTS = (
    '776655555544400',
    '7665544444200',
    '65443333000',
    '5533200',
    '64310',
    '6530',
    '6500',
    '540',
    '440',
    '30',
    '0',
)
FOUR_POINTS = (
    '776655555544400',
    '7665544444200',
    '65443333000',
    '54332000',
    '43100',
    '300',
    '0',
)

# In each palette, zero is the dark outline and seven is the brightest facet.
GEMS = {
    'ametista': '33164b 522275 6c3598 8546b7 9e57ce b672e1 d598f0 ecbcf8',
    'ferro': '262937 414756 555f70 6e7989 8895a3 a7b3be c8d3dc e6eef2',
    'ouro': '5c310c 81470c a06412 bf8017 d89a21 eeb638 fbd460 ffe9a2',
    'esmeralda': '083a28 07563a 097749 0b9059 13a96a 29c581 64e6a8 a7f6cd',
    'diamante': '0a364b 13536d 1d728d 2392af 34acc8 56cadd 8de4ee c4f6f8',
    'netherita': '2c1b23 462631 624033 834b39 a35d42 c4754d e59560 f4bd89',
    'fim': '092c27 144537 226346 327e51 499754 66b15c 90ca64 c1e783',
}

# The Fim eye is drawn in two-pixel cells so its pupil survives inventory scaling.
EYE_OFFSET = (6, 8)
EYE_ROWS = (
    '....00....',
    '..024420..',
    '.01355310.',
    '0124554210',
    '0124554210',
    '.01355310.',
    '..024420..',
    '....00....',
)
EYE_COLORS = tuple(tuple(bytes.fromhex(color)) + (255,) for color in
                   '092c27 287651 69a947 a9d456 dee982 101724'.split())


def sprite(name, *, with_eye=True):
    colors = [tuple(bytes.fromhex(color)) + (255,) for color in GEMS[name].split()]
    rows = FOUR_POINTS if name == 'ametista' else EIGHT_POINTS
    image = Image.new('RGBA', (32, 32))
    for y in range(32):
        for x in range(32):
            u, v = sorted((max(x - 16, 15 - x), max(y - 16, 15 - y)))
            if u < len(rows) and v - u < len(rows[u]):
                image.putpixel((x, y), colors[int(rows[u][v - u])])
    if name == 'fim' and with_eye:
        left, top = EYE_OFFSET
        for row, cells in enumerate(EYE_ROWS):
            for column, cell in enumerate(cells):
                if cell != '.':
                    x, y = left + 2 * column, top + 2 * row
                    image.paste(EYE_COLORS[int(cell)], (x, y, x + 2, y + 2))
    return image


if __name__ == '__main__':
    for name in GEMS:
        sprite(name).save(ITEMS / f'gema_{name}.png')
