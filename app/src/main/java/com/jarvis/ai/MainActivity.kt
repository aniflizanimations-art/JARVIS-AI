package com.jarvis.ai

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var language = "en-IN"
    private var torchOn = false
    private lateinit var status: TextView
    private lateinit var answer: TextView

    companion object {
        private const val MIC_PERMISSION = 101
        private const val CAMERA_PERMISSION = 102
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        buildInterface()
    }

    private fun buildInterface() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 64, 36, 36)
        }
        val heading = TextView(this).apply {
            text = "JARVIS"
            textSize = 34f
            setPadding(0, 0, 0, 12)
        }
        status = TextView(this).apply {
            text = "Assistant ready"
            textSize = 16f
            setPadding(0, 0, 0, 20)
        }
        answer = TextView(this).apply {
            text = "Choose your language, then tap the microphone."
            textSize = 18f
            setPadding(0, 24, 0, 24)
        }
        val languages = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        languages.addView(Button(this).apply {
            text = "English"
            setOnClickListener { setLanguage("en-IN") }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        languages.addView(Button(this).apply {
            text = "हिन्दी"
            setOnClickListener { setLanguage("hi-IN") }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        languages.addView(Button(this).apply {
            text = "తెలుగు"
            setOnClickListener { setLanguage("te-IN") }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        val mic = Button(this).apply {
            text = "🎙  TALK TO JARVIS"
            textSize = 19f
            setOnClickListener { startListening() }
        }
        layout.addView(heading)
        layout.addView(status)
        layout.addView(languages)
        layout.addView(mic)
        layout.addView(answer)
        setContentView(layout)
    }

    override fun onInit(result: Int) {
        if (result == TextToSpeech.SUCCESS) {
            applyTtsLanguage()
            speak("Hello. JARVIS is ready.")
        } else {
            status.text = "Text to speech is unavailable"
        }
    }

    private fun localeFor(code: String): Locale = when (code) {
        "hi-IN" -> Locale("hi", "IN")
        "te-IN" -> Locale("te", "IN")
        else -> Locale("en", "IN")
    }

    private fun setLanguage(code: String) {
        language = code
        applyTtsLanguage()
        status.text = "Language selected: $code"
        speak(when (code) {
            "hi-IN" -> "भाषा बदल दी गई है"
            "te-IN" -> "భాష మార్చబడింది"
            else -> "Language changed to English"
        })
    }

    private fun applyTtsLanguage() {
        val result = tts?.setLanguage(localeFor(language))
        if (result == TextToSpeech.LANG_MISSING_DATA ||
            result == TextToSpeech.LANG_NOT_SUPPORTED) {
            status.text = "This voice is not installed. Check Android text-to-speech settings."
        }
    }

    private fun startListening() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), MIC_PERMISSION)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            status.text = "Speech recognition service is unavailable on this phone."
            return
        }

        recognizer?.destroy()
        recognizer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(this)) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
        } else {
            SpeechRecognizer.createSpeechRecognizer(this)
        }

        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { status.text = "Listening..." }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { status.text = "Recognizing..." }
            override fun onError(error: Int) {
                status.text = "Didn't catch that. Tap the microphone and try again."
            }
            override fun onResults(results: Bundle?) {
                val phrase = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                if (phrase.isNullOrBlank()) {
                    status.text = "No speech detected."
                    return
                }
                answer.text = "You: $phrase"
                handleCommand(phrase.lowercase(Locale.ROOT))
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
        status.text = "Starting microphone..."
        recognizer?.startListening(intent)
    }

    private fun handleCommand(command: String) {
        when {
            command.contains("time") || command.contains("సమయం") || command.contains("समय") -> {
                val time = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
                respond("The time is $time")
            }
            command.contains("date") || command.contains("తేదీ") || command.contains("तारीख") -> {
                val date = SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(Date())
                respond("Today's date is $date")
            }
            command.contains("open settings") || command.contains("సెట్టింగ్స్") || command.contains("सेटिंग्स") -> {
                openSystemScreen(Settings.ACTION_SETTINGS, "Opening settings")
            }
            command.contains("wifi") || command.contains("వైఫై") || command.contains("वाईफाई") -> {
                openSystemScreen(Settings.ACTION_WIFI_SETTINGS, "Opening Wi-Fi settings")
            }
            command.contains("bluetooth") || command.contains("బ్లూటూత్") || command.contains("ब्लूटूथ") -> {
                openSystemScreen(Settings.ACTION_BLUETOOTH_SETTINGS, "Opening Bluetooth settings")
            }
            command.contains("flashlight") || command.contains("torch") ||
                command.contains("టార్చ్") || command.contains("टॉर्च") -> toggleFlashlight()
            command.contains("volume up") || command.contains("వాల్యూమ్ పెంచు") ||
                command.contains("आवाज़ बढ़ाओ") -> {
                val audio = getSystemService(AUDIO_SERVICE) as AudioManager
                audio.adjustVolume(AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                respond("Volume increased")
            }
            command.contains("volume down") || command.contains("వాల్యూమ్ తగ్గించు") ||
                command.contains("आवाज़ कम करो") -> {
                val audio = getSystemService(AUDIO_SERVICE) as AudioManager
                audio.adjustVolume(AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                respond("Volume decreased")
            }
            command.contains("alarm") || command.contains("అలారం") || command.contains("अलार्म") -> {
                openSystemScreen(AlarmClock.ACTION_SET_ALARM, "Opening alarm")
            }
            command.contains("timer") || command.contains("టైమర్") || command.contains("टाइमर") -> {
                openSystemScreen(AlarmClock.ACTION_SET_TIMER, "Opening timer")
            }
            command.contains("camera") || command.contains("కెమెరా") || command.contains("कैमरा") -> {
                openSystemScreen(android.provider.MediaStore.ACTION_IMAGE_CAPTURE, "Opening camera")
            }
            command.contains("youtube") || command.contains("యూట్యూబ్") || command.contains("यूट्यूब") ->
                openApp("com.google.android.youtube", "YouTube")
            command.contains("whatsapp") || command.contains("వాట్సాప్") || command.contains("व्हाट्सएप") ->
                openApp("com.whatsapp", "WhatsApp")
            command.contains("instagram") || command.contains("ఇన్‌స్టాగ్రామ్") || command.contains("इंस्टाग्राम") ->
                openApp("com.instagram.android", "Instagram")
            command.contains("chrome") || command.contains("క్రోమ్") || command.contains("क्रोम") ->
                openApp("com.android.chrome", "Chrome")
            command.contains("maps") || command.contains("మ్యాప్స్") || command.contains("मैप्स") ->
                openApp("com.google.android.apps.maps", "Maps")
            command.contains("hello") || command.contains("హలో") || command.contains("नमस्ते") ->
                respond("Hello! How can I help you?")
            else -> respond("I don't know that command yet. Try time, date, open YouTube, settings, Wi-Fi, Bluetooth, alarm, timer, flashlight or volume.")
        }
    }

    private fun openSystemScreen(action: String, message: String) {
        try {
            val intent = Intent(action)
            if (intent.resolveActivity(packageManager) != null) {
                respond(message)
                startActivity(intent)
            } else {
                respond("That screen is not available on this phone.")
            }
        } catch (_: Exception) {
            respond("I couldn't open that screen.")
        }
    }

    private fun openApp(packageName: String, appName: String) {
        try {
            val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
            if (launchIntent == null) {
                respond("$appName is not installed.")
            } else {
                respond("Opening $appName")
                startActivity(launchIntent)
            }
        } catch (_: Exception) {
            respond("I couldn't open $appName.")
        }
    }

    private fun toggleFlashlight() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.CAMERA), CAMERA_PERMISSION)
            return
        }
        try {
            val manager = getSystemService(CAMERA_SERVICE) as CameraManager
            val cameraId = manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id)
                    .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (cameraId == null) {
                respond("Flashlight is not available.")
                return
            }
            torchOn = !torchOn
            manager.setTorchMode(cameraId, torchOn)
            respond(if (torchOn) "Flashlight turned on" else "Flashlight turned off")
        } catch (_: Exception) {
            respond("I couldn't control the flashlight.")
        }
    }

    private fun respond(message: String) {
        answer.text = "JARVIS: $message"
        speak(message)
    }

    private fun speak(message: String) {
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "jarvis_voice")
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            when (requestCode) {
                MIC_PERMISSION -> startListening()
                CAMERA_PERMISSION -> toggleFlashlight()
            }
        } else {
            status.text = "Permission denied. Enable it in Android app settings."
        }
    }

    override fun onDestroy() {
        recognizer?.destroy()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
