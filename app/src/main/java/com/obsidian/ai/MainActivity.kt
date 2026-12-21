package com.obsidian.ai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

private val Obsidian = Color(0xFF090A0D)
private val Panel = Color(0xFF17191F)
private val Gold = Color(0xFFD6B56D)
private val Muted = Color(0xFF9A9BA2)

class MainActivity : ComponentActivity() {
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var voiceCallback: ((String) -> Unit)? = null

    private val microphonePermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        voiceCallback?.invoke(
            if (granted) "Microphone permission granted. Tap the microphone again to speak."
            else "Microphone permission was not granted."
        )
    }

    private val speechRecognition = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != RESULT_OK) {
            voiceCallback?.invoke("Speech input was cancelled.")
            return@registerForActivityResult
        }
        val spoken = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
        voiceCallback?.invoke(spoken?.takeIf { it.isNotBlank() } ?: "No speech was recognized. Try again.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        textToSpeech = TextToSpeech(this) { result ->
            ttsReady = result == TextToSpeech.SUCCESS
            if (ttsReady) {
                val preferredLocale = Locale.getDefault()
                val languageResult = textToSpeech?.setLanguage(preferredLocale)
                if (languageResult == TextToSpeech.LANG_MISSING_DATA ||
                    languageResult == TextToSpeech.LANG_NOT_SUPPORTED
                ) {
                    textToSpeech?.setLanguage(Locale.US)
                }
            }
        }

        setContent {
            ObsidianHome(
                onListen = { callback -> startVoiceRecognition(callback) },
                onRun = { command ->
                    LocalCommandRouter.execute(this, command).let { result ->
                        speak(result.message)
                        result.message
                    }
                },
                onSpeak = { message -> speak(message) }
            )
        }
    }

    private fun speak(message: String) {
        if (ttsReady && message.isNotBlank()) {
            textToSpeech?.speak(
                message,
                TextToSpeech.QUEUE_FLUSH,
                null,
                "obsidian-response"
            )
        }
    }

    override fun onDestroy() {
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        textToSpeech = null
        ttsReady = false
        voiceCallback = null
        super.onDestroy()
    }

    private fun startVoiceRecognition(callback: (String) -> Unit) {
        voiceCallback = callback
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            callback("Speech recognition service is not available on this device.")
            return
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to OBSIDIAN AI")
        }
        try {
            speechRecognition.launch(intent)
        } catch (_: Exception) {
            callback("Could not open the speech recognition interface.")
        }
    }
}

@Composable
private fun ObsidianHome(
    onListen: ((String) -> Unit) -> Unit,
    onRun: (String) -> String,
    onSpeak: (String) -> Unit
) {
    var prompt by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Offline command engine ready.") }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Obsidian,
        surface = Panel,
        primary = Gold,
        onBackground = Color(0xFFF4F0E7),
        onSurface = Color(0xFFF4F0E7)
    )) {
        Surface(Modifier.fillMaxSize(), color = Obsidian) {
            Column(
                Modifier.fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("OBSIDIAN", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                    Spacer(Modifier.width(7.dp))
                    Text("AI", color = Gold, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.size(8.dp).background(Gold, CircleShape))
                    Spacer(Modifier.width(7.dp))
                    Text("HYBRID READY", color = Muted, fontSize = 10.sp, letterSpacing = 1.2.sp)
                }

                Spacer(Modifier.height(44.dp))
                Box(Modifier.size(116.dp).background(Panel, CircleShape), contentAlignment = Alignment.Center) {
                    Text("O", color = Gold, fontSize = 58.sp, fontWeight = FontWeight.Light)
                }
                Spacer(Modifier.height(24.dp))
                Text("How can I help?", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(9.dp))
                Text(status, color = Muted, fontSize = 12.sp)

                Spacer(Modifier.weight(1f))
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Type a command…", color = Muted) },
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Gold,
                        unfocusedBorderColor = Color(0xFF343640),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        cursorColor = Gold
                    ),
                    minLines = 2
                )

                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            onListen { heard ->
                                prompt = heard
                                status = heard
                                onSpeak(heard)
                            }
                        },
                        modifier = Modifier.weight(1f).height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Gold)
                    ) { Text("MICROPHONE") }

                    Button(
                        onClick = { status = onRun(prompt) },
                        modifier = Modifier.weight(1f).height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Obsidian)
                    ) { Text("RUN COMMAND", fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    "OFFLINE: Settings • Wi-Fi • Bluetooth • Sound • Accessibility • selected apps",
                    color = Muted,
                    fontSize = 9.sp
                )
            }
        }
    }
}
