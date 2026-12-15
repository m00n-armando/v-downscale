"use strict";
const APP_VERSION = "1.1.1";
const $ = (id) => document.getElementById(id);
const I18N = {
  en: {
    title: "Downscale, shrink videos",
    sub: "Shrink a video's resolution. The file never leaves this computer.",
    healthChecking: "Checking ffmpeg...",
    healthReady: (v) => v ? ("ffmpeg ready: " + v) : "ffmpeg ready",
    healthReadyId: "ffmpeg ready",
    healthNotFound: "ffmpeg not found",
    healthReadyText: "ffmpeg ready",
    healthWeb: "Web version: encoding runs in your browser",
    healthWebShort: "Web preview",
    language: "Language",
    videoHeading: "Video",
    emptyTitle: "No video yet",
    emptyText: "Drag a video file here, or pick one from your computer.",
    chooseVideo: "Choose video",
    fileName: "File name",
    original: "Original",
    duration: "Duration",
    originalSize: "Original size",
    replaceVideo: "Replace video",
    remove: "Remove",
    resultTitle: "Downscale result",
    resultRes: "Result resolution",
    resultSize: "Result size",
    smallerBy: "Smaller by",
    targetSize: "Target size",
    downloadResult: "Download result",
    anotherVideo: "Downscale another video",
    settings: "Settings",
    howToShrink: "How to shrink",
    lowerRes: "Lower resolution",
    hitTarget: "Hit a target size",
    targetHeight: "Target height",
    customHeight: "Or a custom height (px)",
    maximumSize: "Maximum file size",
    customSize: "Or a custom size (MB)",
    quality: "Quality",
    encodeSpeed: "Encode speed",
    frameRate: "Frame rate",
    speedUltrafast: "Fastest, larger result",
    speedSuperfast: "Fast",
    speedFast: "Balanced (fast)",
    speedMedium: "Slow, smaller result",
    fpsSame: "Same as original",
    fps30: "At most 30 fps",
    fps24: "At most 24 fps",
    fps60: "At most 60 fps",
    playbackSpeed: "Playback speed",
    startDownscale: "Start downscale",
    uploading: "Uploading file...",
    progressAria: "Downscale progress",
    cancel: "Cancel", donateBtn: "Donate", donateTitle: "Support this project", close: "Close",
    eta: (v) => "Estimated remaining ~" + v,
    supportText: "Support this project:",
    feedbackText: "Feedback:",
    footer: "Your files never leave your device. Output is always mp4 (H.264 + AAC). V-downscale v1.1.1. © 2026 Arshitama Digital Studio.",
    updateAvailable: (v) => "Version " + v + " is available.",
    updateGet: "Download the update",
    updateCloseAria: "Dismiss update notice",
    webHint: "Encoding runs in your browser with ffmpeg.wasm. No file is uploaded, but large videos may take a while.",
    webFullText: "The web version runs in your browser and is slower. For full speed and large files, use the desktop app: ",
    webFullLink: "Download the desktop app",
    slowHintText: "If encoding feels slow, use the desktop app instead.",
    slowHintLink: "Get the desktop app",
    loadingEngine: "Loading the in-browser encoder (about 32 MB, first time only)...",
    wasmFailed: "The in-browser encoder could not finish. Check your connection, then try again.",
    wasmOver: "The result is still over the target after adjusting the bitrate. Try a larger target size.",
    alreadyUnder: "The original file is already under this target, so it does not need shrinking.",
    estBitrate: (n) => "Estimated video bitrate about " + n + " kbps. Resolution adapts to that bitrate automatically.",
    sizeAuto: "Resolution adapts automatically to the duration and the target size.",
    sizeHintPick: "Pick a video first, then choose a maximum size.",
    targetHintOk: (h, dims, w, oh) => "A " + h + "px target gives " + dims + " from the original " + w + " x " + oh + ".",
    targetHintLow: (mh) => "The target must be below " + mh + "px (this video's original height).",
    targetHintPick: "Pick a video first to see which presets are enabled.",
    summaryNone: "No video selected yet.",
    summaryRes: (w, h, size, th, dims) => w + " x " + h + " (" + size + ") -> target " + th + "px, result " + dims,
    summarySize: (w, h, size, mb) => w + " x " + h + " (" + size + ") -> max " + mb + " MB, bitrate and resolution adapt automatically",
    crfLow: "Low CRF: larger file, detail almost identical to the original.",
    crfMid: "CRF balanced between file size and visible detail.",
    crfHigh: "High CRF: much smaller file, detail starts to drop noticeably.",
    notVideo: "That file is not a readable video. Choose an mp4, mov, mkv, webm, avi, or m4v file.",
    reading: "reading...",
    smallerPct: (p) => p + "% smaller",
    statusSize: "Shrinking to the target size...",
    statusRes: "Shrinking the video...",
    cancelled: "Cancelled. Your original file was not changed.",
    jobStatusError: "Could not read the job status.",
    downscaleFailed: "Downscale failed.",
    uploadingLong: "Uploading the file to the local server...",
    serverRejected: "The server rejected this file.",
    connDropped: "Connection to the local server dropped. Make sure app.py is still running, then try again.",
    ffmpegMissing: "ffmpeg was not found on this computer. Install ffmpeg, add it to PATH, then restart the app with start.bat."
  },
  id: {
    title: "Downscale, perkecil video",
    sub: "Perkecil resolusi video. File tidak pernah meninggalkan komputer ini.",
    healthChecking: "Memeriksa ffmpeg...",
    healthReady: (v) => v ? ("ffmpeg siap: " + v) : "ffmpeg siap",
    healthNotFound: "ffmpeg tidak ditemukan",
    healthWeb: "Versi web: encoding berjalan di browsermu",
    language: "Bahasa",
    videoHeading: "Video",
    emptyTitle: "Belum ada video",
    emptyText: "Seret file video ke sini, atau pilih dari komputermu.",
    chooseVideo: "Pilih video",
    fileName: "Nama file",
    original: "Asli",
    duration: "Durasi",
    originalSize: "Ukuran asli",
    replaceVideo: "Ganti video",
    remove: "Hapus",
    resultTitle: "Hasil downscale",
    resultRes: "Resolusi hasil",
    resultSize: "Ukuran hasil",
    smallerBy: "Lebih kecil",
    targetSize: "Ukuran target",
    downloadResult: "Unduh hasil",
    anotherVideo: "Downscale video lain",
    settings: "Pengaturan",
    howToShrink: "Cara memperkecil",
    lowerRes: "Turunkan resolusi",
    hitTarget: "Capai ukuran target",
    targetHeight: "Tinggi target",
    customHeight: "Atau tinggi custom (px)",
    maximumSize: "Ukuran file maksimum",
    customSize: "Atau ukuran custom (MB)",
    quality: "Kualitas",
    encodeSpeed: "Kecepatan encode",
    frameRate: "Frame rate",
    speedUltrafast: "Tercepat, hasil lebih besar",
    speedSuperfast: "Cepat",
    speedFast: "Seimbang (cepat)",
    speedMedium: "Lambat, hasil lebih kecil",
    fpsSame: "Sama seperti asli",
    fps30: "Maksimum 30 fps",
    fps24: "Maksimum 24 fps",
    fps60: "Maksimum 60 fps",
    playbackSpeed: "Kecepatan putar",
    startDownscale: "Mulai downscale",
    uploading: "Mengunggah file...",
    progressAria: "Progres downscale",
    cancel: "Batal", donateBtn: "Donasi", donateTitle: "Dukung proyek ini", close: "Tutup",
    eta: (v) => "Perkiraan sisa waktu ~" + v,
    supportText: "Dukung proyek ini:",
    feedbackText: "Feedback:",
    footer: "Filemu tidak pernah meninggalkan perangkatmu. Hasil selalu mp4 (H.264 + AAC). V-downscale v1.1.1. © 2026 Arshitama Digital Studio.",
    updateAvailable: (v) => "Versi " + v + " sudah tersedia.",
    updateGet: "Unduh update",
    updateCloseAria: "Tutup pemberitahuan update",
    webHint: "Encoding berjalan di browsermu dengan ffmpeg.wasm. Tidak ada file yang diunggah, tapi video besar bisa memakan waktu.",
    webFullText: "Versi web berjalan di browser dan lebih lambat. Untuk kecepatan penuh dan file besar, pakai aplikasi desktop: ",
    webFullLink: "Unduh aplikasi desktop",
    slowHintText: "Kalau encoding terasa lambat, pakai aplikasi desktop saja.",
    slowHintLink: "Unduh aplikasi desktop",
    loadingEngine: "Memuat encoder di browser (sekitar 32 MB, hanya pertama kali)...",
    wasmFailed: "Encoder di browser gagal menyelesaikan. Cek koneksi lalu coba lagi.",
    wasmOver: "Hasilnya masih di atas target setelah bitrate disesuaikan. Coba target ukuran yang lebih besar.",
    alreadyUnder: "File asli sudah di bawah target ini, jadi tidak perlu diperkecil.",
    estBitrate: (n) => "Estimasi bitrate video sekitar " + n + " kbps. Resolusi menyesuaikan bitrate itu secara otomatis.",
    sizeAuto: "Resolusi menyesuaikan otomatis dengan durasi dan ukuran target.",
    sizeHintPick: "Pilih video dulu, lalu tentukan ukuran maksimum.",
    targetHintOk: (h, dims, w, oh) => "Target " + h + "px menghasilkan " + dims + " dari asli " + w + " x " + oh + ".",
    targetHintLow: (mh) => "Target harus di bawah " + mh + "px (tinggi asli video ini).",
    targetHintPick: "Pilih video dulu untuk melihat preset mana yang aktif.",
    summaryNone: "Belum ada video dipilih.",
    summaryRes: (w, h, size, th, dims) => w + " x " + h + " (" + size + ") -> target " + th + "px, hasil " + dims,
    summarySize: (w, h, size, mb) => w + " x " + h + " (" + size + ") -> maks " + mb + " MB, bitrate dan resolusi menyesuaikan otomatis",
    crfLow: "CRF rendah: file lebih besar, detail hampir sama seperti asli.",
    crfMid: "CRF seimbang antara ukuran file dan detail yang terlihat.",
    crfHigh: "CRF tinggi: file jauh lebih kecil, detail mulai turun terasa.",
    notVideo: "File itu bukan video yang bisa dibaca. Pilih file mp4, mov, mkv, webm, avi, atau m4v.",
    reading: "membaca...",
    smallerPct: (p) => p + "% lebih kecil",
    statusSize: "Memperkecil ke ukuran target...",
    statusRes: "Memperkecil video...",
    cancelled: "Dibatalkan. File asli kamu tidak berubah.",
    jobStatusError: "Tidak bisa membaca status job.",
    downscaleFailed: "Downscale gagal.",
    uploadingLong: "Mengunggah file ke server lokal...",
    serverRejected: "Server menolak file ini.",
    connDropped: "Koneksi ke server lokal terputus. Pastikan app.py masih jalan, lalu coba lagi.",
    ffmpegMissing: "ffmpeg tidak ditemukan di komputer ini. Install ffmpeg, tambahkan ke PATH, lalu restart app dengan start.bat."
  }
};
let lang = "id";
try { const saved = localStorage.getItem("vd-lang"); if (saved === "en" || saved === "id") lang = saved; } catch (e) {}
const t = () => I18N[lang];
const els = {
  health: $("health"), langId: $("langId"), langEn: $("langEn"),
  dropzone: $("dropzone"), empty: $("emptyState"), stage: $("fileStage"),
  preview: $("preview"), fileInput: $("fileInput"), fileActions: $("fileActions"),
  clearBtn: $("clearBtn"), mName: $("mName"), mRes: $("mRes"), mDur: $("mDur"), mSize: $("mSize"),
  modeRes: $("modeRes"), modeSize: $("modeSize"),
  heightField: $("heightField"), sizeField: $("sizeField"), crfField: $("crfField"),
  presets: [...document.querySelectorAll("#presets button")], customH: $("customH"),
  targetHint: $("targetHint"),
  sizePresets: [...document.querySelectorAll("#sizePresets button")], customMB: $("customMB"),
  sizeHint: $("sizeHint"),
  crf: $("crf"), crfVal: $("crfVal"), crfHint: $("crfHint"),
  speed: $("speed"), fps: $("fps"), playback: $("playbackSpeed"), summary: $("summary"), encodeBtn: $("encodeBtn"), webHint: $("webHint"), webFull: $("webFull"), slowHint: $("slowHint"), updateBanner: $("updateBanner"), updateText: $("updateText"), updateLink: $("updateLink"), updateClose: $("updateClose"),
  progressWrap: $("progressWrap"), progressLabel: $("progressLabel"),
  progressPct: $("progressPct"), progressBar: $("progressBar"), progressFill: $("progressFill"), progressEta: $("progressEta"), donateBtn: $("donateBtn"), donateDialog: $("donateDialog"), donateClose: $("donateClose"),
  cancelBtn: $("cancelBtn"), errorBox: $("errorBox"), result: $("result"),
  resultPreview: $("resultPreview"), rRes: $("rRes"), rSize: $("rSize"), rSave: $("rSave"),
  rTargetRow: $("rTargetRow"), rTarget: $("rTarget"),
  downloadBtn: $("downloadBtn"), againBtn: $("againBtn")
};
let file = null, meta = null, objectUrl = null, targetH = 720, targetMB = 25, mode = "res";
let jobId = null, pollTimer = null, xhr = null, cancelled = false;
let webMode = false;
let jobActive = false, ffInst = null, ffPromise = null;
let wasmPassKey = "wasm:res:0";
let etaSamples = [], etaKeyCurrent = null, etaSeconds = null;
let healthState = { kind: "checking", version: "" };
const fmtBytes = (n) => {
  if (!n && n !== 0) return "-";
  const u = ["B", "KB", "MB", "GB"]; let i = 0, v = n;
  while (v >= 1024 && i < u.length - 1) { v /= 1024; i++; }
  return (i ? v.toFixed(1) : Math.round(v)) + " " + u[i];
};
const fmtMb = (n) => {
  const v = +n;
  return Number.isInteger(v) ? String(v) : v.toFixed(1);
};
const fmtDur = (s) => {
  if (!isFinite(s) || s <= 0) return "-";
  const m = Math.floor(s / 60), sec = Math.round(s % 60);
  return m + ":" + String(sec).padStart(2, "0");
};
const even = (n) => Math.max(2, Math.round(n / 2) * 2);
const outDims = (h) => meta ? (even(meta.w * h / meta.h) + " x " + h) : "-";
function showError(msg) {
  els.errorBox.textContent = msg || "";
  els.errorBox.classList.toggle("hidden", !msg);
}
function fmtEtaDuration(sec) {
  const total = Math.max(0, Math.round(sec));
  if (total < 60) return total + "s";
  const min = Math.floor(total / 60);
  const rem = total % 60;
  if (min < 60) return min + "m " + String(rem).padStart(2, "0") + "s";
  return Math.floor(min / 60) + "h " + String(min % 60).padStart(2, "0") + "m";
}
function renderEta() {
  if (!els.progressEta) return;
  if (etaSeconds == null || !isFinite(etaSeconds)) {
    els.progressEta.textContent = "";
    els.progressEta.classList.add("hidden");
    return;
  }
  els.progressEta.textContent = t().eta(fmtEtaDuration(etaSeconds));
  els.progressEta.classList.remove("hidden");
}
function updateEta(pct, key) {
  const now = performance.now() / 1000;
  const p = Math.max(0, Math.min(100, +pct || 0));
  if (etaKeyCurrent !== key) {
    etaKeyCurrent = key;
    etaSamples = [];
    etaSeconds = null;
  }
  const last = etaSamples[etaSamples.length - 1];
  if (!last || now - last.t >= 0.25 || Math.abs(p - last.p) >= 0.5) etaSamples.push({ t: now, p });
  while (etaSamples.length > 1 && now - etaSamples[0].t > 30) etaSamples.shift();
  if (p >= 99.5) {
    etaSeconds = 0;
    renderEta();
    return;
  }
  let old = null;
  for (let i = etaSamples.length - 1; i >= 0; i--) {
    if (now - etaSamples[i].t >= 3) { old = etaSamples[i]; break; }
  }
  if (!old || p <= old.p) {
    etaSeconds = null;
    renderEta();
    return;
  }
  const dt = now - old.t;
  const dp = p - old.p;
  if (dt < 2.5 || dp < 1) {
    etaSeconds = null;
    renderEta();
    return;
  }
  const raw = (100 - p) / (dp / dt);
  etaSeconds = etaSeconds == null ? raw : etaSeconds * 0.6 + raw * 0.4;
  renderEta();
}
function setProgress(pct, label, opts) {
  const p = Math.max(0, Math.min(100, Math.round(pct)));
  els.progressFill.style.width = p + "%";
  els.progressPct.textContent = p + "%";
  els.progressBar.setAttribute("aria-valuenow", String(p));
  if (label) els.progressLabel.textContent = label;
  if (opts && opts.eta) updateEta(opts.etaPct != null ? opts.etaPct : p, opts.etaKey || "encode");
  else {
    etaSamples = [];
    etaKeyCurrent = null;
    etaSeconds = null;
    renderEta();
  }
}
function renderHealth() {
  const d = t();
  els.health.classList.toggle("bad", healthState.kind === "notfound" || healthState.kind === "noserver");
  if (healthState.kind === "ready") els.health.textContent = d.healthReady(healthState.version);
  else if (healthState.kind === "notfound") els.health.textContent = d.healthNotFound;
  else if (healthState.kind === "web") els.health.textContent = d.healthWeb;
  else if (healthState.kind === "noserver") els.health.textContent = lang === "id" ? "server tidak merespons" : "server not responding";
  else els.health.textContent = d.healthChecking;
}
function refreshControls() {
  const d = t();
  const has = !!meta;
  const busy = !!pollTimer || jobActive;
  els.modeRes.disabled = busy;
  els.modeSize.disabled = busy;
  els.presets.forEach((b) => {
    const h = +b.dataset.h;
    b.disabled = !has || mode === "size" || h >= meta.h || busy;
    b.setAttribute("aria-pressed", String(has && mode === "res" && h === targetH));
  });
  els.sizePresets.forEach((b) => {
    const mb = +b.dataset.mb;
    b.disabled = !has || mode !== "size" || busy;
    b.setAttribute("aria-pressed", String(mode === "size" && mb === targetMB));
  });
  els.customH.disabled = !has || mode === "size" || busy;
  els.customMB.disabled = !has || mode !== "size" || busy;
  els.crf.disabled = !has || mode === "size" || busy;
  els.speed.disabled = !has || busy;
  els.fps.disabled = !has || busy;
  els.playback.disabled = !has || busy;
  const resValid = has && targetH >= 120 && targetH <= 4320 && targetH < meta.h;
  const sizeValid = has && Number.isFinite(targetMB) && targetMB >= 0.5 && targetMB <= 8192 &&
    file && file.size > targetMB * 1000000;
  const valid = mode === "size" ? sizeValid : resValid;
  els.encodeBtn.disabled = !valid || busy;
  els.webHint.classList.toggle("hidden", !webMode);
  els.webFull.classList.toggle("hidden", !webMode);
  els.slowHint.classList.toggle("hidden", !(webMode && busy));
  if (has && mode === "size") {
    if (file.size <= targetMB * 1000000) {
      els.sizeHint.textContent = d.alreadyUnder;
    } else if (meta.dur > 0) {
      const spd = parseFloat(els.playback.value) || 1;
      const vkbps = Math.max(0, Math.round(targetMB * 1000000 * 8 * 0.94 / (meta.dur / spd) / 1000) - 128);
      els.sizeHint.textContent = d.estBitrate(vkbps);
    } else {
      els.sizeHint.textContent = d.sizeAuto;
    }
  } else {
    els.sizeHint.textContent = d.sizeHintPick;
  }
  if (has) {
    els.targetHint.textContent = resValid
      ? d.targetHintOk(targetH, outDims(targetH), meta.w, meta.h)
      : d.targetHintLow(meta.h);
  } else {
    els.targetHint.textContent = d.targetHintPick;
  }
  els.summary.textContent = has
    ? (mode === "size"
      ? d.summarySize(meta.w, meta.h, fmtBytes(file.size), fmtMb(targetMB))
      : d.summaryRes(meta.w, meta.h, fmtBytes(file.size), targetH, outDims(targetH)))
    : d.summaryNone;
  const crf = +els.crf.value;
  els.crfVal.textContent = crf;
  els.crfHint.textContent = crf < 20 ? d.crfLow : (crf <= 26 ? d.crfMid : d.crfHigh);
}
function pickPreset(h, fromCustom) {
  targetH = h;
  if (!fromCustom) els.customH.value = h;
  refreshControls();
}
function pickSize(mb, fromCustom) {
  targetMB = mb;
  if (!fromCustom) els.customMB.value = mb;
  refreshControls();
}
function setMode(m) {
  mode = m;
  els.modeRes.setAttribute("aria-pressed", String(m === "res"));
  els.modeSize.setAttribute("aria-pressed", String(m === "size"));
  els.heightField.classList.toggle("hidden", m !== "res");
  els.sizeField.classList.toggle("hidden", m !== "size");
  els.crfField.classList.toggle("hidden", m !== "res");
  refreshControls();
}
let updateTagShown = "";
function verNewer(latest, current) {
  const parts = (v) => String(v).split(".").slice(0, 3).map((s) => {
    const m = String(s).match(/^\d+/);
    return m ? parseInt(m[0], 10) : 0;
  });
  const a = parts(latest), b = parts(current);
  while (a.length < 3) a.push(0);
  while (b.length < 3) b.push(0);
  for (let i = 0; i < 3; i++) {
    if (a[i] !== b[i]) return a[i] > b[i];
  }
  return false;
}
function renderUpdate() {
  const d = t();
  if (!updateTagShown) { els.updateBanner.classList.add("hidden"); return; }
  els.updateText.textContent = d.updateAvailable(updateTagShown);
  els.updateLink.textContent = d.updateGet;
  els.updateBanner.classList.remove("hidden");
}
function checkUpdate() {
  let dismissedTag = "";
  try { dismissedTag = localStorage.getItem("vd-update-dismissed") || ""; } catch (e) {}
  fetch("https://api.github.com/repos/m00n-armando/v-downscale/releases/latest", { headers: { Accept: "application/vnd.github+json" } })
    .then((r) => (r.ok ? r.json() : null))
    .then((j) => {
      if (!j || !j.tag_name) return;
      const tag = String(j.tag_name).replace(/^v/, "");
      if (tag !== dismissedTag && verNewer(tag, APP_VERSION)) {
        updateTagShown = tag;
        renderUpdate();
      }
    })
    .catch(() => {});
}
els.updateClose.addEventListener("click", () => {
  try { localStorage.setItem("vd-update-dismissed", updateTagShown); } catch (e) {}
  els.updateBanner.classList.add("hidden");
});
function applyLang(save) {
  const d = t();
  document.documentElement.lang = lang;
  document.title = d.title;
  els.langId.setAttribute("aria-pressed", String(lang === "id"));
  els.langEn.setAttribute("aria-pressed", String(lang === "en"));
  document.querySelectorAll("[data-i18n]").forEach((el) => {
    const k = el.dataset.i18n;
    if (typeof d[k] === "string") el.textContent = d[k];
  });
  document.querySelectorAll("[data-i18n-aria]").forEach((el) => {
    const k = el.dataset.i18nAria;
    if (typeof d[k] === "string") el.setAttribute("aria-label", d[k]);
  });
  if (file && !meta) els.mRes.textContent = d.reading;
  renderHealth(); renderUpdate();
  renderEta();
  refreshControls();
  if (save) { try { localStorage.setItem("vd-lang", lang); } catch (e) {} }
}
els.langId.addEventListener("click", () => { lang = "id"; applyLang(true); });
els.langEn.addEventListener("click", () => { lang = "en"; applyLang(true); });
if (els.donateBtn && els.donateDialog) {
  els.donateBtn.addEventListener("click", () => els.donateDialog.showModal());
  els.donateClose.addEventListener("click", () => els.donateDialog.close());
  els.donateDialog.addEventListener("click", (e) => { if (e.target === els.donateDialog) els.donateDialog.close(); });
}
els.presets.forEach((b) => b.addEventListener("click", () => pickPreset(+b.dataset.h, false)));
els.customH.addEventListener("change", () => {
  const v = parseInt(els.customH.value, 10);
  if (Number.isFinite(v)) pickPreset(v, true);
});
els.sizePresets.forEach((b) => b.addEventListener("click", () => pickSize(+b.dataset.mb, false)));
els.customMB.addEventListener("change", () => {
  const v = parseFloat(els.customMB.value);
  if (Number.isFinite(v)) pickSize(v, true);
});
els.modeRes.addEventListener("click", () => setMode("res"));
els.modeSize.addEventListener("click", () => setMode("size"));
["crf", "speed", "fps", "playbackSpeed"].forEach((id) => $(id).addEventListener("input", refreshControls));
function loadFile(f) {
  const d = t();
  showError("");
  hideResult();
  const okExt = /\.(mp4|mov|mkv|webm|avi|m4v)$/i.test(f ? f.name : "");
  if (!f || !(f.type.startsWith("video/") || okExt)) {
    showError(d.notVideo);
    return;
  }
  file = f; meta = null;
  if (objectUrl) URL.revokeObjectURL(objectUrl);
  objectUrl = URL.createObjectURL(f);
  els.preview.src = objectUrl;
  els.empty.classList.add("hidden");
  els.stage.classList.remove("hidden");
  els.fileActions.classList.remove("hidden");
  els.mName.textContent = f.name;
  els.mSize.textContent = fmtBytes(f.size);
  els.mRes.textContent = d.reading; els.mDur.textContent = "-";
  refreshControls();
}
els.preview.addEventListener("loadedmetadata", () => {
  const v = els.preview;
  meta = { w: v.videoWidth, h: v.videoHeight, dur: v.duration };
  v.width = v.videoWidth; v.height = v.videoHeight;
  els.mRes.textContent = v.videoWidth + " x " + v.videoHeight;
  els.mDur.textContent = fmtDur(v.duration);
  const usable = els.presets.map((b) => +b.dataset.h).filter((h) => h < v.videoHeight);
  targetH = usable.includes(720) ? 720 : (usable.length ? usable[usable.length - 1] : Math.max(120, v.videoHeight - 2));
  els.customH.value = targetH;
  refreshControls();
});
els.fileInput.addEventListener("change", () => { loadFile(els.fileInput.files[0]); els.fileInput.value = ""; });
["dragenter", "dragover"].forEach((ev) => els.dropzone.addEventListener(ev, (e) => { e.preventDefault(); els.dropzone.classList.add("drag"); }));
["dragleave", "drop"].forEach((ev) => els.dropzone.addEventListener(ev, (e) => { e.preventDefault(); els.dropzone.classList.remove("drag"); }));
els.dropzone.addEventListener("drop", (e) => loadFile(e.dataTransfer.files[0]));
document.addEventListener("dragover", (e) => e.preventDefault());
document.addEventListener("drop", (e) => e.preventDefault());
function clearFile() {
  stopPolling();
  file = null; meta = null;
  if (objectUrl) URL.revokeObjectURL(objectUrl);
  els.preview.removeAttribute("src"); els.preview.load();
  els.empty.classList.remove("hidden");
  els.stage.classList.add("hidden");
  els.fileActions.classList.add("hidden");
  els.mName.textContent = els.mRes.textContent = els.mDur.textContent = els.mSize.textContent = "-";
  hideResult(); showError(""); refreshControls();
}
els.clearBtn.addEventListener("click", clearFile);
els.againBtn.addEventListener("click", clearFile);
function hideResult() {
  els.result.classList.add("hidden");
  els.rTargetRow.classList.add("hidden");
  els.resultPreview.removeAttribute("src"); els.resultPreview.load();
}
function stopPolling() {
  if (pollTimer) { clearInterval(pollTimer); pollTimer = null; }
}
async function pollJob() {
  const d = t();
  try {
    const r = await fetch("/api/jobs/" + jobId);
    if (!r.ok) throw new Error(d.jobStatusError);
    const j = await r.json();
    if (j.status === "encoding") {
      const isSize = j.params && j.params.mode === "size";
      const label = isSize ? d.statusSize : d.statusRes;
      let etaPct = j.progress;
      let etaKey = "server:res";
      if (isSize) {
        const span = 100 / 3;
        const attempt = Math.min(2, Math.floor(j.progress / span));
        etaKey = "server:size:" + attempt;
        etaPct = Math.min(100, Math.max(0, (j.progress - attempt * span) * 3));
      }
      setProgress(j.progress, label, { eta: true, etaKey, etaPct });
      return;
    }
    stopPolling(); els.progressWrap.classList.add("hidden");
    if (j.status === "done") {
      const om = j.output_meta || {};
      const isSize = j.params && j.params.mode === "size";
      els.rRes.textContent = om.width ? (om.width + " x " + om.height) : outDims(+j.params.height);
      els.rSize.textContent = fmtBytes(j.output_size);
      els.rSave.textContent = j.input_size ? d.smallerPct(Math.max(0, Math.round((1 - j.output_size / j.input_size) * 100))) : "-";
      els.rTargetRow.classList.toggle("hidden", !isSize);
      if (isSize) els.rTarget.textContent = "max " + fmtMb(j.params.target_mb) + " MB";
      els.downloadBtn.href = "/api/jobs/" + j.id + "/download";
      els.downloadBtn.setAttribute("download", j.output_name);
      els.resultPreview.src = "/api/jobs/" + j.id + "/download?inline=1";
      els.result.classList.remove("hidden");
      els.result.scrollIntoView({ behavior: "smooth", block: "nearest" });
    } else if (j.status === "cancelled") {
      showError(d.cancelled);
    } else {
      showError(j.error || d.downscaleFailed);
    }
    jobId = null; refreshControls();
  } catch (e) { /* server busy, retry on the next tick */ }
}
async function loadFFmpeg() {
  if (ffInst) return ffInst;
  if (!ffPromise) {
    ffPromise = (async () => {
      const [{ FFmpeg }, { fetchFile }] = await Promise.all([
        import("@ffmpeg/ffmpeg"),
        import("@ffmpeg/util")
      ]);
      const ff = new FFmpeg();
      ff._fetchFile = fetchFile;
      await ff.load({ coreURL: "/vendor/core/ffmpeg-core.js", wasmURL: "/vendor/core/ffmpeg-core.wasm" });
      ffInst = ff;
      return ff;
    })();
  }
  return ffPromise;
}
function heightLadderBelow(h) {
  return [2160, 1440, 1080, 720, 480, 360, 270, 180, 144].filter((x) => x < h);
}
function pickHeight(kbps) {
  const ladder = heightLadderBelow(meta.h);
  for (const h of ladder) {
    const w = even(meta.w * h / meta.h);
    if (kbps * 1000 / (w * h * 30) >= 0.06) return h;
  }
  return ladder.length ? ladder[ladder.length - 1] : 144;
}
function atempoChain(spd) {
  const parts = [];
  let s = spd;
  while (s > 2) { parts.push("atempo=2.0"); s /= 2; }
  while (s < 0.5) { parts.push("atempo=0.5"); s /= 0.5; }
  parts.push("atempo=" + s.toFixed(4));
  return parts.join(",");
}
async function encodeInBrowser() {
  const d = t();
  showError(""); hideResult(); cancelled = false;
  els.progressWrap.classList.remove("hidden");
  jobActive = true;
  refreshControls();
  const dot = file.name.lastIndexOf(".");
  const inName = "input" + (dot > 0 ? file.name.slice(dot) : ".mp4");
  const outName = "output.mp4";
  let usedH = targetH, outSize = 0, outUrl = null;
  try {
    setProgress(2, d.loadingEngine);
    const ff = await loadFFmpeg();
    if (cancelled) throw new Error("cancelled");
    for (const n of [inName, outName]) { try { await ff.deleteFile(n); } catch (e) {} }
    await ff.writeFile(inName, await ff._fetchFile(file));
    if (cancelled) throw new Error("cancelled");
    if (!ff._progBound) {
      ff._progBound = true;
      ff.on("progress", ({ progress }) => {
        if (!cancelled) setProgress(Math.round(progress * 100), mode === "size" ? t().statusSize : t().statusRes, { eta: true, etaKey: wasmPassKey });
      });
    }
    const targetBytes = Math.round(targetMB * 1000000);
    let kbps = 0;
    const spd = parseFloat(els.playback.value) || 1;
    const durEff = meta.dur > 0 ? meta.dur / spd : 0;
    if (mode === "size") {
      kbps = durEff > 0 ? Math.max(30, Math.round(targetBytes * 8 * 0.94 / durEff / 1000) - 128) : 1000;
      usedH = pickHeight(kbps);
    }
    const attempts = mode === "size" ? 3 : 1;
    for (let attempt = 0; attempt < attempts; attempt++) {
      if (cancelled) throw new Error("cancelled");
      wasmPassKey = "wasm:" + mode + ":" + attempt;
      setProgress(0, mode === "size" ? d.statusSize : d.statusRes, { eta: true, etaKey: wasmPassKey });
      const parts = [];
      const fpsCap = els.fps.value !== "0" ? parseInt(els.fps.value) : 0;
      if (spd === 1) {
        if (fpsCap) parts.push("fps=" + fpsCap);
        parts.push("scale=-2:" + usedH, "format=yuv420p");
      } else if (spd > 1) {
        parts.push("scale=-2:" + usedH, "setpts=PTS/" + spd);
        if (fpsCap) parts.push("fps=" + fpsCap);
        parts.push("format=yuv420p");
      } else {
        const base = fpsCap || 30;
        const interp = Math.max(base, Math.min(240, Math.round(base / spd)));
        parts.push("scale=-2:" + usedH, "setpts=PTS/" + spd, "minterpolate=fps=" + interp + ":mi_mode=mci:mc_mode=aobmc:me_mode=bidir:vsbmc=1", "format=yuv420p");
      }
      const args = ["-i", inName, "-vf", parts.join(","), "-c:v", "libx264", "-preset", els.speed.value];
      if (mode === "size") args.push("-b:v", kbps + "k", "-maxrate", kbps + "k", "-bufsize", (Math.max(60, kbps * 2)) + "k");
      else args.push("-crf", els.crf.value);
      args.push("-c:a", "aac", "-b:a", "128k");
      if (spd !== 1) args.push("-af", atempoChain(spd));
      args.push("-movflags", "+faststart", outName);
      const code = await ff.exec(args);
      if (code !== 0 && code !== undefined) throw new Error("ffmpeg exit " + code);
      if (cancelled) throw new Error("cancelled");
      const data = await ff.readFile(outName);
      outSize = data.byteLength;
      if (mode === "size" && outSize > targetBytes && attempt < attempts - 1) {
        const ratio = targetBytes / outSize;
        kbps = Math.max(30, Math.round(kbps * ratio * 0.97));
        if (ratio < 0.65) {
          const lower = heightLadderBelow(usedH);
          if (lower.length) usedH = lower[0];
        }
        try { await ff.deleteFile(outName); } catch (e) {}
        continue;
      }
      outUrl = URL.createObjectURL(new Blob([data], { type: "video/mp4" }));
      break;
    }
    if (!outUrl) throw new Error("over-target");
    const stem = file.name.replace(/\.[^.]+$/, "");
    els.rRes.textContent = outDims(usedH);
    els.rSize.textContent = fmtBytes(outSize);
    els.rSave.textContent = d.smallerPct(Math.max(0, Math.round((1 - outSize / file.size) * 100)));
    els.rTargetRow.classList.toggle("hidden", mode !== "size");
    if (mode === "size") els.rTarget.textContent = "max " + fmtMb(targetMB) + " MB";
    els.downloadBtn.href = outUrl;
    els.downloadBtn.setAttribute("download", stem + (mode === "size" ? ("-max" + fmtMb(targetMB) + "MB.mp4") : ("-" + usedH + "p.mp4")));
    els.resultPreview.src = outUrl;
    els.result.classList.remove("hidden");
    els.result.scrollIntoView({ behavior: "smooth", block: "nearest" });
    for (const n of [inName, outName]) { try { await ff.deleteFile(n); } catch (e) {} }
  } catch (e) {
    if (!cancelled) showError(e && e.message === "over-target" ? d.wasmOver : d.wasmFailed);
  } finally {
    jobActive = false;
    els.progressWrap.classList.add("hidden");
    refreshControls();
  }
}
els.encodeBtn.addEventListener("click", () => {
  if (!file || !meta) return;
  if (webMode) { encodeInBrowser(); return; }
  const d = t();
  showError(""); hideResult(); cancelled = false;
  els.progressWrap.classList.remove("hidden");
  setProgress(0, d.uploadingLong);
  els.encodeBtn.disabled = true;
  const qs = new URLSearchParams({
    name: file.name, height: String(targetH), crf: els.crf.value,
    preset: els.speed.value, fps: els.fps.value, speed: els.playback.value,
    mode: mode, target_mb: String(targetMB)
  });
  xhr = new XMLHttpRequest();
  xhr.open("POST", "/api/jobs?" + qs);
  xhr.setRequestHeader("Content-Type", file.type || "application/octet-stream");
  xhr.upload.addEventListener("progress", (e) => {
    if (e.lengthComputable) setProgress(e.loaded / e.total * 30, d.uploadingLong);
  });
  xhr.addEventListener("load", () => {
    const resp = xhr.responseText, status = xhr.status;
    xhr = null;
    let j = {};
    try { j = JSON.parse(resp); } catch (e) { j = {}; }
    if (status < 200 || status >= 300) {
      els.progressWrap.classList.add("hidden");
      showError(j.error || d.serverRejected);
      refreshControls(); return;
    }
    jobId = j.id;
    setProgress(0, mode === "size" ? d.statusSize : d.statusRes, { eta: true, etaKey: "server:" + mode + ":0" });
    pollTimer = setInterval(pollJob, 700);
    pollJob();
    refreshControls();
  });
  xhr.addEventListener("error", () => {
    xhr = null; els.progressWrap.classList.add("hidden");
    if (!cancelled) showError(d.connDropped);
    refreshControls();
  });
  xhr.addEventListener("abort", () => { xhr = null; });
  xhr.send(file);
});
els.cancelBtn.addEventListener("click", async () => {
  cancelled = true;
  if (xhr) xhr.abort();
  if (ffInst) { try { ffInst.terminate(); } catch (e) {} ffInst = null; ffPromise = null; }
  jobActive = false;
  if (jobId) { try { await fetch("/api/jobs/" + jobId, { method: "DELETE" }); } catch (e) {} }
  stopPolling(); jobId = null;
  els.progressWrap.classList.add("hidden");
  showError(t().cancelled);
  refreshControls();
});
// Keep a session stream open (local app only): the server watches it and stops
// itself shortly after the last page goes away, so closing the browser closes the app.
function startSession() {
  if ("EventSource" in window) {
    const session = new EventSource("/api/session");
    session.onerror = () => {};
  }
}
fetch("/api/health").then(async (r) => {
  if (r.status === 404) {
    // Static web hosting has no local /api encoder. Web mode encodes
    // in the browser with ffmpeg.wasm instead, see encodeInBrowser().
    webMode = true;
    healthState = { kind: "web", version: "" };
    renderHealth();
    refreshControls();
    return;
  }
  const h = await r.json();
  if (h.ffmpeg_ok) {
    healthState = { kind: "ready", version: h.ffmpeg ? h.ffmpeg.replace("ffmpeg version ", "v") : "" };
    startSession();
  } else {
    healthState = { kind: "notfound", version: "" };
    showError(t().ffmpegMissing);
  }
  renderHealth();
}).catch(() => {
  if (!webMode) {
    healthState = { kind: "noserver", version: "" };
    renderHealth();
  }
});
applyLang(false);
checkUpdate();