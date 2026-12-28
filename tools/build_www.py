"""Membuat app/src/main/assets/www/index.html dari web/launcher.html:
pustaka CDN diganti berkas lokal (lib/) dan model 3D (web/ertiga.glb) disalin
sebagai berkas biner terpisah agar ukuran HTML kecil dan startup cepat.
Jalankan: python3 tools/build_www.py"""
import pathlib
import shutil

root = pathlib.Path(__file__).resolve().parent.parent
out_dir = root / 'app/src/main/assets/www'
out_dir.mkdir(parents=True, exist_ok=True)
s = (root / 'web/launcher.html').read_text(encoding='utf-8')
rep = [
    (
        '<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Plus+Jakarta+Sans:wght@400;500;600;700;800&display=swap">',
        '<link rel="stylesheet" href="lib/fonts.css">',
    ),
    ('https://cdn.jsdelivr.net/npm/three@0.147.0/build/three.min.js', 'lib/three.min.js'),
    ('https://cdn.jsdelivr.net/npm/three@0.147.0/examples/js/controls/OrbitControls.js', 'lib/OrbitControls.js'),
    ('https://cdn.jsdelivr.net/npm/three@0.147.0/examples/js/loaders/GLTFLoader.js', 'lib/GLTFLoader.js'),
]
for a, b in rep:
    assert a in s, f'Teks tidak ditemukan: {a}'
    s = s.replace(a, b)
for bad in ('cdn.jsdelivr', 'cdnjs', 'googleapis'):
    assert bad not in s, f'Masih ada referensi CDN: {bad}'
(out_dir / 'index.html').write_text(s, encoding='utf-8')
glb_dst = out_dir / 'ertiga.glb'
shutil.copy2(root / 'web/ertiga.glb', glb_dst)
print('index.html dibuat:', len(s), 'byte | ertiga.glb:', glb_dst.stat().st_size, 'byte')
