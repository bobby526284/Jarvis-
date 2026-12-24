package com.jarvis.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import java.util.Locale

class JarvisService : Service(), TextToSpeech.OnInitListener {

    private val channelId = "jarvis_bg_channel"
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private val handler = Handler(Looper.getMainLooper())
    private var isRunning = false

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        tts = TextToSpeech(this, this)
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("J.A.R.V.I.S. Active")
            .setContentText("Listening for 'Hey Jarvis'...")
            .setSmallIcon(R.drawable.ic_jarvis_logo)
            .setOngoing(true)
            .build()

        startForeground(1, notification)
        if (!isRunning) {
            isRunning = true
            startListeningLoop()
        }
        return START_STICKY
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            selectMaleVoice()
        }
    }

    private fun selectMaleVoice() {
        tts?.language = Locale("en", "IN")
        val voices = tts?.voices ?: return
        val maleVoice = voices.firstOrNull {
            it.locale.language == "en" &&
            (it.name.contains("male", true) || it.name.contains("-end-", true) || it.name.contains("-enc-", true) || it.name.contains("-tpf-", true))
        }
        if (maleVoice != null) {
            tts?.voice = maleVoice
        }
        tts?.setPitch(0.82f) // Deep JARVIS male tone
        tts?.setSpeechRate(0.95f)
    }

    private fun startListeningLoop() {
        handler.post {
            if (!isRunning) return@post
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
            }
            speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle?) {
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.lowercase() ?: ""
                    if (text.contains("jarvis")) {
                        tts?.speak("Cheppu mawa, vintunna!", TextToSpeech.QUEUE_FLUSH, null, null)
                    }
                    restartLoop()
                }
                override fun onError(error: Int) {
                    restartLoop()
                }
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            try {
                speechRecognizer?.startListening(intent)
            } catch (e: Exception) {
                restartLoop()
            }
        }
    }

    private fun restartLoop() {
        handler.postDelayed({ startListeningLoop() }, 600)
    }

    override fun onDestroy() {
        isRunning = false
        handler.removeCallbacksAndMessages(null)
        speechRecognizer?.destroy()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "JARVIS Background Service",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }
}
