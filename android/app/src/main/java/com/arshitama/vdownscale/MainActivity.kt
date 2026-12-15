package com.arshitama.vdownscale

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

private const val APP_VERSION_LABEL = "v1.1.1"
private fun fmtVerParts(v: String): List<Int> {
    val parts = v.split(".").take(3).map { seg -> seg.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
    return parts + List(3 - parts.size) { 0 }
}

private fun isNewerVersion(latest: String, current: String): Boolean {
    val a = fmtVerParts(latest)
    val b = fmtVerParts(current)
    for (i in 0..2) {
        if (a[i] != b[i]) return a[i] > b[i]
    }
    return false
}

private fun fetchLatestTag(): String? {
    return try {
        val conn = (URL("https://api.github.com/repos/m00n-armando/v-downscale/releases/latest").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5000
            readTimeout = 5000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "V-downscale-Android")
        }
        val code = conn.responseCode
        val text = if (code in 200..299) conn.inputStream.bufferedReader().readText() else ""
        conn.disconnect()
        val marker = "\"tag_name\""
        val idx = text.indexOf(marker)
        if (idx < 0) null else {
            val colon = text.indexOf(':', idx + marker.length)
            val q1 = if (colon >= 0) text.indexOf('"', colon) else -1
            val q2 = if (q1 >= 0) text.indexOf('"', q1 + 1) else -1
            if (q1 >= 0 && q2 > q1) text.substring(q1 + 1, q2).removePrefix("v") else null
        }
    } catch (t: Throwable) {
        null
    }
}

private const val URL_SAWERIA = "https://saweria.co/ArshitamaStudio"
private const val URL_PAYPAL = "https://paypal.me/arshitama"
private const val URL_KOFI = "https://ko-fi.com/G2G11Q9BK2"
private const val URL_DANA = "https://m.dana.id/n/link/minta?full_url=https://qr.dana.id/v1/281012012020081361332203"
private const val URL_FEEDBACK_MAIL = "mailto:arshitama.studio@gmail.com"
private const val URL_WHATSAPP = "https://wa.me/6288231650450"

private data class UiStrings(
    val pickVideo: String,
    val changeVideo: String,
    val removeVideo: String,
    val sourceTitle: String,
    val noVideo: String,
    val settingsTitle: String,
    val modeRes: String,
    val modeSize: String,
    val targetHeight: String,
    val customHeight: String,
    val quality: String,
    val qualityLow: String,
    val qualityMid: String,
    val qualityHigh: String,
    val fps: String,
    val fpsNone: String,
    val playback: String,
    val updateAvailable: String,
    val updateGet: String,
    val targetSize: String,
    val customMb: String,
    val startDownscale: String,
    val cancel: String,
    val saveAs: String,
    val share: String,
    val downscaleAnother: String,
    val resultTitle: String,
    val progressRes: String,
    val progressSize: String,
    val donateBtn: String,
    val donateTitle: String,
    val close: String,
    val supportText: String,
    val feedbackText: String,
    val footer: String,
    val alreadyUnder: String,
    val targetMiss: String,
    val genericError: String,
    val encodeCancelled: String,
    val outputRes: String,
    val outputSize: String,
    val etaPending: String,
    val eta: (String) -> String,
    val sizeHintOk: (Int, String) -> String,
    val sizeHintLow: (String) -> String,
    val summaryNone: String,
    val summaryRes: (String, Int, String) -> String,
    val summarySize: (String, String) -> String,
    val smallerPct: (Int) -> String,
    val targetRowText: (String) -> String
)

private val STR_EN = UiStrings(
    pickVideo = "Choose video",
    changeVideo = "Change video",
    removeVideo = "Remove",
    sourceTitle = "Source video",
    noVideo = "No video selected yet. Choose a file to see its details here.",
    settingsTitle = "Downscale settings",
    modeRes = "Lower resolution",
    modeSize = "Hit a target size",
    targetHeight = "Target height",
    customHeight = "Custom height (px)",
    quality = "Quality",
    qualityLow = "More detail, larger file.",
    qualityMid = "Balanced detail and size.",
    qualityHigh = "Smaller file, softer detail.",
    fps = "Frame rate",
    fpsNone = "As source",
            playback = "Playback speed",
            updateAvailable = "Version %s is available.",
            updateGet = "Download the update",
    targetSize = "Target size",
    customMb = "Custom size (MB)",
    startDownscale = "Start downscale",
    cancel = "Cancel",
    saveAs = "Save as",
    share = "Share",
    downscaleAnother = "Downscale another video",
    resultTitle = "Result",
    progressRes = "Shrinking the video...",
    progressSize = "Shrinking to the target size...",
    donateBtn = "Donate",
    donateTitle = "Support this project",
    close = "Close",
    supportText = "Support this project:",
    feedbackText = "Feedback:",
    footer = "Your files never leave your device. Output is always mp4 (H.264 + AAC). V-downscale v1.1.1. \u00A9 2026 Arshitama Digital Studio.",
    alreadyUnder = "This file is already under the target. Lower the target or choose another video.",
    targetMiss = "The target size could not be reached after 3 attempts. Try a larger target.",
    genericError = "Something went wrong while encoding. Try another file or a lower target height.",
    encodeCancelled = "Encoding cancelled.",
    outputRes = "Output resolution",
    outputSize = "Output size",
    etaPending = "Estimating remaining time...",
    eta = { v -> "Estimated remaining ~" + v },
    sizeHintOk = { kbps, t -> "About " + kbps + " kbps video to stay under " + t + ". Resolution adjusts automatically." },
    sizeHintLow = { t -> "This file is already under " + t + ", so it does not need shrinking." },
    summaryNone = "No video selected yet.",
    summaryRes = { src, h, outLabel -> src + " -> target " + h + "px, output " + outLabel },
    summarySize = { src, t -> src + " -> max " + t },
    smallerPct = { p -> p.toString() + "% smaller" },
    targetRowText = { t -> "Target: max " + t }
)

private val STR_ID = UiStrings(
    pickVideo = "Pilih video",
    changeVideo = "Ganti video",
    removeVideo = "Hapus",
    sourceTitle = "Video sumber",
    noVideo = "Belum ada video dipilih. Pilih file untuk melihat detailnya di sini.",
    settingsTitle = "Pengaturan downscale",
    modeRes = "Turunkan resolusi",
    modeSize = "Capai ukuran target",
    targetHeight = "Tinggi target",
    customHeight = "Tinggi khusus (px)",
    quality = "Kualitas",
    qualityLow = "Detail lebih banyak, file lebih besar.",
    qualityMid = "Seimbang antara detail dan ukuran.",
    qualityHigh = "File lebih kecil, detail lebih lembut.",
    fps = "Frame rate",
    fpsNone = "Ikuti sumber",
            playback = "Kecepatan putar",
            updateAvailable = "Versi %s sudah tersedia.",
            updateGet = "Unduh update",
    targetSize = "Ukuran target",
    customMb = "Ukuran khusus (MB)",
    startDownscale = "Mulai downscale",
    cancel = "Batal",
    saveAs = "Simpan sebagai",
    share = "Bagikan",
    downscaleAnother = "Downscale video lain",
    resultTitle = "Hasil",
    progressRes = "Mengecilkan video...",
    progressSize = "Mengecilkan ke ukuran target...",
    donateBtn = "Donasi",
    donateTitle = "Dukung proyek ini",
    close = "Tutup",
    supportText = "Dukung proyek ini:",
    feedbackText = "Feedback:",
    footer = "Filemu tidak pernah meninggalkan perangkatmu. Hasil selalu mp4 (H.264 + AAC). V-downscale v1.1.1. \u00A9 2026 Arshitama Digital Studio.",
    alreadyUnder = "File ini sudah di bawah target. Turunkan target atau pilih video lain.",
    targetMiss = "Ukuran target tidak tercapai setelah 3 percobaan. Coba target yang lebih besar.",
    genericError = "Terjadi kesalahan saat encoding. Coba file lain atau turunkan tinggi target.",
    encodeCancelled = "Encoding dibatalkan.",
    outputRes = "Resolusi hasil",
    outputSize = "Ukuran hasil",
    etaPending = "Menghitung perkiraan waktu...",
    eta = { v -> "Perkiraan sisa waktu ~" + v },
    sizeHintOk = { kbps, t -> "Sekitar " + kbps + " kbps video agar di bawah " + t + ". Resolusi menyesuaikan otomatis." },
    sizeHintLow = { t -> "File ini sudah di bawah " + t + ", jadi tidak perlu dikecilkan." },
    summaryNone = "Belum ada video dipilih.",
    summaryRes = { src, h, outLabel -> src + " -> target " + h + "px, hasil " + outLabel },
    summarySize = { src, t -> src + " -> maks " + t },
    smallerPct = { p -> p.toString() + "% lebih kecil" },
    targetRowText = { t -> "Target: maks " + t }
)

private fun fmtMb(bytes: Long): String {
    val mb = bytes.toDouble() / 1_000_000.0
    return String.format(Locale.US, "%.1f MB", mb)
}

private fun fmtMbLabel(mb: Double): String {
    return if (mb == mb.toLong().toDouble()) mb.toLong().toString() + " MB" else String.format(Locale.US, "%.1f MB", mb)
}

private fun fmtDuration(us: Long): String {
    val totalSec = (us / 1_000_000L).coerceAtLeast(0L)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s) else String.format(Locale.US, "%d:%02d", m, s)
}

private fun fmtEtaDuration(sec: Double): String {
    val total = sec.roundToInt().coerceAtLeast(0)
    return when {
        total < 60 -> total.toString() + "s"
        total < 3600 -> (total / 60).toString() + "m " + (total % 60).toString() + "s"
        else -> (total / 3600).toString() + "h " + ((total % 3600) / 60).toString() + "m"
    }
}

private fun queryDisplayName(context: Context, uri: Uri): String {
    var name: String? = null
    try {
        val cursor = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        cursor?.use {
            if (it.moveToFirst()) {
                val idx = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) name = it.getString(idx)
            }
        }
    } catch (t: Throwable) {
        // ignore, fall back below
    }
    return name ?: ("video_" + System.currentTimeMillis() + ".mp4")
}

private fun copyInputToCache(context: Context, uri: Uri): File {
    val rawName = queryDisplayName(context, uri)
    val safeName = rawName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "input.mp4" }
    val outFile = File(context.cacheDir, "input_" + safeName)
    if (outFile.exists()) outFile.delete()
    val inputStream = context.contentResolver.openInputStream(uri) ?: throw IllegalStateException("cannot open input")
    inputStream.use { input ->
        outFile.outputStream().use { output ->
            input.copyTo(output)
        }
    }
    return outFile
}

private fun openUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    context.startActivity(intent)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            VDownscaleTheme {
                VDownscaleApp()
            }
        }
    }
}

@Composable
private fun VDownscaleTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val scheme = if (dark) {
        darkColorScheme(
            primary = Color(0xFF9A3412),
            onPrimary = Color.White,
            background = Color(0xFF1C1917),
            onBackground = Color(0xFFF5F5F4),
            surface = Color(0xFF292524),
            onSurface = Color(0xFFF5F5F4),
            surfaceVariant = Color(0xFF44403C),
            onSurfaceVariant = Color(0xFFD6D3D1),
            outline = Color(0xFF57534E),
            error = Color(0xFFFCA5A5)
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF9A3412),
            onPrimary = Color.White,
            background = Color(0xFFFAF9F7),
            onBackground = Color(0xFF1C1917),
            surface = Color.White,
            onSurface = Color(0xFF1C1917),
            surfaceVariant = Color(0xFFF5F5F4),
            onSurfaceVariant = Color(0xFF57534E),
            outline = Color(0xFFE7E5E4),
            error = Color(0xFFB3261E)
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
private fun VDownscaleApp() {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("vd", Context.MODE_PRIVATE) }
    var lang by remember { mutableStateOf(prefs.getString("vd-lang", "id") ?: "id") }
    val str = if (lang == "en") STR_EN else STR_ID

    var sourceFile by remember { mutableStateOf<File?>(null) }
    var sourceInfo by remember { mutableStateOf<SourceInfo?>(null) }
    var thumb by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    var mode by remember { mutableStateOf("res") }
    var resPreset by remember { mutableIntStateOf(720) }
    var customHeightText by remember { mutableStateOf("") }
    var quality by remember { mutableStateOf(23f) }
    var fpsOption by remember { mutableIntStateOf(0) }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var sizePresetMb by remember { mutableDoubleStateOf(25.0) }
    var customMbText by remember { mutableStateOf("") }
    var encoding by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var encodeStartMs by remember { mutableLongStateOf(0L) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<EncodeResult?>(null) }
    var resultThumb by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    var showDonate by remember { mutableStateOf(false) }
    var updateTag by remember { mutableStateOf<String?>(null) }
    val cancelFlag = remember { AtomicBoolean(false) }
    LaunchedEffect(Unit) {
        val dismissed = prefs.getString("vd-update-dismissed", "") ?: ""
        val tag = withContext(Dispatchers.IO) { fetchLatestTag() }
        if (tag != null && tag != dismissed && isNewerVersion(tag, APP_VERSION_LABEL.removePrefix("v"))) {
            updateTag = tag
        }
    }

    val targetHeight = customHeightText.toIntOrNull() ?: resPreset
    val targetMb = customMbText.toDoubleOrNull() ?: sizePresetMb
    val info = sourceInfo
    val targetBytes = (targetMb * 1_000_000.0).toLong()
    val resValid = info != null && targetHeight in 120..4320 && targetHeight < info.displayHeight
    val sizeValid = info != null && targetMb in 0.5..8192.0 && info.sizeBytes > targetBytes
    val canEncode = if (mode == "size") sizeValid else resValid

    val pickLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val copied = withContext(Dispatchers.IO) { copyInputToCache(context, uri) }
                    val probed = withContext(Dispatchers.IO) { VideoProbe.probe(copied) }
                    val bmp = withContext(Dispatchers.IO) { VideoProbe.thumbnail(copied, 640) }
                    sourceFile = copied
                    sourceInfo = probed
                    thumb = bmp?.asImageBitmap()
                    result = null
                    resultThumb = null
                    errorText = null
                    progress = 0
                    customHeightText = ""
                    val presets = listOf(1080, 720, 480, 360)
                    resPreset = presets.lastOrNull { it < probed.displayHeight } ?: 360
                } catch (t: Throwable) {
                    errorText = str.genericError
                }
            }
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")) { uri ->
        val current = result
        if (uri != null && current != null) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        current.file.inputStream().use { input ->
                            val out = context.contentResolver.openOutputStream(uri) ?: throw IllegalStateException("cannot write")
                            out.use { output -> input.copyTo(output) }
                        }
                    }
                    errorText = null
                } catch (t: Throwable) {
                    errorText = str.genericError
                }
            }
        }
    }

    fun startEncode() {
        val srcFile = sourceFile ?: return
        val srcInfo = sourceInfo ?: return
        if (!canEncode || encoding) return
        encoding = true
        errorText = null
        result = null
        resultThumb = null
        progress = 0
        encodeStartMs = System.currentTimeMillis()
        cancelFlag.set(false)
        val baseRaw = srcInfo.name.substringBeforeLast(".")
        val baseName = baseRaw.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "video" }
        val useMode = mode
        val useHeight = targetHeight
        val useQuality = quality.roundToInt()
        val useFps = fpsOption
        val usePlayback = playbackSpeed
        val useMb = targetMb
        scope.launch {
            try {
                val res = withContext(Dispatchers.IO) {
                    Transcoder.encodeSmart(
                        input = srcFile,
                        outDir = File(context.cacheDir, "output"),
                        baseName = baseName,
                        info = srcInfo,
                        mode = useMode,
                        targetHeight = useHeight,
                        quality = useQuality,
                        fpsOption = useFps,
                        speed = usePlayback,
                        targetMb = useMb,
                        isCancelled = { cancelFlag.get() }
                    ) { p -> progress = p }
                }
                result = res
                progress = 100
                val bmp = withContext(Dispatchers.IO) { VideoProbe.thumbnail(res.file, 640) }
                resultThumb = bmp?.asImageBitmap()
            } catch (e: CancellationException) {
                errorText = str.encodeCancelled
                progress = 0
            } catch (e: IllegalStateException) {
                errorText = if (e.message == "target not reached") str.targetMiss else str.genericError
            } catch (e: Exception) {
                errorText = str.genericError
            } finally {
                encoding = false
            }
        }
    }

    val etaText: String? = if (encoding) {
        if (progress in 1..99 && encodeStartMs > 0L) {
            val elapsedSec = (System.currentTimeMillis() - encodeStartMs) / 1000.0
            val etaSec = elapsedSec * (100 - progress).toDouble() / progress.toDouble()
            str.eta(fmtEtaDuration(etaSec))
        } else str.etaPending
    } else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(R.mipmap.ic_launcher),
                contentDescription = null,
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp))
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text("V-downscale", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color(0xFF9A3412))
                Text(APP_VERSION_LABEL, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.weight(1f))
            if (lang == "id") {
                Button(onClick = {}, modifier = Modifier.height(44.dp)) { Text("ID") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = {
                    lang = "en"
                    prefs.edit().putString("vd-lang", "en").apply()
                }, modifier = Modifier.height(44.dp)) { Text("EN") }
            } else {
                OutlinedButton(onClick = {
                    lang = "id"
                    prefs.edit().putString("vd-lang", "id").apply()
                }, modifier = Modifier.height(44.dp)) { Text("ID") }
                Spacer(Modifier.width(8.dp))
                Button(onClick = {}, modifier = Modifier.height(44.dp)) { Text("EN") }
            }
        }

        val shownTag = updateTag
        if (shownTag != null) {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        str.updateAvailable.format(shownTag),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = {
                        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/m00n-armando/v-downscale/releases/latest"))
                        context.startActivity(intent)
                    }) {
                        Text(str.updateGet, color = MaterialTheme.colorScheme.onPrimary)
                    }
                    TextButton(onClick = {
                        prefs.edit().putString("vd-update-dismissed", shownTag).apply()
                        updateTag = null
                    }) {
                        Text("×", color = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }
        }

        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(str.sourceTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (info == null) {
                    Text(str.noVideo, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(
                        onClick = { pickLauncher.launch(arrayOf("video/*")) },
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) { Text(str.pickVideo) }
                } else {
                    val bmp = thumb
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(8.dp))
                        )
                    }
                    Text(info.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        info.displayWidth.toString() + " x " + info.displayHeight.toString() + "  ·  " + fmtMb(info.sizeBytes) + "  ·  " + fmtDuration(info.durationUs),
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { pickLauncher.launch(arrayOf("video/*")) },
                            enabled = !encoding,
                            modifier = Modifier.height(48.dp)
                        ) { Text(str.changeVideo) }
                        OutlinedButton(
                            onClick = {
                                sourceFile = null
                                sourceInfo = null
                                thumb = null
                                result = null
                                resultThumb = null
                                progress = 0
                                errorText = null
                            },
                            enabled = !encoding,
                            modifier = Modifier.height(48.dp)
                        ) { Text(str.removeVideo) }
                    }
                }
            }
        }

        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(str.settingsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (mode == "res") {
                        Button(onClick = {}, modifier = Modifier.weight(1f).height(48.dp)) { Text(str.modeRes) }
                        OutlinedButton(onClick = { mode = "size" }, enabled = !encoding, modifier = Modifier.weight(1f).height(48.dp)) { Text(str.modeSize) }
                    } else {
                        OutlinedButton(onClick = { mode = "res" }, enabled = !encoding, modifier = Modifier.weight(1f).height(48.dp)) { Text(str.modeRes) }
                        Button(onClick = {}, modifier = Modifier.weight(1f).height(48.dp)) { Text(str.modeSize) }
                    }
                }

                if (mode == "res") {
                    Text(str.targetHeight, style = MaterialTheme.typography.labelLarge)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (h in listOf(1080, 720, 480, 360)) {
                            val enabled = info != null && h < info.displayHeight && !encoding
                            val selected = customHeightText.isEmpty() && targetHeight == h
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    resPreset = h
                                    customHeightText = ""
                                },
                                enabled = enabled,
                                label = { Text(h.toString() + "p") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = customHeightText,
                        onValueChange = { v -> customHeightText = v.filter { it.isDigit() }.take(4) },
                        label = { Text(str.customHeight) },
                        singleLine = true,
                        enabled = !encoding,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(str.quality + ": " + quality.roundToInt().toString(), style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = quality,
                        onValueChange = { quality = it },
                        valueRange = 16f..34f,
                        steps = 17,
                        enabled = !encoding
                    )
                    val q = quality.roundToInt()
                    Text(
                        when {
                            q < 20 -> str.qualityLow
                            q <= 26 -> str.qualityMid
                            else -> str.qualityHigh
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(str.targetSize, style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (mb in listOf(8.0, 19.9, 25.0, 50.0, 100.0)) {
                            val selected = customMbText.isEmpty() && sizePresetMb == mb
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    sizePresetMb = mb
                                    customMbText = ""
                                },
                                enabled = !encoding,
                                label = { Text(fmtMbLabel(mb)) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = customMbText,
                        onValueChange = { v -> customMbText = v.filter { it.isDigit() || it == '.' }.take(10) },
                        label = { Text(str.customMb) },
                        singleLine = true,
                        enabled = !encoding,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (info != null) {
                        val hint = if (info.sizeBytes <= targetBytes) {
                            str.sizeHintLow(fmtMbLabel(targetMb))
                        } else {
                            val durSec = info.durationUs / 1_000_000.0
                            val kbps = if (durSec > 0.0) {
                                ((targetBytes.toDouble() * 8.0 * 0.94 / durSec / 1000.0) - if (info.hasAudio) 128.0 else 0.0).roundToInt().coerceAtLeast(30)
                            } else 0
                            str.sizeHintOk(kbps, fmtMbLabel(targetMb))
                        }
                        Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Text(str.fps, style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val fpsChoices = listOf(0, 24, 30, 60)
                    for (f in fpsChoices) {
                        FilterChip(
                            selected = fpsOption == f,
                            onClick = { fpsOption = f },
                            enabled = !encoding,
                            label = { Text(if (f == 0) str.fpsNone else f.toString()) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(str.playback, style = MaterialTheme.typography.labelLarge)
                val playbackChoices = listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 4f)
                for (chunk in playbackChoices.chunked(4)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (f in chunk) {
                            FilterChip(
                                selected = playbackSpeed == f,
                                onClick = { playbackSpeed = f },
                                enabled = !encoding,
                                label = { Text(if (f == 1f) "1x" else f.toString() + "x") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                val summaryText = if (info == null) {
                    str.summaryNone
                } else {
                    val srcLabel = info.displayWidth.toString() + " x " + info.displayHeight.toString() + " (" + fmtMb(info.sizeBytes) + ")"
                    if (mode == "size") {
                        str.summarySize(srcLabel, fmtMbLabel(targetMb))
                    } else {
                        val outLabel = Transcoder.outputWidthFor(info, targetHeight).toString() + " x " + targetHeight.toString()
                        str.summaryRes(srcLabel, targetHeight, outLabel)
                    }
                }
                Text(summaryText + if (playbackSpeed != 1f) "  " + playbackSpeed.toString().removeSuffix(".0") + "x" else "", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)

                Button(
                    onClick = { startEncode() },
                    enabled = canEncode && !encoding,
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) { Text(str.startDownscale) }

                if (encoding || progress > 0) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(if (mode == "size") str.progressSize else str.progressRes, style = MaterialTheme.typography.bodyMedium)
                        Text(progress.toString() + "%", style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
                    }
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0, 100) / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    val eta = etaText
                    if (eta != null) {
                        Text(eta, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (encoding) {
                        OutlinedButton(
                            onClick = { cancelFlag.set(true) },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) { Text(str.cancel) }
                    }
                }

                val err = errorText
                if (err != null && err.isNotEmpty()) {
                    Text(err, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
            }
        }

        val res = result
        if (res != null) {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(str.resultTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    val rbmp = resultThumb
                    if (rbmp != null) {
                        Image(
                            bitmap = rbmp,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(8.dp))
                        )
                    }
                    Text(str.outputRes + ": " + res.width.toString() + " x " + res.height.toString(), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium)
                    Text(str.outputSize + ": " + fmtMb(res.sizeBytes), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium)
                    val srcInfo = sourceInfo
                    if (srcInfo != null && srcInfo.sizeBytes > 0) {
                        val pctSmaller = (100L - (res.sizeBytes * 100L / srcInfo.sizeBytes)).toInt().coerceAtLeast(0)
                        Text(str.smallerPct(pctSmaller), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (mode == "size") {
                        Text(str.targetRowText(fmtMbLabel(targetMb)), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (res.audioDropped) {
                        Text(if (lang == "en") "Audio was dropped because its codec is not supported for MP4 output." else "Audio dilewati karena codec-nya tidak didukung untuk output MP4.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(
                        onClick = { saveLauncher.launch(res.file.name) },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text(str.saveAs) }
                    OutlinedButton(
                        onClick = {
                            try {
                                val uri = FileProvider.getUriForFile(context, "com.arshitama.vdownscale.fileprovider", res.file)
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "video/mp4"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, str.share))
                            } catch (t: Throwable) {
                                errorText = str.genericError
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text(str.share) }
                    TextButton(
                        onClick = {
                            result = null
                            resultThumb = null
                            progress = 0
                            errorText = null
                            if (activity != null) {
                                // keep selection; user can change or remove above
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text(str.downscaleAnother) }
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(str.supportText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(
                    onClick = { showDonate = true },
                    modifier = Modifier.height(44.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) { Text(str.donateBtn) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(str.feedbackText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { openUrl(context, URL_FEEDBACK_MAIL) }) { Text("arshitama.studio@gmail.com") }
                Text("\u00B7", color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { openUrl(context, URL_WHATSAPP) }) { Text("WhatsApp") }
            }
            Text(str.footer, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }

    if (showDonate) {
        DonateDialog(str = str, onClose = { showDonate = false })
    }
}

@Composable
private fun ProviderChip(iconRes: Int, caption: String, url: String) {
    val context = LocalContext.current
    Surface(
        onClick = { openUrl(context, url) },
        shape = RoundedCornerShape(8.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE7E5E4)),
        modifier = Modifier.height(64.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.height(26.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(caption, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1C1917))
        }
    }
}

@Composable
private fun DonateDialog(str: UiStrings, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose) {
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(str.donateTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(
                            painter = painterResource(R.drawable.saweria_qr),
                            contentDescription = "Saweria QR",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(8.dp)).background(Color.White)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text("Saweria", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    }
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(
                            painter = painterResource(R.drawable.dana_qr),
                            contentDescription = "DANA QR",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(8.dp)).background(Color.White)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text("DANA", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProviderChip(R.drawable.saweria_logo, "Saweria (IDR)", URL_SAWERIA)
                    ProviderChip(R.drawable.paypal_logo, "PayPal (USD)", URL_PAYPAL)
                    ProviderChip(R.drawable.kofi_logo, "Ko-fi", URL_KOFI)
                    ProviderChip(R.drawable.dana_logo, "DANA", URL_DANA)
                }
                Button(onClick = onClose, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text(str.close) }
            }
        }
    }
}
