package com.arshitama.vdownscale

import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLExt
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import kotlinx.coroutines.CancellationException
import java.io.File
import java.nio.ByteBuffer
import java.nio.FloatBuffer
import kotlin.math.roundToInt

data class SourceInfo(
    val name: String,
    val sizeBytes: Long,
    val durationUs: Long,
    val width: Int,
    val height: Int,
    val rotation: Int,
    val frameRate: Int,
    val displayWidth: Int,
    val displayHeight: Int,
    val hasAudio: Boolean,
    val audioMime: String?,
    val videoMime: String
)

data class EncodeResult(
    val file: File,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val targetReached: Boolean?,
    val audioDropped: Boolean,
    val attempts: Int
)

object VideoProbe {
    fun probe(file: File): SourceInfo {
        val retriever = MediaMetadataRetriever()
        var rotation = 0
        var width = 0
        var height = 0
        var durationUs = 0L
        try {
            retriever.setDataSource(file.absolutePath)
            rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            durationUs = durMs * 1000L
        } catch (t: Throwable) {
            // fall back to extractor values below
        } finally {
            retriever.release()
        }

        val extractor = MediaExtractor()
        extractor.setDataSource(file.absolutePath)
        var videoMime = "video/avc"
        var audioMime: String? = null
        var frameRate = 30
        try {
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                when {
                    mime.startsWith("video/") -> {
                        videoMime = mime
                        if (width <= 0) width = fmt.getInteger(MediaFormat.KEY_WIDTH)
                        if (height <= 0) height = fmt.getInteger(MediaFormat.KEY_HEIGHT)
                        if (fmt.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                            val fr = fmt.getInteger(MediaFormat.KEY_FRAME_RATE)
                            if (fr > 0) frameRate = fr
                        }
                        if (durationUs <= 0L && fmt.containsKey(MediaFormat.KEY_DURATION)) {
                            durationUs = fmt.getLong(MediaFormat.KEY_DURATION)
                        }
                    }
                    mime.startsWith("audio/") -> audioMime = mime
                }
            }
        } finally {
            extractor.release()
        }

        val rotated = rotation == 90 || rotation == 270
        return SourceInfo(
            name = file.name,
            sizeBytes = file.length(),
            durationUs = durationUs,
            width = width,
            height = height,
            rotation = ((rotation % 360) + 360) % 360,
            frameRate = frameRate.coerceIn(1, 240),
            displayWidth = if (rotated) height else width,
            displayHeight = if (rotated) width else height,
            hasAudio = audioMime != null,
            audioMime = audioMime,
            videoMime = videoMime
        )
    }

    fun thumbnail(file: File, maxWidth: Int = 640): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val bmp = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return null
            if (bmp.width > maxWidth) {
                val scale = maxWidth.toFloat() / bmp.width.toFloat()
                val newH = (bmp.height * scale).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(bmp, maxWidth, newH, true)
            } else bmp
        } catch (t: Throwable) {
            null
        } finally {
            retriever.release()
        }
    }
}

object Transcoder {
    private val ladder = intArrayOf(2160, 1440, 1080, 720, 480, 360, 270, 180, 144)

    fun evenDown(value: Int): Int {
        val v = if (value % 2 == 0) value else value - 1
        return v.coerceAtLeast(16)
    }

    fun outputWidthFor(info: SourceInfo, targetHeight: Int): Int {
        if (info.displayHeight <= 0 || info.displayWidth <= 0) return evenDown(targetHeight * 16 / 9)
        val w = info.displayWidth.toDouble() * targetHeight.toDouble() / info.displayHeight.toDouble()
        return evenDown(w.roundToInt())
    }

    fun qualityBitrateBps(width: Int, height: Int, fps: Int, quality: Int): Long {
        val q = quality.coerceIn(16, 34)
        val bpp = 0.30 - (q - 16) * (0.26 / 18.0)
        val bps = width.toDouble() * height.toDouble() * fps.coerceAtLeast(1).toDouble() * bpp
        return bps.toLong().coerceAtLeast(200_000L)
    }

    fun outFpsFor(info: SourceInfo, fpsOption: Int, speed: Float): Int {
        val base = if (fpsOption > 0) fpsOption else info.frameRate.coerceAtLeast(1)
        return if (speed < 1f) {
            maxOf(base, minOf(240, (base / speed).roundToInt()))
        } else {
            base.coerceIn(1, 240)
        }
    }

    fun pickHeight(info: SourceInfo, videoBps: Long, fpsValue: Int): Int {
        val srcH = info.displayHeight.coerceAtLeast(16)
        val srcW = info.displayWidth.coerceAtLeast(16)
        val fps = fpsValue.coerceAtLeast(1).toDouble()
        val pixels = srcW.toDouble() * srcH.toDouble() * fps
        for (h in ladder) {
            if (h > srcH) continue
            val bpp = videoBps.toDouble() / (pixels * (h.toDouble() * h.toDouble()) / (srcH.toDouble() * srcH.toDouble()))
            if (bpp >= 0.06) return h
        }
        for (h in ladder) if (h <= srcH) return h
        return evenDown(srcH)
    }

    private fun nextLowerHeight(height: Int): Int {
        for (h in ladder) if (h < height) return h
        return 144
    }

    fun encodeSmart(
        input: File,
        outDir: File,
        baseName: String,
        info: SourceInfo,
        mode: String,
        targetHeight: Int,
        quality: Int,
        fpsOption: Int,
        speed: Float,
        targetMb: Double,
        isCancelled: () -> Boolean,
        onProgress: (Int) -> Unit
    ): EncodeResult {
        outDir.mkdirs()
        if (mode == "size") {
            val targetBytes = (targetMb * 1_000_000.0).toLong()
            val durationSec = info.durationUs / 1_000_000.0
            require(durationSec > 0.0) { "duration unknown" }
            val outFps = outFpsFor(info, fpsOption, speed)
            val durationEffSec = durationSec / speed.toDouble()
            var videoBps = (targetBytes.toDouble() * 8.0 * 0.94 / durationEffSec).toLong()
            if (info.hasAudio && speed == 1f && (info.audioMime == "audio/mp4a-latm" || info.audioMime == "audio/aac")) {
                videoBps -= 128_000L
            }
            videoBps = videoBps.coerceAtLeast(30_000L)
            var height = pickHeight(info, videoBps, outFps)
            var lastFile: File? = null
            var lastDropped = false
            var lastError: Throwable? = null
            for (attempt in 0 until 3) {
                if (isCancelled()) throw CancellationException("cancelled")
                val outW = outputWidthFor(info, height)
                val attemptFile = File(outDir, baseName + "-attempt" + (attempt + 1) + ".mp4")
                if (attemptFile.exists()) attemptFile.delete()
                val basePct = attempt * 100 / 3
                val spanPct = 100 / 3
                try {
                    lastDropped = encodeOnce(input, attemptFile, info, outW, height, videoBps, fpsOption, speed, isCancelled) { p ->
                        onProgress(basePct + p * spanPct / 100)
                    }
                } catch (t: Throwable) {
                    lastError = t
                    if (t is CancellationException) throw t
                    break
                }
                lastFile = attemptFile
                val size = attemptFile.length()
                if (size in (targetBytes * 85 / 100)..targetBytes) {
                    return finalizeSize(attemptFile, outDir, baseName, targetMb, outW, height, true, lastDropped, attempt + 1)
                }
                if (attempt == 2) {
                    if (size <= targetBytes && size > 0) {
                        return finalizeSize(attemptFile, outDir, baseName, targetMb, outW, height, true, lastDropped, attempt + 1)
                    }
                    break
                }
                if (size > targetBytes) {
                    val ratio = targetBytes.toDouble() / size.toDouble()
                    videoBps = (videoBps.toDouble() * ratio * 0.97).toLong().coerceAtLeast(30_000L)
                    if (ratio < 0.65) height = nextLowerHeight(height)
                } else if (size > 0) {
                    val ratio = (targetBytes.toDouble() / size.toDouble()).coerceAtMost(1.8)
                    videoBps = (videoBps.toDouble() * ratio * 0.98).toLong().coerceAtLeast(30_000L)
                    height = pickHeight(info, videoBps, outFps)
                }
            }
            lastFile?.let { if (it.exists()) it.delete() }
            lastError?.let { throw it }
            throw IllegalStateException("target not reached")
        } else {
            val outH = evenDown(targetHeight)
            val outW = outputWidthFor(info, outH)
            val fpsEff = outFpsFor(info, fpsOption, speed)
            val bps = qualityBitrateBps(outW, outH, fpsEff, quality)
            val outFile = File(outDir, baseName + "-" + outH + "p.mp4")
            if (outFile.exists()) outFile.delete()
            val dropped = encodeOnce(input, outFile, info, outW, outH, bps, fpsOption, speed, isCancelled) { p -> onProgress(p) }
            return EncodeResult(outFile, outW, outH, outFile.length(), null, dropped, 1)
        }
    }

    private fun finalizeSize(
        attemptFile: File,
        outDir: File,
        baseName: String,
        targetMb: Double,
        outW: Int,
        outH: Int,
        reached: Boolean,
        dropped: Boolean,
        attempts: Int
    ): EncodeResult {
        val label = if (targetMb == targetMb.toLong().toDouble()) targetMb.toLong().toString() else targetMb.toString()
        val finalFile = File(outDir, baseName + "-max" + label + "MB.mp4")
        if (finalFile.exists()) finalFile.delete()
        if (!attemptFile.renameTo(finalFile)) {
            attemptFile.copyTo(finalFile, overwrite = true)
            attemptFile.delete()
        }
        return EncodeResult(finalFile, outW, outH, finalFile.length(), reached, dropped, attempts)
    }

    private fun encodeOnce(
        input: File,
        output: File,
        info: SourceInfo,
        outW: Int,
        outH: Int,
        videoBps: Long,
        fpsOption: Int,
        speed: Float,
        isCancelled: () -> Boolean,
        onProgress: (Int) -> Unit
    ): Boolean {
        var audioDropped = false
        val extractorVideo = MediaExtractor()
        extractorVideo.setDataSource(input.absolutePath)
        var videoTrack = -1
        var videoFormat: MediaFormat? = null
        for (i in 0 until extractorVideo.trackCount) {
            val fmt = extractorVideo.getTrackFormat(i)
            val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("video/")) {
                videoTrack = i
                videoFormat = fmt
                break
            }
        }
        require(videoTrack >= 0 && videoFormat != null) { "no video track" }
        extractorVideo.selectTrack(videoTrack)

        var extractorAudio: MediaExtractor? = null
        var audioFormat: MediaFormat? = null
        var audioTrackInSource = -1
        val audioMime = info.audioMime
        val passthroughAudio = speed == 1f && info.hasAudio && (audioMime == "audio/mp4a-latm" || audioMime == "audio/aac")
        if (info.hasAudio && !passthroughAudio) audioDropped = true
        if (passthroughAudio) {
            val ea = MediaExtractor()
            ea.setDataSource(input.absolutePath)
            for (i in 0 until ea.trackCount) {
                val fmt = ea.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackInSource = i
                    audioFormat = fmt
                    break
                }
            }
            if (audioTrackInSource >= 0) {
                ea.selectTrack(audioTrackInSource)
                extractorAudio = ea
            } else {
                ea.release()
                audioDropped = true
            }
        }

        val muxer = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var muxerStarted = false
        var muxVideoTrack = -1
        var muxAudioTrack = -1

        val fpsEff = outFpsFor(info, fpsOption, speed)
        val encoder = MediaCodec.createEncoderByType("video/avc")
        val encFormat = MediaFormat.createVideoFormat("video/avc", outW, outH)
        encFormat.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
        encFormat.setInteger(MediaFormat.KEY_BIT_RATE, videoBps.toInt())
        encFormat.setInteger(MediaFormat.KEY_FRAME_RATE, fpsEff)
        encFormat.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
        encoder.configure(encFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val encoderSurface = encoder.createInputSurface()
        encoder.start()

        var renderer: GlRenderer? = null
        var surfaceTexture: SurfaceTexture? = null
        var decoderSurface: Surface? = null
        var decoder: MediaCodec? = null
        val texThread = HandlerThread("vd-texture")
        texThread.start()
        val texHandler = Handler(texThread.looper)
        val frameLock = Object()
        var frameReady = false

        try {
            renderer = GlRenderer(encoderSurface, outW, outH, info.rotation)
            val st = SurfaceTexture(renderer.texId)
            surfaceTexture = st
            st.setDefaultBufferSize(info.width.coerceAtLeast(16), info.height.coerceAtLeast(16))
            st.setOnFrameAvailableListener({
                synchronized(frameLock) {
                    frameReady = true
                    (frameLock as Object).notifyAll()
                }
            }, texHandler)
            decoderSurface = Surface(st)
            val dec = MediaCodec.createDecoderByType(info.videoMime)
            decoder = dec
            dec.configure(videoFormat, decoderSurface, null, 0)
            dec.start()

            fun awaitFrame(timeoutMs: Long): Boolean {
                val deadline = System.currentTimeMillis() + timeoutMs
                synchronized(frameLock) {
                    while (!frameReady) {
                        val remain = deadline - System.currentTimeMillis()
                        if (remain <= 0L) return false
                        (frameLock as Object).wait(remain)
                    }
                    frameReady = false
                }
                st.updateTexImage()
                return true
            }

            val audioBuffer = ByteBuffer.allocateDirect(1024 * 1024)
            fun copyAudioUpTo(limitPtsUs: Long) {
                val ea = extractorAudio ?: return
                if (!muxerStarted || muxAudioTrack < 0) return
                while (!isCancelled()) {
                    val sampleTime = ea.sampleTime
                    if (sampleTime < 0L || sampleTime > limitPtsUs) break
                    audioBuffer.clear()
                    val size = ea.readSampleData(audioBuffer, 0)
                    if (size < 0) break
                    val flags = if (ea.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) MediaCodec.BUFFER_FLAG_SYNC_FRAME else 0
                    val bufInfo = MediaCodec.BufferInfo()
                    bufInfo.offset = 0
                    bufInfo.size = size
                    bufInfo.presentationTimeUs = sampleTime.coerceAtLeast(0L)
                    bufInfo.flags = flags
                    audioBuffer.position(0)
                    audioBuffer.limit(size)
                    synchronized(muxer) { muxer.writeSampleData(muxAudioTrack, audioBuffer, bufInfo) }
                    ea.advance()
                }
            }

            val encInfo = MediaCodec.BufferInfo()
            var encoderDone = false
            fun drainEncoder() {
                while (true) {
                    val idx = encoder.dequeueOutputBuffer(encInfo, 0L)
                    if (idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        if (!muxerStarted) {
                            muxVideoTrack = muxer.addTrack(encoder.outputFormat)
                            if (extractorAudio != null && audioFormat != null) {
                                muxAudioTrack = muxer.addTrack(audioFormat)
                            }
                            muxer.start()
                            muxerStarted = true
                        }
                    } else if (idx >= 0) {
                        if (encInfo.size > 0 && muxerStarted && muxVideoTrack >= 0) {
                            val outBuf = encoder.getOutputBuffer(idx)!!
                            val dup = outBuf.duplicate()
                            dup.position(encInfo.offset)
                            dup.limit(encInfo.offset + encInfo.size)
                            synchronized(muxer) { muxer.writeSampleData(muxVideoTrack, dup, encInfo) }
                        }
                        val eos = encInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                        encoder.releaseOutputBuffer(idx, false)
                        if (eos) {
                            encoderDone = true
                            break
                        }
                    } else {
                        break
                    }
                }
            }

            var inputDone = false
            var decoderDone = false
            var eosSignalled = false
            var audioFlushed = false
            val emitIntervalUs = 1_000_000L / fpsEff.coerceAtLeast(1)
            var nextEmitPts = 0L
            var heldMatrix: FloatArray? = null
            val durationUs = info.durationUs.coerceAtLeast(1L)
            val durationEffUs = (durationUs.toDouble() / speed.toDouble()).toLong().coerceAtLeast(1L)

            while (!encoderDone) {
                if (isCancelled()) throw CancellationException("cancelled")

                if (!inputDone) {
                    val inIdx = dec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = dec.getInputBuffer(inIdx)!!
                        val sampleSize = extractorVideo.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            dec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            dec.queueInputBuffer(inIdx, 0, sampleSize, extractorVideo.sampleTime, 0)
                            extractorVideo.advance()
                        }
                    }
                }

                val decInfo = MediaCodec.BufferInfo()
                val outIdx = dec.dequeueOutputBuffer(decInfo, 10_000L)
                if (outIdx >= 0) {
                    val pts = decInfo.presentationTimeUs
                    val isEos = decInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                    dec.releaseOutputBuffer(outIdx, true)
                    var drew = false
                    val scaledPts = (pts.toDouble() / speed.toDouble()).toLong().coerceAtLeast(0L)
                    val heldBefore = heldMatrix
                    if (heldBefore != null) {
                        while (nextEmitPts <= scaledPts) {
                            renderer.drawFrame(heldBefore, nextEmitPts)
                            drew = true
                            nextEmitPts += emitIntervalUs
                        }
                    }
                    if (awaitFrame(2_000L)) {
                        val mtx = FloatArray(16)
                        st.getTransformMatrix(mtx)
                        heldMatrix = mtx.copyOf()
                        val pct = (pts.coerceIn(0L, durationUs) * 100L / durationUs).toInt()
                        onProgress(pct.coerceIn(0, 99))
                    }
                    if (drew) {
                        drainEncoder()
                        if (speed == 1f) copyAudioUpTo(pts)
                    }
                    if (isEos) decoderDone = true
                }

                drainEncoder()

                if (decoderDone && !audioFlushed) {
                    val held = heldMatrix
                    if (held != null) {
                        while (nextEmitPts <= durationEffUs) {
                            renderer.drawFrame(held, nextEmitPts)
                            nextEmitPts += emitIntervalUs
                        }
                    }
                    drainEncoder()
                    copyAudioUpTo(Long.MAX_VALUE)
                    audioFlushed = true
                }
                if (decoderDone && !eosSignalled) {
                    encoder.signalEndOfInputStream()
                    eosSignalled = true
                }
            }
            onProgress(100)
            return audioDropped
        } finally {
            try { decoder?.stop() } catch (t: Throwable) {}
            try { decoder?.release() } catch (t: Throwable) {}
            try { surfaceTexture?.release() } catch (t: Throwable) {}
            try { decoderSurface?.release() } catch (t: Throwable) {}
            texThread.quitSafely()
            try { renderer?.release() } catch (t: Throwable) {}
            try { encoder.stop() } catch (t: Throwable) {}
            try { encoder.release() } catch (t: Throwable) {}
            try { encoderSurface.release() } catch (t: Throwable) {}
            try { extractorVideo.release() } catch (t: Throwable) {}
            try { extractorAudio?.release() } catch (t: Throwable) {}
            try {
                if (muxerStarted) muxer.stop()
            } catch (t: Throwable) {}
            try { muxer.release() } catch (t: Throwable) {}
        }
    }

    private class GlRenderer(encoderSurface: Surface, outW: Int, outH: Int, rotation: Int) {
        private val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        private val context: android.opengl.EGLContext
        private val surface: android.opengl.EGLSurface
        private val program: Int
        private val posLoc: Int
        private val texLoc: Int
        private val samplerLoc: Int
        private val texMatrixLoc: Int
        private val posBufferId: Int
        private val texBufferId: Int
        val texId: Int
        private val outWidth = outW
        private val outHeight = outH

        init {
            require(display != EGL14.EGL_NO_DISPLAY) { "no EGL display" }
            val version = IntArray(2)
            require(EGL14.eglInitialize(display, version, 0, version, 2)) { "eglInitialize failed" }
            val configAttribs = intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGLExt.EGL_RECORDABLE_ANDROID, 1,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            require(EGL14.eglChooseConfig(display, configAttribs, 0, configs, 0, 1, numConfigs, 0)) { "eglChooseConfig failed" }
            val config = configs[0]!!
            val contextAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, contextAttribs, 0)
            require(context != EGL14.EGL_NO_CONTEXT) { "eglCreateContext failed" }
            surface = EGL14.eglCreateWindowSurface(display, config, encoderSurface, intArrayOf(EGL14.EGL_NONE), 0)
            require(surface != EGL14.EGL_NO_SURFACE) { "eglCreateWindowSurface failed" }
            require(EGL14.eglMakeCurrent(display, surface, surface, context)) { "eglMakeCurrent failed" }

            GLES20.glViewport(0, 0, outW, outH)
            GLES20.glClearColor(0f, 0f, 0f, 1f)

            val textures = IntArray(1)
            GLES20.glGenTextures(1, textures, 0)
            texId = textures[0]
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, texId)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

            program = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
            posLoc = GLES20.glGetAttribLocation(program, "aPosition")
            texLoc = GLES20.glGetAttribLocation(program, "aTextureCoord")
            samplerLoc = GLES20.glGetUniformLocation(program, "uTexture")
            texMatrixLoc = GLES20.glGetUniformLocation(program, "uTextureMatrix")

            val positions = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
            posBufferId = makeBuffer(positions)
            val texCoords = rotatedTexCoords(rotation)
            texBufferId = makeBuffer(texCoords)
        }

        private fun rotatedTexCoords(rotation: Int): FloatArray {
            val base = floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f)
            val out = FloatArray(8)
            for (i in 0 until 4) {
                val u = base[i * 2]
                val v = base[i * 2 + 1]
                val r = when (((rotation % 360) + 360) % 360) {
                    90 -> floatArrayOf(1f - v, u)
                    180 -> floatArrayOf(1f - u, 1f - v)
                    270 -> floatArrayOf(v, 1f - u)
                    else -> floatArrayOf(u, v)
                }
                out[i * 2] = r[0]
                out[i * 2 + 1] = r[1]
            }
            return out
        }

        private fun makeBuffer(data: FloatArray): Int {
            val ids = IntArray(1)
            GLES20.glGenBuffers(1, ids, 0)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, ids[0])
            val fb = FloatBuffer.wrap(data)
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, data.size * 4, fb, GLES20.GL_STATIC_DRAW)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
            return ids[0]
        }

        fun drawFrame(texMatrix: FloatArray, ptsUs: Long) {
            GLES20.glViewport(0, 0, outWidth, outHeight)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            GLES20.glUseProgram(program)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, texId)
            GLES20.glUniform1i(samplerLoc, 0)
            GLES20.glUniformMatrix4fv(texMatrixLoc, 1, false, texMatrix, 0)

            GLES20.glEnableVertexAttribArray(posLoc)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, posBufferId)
            GLES20.glVertexAttribPointer(posLoc, 2, GLES20.GL_FLOAT, false, 0, 0)
            GLES20.glEnableVertexAttribArray(texLoc)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, texBufferId)
            GLES20.glVertexAttribPointer(texLoc, 2, GLES20.GL_FLOAT, false, 0, 0)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
            GLES20.glDisableVertexAttribArray(posLoc)
            GLES20.glDisableVertexAttribArray(texLoc)

            EGLExt.eglPresentationTimeANDROID(display, surface, ptsUs * 1000L)
            EGL14.eglSwapBuffers(display, surface)
        }

        fun release() {
            try { GLES20.glDeleteTextures(1, intArrayOf(texId), 0) } catch (t: Throwable) {}
            try { GLES20.glDeleteBuffers(1, intArrayOf(posBufferId), 0) } catch (t: Throwable) {}
            try { GLES20.glDeleteBuffers(1, intArrayOf(texBufferId), 0) } catch (t: Throwable) {}
            try { GLES20.glDeleteProgram(program) } catch (t: Throwable) {}
            try { EGL14.eglDestroySurface(display, surface) } catch (t: Throwable) {}
            try { EGL14.eglDestroyContext(display, context) } catch (t: Throwable) {}
            try { EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT) } catch (t: Throwable) {}
            try { EGL14.eglTerminate(display) } catch (t: Throwable) {}
        }

        private fun compileShader(type: Int, source: String): Int {
            val shader = GLES20.glCreateShader(type)
            GLES20.glShaderSource(shader, source)
            GLES20.glCompileShader(shader)
            val status = IntArray(1)
            GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
            if (status[0] == 0) {
                val log = GLES20.glGetShaderInfoLog(shader)
                GLES20.glDeleteShader(shader)
                throw IllegalStateException("shader compile failed: " + log)
            }
            return shader
        }

        private fun createProgram(vertexSource: String, fragmentSource: String): Int {
            val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexSource)
            val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
            val prog = GLES20.glCreateProgram()
            GLES20.glAttachShader(prog, vs)
            GLES20.glAttachShader(prog, fs)
            GLES20.glLinkProgram(prog)
            val status = IntArray(1)
            GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, status, 0)
            GLES20.glDeleteShader(vs)
            GLES20.glDeleteShader(fs)
            if (status[0] == 0) {
                val log = GLES20.glGetProgramInfoLog(prog)
                GLES20.glDeleteProgram(prog)
                throw IllegalStateException("program link failed: " + log)
            }
            return prog
        }

        companion object {
            private const val VERTEX_SHADER = "attribute vec4 aPosition;\n" +
                "attribute vec4 aTextureCoord;\n" +
                "uniform mat4 uTextureMatrix;\n" +
                "varying vec2 vTextureCoord;\n" +
                "void main() {\n" +
                "  gl_Position = aPosition;\n" +
                "  vTextureCoord = (uTextureMatrix * vec4(aTextureCoord, 0.0, 1.0)).xy;\n" +
                "}\n"
            private const val FRAGMENT_SHADER = "#extension GL_OES_external_texture : require\n" +
                "precision mediump float;\n" +
                "varying vec2 vTextureCoord;\n" +
                "uniform samplerExternalOES uTexture;\n" +
                "void main() {\n" +
                "  gl_FragColor = texture2D(uTexture, vTextureCoord);\n" +
                "}\n"
        }
    }
}