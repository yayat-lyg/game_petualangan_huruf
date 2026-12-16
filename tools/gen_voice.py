"""Membuat rekaman suara AI (neural, bahasa Indonesia) untuk semua kalimat aplikasi.

Dijalankan SEKALI saat pengembangan (butuh internet); hasilnya dibundel di app/src/main/assets/voice
sehingga aplikasi tetap 100% offline. Kalimat hanya teks tetap aplikasi, tanpa data pengguna.

    pip install edge-tts
    ./gradlew.bat testDebugUnitTest --tests "*VoiceCatalogTest.writeCatalog"   # membuat tools/phrases.txt
    python tools/gen_voice.py
"""
import asyncio, hashlib, os, sys
import edge_tts

VOICE = "id-ID-GadisNeural"   # perempuan, ramah
RATE = "-12%"                  # sedikit lebih pelan agar jelas untuk balita
PITCH = "+3Hz"
HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "app", "src", "main", "assets", "voice")


def key(text: str) -> str:  # harus sama dengan PhraseKey.kt
    return hashlib.md5(text.strip().encode("utf-8")).hexdigest()[:16]


async def one(sem, text, path, errors):
    async with sem:
        for attempt in range(4):
            try:
                await edge_tts.Communicate(text, VOICE, rate=RATE, pitch=PITCH).save(path)
                if os.path.getsize(path) > 500:
                    return
            except Exception as e:  # noqa: BLE001
                err = e
            await asyncio.sleep(1.5 * (attempt + 1))
        errors.append((text, repr(err)))


async def main():
    os.makedirs(OUT, exist_ok=True)
    with open(os.path.join(HERE, "phrases.txt"), encoding="utf-8") as f:
        phrases = [l.rstrip("\n") for l in f if l.strip()]
    todo = [(p, os.path.join(OUT, key(p) + ".mp3")) for p in phrases]
    todo = [(p, f) for p, f in todo if not (os.path.exists(f) and os.path.getsize(f) > 500)]
    print(f"{len(phrases)} kalimat, {len(todo)} perlu dibuat")
    sem = asyncio.Semaphore(6)
    errors = []
    await asyncio.gather(*(one(sem, p, f, errors) for p, f in todo))
    for t, e in errors:
        print("GAGAL:", t, e)
    print("selesai, gagal:", len(errors))
    sys.exit(1 if errors else 0)


asyncio.run(main())
