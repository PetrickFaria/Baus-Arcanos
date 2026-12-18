"""Extract the approved 2172 × 724 gem sheet into seven Minecraft textures."""
import argparse
from pathlib import Path

import numpy as np
from PIL import Image
from scipy import ndimage

ITEMS = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/bausarcanos/textures/item'
SIZE = 96
CROP_SIZE = 304

# Unlabeled contact sheet cells. The text begins below these boxes.
GEMS = {
    'ametista': (35, 150, 328, 470),
    'ferro': (340, 150, 635, 470),
    'ouro': (640, 150, 940, 470),
    'esmeralda': (945, 150, 1240, 470),
    'diamante': (1250, 150, 1545, 470),
    'netherita': (1550, 150, 1850, 470),
    'fim': (1855, 150, 2160, 470),
}

# Tonal ramp from the darkest outline to the brightest crystal reflection.
FIM_LUMA = (0, 22, 60, 100, 142, 181, 220, 255)
FIM_GREEN = (
    (4, 15, 11), (9, 27, 19), (18, 51, 36), (27, 73, 53),
    (38, 97, 72), (53, 122, 91), (79, 150, 116), (140, 189, 159),
)


def main_region(mask):
    labels, _ = ndimage.label(mask)
    counts = np.bincount(labels.ravel())[1:]
    if counts.size == 0:
        raise ValueError('No foreground pixels in the expected region')
    return ndimage.binary_fill_holes(labels == 1 + counts.argmax())


def mask96(mask):
    return np.asarray(Image.fromarray(mask).resize((SIZE, SIZE), Image.Resampling.NEAREST))


def cutout(sheet, box):
    left, top, right, bottom = box
    cell = sheet[top:bottom, left:right]
    matte = np.median(np.concatenate((cell[:15], cell[-10:])).reshape(-1, 3), axis=0)
    mask = main_region(np.abs(cell.astype(np.int16) - matte).max(axis=2) > 6)
    ys, xs = np.where(mask)
    cx = left + (int(xs.min()) + int(xs.max()) + 1) // 2
    cy = top + (int(ys.min()) + int(ys.max()) + 1) // 2
    half = CROP_SIZE // 2
    x0, y0, x1, y1 = cx-half, cy-half, cx+half, cy+half
    rgb = np.asarray(Image.fromarray(sheet[y0:y1, x0:x1]).resize(
        (SIZE, SIZE), Image.Resampling.NEAREST)).copy()
    # Pad only the matte, then sample the mask with the same alignment as RGB.
    full = np.zeros(sheet.shape[:2], dtype=bool)
    full[top:bottom, left:right] = mask
    return rgb, mask96(full[y0:y1, x0:x1]), (x0, y0, x1, y1)


def eye_mask(sheet, crop):
    # The green eye is more saturated than the olive crystal surrounding it.
    # Fill the central pupil and specular flash, then protect the antialiased rim.
    x0, y0, x1, y1 = crop
    left, top, right, bottom = 1940, 274, 2065, 350
    eye = sheet[top:bottom, left:right].astype(np.int16)
    red, green, blue = np.moveaxis(eye, -1, 0)
    selected = (green >= 1.55*red) & (green >= red+3) & (green > blue+2)
    protected = ndimage.binary_dilation(main_region(selected))
    mask = np.zeros((CROP_SIZE, CROP_SIZE), dtype=bool)
    mask[top-y0:bottom-y0, left-x0:right-x0] = protected
    return mask96(mask)


def apply_silhouette(rgb, individual, common):
    # Consensus only standardizes the outer rim. A missing sample borrows the
    # nearest foreground RGB from the same gem, avoiding dark matte fringes.
    extra = common & ~individual
    if extra.any():
        nearest = ndimage.distance_transform_edt(~individual, return_distances=False,
                                                  return_indices=True)
        rgb[extra] = rgb[tuple(nearest[:, extra])]
    rgba = np.zeros((SIZE, SIZE, 4), dtype=np.uint8)
    rgba[common, :3] = rgb[common]
    rgba[common, 3] = 255
    return rgba


def convert(reference):
    with Image.open(reference) as image:
        if image.size != (2172, 724):
            raise ValueError('Expected the approved 2172 × 724 PNG sheet')
        sheet = np.asarray(image.convert('RGB'))
    cuts = {name: cutout(sheet, box) for name, box in GEMS.items()}
    shared = np.count_nonzero([mask for name, (_, mask, _) in cuts.items()
                               if name != 'ametista'], axis=0) >= 4
    eye = eye_mask(sheet, cuts['fim'][2])
    sprites = {name: apply_silhouette(rgb, mask, mask if name == 'ametista' else shared)
               for name, (rgb, mask, _) in cuts.items()}
    original_fim = sprites['fim'].copy()
    body = shared & ~eye
    gray = original_fim[body, :3] @ np.array([0.2126, 0.7152, 0.0722])
    sprites['fim'][body, :3] = np.rint(
        np.column_stack([np.interp(gray, FIM_LUMA, channel) for channel in zip(*FIM_GREEN)])
    ).astype(np.uint8)
    assert np.array_equal(sprites['fim'][eye], original_fim[eye])
    return sprites, original_fim, eye


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('reference', type=Path, help='PNG original extraído do ZIP')
    parser.add_argument('--output', type=Path, default=ITEMS)
    args = parser.parse_args()
    sprites, _, _ = convert(args.reference)
    args.output.mkdir(parents=True, exist_ok=True)
    for name, rgba in sprites.items():
        Image.fromarray(rgba).save(args.output / f'gema_{name}.png')
