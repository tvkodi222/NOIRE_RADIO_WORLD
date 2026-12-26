import re, subprocess, pathlib
f = pathlib.Path('app/src/main/assets/globe.html')
s = f.read_text()
out = []
out.append('=== VELICINA === %d bajtova, %d linija' % (len(s), s.count('\n')))

blocks = re.findall(r'<script(?![^>]*src)[^>]*>(.*?)</script>', s, re.S)
out.append('=== INLINE SCRIPT BLOKOVA === %d' % len(blocks))
for i, b in enumerate(blocks):
    p = pathlib.Path('/data/data/com.termux/files/usr/tmp/blk%d.js' % i)
    p.write_text(b)
    r = subprocess.run(['node', '--check', str(p)], capture_output=True, text=True)
    out.append('--- blok %d (%d linija): %s' % (i, b.count('\n'), 'SINTAKSA OK' if r.returncode == 0 else 'GRESKA'))
    if r.returncode != 0:
        out.append(r.stderr[:1500])

out.append('=== BROJ DEFINICIJA (mora biti 1) ===')
for name in ['pick', 'loadStations', 'loading', 'closePanel', 'showStations', 'selectPoint', 'playStation', 'zoom', 'animate']:
    n = len(re.findall(r'function\s+%s\s*\(' % name, s))
    out.append('%-14s %d' % (name, n))

out.append('=== KLJUCNE PROMENLJIVE ===')
for name in ['markers', 'labelSprites', 'labelsGroup', 'earth', 'group', 'ray', 'mouse', 'dragging', 'move', 'spinning', 'selectedPoint']:
    n = len(re.findall(r'(?:const|let|var)\s+(?:[^;]*?\b)?%s\b' % name, s))
    out.append('%-14s deklaracija: %d' % (name, n))

out.append('=== POINTER LISTENERI ===')
for i, l in enumerate(s.split('\n'), 1):
    if re.search(r'addEventListener\((.pointer|.click|.touch|.wheel)', l):
        out.append('%4d: %s' % (i, l.strip()[:110]))

out.append('=== DOGADJAJI: pointerup blok ===')
m = re.search(r"addEventListener\('pointerup'.*?\n\}\);", s, re.S)
out.append(m.group(0)[:700] if m else 'NEMA pointerup')

out.append('=== MARKER KOD ===')
for i, l in enumerate(s.split('\n'), 1):
    if 'markers' in l and ('push' in l or 'const markers' in l or 'let markers' in l or 'new THREE.Points' in l):
        out.append('%4d: %s' % (i, l.strip()[:120]))

pathlib.Path.home().joinpath('globe_diag2.txt').write_text('\n'.join(out))
print('\n'.join(out))
