#!/usr/bin/env python3
"""Génère les icônes Android de NovaStream à partir de design/icon-master.png.

Usage (depuis la racine du dépôt) :  python3 tools/generate_icons.py
Dépendances : Pillow et numpy.

Le fichier maître est un carré aux coins arrondis sur fond noir. Le script :
  1. rend les coins transparents (le noir extérieur, relié aux 4 coins) ;
  2. écrit les icônes classiques  res/mipmap-*/ic_launcher.png   (Android 7.1 et moins) ;
  3. écrit le calque d'icône adaptative res/mipmap-*/ic_launcher_foreground.png (Android 8+),
     avec le logo réduit à 64/108 : le N, l'orbite et la flèche restent dans la zone de sécurité
     (cercle de 66 dp) quel que soit le masque du lanceur (rond, arrondi, « squircle ») ;
  4. écrit l'icône 512 x 512 demandée par Google Play : app/src/main/ic_launcher-playstore.png.
"""
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
MASTER = ROOT / "design" / "icon-master.png"
RES = ROOT / "app" / "src" / "main" / "res"
PLAY_STORE = ROOT / "app" / "src" / "main" / "ic_launcher-playstore.png"

DENSITIES = {"mdpi": 1.0, "hdpi": 1.5, "xhdpi": 2.0, "xxhdpi": 3.0, "xxxhdpi": 4.0}
LEGACY_DP = 48  # icône classique
ADAPTIVE_DP = 108  # calque d'une icône adaptative
LOGO_DP = 64  # largeur du logo dans le calque adaptatif (108 dp) : le point le plus éloigné du dessin,
# le bout de l'orbite, est à 105 % du demi-côté du maître, soit ~33 dp du centre, dans la zone de sécurité de 66 dp
OUTSIDE_THRESHOLD = 30  # somme des écarts à (0, 0, 0) pour compter un pixel comme « noir extérieur »
MARKER = (255, 0, 255)
PLAY_CORNER_COLOR = (2, 24, 175)  # bleu du liseré extérieur du maître : remplace le noir des coins pour l'icône du Play Store


def load_master_rgba() -> Image.Image:
    """Maître avec coins transparents et bord légèrement adouci."""
    rgb = Image.open(MASTER).convert("RGB")
    width, height = rgb.size
    work = rgb.copy()
    for corner in ((0, 0), (width - 1, 0), (0, height - 1), (width - 1, height - 1)):
        ImageDraw.floodfill(work, corner, MARKER, thresh=OUTSIDE_THRESHOLD)
    outside = np.all(np.asarray(work) == MARKER, axis=2)

    outside_img = Image.fromarray((outside * 255).astype(np.uint8))
    # Recule le bord de 2 px (supprime la frange sombre de l'anti-crénelage), puis l'adoucit.
    outside_img = outside_img.filter(ImageFilter.MaxFilter(5)).filter(ImageFilter.GaussianBlur(1.0))
    alpha = 255 - np.asarray(outside_img)

    rgba = np.dstack([np.asarray(rgb), alpha]).astype(np.uint8)
    return Image.fromarray(rgba, "RGBA")


def fill_corners(master: Image.Image) -> Image.Image:
    """Carré plein sans transparence (exigé par Google Play, qui applique lui-même son masque arrondi)."""
    rgba = np.asarray(master).astype(np.float32)
    alpha = rgba[:, :, 3:4] / 255.0
    corner = np.array(PLAY_CORNER_COLOR, dtype=np.float32)
    rgb = rgba[:, :, :3] * alpha + corner * (1.0 - alpha)
    return Image.fromarray(rgb.round().astype(np.uint8), "RGB")


def resized(image: Image.Image, size: int) -> Image.Image:
    return image.resize((size, size), Image.LANCZOS)


def write_png(image: Image.Image, path: Path) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path, optimize=True)
    print(f"  {path.relative_to(ROOT)}  ({image.size[0]}x{image.size[1]})")


def main() -> None:
    if not MASTER.exists():
        raise SystemExit(f"Fichier maître introuvable : {MASTER}")
    master = load_master_rgba()

    for name, scale in DENSITIES.items():
        folder = RES / f"mipmap-{name}"
        write_png(resized(master, round(LEGACY_DP * scale)), folder / "ic_launcher.png")

        canvas_px = round(ADAPTIVE_DP * scale)
        logo_px = round(LOGO_DP * scale)
        canvas = Image.new("RGBA", (canvas_px, canvas_px), (0, 0, 0, 0))
        offset = (canvas_px - logo_px) // 2
        canvas.paste(resized(master, logo_px), (offset, offset))
        write_png(canvas, folder / "ic_launcher_foreground.png")

    PLAY_STORE.parent.mkdir(parents=True, exist_ok=True)
    write_png(resized(fill_corners(master), 512), PLAY_STORE)


if __name__ == "__main__":
    main()
