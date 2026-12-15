#!/usr/bin/env python3
"""V-downscale terminal UI.

Shrink a video by resolution or by target file size, straight from the
terminal. Stdlib only: run `python tui.py` for the interactive screen, or
pass a video path plus --height / --target-mb for headless encoding.

Copyright (C) 2026 Arshitama Digital Studio. Licensed under GPL-3.0.
See LICENSE in this folder.
"""
import argparse
import json
import os
import urllib.request
import shutil
import subprocess
import sys
import threading
import time
from pathlib import Path

APP_VERSION = "1.1.1"
ALLOWED_EXT = {".mp4", ".mov", ".mkv", ".webm", ".avi", ".m4v"}
PRESET_NAMES = ["ultrafast", "superfast", "veryfast", "fast", "medium"]
HEIGHT_PRESETS = [1080, 720, 480, 360]
SIZE_PRESETS = [8.0, 19.9, 25.0, 50.0, 100.0]
LADDER = [2160, 1440, 1080, 720, 480, 360, 270, 180, 144]
SPEED_VALUES = (0.25, 0.5, 0.75, 1.0, 1.25, 1.5, 2.0, 4.0)


def out_fps_for(fps_opt, speed, src_fps):
    base = fps_opt or (int(round(src_fps)) if src_fps else 30) or 30
    if speed < 1:
        src = int(round(src_fps)) if src_fps else base
        return max(base, min(240, int(round(src / speed))))
    return base


def build_vf(height, fps_opt, speed, src_fps):
    scale = f"scale=-2:{height}"
    if speed == 1:
        pre = f"fps={fps_opt}," if fps_opt else ""
        return f"{pre}{scale},format=yuv420p"
    if speed < 1:
        interp = out_fps_for(fps_opt, speed, src_fps)
        return (f"{scale},setpts=PTS/{speed},"
                f"minterpolate=fps={interp}:mi_mode=mci:mc_mode=aobmc:me_mode=bidir:vsbmc=1,format=yuv420p")
    return f"{scale},setpts=PTS/{speed},fps={out_fps_for(fps_opt, speed, src_fps)},format=yuv420p"


def atempo_chain(speed):
    parts = []
    rem = float(speed)
    while rem > 2.0:
        parts.append(2.0)
        rem /= 2.0
    while rem < 0.5:
        parts.append(0.5)
        rem /= 0.5
    parts.append(round(rem, 4))
    return ",".join(f"atempo={p:g}" for p in parts)
WIN = sys.platform == "win32"
HERE = Path(sys.executable).parent if getattr(sys, "frozen", False) else Path(__file__).resolve().parent

if WIN:
    import msvcrt

_tools = {}

def tool(name):
    if name in _tools:
        return _tools[name]
    candidates = [name + ".exe", name] if WIN else [name]
    for cand in candidates:
        found = HERE / cand
        if found.exists():
            _tools[name] = str(found)
            return _tools[name]
    which = shutil.which(name)
    if not which:
        raise SystemExit(name + " not found. Install ffmpeg and put it on PATH, or place it beside tui.py.")
    _tools[name] = which
    return which

STR = {
    "id": {
        "subtitle": "Kecilkan video, tanpa upload ke mana-mana.",
        "updateLine": "Versi baru {v} sudah tersedia. Unduh di https://github.com/m00n-armando/v-downscale/releases/latest",
        "file": "File video",
        "fileEmpty": "Ketik atau tempel path video, lalu Enter",
        "mode": "Mode",
        "modeRes": "Turunkan resolusi",
        "modeSize": "Capai ukuran target",
        "height": "Tinggi target",
        "custom": "Khusus",
        "customH": "Tinggi khusus (px)",
        "quality": "Kualitas",
        "crfLow": "Detail tinggi, file lebih besar.",
        "crfMid": "Seimbang antara detail dan ukuran.",
        "crfHigh": "File lebih kecil, detail turun.",
        "target": "Ukuran target",
        "customMB": "Ukuran khusus (MB)",
        "speed": "Kecepatan encode",
        "fps": "Frame rate",
        "fpsSource": "Ikuti sumber",
        "playback": "Kecepatan putar",
        "start": "Mulai downscale",
        "hint": "Panah atas/bawah: pilih. Panah kiri/kanan: ubah. Enter: edit atau mulai. L: bahasa. Esc: keluar.",
        "sourceNone": "Belum ada video dipilih.",
        "alreadyUnder": "File asli ({s} MB) sudah di bawah target {t} MB, tidak perlu dikecilkan.",
        "cancelled": "Encode dibatalkan.",
        "working": "Mengecilkan video...",
        "eta": "Perkiraan sisa waktu {v}",
        "doneTitle": "Selesai.",
        "smaller": "{p}% lebih kecil dari aslinya.",
        "targetDone": "Target maks {t} MB, hasil {s} MB.",
        "backHint": "Enter atau Esc: kembali ke pengaturan.",
        "cancelHint": "Esc: batalkan",
        "errFile": "File tidak ditemukan: {p}",
        "errProbe": "Tidak bisa membaca video itu. Coba file lain.",
        "errHeight": "Tinggi target harus di bawah tinggi sumber ({h}p).",
        "errHeightRange": "Tinggi harus antara 120 dan 4320.",
        "errSizeRange": "Ukuran target harus antara 0.5 dan 8192 MB.",
        "errNumber": "Angka tidak valid.",
        "errNoFile": "Pilih file video dulu.",
        "durationErr": "Durasi video tidak terbaca, mode target size butuh itu. Coba mode resolusi.",
        "overTarget": "Hasil masih {s} MB, di atas target {t} MB. Coba target lebih besar.",
        "editHint": "Ketik nilai, lalu Enter. Esc membatalkan.",
    },
    "en": {
        "subtitle": "Shrink videos, no uploads anywhere.",
        "updateLine": "Version {v} is available. Download at https://github.com/m00n-armando/v-downscale/releases/latest",
        "file": "Video file",
        "fileEmpty": "Type or paste a video path, then Enter",
        "mode": "Mode",
        "modeRes": "Lower resolution",
        "modeSize": "Hit a target size",
        "height": "Target height",
        "custom": "Custom",
        "customH": "Custom height (px)",
        "quality": "Quality",
        "crfLow": "High detail, larger file.",
        "crfMid": "Balanced detail and size.",
        "crfHigh": "Smaller file, less detail.",
        "target": "Target size",
        "customMB": "Custom size (MB)",
        "speed": "Encode speed",
        "fps": "Frame rate",
        "fpsSource": "Source",
        "playback": "Playback speed",
        "start": "Start downscale",
        "hint": "Up/down: select. Left/right: change. Enter: edit or start. L: language. Esc: quit.",
        "sourceNone": "No video selected yet.",
        "alreadyUnder": "The original ({s} MB) is already under the {t} MB target, so it does not need shrinking.",
        "cancelled": "Encoding cancelled.",
        "working": "Shrinking video...",
        "eta": "Estimated remaining ~{v}",
        "doneTitle": "Done.",
        "smaller": "{p}% smaller than the original.",
        "targetDone": "Target max {t} MB, result {s} MB.",
        "backHint": "Enter or Esc: back to settings.",
        "cancelHint": "Esc: cancel",
        "errFile": "File not found: {p}",
        "errProbe": "Could not read that video. Try another file.",
        "errHeight": "Target height must be lower than the source height ({h}p).",
        "errHeightRange": "Height must be between 120 and 4320.",
        "errSizeRange": "Target size must be between 0.5 and 8192 MB.",
        "errNumber": "Invalid number.",
        "errNoFile": "Choose a video file first.",
        "durationErr": "Could not read the video duration, which target-size mode needs. Try resolution mode instead.",
        "overTarget": "The result is still {s} MB, above the {t} MB target. Try a larger target.",
        "editHint": "Type the value, then Enter. Esc cancels.",
    },
}


class Cancelled(Exception):
    pass


def fmt_size(n):
    n = float(n)
    for unit in ("B", "KB", "MB", "GB"):
        if n < 1024 or unit == "GB":
            return f"{n:.1f} {unit}" if unit != "B" else f"{int(n)} B"
        n /= 1024


def fmt_mb(v):
    return "%g" % v


def fmt_dur(sec):
    sec = int(round(sec or 0))
    h, rem = divmod(sec, 3600)
    m, s = divmod(rem, 60)
    if h:
        return f"{h}:{m:02d}:{s:02d}"
    return f"{m}:{s:02d}"


def fmt_eta(sec):
    sec = int(round(sec or 0))
    if sec < 60:
        return f"{sec}s"
    m, s = divmod(sec, 60)
    if m < 60:
        return f"{m}m {s:02d}s"
    h, m = divmod(m, 60)
    return f"{h}h {m:02d}m"


def _parse_fps(raw):
    try:
        raw = (raw or "").strip()
        if "/" in raw:
            num, den = raw.split("/", 1)
            den = float(den)
            return float(num) / den if den else 0.0
        return float(raw)
    except (ValueError, TypeError):
        return 0.0


def probe(video):
    cmd = [tool("ffprobe"), "-v", "error", "-select_streams", "v:0",
           "-show_entries", "stream=width,height,avg_frame_rate,r_frame_rate,codec_name",
           "-show_entries", "format=duration,size",
           "-of", "default=noprint_wrappers=1", str(video)]
    run = subprocess.run(cmd, capture_output=True, text=True)
    if run.returncode != 0:
        raise ValueError("probe failed")
    kv = {}
    for line in run.stdout.splitlines():
        if "=" in line:
            k, v = line.split("=", 1)
            kv[k.strip()] = v.strip()
    width = int(kv.get("width") or 0)
    height = int(kv.get("height") or 0)
    if not width or not height:
        raise ValueError("no video stream")
    fps = _parse_fps(kv.get("avg_frame_rate")) or _parse_fps(kv.get("r_frame_rate"))
    duration = float(kv.get("duration") or 0)
    size = int(kv.get("size") or Path(video).stat().st_size)
    run2 = subprocess.run([tool("ffprobe"), "-v", "error", "-select_streams", "a:0",
                           "-show_entries", "stream=codec_name",
                           "-of", "default=noprint_wrappers=1", str(video)],
                          capture_output=True, text=True)
    has_audio = run2.returncode == 0 and "codec_name=" in run2.stdout
    return {"width": width, "height": height, "fps": fps, "duration": duration,
            "size": size, "has_audio": has_audio, "codec": kv.get("codec_name", "")}


def encode_once(src, out, meta, height, preset, crf=23, video_kbps=None, fps=0, speed=1.0,
                on_progress=None, cancel=None):
    vf = build_vf(height, fps, speed, meta.get("fps") or 0)
    cmd = [tool("ffmpeg"), "-hide_banner", "-y", "-i", str(src),
           "-vf", vf, "-c:v", "libx264", "-preset", preset]
    if video_kbps:
        cmd += ["-b:v", f"{video_kbps}k", "-maxrate", f"{video_kbps}k",
                "-bufsize", f"{video_kbps * 2}k"]
    else:
        cmd += ["-crf", str(crf)]
    if meta.get("has_audio"):
        if speed != 1:
            cmd += ["-af", atempo_chain(speed)]
        cmd += ["-c:a", "aac", "-b:a", "128k"]
    else:
        cmd += ["-an"]
    cmd += ["-movflags", "+faststart", "-progress", "pipe:1", "-nostats",
            "-loglevel", "error", str(out)]
    duration = (meta.get("duration") or 0) / speed
    proc = subprocess.Popen(cmd, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                            text=True, bufsize=1)
    err_tail = []

    def read_err():
        for line in proc.stderr:
            err_tail.append(line.rstrip())
            if len(err_tail) > 30:
                del err_tail[0]

    threading.Thread(target=read_err, daemon=True).start()
    cancelled = False
    for line in proc.stdout:
        if cancel is not None and cancel.is_set():
            cancelled = True
            proc.terminate()
            break
        line = line.strip()
        if line.startswith("out_time_ms="):
            try:
                cur = int(line.split("=", 1)[1]) / 1_000_000
                if duration > 0 and on_progress:
                    on_progress(min(99.0, cur / duration * 100))
            except ValueError:
                pass
        elif line == "progress=end" and on_progress:
            on_progress(100.0)
    try:
        rc = proc.wait(timeout=10)
    except subprocess.TimeoutExpired:
        proc.kill()
        rc = proc.wait()
    if cancelled or (cancel is not None and cancel.is_set()):
        return False, "cancelled"
    if rc != 0 or not Path(out).exists():
        tail = " ".join(err_tail[-3:]).strip()
        return False, tail or "ffmpeg failed"
    return True, ""


def unique_path(candidate):
    if not candidate.exists():
        return candidate
    for i in range(1, 1000):
        alt = candidate.with_name(f"{candidate.stem} ({i}){candidate.suffix}")
        if not alt.exists():
            return alt
    return candidate


def run_encode(src, meta, settings, on_progress, cancel, lang="en"):
    strings = STR[lang]
    src = Path(src)
    if settings["mode"] == "size":
        target_mb = settings["target_mb"]
        out_name = f"{src.stem}-max{fmt_mb(target_mb)}MB.mp4"
    else:
        out_name = f"{src.stem}-{settings['height']}p.mp4"
    dst = unique_path(src.parent / out_name)
    tmp = src.parent / (dst.stem + ".tmp.mp4")
    preset = settings["preset"]
    fps = settings["fps"]
    speed = settings.get("speed", 1.0)
    if settings["mode"] == "res":
        height = settings["height"]
        if height >= meta["height"]:
            raise ValueError(strings["errHeight"].format(h=meta["height"]))
        ok, err = encode_once(src, tmp, meta, height, preset, crf=settings["crf"],
                              fps=fps, speed=speed, on_progress=on_progress, cancel=cancel)
        if cancel is not None and cancel.is_set():
            tmp.unlink(missing_ok=True)
            raise Cancelled()
        if not ok:
            raise ValueError(err)
        tmp.replace(dst)
        return dst
    target_bytes = int(target_mb * 1_000_000)
    duration = meta.get("duration") or 0
    if duration <= 0:
        raise ValueError(strings["durationErr"])
    if meta["size"] <= target_bytes:
        raise ValueError(strings["alreadyUnder"].format(s=f"{meta['size'] / 1_000_000:.1f}", t=fmt_mb(target_mb)))
    fps_src = out_fps_for(fps, speed, meta.get("fps") or 0)
    audio_kbps = 128 if meta.get("has_audio") else 0
    video_kbps = max(30, int(target_bytes * 8 * 0.94 / (duration / speed) / 1000) - audio_kbps)
    src_w, src_h = meta["width"], meta["height"]
    rungs = [h for h in LADDER if h <= src_h] or [src_h]

    def pick_height(kbps):
        for h in rungs:
            w = max(2, round(src_w * h / src_h / 2) * 2)
            bpp = (kbps * 1000) / max(1, w * h * fps_src)
            if bpp >= 0.06:
                return h
        return rungs[-1]

    height = pick_height(video_kbps)
    attempts = 3
    for i in range(attempts):
        def mapped(p, base=i * 100 / attempts, span=100 / attempts):
            on_progress(base + p / 100 * span)
        ok, err = encode_once(src, tmp, meta, height, preset, video_kbps=video_kbps,
                              fps=fps, speed=speed, on_progress=mapped, cancel=cancel)
        if cancel is not None and cancel.is_set():
            tmp.unlink(missing_ok=True)
            raise Cancelled()
        if not ok:
            raise ValueError(err)
        out_size = tmp.stat().st_size
        if out_size <= target_bytes and out_size >= target_bytes * 0.85:
            break
        if i == attempts - 1:
            if out_size <= target_bytes:
                break
            raise ValueError(strings["overTarget"].format(s=f"{out_size / 1_000_000:.1f}", t=fmt_mb(target_mb)))
        ratio = target_bytes / out_size
        if out_size > target_bytes:
            video_kbps = max(30, int(video_kbps * ratio * 0.97))
            if ratio < 0.65 and height in rungs:
                idx = rungs.index(height)
                if idx < len(rungs) - 1:
                    height = rungs[idx + 1]
        else:
            video_kbps = int(video_kbps * min(ratio * 0.98, 1.8))
            height = pick_height(video_kbps)
    tmp.replace(dst)
    return dst


def cli_encode(args):
    src = Path(args.video)
    strings = STR["en"]
    if not src.exists():
        print(strings["errFile"].format(p=src), file=sys.stderr)
        return 1
    if src.suffix.lower() not in ALLOWED_EXT:
        print("Unsupported file type. Supported: " + ", ".join(sorted(ALLOWED_EXT)), file=sys.stderr)
        return 1
    if args.height is None and args.target_mb is None:
        print("Give --height or --target-mb.", file=sys.stderr)
        return 2
    if args.height is not None and not (120 <= args.height <= 4320):
        print(strings["errHeightRange"], file=sys.stderr)
        return 2
    if args.target_mb is not None and not (0.5 <= args.target_mb <= 8192):
        print(strings["errSizeRange"], file=sys.stderr)
        return 2
    try:
        meta = probe(src)
    except Exception:
        print(strings["errProbe"], file=sys.stderr)
        return 1
    settings = {"mode": "size" if args.target_mb is not None else "res",
                "height": args.height or 720, "crf": args.crf,
                "target_mb": args.target_mb, "preset": args.preset, "fps": args.fps, "speed": args.speed}
    t0 = time.time()

    def prog(p):
        eta = ""
        if p > 0.5:
            eta = "  eta " + fmt_eta((time.time() - t0) / p * (100 - p))
        sys.stdout.write(f"\r{p:5.1f}%{eta}    ")
        sys.stdout.flush()

    try:
        out = run_encode(src, meta, settings, prog, threading.Event(), lang="en")
    except Cancelled:
        print("\n" + strings["cancelled"], file=sys.stderr)
        return 130
    except ValueError as exc:
        print("\n" + str(exc), file=sys.stderr)
        return 1
    out_meta = probe(out)
    print()
    print(f"Done: {out} ({fmt_size(out.stat().st_size)}, {out_meta['width']}x{out_meta['height']})")
    return 0


RESET = "\033[0m"
DIM = "\033[2m"
REV = "\033[7m"
ACCENT_FG = "\033[38;2;154;52;18m"
ACCENT_BG = "\033[48;2;154;52;18m"
RED = "\033[91m"


class Term:
    def __init__(self):
        self.old_settings = None
        self.pending = []

    def __enter__(self):
        if WIN:
            os.system("")
        else:
            import termios
            import tty
            self.old_settings = termios.tcgetattr(0)
            tty.setraw(0)
        sys.stdout.write("\033[?1049h\033[?25l")
        sys.stdout.flush()
        return self

    def __exit__(self, *exc):
        sys.stdout.write(RESET + "\033[?25h\033[?1049l")
        sys.stdout.flush()
        if self.old_settings is not None:
            import termios
            termios.tcsetattr(0, termios.TCSADRAIN, self.old_settings)
        return False

    def read_key(self, timeout=None):
        if WIN:
            return self._read_win(timeout)
        return self._read_unix(timeout)

    def _read_win(self, timeout):
        if timeout is not None:
            t0 = time.time()
            while not msvcrt.kbhit():
                if time.time() - t0 >= timeout:
                    return None
                time.sleep(0.03)
        ch = msvcrt.getwch()
        if ch in ("\x00", "\xe0"):
            ch2 = msvcrt.getwch()
            return {"H": "up", "P": "down", "K": "left", "M": "right"}.get(ch2)
        if ch in ("\r", "\n"):
            return "enter"
        if ch == "\x1b" or ch == "\x03":
            return "esc"
        if ch in ("\x08", "\x7f"):
            return "backspace"
        return ch if ch.isprintable() else None

    def _read_unix(self, timeout):
        import select
        if not self.pending:
            ready, _, _ = select.select([0], [], [], timeout)
            if not ready:
                return None
            data = os.read(0, 32).decode("utf-8", "ignore")
            if not data:
                return "esc"
            self.pending = list(data)
        ch = self.pending.pop(0)
        if ch == "\x1b":
            seq = ""
            while self.pending and len(seq) < 2:
                seq += self.pending.pop(0)
                if seq[-1] in "ABCD":
                    break
            if not seq:
                return "esc"
            return {"A": "up", "B": "down", "C": "right", "D": "left"}.get(seq[-1])
        if ch in ("\r", "\n"):
            return "enter"
        if ch in ("\x7f", "\x08"):
            return "backspace"
        if ch == "\x03":
            return "esc"
        return ch if ch.isprintable() else None


def ver_newer(latest, current=APP_VERSION):
    def parts(v):
        out = []
        for seg in str(v).split(".")[:3]:
            digits = ""
            for ch in seg:
                if ch.isdigit():
                    digits += ch
                else:
                    break
            out.append(int(digits) if digits else 0)
        while len(out) < 3:
            out.append(0)
        return out
    return parts(latest) > parts(current)


def fetch_latest_tag():
    try:
        req = urllib.request.Request(
            "https://api.github.com/repos/m00n-armando/v-downscale/releases/latest",
            headers={"User-Agent": "V-downscale/" + APP_VERSION})
        with urllib.request.urlopen(req, timeout=4) as resp:
            data = json.loads(resp.read().decode("utf-8", "ignore"))
        tag = str(data.get("tag_name") or "").lstrip("v")
        return tag or None
    except Exception:
        return None


class App:
    def __init__(self):
        self.lang = "id"
        self.sel = 0
        self.state = "settings"
        self.file_text = ""
        self.meta = None
        self.mode = "res"
        self.height_idx = 1
        self.custom_h = ""
        self.crf = 23
        self.size_idx = 2
        self.custom_mb = ""
        self.speed_idx = 3
        self.fps_idx = 0
        self.playback_idx = 3
        self.error = ""
        self.result = None
        self.prog = 0.0
        self.started = 0.0
        self.cancel = threading.Event()
        self.worker = None
        self.edit_field = None
        self.edit_buf = ""

    def t(self, key):
        return STR[self.lang][key]

    def fields(self):
        names = ["file", "mode"]
        if self.mode == "res":
            names.append("height")
            if self.height_idx == len(HEIGHT_PRESETS):
                names.append("custom_h")
            names.append("quality")
        else:
            names.append("size")
            if self.size_idx == len(SIZE_PRESETS):
                names.append("custom_mb")
        names += ["speed", "fps", "playback", "start"]
        return names

    def target_height(self):
        if self.height_idx < len(HEIGHT_PRESETS):
            return HEIGHT_PRESETS[self.height_idx]
        try:
            return int(self.custom_h)
        except ValueError:
            return 0

    def target_mb(self):
        if self.size_idx < len(SIZE_PRESETS):
            return SIZE_PRESETS[self.size_idx]
        try:
            return float(self.custom_mb.replace(",", "."))
        except ValueError:
            return 0.0

    def settings(self):
        fps_values = [0, 24, 30, 60]
        return {"mode": self.mode, "height": self.target_height(), "crf": self.crf,
                "target_mb": self.target_mb(), "preset": PRESET_NAMES[self.speed_idx],
                "fps": fps_values[self.fps_idx], "speed": SPEED_VALUES[self.playback_idx]}

    def can_start(self):
        if not self.meta:
            return False
        if self.mode == "res":
            h = self.target_height()
            return 120 <= h <= 4320 and h < self.meta["height"]
        mb = self.target_mb()
        return 0.5 <= mb <= 8192 and self.meta["size"] > mb * 1_000_000

    def probe_file(self, text):
        candidate = Path(text.strip().strip('"'))
        if not candidate.exists():
            self.error = self.t("errFile").format(p=candidate)
            return
        if candidate.suffix.lower() not in ALLOWED_EXT:
            try:
                meta = probe(candidate)
            except Exception:
                self.error = self.t("errProbe")
                return
        else:
            try:
                meta = probe(candidate)
            except Exception:
                self.error = self.t("errProbe")
                return
        self.file_text = str(candidate)
        self.meta = meta
        self.error = ""
        if self.mode == "res":
            lower = [i for i, h in enumerate(HEIGHT_PRESETS) if h < meta["height"]]
            self.height_idx = lower[-1] if lower else len(HEIGHT_PRESETS)
            if self.height_idx == len(HEIGHT_PRESETS) and not self.custom_h:
                self.custom_h = str(max(144, meta["height"] // 2))

    def adjust(self, field, direction):
        if field == "mode":
            self.mode = "size" if direction > 0 else "res"
            self.sel = min(self.sel, len(self.fields()) - 1)
        elif field == "height":
            self.height_idx = max(0, min(len(HEIGHT_PRESETS), self.height_idx + direction))
        elif field == "quality":
            self.crf = max(16, min(34, self.crf + direction))
        elif field == "size":
            self.size_idx = max(0, min(len(SIZE_PRESETS), self.size_idx + direction))
        elif field == "speed":
            self.speed_idx = max(0, min(len(PRESET_NAMES) - 1, self.speed_idx + direction))
        elif field == "fps":
            self.fps_idx = max(0, min(3, self.fps_idx + direction))
        elif field == "playback":
            self.playback_idx = max(0, min(len(SPEED_VALUES) - 1, self.playback_idx + direction))

    def commit_edit(self):
        field = self.edit_field
        buf = self.edit_buf
        self.edit_field = None
        if field == "file":
            if buf.strip():
                self.probe_file(buf)
        elif field == "custom_h":
            try:
                value = int(buf)
                if not (120 <= value <= 4320):
                    raise ValueError
                self.custom_h = str(value)
                self.error = ""
            except ValueError:
                self.error = self.t("errHeightRange")
        elif field == "custom_mb":
            try:
                value = float(buf.replace(",", "."))
                if not (0.5 <= value <= 8192):
                    raise ValueError
                self.custom_mb = fmt_mb(value)
                self.error = ""
            except ValueError:
                self.error = self.t("errSizeRange")

    def start_encode(self):
        if not self.meta:
            self.error = self.t("errNoFile")
            return
        settings = self.settings()
        if self.mode == "res":
            h = settings["height"]
            if not (120 <= h <= 4320):
                self.error = self.t("errHeightRange")
                return
            if h >= self.meta["height"]:
                self.error = self.t("errHeight").format(h=self.meta["height"])
                return
        else:
            mb = settings["target_mb"]
            if not (0.5 <= mb <= 8192):
                self.error = self.t("errSizeRange")
                return
            if self.meta["size"] <= mb * 1_000_000:
                self.error = self.t("alreadyUnder").format(
                    s=f"{self.meta['size'] / 1_000_000:.1f}", t=fmt_mb(mb))
                return
        src = Path(self.file_text)
        meta = self.meta
        lang = self.lang
        self.state = "encoding"
        self.prog = 0.0
        self.error = ""
        self.started = time.time()
        self.cancel.clear()

        def on_progress(p):
            self.prog = p

        def work():
            try:
                out = run_encode(src, meta, settings, on_progress, self.cancel, lang=lang)
                out_meta = probe(out)
                self.result = {"out": out, "meta": out_meta, "settings": settings}
                self.state = "result"
            except Cancelled:
                self.error = self.t("cancelled")
                self.state = "settings"
            except Exception as exc:
                self.error = str(exc)
                self.state = "settings"

        self.worker = threading.Thread(target=work, daemon=True)
        self.worker.start()

    def eta_text(self):
        if self.prog > 1 and self.started:
            elapsed = time.time() - self.started
            return self.t("eta").format(v=fmt_eta(elapsed / self.prog * (100 - self.prog)))
        return ""

    def field_line(self, field, label, value, dim_value=False):
        marker = ">" if self.state == "settings" and self.fields()[self.sel] == field else " "
        text = f"{marker} {label:<18} {value}"
        if self.edit_field == field:
            text = f"> {label:<18} {self.edit_buf}_"
        if self.fields()[self.sel] == field and self.state in ("settings", "editing"):
            return REV + text + RESET
        if dim_value:
            return DIM + text + RESET
        return text

    def render(self, width):
        lines = []
        title = f"V-downscale v{APP_VERSION} (TUI)"
        lines.append(ACCENT_FG + title + RESET + "   " + DIM + self.t("subtitle") + RESET)
        _ut = getattr(self, "update_tag", "")
        if _ut:
            lines.append(DIM + self.t("updateLine").format(v=_ut) + RESET)
        lines.append("")
        if self.state == "encoding":
            lines.append(self.t("working"))
            lines.append("")
            filled = int(self.prog / 100 * 40)
            bar = ("#" * filled + "-" * (40 - filled))
            lines.append(f"[{bar}] {self.prog:.1f}%")
            eta = self.eta_text()
            if eta:
                lines.append(DIM + eta + RESET)
            lines.append("")
            lines.append(DIM + self.t("cancelHint") + RESET)
        elif self.state == "result" and self.result:
            out = self.result["out"]
            out_meta = self.result["meta"]
            settings = self.result["settings"]
            lines.append(ACCENT_FG + self.t("doneTitle") + RESET)
            lines.append("")
            lines.append(f"{out.name}  ({fmt_size(out.stat().st_size)}, {out_meta['width']}x{out_meta['height']})")
            if self.meta:
                pct = round((1 - out.stat().st_size / self.meta["size"]) * 100)
                lines.append(self.t("smaller").format(p=pct))
            if settings["mode"] == "size":
                lines.append(self.t("targetDone").format(
                    t=fmt_mb(settings["target_mb"]), s=f"{out.stat().st_size / 1_000_000:.1f}"))
            lines.append("")
            lines.append(DIM + self.t("backHint") + RESET)
        else:
            file_value = self.file_text or self.t("fileEmpty")
            lines.append(self.field_line("file", self.t("file") + ":", file_value, dim_value=not self.file_text))
            if self.meta:
                m = self.meta
                audio = "AAC" if m["has_audio"] else "-"
                lines.append(DIM + f"    {Path(self.file_text).name}  {m['width']}x{m['height']}  {fmt_dur(m['duration'])}  {fmt_size(m['size'])}  {audio}" + RESET)
            mode_value = f"({self.t('modeRes')})  {self.t('modeSize')}" if self.mode == "res" else f"{self.t('modeRes')}  ({self.t('modeSize')})"
            if self.mode == "res":
                mode_value = ACCENT_FG + "(" + self.t("modeRes") + ")" + RESET + "  " + self.t("modeSize")
            else:
                mode_value = self.t("modeRes") + "  " + ACCENT_FG + "(" + self.t("modeSize") + ")" + RESET
            lines.append(self.field_line("mode", self.t("mode") + ":", mode_value))
            if self.mode == "res":
                chips = []
                for i, h in enumerate(HEIGHT_PRESETS):
                    disabled = bool(self.meta and h >= self.meta["height"])
                    label = f"{h}p"
                    if i == self.height_idx:
                        label = ACCENT_FG + "[" + label + "]" + RESET
                    elif disabled:
                        label = DIM + label + RESET
                    chips.append(label)
                custom_label = self.t("custom")
                if self.height_idx == len(HEIGHT_PRESETS):
                    custom_label = ACCENT_FG + "[" + custom_label + "]" + RESET
                chips.append(custom_label)
                lines.append(self.field_line("height", self.t("height") + ":", "  ".join(chips)))
                if self.height_idx == len(HEIGHT_PRESETS):
                    lines.append(self.field_line("custom_h", self.t("customH") + ":", self.custom_h or "720"))
                pos = self.crf - 16
                bar = "-" * pos + "o" + "-" * (18 - pos)
                hint = self.t("crfLow") if self.crf < 20 else self.t("crfMid") if self.crf <= 26 else self.t("crfHigh")
                lines.append(self.field_line("quality", self.t("quality") + ":", f"[{bar}] {self.crf}  {hint}"))
            else:
                chips = []
                for i, mb in enumerate(SIZE_PRESETS):
                    label = f"{fmt_mb(mb)} MB"
                    if i == self.size_idx:
                        label = ACCENT_FG + "[" + label + "]" + RESET
                    chips.append(label)
                custom_label = self.t("custom")
                if self.size_idx == len(SIZE_PRESETS):
                    custom_label = ACCENT_FG + "[" + custom_label + "]" + RESET
                chips.append(custom_label)
                lines.append(self.field_line("size", self.t("target") + ":", "  ".join(chips)))
                if self.size_idx == len(SIZE_PRESETS):
                    lines.append(self.field_line("custom_mb", self.t("customMB") + ":", self.custom_mb or "25"))
            lines.append(self.field_line("speed", self.t("speed") + ":", f"< {PRESET_NAMES[self.speed_idx]} >"))
            fps_label = self.t("fpsSource") if self.fps_idx == 0 else str([0, 24, 30, 60][self.fps_idx])
            lines.append(self.field_line("fps", self.t("fps") + ":", f"< {fps_label} >"))
            lines.append(self.field_line("playback", self.t("playback") + ":", f"< {SPEED_VALUES[self.playback_idx]}x >"))
            start_text = self.t("start")
            if self.fields()[self.sel] == "start":
                lines.append(REV + f"> {start_text}" + RESET)
            elif self.can_start():
                lines.append(ACCENT_BG + "  " + start_text + "  " + RESET)
            else:
                lines.append(DIM + f"> {start_text}" + RESET)
            lines.append("")
            lines.append(DIM + self.summary() + (f"  {SPEED_VALUES[self.playback_idx]}x" if SPEED_VALUES[self.playback_idx] != 1 else "") + RESET)
            if self.edit_field:
                lines.append(DIM + self.t("editHint") + RESET)
        if self.error and self.state == "settings":
            lines.append("")
            lines.append(RED + self.error + RESET)
        lines.append("")
        lines.append(DIM + self.t("hint") + RESET)
        out = "\033[H" + "\r\n".join(line + "\033[K" for line in lines) + "\033[J"
        sys.stdout.write(out)
        sys.stdout.flush()

    def summary(self):
        if not self.meta:
            return self.t("sourceNone")
        m = self.meta
        name = Path(self.file_text).name
        if self.mode == "res":
            h = self.target_height()
            ow = max(2, round(m["width"] * h / m["height"] / 2) * 2) if h else 0
            return f"{name} {m['width']}x{m['height']} ({fmt_size(m['size'])}) -> {ow}x{h}"
        mb = self.target_mb()
        if mb and m["duration"] > 0:
            kbps = max(30, int(mb * 1_000_000 * 8 * 0.94 / m["duration"] / 1000) - (128 if m["has_audio"] else 0))
            return f"{name} ({fmt_size(m['size'])}) -> max {fmt_mb(mb)} MB, est. {kbps} kbps video"
        return f"{name} ({fmt_size(m['size'])}) -> max {fmt_mb(mb)} MB"

    def run(self):
        self.update_tag = ""

        def _check():
            tag = fetch_latest_tag()
            if tag and ver_newer(tag):
                self.update_tag = tag

        threading.Thread(target=_check, daemon=True).start()
        with Term() as term:
            while True:
                width = shutil.get_terminal_size((80, 24)).columns
                self.render(width)
                if self.state == "encoding":
                    key = term.read_key(timeout=0.2)
                    if key == "esc":
                        self.cancel.set()
                    continue
                key = term.read_key()
                if key is None:
                    continue
                if self.edit_field:
                    if key == "enter":
                        self.commit_edit()
                    elif key == "esc":
                        self.edit_field = None
                    elif key == "backspace":
                        self.edit_buf = self.edit_buf[:-1]
                    elif len(key) == 1 and key.isprintable():
                        self.edit_buf += key
                    continue
                if key == "esc":
                    if self.state == "result":
                        self.state = "settings"
                        continue
                    break
                if self.state == "result":
                    if key == "enter":
                        self.state = "settings"
                    continue
                if key in ("l", "L"):
                    self.lang = "en" if self.lang == "id" else "id"
                    continue
                fields = self.fields()
                self.sel = max(0, min(self.sel, len(fields) - 1))
                field = fields[self.sel]
                if key == "up":
                    self.sel = (self.sel - 1) % len(fields)
                elif key == "down":
                    self.sel = (self.sel + 1) % len(fields)
                elif key == "left":
                    self.adjust(field, -1)
                elif key == "right":
                    self.adjust(field, 1)
                elif key == "enter":
                    if field in ("file", "custom_h", "custom_mb"):
                        self.edit_field = field
                        self.edit_buf = {"file": self.file_text, "custom_h": self.custom_h,
                                         "custom_mb": self.custom_mb}[field]
                        self.state = "editing"
                    elif field == "start":
                        self.start_encode()
                if self.state == "editing" and not self.edit_field:
                    self.state = "settings"
                elif self.state == "editing":
                    pass
                elif self.state not in ("encoding", "result"):
                    self.state = "settings"


def main():
    parser = argparse.ArgumentParser(description="V-downscale TUI and CLI")
    parser.add_argument("video", nargs="?", help="Video file to encode (omit for the interactive TUI)")
    parser.add_argument("--height", type=int, help="Target height in pixels, for resolution mode")
    parser.add_argument("--target-mb", type=float, help="Target maximum size in MB, for target-size mode")
    parser.add_argument("--crf", type=int, default=23, help="Quality for resolution mode, 0-51 (default 23)")
    parser.add_argument("--preset", default="fast", choices=PRESET_NAMES, help="Encode speed preset (default fast)")
    parser.add_argument("--fps", type=int, default=0, choices=[0, 24, 30, 60], help="Output fps, 0 keeps the source (default 0)")
    parser.add_argument("--speed", type=float, default=1.0, choices=list(SPEED_VALUES), help="Playback speed, 0.25 to 4 (default 1)")
    args = parser.parse_args()
    if args.video:
        return cli_encode(args)
    if not sys.stdin.isatty() or not sys.stdout.isatty():
        parser.error("interactive mode needs a real terminal; pass a video file plus --height or --target-mb instead")
    App().run()
    return 0


if __name__ == "__main__":
    raise SystemExit(main())