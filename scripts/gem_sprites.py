"""Draw 128 px crystal sprites with a shared eight-point base and a four-point amethyst."""
from math import atan2, cos, hypot, pi, sin
from pathlib import Path

from PIL import Image, ImageDraw

ITEMS = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/bausarcanos/textures/item'
SIZE = 128
CENTER = SIZE // 2
PUPIL = (16, 23, 36, 255)

GEMS = {
    'ametista': '33164b 522275 6c3598 8546b7 9e57ce b672e1 d598f0 ecbcf8',
    'ferro': '262937 414756 555f70 6e7989 8895a3 a7b3be c8d3dc e6eef2',
    'ouro': '5c310c 81470c a06412 bf8017 d89a21 eeb638 fbd460 ffe9a2',
    'esmeralda': '083a28 07563a 097749 0b9059 13a96a 29c581 64e6a8 a7f6cd',
    'diamante': '0a364b 13536d 1d728d 2392af 34acc8 56cadd 8de4ee c4f6f8',
    'netherita': '2c1b23 462631 624033 834b39 a35d42 c4754d e59560 f4bd89',
    'fim': '092c27 144537 226346 327e51 499754 66b15c 90ca64 c1e783',
}


def outline(four_points):
    # Each quadrant starts at an axial point and ends at the next quadrant.
    quadrant = [(60, 0), (17, 17)] if four_points else [(60, 0), (31, 12), (41, 40.5), (40.5, 41), (12, 31)]
    points = []
    for _ in range(4):
        points.extend(quadrant)
        quadrant = [(-y, x) for x, y in quadrant]
    return list(zip(points, points[1:] + points[:1]))


def inside(x, y, edges):
    crossings = sum((b > y) != (d > y) and x < (c-a) * (y-b) / (d-b) + a
                    for (a, b), (c, d) in edges)
    return crossings % 2 == 1


def edge_distance(x, y, edges):
    nearest = float('inf')
    for (a, b), (c, d) in edges:
        u, v = c-a, d-b
        along = max(0, min(1, ((x-a)*u + (y-b)*v) / (u*u + v*v)))
        nearest = min(nearest, hypot(x-a-u*along, y-b-v*along))
    return nearest


def facet(x, y, four_points):
    # Split each ray into two flat faces along its ridge.
    if four_points:
        angle = pi / 2
        lit, shadow = (5, 4, 5, 6), (3, 3, 3, 4)
    else:
        angle = pi / 4
        lit, shadow = (5, 4, 5, 4, 5, 6, 6, 6), (3, 3, 3, 3, 3, 4, 4, 4)
    ray = round(atan2(y, x) / angle)
    across = -x*sin(ray * angle) + y*cos(ray * angle)
    tone = (lit if across <= 0 else shadow)[ray % len(lit)]

    # Angled cuts connect the ridges to a bright, offset diamond at the center.
    upper_face = y < -0.45*x
    if abs(x) + 0.92*abs(y) <= 31:
        tone = 5 if upper_face else 4
    if abs(x) + 1.12*abs(y) <= 24:
        tone = 6 if upper_face else 5
    if abs(x+2) + 1.1*abs(y+3) <= 14:
        tone = 7 if upper_face else 6
    return tone


def draw_eye(image):
    # Faceted almond and a vertical pupil. These planes belong only to Fim.
    draw = ImageDraw.Draw(image)

    def face(color, points):
        draw.polygon([(CENTER+x, CENTER+y) for x, y in points], fill=color)

    face('#092c27', [(-33, -1), (-21, -13), (-10, -19), (9, -19), (20, -13), (32, -1),
                     (20, 12), (9, 18), (-10, 18), (-21, 12)])
    face('#357952', [(-28, -1), (-18, -10), (-8, -15), (7, -15), (17, -10), (27, -1),
                     (17, 9), (7, 14), (-8, 14), (-18, 9)])
    face('#b7d96a', [(-21, -1), (-13, -12), (-5, -16), (6, -16), (15, -10), (20, -1),
                     (13, 10), (5, 15), (-7, 15), (-16, 8)])
    face('#e5ef9f', [(-21, -1), (-13, -12), (-5, -16), (6, -16), (15, -10), (3, -8),
                     (-6, -4), (-12, 3), (-16, 8)])
    face('#81ac4c', [(-21, -1), (-16, 8), (-7, 15), (5, 15), (13, 10), (20, -1),
                     (13, 2), (5, 8), (-3, 10), (-11, 6)])
    face(PUPIL, [(-3, -14), (2, -14), (5, -8), (5, 7), (2, 13), (-3, 13), (-6, 7), (-6, -8)])


def sprite(name, *, with_eye=True):
    colors = [tuple(bytes.fromhex(color)) + (255,) for color in GEMS[name].split()]
    four_points = name == 'ametista'
    edges = outline(four_points)
    image = Image.new('RGBA', (SIZE, SIZE))
    for j in range(SIZE):
        for i in range(SIZE):
            x, y = i+0.5-CENTER, j+0.5-CENTER
            u, v = sorted((abs(x), abs(y)), reverse=True)
            if not inside(u, v, edges):
                continue
            distance = edge_distance(u, v, edges)
            tone = facet(x, y, four_points)
            if distance < 3.1:
                tone = 0
            elif distance < 6.8:
                tone = min(tone, 2 if y > -0.35*x else 3)
            elif 10.1 < distance < 12 and y < -8 and x+y < -15:
                tone = min(6, tone+1)
            image.putpixel((i, j), colors[tone])
    if name == 'fim' and with_eye:
        draw_eye(image)
    return image


if __name__ == '__main__':
    for name in GEMS:
        sprite(name).save(ITEMS / f'gema_{name}.png')
