"""Mengunduh gambar emoji Noto (Apache-2.0) yang dipakai aplikasi ke res/drawable-nodpi.

Sumber: Noto Color Emoji (Google). Dijalankan sekali saat pengembangan; hasilnya dibundel di aplikasi
sehingga gambar sama di semua merek HP dan tetap offline.

    pip install pillow
    python tools/get_emoji.py
"""
import io, os, re, sys, urllib.request
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, "..")
OUT = os.path.join(ROOT, "app", "src", "main", "res", "drawable-nodpi")
CUR = os.path.join(ROOT, "app", "src", "main", "java", "com", "petualanganhuruf", "data", "Curriculum.kt")
UI = "⬅️ 🔊 🏠 📖 🎮 📚 ⭐ 🔒 🌙 💞 🔍 🧩 🖼️ 👂 🎵 🔁 ✔️ 🎈 🎤".split()


def res_name(e):  # harus sama dengan EmojiRes.kt
    return "emoji_" + "_".join(format(ord(c), "x") for c in e if ord(c) != 0xFE0F)


def fetch(cp_parts):
    for suffix in ("", "_fe0f"):
        url = f"https://fonts.gstatic.com/s/e/notoemoji/latest/{'_'.join(cp_parts)}{suffix}/512.png"
        try:
            return urllib.request.urlopen(url, timeout=30).read()
        except Exception:
            pass
    return None


def main():
    src = open(CUR, encoding="utf-8").read()
    pics = set(re.findall(r'Picture\("([^"#]+)"', src))
    os.makedirs(OUT, exist_ok=True)
    fail = []
    for e in sorted(pics | set(UI)):
        n = res_name(e)
        dest = os.path.join(OUT, n + ".png")
        if os.path.exists(dest):
            continue
        parts = [format(ord(c), "x") for c in e if ord(c) != 0xFE0F]
        data = fetch(parts)
        if not data:
            fail.append(n)
            continue
        im = Image.open(io.BytesIO(data)).convert("RGBA").resize((256, 256), Image.LANCZOS)
        im.save(dest, optimize=True)
    print("selesai; gagal:", fail)
    sys.exit(1 if fail else 0)


main()
