"""verif.py sortie.png nom[:yaw[:pitch]]... : dessine les maillages exportés avec leur texture, sans lancer le jeu.
Faces arrière masquées pour les blocs (comme dans un chunk) : un trou ou une face à l'envers se voit tout de suite. Wagons : teinte rouge et or, comme WagonTexture."""
import math, os, struct, sys
import numpy as np
from PIL import Image

A = 'src/main/resources/assets/lapapeterie_parc/'
C0, C1 = np.array((176, 46, 38)), np.array((254, 216, 61))


def charge(nom):
    d = open(A + f'meshes/{nom}.mesh', 'rb').read()
    n = struct.unpack('>i', d[:4])[0]
    v = np.frombuffer(d[4:], '>f4').reshape(n, 4, 8).astype(float)
    base = nom.replace('_loin', '')
    w = os.path.exists(A + f'textures/wagon/{base}.png')
    t = np.asarray(Image.open(A + f'textures/{"wagon" if w else "block"}/{base}.png').convert('RGB')).astype(float)
    if w:
        m = np.asarray(Image.open(A + f'textures/wagon/{base}_m.png').convert('RGB')).repeat(t.shape[0] // Image.open(A + f'textures/wagon/{base}_m.png').size[0], 0)
        m = m.repeat(t.shape[1] // (m.shape[1]), 1)[..., 0]
        t = np.where((m > 160)[..., None], np.minimum(255, t * C0 / 232), np.where((m >= 64)[..., None], np.minimum(255, t * C1 / 232), t))
    return v, t, not w


def rendu(noms, yaw=35, pitch=24, px=420):
    P = [charge(n) for n in noms]
    allv = np.concatenate([p[0][..., :3].reshape(-1, 3) for p in P]); c = (allv.min(0) + allv.max(0)) / 2; s = px * 0.86 / np.linalg.norm(allv.max(0) - allv.min(0))
    a, b = math.radians(yaw), math.radians(pitch)
    d = np.array((math.sin(a) * math.cos(b), math.sin(b), -math.cos(a) * math.cos(b)))   # vers la caméra ; le nord est -z
    r = np.cross((0, 1, 0), d); r /= np.linalg.norm(r); u = np.cross(d, r)
    img, z = np.full((px, px, 3), (150., 165., 180.)), np.full((px, px), -1e9)
    faux = 0
    for v, t, cull in P:
        h, w_ = t.shape[:2]
        X, Y, Z = (v[..., :3] - c) @ r * s + px / 2, px / 2 - (v[..., :3] - c) @ u * s, (v[..., :3] - c) @ d
        g = np.cross(v[:, 2, :3] - v[:, 0, :3], v[:, 3, :3] - v[:, 1, :3]); g += np.where(np.abs(g).sum(1, keepdims=True) < 1e-9, np.cross(v[:, 1, :3] - v[:, 0, :3], v[:, 2, :3] - v[:, 0, :3]), 0)
        faux += int(((g * v[..., 5:].sum(1)).sum(1) < -1e-7).sum())
        for q in range(len(v)):
            if cull and g[q] @ d <= 0: continue
            for tri in ((0, 1, 2), (0, 2, 3)):
                x, y, zz = X[q, tri], Y[q, tri], Z[q, tri]
                den = (y[1] - y[2]) * (x[0] - x[2]) + (x[2] - x[1]) * (y[0] - y[2])
                if abs(den) < 1e-6: continue
                x0, x1, y0, y1 = max(0, int(x.min())), min(px - 1, int(x.max()) + 1), max(0, int(y.min())), min(px - 1, int(y.max()) + 1)
                if x1 < x0 or y1 < y0: continue
                gy, gx = np.mgrid[y0:y1 + 1, x0:x1 + 1]
                l0 = ((y[1] - y[2]) * (gx - x[2]) + (x[2] - x[1]) * (gy - y[2])) / den; l1 = ((y[2] - y[0]) * (gx - x[2]) + (x[0] - x[2]) * (gy - y[2])) / den; l2 = 1 - l0 - l1
                dep = l0 * zz[0] + l1 * zz[1] + l2 * zz[2]
                ok = (l0 >= -1e-3) & (l1 >= -1e-3) & (l2 >= -1e-3) & (dep > z[y0:y1 + 1, x0:x1 + 1])
                if not ok.any(): continue
                uu = sum(l * v[q, k, 3] for l, k in zip((l0, l1, l2), tri)); vv = sum(l * v[q, k, 4] for l, k in zip((l0, l1, l2), tri))
                col = t[np.clip((vv * h).astype(int), 0, h - 1), np.clip((uu * w_).astype(int), 0, w_ - 1)]
                z[y0:y1 + 1, x0:x1 + 1][ok] = dep[ok]; img[y0:y1 + 1, x0:x1 + 1][ok] = col[ok]
    return Image.fromarray(img.astype('uint8')), faux


if __name__ == '__main__':
    ims = []
    for a in sys.argv[2:]:
        p = a.split(':')
        im, faux = rendu(p[0].split('+'), float(p[1]) if len(p) > 1 else 35, float(p[2]) if len(p) > 2 else 24)
        print(p[0], ': faces dont la normale contredit le sens :', faux); ims.append(im)
    n = min(4, len(ims)); s = Image.new('RGB', (420 * n, 420 * ((len(ims) + n - 1) // n)))
    for i, im in enumerate(ims): s.paste(im, (i % n * 420, i // n * 420))
    s.save(sys.argv[1])
