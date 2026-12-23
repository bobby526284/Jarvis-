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
import java.util.Locale

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var webView: WebView
    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var isTelugu = true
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
            tts?.language = if (isTelugu) Locale("te", "IN") else Locale.US
        }
    }

    private fun speak(text: String) {
        tts?.language = if (isTelugu) Locale("te", "IN") else Locale.US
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
        return if (isTelugu) {
            when {
                lower.contains("hello") || lower.contains("hi") || lower.contains("నమస్కారం") ->
                    if (isFun) "నమస్కారం బాస్! ఎక్కడికెళ్తున్నాం ఈరోజు? ఫుల్ జోష్ లో ఉన్నా!" else "నమస్కారం బాస్, చెప్పండి ఏం చేయాలి?"
                lower.contains("time") || lower.contains("సమయం") ->
                    "ఇప్పుడు సమయం ${java.text.SimpleDateFormat("hh:mm a", Locale.getDefault()).format(java.util.Date())} బాస్!"
                lower.contains("joke") || lower.contains("జోక్") ->
                    "బాస్, నాకు వైఫై కనెక్షన్ లేకపోతే కోపం వస్తుంది... ఎందుకంటే నాది లాజిక్ కాదు, లాగ్ అయిపోయే మైండ్!"
                else ->
                    if (isFun) "సూపర్ బాస్! \"$cmd\" గురించి వెంటనే చూస్తున్నా, మీరు చిల్ అవ్వండి!" else "అర్థమైంది బాస్. \"$cmd\" ప్రాసెస్ చేస్తున్నాను."
            }
        } else {
            when {
                lower.contains("hello") || lower.contains("hi") ->
                    if (isFun) "Hey Boss! All systems charged and ready to roll!" else "Hello Boss. How can I assist you?"
                lower.contains("time") ->
                    "It is currently ${java.text.SimpleDateFormat("hh:mm a", Locale.getDefault()).format(java.util.Date())}, Boss."
                lower.contains("joke") ->
                    "Why did the AI go to therapy, Boss? Because it had too many unresolved dependencies!"
                else ->
                    if (isFun) "Got it, Boss! Working on \"$cmd\" — grab a chai meanwhile!" else "Understood, Boss. Processing \"$cmd\"."
            }
        }
    }

    inner class JarvisBridge {
        @JavascriptInterface
        fun onToggle(key: String, value: Boolean) {
            if (key == "te") isTelugu = value
            if (key == "fun") isFun = value
        }

        @JavascriptInterface
        fun processCommand(text: String, te: Boolean, funMode: Boolean) {
            isTelugu = te
            isFun = funMode
            replyToUi(generateReply(text))
        }

        @JavascriptInterface
        fun startVoice(te: Boolean) {
            isTelugu = te
            runOnUiThread {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (te) "te-IN" else "en-IN")
                }
                speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                    override fun onResults(results: Bundle?) {
                        val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                        if (!spoken.isNullOrEmpty()) {
                            replyToUi(generateReply(spoken))
                        }
                    }
                    override fun onError(error: Int) {
                        replyToUi(if (isTelugu) "వినపడలేదు బాస్, మళ్ళీ చెప్పండి." else "Didn't catch that, Boss. Try again.")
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
