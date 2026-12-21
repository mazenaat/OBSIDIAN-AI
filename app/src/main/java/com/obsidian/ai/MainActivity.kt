package com.obsidian.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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

private val Obsidian = Color(0xFF090A0D)
private val Panel = Color(0xFF17191F)
private val Gold = Color(0xFFD6B56D)
private val Muted = Color(0xFF9A9BA2)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ObsidianHome() }
    }
}

@Composable
private fun ObsidianHome() {
    var prompt by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Ready when you are.") }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Obsidian, surface = Panel, primary = Gold,
        onBackground = Color(0xFFF4F0E7), onSurface = Color(0xFFF4F0E7)
    )) {
        Surface(Modifier.fillMaxSize(), color = Obsidian) {
            Column(
                Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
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
                    Text("HYBRID", color = Muted, fontSize = 10.sp, letterSpacing = 1.5.sp)
                }
                Spacer(Modifier.height(58.dp))
                Box(
                    Modifier.size(116.dp).background(Panel, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("O", color = Gold, fontSize = 58.sp, fontWeight = FontWeight.Light)
                }
                Spacer(Modifier.height(25.dp))
                Text("How can I help?", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(9.dp))
                Text(status, color = Muted, fontSize = 13.sp)
                Spacer(Modifier.weight(1f))
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Give OBSIDIAN a task…", color = Muted) },
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Gold, unfocusedBorderColor = Color(0xFF343640),
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        cursorColor = Gold
                    ),
                    minLines = 2
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        status = if (prompt.isBlank()) "Type a task first." else
                            "Task received. Execution engine is the next build stage."
                    },
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Obsidian)
                ) {
                    Text("START TASK", fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                }
                Spacer(Modifier.height(18.dp))
                Text("ON-DEVICE CONTROL  •  USER IN CONTROL", color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
            }
        }
    }
}
