package com.jarvis.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var webView: WebView
    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var isTenglish = true
    private var isFun = true

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        }

        tts = TextToSpeech(this, this)
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)

        webView = WebView(this)
        setContentView(webView)

        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.allowFileAccess = true

        webView.addJavascriptInterface(JarvisBridge(), "JarvisNative")
        webView.loadUrl("file:///android_asset/index.html")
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

    private fun speak(text: String) {
        selectMaleVoice()
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, null)
    }

    private fun replyToUi(reply: String) {
        val safe = reply.replace("'", "\\'").replace("\n", " ")
        runOnUiThread {
            webView.evaluateJavascript("window.onJarvisReply('$safe');", null)
        }
        speak(reply)
    }

    private fun generateReply(cmd: String): String {
        val lower = cmd.lowercase()
        val timeStr = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
        return if (isTenglish) {
            when {
                lower.contains("hello") || lower.contains("hi") || lower.contains("hey") || lower.contains("mawa") ->
                    if (isFun) "Cheppu mawa! Em scene eeroju? Full josh lo unna!" else "Hello mawa, cheppu em cheyali?"
                lower.contains("time") || lower.contains("samayam") ->
                    "Ippudu time $timeStr mawa!"
                lower.contains("joke") || lower.contains("comedy") ->
                    "Mawa, naku WiFi lekapothe kopam vastundi... endukante naadi logic kaadu, lag ayipoye mind!"
                lower.contains("ela unnav") || lower.contains("how are you") ->
                    if (isFun) "Bindaas ga unna mawa! Nuvvu ela unnav, chai ayyinda?" else "Nenu bane unna mawa. Nuvvu ela unnav?"
                else ->
                    if (isFun) "Super mawa! \"$cmd\" meedha ventane work chesthunna, nuvvu chill avvu!" else "Arthamayyindi mawa. \"$cmd\" process chesthunna."
            }
        } else {
            when {
                lower.contains("hello") || lower.contains("hi") || lower.contains("hey") ->
                    if (isFun) "Hey Boss! All systems charged and ready to roll!" else "Hello Boss. How can I assist you?"
                lower.contains("time") ->
                    "It is currently $timeStr, Boss."
                lower.contains("joke") ->
                    "Why did the AI go to therapy, Boss? Too many unresolved dependencies!"
                else ->
                    if (isFun) "Got it, Boss! Working on \"$cmd\" — grab a chai meanwhile!" else "Understood, Boss. Processing \"$cmd\"."
            }
        }
    }

    inner class JarvisBridge {
        @JavascriptInterface
        fun onToggle(key: String, value: Boolean) {
            if (key == "te") isTenglish = value
            if (key == "fun") isFun = value
            if (key == "lock") {
                val serviceIntent = Intent(this@MainActivity, JarvisService::class.java)
                if (value) {
                    ContextCompat.startForegroundService(this@MainActivity, serviceIntent)
                } else {
                    stopService(serviceIntent)
                }
            }
        }

        @JavascriptInterface
        fun processCommand(text: String, te: Boolean, funMode: Boolean) {
            isTenglish = te
            isFun = funMode
            replyToUi(generateReply(text))
        }

        @JavascriptInterface
        fun startVoice(te: Boolean) {
            isTenglish = te
            runOnUiThread {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (te) "en-IN" else "en-US")
                }
                speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                    override fun onResults(results: Bundle?) {
                        val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                        if (!spoken.isNullOrEmpty()) {
                            replyToUi(generateReply(spoken))
                        }
                    }
                    override fun onError(error: Int) {
                        replyToUi(if (isTenglish) "Vinapadaledu mawa, malli cheppu." else "Didn't catch that, Boss. Try again.")
                    }
                    override fun onReadyForSpeech(params: Bundle?) {}
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}
                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
                speechRecognizer?.startListening(intent)
            }
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        speechRecognizer?.destroy()
        super.onDestroy()
    }
}
