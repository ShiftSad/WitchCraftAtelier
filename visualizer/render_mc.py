"""Preview do dump CSV do gerador Java (TreeGenerator) com cores que
aproximam os blocos de Minecraft 1.21.4 escolhidos para a Silverwood
(Pale Oak). Serve para iterar a FORMA da arvore antes de mexer no servidor.

Uso: python render_mc.py [dump.csv]
"""
from __future__ import annotations

import sys

from render import render_multi, render_voxels

# cores aproximadas dos blocos (Pale Oak = silverwood nativa do MC)
PALE_OAK_WOOD = (143, 139, 130)      # casca palida cinza
STRIPPED_PALE = (190, 185, 173)      # cordoes claros (highlight)
PALE_OAK_LEAF_HI = (188, 192, 172)   # folhas prata-sage (topo, ao sol)
PALE_OAK_LEAF_MID = (140, 158, 130)  # folhas medias
AZALEA_LEAF_LOW = (86, 116, 70)      # folhas em sombra (base do tufo)

PALE_OAK_LOG_DARK = (118, 114, 106)  # casca mais escura (sulcos)

PALETTE = {
    # madeira por tom: 0 sulco escuro, 1 medio, 2 cordao claro
    "wood0": PALE_OAK_LOG_DARK,
    "wood1": PALE_OAK_WOOD,
    "wood2": STRIPPED_PALE,
    # folhas por tom: 0 sombra .. 3 prata
    "leaf0": AZALEA_LEAF_LOW,
    "leaf1": PALE_OAK_LEAF_MID,
    "leaf2": PALE_OAK_LEAF_HI,
    "leaf3": (206, 210, 190),
}


def load(path):
    rows = []
    with open(path) as f:
        for line in f:
            x, y, z, part, tone = line.strip().split(",")
            rows.append((int(x), int(y), int(z), part, int(tone)))
    return rows


def main():
    path = sys.argv[1] if len(sys.argv) > 1 else "dump.csv"
    rows = load(path)

    vox = {}
    for x, y, z, part, tone in rows:
        mat = f"leaf{tone}" if part == "LEAF" else f"wood{min(tone, 2)}"
        vox[(x, y, z)] = mat

    render_multi(vox, PALETTE, "mc_preview.png",
                 angles=[(25, 16), (115, 16), (205, 16), (320, 20)],
                 scale=8, ss=2, bg=(232, 236, 236))
    render_voxels(vox, PALETTE, "mc_hero.png",
                  az=35, el=14, scale=16, ss=2, bg=(232, 236, 236))
    print(f"blocos: {len(vox)}")


if __name__ == "__main__":
    main()
