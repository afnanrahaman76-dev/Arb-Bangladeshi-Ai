package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.example.data.AppDatabase
import com.example.data.ChatRepository
import com.example.ui.ChatScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.ChatViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: ChatViewModel
    private var textToSpeech: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null

    // State parameters for Text to Speech tracking
    private var isSpeaking by mutableStateOf(false)
    private var speakingMessageId by mutableStateOf<Int?>(null)

    // Dynamic Permission request launcher
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            startSpeechRecognizer()
        } else {
            viewModel.setSttStatus("মাইক্রোফোন পারমিশন ছাড়া ভয়েস ইনপুট সম্ভব নয়।")
            lifecycleScope.launch {
                delay(3000)
                viewModel.setSttStatus(null)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // 1. Initialize DB and Repository
        val database = AppDatabase.getDatabase(this)
        val repository = ChatRepository(database.chatDao())

        // 2. Instantiate ViewModel with Factory
        val factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return ChatViewModel(application, repository) as T
            }
        }
        viewModel = ViewModelProvider(this, factory)[ChatViewModel::class.java]

        // 3. Initialize native Android TextToSpeech (Bangla)
        textToSpeech = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                // Set language to Bangla
                val result = textToSpeech?.setLanguage(Locale("bn", "BD"))
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    // Try Bangla (India) if Bangladesh isn't preinstalled
                    textToSpeech?.setLanguage(Locale("bn", "IN"))
                }
            }
        }

        // 4. Initialize native Android SpeechRecognizer
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)

        // 5. Render Compose view tree
        setContent {
            val isDarkMode by viewModel.isDarkMode.collectAsState()

            MyApplicationTheme(darkTheme = isDarkMode) {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    // Make sure Scaffold insets don't interfere
                    ChatScreen(
                        viewModel = viewModel,
                        onStartSpeechToText = { checkPermissionAndStartSTT() },
                        onStopSpeechToText = { stopSpeechRecognizer() },
                        onSpeakText = { text -> playTextToSpeech(text) },
                        onStopSpeakText = { stopTextToSpeech() },
                        isSpeaking = isSpeaking,
                        speakingMessageId = speakingMessageId
                    )
                }
            }
        }
    }

    // --- Speech To Text (STT) Processing ---

    private fun checkPermissionAndStartSTT() {
        val permission = Manifest.permission.RECORD_AUDIO
        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
            startSpeechRecognizer()
        } else {
            requestPermissionLauncher.launch(permission)
        }
    }

    private fun startSpeechRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            viewModel.setSttStatus("ভয়েস রিকগনিশন আপনার ডিভাইসে উপলব্ধ নেই")
            return
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "bn-BD")
            putExtra(RecognizerIntent.EXTRA_SUPPORTED_LANGUAGES, arrayOf("bn-BD", "en-US"))
        }

        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                viewModel.setSttStatus("শুনছি...")
            }

            override fun onBeginningOfSpeech() {
                viewModel.setSttStatus("বলুন...")
            }

            override fun onRmsChanged(rmsdB: Float) {}

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                viewModel.setSttStatus("প্রসেস হচ্ছে...")
            }

            override fun onError(error: Int) {
                val errText = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "কোনো শব্দ শোনা যায়নি"
                    SpeechRecognizer.ERROR_AUDIO -> "অডিও রিকর্ডিং ত্রুটি"
                    SpeechRecognizer.ERROR_NETWORK -> "নেটওয়ার্ক কানেকশন ত্রুটি"
                    else -> "দুঃখিত, আবার চেষ্টা করুন"
                }
                viewModel.setSttStatus(errText)
                lifecycleScope.launch {
                    delay(2500)
                    viewModel.setSttStatus(null)
                }
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!matches.isNullOrEmpty()) {
                    val spokenText = matches[0]
                    viewModel.setSttStatus(spokenText)
                } else {
                    viewModel.setSttStatus(null)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {}

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        speechRecognizer?.startListening(intent)
    }

    private fun stopSpeechRecognizer() {
        speechRecognizer?.stopListening()
        viewModel.setSttStatus(null)
    }

    // --- Text To Speech (TTS) Processing ---

    private fun playTextToSpeech(text: String) {
        textToSpeech?.stop()
        isSpeaking = true
        // Set unique utterance ID to track progress
        speakingMessageId = text.hashCode()

        textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}

            override fun onDone(utteranceId: String?) {
                runOnUiThread {
                    isSpeaking = false
                    speakingMessageId = null
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                runOnUiThread {
                    isSpeaking = false
                    speakingMessageId = null
                }
            }
        })

        textToSpeech?.speak(text, TextToSpeech.QUEUE_FLUSH, null, speakingMessageId.toString())
    }

    private fun stopTextToSpeech() {
        textToSpeech?.stop()
        isSpeaking = false
        speakingMessageId = null
    }

    // --- Lifecycle Cleanup ---

    override fun onDestroy() {
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        speechRecognizer?.destroy()
        super.onDestroy()
    }
}
