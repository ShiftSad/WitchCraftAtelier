"""
Renderizador de voxels isometrico (numpy + PIL).

Desenha apenas as faces expostas de cada voxel, em projecao ortografica,
com sombreamento Lambert + oclusao de ambiente simples. Estilo Minecraft.

Uso:
    from render import render_voxels
    render_voxels(voxels, palette, "out.png", az=35, el=28)

`voxels` e um dict {(x, y, z): material_name}.
`palette` e um dict {material_name: (r, g, b)}.
"""
from __future__ import annotations

import math
import numpy as np
from PIL import Image, ImageDraw


# Faces de um cubo unitario: (normal, [4 cantos no sentido anti-horario]).
# Cantos em coordenadas locais 0..1.
_FACES = {
    (1, 0, 0):  [(1, 0, 0), (1, 1, 0), (1, 1, 1), (1, 0, 1)],
    (-1, 0, 0): [(0, 0, 1), (0, 1, 1), (0, 1, 0), (0, 0, 0)],
    (0, 1, 0):  [(0, 1, 1), (1, 1, 1), (1, 1, 0), (0, 1, 0)],
    (0, -1, 0): [(0, 0, 0), (1, 0, 0), (1, 0, 1), (0, 0, 1)],
    (0, 0, 1):  [(0, 0, 1), (1, 0, 1), (1, 1, 1), (0, 1, 1)],
    (0, 0, -1): [(0, 1, 0), (1, 1, 0), (1, 0, 0), (0, 0, 0)],
}


def _rotation(az_deg: float, el_deg: float):
    az = math.radians(az_deg)
    el = math.radians(el_deg)
    ca, sa = math.cos(az), math.sin(az)
    ce, se = math.cos(el), math.sin(el)

    def project(p):
        x, y, z = p
        # rotacao em torno do eixo vertical (y)
        x1 = x * ca - z * sa
        z1 = x * sa + z * ca
        # inclinacao (pitch)
        y2 = y * ce - z1 * se
        z2 = y * se + z1 * ce
        return x1, y2, z2  # (screen_x, screen_y, depth)

    # direcao de visada (para dentro da tela)
    view = (ce * sa, se, ce * ca)
    return project, view


def render_voxels(voxels, palette, out_path, az=35.0, el=30.0,
                  scale=14, ss=2, light=(-0.5, 1.0, 0.35),
                  bg=(245, 244, 238), margin=20):
    if not voxels:
        raise ValueError("sem voxels para renderizar")

    project, view = _rotation(az, el)

    occ = set(voxels.keys())

    # normaliza luz
    lx, ly, lz = light
    ln = math.sqrt(lx * lx + ly * ly + lz * lz)
    light = (lx / ln, ly / ln, lz / ln)

    # determina faces visiveis e expostas; coleta poligonos
    polys = []  # (depth, screen_pts, color)
    for (x, y, z), mat in voxels.items():
        base = np.array(palette[mat], dtype=float)
        cx, cy, cz = x + 0.5, y + 0.5, z + 0.5
        # profundidade do centro para ordenacao
        center_depth = cx * view[0] + cy * view[1] + cz * view[2]
        for n, corners in _FACES.items():
            # visivel? (normal aponta para a camera => dot(n, view) < 0)
            nd = n[0] * view[0] + n[1] * view[1] + n[2] * view[2]
            if nd >= -1e-6:
                continue
            # exposta? (vizinho vazio)
            nb = (x + n[0], y + n[1], z + n[2])
            if nb in occ:
                continue
            # sombreamento Lambert
            lam = n[0] * light[0] + n[1] * light[1] + n[2] * light[2]
            shade = 0.62 + 0.38 * max(0.0, lam)
            # oclusao de ambiente por face: conta vizinhos no plano da face
            ao = _face_ao(occ, (x, y, z), n)
            shade *= ao
            color = tuple(int(max(0, min(255, c * shade))) for c in base)
            pts = []
            for corner in corners:
                wx, wy, wz = x + corner[0], y + corner[1], z + corner[2]
                sx, sy, _ = project((wx, wy, wz))
                pts.append((sx, sy))
            polys.append((center_depth, pts, color))

    # bounds
    xs = [p[0] for _, pts, _ in polys for p in pts]
    ys = [p[1] for _, pts, _ in polys for p in pts]
    minx, maxx = min(xs), max(xs)
    miny, maxy = min(ys), max(ys)

    s = scale * ss
    m = margin * ss
    w = int((maxx - minx) * s) + 2 * m
    h = int((maxy - miny) * s) + 2 * m

    def to_screen(p):
        sx = (p[0] - minx) * s + m
        sy = (maxy - p[1]) * s + m  # inverte y (tela cresce para baixo)
        return (sx, sy)

    img = Image.new("RGB", (w, h), bg)
    draw = ImageDraw.Draw(img)

    # painter's algorithm: do mais distante para o mais proximo
    polys.sort(key=lambda t: t[0], reverse=True)
    for _, pts, color in polys:
        sp = [to_screen(p) for p in pts]
        draw.polygon(sp, fill=color)

    if ss > 1:
        img = img.resize((w // ss, h // ss), Image.LANCZOS)
    img.save(out_path)
    return img.size


def _face_ao(occ, pos, n):
    """Escurece a face se houver voxels vizinhos no plano dela (vincos)."""
    x, y, z = pos
    # eixos perpendiculares a normal
    if n[0] != 0:
        axes = [(0, 1, 0), (0, 0, 1)]
    elif n[1] != 0:
        axes = [(1, 0, 0), (0, 0, 1)]
    else:
        axes = [(1, 0, 0), (0, 1, 0)]
    count = 0
    for a in axes:
        for s in (-1, 1):
            nb = (x + n[0] + a[0] * s, y + n[1] + a[1] * s, z + n[2] + a[2] * s)
            if nb in occ:
                count += 1
    return 1.0 - 0.12 * count


def render_multi(voxels, palette, out_path, angles=None, **kw):
    """Renderiza varios angulos lado a lado num unico PNG."""
    if angles is None:
        angles = [(30, 28), (120, 28), (210, 28), (300, 28)]
    imgs = []
    for i, (az, el) in enumerate(angles):
        tmp = out_path.replace(".png", f"_t{i}.png")
        render_voxels(voxels, palette, tmp, az=az, el=el, **kw)
        imgs.append(Image.open(tmp))
    hmax = max(im.height for im in imgs)
    total_w = sum(im.width for im in imgs) + 10 * (len(imgs) - 1)
    sheet = Image.new("RGB", (total_w, hmax), (255, 255, 255))
    x = 0
    for im in imgs:
        sheet.paste(im, (x, (hmax - im.height) // 2))
        x += im.width + 10
    sheet.save(out_path)
    return sheet.size
