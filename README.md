# Petualangan Huruf

Game edukasi pengenalan huruf untuk balita usia 2–3 tahun. Aplikasi Android native (Kotlin, Jetpack Compose, Material 3), **sepenuhnya offline**: tanpa iklan, internet, kamera, login, maupun analitik. Mikrofon hanya dipakai di satu game (Balon Huruf) dan baru diminta saat game itu dibuka.

## Preview

![Layar utama, belajar, menu bermain, Cari Huruf](docs/preview/preview-1.png)
![Pasangan, kata & gambar, buku kata, dashboard orang tua](docs/preview/preview-2.png)
![Mode landscape](docs/preview/landscape-game.png)

## Fitur

- 3 mode huruf: HURUF BESAR, huruf kecil, dan gabungan (Aa).
- 8 permainan: Cari Huruf, Cocokkan Huruf, Gambar & Huruf, Pasangan Huruf, Dengar & Pilih, Kata & Gambar, Suku Kata, dan **Balon Huruf**.
- **Balon Huruf:** balon berisi huruf naik pelan dari bawah ke atas, beberapa sekaligus. Anak menyebut huruf (atau kata contohnya, mis. "ayam" untuk A) dan balonnya meletus. Tiga cara input: mendengar terus, tahan tombol mikrofon untuk bicara, atau sentuh balon (hanya balon yang benar yang pecah). Pengenalan suara memakai layanan bawaan HP (di Android 13+ dengan paket bahasa Indonesia terpasang, sepenuhnya di perangkat). Rekaman tidak disimpan.
- Kurikulum 4 tahap untuk 30 hari, dengan soal yang lebih sering mengangkat huruf yang masih lemah.
- Penguasaan huruf dihitung dari jawaban pertama di beberapa sesi berbeda, bukan satu kali benar.
- Dashboard orang tua di balik gerbang perkalian: progres, pengaturan, jadwal dan saran. Ada pembatas waktu bermain dan waktu istirahat.
- Suara pemandu berbahasa Indonesia dari rekaman neural yang sudah dibundel (edge-tts `id-ID-GadisNeural`), dengan Android TTS sebagai cadangan.
- Musik latar dan efek suara dibuat sendiri; maskot burung hantu Kiko.
- Tata letak portrait dan landscape. Layout tablet belum diuji.

## Keterbatasan yang diketahui

- **Balon Huruf: nama huruf sulit dikenali.** Pengenal suara bawaan HP dibuat untuk kalimat, bukan satu huruf yang sangat singkat; kata (mis. "ayam") jauh lebih mudah ditangkap. Respons juga masih ada jeda sekitar 0,3-0,4 detik tiap siklus mendengar.
- Bergantung pada layanan suara Google di HP. Butuh paket bahasa Indonesia untuk pengenalan offline (Pengaturan HP > Google > Suara > Pengenalan suara offline). Tanpa itu game beralih ke sentuhan.
- Sudah dicoba dan gagal: mengirim klip suara sendiri ke pengenal (ditolak layanan di HP uji), Vosk dengan model Inggris (sekitar 69% di uji laboratorium dengan suara TTS), Whisper tiny/base (35-44%), Dolphin (10%), model Kaldi anak Indonesia dari bookbot-kids (19%, kamus kurang nama huruf). Belum ada rekaman suara anak untuk menguji pengenal khusus.
- Layout tablet belum diuji.

## Build

Syarat: JDK 17, Android SDK (compileSdk 36), min SDK 26.

```bash
./gradlew assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest      # tes logika
./gradlew connectedDebugAndroidTest   # tes UI di perangkat/emulator
```

APK release memerlukan `keystore.properties` di root proyek (tidak ikut repo):

```
storeFile=../release.keystore
storePassword=...
keyAlias=...
keyPassword=...
```

Tanpa file itu, `assembleRelease` menghasilkan APK yang belum ditandatangani.

## Membuat ulang aset (opsional)

Skrip Python ada di `tools/`:

- `gen_voice.py`: membuat klip suara dari `phrases.txt` (butuh `edge-tts`; hanya mengirim kalimat tetap aplikasi ke layanan TTS). Daftar kalimat dibuat oleh tes `VoiceCatalogTest`.
- `gen_music.py`: menyintesis `assets/music/loop.wav` (butuh `numpy`, `scipy`).
- `get_emoji.py`: mengunduh gambar emoji (butuh `pillow`).

## Struktur

- `data/`: kurikulum, progres, penyimpanan DataStore, analisis untuk orang tua.
- `game/`: pembuat soal, state sesi permainan, daftar kalimat ucapan.
- `audio/`: pemutar suara, mesin musik dan efek.
- `ui/`: layar Compose dan komponen.

## Lisensi dan atribusi

Gambar emoji: [Noto Emoji](https://github.com/googlefonts/noto-emoji) (Apache-2.0). Font: Andika (SIL OFL). Musik dan efek suara dibuat sendiri.
