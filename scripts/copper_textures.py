"""Recolor the two approved Amethyst textures without changing any pixel positions."""

from colorsys import hsv_to_rgb, rgb_to_hsv

from PIL import Image

from chest_models import ROOT


def recolor_amethyst(image):
    def copper(pixel):
        r, g, b, *alpha = pixel
        if alpha == [0] or r == g == b:
            return pixel
        hue, saturation, value = rgb_to_hsv(r / 255, g / 255, b / 255)
        hue = (22 + 0.18 * max(-34, min(34, hue * 360 - 275))) / 360
        saturation = 1 - (1 - saturation) ** 1.24
        return (*(round(channel * 255) for channel in hsv_to_rgb(hue, saturation, value)), *alpha)

    result = Image.new(image.mode, image.size)
    result.putdata([copper(pixel) for pixel in image.get_flattened_data()])
    return result


if __name__ == '__main__':
    for folder, source, target in (
        ('block', 'accent_base', 'accent_cobre'),
        ('item', 'gema_ametista', 'gema_cobre'),
    ):
        folder = ROOT / 'textures' / folder
        with Image.open(folder / f'{source}.png') as image:
            recolor_amethyst(image).save(folder / f'{target}.png')
