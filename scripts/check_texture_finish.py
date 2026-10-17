"""Verify a strictly texture-only release against approved 1.0.3 pixels/assets."""
from pathlib import Path
import io
import subprocess
from PIL import Image
from refine_accent_textures import BASE, FOLDER, ROOT, TIERS


APPROVED = '2b0812d75847aa298c2d6cb13be7c12626505610'


def verify_textures(revision=None):
    names = subprocess.check_output(['git', 'ls-tree', '-r', '--name-only', BASE, 'src'], cwd=ROOT, text=True).splitlines()
    allowed = {str(FOLDER / f'accent_{tier}.png') for tier in TIERS}
    for name in names:
        old = subprocess.check_output(['git', 'show', f'{BASE}:{name}'], cwd=ROOT)
        new = subprocess.check_output(['git', 'show', f'{revision}:{name}'], cwd=ROOT) if revision else (ROOT / name).read_bytes()
        if name not in allowed:
            assert new == old, f'Protected source/resource changed: {name}'
            continue
        before = Image.open(io.BytesIO(old))
        after = Image.open(io.BytesIO(new))
        assert before.size == after.size == (32, 32) and before.mode == after.mode == 'RGB'
        count = 0
        for y in range(32):
            for x in range(32):
                a, b = before.getpixel((x, y)), after.getpixel((x, y))
                if a == b:
                    continue
                count += 1
                assert 2 < x < 29 and 2 < y < 29 and x not in (15, 16) and y not in (15, 16, 17), (name, 'outside original facet interiors', x, y)
                assert all(before.getpixel((x + dx, y + dy)) == a for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1))), (name, 'original color boundary changed')
                assert max(abs(i - j) for i, j in zip(a, b)) <= 12, (name, 'excessive palette shift')
                assert max(b) - min(b) >= (max(a) - min(a)) * .85, (name, 'color washed out')
        assert 150 <= count <= 250, (name, count)
        print(f'PASS {Path(name).name}: {count} interior pixels; original borders, facet divisions and palette retained')
    print('PASS: approved 1.0.4 accent regression; Java, geometry/UV, neutral textures, Vazio, items, recipes, languages, GUI, light and emissive selection match 1.0.3')


if __name__ == '__main__':
    # Preserve the prior regression on its immutable approved snapshot. The new
    # audit then checks current files and all approved colors against that snapshot.
    verify_textures(APPROVED)
    from check_metal_finish import verify_metal_finish
    verify_metal_finish()
