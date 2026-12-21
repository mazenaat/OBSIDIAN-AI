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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.util.Locale

private val Obsidian = Color(0xFF090A0D)
private val Panel = Color(0xFF17191F)
private val Gold = Color(0xFFD6B56D)
private val Muted = Color(0xFF9A9BA2)

private data class ChatLine(val role: AiMessage.Role, val text: String)

class MainActivity : ComponentActivity() {
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var voiceCallback: ((String) -> Unit)? = null
    private lateinit var configStore: SecureAiConfigStore
    private lateinit var aiClient: OpenAiBackendClient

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
        configStore = SecureAiConfigStore(this)
        aiClient = OpenAiBackendClient(configStore)
        textToSpeech = TextToSpeech(this) { result ->
            ttsReady = result == TextToSpeech.SUCCESS
            if (ttsReady) {
                val languageResult = textToSpeech?.setLanguage(Locale.getDefault())
                if (languageResult == TextToSpeech.LANG_MISSING_DATA ||
                    languageResult == TextToSpeech.LANG_NOT_SUPPORTED
                ) textToSpeech?.setLanguage(Locale.US)
            }
        }

        setContent {
            ObsidianHome(
                isConfigured = configStore.load() != null,
                onSaveConfig = { url, token -> configStore.save(CloudAiConfig(url, token)) },
                onSend = { prompt, history, onResult ->
                    lifecycleScope.launch {
                        val messages = buildList {
                            add(AiMessage(AiMessage.Role.SYSTEM,
                                "You are OBSIDIAN AI, a helpful personal assistant. Reply in the user's language. Be accurate, clear, and honest about limitations."))
                            history.takeLast(16).forEach { add(AiMessage(it.role, it.text)) }
                            add(AiMessage(AiMessage.Role.USER, prompt))
                        }
                        when (val result = aiClient.respond(messages)) {
                            is AiEngineResult.Success -> {
                                speak(result.reply.text)
                                onResult(result.reply.text, null)
                            }
                            is AiEngineResult.Failure -> onResult(null, result.reason)
                        }
                    }
                },
                onListen = { callback -> startVoiceRecognition(callback) }
            )
        }
    }

    private fun speak(message: String) {
        if (ttsReady && message.isNotBlank()) {
            textToSpeech?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "obsidian-response")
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
        try { speechRecognition.launch(intent) }
        catch (_: Exception) { callback("Could not open the speech recognition interface.") }
    }
}

@Composable
private fun ObsidianHome(
    isConfigured: Boolean,
    onSaveConfig: (String, String) -> Boolean,
    onSend: (String, List<ChatLine>, (String?, String?) -> Unit) -> Unit,
    onListen: ((String) -> Unit) -> Unit
) {
    var prompt by remember { mutableStateOf("") }
    var lines by remember { mutableStateOf(listOf<ChatLine>()) }
    var status by remember { mutableStateOf(if (isConfigured) "Cloud connection configured" else "Connect your private backend to begin") }
    var configured by remember { mutableStateOf(isConfigured) }
    var busy by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(!isConfigured) }
    var backendUrl by remember { mutableStateOf("") }
    var accessToken by remember { mutableStateOf("") }
    var configError by remember { mutableStateOf<String?>(null) }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Obsidian, surface = Panel, primary = Gold,
        onBackground = Color(0xFFF4F0E7), onSurface = Color(0xFFF4F0E7)
    )) {
        Surface(Modifier.fillMaxSize(), color = Obsidian) {
            Column(
                Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("OBSIDIAN", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                    Spacer(Modifier.width(7.dp))
                    Text("AI", color = Gold, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Text(if (configured) "CLOUD READY" else "NOT CONNECTED", color = if (configured) Gold else Muted, fontSize = 9.sp)
                    TextButton(onClick = { showSettings = true }) { Text("SETUP", color = Gold) }
                }
                Text(status, color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp))
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    if (lines.isEmpty()) {
                        item {
                            Column(Modifier.fillMaxWidth().padding(top = 60.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(94.dp).background(Panel, CircleShape), contentAlignment = Alignment.Center) {
                                    Text("O", color = Gold, fontSize = 52.sp, fontWeight = FontWeight.Light)
                                }
                                Spacer(Modifier.height(20.dp))
                                Text("Your intelligence, connected.", color = Color.White, fontSize = 20.sp)
                                Spacer(Modifier.height(8.dp))
                                Text("Ask OBSIDIAN anything.", color = Muted, fontSize = 12.sp)
                            }
                        }
                    }
                    items(lines) { line ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement =
                            if (line.role == AiMessage.Role.USER) Arrangement.End else Arrangement.Start) {
                            Surface(
                                color = if (line.role == AiMessage.Role.USER) Color(0xFF28251D) else Panel,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.widthIn(max = 320.dp)
                            ) {
                                Text(line.text, color = Color(0xFFF4F0E7), modifier = Modifier.padding(14.dp), fontSize = 14.sp)
                            }
                        }
                    }
                    if (busy) item { Text("OBSIDIAN is thinking…", color = Gold, fontSize = 12.sp) }
                }
                OutlinedTextField(
                    value = prompt, onValueChange = { prompt = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Message OBSIDIAN…", color = Muted) },
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Gold, unfocusedBorderColor = Color(0xFF343640),
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = Gold
                    ),
                    minLines = 1, maxLines = 4
                )
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        onListen { heard -> prompt = heard; status = "Voice input received — tap SEND" }
                    }, modifier = Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(14.dp)) {
                        Text("MIC", color = Gold)
                    }
                    Button(
                        enabled = configured && !busy && prompt.isNotBlank(),
                        onClick = {
                            val question = prompt.trim()
                            val prior = lines
                            lines = prior + ChatLine(AiMessage.Role.USER, question)
                            prompt = ""
                            busy = true
                            status = "Sending securely through your backend…"
                            onSend(question, prior) { answer, error ->
                                busy = false
                                if (answer != null) {
                                    lines = lines + ChatLine(AiMessage.Role.ASSISTANT, answer)
                                    status = "Connected to OpenAI"
                                } else {
                                    lines = lines.dropLast(1)
                                    prompt = question
                                    status = error ?: "Request failed"
                                }
                            }
                        },
                        modifier = Modifier.weight(2f).height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Obsidian)
                    ) { Text(if (busy) "WAIT…" else "SEND", fontWeight = FontWeight.Bold) }
                }
            }
        }
        if (showSettings) {
            AlertDialog(
                onDismissRequest = { if (configured) showSettings = false },
                title = { Text("Connect OpenAI") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Enter your deployed private backend URL and its app access token. Your OpenAI API key stays on the server and must never be placed in this app.", color = Muted, fontSize = 12.sp)
                        OutlinedTextField(value = backendUrl, onValueChange = { backendUrl = it }, label = { Text("Backend URL") }, singleLine = true)
                        OutlinedTextField(
                            value = accessToken, onValueChange = { accessToken = it },
                            label = { Text("App access token") }, singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                        )
                        configError?.let { Text(it, color = Color(0xFFFF8A80), fontSize = 12.sp) }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        val url = backendUrl.trim().trimEnd('/')
                        if (!url.startsWith("https://")) configError = "Backend URL must use HTTPS."
                        else if (accessToken.isBlank()) configError = "Enter the backend app access token."
                        else if (onSaveConfig(url, accessToken)) {
                            configured = true
                            status = "Backend settings saved. Test by sending a message."
                            showSettings = false
                            configError = null
                        } else configError = "Could not securely save the settings."
                    }) { Text("SAVE", color = Gold) }
                },
                dismissButton = {
                    TextButton(onClick = { if (configured) showSettings = false }) { Text("CANCEL") }
                },
                containerColor = Panel,
                titleContentColor = Color.White,
                textContentColor = Color.White
            )
        }
    }
}
