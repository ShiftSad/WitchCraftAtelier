"""
Gerador procedural de uma OLIVEIRA ANTIGA em voxels.

Assinaturas visuais (ver fotos de referencia):
  - tronco curto, MACICO e atarracado, formado por varios "cordoes" de madeira
    que espiralam e se entrelacam, com sulcos e ocos profundos;
  - base com raizes alargadas (contrafortes) que se espalham pelo chao;
  - poucos limbos grossos e retorcidos que partem do topo do tronco;
  - copa larga e abobadada (mais larga que alta), de folhas pequenas e
    prateadas/sage, com lobos irregulares e aberturas mostrando os galhos.

build() -> (voxels: dict[(x,y,z)] -> material, palette: dict[mat] -> (r,g,b))
"""
from __future__ import annotations

import math
import numpy as np

from noise import ValueNoise3D


# Paleta SILVERWOOD (Witch Hat Atelier): casca prateada com sulcos em
# teal escuro, folhagem sage/petroleo com brilhos de prata, e o selo
# magico luminoso em ciano-claro que define a arvore no Special Chapter.
PALETTE = {
    "bark_dark":  (58, 78, 80),
    "bark":       (162, 170, 169),
    "bark_light": (206, 213, 210),
    "wood":       (184, 192, 190),
    "leaf_dark":  (48, 86, 82),
    "leaf_mid":   (96, 136, 120),
    "leaf_light": (156, 188, 166),
    "leaf_silver":(208, 224, 206),
    "seal_core":  (120, 200, 192),
    "seal_glow":  (228, 248, 242),
    "soil":       (118, 122, 120),
    "soil_dark":  (90, 96, 96),
    "rock":       (190, 196, 198),
    "rock_dark":  (150, 158, 160),
}


class OliveTree:
    def __init__(self, seed=7):
        self.seed = seed
        self.rng = np.random.default_rng(seed)
        self.n = ValueNoise3D(seed=seed, res=32)
        self.n2 = ValueNoise3D(seed=seed + 101, res=20)
        self.vox: dict[tuple[int, int, int], str] = {}

    # ------------------------------------------------------------------ utils
    def set(self, x, y, z, mat, overwrite=True):
        if y < -3:
            return
        k = (int(round(x)), int(round(y)), int(round(z)))
        if not overwrite and k in self.vox:
            return
        self.vox[k] = mat

    # leve curvatura/inclinacao do eixo do tronco em funcao da altura
    def axis(self, y):
        ox = 1.6 * math.sin(y * 0.18) + 0.8
        oz = 1.2 * math.sin(y * 0.13 + 1.0)
        return ox, oz

    # casca com variacao de tom por ruido + sulcos verticais em espiral
    def bark_voxel(self, x, y, z):
        ox, oz = self.axis(y)
        ang = math.atan2(z - oz, x - ox)
        # vincos QUASE verticais que acompanham os cordoes do tronco
        # (deriva lenta com a altura -> cordoes longos, nao bandas horizontais)
        spiral = 0.5 + 0.5 * math.sin(ang * self.n_strands - y * self.twist * self.n_strands)
        groove = self.n2.fbm(x * 0.55, y * 0.45, z * 0.55, octaves=3, freq=0.3)
        # sulcos escuros sao apenas acentos: cobertura menor para a casca
        # ler como PRATA (silverwood), nao carvao.
        if spiral < 0.24 or groove < 0.26:
            mat = "bark_dark"
        else:
            f = self.n.fbm(x, y, z, octaves=3, freq=0.22)
            mat = "bark_light" if f > 0.5 else "bark"
        self.set(x, y, z, mat)

    def _stamp_bark_blob(self, cx, cy, cz, r):
        ri = int(math.ceil(r)) + 1
        for dx in range(-ri, ri + 1):
            for dy in range(-ri, ri + 1):
                for dz in range(-ri, ri + 1):
                    d = math.sqrt(dx * dx + dy * dy + dz * dz)
                    rr = r * (0.84 + 0.32 * self.n.fbm(
                        cx + dx, (cy + dy) * 1.3, cz + dz, octaves=2, freq=0.25))
                    if d <= rr:
                        self.bark_voxel(cx + dx, cy + dy, cz + dz)

    # ----------------------------------------------------------------- tronco
    def build_trunk(self):
        H = 13              # altura do tronco antes dos limbos
        n_strands = 7
        phases = [i * 2 * math.pi / n_strands +
                  0.3 * self.rng.standard_normal() for i in range(n_strands)]
        twist = 0.16        # rad por bloco -> torcao suave (cordoes verticais)
        self.n_strands = n_strands
        self.twist = twist
        tops = []           # (x, y, z, ang) do topo de cada cordao

        for i in range(n_strands):
            ph = phases[i]
            wob_seed = self.rng.uniform(0, 100)
            for y in range(0, H + 1):
                t = y / H
                ox, oz = self.axis(y)
                # raio orbital: largo na base, estreito no topo (cintura cheia)
                # + contraforte: forte alargamento nos primeiros blocos
                flare = 4.2 * max(0.0, 1.0 - y / 4.0) ** 1.4
                orbit = 3.2 * (1 - t) ** 0.8 + 1.8 + flare
                ang = ph + twist * y
                wob = 1.0 * (self.n.fbm(wob_seed, y * 0.5, i * 3.1,
                                        octaves=3, freq=0.4) - 0.5)
                cx = ox + math.cos(ang) * orbit + math.cos(ang * 1.7) * wob
                cz = oz + math.sin(ang) * orbit + math.sin(ang * 1.7) * wob
                # espessura do cordao: grosso embaixo, afina pouco em cima
                rad = (3.0 * (1 - t) ** 0.6 + 2.2) + 0.5 * self.n2.fbm(
                    cx, y, cz, octaves=2, freq=0.3)
                self._stamp_bark_blob(cx, y, cz, rad)
                if y == H:
                    tops.append((cx, y, cz, ang))

        # nucleo central preenchendo o miolo
        for y in range(0, H + 1):
            t = y / H
            ox, oz = self.axis(y)
            core = 2.8 * (1 - t) ** 0.7 + 2.0
            self._stamp_bark_blob(ox, y, oz, core)

        self._carve_hollow(H)
        self._build_roots()
        return tops, H

    def _carve_hollow(self, H):
        ang = self.rng.uniform(0, 2 * math.pi)
        ca, sa = math.cos(ang), math.sin(ang)
        for y in range(2, H - 3):
            ox, oz = self.axis(y)
            hx = ox + ca * 3.2
            hz = oz + sa * 3.2
            r = 1.7
            ri = int(math.ceil(r))
            for dx in range(-ri, ri + 1):
                for dy in range(-1, 2):
                    for dz in range(-ri, ri + 1):
                        if dx * dx + dz * dz > r * r:
                            continue
                        px, pz = (hx + dx) - ox, (hz + dz) - oz
                        if px * ca + pz * sa < 1.5:   # so abre para fora
                            continue
                        self.vox.pop((int(round(hx + dx)), y + dy,
                                      int(round(hz + dz))), None)

    def _build_roots(self):
        # contrafortes grossos e curtos que descem ate o chao e se espalham
        n_roots = 8
        for i in range(n_roots):
            ang = i * 2 * math.pi / n_roots + 0.25 * self.rng.standard_normal()
            length = self.rng.uniform(5, 8)
            ox, oz = self.axis(2.5)
            x, z = ox, oz
            y = self.rng.uniform(3.0, 5.0)
            steps = int(length)
            dirx, dirz = math.cos(ang), math.sin(ang)
            r = self.rng.uniform(3.0, 4.0)   # raiz grossa na saida do tronco
            for s in range(steps):
                f = s / steps
                x += dirx * 1.0
                z += dirz * 1.0
                y = max(0.0, y - 1.1)        # desce rapido ate o solo
                ang += 0.22 * (self.n.fbm(x, y, z, octaves=2, freq=0.4) - 0.5)
                dirx, dirz = math.cos(ang), math.sin(ang)
                rr = r * (1 - 0.55 * f) + 0.9
                self._stamp_bark_blob(x, y, z, rr)

    # ----------------------------------------------------------------- limbos
    def build_limbs(self, tops, H):
        # galhos visiveis e ramificados que sustentam tufos de folhas nas pontas
        tips = []          # (pos, depth) -> ancora de cada tufo de folha
        chosen = list(range(len(tops)))
        self.rng.shuffle(chosen)
        chosen = chosen[:7]
        for idx in chosen:
            cx, cy, cz, ang = tops[idx]
            out = np.array([math.cos(ang), 0.0, math.sin(ang)])
            d = np.array([out[0] * 0.6, 1.25, out[2] * 0.6])
            d = d / np.linalg.norm(d)
            self._grow_branch(np.array([cx, cy, cz], float), d,
                              length=self.rng.uniform(15, 20),
                              radius=self.rng.uniform(2.2, 3.0),
                              depth=0, tips=tips)
        return tips

    def _grow_branch(self, pos, d, length, radius, depth, tips):
        steps = int(length)
        for s in range(steps):
            f = s / max(1, steps)
            r = max(0.6, radius * (1 - 0.74 * f))
            self._stamp_bark_blob(pos[0], pos[1], pos[2], r)
            nx = self.n.fbm(pos[0], pos[1], pos[2], octaves=3, freq=0.35) - 0.5
            nz = self.n2.fbm(pos[0], pos[1], pos[2], octaves=3, freq=0.35) - 0.5
            ny = self.n.fbm(pos[2], pos[0], pos[1], octaves=3, freq=0.3) - 0.5
            turn = np.array([nx, ny * 0.6, nz]) * 0.95
            grav = -0.04 * f
            d = d + turn + np.array([0, grav, 0])
            d = d / (np.linalg.norm(d) + 1e-9)
            pos = pos + d * 1.3
            forks = (int(steps * 0.35), int(steps * 0.58), int(steps * 0.80))
            if depth < 4 and steps > 4 and s in forks:
                # eixo de desvio aleatorio em torno da direcao atual
                ax = np.cross(d, [0, 1, 0])
                if np.linalg.norm(ax) < 1e-3:
                    ax = np.array([1.0, 0, 0])
                ax = ax / np.linalg.norm(ax)
                ax = _rotate(ax, d, self.rng.uniform(0, 2 * math.pi))
                ang2 = self.rng.uniform(0.5, 1.05) * (1 if self.rng.random() < .5 else -1)
                nd = _rotate(d, ax, ang2)
                self._grow_branch(pos.copy(), nd, length=length * 0.55,
                                  radius=r * 0.78, depth=depth + 1, tips=tips)
        tips.append((tuple(pos), depth))

    # ------------------------------------------------------------------ copa
    def _stamp_leaf_clump(self, cx, cy, cz, r):
        """Tufo de folhas DEFINIDO: massa solida arredondada, silhueta um
        pouco irregular, prata no topo e teal escuro embaixo."""
        ri = int(math.ceil(r)) + 1
        for dx in range(-ri, ri + 1):
            for dy in range(-ri, ri + 1):
                for dz in range(-ri, ri + 1):
                    d = math.sqrt(dx * dx + dy * dy + dz * dz)
                    surf = r * (0.80 + 0.34 * self.n.fbm(
                        cx + dx, (cy + dy) * 1.2, cz + dz, octaves=3, freq=0.5))
                    if d > surf:
                        continue
                    local = dy / max(1.0, r)                 # -1 (base) .. +1 (topo)
                    sh = self.n2.fbm(cx + dx, cy + dy, cz + dz,
                                     octaves=2, freq=0.6) - 0.5
                    v = 0.5 + 0.34 * local + 0.28 * sh
                    if v > 0.66:
                        mat = "leaf_silver"
                    elif v > 0.42:
                        mat = "leaf_light"
                    elif v > 0.20:
                        mat = "leaf_mid"
                    else:
                        mat = "leaf_dark"
                    self.set(cx + dx, cy + dy, cz + dz, mat, overwrite=False)

    def build_canopy(self, tips):
        """Folhagem RALA e DEFINIDA (estilo Silverwood): tufos discretos nas
        pontas dos galhos, com vaos mostrando a ramagem. Sem massa solida."""
        if not tips:
            return
        # so as pontas mais altas recebem tufos -> folhas na coroa, galhos a vista
        ys = [p[1] for p, _ in tips]
        ymin, ymax = min(ys), max(ys)
        thr = ymin + 0.35 * (ymax - ymin)
        for (px, py, pz), depth in tips:
            if py < thr:
                continue
            # tufos das pontas finas menores e mais nitidos; internos um pouco maiores
            r = 4.4 - 0.5 * depth + self.rng.uniform(-0.4, 0.4)
            r = max(2.6, r)
            self._stamp_leaf_clump(px, py, pz, r)

    # ------------------------------------------------------------------- selo
    def build_seal(self, tips):
        """Selo magico circular embutido na copa (assinatura da Silverwood).

        Anel luminoso externo + anel ciano interno + raios e um hexagrama
        de runas. Abre um vao na folhagem ao redor para ficar visivel.
        """
        if not tips:
            return
        # centro horizontal = centroide das folhas; topo = coroa da copa
        leaves = [(p, m) for p, m in self.vox.items() if m.startswith("leaf")]
        if not leaves:
            return
        lx = [p[0] for p, _ in leaves]
        ly = [p[1] for p, _ in leaves]
        lz = [p[2] for p, _ in leaves]
        cx = sum(lx) / len(lx)
        cz = sum(lz) / len(lz)
        topy = max(ly)
        cy = topy - 9.0    # afundado na copa: folhas emolduram a borda

        R = 10.0           # raio externo do anel
        band = 1.7         # espessura do anel externo
        inner = 6.5        # raio do anel interno
        spokes = 6         # raios ligando os aneis
        spoke_w = 0.16     # meia-largura angular do raio (rad)

        ri = int(math.ceil(R)) + 1
        # 1) abertura: o miolo do anel atravessa a copa (ve-se atraves dele);
        #    sobre a faixa do anel removo so uma folga rasa em z, para o selo
        #    aparecer mas as folhas ao redor (raio > R) continuarem como moldura.
        for dx in range(-ri, ri + 1):
            for dy in range(-ri, ri + 1):
                rr = math.hypot(dx, dy)
                if rr > R:
                    continue
                x = int(round(cx + dx))
                y = int(round(cy + dy))
                zspan = (int(R) + 2) if rr <= inner else 3
                for dz in range(-zspan, zspan + 1):
                    k = (x, y, int(round(cz + dz)))
                    if self.vox.get(k, "").startswith("leaf"):
                        self.vox.pop(k, None)

        # 2) desenha o selo em algumas camadas de z (espessura fina)
        for dz in (-1, 0, 1):
            z = cz + dz
            for dx in range(-ri, ri + 1):
                for dy in range(-ri, ri + 1):
                    rr = math.hypot(dx, dy)
                    ang = math.atan2(dy, dx)
                    mat = None
                    # aneis concentricos
                    if R - band <= rr <= R:
                        mat = "seal_glow"
                    elif inner - 1.0 <= rr <= inner:
                        mat = "seal_core"
                    # raios radiais entre os dois aneis
                    if mat is None and inner <= rr <= R - band:
                        a = (ang % (2 * math.pi / spokes))
                        a = min(a, 2 * math.pi / spokes - a)
                        if a < spoke_w:
                            mat = "seal_core"
                    # hexagrama central (duas triangulos) via duas barras finas
                    if mat is None and rr <= inner - 1.0:
                        for base in (0.0, math.pi / 3, 2 * math.pi / 3):
                            # distancia ate a reta que passa pela origem no angulo base
                            dperp = abs(-math.sin(base) * dx + math.cos(base) * dy)
                            if dperp < 0.7 and rr < inner - 1.0:
                                mat = "seal_glow"
                                break
                    if mat:
                        self.set(cx + dx, cy + dy, z, mat)

    # ------------------------------------------------------ pos-processamento
    def keep_largest_component(self):
        """Remove pedacos flutuantes (folhas soltas), mantem a arvore inteira."""
        occ = self.vox
        seen = set()
        best = []
        nbrs = [(1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)]
        for start in occ:
            if start in seen:
                continue
            comp = []
            stack = [start]
            seen.add(start)
            while stack:
                p = stack.pop()
                comp.append(p)
                px, py, pz = p
                for dx, dy, dz in nbrs:
                    q = (px + dx, py + dy, pz + dz)
                    if q in occ and q not in seen:
                        seen.add(q)
                        stack.append(q)
            if len(comp) > len(best):
                best = comp
        keep = set(best)
        self.vox = {k: v for k, v in occ.items() if k in keep}

    def build_ground(self):
        # solo irregular com pedras claras, como nas fotos (oliveiras em pedregal)
        R = 13
        for x in range(-R, R + 1):
            for z in range(-R, R + 1):
                d = math.sqrt(x * x + z * z)
                if d > R:
                    continue
                hn = self.n2.fbm(x, 0, z, octaves=3, freq=0.25)
                top = int(round(1.5 * (1 - d / R) + 1.8 * hn)) - 1
                for y in range(-2, top + 1):
                    mat = "soil" if self.n.fbm(x, y, z, octaves=2, freq=0.3) > 0.45 \
                        else "soil_dark"
                    self.set(x, y, z, mat, overwrite=False)
        # pedras de calcario espalhadas
        n_rocks = 26
        for _ in range(n_rocks):
            ang = self.rng.uniform(0, 2 * math.pi)
            rr = self.rng.uniform(5, R)
            rx = math.cos(ang) * rr
            rz = math.sin(ang) * rr
            ry = self.n2.fbm(rx, 0, rz, octaves=2, freq=0.25) * 1.5
            rad = self.rng.uniform(1.0, 2.2)
            ri = int(math.ceil(rad))
            for dx in range(-ri, ri + 1):
                for dy in range(-ri, ri + 1):
                    for dz in range(-ri, ri + 1):
                        if dx * dx + dy * dy + dz * dz <= rad * rad:
                            m = "rock" if (dx + dy + dz) % 2 == 0 else "rock_dark"
                            self.set(rx + dx, ry + dy, rz + dz, m, overwrite=False)

    # ------------------------------------------------------------------ build
    def build(self, ground=True):
        tops, H = self.build_trunk()
        tips = self.build_limbs(tops, H)
        self.build_canopy(tips)
        self.keep_largest_component()
        if ground:
            self.build_ground()
        return self.vox, PALETTE


def _rotate(v, axis, ang):
    v = np.asarray(v, float)
    axis = np.asarray(axis, float) / np.linalg.norm(axis)
    c, s = math.cos(ang), math.sin(ang)
    return v * c + np.cross(axis, v) * s + axis * np.dot(axis, v) * (1 - c)


if __name__ == "__main__":
    import time
    from render import render_multi

    t0 = time.time()
    tree = OliveTree(seed=7)
    vox, pal = tree.build()
    print(f"voxels: {len(vox)}  ({time.time()-t0:.1f}s)")
    t0 = time.time()
    render_multi(vox, pal, "preview.png",
                 angles=[(25, 18), (115, 18), (205, 18), (320, 22)],
                 scale=8, ss=2, bg=(232, 236, 236))
    print(f"render: {time.time()-t0:.1f}s")
