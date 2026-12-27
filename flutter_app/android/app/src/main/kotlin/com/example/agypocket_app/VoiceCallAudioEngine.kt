package com.example.agypocket_app

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import java.util.concurrent.atomic.AtomicBoolean

class VoiceCallForegroundService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("AgyPocket 语音控制通话中")
            .setContentText("正在与电脑端实时语音对话，锁屏后仍保持连接")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
        return START_STICKY
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        val ch = NotificationChannel(CHANNEL_ID, "语音控制通话", NotificationManager.IMPORTANCE_LOW)
        nm.createNotificationChannel(ch)
    }

    companion object {
        private const val CHANNEL_ID = "agypocket_voice_call"
        private const val NOTIF_ID = 4201
    }
}

/**
 * Full-duplex phone-call audio engine on Android:
 * - AudioManager.MODE_IN_COMMUNICATION + VOICE_COMMUNICATION source + hardware AEC/NS
 * - AudioTrack USAGE_VOICE_COMMUNICATION with 20ms instant flushPlayback() for barge-in
 * - ForegroundService keep-alive while screen is locked
 */
class VoiceCallAudioEngine(
    private val context: Context,
    private val onPcmFrame: (ByteArray) -> Unit,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val running = AtomicBoolean(false)
    private val muted = AtomicBoolean(false)

    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var aec: AcousticEchoCanceler? = null
    private var ns: NoiseSuppressor? = null
    private var captureThread: Thread? = null
    private var previousAudioMode: Int = AudioManager.MODE_NORMAL
    private var speakerOn: Boolean = true
    private var bgActive: Boolean = false
    private var aecActive: Boolean = false

    @SuppressLint("MissingPermission")
    fun start(sampleRate: Int = 16_000, speaker: Boolean = true): Map<String, Any> {
        if (running.get()) {
            return statusMap(sampleRate)
        }

        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        previousAudioMode = am.mode
        am.mode = AudioManager.MODE_IN_COMMUNICATION
        speakerOn = speaker
        @Suppress("DEPRECATION")
        am.isSpeakerphoneOn = speaker

        val frameBytes = (sampleRate / 50) * 2 // 20ms @ 16kHz mono PCM16 = 640 bytes
        val minRecBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(frameBytes * 4)

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minRecBuf,
        )
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            throw IllegalStateException("Android AudioRecord 初始化失败")
        }

        aecActive = false
        if (AcousticEchoCanceler.isAvailable()) {
            runCatching {
                aec = AcousticEchoCanceler.create(recorder.audioSessionId)?.apply {
                    enabled = true
                    aecActive = enabled
                }
            }
        }
        if (NoiseSuppressor.isAvailable()) {
            runCatching {
                ns = NoiseSuppressor.create(recorder.audioSessionId)?.apply { enabled = true }
            }
        }

        val minPlayBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(frameBytes * 4)

        val player = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(minPlayBuf)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        audioRecord = recorder
        audioTrack = player
        running.set(true)
        muted.set(false)

        bgActive = runCatching {
            val svc = Intent(context, VoiceCallForegroundService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(svc)
            } else {
                context.startService(svc)
            }
            true
        }.getOrDefault(false)

        recorder.startRecording()
        player.play()

        captureThread = Thread({
            val buf = ByteArray(frameBytes)
            while (running.get()) {
                val read = recorder.read(buf, 0, buf.size)
                if (read > 0 && !muted.get()) {
                    val copy = buf.copyOf(read)
                    mainHandler.post { onPcmFrame(copy) }
                }
            }
        }, "AgyPocket-VoiceCapture").apply { start() }

        return statusMap(sampleRate)
    }

    fun setMuted(isMuted: Boolean) {
        muted.set(isMuted)
    }

    fun setSpeaker(enabled: Boolean) {
        speakerOn = enabled
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        @Suppress("DEPRECATION")
        am.isSpeakerphoneOn = enabled
    }

    fun playPcmChunk(bytes: ByteArray) {
        val player = audioTrack ?: return
        if (!running.get() || bytes.isEmpty()) return
        if (player.playState != AudioTrack.PLAYSTATE_PLAYING) {
            runCatching { player.play() }
        }
        runCatching { player.write(bytes, 0, bytes.size) }
    }

    fun flushPlayback() {
        val player = audioTrack ?: return
        runCatching {
            player.pause()
            player.flush()
            player.play()
        }
    }

    fun stop() {
        running.set(false)
        runCatching { captureThread?.join(300) }
        captureThread = null
        runCatching { aec?.release() }
        aec = null
        runCatching { ns?.release() }
        ns = null
        runCatching {
            audioRecord?.stop()
            audioRecord?.release()
        }
        audioRecord = null
        runCatching {
            audioTrack?.stop()
            audioTrack?.flush()
            audioTrack?.release()
        }
        audioTrack = null
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.mode = previousAudioMode
        }
        if (bgActive) {
            runCatching { context.stopService(Intent(context, VoiceCallForegroundService::class.java)) }
            bgActive = false
        }
        aecActive = false
    }

    private fun statusMap(sampleRate: Int): Map<String, Any> = mapOf(
        "active" to running.get(),
        "aecEnabled" to aecActive,
        "muted" to muted.get(),
        "speakerOn" to speakerOn,
        "backgroundTaskActive" to bgActive,
        "sampleRate" to sampleRate,
        "engineName" to "Android VOICE_COMMUNICATION",
    )
}
