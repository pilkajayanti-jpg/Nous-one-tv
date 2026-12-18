package com.example.util

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.IOException
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import kotlin.math.min

enum class RtmpConnectionState(val label: String) {
    IDLE("Siap"),
    CONNECTING("Menghubungkan RTMP..."),
    STREAMING("LIVE RTMP"),
    ERROR("Koneksi Gagal")
}

data class RtmpTargetInput(
    val id: String,
    val platform: String,
    val label: String,
    val rtmpServerUrl: String,
    val streamKey: String
)

data class RtmpTargetStatus(
    val id: String,
    val platform: String,
    val label: String,
    val connectionState: RtmpConnectionState,
    val endpoint: String,
    val bytesSent: Long = 0L,
    val errorMessage: String? = null
)

data class RtmpPublishStats(
    val connectionState: RtmpConnectionState = RtmpConnectionState.IDLE,
    val serverEndpoint: String = "",
    val currentBitrateKbps: Int = 0,
    val fps: Int = 0,
    val durationSec: Long = 0L,
    val bytesSent: Long = 0L,
    val errorMessage: String? = null,
    val targetStatuses: List<RtmpTargetStatus> = emptyList()
)

class RtmpLivePublisher {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _stats = MutableStateFlow(RtmpPublishStats())
    val stats: StateFlow<RtmpPublishStats> = _stats.asStateFlow()

    private val streaming = AtomicBoolean(false)
    private val muted = AtomicBoolean(false)
    private val framesInLastSecond = AtomicInteger(0)
    private val bytesSentTotal = AtomicLong(0L)
    private val bytesSentInWindow = AtomicLong(0L)

    @Volatile
    private var videoEncoder: MediaCodec? = null
    @Volatile
    private var audioEncoder: MediaCodec? = null
    @Volatile
    private var audioRecord: AudioRecord? = null

    private class TargetSession(
        val input: RtmpTargetInput,
        val parsed: ParsedRtmpTarget? = null,
        @Volatile var transport: RtmpSocketTransport? = null,
        @Volatile var state: RtmpConnectionState = RtmpConnectionState.CONNECTING,
        val endpoint: String,
        val bytesSent: AtomicLong = AtomicLong(0L),
        @Volatile var errorMessage: String? = null,
        val lock: Any = Any()
    ) {
        fun toStatus(): RtmpTargetStatus = RtmpTargetStatus(
            id = input.id,
            platform = input.platform,
            label = input.label,
            connectionState = state,
            endpoint = endpoint,
            bytesSent = bytesSent.get(),
            errorMessage = errorMessage
        )
    }

    private val targetSessions = CopyOnWriteArrayList<TargetSession>()

    private var streamJob: Job? = null
    private var audioJob: Job? = null
    private var telemetryJob: Job? = null
    private var startTimeNs: Long = 0L
    @Volatile
    private var targetWidth: Int = 1280
    @Volatile
    private var targetHeight: Int = 720
    @Volatile
    private var pendingBitrateKbps: Int = 2000
    @Volatile
    private var pendingHasAudio: Boolean = false
    private val sendLock = Any()
    private val videoCodecLock = Any()

    @Volatile
    private var sentVideoConfig = false
    @Volatile
    private var sentAudioConfig = false

    val videoAnalyzer = ImageAnalysis.Analyzer { imageProxy ->
        try {
            if (streaming.get()) {
                feedVideoFrame(imageProxy)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Video frame encode skipped", t)
        } finally {
            imageProxy.close()
        }
    }

    fun setAudioMuted(isMuted: Boolean) {
        muted.set(isMuted)
    }

    fun startStreaming(
        rtmpServerUrl: String,
        streamKey: String,
        resolution: String,
        bitrateKbps: Int,
        hasAudioPermission: Boolean,
        isInitiallyMuted: Boolean,
        extraTargets: List<RtmpTargetInput> = emptyList()
    ) {
        if (streaming.get()) return
        muted.set(isInitiallyMuted)

        val (w, h) = when (resolution) {
            "480p" -> 854 to 480
            "1080p" -> 1920 to 1080
            else -> 1280 to 720
        }
        targetWidth = w
        targetHeight = h
        pendingBitrateKbps = bitrateKbps
        pendingHasAudio = hasAudioPermission

        val allTargetInputs = buildList {
            if (rtmpServerUrl.isNotBlank() || extraTargets.isEmpty()) {
                add(
                    RtmpTargetInput(
                        id = "primary_studio",
                        platform = "studio",
                        label = "Studio Nous One",
                        rtmpServerUrl = rtmpServerUrl,
                        streamKey = streamKey
                    )
                )
            }
            addAll(extraTargets)
        }.distinctBy { it.id }

        streamJob?.cancel()
        streamJob = scope.launch {
            bytesSentTotal.set(0L)
            bytesSentInWindow.set(0L)
            framesInLastSecond.set(0)
            sentVideoConfig = false
            sentAudioConfig = false
            targetSessions.clear()

            val initialSessions = allTargetInputs.map { input ->
                val parsed = runCatching { parseRtmpTarget(input.rtmpServerUrl, input.streamKey) }.getOrNull()
                if (parsed == null) {
                    val err = runCatching { parseRtmpTarget(input.rtmpServerUrl, input.streamKey) }.exceptionOrNull()
                    TargetSession(
                        input = input,
                        parsed = null,
                        transport = null,
                        state = RtmpConnectionState.ERROR,
                        endpoint = input.rtmpServerUrl,
                        errorMessage = err?.localizedMessage ?: "URL RTMP tidak valid."
                    )
                } else {
                    TargetSession(
                        input = input,
                        parsed = parsed,
                        transport = null,
                        state = RtmpConnectionState.CONNECTING,
                        endpoint = "${parsed.tcUrl}/${parsed.streamKey}"
                    )
                }
            }
            targetSessions.addAll(initialSessions)

            val primaryEndpoint = initialSessions.firstOrNull()?.endpoint ?: rtmpServerUrl
            _stats.value = RtmpPublishStats(
                connectionState = RtmpConnectionState.CONNECTING,
                serverEndpoint = primaryEndpoint,
                targetStatuses = initialSessions.map { it.toStatus() }
            )

            try {
                coroutineScope {
                    initialSessions
                        .filter { it.parsed != null }
                        .map { session ->
                            async(Dispatchers.IO) {
                                val parsed = session.parsed ?: return@async
                                try {
                                    val transport = RtmpSocketTransport(parsed)
                                    transport.connectAndPublish(
                                        width = targetWidth,
                                        height = targetHeight,
                                        videoBitrateKbps = bitrateKbps,
                                        fps = TARGET_FPS,
                                        hasAudio = hasAudioPermission
                                    )
                                    session.transport = transport
                                    session.state = RtmpConnectionState.STREAMING
                                    session.errorMessage = null
                                } catch (e: kotlinx.coroutines.CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    Log.w(TAG, "Failed connecting RTMP target ${session.input.label}", e)
                                    session.transport = null
                                    session.state = RtmpConnectionState.ERROR
                                    session.errorMessage = e.localizedMessage ?: "Gagal terhubung ke ${session.input.label}"
                                }
                            }
                        }
                        .awaitAll()
                }

                val connectedSessions = targetSessions.filter { it.state == RtmpConnectionState.STREAMING && it.transport != null }
                if (connectedSessions.isEmpty()) {
                    val summaryErr = targetSessions.firstOrNull { !it.errorMessage.isNullOrBlank() }?.errorMessage
                        ?: "Tidak ada server RTMP yang berhasil terhubung."
                    cleanupResources()
                    _stats.value = RtmpPublishStats(
                        connectionState = RtmpConnectionState.ERROR,
                        serverEndpoint = primaryEndpoint,
                        errorMessage = summaryErr,
                        targetStatuses = targetSessions.map { it.toStatus() }
                    )
                    return@launch
                }

                startAudioPipeline(hasAudioPermission = hasAudioPermission)

                startTimeNs = System.nanoTime()
                streaming.set(true)
                _stats.value = RtmpPublishStats(
                    connectionState = RtmpConnectionState.STREAMING,
                    serverEndpoint = "${connectedSessions.size} tujuan aktif ($primaryEndpoint)",
                    targetStatuses = targetSessions.map { it.toStatus() }
                )

                telemetryJob = launch { runTelemetryLoop(primaryEndpoint) }
                if (hasAudioPermission) {
                    audioJob = launch { runAudioCaptureLoop() }
                }
                runVideoDrainLoop()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "RTMP streaming failed", e)
                val wasStreaming = streaming.getAndSet(false)
                cleanupResources()
                _stats.value = RtmpPublishStats(
                    connectionState = RtmpConnectionState.ERROR,
                    serverEndpoint = primaryEndpoint,
                    errorMessage = e.localizedMessage
                        ?: if (wasStreaming) "Koneksi RTMP terputus." else "Gagal terhubung ke server RTMP.",
                    targetStatuses = targetSessions.map { it.toStatus() }
                )
            }
        }
    }

    fun stopStreaming() {
        val currentEndpoint = _stats.value.serverEndpoint
        streaming.set(false)
        scope.launch {
            telemetryJob?.cancelAndJoin()
            audioJob?.cancelAndJoin()
            cleanupResources()
            streamJob?.cancel()
            targetSessions.clear()
            _stats.value = RtmpPublishStats(
                connectionState = RtmpConnectionState.IDLE,
                serverEndpoint = currentEndpoint
            )
        }
    }

    fun release() {
        streaming.set(false)
        telemetryJob?.cancel()
        audioJob?.cancel()
        streamJob?.cancel()
        cleanupResources()
    }

    @SuppressLint("MissingPermission")
    private fun startAudioPipeline(hasAudioPermission: Boolean) {
        if (!hasAudioPermission) return
        val audioFormat = MediaFormat.createAudioFormat(
            MediaFormat.MIMETYPE_AUDIO_AAC,
            AUDIO_SAMPLE_RATE,
            1
        ).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 96_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }
        val aCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
            configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            start()
        }
        audioEncoder = aCodec

        val minBuf = AudioRecord.getMinBufferSize(
            AUDIO_SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            AudioRecord.Builder()
                .setAudioSource(MediaRecorder.AudioSource.MIC)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(AUDIO_SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf * 2)
                .build()
        } else {
            @Suppress("DEPRECATION")
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                AUDIO_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )
        }
        if (rec.state == AudioRecord.STATE_INITIALIZED) {
            rec.startRecording()
            audioRecord = rec
        } else {
            rec.release()
        }
    }

    private fun ensureVideoEncoder(frameWidth: Int, frameHeight: Int): MediaCodec? {
        videoEncoder?.let { return it }
        synchronized(videoCodecLock) {
            if (!streaming.get()) return null
            videoEncoder?.let { return it }

            val alignedW = (frameWidth and -2).coerceAtLeast(2)
            val alignedH = (frameHeight and -2).coerceAtLeast(2)
            val videoFormat = MediaFormat.createVideoFormat(
                MediaFormat.MIMETYPE_VIDEO_AVC,
                alignedW,
                alignedH
            ).apply {
                setInteger(
                    MediaFormat.KEY_COLOR_FORMAT,
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible
                )
                setInteger(MediaFormat.KEY_BIT_RATE, pendingBitrateKbps.coerceIn(300, 12000) * 1000)
                setInteger(MediaFormat.KEY_FRAME_RATE, TARGET_FPS)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
            }
            val vCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
                configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                start()
            }
            videoEncoder = vCodec

            if (alignedW != targetWidth || alignedH != targetHeight) {
                targetWidth = alignedW
                targetHeight = alignedH
                synchronized(sendLock) {
                    if (streaming.get()) {
                        targetSessions.forEach { session ->
                            if (session.state == RtmpConnectionState.STREAMING) {
                                runCatching {
                                    session.transport?.sendMetadata(
                                        width = alignedW,
                                        height = alignedH,
                                        videoBitrateKbps = pendingBitrateKbps,
                                        fps = TARGET_FPS,
                                        hasAudio = pendingHasAudio
                                    )
                                }
                            }
                        }
                    }
                }
            }
            return vCodec
        }
    }

    private fun feedVideoFrame(imageProxy: ImageProxy) {
        val actualW = (imageProxy.width and -2).coerceAtLeast(2)
        val actualH = (imageProxy.height and -2).coerceAtLeast(2)
        val codec = ensureVideoEncoder(actualW, actualH) ?: return
        val inputIndex = codec.dequeueInputBuffer(0)
        if (inputIndex < 0) return

        val ptsUs = ((System.nanoTime() - startTimeNs) / 1000L).coerceAtLeast(0L)
        val inputImage = try {
            codec.getInputImage(inputIndex)
        } catch (_: Throwable) {
            null
        }

        val bytesWritten = if (inputImage != null) {
            copyImageProxyToInputImage(imageProxy, inputImage)
            val tightSize = inputImage.width * inputImage.height * 3 / 2
            val cap = runCatching { codec.getInputBuffer(inputIndex)?.capacity() }.getOrNull()
            if (cap != null && cap > 0) min(tightSize, cap) else tightSize
        } else {
            val buf = codec.getInputBuffer(inputIndex) ?: run {
                codec.queueInputBuffer(inputIndex, 0, 0, ptsUs, 0)
                return
            }
            copyImageProxyToNv12Buffer(imageProxy, buf, targetWidth, targetHeight).coerceAtMost(buf.capacity())
        }

        codec.queueInputBuffer(inputIndex, 0, bytesWritten, ptsUs, 0)
        framesInLastSecond.incrementAndGet()
    }

    private suspend fun runVideoDrainLoop() {
        val bufferInfo = MediaCodec.BufferInfo()
        while (streaming.get()) {
            val codec = videoEncoder
            if (codec == null) {
                delay(20L)
                continue
            }
            val outIndex = try {
                codec.dequeueOutputBuffer(bufferInfo, 20_000L)
            } catch (t: Throwable) {
                if (!streaming.get()) break
                throw t
            }
            when {
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    sendAvcSequenceHeaderFromFormat(codec.outputFormat)
                }
                outIndex >= 0 -> {
                    val outBuf = codec.getOutputBuffer(outIndex)
                    if (outBuf != null && bufferInfo.size > 0) {
                        val packet = ByteArray(bufferInfo.size)
                        outBuf.position(bufferInfo.offset)
                        outBuf.limit(bufferInfo.offset + bufferInfo.size)
                        outBuf.get(packet)
                        val tsMs = (bufferInfo.presentationTimeUs / 1000L).coerceAtLeast(0L)

                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                            sendAvcSequenceHeaderFromAnnexB(packet)
                        } else {
                            if (!sentVideoConfig) {
                                sendAvcSequenceHeaderFromFormat(codec.outputFormat)
                            }
                            val isKeyFrame = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0
                            sendVideoFramePacket(packet, tsMs, isKeyFrame)
                        }
                    }
                    codec.releaseOutputBuffer(outIndex, false)
                }
            }
        }
    }

    private suspend fun runAudioCaptureLoop() {
        val rec = audioRecord ?: return
        val codec = audioEncoder ?: return
        val pcmBuffer = ByteArray(2048)
        val outInfo = MediaCodec.BufferInfo()

        while (streaming.get() && scope.isActive) {
            val readBytes = rec.read(pcmBuffer, 0, pcmBuffer.size)
            if (readBytes > 0) {
                if (muted.get()) {
                    pcmBuffer.fill(0, 0, readBytes)
                }
                val inIdx = codec.dequeueInputBuffer(10_000L)
                if (inIdx >= 0) {
                    val inBuf = codec.getInputBuffer(inIdx)
                    if (inBuf != null) {
                        inBuf.clear()
                        val copyLen = min(readBytes, inBuf.remaining())
                        inBuf.put(pcmBuffer, 0, copyLen)
                        val ptsUs = ((System.nanoTime() - startTimeNs) / 1000L).coerceAtLeast(0L)
                        codec.queueInputBuffer(inIdx, 0, copyLen, ptsUs, 0)
                    }
                }
            }

            while (streaming.get()) {
                val outIdx = codec.dequeueOutputBuffer(outInfo, 0L)
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    sendAacSequenceHeaderFromFormat(codec.outputFormat)
                } else if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && outInfo.size > 0) {
                        val data = ByteArray(outInfo.size)
                        outBuf.position(outInfo.offset)
                        outBuf.limit(outInfo.offset + outInfo.size)
                        outBuf.get(data)
                        val tsMs = (outInfo.presentationTimeUs / 1000L).coerceAtLeast(0L)
                        if ((outInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                            sendAacSequenceHeaderBytes(data)
                        } else {
                            if (!sentAudioConfig) {
                                sendAacSequenceHeaderFromFormat(codec.outputFormat)
                            }
                            sendAacAudioPacket(data, tsMs)
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                } else {
                    break
                }
            }
        }
    }

    private suspend fun runTelemetryLoop(endpoint: String) {
        while (streaming.get()) {
            delay(1000L)
            if (!streaming.get()) break
            val windowBytes = bytesSentInWindow.getAndSet(0L)
            val fpsNow = framesInLastSecond.getAndSet(0)
            val elapsedSec = ((System.nanoTime() - startTimeNs) / 1_000_000_000L).coerceAtLeast(0L)
            val statuses = targetSessions.map { it.toStatus() }
            val activeCount = statuses.count { it.connectionState == RtmpConnectionState.STREAMING }
            _stats.value = RtmpPublishStats(
                connectionState = if (activeCount > 0) RtmpConnectionState.STREAMING else RtmpConnectionState.ERROR,
                serverEndpoint = "$activeCount tujuan aktif ($endpoint)",
                currentBitrateKbps = ((windowBytes * 8L) / 1000L).toInt(),
                fps = fpsNow,
                durationSec = elapsedSec,
                bytesSent = bytesSentTotal.get(),
                targetStatuses = statuses
            )
        }
    }

    private fun sendAvcSequenceHeaderFromFormat(format: MediaFormat?) {
        if (format == null || sentVideoConfig) return
        val spsBuf = format.getByteBuffer("csd-0") ?: return
        val ppsBuf = format.getByteBuffer("csd-1") ?: return
        val sps = stripStartCode(spsBuf.toByteArray())
        val pps = stripStartCode(ppsBuf.toByteArray())
        if (sps.size < 4 || pps.isEmpty()) return
        emitAvcDecoderConfig(sps, pps)
    }

    private fun sendAvcSequenceHeaderFromAnnexB(configBytes: ByteArray) {
        if (sentVideoConfig) return
        val nals = splitAnnexBNals(configBytes)
        val sps = nals.firstOrNull { (it.firstOrNull()?.toInt()?.and(0x1F)) == 7 } ?: return
        val pps = nals.firstOrNull { (it.firstOrNull()?.toInt()?.and(0x1F)) == 8 } ?: return
        if (sps.size >= 4 && pps.isNotEmpty()) {
            emitAvcDecoderConfig(sps, pps)
        }
    }

    private fun emitAvcDecoderConfig(sps: ByteArray, pps: ByteArray) {
        val out = ByteArrayOutputStream(16 + sps.size + pps.size)
        // FLV Video Tag header: Keyframe (1) + AVC (7), AVCPacketType = 0 (Sequence header), CompositionTime = 0
        out.write(0x17)
        out.write(0x00)
        out.write(0x00)
        out.write(0x00)
        out.write(0x00)
        // AVCDecoderConfigurationRecord
        out.write(0x01)
        out.write(sps[1].toInt() and 0xFF)
        out.write(sps[2].toInt() and 0xFF)
        out.write(sps[3].toInt() and 0xFF)
        out.write(0xFF)
        out.write(0xE1)
        out.write((sps.size shr 8) and 0xFF)
        out.write(sps.size and 0xFF)
        out.write(sps)
        out.write(0x01)
        out.write((pps.size shr 8) and 0xFF)
        out.write(pps.size and 0xFF)
        out.write(pps)

        val payload = out.toByteArray()
        sendAvPacket(msgTypeId = 9, csid = 6, timestampMs = 0L, payload = payload)
        sentVideoConfig = true
    }

    private fun sendVideoFramePacket(annexBData: ByteArray, timestampMs: Long, isKeyFrame: Boolean) {
        val nals = splitAnnexBNals(annexBData)
        if (nals.isEmpty()) return

        val out = ByteArrayOutputStream(annexBData.size + 16)
        out.write(if (isKeyFrame) 0x17 else 0x27)
        out.write(0x01) // AVC NALU
        out.write(0x00)
        out.write(0x00)
        out.write(0x00)

        var wroteNal = false
        for (nal in nals) {
            val nalType = nal.firstOrNull()?.toInt()?.and(0x1F) ?: continue
            if (nalType == 7 || nalType == 8) continue
            wroteNal = true
            val len = nal.size
            out.write((len shr 24) and 0xFF)
            out.write((len shr 16) and 0xFF)
            out.write((len shr 8) and 0xFF)
            out.write(len and 0xFF)
            out.write(nal)
        }
        if (!wroteNal) return
        sendAvPacket(msgTypeId = 9, csid = 6, timestampMs = timestampMs, payload = out.toByteArray())
    }

    private fun sendAacSequenceHeaderFromFormat(format: MediaFormat?) {
        if (format == null || sentAudioConfig) return
        val csd = format.getByteBuffer("csd-0") ?: return
        sendAacSequenceHeaderBytes(csd.toByteArray())
    }

    private fun sendAacSequenceHeaderBytes(asc: ByteArray) {
        if (sentAudioConfig || asc.isEmpty()) return
        val payload = ByteArray(2 + asc.size)
        payload[0] = 0xAF.toByte() // AAC, 44kHz, 16-bit, stereo flag per FLV spec
        payload[1] = 0x00          // AAC sequence header
        System.arraycopy(asc, 0, payload, 2, asc.size)
        sendAvPacket(msgTypeId = 8, csid = 5, timestampMs = 0L, payload = payload)
        sentAudioConfig = true
    }

    private fun sendAacAudioPacket(rawAac: ByteArray, timestampMs: Long) {
        if (rawAac.isEmpty()) return
        val payload = ByteArray(2 + rawAac.size)
        payload[0] = 0xAF.toByte()
        payload[1] = 0x01 // AAC raw
        System.arraycopy(rawAac, 0, payload, 2, rawAac.size)
        sendAvPacket(msgTypeId = 8, csid = 5, timestampMs = timestampMs, payload = payload)
    }

    private fun sendAvPacket(msgTypeId: Int, csid: Int, timestampMs: Long, payload: ByteArray) {
        if (targetSessions.isEmpty()) return
        synchronized(sendLock) {
            if (!streaming.get()) return
            var activeCount = 0
            targetSessions.forEach { session ->
                val transport = session.transport
                if (session.state == RtmpConnectionState.STREAMING && transport != null) {
                    try {
                        transport.sendMediaChunk(
                            csid = csid,
                            timestampMs = timestampMs,
                            msgTypeId = msgTypeId,
                            payload = payload
                        )
                        session.bytesSent.addAndGet(payload.size.toLong())
                        activeCount++
                    } catch (e: Exception) {
                        Log.w(TAG, "Simulcast target ${session.input.label} dropped", e)
                        session.state = RtmpConnectionState.ERROR
                        session.errorMessage = e.localizedMessage ?: "Koneksi ${session.input.label} terputus"
                        runCatching { transport.close() }
                        session.transport = null
                    }
                }
            }
            if (activeCount > 0) {
                bytesSentTotal.addAndGet(payload.size.toLong())
                bytesSentInWindow.addAndGet(payload.size.toLong())
            } else {
                val firstErr = targetSessions.firstOrNull { !it.errorMessage.isNullOrBlank() }?.errorMessage
                    ?: "Semua koneksi RTMP terputus."
                throw IOException(firstErr)
            }
        }
    }

    private fun cleanupResources() {
        runCatching { audioRecord?.stop() }
        runCatching { audioRecord?.release() }
        audioRecord = null

        runCatching { audioEncoder?.stop() }
        runCatching { audioEncoder?.release() }
        audioEncoder = null

        synchronized(videoCodecLock) {
            runCatching { videoEncoder?.stop() }
            runCatching { videoEncoder?.release() }
            videoEncoder = null
        }

        synchronized(sendLock) {
            targetSessions.forEach { session ->
                runCatching { session.transport?.close() }
                session.transport = null
            }
        }
    }

    private fun copyImageProxyToInputImage(src: ImageProxy, dst: android.media.Image) {
        val width = min(src.width, dst.width)
        val height = min(src.height, dst.height)
        val srcPlanes = src.planes
        val dstPlanes = dst.planes

        // Copy Y plane
        copyPlane(
            srcBuf = srcPlanes[0].buffer,
            srcRowStride = srcPlanes[0].rowStride,
            srcPixelStride = srcPlanes[0].pixelStride,
            dstBuf = dstPlanes[0].buffer,
            dstRowStride = dstPlanes[0].rowStride,
            dstPixelStride = dstPlanes[0].pixelStride,
            width = width,
            height = height
        )

        // Copy U and V planes (4:2:0 subsampled)
        val chromaW = width / 2
        val chromaH = height / 2
        for (planeIdx in 1..2) {
            copyPlane(
                srcBuf = srcPlanes[planeIdx].buffer,
                srcRowStride = srcPlanes[planeIdx].rowStride,
                srcPixelStride = srcPlanes[planeIdx].pixelStride,
                dstBuf = dstPlanes[planeIdx].buffer,
                dstRowStride = dstPlanes[planeIdx].rowStride,
                dstPixelStride = dstPlanes[planeIdx].pixelStride,
                width = chromaW,
                height = chromaH
            )
        }
    }

    private fun copyPlane(
        srcBuf: ByteBuffer,
        srcRowStride: Int,
        srcPixelStride: Int,
        dstBuf: ByteBuffer,
        dstRowStride: Int,
        dstPixelStride: Int,
        width: Int,
        height: Int
    ) {
        val sBuf = srcBuf.duplicate()
        sBuf.clear()
        val rowData = ByteArray(width)
        for (row in 0 until height) {
            val srcOffset = row * srcRowStride
            val dstOffset = row * dstRowStride
            if (srcPixelStride == 1 && dstPixelStride == 1) {
                if (srcOffset + width <= sBuf.capacity() && dstOffset + width <= dstBuf.capacity()) {
                    sBuf.position(srcOffset)
                    sBuf.get(rowData, 0, width)
                    dstBuf.position(dstOffset)
                    dstBuf.put(rowData, 0, width)
                }
            } else {
                for (col in 0 until width) {
                    val sIdx = srcOffset + col * srcPixelStride
                    val dIdx = dstOffset + col * dstPixelStride
                    if (sIdx < sBuf.capacity() && dIdx < dstBuf.capacity()) {
                        dstBuf.put(dIdx, sBuf.get(sIdx))
                    }
                }
            }
        }
    }

    private fun copyImageProxyToNv12Buffer(
        src: ImageProxy,
        dst: ByteBuffer,
        targetW: Int,
        targetH: Int
    ): Int {
        dst.clear()
        val w = min(src.width, targetW)
        val h = min(src.height, targetH)
        val yPlane = src.planes[0]
        val uPlane = src.planes[1]
        val vPlane = src.planes[2]

        val yBuf = yPlane.buffer.duplicate()
        for (r in 0 until h) {
            val base = r * yPlane.rowStride
            for (c in 0 until w) {
                val idx = base + c * yPlane.pixelStride
                if (dst.hasRemaining()) {
                    dst.put(if (idx < yBuf.capacity()) yBuf.get(idx) else 0)
                }
            }
        }
        val uBuf = uPlane.buffer.duplicate()
        val vBuf = vPlane.buffer.duplicate()
        for (r in 0 until h / 2) {
            val uBase = r * uPlane.rowStride
            val vBase = r * vPlane.rowStride
            for (c in 0 until w / 2) {
                val uIdx = uBase + c * uPlane.pixelStride
                val vIdx = vBase + c * vPlane.pixelStride
                if (dst.remaining() >= 2) {
                    dst.put(if (uIdx < uBuf.capacity()) uBuf.get(uIdx) else 128.toByte())
                    dst.put(if (vIdx < vBuf.capacity()) vBuf.get(vIdx) else 128.toByte())
                }
            }
        }
        return dst.position()
    }

    private fun ByteBuffer.toByteArray(): ByteArray {
        val dup = duplicate()
        val arr = ByteArray(dup.remaining())
        dup.get(arr)
        return arr
    }

    private fun stripStartCode(bytes: ByteArray): ByteArray {
        return when {
            bytes.size >= 4 && bytes[0] == 0.toByte() && bytes[1] == 0.toByte() &&
                bytes[2] == 0.toByte() && bytes[3] == 1.toByte() -> bytes.copyOfRange(4, bytes.size)
            bytes.size >= 3 && bytes[0] == 0.toByte() && bytes[1] == 0.toByte() &&
                bytes[2] == 1.toByte() -> bytes.copyOfRange(3, bytes.size)
            else -> bytes
        }
    }

    private fun splitAnnexBNals(data: ByteArray): List<ByteArray> {
        val result = mutableListOf<ByteArray>()
        var i = 0
        var nalStart = -1
        while (i < data.size) {
            val scLen = when {
                i + 3 < data.size && data[i] == 0.toByte() && data[i + 1] == 0.toByte() &&
                    data[i + 2] == 0.toByte() && data[i + 3] == 1.toByte() -> 4
                i + 2 < data.size && data[i] == 0.toByte() && data[i + 1] == 0.toByte() &&
                    data[i + 2] == 1.toByte() -> 3
                else -> 0
            }
            if (scLen > 0) {
                if (nalStart in 0 until i) {
                    result.add(data.copyOfRange(nalStart, i))
                }
                i += scLen
                nalStart = i
            } else {
                i++
            }
        }
        if (nalStart in 0 until data.size) {
            result.add(data.copyOfRange(nalStart, data.size))
        }
        return result
    }

    companion object {
        private const val TAG = "RtmpLivePublisher"
        private const val TARGET_FPS = 24
        private const val AUDIO_SAMPLE_RATE = 44100
    }
}

internal data class ParsedRtmpTarget(
    val isTls: Boolean,
    val host: String,
    val port: Int,
    val app: String,
    val tcUrl: String,
    val streamKey: String
)

internal fun parseRtmpTarget(serverUrl: String, streamKeyInput: String): ParsedRtmpTarget {
    val trimmedUrl = serverUrl.trim().trimEnd('/')
    val trimmedKey = streamKeyInput.trim().removePrefix("/")
    val isTls = trimmedUrl.startsWith("rtmps://", ignoreCase = true)
    val isPlain = trimmedUrl.startsWith("rtmp://", ignoreCase = true)
    require(isTls || isPlain) { "URL server harus diawali rtmp:// atau rtmps://" }

    val scheme = if (isTls) "rtmps" else "rtmp"
    val withoutScheme = trimmedUrl.substringAfter("://")
    val slashIdx = withoutScheme.indexOf('/')
    val hostPort = if (slashIdx >= 0) withoutScheme.substring(0, slashIdx) else withoutScheme
    val pathPart = if (slashIdx >= 0) withoutScheme.substring(slashIdx + 1) else "live"

    val colonIdx = hostPort.lastIndexOf(':')
    val hasExplicitPort = colonIdx > 0
    val host = if (hasExplicitPort) hostPort.substring(0, colonIdx) else hostPort
    val port = if (hasExplicitPort) {
        hostPort.substring(colonIdx + 1).toIntOrNull()
            ?: throw IllegalArgumentException("Port RTMP tidak valid.")
    } else {
        if (isTls) 443 else 1935
    }
    require(host.isNotBlank()) { "Host server RTMP tidak boleh kosong." }

    val segments = pathPart.split('/').filter { it.isNotBlank() }
    val app: String
    val effectiveKey: String
    if (trimmedKey.isNotBlank()) {
        app = segments.joinToString("/").ifBlank { "live" }
        effectiveKey = trimmedKey
    } else {
        app = segments.firstOrNull() ?: "live"
        effectiveKey = segments.drop(1).joinToString("/").ifBlank { "nous-cam-1" }
    }
    val tcUrl = if (hasExplicitPort) "$scheme://$host:$port/$app" else "$scheme://$host/$app"

    return ParsedRtmpTarget(
        isTls = isTls,
        host = host,
        port = port,
        app = app,
        tcUrl = tcUrl,
        streamKey = effectiveKey
    )
}

private class RtmpSocketTransport(private val target: ParsedRtmpTarget) {
    private var socket: Socket? = null
    private lateinit var input: DataInputStream
    private lateinit var output: OutputStream
    private var outChunkSize = 4096
    private var inChunkSize = 128
    private var publishStreamId = 1

    private data class ChunkHeaderState(
        var timestamp: Int = 0,
        var messageLength: Int = 0,
        var messageTypeId: Int = 0,
        var streamId: Int = 0
    )

    private val incomingStates = HashMap<Int, ChunkHeaderState>()

    fun connectAndPublish(
        width: Int,
        height: Int,
        videoBitrateKbps: Int,
        fps: Int,
        hasAudio: Boolean
    ) {
        val sock: Socket = if (target.isTls) {
            val sslSocket = SSLSocketFactory.getDefault().createSocket() as SSLSocket
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                val sslParams = sslSocket.sslParameters
                sslParams.serverNames = listOf(SNIHostName(target.host))
                sslSocket.sslParameters = sslParams
            }
            sslSocket.soTimeout = 10_000
            sslSocket.connect(InetSocketAddress(target.host, target.port), 10_000)
            sslSocket.startHandshake()
            sslSocket
        } else {
            Socket().apply {
                connect(InetSocketAddress(target.host, target.port), 10_000)
            }
        }
        sock.soTimeout = 10_000
        sock.tcpNoDelay = true
        socket = sock
        input = DataInputStream(sock.getInputStream())
        output = sock.getOutputStream()

        performHandshake()
        sendSetChunkSize(4096)
        outChunkSize = 4096

        sendConnectCommand()
        awaitTransactionResult(txId = 1.0)

        sendReleaseStreamCommand(txId = 2.0)
        sendFcPublishCommand(txId = 3.0)
        sendCreateStreamCommand(txId = 4.0)
        val createRes = awaitTransactionResult(txId = 4.0)
        publishStreamId = (createRes.lastOrNull() as? Double)?.toInt()?.coerceAtLeast(1) ?: 1

        sendPublishCommand()
        // Wait briefly for NetStream.Publish.Start or error
        sock.soTimeout = 3000
        runCatching { awaitPublishStatus() }.onFailure { err ->
            if (err !is java.net.SocketTimeoutException) throw err
        }
        sock.soTimeout = 0

        sendMetadata(width, height, videoBitrateKbps, fps, hasAudio)
    }

    fun sendMediaChunk(csid: Int, timestampMs: Long, msgTypeId: Int, payload: ByteArray) {
        sendChunk(
            csid = csid,
            timestampMs = timestampMs,
            msgTypeId = msgTypeId,
            streamId = publishStreamId,
            payload = payload
        )
    }

    fun close() {
        runCatching {
            if (::output.isInitialized) {
                sendFcUnpublishCommand()
                sendDeleteStreamCommand()
            }
        }
        runCatching { socket?.close() }
        socket = null
    }

    private fun performHandshake() {
        val random = SecureRandom()
        val c1 = ByteArray(1536)
        random.nextBytes(c1)
        for (i in 0..7) c1[i] = 0

        output.write(0x03) // C0
        output.write(c1)   // C1
        output.flush()

        val s0 = input.readByte().toInt()
        if (s0 != 0x03) throw IOException("Versi handshake RTMP tidak didukung: $s0")

        val s1 = ByteArray(1536)
        input.readFully(s1)
        val s2 = ByteArray(1536)
        input.readFully(s2)

        output.write(s1) // C2 = echo S1
        output.flush()
    }

    private fun sendSetChunkSize(size: Int) {
        val buf = byteArrayOf(
            ((size shr 24) and 0x7F).toByte(),
            ((size shr 16) and 0xFF).toByte(),
            ((size shr 8) and 0xFF).toByte(),
            (size and 0xFF).toByte()
        )
        sendChunk(csid = 2, timestampMs = 0L, msgTypeId = 1, streamId = 0, payload = buf)
    }

    private fun sendConnectCommand() {
        val amf = Amf0Writer()
        amf.writeString("connect")
        amf.writeNumber(1.0)
        amf.writeObjectStart()
        amf.writeProperty("app", target.app)
        amf.writeProperty("flashVer", "FMLE/3.0 (compatible; NousOneTV/1.0)")
        amf.writeProperty("tcUrl", target.tcUrl)
        amf.writeProperty("fpad", false)
        amf.writeProperty("capabilities", 15.0)
        amf.writeProperty("audioCodecs", 3191.0)
        amf.writeProperty("videoCodecs", 252.0)
        amf.writeProperty("videoFunction", 1.0)
        amf.writeProperty("objectEncoding", 0.0)
        amf.writeObjectEnd()
        sendChunk(csid = 3, timestampMs = 0L, msgTypeId = 20, streamId = 0, payload = amf.toByteArray())
    }

    private fun sendReleaseStreamCommand(txId: Double) {
        val amf = Amf0Writer()
        amf.writeString("releaseStream")
        amf.writeNumber(txId)
        amf.writeNull()
        amf.writeString(target.streamKey)
        sendChunk(csid = 3, timestampMs = 0L, msgTypeId = 20, streamId = 0, payload = amf.toByteArray())
    }

    private fun sendFcPublishCommand(txId: Double) {
        val amf = Amf0Writer()
        amf.writeString("FCPublish")
        amf.writeNumber(txId)
        amf.writeNull()
        amf.writeString(target.streamKey)
        sendChunk(csid = 3, timestampMs = 0L, msgTypeId = 20, streamId = 0, payload = amf.toByteArray())
    }

    private fun sendCreateStreamCommand(txId: Double) {
        val amf = Amf0Writer()
        amf.writeString("createStream")
        amf.writeNumber(txId)
        amf.writeNull()
        sendChunk(csid = 3, timestampMs = 0L, msgTypeId = 20, streamId = 0, payload = amf.toByteArray())
    }

    private fun sendPublishCommand() {
        val amf = Amf0Writer()
        amf.writeString("publish")
        amf.writeNumber(0.0)
        amf.writeNull()
        amf.writeString(target.streamKey)
        amf.writeString("live")
        sendChunk(
            csid = 8,
            timestampMs = 0L,
            msgTypeId = 20,
            streamId = publishStreamId,
            payload = amf.toByteArray()
        )
    }

    private fun sendFcUnpublishCommand() {
        val amf = Amf0Writer()
        amf.writeString("FCUnpublish")
        amf.writeNumber(0.0)
        amf.writeNull()
        amf.writeString(target.streamKey)
        sendChunk(csid = 3, timestampMs = 0L, msgTypeId = 20, streamId = 0, payload = amf.toByteArray())
    }

    private fun sendDeleteStreamCommand() {
        val amf = Amf0Writer()
        amf.writeString("deleteStream")
        amf.writeNumber(0.0)
        amf.writeNull()
        amf.writeNumber(publishStreamId.toDouble())
        sendChunk(csid = 3, timestampMs = 0L, msgTypeId = 20, streamId = 0, payload = amf.toByteArray())
    }

    fun sendMetadata(width: Int, height: Int, videoBitrateKbps: Int, fps: Int, hasAudio: Boolean) {
        val amf = Amf0Writer()
        amf.writeString("@setDataFrame")
        amf.writeString("onMetaData")
        amf.writeObjectStart()
        amf.writeProperty("width", width.toDouble())
        amf.writeProperty("height", height.toDouble())
        amf.writeProperty("videodatarate", videoBitrateKbps.toDouble())
        amf.writeProperty("framerate", fps.toDouble())
        amf.writeProperty("videocodecid", 7.0)
        if (hasAudio) {
            amf.writeProperty("audiodatarate", 96.0)
            amf.writeProperty("audiosamplerate", 44100.0)
            amf.writeProperty("audiosamplesize", 16.0)
            amf.writeProperty("stereo", false)
            amf.writeProperty("audiocodecid", 10.0)
        }
        amf.writeProperty("encoder", "NousOneTV-RTMP-Android")
        amf.writeObjectEnd()
        sendChunk(
            csid = 4,
            timestampMs = 0L,
            msgTypeId = 18,
            streamId = publishStreamId,
            payload = amf.toByteArray()
        )
    }

    private fun sendChunk(csid: Int, timestampMs: Long, msgTypeId: Int, streamId: Int, payload: ByteArray) {
        val out = ByteArrayOutputStream(payload.size + 32)
        val ts32 = (timestampMs and 0xFFFFFFFFL)
        val ts24 = if (ts32 >= 0xFFFFFFL) 0xFFFFFF else ts32.toInt()
        val msgLen = payload.size

        // Basic header (fmt = 0, csid 2..63)
        out.write(csid and 0x3F)
        // Message header (11 bytes)
        out.write((ts24 shr 16) and 0xFF)
        out.write((ts24 shr 8) and 0xFF)
        out.write(ts24 and 0xFF)
        out.write((msgLen shr 16) and 0xFF)
        out.write((msgLen shr 8) and 0xFF)
        out.write(msgLen and 0xFF)
        out.write(msgTypeId and 0xFF)
        // Stream ID little-endian
        out.write(streamId and 0xFF)
        out.write((streamId shr 8) and 0xFF)
        out.write((streamId shr 16) and 0xFF)
        out.write((streamId shr 24) and 0xFF)

        if (ts24 == 0xFFFFFF) {
            out.write(((ts32 shr 24) and 0xFF).toInt())
            out.write(((ts32 shr 16) and 0xFF).toInt())
            out.write(((ts32 shr 8) and 0xFF).toInt())
            out.write((ts32 and 0xFF).toInt())
        }

        var offset = 0
        var first = true
        while (offset < payload.size) {
            if (!first) {
                out.write(0xC0 or (csid and 0x3F))
                if (ts24 == 0xFFFFFF) {
                    out.write(((ts32 shr 24) and 0xFF).toInt())
                    out.write(((ts32 shr 16) and 0xFF).toInt())
                    out.write(((ts32 shr 8) and 0xFF).toInt())
                    out.write((ts32 and 0xFF).toInt())
                }
            }
            val toWrite = min(outChunkSize, payload.size - offset)
            out.write(payload, offset, toWrite)
            offset += toWrite
            first = false
        }

        output.write(out.toByteArray())
        output.flush()
    }

    private fun awaitTransactionResult(txId: Double): List<Any?> {
        repeat(40) {
            val (msgTypeId, payload) = readNextMessage()
            if (msgTypeId == 20) {
                val values = Amf0Reader(payload).readAll()
                val cmdName = values.getOrNull(0) as? String
                val respTx = values.getOrNull(1) as? Double
                if (cmdName == "_error" && respTx == txId) {
                    throw IOException("Server RTMP menolak permintaan ($cmdName).")
                }
                if (cmdName == "_result" && respTx == txId) {
                    return values
                }
            }
        }
        throw IOException("Timeout menunggu respons server RTMP.")
    }

    private fun awaitPublishStatus() {
        repeat(15) {
            val (msgTypeId, payload) = readNextMessage()
            if (msgTypeId == 20) {
                val values = Amf0Reader(payload).readAll()
                val cmdName = values.getOrNull(0) as? String
                if (cmdName == "_error") {
                    throw IOException("Gagal mempublikasikan stream key ke server RTMP.")
                }
                if (cmdName == "onStatus") {
                    val info = values.getOrNull(3) as? Map<*, *>
                    val code = info?.get("code")?.toString().orEmpty()
                    if (code.contains("Failed", ignoreCase = true) || code.contains("BadName", ignoreCase = true)) {
                        throw IOException("Server RTMP menolak stream key: $code")
                    }
                    if (code.contains("Publish.Start", ignoreCase = true)) {
                        return
                    }
                }
            }
        }
    }

    private fun readNextMessage(): Pair<Int, ByteArray> {
        val buffers = HashMap<Int, ByteArrayOutputStream>()
        while (true) {
            val basic = input.readUnsignedByte()
            val fmt = (basic ushr 6) and 0x03
            var csid = basic and 0x3F
            if (csid == 0) csid = input.readUnsignedByte() + 64
            else if (csid == 1) {
                val b1 = input.readUnsignedByte()
                val b2 = input.readUnsignedByte()
                csid = b2 * 256 + b1 + 64
            }

            val state = incomingStates.getOrPut(csid) { ChunkHeaderState() }
            if (fmt == 0) {
                val ts = readUInt24()
                state.messageLength = readUInt24()
                state.messageTypeId = input.readUnsignedByte()
                state.streamId = readInt32LE()
                state.timestamp = if (ts == 0xFFFFFF) input.readInt() else ts
            } else if (fmt == 1) {
                val delta = readUInt24()
                state.messageLength = readUInt24()
                state.messageTypeId = input.readUnsignedByte()
                state.timestamp += if (delta == 0xFFFFFF) input.readInt() else delta
            } else if (fmt == 2) {
                val delta = readUInt24()
                state.timestamp += if (delta == 0xFFFFFF) input.readInt() else delta
            }

            val baos = buffers.getOrPut(csid) { ByteArrayOutputStream(state.messageLength) }
            val remaining = state.messageLength - baos.size()
            val toRead = min(inChunkSize, remaining).coerceAtLeast(0)
            val chunkBytes = ByteArray(toRead)
            input.readFully(chunkBytes)
            baos.write(chunkBytes)

            if (baos.size() >= state.messageLength) {
                val full = baos.toByteArray()
                buffers.remove(csid)
                when (state.messageTypeId) {
                    1 -> if (full.size >= 4) {
                        inChunkSize = ((full[0].toInt() and 0x7F) shl 24) or
                            ((full[1].toInt() and 0xFF) shl 16) or
                            ((full[2].toInt() and 0xFF) shl 8) or
                            (full[3].toInt() and 0xFF)
                    }
                    else -> return state.messageTypeId to full
                }
            }
        }
    }

    private fun readUInt24(): Int {
        val b1 = input.readUnsignedByte()
        val b2 = input.readUnsignedByte()
        val b3 = input.readUnsignedByte()
        return (b1 shl 16) or (b2 shl 8) or b3
    }

    private fun readInt32LE(): Int {
        val b1 = input.readUnsignedByte()
        val b2 = input.readUnsignedByte()
        val b3 = input.readUnsignedByte()
        val b4 = input.readUnsignedByte()
        return b1 or (b2 shl 8) or (b3 shl 16) or (b4 shl 24)
    }
}

private class Amf0Writer {
    private val out = ByteArrayOutputStream(256)

    fun writeNumber(value: Double) {
        out.write(0x00)
        val bits = java.lang.Double.doubleToRawLongBits(value)
        for (i in 7 downTo 0) {
            out.write(((bits ushr (i * 8)) and 0xFF).toInt())
        }
    }

    fun writeBoolean(value: Boolean) {
        out.write(0x01)
        out.write(if (value) 1 else 0)
    }

    fun writeString(value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        out.write(0x02)
        out.write((bytes.size shr 8) and 0xFF)
        out.write(bytes.size and 0xFF)
        out.write(bytes)
    }

    fun writeObjectStart() {
        out.write(0x03)
    }

    fun writeProperty(name: String, value: String) {
        writePropName(name)
        writeString(value)
    }

    fun writeProperty(name: String, value: Double) {
        writePropName(name)
        writeNumber(value)
    }

    fun writeProperty(name: String, value: Boolean) {
        writePropName(name)
        writeBoolean(value)
    }

    fun writeObjectEnd() {
        out.write(0x00)
        out.write(0x00)
        out.write(0x09)
    }

    fun writeNull() {
        out.write(0x05)
    }

    private fun writePropName(name: String) {
        val bytes = name.toByteArray(Charsets.UTF_8)
        out.write((bytes.size shr 8) and 0xFF)
        out.write(bytes.size and 0xFF)
        out.write(bytes)
    }

    fun toByteArray(): ByteArray = out.toByteArray()
}

private class Amf0Reader(private val data: ByteArray) {
    private var pos = 0

    fun readAll(): List<Any?> {
        val list = mutableListOf<Any?>()
        while (pos < data.size) {
            list.add(readValue())
        }
        return list
    }

    private fun readValue(): Any? {
        if (pos >= data.size) throw EOFException()
        val marker = data[pos++].toInt() and 0xFF
        return when (marker) {
            0x00 -> readDouble()
            0x01 -> (data[pos++].toInt() and 0xFF) != 0
            0x02 -> readShortString()
            0x03 -> readObject()
            0x05, 0x06 -> null
            0x08 -> {
                pos += 4 // ECMA array count
                readObject()
            }
            else -> null
        }
    }

    private fun readDouble(): Double {
        var bits = 0L
        repeat(8) {
            bits = (bits shl 8) or (data[pos++].toInt() and 0xFF).toLong()
        }
        return java.lang.Double.longBitsToDouble(bits)
    }

    private fun readShortString(): String {
        val len = ((data[pos++].toInt() and 0xFF) shl 8) or (data[pos++].toInt() and 0xFF)
        val s = String(data, pos, len.coerceAtMost(data.size - pos), Charsets.UTF_8)
        pos += len
        return s
    }

    private fun readObject(): Map<String, Any?> {
        val map = linkedMapOf<String, Any?>()
        while (pos + 2 < data.size) {
            val len = ((data[pos++].toInt() and 0xFF) shl 8) or (data[pos++].toInt() and 0xFF)
            if (len == 0 && data[pos].toInt() == 0x09) {
                pos++
                break
            }
            val key = String(data, pos, len.coerceAtMost(data.size - pos), Charsets.UTF_8)
            pos += len
            map[key] = readValue()
        }
        return map
    }
}
