"""Writes app/src/main/java/app/folio/ui/Art.kt: tables of the drawables cut from the Codex sheets.

    python tools/art_kt.py
"""
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi"
OUT = ROOT / "app" / "src" / "main" / "java" / "app" / "folio" / "ui" / "Art.kt"
names = {p.stem for p in RES.glob("*.webp")}


def seq(prefix, n):
    return ", ".join(f"R.drawable.{prefix}{i}" for i in range(n) if f"{prefix}{i}" in names)


KINDS = ["elder", "wander", "ledger", "dream", "pocket", "cook"]
lines = [
    "package app.folio.ui",
    "",
    "import app.folio.R",
    "",
    "/** Drawables cut from the Codex sheets (written by tools/art_kt.py – do not edit by hand). */",
    "object Art {",
    "    /** Six frames per book kind: calm, delighted, eating, asleep, remembering, sulking. */",
    "    val book = mapOf(",
    *[f'        "{k}" to intArrayOf({seq(f"book_{k}_", 6)}),' for k in KINDS],
    "    )",
    "    val paper = mapOf(",
    *[f'        "{k}" to R.drawable.paper_{k},' for k in KINDS],
    "    )",
    f"    val vignette = intArrayOf({seq('v_', 24)})",
    f"    val tool = intArrayOf({seq('t_', 16)})",
    f"    val ui = intArrayOf({seq('u_', 12)})",
    "    /** Book card icons: open, postcard, fields, dress, feed, name, kind, nature, likes, bound, now, holds. */",
    f"    val card = intArrayOf({seq('c_', 12)})",
    f"    val sticker = intArrayOf({seq('s_', 72)})",
    f"    val deco = intArrayOf({seq('d_', 16)})",
    f"    val head = intArrayOf({seq('h_', 6)})",
    f"    val initial = intArrayOf({seq('i_', 6)})",
    f"    val endpaper = intArrayOf({seq('e_', 6)})",
    f"    val frontis = intArrayOf({seq('f_', 6)})",
    f"    val photo = intArrayOf({seq('p_', 6)})",
    "    val marker = R.drawable.mk_2",
    "    val shelf = R.drawable.bg_shelf",
    "    val desk = R.drawable.bg_desk",
    "    val night = R.drawable.bg_night",
    "    val dock = R.drawable.dock",
    "}",
    "",
]
OUT.write_text("\n".join(lines), encoding="utf-8")
print("wrote", OUT)
