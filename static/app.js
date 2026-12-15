"use strict";
const $ = (id) => document.getElementById(id);
const els = {
  health: $("health"), dropzone: $("dropzone"), empty: $("emptyState"), stage: $("fileStage"),
  preview: $("preview"), fileInput: $("fileInput"), fileActions: $("fileActions"),
  clearBtn: $("clearBtn"), mName: $("mName"), mRes: $("mRes"), mDur: $("mDur"), mSize: $("mSize"),
  modeRes: $("modeRes"), modeSize: $("modeSize"),
  heightField: $("heightField"), sizeField: $("sizeField"), crfField: $("crfField"),
  presets: [...document.querySelectorAll("#presets button")], customH: $("customH"),
  targetHint: $("targetHint"),
  sizePresets: [...document.querySelectorAll("#sizePresets button")], customMB: $("customMB"),
  sizeHint: $("sizeHint"),
  crf: $("crf"), crfVal: $("crfVal"), crfHint: $("crfHint"),
  speed: $("speed"), fps: $("fps"), summary: $("summary"), encodeBtn: $("encodeBtn"),
  progressWrap: $("progressWrap"), progressLabel: $("progressLabel"),
  progressPct: $("progressPct"), progressBar: $("progressBar"), progressFill: $("progressFill"),
  cancelBtn: $("cancelBtn"), errorBox: $("errorBox"), result: $("result"),
  resultPreview: $("resultPreview"), rRes: $("rRes"), rSize: $("rSize"), rSave: $("rSave"),
  rTargetRow: $("rTargetRow"), rTarget: $("rTarget"),
  downloadBtn: $("downloadBtn"), againBtn: $("againBtn")
};
let file = null, meta = null, objectUrl = null, targetH = 720, targetMB = 25, mode = "res";
let jobId = null, pollTimer = null, xhr = null, cancelled = false;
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
function setProgress(pct, label) {
  const p = Math.max(0, Math.min(100, Math.round(pct)));
  els.progressFill.style.width = p + "%";
  els.progressPct.textContent = p + "%";
  els.progressBar.setAttribute("aria-valuenow", String(p));
  if (label) els.progressLabel.textContent = label;
}
function refreshControls() {
  const has = !!meta;
  const busy = !!pollTimer;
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
  const resValid = has && targetH >= 120 && targetH <= 4320 && targetH < meta.h;
  const sizeValid = has && Number.isFinite(targetMB) && targetMB >= 0.5 && targetMB <= 8192 &&
    file && file.size > targetMB * 1000000;
  const valid = mode === "size" ? sizeValid : resValid;
  els.encodeBtn.disabled = !valid || busy;
  if (has && mode === "size") {
    if (file.size <= targetMB * 1000000) {
      els.sizeHint.textContent = "The original file is already under this target, so it does not need shrinking.";
    } else if (meta.dur > 0) {
      const vkbps = Math.max(0, Math.round(targetMB * 1000000 * 8 * 0.94 / meta.dur / 1000) - 128);
      els.sizeHint.textContent = "Estimated video bitrate about " + vkbps + " kbps. Resolution adapts to that bitrate automatically.";
    } else {
      els.sizeHint.textContent = "Resolution adapts automatically to the duration and the target size.";
    }
  } else {
    els.sizeHint.textContent = "Pick a video first, then choose a maximum size.";
  }
  if (has) {
    els.targetHint.textContent = resValid
      ? "A " + targetH + "px target gives " + outDims(targetH) + " from the original " + meta.w + " x " + meta.h + "."
      : "The target must be below " + meta.h + "px (this video's original height).";
  } else {
    els.targetHint.textContent = "Pick a video first to see which presets are enabled.";
  }
  els.summary.textContent = has
    ? (mode === "size"
      ? (meta.w + " x " + meta.h + " (" + fmtBytes(file.size) + ") -> max " + fmtMb(targetMB) + " MB, bitrate and resolution adapt automatically")
      : (meta.w + " x " + meta.h + " (" + fmtBytes(file.size) + ") -> target " + targetH + "px, result " + outDims(targetH)))
    : "No video selected yet.";
  const crf = +els.crf.value;
  els.crfVal.textContent = crf;
  els.crfHint.textContent = crf < 20
    ? "Low CRF: larger file, detail almost identical to the original."
    : (crf <= 26 ? "CRF balanced between file size and visible detail."
      : "High CRF: much smaller file, detail starts to drop noticeably.");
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
["crf", "speed", "fps"].forEach((id) => $(id).addEventListener("input", refreshControls));
function loadFile(f) {
  showError("");
  hideResult();
  const okExt = /\.(mp4|mov|mkv|webm|avi|m4v)$/i.test(f ? f.name : "");
  if (!f || !(f.type.startsWith("video/") || okExt)) {
    showError("That file is not a readable video. Choose an mp4, mov, mkv, webm, avi, or m4v file.");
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
  els.mRes.textContent = "reading..."; els.mDur.textContent = "-";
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
  try {
    const r = await fetch("/api/jobs/" + jobId);
    if (!r.ok) throw new Error("Could not read the job status.");
    const j = await r.json();
    if (j.status === "encoding") {
      const label = j.params && j.params.mode === "size" ? "Shrinking to the target size..." : "Shrinking the video...";
      setProgress(j.progress, label);
      return;
    }
    stopPolling(); els.progressWrap.classList.add("hidden");
    if (j.status === "done") {
      const om = j.output_meta || {};
      const isSize = j.params && j.params.mode === "size";
      els.rRes.textContent = om.width ? (om.width + " x " + om.height) : outDims(+j.params.height);
      els.rSize.textContent = fmtBytes(j.output_size);
      els.rSave.textContent = j.input_size ? (Math.max(0, Math.round((1 - j.output_size / j.input_size) * 100)) + "% smaller") : "-";
      els.rTargetRow.classList.toggle("hidden", !isSize);
      if (isSize) els.rTarget.textContent = "max " + fmtMb(j.params.target_mb) + " MB";
      els.downloadBtn.href = "/api/jobs/" + j.id + "/download";
      els.downloadBtn.setAttribute("download", j.output_name);
      els.resultPreview.src = "/api/jobs/" + j.id + "/download";
      els.result.classList.remove("hidden");
      els.result.scrollIntoView({ behavior: "smooth", block: "nearest" });
    } else if (j.status === "cancelled") {
      showError("Cancelled. Your original file was not changed.");
    } else {
      showError(j.error || "Downscale failed.");
    }
    jobId = null; refreshControls();
  } catch (e) { /* server busy, retry on the next tick */ }
}
els.encodeBtn.addEventListener("click", () => {
  if (!file || !meta) return;
  showError(""); hideResult(); cancelled = false;
  els.progressWrap.classList.remove("hidden");
  setProgress(0, "Uploading the file to the local server...");
  els.encodeBtn.disabled = true;
  const qs = new URLSearchParams({
    name: file.name, height: String(targetH), crf: els.crf.value,
    preset: els.speed.value, fps: els.fps.value,
    mode: mode, target_mb: String(targetMB)
  });
  xhr = new XMLHttpRequest();
  xhr.open("POST", "/api/jobs?" + qs);
  xhr.setRequestHeader("Content-Type", file.type || "application/octet-stream");
  xhr.upload.addEventListener("progress", (e) => {
    if (e.lengthComputable) setProgress(e.loaded / e.total * 30, "Uploading the file to the local server...");
  });
  xhr.addEventListener("load", () => {
    const resp = xhr.responseText, status = xhr.status;
    xhr = null;
    let j = {};
    try { j = JSON.parse(resp); } catch (e) { j = {}; }
    if (status < 200 || status >= 300) {
      els.progressWrap.classList.add("hidden");
      showError(j.error || "The server rejected this file.");
      refreshControls(); return;
    }
    jobId = j.id;
    setProgress(0, mode === "size" ? "Shrinking to the target size..." : "Shrinking the video...");
    pollTimer = setInterval(pollJob, 700);
    pollJob();
    refreshControls();
  });
  xhr.addEventListener("error", () => {
    xhr = null; els.progressWrap.classList.add("hidden");
    if (!cancelled) showError("Connection to the local server dropped. Make sure app.py is still running, then try again.");
    refreshControls();
  });
  xhr.addEventListener("abort", () => { xhr = null; });
  xhr.send(file);
});
els.cancelBtn.addEventListener("click", async () => {
  cancelled = true;
  if (xhr) xhr.abort();
  if (jobId) { try { await fetch("/api/jobs/" + jobId, { method: "DELETE" }); } catch (e) {} }
  stopPolling(); jobId = null;
  els.progressWrap.classList.add("hidden");
  showError("Cancelled. Your original file was not changed.");
  refreshControls();
});
// Keep a session stream open: the server watches it and stops itself
// shortly after the last page goes away, so closing the browser closes the app.
if ("EventSource" in window) {
  const session = new EventSource("/api/session");
  session.onerror = () => {};
}
fetch("/api/health").then((r) => r.json()).then((h) => {
  if (h.ffmpeg_ok) {
    els.health.textContent = h.ffmpeg ? ("ffmpeg ready: " + h.ffmpeg.replace("ffmpeg version ", "v")) : "ffmpeg ready";
  } else {
    els.health.textContent = "ffmpeg not found";
    els.health.classList.add("bad");
    showError("ffmpeg was not found on this computer. Install ffmpeg, add it to PATH, then restart the app with start.bat.");
  }
}).catch(() => {
  els.health.textContent = "server not responding";
  els.health.classList.add("bad");
});
refreshControls();
