"""V-downscale local server. Stdlib only, ffmpeg on PATH.

Copyright (C) 2026 Arshitama Digital Studio. Licensed under GPL-3.0.

Run:  python app.py            (opens app window, or browser without pywebview)
      python app.py --browser  (force the system browser)
      python app.py --no-open  (headless, e.g. for tests)
"""
import json, re, shutil, subprocess, sys, threading, time, urllib.parse, uuid, webbrowser
from collections import deque
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

ROOT = Path(__file__).resolve().parent
FROZEN = bool(getattr(sys, "frozen", False))
BUNDLE_DIR = Path(getattr(sys, "_MEIPASS", ROOT))
APP_DIR = Path(sys.executable).resolve().parent if FROZEN else ROOT
STATIC = BUNDLE_DIR / "static"
JOBS_DIR = APP_DIR / "jobs"
PORT = 8765
ALLOWED_EXT = {".mp4", ".mov", ".mkv", ".webm", ".avi", ".m4v"}
PRESETS = {"ultrafast", "superfast", "veryfast", "fast", "medium"}
SPEED_VALUES = (0.25, 0.5, 0.75, 1.0, 1.25, 1.5, 2.0, 4.0)
# ffmpeg/ffprobe are console apps: without this, every spawn from the
# windowed exe (console=False) allocates a visible terminal window.
NO_WINDOW = subprocess.CREATE_NO_WINDOW if sys.platform.startswith("win") else 0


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


def _find_tool(name):
    suffix = ".exe" if sys.platform.startswith("win") else ""
    for base in (APP_DIR, BUNDLE_DIR, ROOT):
        cand = base / (name + suffix)
        if cand.is_file():
            return str(cand)
    return shutil.which(name)


APP_VERSION = "1.1.1"
FFMPEG = _find_tool("ffmpeg")
FFPROBE = _find_tool("ffprobe")

jobs = {}
lock = threading.Lock()

# Browser session tracking: the page holds an event stream open, and the
# server shuts itself down shortly after the last page goes away.
session_lock = threading.Lock()
session_count = 0
session_token = 0
shutdown_started = False
server_ref = None


def _session_opened():
    global session_count, session_token
    with session_lock:
        session_count += 1
        session_token += 1
        return session_token


def _session_closed(token):
    global session_count
    with session_lock:
        session_count = max(0, session_count - 1)
        remaining = session_count
        current = session_token
    if remaining == 0:
        threading.Timer(2.0, _shutdown_if_still_closed, args=(current,)).start()


def _shutdown_if_still_closed(expected_token):
    global shutdown_started
    with session_lock:
        if session_count > 0 or session_token != expected_token or shutdown_started:
            return
        shutdown_started = True
    if server_ref is not None:
        threading.Thread(target=server_ref.shutdown, daemon=True).start()


def ffprobe_meta(path):
    out = subprocess.run(
        [FFPROBE, "-v", "quiet", "-print_format", "json",
         "-show_format", "-show_streams", str(path)],
        capture_output=True, text=True, timeout=60, creationflags=NO_WINDOW,
    )
    if out.returncode != 0:
        raise RuntimeError("ffprobe could not read the file. It may be damaged or not a video.")
    data = json.loads(out.stdout)
    v = next((s for s in data.get("streams", []) if s.get("codec_type") == "video"), None)
    if not v:
        raise RuntimeError("No video stream found in this file.")
    fmt = data.get("format", {})
    rate = v.get("r_frame_rate") or v.get("avg_frame_rate") or "0/1"
    try:
        num, den = rate.split("/")
        fps = int(num) / int(den) if int(den) else 0.0
    except (ValueError, ZeroDivisionError):
        fps = 0.0
    return {
        "width": int(v.get("width", 0)), "height": int(v.get("height", 0)),
        "duration": float(fmt.get("duration") or v.get("duration") or 0),
        "codec": v.get("codec_name", ""), "fps": fps,
        "has_audio": any(s.get("codec_type") == "audio" for s in data.get("streams", [])),
    }


def fmt_mb(v):
    try:
        f = float(v)
    except (TypeError, ValueError):
        return "?"
    return str(int(f)) if f.is_integer() else str(f)


class Job:
    def __init__(self, jid, name, meta, params):
        self.id, self.name, self.meta, self.params = jid, name, meta, params
        self.status = "encoding"          # encoding | done | error | cancelled
        self.progress = 0.0
        self.error = None
        self.log = deque(maxlen=30)
        self.proc = None
        self.output_meta = None
        self.input_path = JOBS_DIR / jid / ("input" + params["ext"])
        self.output_path = JOBS_DIR / jid / "output.mp4"

    @property
    def input_size(self):
        return self.input_path.stat().st_size if self.input_path.exists() else 0

    @property
    def output_size(self):
        return self.output_path.stat().st_size if self.output_path.exists() else 0

    def snapshot(self):
        return {
            "id": self.id, "status": self.status, "progress": round(self.progress, 1),
            "error": self.error, "input_size": self.input_size,
            "output_size": self.output_size, "meta": self.meta,
            "output_meta": self.output_meta, "params": self.params,
            "output_name": (f"{Path(self.name).stem}-max{fmt_mb(self.params.get('target_mb'))}MB.mp4"
                            if self.params.get("mode") == "size"
                            else f"{Path(self.name).stem}-{self.params['height']}p.mp4"),
            "log_tail": list(self.log)[-6:],
        }


def encode_once(job, height, video_kbps=None, base=0.0, span=100.0):
    p = job.params
    speed = p.get("speed", 1.0)
    vf = build_vf(height, p["fps"], speed, job.meta.get("fps") or 0)
    cmd = [FFMPEG, "-hide_banner", "-y", "-i", str(job.input_path),
           "-vf", vf, "-c:v", "libx264", "-preset", p["preset"]]
    if video_kbps:
        cmd += ["-b:v", f"{video_kbps}k", "-maxrate", f"{video_kbps}k",
                "-bufsize", f"{video_kbps * 2}k"]
    else:
        cmd += ["-crf", str(p["crf"])]
    if speed != 1:
        cmd += ["-af", atempo_chain(speed)]
    cmd += ["-c:a", "aac", "-b:a", "128k", "-movflags", "+faststart",
            "-progress", "pipe:1", "-nostats", str(job.output_path)]
    duration = (job.meta.get("duration") or 0) / speed
    proc = subprocess.Popen(cmd, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                            text=True, bufsize=1, creationflags=NO_WINDOW)
    job.proc = proc

    def read_progress():
        for line in proc.stdout:
            line = line.strip()
            if line.startswith("out_time_ms="):
                try:
                    cur = int(line.split("=", 1)[1]) / 1_000_000
                    if duration > 0:
                        with lock:
                            job.progress = base + min(99.0, cur / duration * 100) / 100 * span
                except ValueError:
                    pass
            elif line == "progress=end":
                with lock:
                    job.progress = base + span

    def read_log():
        for line in proc.stderr:
            job.log.append(line.rstrip())

    t1 = threading.Thread(target=read_progress, daemon=True)
    t2 = threading.Thread(target=read_log, daemon=True)
    t1.start(); t2.start()
    rc = proc.wait()
    t1.join(timeout=5); t2.join(timeout=5)
    return rc


def finish_job(job):
    if job.status == "cancelled":
        return False
    if job.output_path.exists():
        job.output_meta = ffprobe_meta(job.output_path)
        job.status, job.progress = "done", 100.0
        return True
    return False


def fail_job(job):
    job.status = "error"
    tail = " ".join(list(job.log)[-3:]).strip()
    job.error = "ffmpeg stopped partway through. " + (tail or "ffmpeg gave no error message.")


def run_size_job(job):
    p = job.params
    duration = job.meta.get("duration") or 0
    target_bytes = int(p["target_mb"] * 1_000_000)
    if duration <= 0:
        job.status = "error"
        job.error = "Could not read the video duration, which target-size mode needs. Try resolution mode instead."
        return
    if job.input_size <= target_bytes:
        job.status = "error"
        job.error = (f"The original file ({job.input_size / 1_000_000:.1f} MB) is already under the "
                     f"{fmt_mb(p['target_mb'])} MB target, so it does not need shrinking.")
        return
    speed = p.get("speed", 1.0)
    fps_src = out_fps_for(p["fps"], speed, job.meta.get("fps") or 0)
    audio_kbps = 128 if job.meta.get("has_audio") else 0
    video_kbps = max(30, int(target_bytes * 8 * 0.94 / (duration / speed) / 1000) - audio_kbps)
    src_w, src_h = job.meta["width"], job.meta["height"]
    ladder = [2160, 1440, 1080, 720, 480, 360, 270, 180, 144]
    rungs = [h for h in ladder if h <= src_h] or [src_h]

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
        rc = encode_once(job, height, video_kbps=video_kbps,
                         base=i * 100 / attempts, span=100 / attempts)
        if job.status == "cancelled":
            return
        if rc != 0 or not job.output_path.exists():
            fail_job(job)
            return
        out = job.output_size
        if out <= target_bytes and out >= target_bytes * 0.85:
            finish_job(job)
            return
        if i == attempts - 1:
            if out <= target_bytes:
                finish_job(job)
            else:
                job.status = "error"
                job.error = (f"The result is still {out / 1_000_000:.1f} MB, above the "
                             f"{fmt_mb(p['target_mb'])} MB target. Try a larger target.")
            return
        ratio = target_bytes / out
        if out > target_bytes:
            video_kbps = max(30, int(video_kbps * ratio * 0.97))
            if ratio < 0.65 and height in rungs:
                idx = rungs.index(height)
                if idx < len(rungs) - 1:
                    height = rungs[idx + 1]
        else:
            video_kbps = int(video_kbps * min(ratio * 0.98, 1.8))
            height = pick_height(video_kbps)


def run_job(job):
    p = job.params
    try:
        if p.get("mode") == "size":
            run_size_job(job)
            return
        rc = encode_once(job, p["height"])
        if job.status == "cancelled":
            return
        if rc == 0 and finish_job(job):
            return
        if job.status != "done":
            fail_job(job)
    except Exception as e:  # noqa: BLE001 - surface any failure to the UI
        job.status, job.error = "error", str(e)


def cleanup_job(job):
    if job.proc and job.proc.poll() is None:
        job.status = "cancelled"
        try:
            job.proc.terminate()
        except Exception:
            pass
    shutil.rmtree(JOBS_DIR / job.id, ignore_errors=True)
    with lock:
        jobs.pop(job.id, None)


class Handler(BaseHTTPRequestHandler):
    def log_message(self, *a):
        pass

    def send_json(self, code, obj):
        body = json.dumps(obj).encode()
        self.send_response(code)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def _serve_session(self):
        token = _session_opened()
        try:
            self.send_response(200)
            self.send_header("Content-Type", "text/event-stream; charset=utf-8")
            self.send_header("Cache-Control", "no-cache")
            self.send_header("Connection", "keep-alive")
            self.end_headers()
            self.wfile.write(b": connected\n\n")
            self.wfile.flush()
            while True:
                time.sleep(2)
                self.wfile.write(b": ping\n\n")
                self.wfile.flush()
        except (BrokenPipeError, ConnectionResetError, OSError):
            pass
        finally:
            _session_closed(token)

    def do_GET(self):
        u = urllib.parse.urlparse(self.path)
        path = u.path
        if path == "/api/session":
            return self._serve_session()
        if path == "/api/health":
            meta = {}
            if FFMPEG and FFPROBE:
                r = subprocess.run([FFMPEG, "-version"], capture_output=True, text=True, creationflags=NO_WINDOW)
                meta["ffmpeg"] = r.stdout.splitlines()[0] if r.stdout else "ffmpeg"
            return self.send_json(200, {"ffmpeg_ok": bool(FFMPEG and FFPROBE), "app_version": APP_VERSION, **meta})
        m = re.fullmatch(r"/api/jobs/([0-9a-f]+)", path)
        if m:
            job = jobs.get(m.group(1))
            return self.send_json(200, job.snapshot()) if job else self.send_json(404, {"error": "Job not found."})
        m = re.fullmatch(r"/api/jobs/([0-9a-f]+)/download", path)
        if m:
            job = jobs.get(m.group(1))
            if not job or job.status != "done" or not job.output_path.exists():
                return self.send_json(404, {"error": "The result is not ready yet."})
            inline = urllib.parse.parse_qs(urllib.parse.urlparse(self.path).query).get("inline") == ["1"]
            return self.serve_file(job.output_path, job.snapshot()["output_name"], range_aware=True, inline=inline)
        rel = "index.html" if path == "/" else path.lstrip("/")
        f = (STATIC / rel).resolve()
        if STATIC.resolve() not in f.parents and f != STATIC / "index.html":
            return self.send_json(404, {"error": "Not found."})
        if f.exists() and f.is_file():
            return self.serve_file(f)
        return self.send_json(404, {"error": "Not found."})

    def serve_file(self, f: Path, download_name=None, range_aware=False, inline=False):
        size = f.stat().st_size
        start, end, code = 0, size - 1, 200
        rng = self.headers.get("Range", "")
        if range_aware and rng.startswith("bytes="):
            try:
                s, _, e = rng[6:].split("-", 1)[0], None, rng[6:].split("-", 1)[1]
                start = int(s or 0); end = int(e) if e else size - 1
                code = 206
            except ValueError:
                pass
        length = end - start + 1
        ctype = {".html": "text/html; charset=utf-8", ".css": "text/css",
                 ".js": "text/javascript", ".mp4": "video/mp4"}.get(f.suffix, "application/octet-stream")
        self.send_response(code)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(length))
        if code == 206:
            self.send_header("Content-Range", f"bytes {start}-{end}/{size}")
        self.send_header("Accept-Ranges", "bytes")
        if download_name:
            kind = "inline" if inline else "attachment"
            self.send_header("Content-Disposition", f'{kind}; filename="{download_name}"')
        self.end_headers()
        with open(f, "rb") as fh:
            fh.seek(start)
            remaining = length
            while remaining > 0:
                chunk = fh.read(min(65536, remaining))
                if not chunk:
                    break
                self.wfile.write(chunk); remaining -= len(chunk)

    def do_POST(self):
        u = urllib.parse.urlparse(self.path)
        if u.path != "/api/jobs":
            return self.send_json(404, {"error": "Not found."})
        if not (FFMPEG and FFPROBE):
            return self.send_json(500, {"error": "ffmpeg was not found on PATH. Install ffmpeg first, then restart this app."})
        q = {k: v[0] for k, v in urllib.parse.parse_qs(u.query).items()}
        name = Path(q.get("name", "video.mp4")).name
        ext = Path(name).suffix.lower()
        if ext not in ALLOWED_EXT:
            return self.send_json(400, {"error": "Unsupported file format. Use mp4, mov, mkv, webm, avi, or m4v."})
        try:
            height = int(q.get("height", "720")); crf = int(q.get("crf", "23"))
            fps = int(q.get("fps", "0")); preset = q.get("preset", "fast")
            speed = float(q.get("speed", "1"))
            mode = q.get("mode", "res")
            target_mb = float(q.get("target_mb", "25"))
        except ValueError:
            return self.send_json(400, {"error": "Invalid settings."})
        if mode not in ("res", "size"):
            return self.send_json(400, {"error": "Unknown mode."})
        if mode == "size" and not (0.5 <= target_mb <= 8192):
            return self.send_json(400, {"error": "Target size is outside the allowed range."})
        if not (120 <= height <= 4320 and 0 <= crf <= 51 and preset in PRESETS and fps in (0, 24, 30, 60) and speed in SPEED_VALUES):
            return self.send_json(400, {"error": "Settings are outside the allowed range."})
        length = int(self.headers.get("Content-Length", "0"))
        if length <= 0:
            return self.send_json(400, {"error": "The file is empty."})
        jid = uuid.uuid4().hex[:16]
        jobdir = JOBS_DIR / jid; jobdir.mkdir(parents=True, exist_ok=True)
        params = {"ext": ext, "height": height, "crf": crf, "preset": preset, "fps": fps,
                  "mode": mode, "target_mb": target_mb if mode == "size" else None, "speed": speed}
        job = Job(jid, name, {}, params)
        remaining = length
        with open(job.input_path, "wb") as fh:
            while remaining > 0:
                chunk = self.rfile.read(min(65536, remaining))
                if not chunk:
                    break
                fh.write(chunk); remaining -= len(chunk)
        try:
            job.meta = ffprobe_meta(job.input_path)
        except Exception as e:  # noqa: BLE001
            shutil.rmtree(jobdir, ignore_errors=True)
            return self.send_json(400, {"error": str(e)})
        if mode == "res" and height >= job.meta["height"]:
            shutil.rmtree(jobdir, ignore_errors=True)
            return self.send_json(400, {"error": f"The original video is {job.meta['height']}px tall, so a {height}px target is not a downscale. Pick a lower target."})
        with lock:
            jobs[jid] = job
        threading.Thread(target=run_job, args=(job,), daemon=True).start()
        return self.send_json(201, job.snapshot())

    def do_DELETE(self):
        m = re.fullmatch(r"/api/jobs/([0-9a-f]+)", urllib.parse.urlparse(self.path).path)
        job = jobs.get(m.group(1)) if m else None
        if not job:
            return self.send_json(404, {"error": "Job not found."})
        cleanup_job(job)
        return self.send_json(200, {"ok": True})


def main():
    global server_ref
    JOBS_DIR.mkdir(exist_ok=True)
    for old in JOBS_DIR.iterdir():  # stale jobs from a previous run
        if old.is_dir():
            shutil.rmtree(old, ignore_errors=True)
    srv = ThreadingHTTPServer(("127.0.0.1", PORT), Handler)
    server_ref = srv
    url = f"http://127.0.0.1:{PORT}"
    print(f"Downscale is running at {url}  (ffmpeg: {'ok' if FFMPEG else 'NOT FOUND'}). Close the app window to stop.")
    no_open = "--no-open" in sys.argv
    force_browser = "--browser" in sys.argv
    server_thread = threading.Thread(target=srv.serve_forever, daemon=True)
    server_thread.start()
    window_opened = False
    if not no_open and not force_browser:
        try:
            import webview
            # WebView2 silently cancels <a download> clicks unless this is on;
            # with it, the click opens pywebview's native Save dialog instead.
            webview.settings["ALLOW_DOWNLOADS"] = True
            window = webview.create_window(
                f"V-downscale v{APP_VERSION}",
                url=url,
                width=1100,
                height=850,
                min_size=(380, 560),
                resizable=True,
                hidden=True,
                background_color="#FAF9F7",
            )
            if window is not None:
                window.events.loaded += window.show
            window_opened = True
            webview.start()
        except Exception:
            window_opened = False
    if not window_opened:
        if not no_open:
            threading.Timer(0.6, lambda: webbrowser.open(url)).start()
        try:
            server_thread.join()
        except KeyboardInterrupt:
            print("\nStopped.")
    try:
        srv.shutdown()
    except Exception:
        pass
    srv.server_close()
    print("\nStopped.")


if __name__ == "__main__":
    main()
