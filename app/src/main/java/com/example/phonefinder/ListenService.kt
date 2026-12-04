package com.example.phonefinder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

class ListenService : Service() {

    companion object {
        const val ACTION_STOP_RING = "com.example.phonefinder.STOP_RING"
        const val ACTION_STOP_ALL = "com.example.phonefinder.STOP_ALL"
        private const val CHANNEL = "phone_finder"
        private const val NOTIF_ID = 1
        private const val MAX_RING_MS = 2 * 60 * 1000L
    }

    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var player: MediaPlayer? = null
    private var ringing = false
    private var running = true

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_RING -> { stopRing(); return START_STICKY }
            ACTION_STOP_ALL -> { stopSelf(); return START_NOT_STICKY }
        }
        running = true
        startAsForeground("بسمع... قول \"التليفون فين\"")
        listen()
        return START_STICKY
    }

    // ---------- Notification ----------

    private fun startAsForeground(text: String) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "التليفون فين", NotificationManager.IMPORTANCE_LOW)
        )
        val stopRing = PendingIntent.getService(
            this, 0,
            Intent(this, ListenService::class.java).setAction(ACTION_STOP_RING),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val open = PendingIntent.getActivity(
            this, 1, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_call)
            .setContentTitle("التليفون فين")
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_pause, "إيقاف الرنة", stopRing)
            .build()
        startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
    }

    // ---------- Speech recognition ----------

    private fun listen() {
        if (!running) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(p: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(v: Float) {}
                override fun onBufferReceived(b: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onEvent(t: Int, p: Bundle?) {}
                override fun onError(error: Int) {
                    handler.postDelayed({ listen() }, 800)
                }
                override fun onResults(r: Bundle?) {
                    check(r)
                    handler.postDelayed({ listen() }, 300)
                }
                override fun onPartialResults(r: Bundle?) { check(r) }
            })
        }
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-EG")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        }
        recognizer?.startListening(i)
    }

    private fun check(bundle: Bundle?) {
        if (ringing) return
        val list = bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) ?: return
        for (raw in list) {
            val t = raw.lowercase()
                .replace("أ", "ا").replace("إ", "ا").replace("آ", "ا").replace("ة", "ه")
            val asksWhere = t.contains("فين") || t.contains("where")
            val aboutPhone = t.contains("تليفون") || t.contains("موبايل") ||
                t.contains("فون") || t.contains("phone")
            if (asksWhere && aboutPhone) {
                startRing()
                return
            }
        }
    }

    // ---------- Ringing ----------

    private fun startRing() {
        if (ringing) return
        ringing = true

        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0)

        try {
            player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(this@ListenService, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE))
                isLooping = true
                prepare()
                start()
            }
        } catch (e: Exception) {
            ringing = false
            return
        }

        (getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)
            .vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 600), 0))

        handler.postDelayed({ stopRing() }, MAX_RING_MS)
    }

    private fun stopRing() {
        ringing = false
        handler.removeCallbacksAndMessages(null)
        player?.runCatching { stop(); release() }
        player = null
        (getSystemService(Context.VIBRATOR_SERVICE) as Vibrator).cancel()
        listen()
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacksAndMessages(null)
        recognizer?.destroy()
        player?.runCatching { stop(); release() }
        (getSystemService(Context.VIBRATOR_SERVICE) as Vibrator).cancel()
        super.onDestroy()
    }
}
