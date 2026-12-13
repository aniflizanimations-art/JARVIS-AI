package com.jarvis.ai

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.SearchManager
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.net.Uri
import android.graphics.Color
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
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
    private lateinit var micButton: Button

    companion object {
        private const val MIC_PERMISSION = 101
        private const val CAMERA_PERMISSION = 102
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildInterface()
        tts = TextToSpeech(this, this)
    }

    private fun buildInterface() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 48, 28, 28)
            setBackgroundColor(Color.rgb(10, 13, 20))
        }
        val heading = TextView(this).apply {
            text = "J.A.R.V.I.S"
            textSize = 32f
            letterSpacing = 0.12f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 4)
        }
        val subtitle = TextView(this).apply {
            text = "PERSONAL VOICE ASSISTANT"
            textSize = 11f
            letterSpacing = 0.18f
            setTextColor(Color.rgb(120, 190, 255))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 28)
        }
        status = TextView(this).apply {
            text = "SYSTEM READY"
            textSize = 13f
            letterSpacing = 0.08f
            setTextColor(Color.rgb(91, 220, 164))
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 18)
        }
        answer = TextView(this).apply {
            text = "Choose a language and tap the microphone to speak."
            textSize = 18f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(18, 24, 18, 24)
            setBackgroundColor(Color.rgb(22, 29, 42))
        }
        val languages = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 22, 0, 18)
        }
        languages.addView(makeButton("EN", true) { setLanguage("en-IN") }, weightParams())
        languages.addView(makeButton("हिन्दी", false) { setLanguage("hi-IN") }, weightParams())
        languages.addView(makeButton("తెలుగు", false) { setLanguage("te-IN") }, weightParams())

        micButton = makeButton("🎙  TALK TO JARVIS", true) { startListening() }.apply {
            textSize = 18f
            setPadding(12, 14, 12, 14)
        }
        val stopButton = makeButton("STOP LISTENING", false) { stopListening() }
        val hint = TextView(this).apply {
            text = "TRY: “What time is it?”, “Open Instagram”, “Turn on flashlight”, “Search for science facts”"
            textSize = 13f
            setTextColor(Color.rgb(170, 181, 198))
            gravity = Gravity.CENTER
            setPadding(8, 24, 8, 8)
        }

        root.addView(heading)
        root.addView(subtitle)
        root.addView(status)
        root.addView(answer, LinearLayout.LayoutParams(-1, 0, 1f).apply {
            height = 0
            weight = 1f
        })
        root.addView(languages)
        root.addView(micButton, LinearLayout.LayoutParams(-1, -2))
        root.addView(stopButton, LinearLayout.LayoutParams(-1, -2))
        root.addView(hint)
        setContentView(root)
    }

    private fun weightParams() = LinearLayout.LayoutParams(0, -2, 1f)

    private fun makeButton(label: String, primary: Boolean, action: () -> Unit): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            setTextColor(Color.WHITE)
            setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                if (primary) Color.rgb(28, 112, 190) else Color.rgb(43, 53, 69)
            ))
            setOnClickListener { action() }
        }
    }

    override fun onInit(result: Int) {
        if (result == TextToSpeech.SUCCESS) {
            applyTtsLanguage()
            speak(when (language) {
                "hi-IN" -> "नमस्ते। जार्विस तैयार है।"
                "te-IN" -> "నమస్కారం. జార్విస్ సిద్ధంగా ఉంది."
                else -> "Hello. JARVIS is ready."
            })
        } else {
            status.text = "TEXT TO SPEECH UNAVAILABLE"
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
        status.text = "LANGUAGE: $code"
        respond(when (code) {
            "hi-IN" -> "भाषा बदल दी गई है"
            "te-IN" -> "భాష మార్చబడింది"
            else -> "Language changed to English"
        })
    }

    private fun applyTtsLanguage() {
        val result = tts?.setLanguage(localeFor(language))
        if (result == TextToSpeech.LANG_MISSING_DATA ||
            result == TextToSpeech.LANG_NOT_SUPPORTED) {
            status.text = "VOICE DATA MISSING: CHECK ANDROID TTS SETTINGS"
        }
        tts?.setSpeechRate(1.0f)
    }

    private fun startListening() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), MIC_PERMISSION)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            status.text = "NO SPEECH SERVICE FOUND"
            respond("Speech recognition is not available on this phone.")
            return
        }

        stopListening()
        recognizer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(this)) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
        } else {
            SpeechRecognizer.createSpeechRecognizer(this)
        }

        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                status.text = "LISTENING..."
                micButton.text = "🎙  LISTENING"
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                status.text = "PROCESSING SPEECH..."
                micButton.text = "🎙  TALK TO JARVIS"
            }
            override fun onError(error: Int) {
                micButton.text = "🎙  TALK TO JARVIS"
                status.text = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                        "NO SPEECH DETECTED — TRY AGAIN"
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "MICROPHONE PERMISSION REQUIRED"
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "RECOGNITION NETWORK UNAVAILABLE"
                    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                    SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "LANGUAGE PACK NOT AVAILABLE"
                    else -> "VOICE RECOGNITION ERROR — PLEASE TRY AGAIN"
                }
            }
            override fun onResults(results: Bundle?) {
                micButton.text = "🎙  TALK TO JARVIS"
                val phrase = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                if (phrase.isNullOrBlank()) {
                    status.text = "NO SPEECH DETECTED"
                    return
                }
                answer.text = "YOU SAID\n$phrase"
                handleCommand(phrase.trim())
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
        status.text = "STARTING MICROPHONE..."
        try {
            recognizer?.startListening(intent)
        } catch (_: Exception) {
            status.text = "COULD NOT START MICROPHONE"
            micButton.text = "🎙  TALK TO JARVIS"
        }
    }

    private fun stopListening() {
        try { recognizer?.cancel() } catch (_: Exception) {}
        try { recognizer?.destroy() } catch (_: Exception) {}
        recognizer = null
        if (::micButton.isInitialized) micButton.text = "🎙  TALK TO JARVIS"
        if (::status.isInitialized) status.text = "SYSTEM READY"
    }

    private fun handleCommand(raw: String) {
        val command = raw.lowercase(Locale.ROOT)
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        when {
            containsAny(command, "what time", "time now", "current time", "समय", "టైమ్", "సమయం") -> {
                val time = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
                respond(if (language == "te-IN") "ఇప్పుడు సమయం $time" else if (language == "hi-IN") "अभी समय $time है" else "The time is $time")
            }
            containsAny(command, "what date", "today date", "date today", "तारीख", "తేదీ", "ఈరోజు తేదీ") -> {
                val date = SimpleDateFormat("dd MMMM yyyy", localeFor(language)).format(Date())
                respond(if (language == "te-IN") "ఈరోజు తేదీ $date" else if (language == "hi-IN") "आज की तारीख $date है" else "Today's date is $date")
            }
            containsAny(command, "open settings", "settings", "सेटिंग्स", "సెట్టింగ్స్") ->
                openSystemScreen(Settings.ACTION_SETTINGS, "Opening settings")
            containsAny(command, "wifi", "wi fi", "వైఫై", "वाईफाई") ->
                openSystemScreen(Settings.ACTION_WIFI_SETTINGS, "Opening Wi-Fi settings")
            containsAny(command, "bluetooth", "బ్లూటూత్", "ब्लूटूथ") ->
                openSystemScreen(Settings.ACTION_BLUETOOTH_SETTINGS, "Opening Bluetooth settings")
            containsAny(command, "flashlight", "torch", "టార్చ్", "टॉर्च") -> toggleFlashlight()
            containsAny(command, "volume up", "increase volume", "వాల్యూమ్ పెంచు", "आवाज़ बढ़ाओ") -> {
                val audio = getSystemService(AUDIO_SERVICE) as AudioManager
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                respond("Volume increased")
            }
            containsAny(command, "volume down", "decrease volume", "వాల్యూమ్ తగ్గించు", "आवाज़ कम करो") -> {
                val audio = getSystemService(AUDIO_SERVICE) as AudioManager
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                respond("Volume decreased")
            }
            containsAny(command, "set alarm", "alarm", "అలారం", "अलार्म") ->
                openSystemScreen(AlarmClock.ACTION_SET_ALARM, "Opening alarm")
            containsAny(command, "set timer", "timer", "టైమర్", "टाइमर") ->
                openSystemScreen(AlarmClock.ACTION_SET_TIMER, "Opening timer")
            containsAny(command, "camera", "కెమెరా", "कैमरा") ->
                openSystemScreen(android.provider.MediaStore.ACTION_IMAGE_CAPTURE, "Opening camera")
            containsAny(command, "calendar", "క్యాలెండర్", "कैलेंडर") ->
                openSystemScreen(Intent.ACTION_MAIN, "Opening calendar", "com.google.android.calendar")
            containsAny(command, "youtube", "యూట్యూబ్", "यूट्यूब") -> openApp("com.google.android.youtube", "YouTube")
            containsAny(command, "whatsapp", "వాట్సాప్", "व्हाट्सएप") -> openApp("com.whatsapp", "WhatsApp")
            containsAny(command, "instagram", "ఇన్‌స్టాగ్రామ్", "इंस्टाग्राम") -> openApp("com.instagram.android", "Instagram")
            containsAny(command, "chrome", "క్రోమ్", "क्रोम") -> openApp("com.android.chrome", "Chrome")
            containsAny(command, "maps", "google maps", "మ్యాప్స్", "मैप्स") -> openApp("com.google.android.apps.maps", "Google Maps")
            containsAny(command, "gmail", "జిమెయిల్", "जीमेल") -> openApp("com.google.android.gm", "Gmail")
            containsAny(command, "telegram", "టెలిగ్రామ్", "टेलीग्राम") -> openApp("org.telegram.messenger", "Telegram")
            containsAny(command, "calculator", "క్యాలిక్యులేటర్", "कैलकुलेटर") -> openCalculator()
            command.startsWith("search for ") || command.startsWith("google ") ||
                command.startsWith("find ") || command.startsWith("సెర్చ్ ") || command.startsWith("खोजो ") -> {
                val query = command.substringAfter("search for ", command.substringAfter("google ", command.substringAfter("find ", command.substringAfter("సెర్చ్ ", command.substringAfter("खोजो ", "")))))
                if (query.isBlank()) respond("Tell me what you want to search for.") else searchWeb(query)
            }
            containsAny(command, "hello", "hi jarvis", "హలో", "నమస్కారం", "नमस्ते", "हैलो") ->
                respond(when (language) {
                    "te-IN" -> "నమస్కారం! నేను మీకు ఎలా సహాయం చేయగలను?"
                    "hi-IN" -> "नमस्ते! मैं आपकी क्या मदद कर सकता हूँ?"
                    else -> "Hello! How can I help you?"
                })
            else -> respond("I heard: $raw. I don't have that action yet. Try time, date, open an app, search the web, Wi-Fi, Bluetooth, alarm, timer, flashlight or volume.")
        }
    }

    private fun containsAny(text: String, vararg phrases: String): Boolean =
        phrases.any { text.contains(it.lowercase(Locale.ROOT)) }

    private fun openSystemScreen(action: String, message: String, packageName: String? = null) {
        try {
            val intent = Intent(action)
            if (packageName != null) intent.setPackage(packageName)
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
            if (launchIntent == null) respond("$appName is not installed.")
            else {
                respond("Opening $appName")
                startActivity(launchIntent)
            }
        } catch (_: Exception) {
            respond("I couldn't open $appName.")
        }
    }

    private fun openCalculator() {
        val packages = listOf("com.google.android.calculator", "com.android.calculator2")
        for (packageName in packages) {
            val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
            if (launchIntent != null) {
                respond("Opening calculator")
                startActivity(launchIntent)
                return
            }
        }
        respond("A calculator app was not found.")
    }

    private fun searchWeb(query: String) {
        try {
            respond("Searching the web for $query")
            val webIntent = Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, query)
            if (webIntent.resolveActivity(packageManager) != null) {
                startActivity(webIntent)
            } else {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(query))))
            }
        } catch (_: Exception) {
            respond("I couldn't start the web search.")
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
                manager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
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
        if (::answer.isInitialized) answer.text = "JARVIS\n$message"
        status.text = "READY"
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
            status.text = "PERMISSION DENIED — ENABLE IT IN APP SETTINGS"
        }
    }

    override fun onDestroy() {
        stopListening()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
