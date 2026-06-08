"""Ruido de valor 3D suave + fbm, usando numpy. Deterministico por seed.

Suporta amostragem escalar (fbm) e vetorizada em arrays numpy (fbm_arr),
esta ultima usada para preencher a copa rapidamente.
"""
from __future__ import annotations

import numpy as np


class ValueNoise3D:
    def __init__(self, seed=0, res=24):
        self.rng = np.random.default_rng(seed)
        self.res = res
        self.grid = self.rng.random((res, res, res))

    # ------------------------------------------------------------ escalar
    def _sample(self, x, y, z):
        r = self.res
        xi, yi, zi = int(np.floor(x)) % r, int(np.floor(y)) % r, int(np.floor(z)) % r
        xf, yf, zf = x - np.floor(x), y - np.floor(y), z - np.floor(z)
        u = xf * xf * (3 - 2 * xf)
        v = yf * yf * (3 - 2 * yf)
        w = zf * zf * (3 - 2 * zf)
        g = self.grid
        x1, y1, z1 = (xi + 1) % r, (yi + 1) % r, (zi + 1) % r
        c000 = g[xi, yi, zi]; c100 = g[x1, yi, zi]
        c010 = g[xi, y1, zi]; c110 = g[x1, y1, zi]
        c001 = g[xi, yi, z1]; c101 = g[x1, yi, z1]
        c011 = g[xi, y1, z1]; c111 = g[x1, y1, z1]
        x00 = c000 * (1 - u) + c100 * u
        x10 = c010 * (1 - u) + c110 * u
        x01 = c001 * (1 - u) + c101 * u
        x11 = c011 * (1 - u) + c111 * u
        y0 = x00 * (1 - v) + x10 * v
        y1v = x01 * (1 - v) + x11 * v
        return y0 * (1 - w) + y1v * w

    def fbm(self, x, y, z, octaves=4, freq=1.0, lac=2.0, gain=0.5):
        amp, total, norm, f = 1.0, 0.0, 0.0, freq
        for _ in range(octaves):
            total += amp * self._sample(x * f, y * f, z * f)
            norm += amp
            amp *= gain
            f *= lac
        return total / norm

    # ---------------------------------------------------------- vetorizado
    def _sample_arr(self, x, y, z):
        r = self.res
        xi = np.floor(x).astype(int) % r
        yi = np.floor(y).astype(int) % r
        zi = np.floor(z).astype(int) % r
        xf = x - np.floor(x); yf = y - np.floor(y); zf = z - np.floor(z)
        u = xf * xf * (3 - 2 * xf)
        v = yf * yf * (3 - 2 * yf)
        w = zf * zf * (3 - 2 * zf)
        g = self.grid
        x1, y1, z1 = (xi + 1) % r, (yi + 1) % r, (zi + 1) % r
        c000 = g[xi, yi, zi]; c100 = g[x1, yi, zi]
        c010 = g[xi, y1, zi]; c110 = g[x1, y1, zi]
        c001 = g[xi, yi, z1]; c101 = g[x1, yi, z1]
        c011 = g[xi, y1, z1]; c111 = g[x1, y1, z1]
        x00 = c000 * (1 - u) + c100 * u
        x10 = c010 * (1 - u) + c110 * u
        x01 = c001 * (1 - u) + c101 * u
        x11 = c011 * (1 - u) + c111 * u
        y0 = x00 * (1 - v) + x10 * v
        y1v = x01 * (1 - v) + x11 * v
        return y0 * (1 - w) + y1v * w

    def fbm_arr(self, x, y, z, octaves=4, freq=1.0, lac=2.0, gain=0.5):
        amp, f = 1.0, freq
        total = np.zeros_like(x, dtype=float)
        norm = 0.0
        for _ in range(octaves):
            total += amp * self._sample_arr(x * f, y * f, z * f)
            norm += amp
            amp *= gain
            f *= lac
        return total / norm
