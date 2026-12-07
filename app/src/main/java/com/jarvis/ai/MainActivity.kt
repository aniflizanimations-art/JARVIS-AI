
package com.jarvis.ai

import android.app.Activity
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.hardware.camera2.CameraManager
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.Settings
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.RecognitionListener
import android.speech.tts.TextToSpeech
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {

    private var speechRecognizer: SpeechRecognizer? = null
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

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 60, 32, 32)
        }

        val heading = TextView(this).apply {
            text = "JARVIS AI"
            textSize = 32f
        }

        status = TextView(this).apply {
            text = "Your assistant is ready"
            textSize = 18f
        }

        answer = TextView(this).apply {
            text = "Choose a language and tap the microphone."
            textSize = 18f
        }

        val english = Button(this).apply {
            text = "English"
            setOnClickListener { setLanguage("en-IN") }
        }

        val hindi = Button(this).apply {
            text = "हिन्दी"
            setOnClickListener { setLanguage("hi-IN") }
        }

        val telugu = Button(this).apply {
            text = "తెలుగు"
            setOnClickListener { setLanguage("te-IN") }
        }

        val microphone = Button(this).apply {
            text = "🎙 TALK TO JARVIS"
            textSize = 20f
            setOnClickListener { startListening() }
        }

        layout.addView(heading)
        layout.addView(status)
        layout.addView(english)
        layout.addView(hindi)
        layout.addView(telugu)
        layout.addView(microphone)
        layout.addView(answer)

        setContentView(layout)
    }

    override fun onInit(result: Int) {
        if (result == TextToSpeech.SUCCESS) {
            tts?.language = Locale("en", "IN")
            speak("Hello. JARVIS is ready.")
        }
    }

    private fun setLanguage(code: String) {
        language = code
        val locale = when (code) {
            "hi-IN" -> Locale("hi", "IN")
            "te-IN" -> Locale("te", "IN")
            else -> Locale("en", "IN")
        }

        tts?.language = locale
        status.text = "Language: $code"
        speak("Language changed")
    }

    private fun startListening() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                arrayOf(Manifest.permission.RECORD_AUDIO),
                MIC_PERMISSION
            )
            return
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            status.text = "Speech recognition is unavailable"
            return
        }

        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)

        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                status.text = "Listening..."
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                status.text = "Processing..."
            }

            override fun onError(error: Int) {
                status.text = "Couldn't hear you. Tap the microphone again."
            }

            override fun onResults(results: Bundle?) {
                val words = results?.getStringArrayList(
                    SpeechRecognizer.RESULTS_RECOGNITION
                )
                val command = words?.firstOrNull() ?: return
                answer.text = "You: $command"
                handleCommand(command.lowercase(Locale.ROOT))
            }

            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

        speechRecognizer?.startListening(intent)
    }

    private fun handleCommand(command: String) {
        when {
            command.contains("time") || command.contains("సమయం") ||
                command.contains("समय") -> {
                val time = SimpleDateFormat("hh:mm a", Locale.getDefault())
                    .format(Date())
                respond("The time is $time")
            }

            command.contains("date") || command.contains("తేదీ") ||
                command.contains("तारीख") -> {
                val date = SimpleDateFormat("dd MMMM yyyy", Locale.getDefault())
                    .format(Date())
                respond("Today's date is $date")
            }

            command.contains("open settings") ||
                command.contains("సెట్టింగ్స్") ||
                command.contains("सेटिंग्स") -> {
                respond("Opening settings")
                startActivity(Intent(Settings.ACTION_SETTINGS))
            }

            command.contains("flashlight") ||
                command.contains("torch") ||
                command.contains("టార్చ్") ||
                command.contains("टॉर्च") -> {
                toggleFlashlight()
            }

            command.contains("volume up") ||
                command.contains("వాల్యూమ్ పెంచు") ||
                command.contains("आवाज़ बढ़ाओ") -> {
                val audio = getSystemService(AUDIO_SERVICE) as AudioManager
                audio.adjustVolume(
                    AudioManager.ADJUST_RAISE,
                    AudioManager.FLAG_SHOW_UI
                )
                respond("Volume increased")
            }

            command.contains("volume down") ||
                command.contains("వాల్యూమ్ తగ్గించు") ||
                command.contains("आवाज़ कम करो") -> {
                val audio = getSystemService(AUDIO_SERVICE) as AudioManager
                audio.adjustVolume(
                    AudioManager.ADJUST_LOWER,
                    AudioManager.FLAG_SHOW_UI
                )
                respond("Volume decreased")
            }

            command.contains("set alarm") ||
                command.contains("alarm") ||
                command.contains("అలారం") ||
                command.contains("अलार्म") -> {
                respond("Opening alarm settings")
                startActivity(Intent(AlarmClock.ACTION_SET_ALARM))
            }

            command.contains("timer") ||
                command.contains("టైమర్") ||
                command.contains("टाइमर") -> {
                respond("Opening timer")
                startActivity(Intent(AlarmClock.ACTION_SET_TIMER))
            }

            command.contains("hello") || command.contains("హలో") ||
                command.contains("नमस्ते") -> {
                respond("Hello! How can I help you?")
            }

            else -> {
                respond("Sorry, I don't know that command yet.")
            }
        }
    }

    private fun toggleFlashlight() {
        if (checkSelfPermission(Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                arrayOf(Manifest.permission.CAMERA),
                CAMERA_PERMISSION
            )
            return
        }

        try {
            val cameraManager = getSystemService(CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList.firstOrNull {
                cameraManager.getCameraCharacteristics(it)
                    .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE)
                    == true
            }

            if (cameraId == null) {
                respond("Flashlight is not available")
                return
            }

            torchOn = !torchOn
            cameraManager.setTorchMode(cameraId, torchOn)
            respond(if (torchOn) "Flashlight turned on" else "Flashlight turned off")

        } catch (e: Exception) {
            respond("I couldn't control the flashlight")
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

        if (grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            when (requestCode) {
                MIC_PERMISSION -> startListening()
                CAMERA_PERMISSION -> toggleFlashlight()
            }
        } else {
            status.text = "Permission denied"
        }
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
