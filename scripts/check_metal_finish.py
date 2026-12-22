"""Audit the exact visual-only scope of 1.0.5 against the approved 1.0.4."""
from pathlib import Path
from statistics import mean
import io
import json
import subprocess
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
BASE = '2b0812d75847aa298c2d6cb13be7c12626505610'
APPROVED = '6e373d664c6d13693089c55c24cd2eba778859e5'
FOLDER = 'src/main/resources/assets/bausarcanos/textures/block/'
ALLOWED = {FOLDER + name + '.png' for name in ('panel', 'metal', 'dark', 'accent_ender')}


def before(name, revision=BASE):
    return subprocess.check_output(['git', 'show', f'{revision}:{name}'], cwd=ROOT)


def light(rgb):
    return sum(c * w for c, w in zip(rgb, (.2126, .7152, .0722)))


def verify_metal_finish():
    names = subprocess.check_output(['git', 'ls-tree', '-r', '--name-only', BASE, 'src'], cwd=ROOT, text=True).splitlines()
    # 1.0.5 preserved all non-metal resources. Check that release on its own
    # snapshot and retain the pixel checks against the actual current sprites.
    assert set(names) == set(subprocess.check_output(
        ['git', 'ls-tree', '-r', '--name-only', APPROVED, 'src'], cwd=ROOT, text=True).splitlines())
    for name in names:
        if name not in ALLOWED:
            assert before(name, APPROVED) == before(name), f'Protected resource/source changed: {name}'
    print('PASS 1.0.5: only 4 PNGs changed in src; all Java, models/UV, recipes, GUI, black contours, gold, eye white, items, Vazio accent and other colored accents are byte-identical to 1.0.4')
    averages = {}
    for name in sorted(ALLOWED):
        a = Image.open(io.BytesIO(before(name)))
        assert (ROOT / name).read_bytes() == before(name, APPROVED)
        b = Image.open(ROOT / name)
        assert a.size == b.size == (32, 32) and a.mode == b.mode == 'RGB'
        kind = Path(name).stem
        count = 0
        mapping = {}
        for y in range(32):
            for x in range(32):
                old, new = a.getpixel((x, y)), b.getpixel((x, y))
                if kind == 'accent_ender':
                    assert old[1] > old[2] > old[0] and new[1] > new[2] > new[0]
                    assert light(new) < light(old), 'Compensating brightening of Fim accent'
                    assert mapping.setdefault(old, new) == new, 'Same original tone mapped inconsistently'
                if old == new:
                    continue
                count += 1
                if kind != 'accent_ender':
                    assert 2 <= x < 30 and 2 <= y < 30, 'Original metal border changed'
                    assert not (kind == 'panel' and y in (6, 7, 14, 15, 22, 23)), 'Original panel separation changed'
                    delta = [new[i] - old[i] for i in range(3)]
                    assert len(set(delta)) == 1, 'Metal changed hue instead of brightness'
                    assert max(map(abs, delta)) <= (10 if kind == 'dark' else 24), 'Excessive metal contrast'
        if kind == 'accent_ender':
            assert count == 1024 and len(set(mapping.values())) == len(mapping), 'Approved Fim tonal detail collapsed'
            ordered = sorted(mapping, key=light)
            assert all(light(mapping[x]) < light(mapping[y]) for x, y in zip(ordered, ordered[1:])), 'Facet brightness order changed'
            assert mapping[(23, 202, 137)] == (23, 107, 58), 'Fim base is not the requested deep green'
            print(f'PASS Fim: {len(mapping)} original tones retained distinctly, same pixel partitions, darker luminance throughout, base #176B3A')
        else:
            assert count > 450
            old_mean = mean(light(c) for c in a.get_flattened_data())
            averages[kind] = new_mean = mean(light(c) for c in b.get_flattened_data())
            assert abs(new_mean - old_mean) < 6, 'Changed the identity of the metal'
            if kind == 'dark':
                assert max(c[1] for c in b.get_flattened_data()) < 55, 'Dark iron became light iron'
            print(f'PASS {kind}: {count} interior pixels; borders/seams and original gray hue retained; average luminance {old_mean:.1f} -> {new_mean:.1f}')
    assert averages['metal'] > averages['panel'] > averages['dark']
    for tier in ('base', 'ferro', 'ouro', 'diamante', 'esmeralda', 'ender', 'netherita', 'vazio'):
        model = json.loads((ROOT / f'src/main/resources/assets/bausarcanos/models/block/body_{tier}.json').read_text())
        if 'parent' in model:
            parent_name = model['parent'].split(':')[1]
            parent = json.loads((ROOT / f'src/main/resources/assets/bausarcanos/models/{parent_name}.json').read_text())
            model = parent | {'textures': parent['textures'] | model['textures']}
        materials = {model['textures'][face['texture'][1:]] for element in model['elements'] for face in element['faces'].values()}
        assert {f'bausarcanos:block/{name}' for name in ('panel', 'metal', 'dark')} <= materials
    print('PASS: all 8 chest bodies use the refined shared iron materials; dark/light distinction and original emissive selectors preserved')


if __name__ == '__main__':
    verify_metal_finish()
