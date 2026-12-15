<p align="center">
  <img src="assets/logo.png" alt="V-downscale logo" width="180">
</p>

<h1 align="center">V-downscale</h1>

<p align="center">
  Shrink videos locally: lower the resolution, or hit a target file size.<br>
  Your files never leave your machine.
</p>

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/github/license/m00n-armando/v-downscale?style=flat-square" alt="License: GPLv3"></a>
  <img src="https://img.shields.io/badge/Python-3.10%2B-3776AB?style=flat-square&logo=python&logoColor=white" alt="Python 3.10+">
  <img src="https://img.shields.io/badge/Platform-Windows%20%7C%20macOS%20%7C%20Linux-lightgrey?style=flat-square" alt="Platform">
  <img src="https://img.shields.io/badge/Runs-100%25%20local-brightgreen?style=flat-square" alt="Runs 100% local">
  <img src="https://img.shields.io/badge/Powered%20by-ffmpeg-orange?style=flat-square" alt="Powered by ffmpeg">
</p>

V-downscale is a tiny local web app that makes videos smaller. Drop a video in, pick how much smaller it should get, and download the result. Everything runs on your own computer through a local server on `127.0.0.1:8765`: no uploads, no accounts, no waiting on someone else's server.

## Features

- **Lower resolution**: presets 1080p, 720p, 480p, 360p, or any custom height, with a CRF quality slider (16 to 34).
- **Hit a target size**: presets 8, 19.9, 25, 50, 100 MB, or any custom size. The app picks a bitrate and resolution automatically and re-encodes until the output fits under your cap.
- **Local only**: files are processed by ffmpeg on your machine and are never uploaded anywhere.
- **System theme**: light or dark, following your OS setting automatically.
- **Self closing**: when you close the app window (or the last browser page), the app exits by itself.
- **Speed and fps control**: ultrafast to medium encode presets, keep the original fps or cap at 24, 30, or 60.
- Output is always MP4 (H.264 + AAC, faststart) for maximum compatibility.

## Quick start

### Windows (easiest)

1. Download `Downscale.exe` from the [Releases](https://github.com/m00n-armando/v-downscale/releases) page.
2. Install ffmpeg and make sure `ffmpeg` and `ffprobe` are on your PATH (for example `winget install Gyan.FFmpeg`), or place `ffmpeg.exe` and `ffprobe.exe` next to the exe.
3. Double click the exe. The app opens in its own window (it uses the Microsoft Edge WebView2 runtime that ships with Windows 11; if that is missing it falls back to your default browser). Close the window to stop the app. Add `--browser` to force the browser instead.

### From source (any OS)

```bash
git clone https://github.com/m00n-armando/v-downscale.git
cd v-downscale
python app.py
```

On Windows you can also double click `start.bat`. Then open http://127.0.0.1:8765.

## Requirements

- Python 3.10 or newer (only when running from source; the exe bundles Python).
- ffmpeg and ffprobe on your PATH (or beside the exe on Windows).
- No pip installs: the server uses only the Python standard library.

## How to use

1. Drag a video onto the page, or click **Choose video**. Supported inputs: mp4, mov, mkv, webm, avi, m4v.
2. Pick a mode:
   - **Lower resolution** when picture size is what matters. Heights at or above your source resolution are disabled automatically.
   - **Hit a target size** when file size is what matters, for example staying under a 19.9 MB or 8 MB limit.
3. Optional: adjust encode speed, fps, and playback speed (0.25x to 4x; slowing down uses frame interpolation).
4. Click **Start downscale**, watch the progress bar, then click **Download result**.

## Terminal UI (TUI)

No browser needed. Run `python tui.py` (or double-click `tui.bat` on Windows). Arrow keys move between fields, left and right change values, Enter edits a path or number, and Esc cancels an encode or quits. Press `l` to switch between Indonesian and English. It uses the same ffmpeg settings as the web and desktop apps: pick a video file, choose Lower resolution or Hit a target size, then pick Start. The result is saved beside your source video.

Headless command line works too:

```bash
python tui.py video.mp4 --height 720
python tui.py video.mp4 --target-mb 19.9 --preset medium
```

## How it works

`ffprobe` reads duration, resolution, fps, and whether audio exists. Resolution mode runs one ffmpeg pass: scale to your chosen height (even numbers, aspect ratio preserved), H.264 with CRF, AAC audio.

Size mode computes a bitrate budget from your target size and the duration, picks a resolution from a ladder (2160 down to 144), encodes, then checks the output size. If it is over the cap, it lowers the bitrate (and the resolution when needed) and tries again, up to 3 attempts. If it lands far under the target, it raises the bitrate so you get the most quality your cap allows. Playback speed works the same everywhere: speeding up drops frames, slowing down fills gaps with motion-compensated interpolation (`minterpolate`), and audio follows with a tempo filter. Android uses the hardware encoder, so it holds or drops frames instead of true interpolation.

## Privacy

Everything runs on your machine. Uploaded videos land in a temporary `jobs` folder next to the app, download links serve the finished file, and jobs are wiped when the app restarts or when you delete them.

## Donate

V-downscale is free and open source (GPLv3). If it helps you shrink videos without uploading them anywhere, you can support its development:

<p align="center"><img src="assets/saweria-QR.png" alt="Saweria QR code for Arshitama Studio" width="220"> <img src="assets/dana-qr.png" alt="DANA QR code for Arshitama Studio" width="220"></p>

- [Saweria (IDR)](https://saweria.co/ArshitamaStudio): scan the Saweria QR code above, or open the link. You can also scan the DANA QR code.
- **Feedback:** [arshitama.studio@gmail.com](mailto:arshitama.studio@gmail.com) or WhatsApp: [wa.me/6288231650450](https://wa.me/6288231650450)
- [PayPal (USD)](https://paypal.me/arshitama)
- [Ko-fi](https://ko-fi.com/G2G11Q9BK2)
- [DANA](https://m.dana.id/n/link/minta?full_url=https://qr.dana.id/v1/281012012020081361332203): scan the DANA QR above, or open the link

Thank you.

## License

GPLv3. See [LICENSE](LICENSE).

Copyright (C) 2026 Arshitama Digital Studio.

---

## Bahasa Indonesia

V-downscale adalah aplikasi web lokal kecil untuk memperkecil ukuran video. Semua proses berjalan di komputermu sendiri lewat ffmpeg, tanpa upload ke server mana pun.

### Fitur

- **Lower resolution**: preset 1080p, 720p, 480p, 360p, atau tinggi custom, dengan slider kualitas CRF (16 sampai 34).
- **Hit a target size**: preset 8, 19.9, 25, 50, 100 MB, atau ukuran custom. Aplikasi memilih bitrate dan resolusi otomatis, lalu encode ulang sampai hasil muat di bawah batas yang kamu tentukan. Aman buat kebutuhan seperti limit 19.9 MB.
- **100% lokal**: video tidak pernah meninggalkan mesinmu.
- **Tema mengikuti sistem**: terang atau gelap mengikuti pengaturan OS.
- **Tutup sendiri**: tutup window aplikasi (atau halaman browser terakhir), aplikasi ikut berhenti.
- Hasil selalu MP4 (H.264 + AAC, faststart).
- Kecepatan putar 0.25x sampai 4x di semua versi: slow motion memakai interpolasi frame, kecuali Android yang memakai tahan atau drop frame dari encoder hardware.

### Cara jalan

**Windows (paling gampang):** unduh `Downscale.exe` dari halaman Releases, pastikan ffmpeg terinstall dan ada di PATH (misalnya `winget install Gyan.FFmpeg`) atau taruh `ffmpeg.exe` dan `ffprobe.exe` di samping exe, lalu dobel klik exe-nya. Aplikasi terbuka di window sendiri (memakai Microsoft Edge WebView2 runtime bawaan Windows 11; kalau tidak ada, otomatis terbuka di browser). Tutup window untuk berhenti.

**Dari source:** butuh Python 3.10+ dan ffmpeg, tanpa install pip apa pun.

```bash
git clone https://github.com/m00n-armando/v-downscale.git
cd v-downscale
python app.py
```

Lalu buka http://127.0.0.1:8765 (di Windows bisa juga dobel klik `start.bat`).

### TUI terminal

Tanpa browser. Jalankan `python tui.py` (atau dobel klik `tui.bat` di Windows). Tombol panah memilih field, panah kiri dan kanan mengganti nilai, Enter mengedit path atau angka, dan Esc membatalkan encode atau keluar. Tekan `l` untuk berganti antara Bahasa Indonesia dan English. Pengaturannya sama dengan aplikasi web dan desktop: pilih file video, tentukan Turunkan resolusi atau Capai ukuran target, lalu pilih Mulai. Hasilnya disimpan di samping file sumbermu.

Mode command line tanpa layar sentuh juga bisa:

```bash
python tui.py video.mp4 --height 720
python tui.py video.mp4 --target-mb 19.9 --preset medium
```

### Donasi

V-downscale gratis dan open source (GPLv3). Kalau aplikasi ini membantu memperkecil video tanpa upload ke mana-mana, kamu bisa mendukung pengembangannya:

<p align="center"><img src="assets/saweria-QR.png" alt="Kode QR Saweria Arshitama Studio" width="220"> <img src="assets/dana-qr.png" alt="Kode QR DANA Arshitama Studio" width="220"></p>

- [Saweria (IDR)](https://saweria.co/ArshitamaStudio): pindai kode QR Saweria di atas, atau buka linknya. Kamu juga bisa memindai kode QR DANA.
- [PayPal (USD)](https://paypal.me/arshitama)
- [Ko-fi](https://ko-fi.com/G2G11Q9BK2)
- [DANA](https://m.dana.id/n/link/minta?full_url=https://qr.dana.id/v1/281012012020081361332203): pindai QR DANA di atas, atau buka linknya
- **Saran dan masukan:** [arshitama.studio@gmail.com](mailto:arshitama.studio@gmail.com) atau WhatsApp: [wa.me/6288231650450](https://wa.me/6288231650450)

Terima kasih.

### Lisensi

GPLv3, lihat [LICENSE](LICENSE). Copyright (C) 2026 Arshitama Digital Studio.
