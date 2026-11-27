package com.shahid.vivo

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.RecognitionListener
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.shahid.vivo.databinding.ActivityMainBinding
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {
    private lateinit var binding: ActivityMainBinding
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var currentReply = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        tts = TextToSpeech(this, this)
        binding.settingsButton.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
        binding.orbButton.setOnClickListener { startListening() }
        binding.sendButton.setOnClickListener {
            val text = binding.messageInput.text?.toString()?.trim().orEmpty()
            if (text.isNotBlank()) handleUserText(text)
        }
        binding.accessibilityButton.setOnClickListener { openAccessibilitySettings() }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 101)
        }
    }

    private fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            toast("Is phone par speech recognition available nahi hai.")
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 101)
            return
        }
        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { setStatus("Listening… bolo Jaan") }
            override fun onBeginningOfSpeech() { }
            override fun onRmsChanged(rmsdB: Float) { }
            override fun onBufferReceived(buffer: ByteArray?) { }
            override fun onEndOfSpeech() { setStatus("Thinking…") }
            override fun onError(error: Int) { setStatus("Ready"); toast("Awaaz clear nahi mili. Dobara try karo.") }
            override fun onResults(results: Bundle?) {
                val words = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!words.isNullOrBlank()) handleUserText(words) else setStatus("Ready")
            }
            override fun onPartialResults(partialResults: Bundle?) { }
            override fun onEvent(eventType: Int, params: Bundle?) { }
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            if (android.os.Build.VERSION.SDK_INT >= 34) {
                putExtra("android.speech.extra.ENABLE_LANGUAGE_DETECTION", true)
                putStringArrayListExtra("android.speech.extra.LANGUAGE_DETECTION_ALLOWED_LANGUAGES", arrayListOf("hi-IN", "en-IN"))
            }
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Vivo se baat karein")
        }
        speechRecognizer?.startListening(intent)
    }

    private fun handleUserText(text: String) {
        binding.messageInput.setText("")
        binding.replyText.text = "You: $text\n\nVivo soch rahi hai…"
        setStatus("Thinking…")
        lifecycleScope.launch {
            try {
                val screen = VivoAccessibilityService.instance?.readVisibleText().orEmpty()
                val result = GeminiHelper.ask(this@MainActivity, text, screen)
                currentReply = result.optString("reply", "Suno, mujhe dobara samjhao.")
                val action = ActionExecutor.parse(result)
                binding.replyText.text = "You: $text\n\nVivo: $currentReply"
                speak(currentReply)
                if (action.type != "NONE") confirmAndRun(action)
                else setStatus("Ready")
            } catch (e: Exception) {
                setStatus("Ready")
                val message = e.message ?: "Kuch problem aa gayi."
                binding.replyText.text = "Vivo: $message"
                speak(message)
            }
        }
    }

    private fun confirmAndRun(action: ActionExecutor.PendingAction) {
        val description = when (action.type) {
            "MAKE_CALL" -> "${action.value} ko call karna?"
            "SEND_WHATSAPP" -> "WhatsApp par ${action.value.ifBlank { "chat" }} ko yeh message draft karun?\n\n${action.message}\n\nMessage bhejne se pehle WhatsApp mein Send button aapko khud dabana hoga."
            "OPEN_APP" -> "${action.value} open karun?"
            "SEARCH_YOUTUBE" -> "YouTube par ${action.value} search karun?"
            "CLICK_TEXT" -> "Screen par '${action.value}' par tap karun?"
            "SCROLL" -> "Screen scroll karun?"
            "GO_HOME" -> "Home screen par jaun?"
            "GO_BACK" -> "Back jaun?"
            "READ_SCREEN" -> "Current screen ka visible text read karun?"
            else -> "Yeh action execute karun?"
        }
        AlertDialog.Builder(this)
            .setTitle("Vivo confirmation")
            .setMessage(description)
            .setNegativeButton("Cancel") { _, _ -> setStatus("Ready") }
            .setPositiveButton("Yes") { _, _ ->
                try {
                    val outcome = ActionExecutor.execute(this, action)
                    binding.replyText.append("\n\n$outcome")
                    if (outcome.isNotBlank()) speak(outcome)
                } catch (e: Exception) {
                    toast(e.message ?: "Action complete nahi hua.")
                }
                setStatus("Ready")
            }.show()
    }

    private fun speak(text: String) {
        if (ttsReady) {
            setStatus("Speaking…")
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "vivo_reply")
            binding.orbButton.postDelayed({ setStatus("Ready") }, 2500)
        } else setStatus("Ready")
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale("hi", "IN"))
            ttsReady = result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
            tts?.setSpeechRate(0.94f)
        }
    }

    private fun openAccessibilitySettings() {
        startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
        toast("Services list mein Vivo Accessibility enable karo.")
    }

    private fun setStatus(value: String) { binding.statusText.text = value }
    private fun toast(value: String) { Toast.makeText(this, value, Toast.LENGTH_LONG).show() }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
