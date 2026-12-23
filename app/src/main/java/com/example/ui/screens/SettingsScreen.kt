package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AminaLanguage
import com.example.data.model.ThemeMode
import com.example.data.model.UserProfile
import com.example.service.VoiceOption
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonStatusPill
import com.example.ui.theme.AminaTheme
import com.google.firebase.auth.FirebaseUser

@Composable
fun SettingsScreen(
    user: FirebaseUser?,
    profile: UserProfile?,
    availableVoices: List<VoiceOption>,
    onSetTheme: (ThemeMode) -> Unit,
    onSetLanguage: (AminaLanguage) -> Unit,
    onUpdateProfile: (Map<String, Any?>, String?) -> Unit,
    onSetWakeWord: (Boolean) -> Unit,
    onTestVoice: (String) -> Unit,
    onRefreshWeatherCity: (String) -> Unit,
    onClearChats: () -> Unit,
    onClearMemories: () -> Unit,
    onSignOut: () -> Unit
) {
    val colors = AminaTheme.colors
    val context = LocalContext.current

    var nameInput by remember(profile?.displayName) { mutableStateOf(profile?.displayName ?: user?.displayName.orEmpty()) }
    var greetingInput by remember(profile?.customGreeting) { mutableStateOf(profile?.customGreeting.orEmpty()) }
    var cityInput by remember(profile?.weatherCity) { mutableStateOf(profile?.weatherCity ?: "New Delhi") }
    var speechRate by remember(profile?.speechRate) { mutableStateOf((profile?.speechRate ?: 1.0).toFloat()) }
    var speechPitch by remember(profile?.speechPitch) { mutableStateOf((profile?.speechPitch ?: 1.0).toFloat()) }

    val wakePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result[Manifest.permission.RECORD_AUDIO] == true) {
            onSetWakeWord(true)
        }
    }

    val micGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    val camGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    val locGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else true

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
            ) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Personalize AMINA AI, voice, language & privacy",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Profile Card
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                borderAccent = colors.accentCyan.copy(alpha = 0.5f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (user?.photoUrl != null) {
                        AsyncImage(
                            model = user.photoUrl,
                            contentDescription = stringResource(R.string.cd_user_avatar),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(colors.accentCyan, colors.accentPurple))),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = (profile?.displayName?.firstOrNull() ?: 'A').uppercase(),
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile?.displayName ?: user?.displayName ?: "AMINA User",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = user?.email ?: "Signed in with Google",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("sign_out_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.error.copy(alpha = 0.5f))
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Logout,
                            contentDescription = null,
                            tint = colors.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(stringResource(R.string.sign_out), color = colors.error)
                    }
                }
            }
        }

        // Theme & Language
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
            ) {
                Text("Appearance", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val activeTheme = profile?.themeEnum() ?: ThemeMode.DARK
                    ThemeMode.entries.forEach { mode ->
                        val selected = activeTheme == mode
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSetTheme(mode) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) colors.accentCyan.copy(alpha = 0.2f) else colors.backgroundTop.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, if (selected) colors.accentCyan else colors.glassBorder)
                        ) {
                            Text(
                                text = mode.label.split(" ").last(),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) colors.accentCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 12.dp).padding(horizontal = 6.dp),
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text("Language (Hindi • English • Hinglish)", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val activeLang = profile?.languageEnum() ?: AminaLanguage.AUTO
                    AminaLanguage.entries.forEach { lang ->
                        val selected = activeLang == lang
                        Surface(
                            modifier = Modifier.clickable { onSetLanguage(lang) },
                            shape = CircleShape,
                            color = if (selected) colors.accentPurple.copy(alpha = 0.22f) else colors.backgroundTop.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, if (selected) colors.accentPurple else colors.glassBorder)
                        ) {
                            Text(
                                text = lang.nativeLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) colors.accentPurple else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        }

        // Personalization & Weather City
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
            ) {
                Text("Personalization", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Your preferred name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = greetingInput,
                    onValueChange = { greetingInput = it },
                    label = { Text("Custom greeting (optional)") },
                    placeholder = { Text("e.g., Welcome back, Boss!") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = cityInput,
                    onValueChange = { cityInput = it },
                    label = { Text("Weather city") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        val safeName = nameInput.trim().ifBlank { "Friend" }
                        val safeCity = cityInput.trim().ifBlank { "New Delhi" }
                        onUpdateProfile(
                            mapOf(
                                "displayName" to safeName,
                                "customGreeting" to greetingInput.trim().take(200),
                                "weatherCity" to safeCity.take(100)
                            ),
                            "Preferences saved"
                        )
                        onRefreshWeatherCity(safeCity)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentCyan, contentColor = Color(0xFF001A24)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save Personalization", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Voice & Wake Word Settings
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
            ) {
                Text("Voice & Speech", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-speak AI replies", style = MaterialTheme.typography.bodyMedium)
                        Text("Read chat responses aloud automatically", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = profile?.autoSpeak ?: false,
                        onCheckedChange = { onUpdateProfile(mapOf("autoSpeak" to it), null) }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Hey AMINA Wake-Word Service", style = MaterialTheme.typography.bodyMedium)
                        Text("Foreground microphone listener with persistent notification", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = profile?.wakeWordEnabled ?: false,
                        onCheckedChange = { enable ->
                            if (enable) {
                                val perms = buildList {
                                    add(Manifest.permission.RECORD_AUDIO)
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        add(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }.toTypedArray()
                                wakePermLauncher.launch(perms)
                            } else {
                                onSetWakeWord(false)
                            }
                        }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("Speech Speed: ${"%.2f".format(speechRate)}x", style = MaterialTheme.typography.bodySmall, color = colors.accentCyan)
                Slider(
                    value = speechRate,
                    onValueChange = { speechRate = it },
                    onValueChangeFinished = {
                        onUpdateProfile(mapOf("speechRate" to speechRate.toDouble()), null)
                    },
                    valueRange = 0.6f..1.6f,
                    colors = SliderDefaults.colors(thumbColor = colors.accentCyan, activeTrackColor = colors.accentCyan)
                )

                Text("Voice Pitch: ${"%.2f".format(speechPitch)}x", style = MaterialTheme.typography.bodySmall, color = colors.accentPurple)
                Slider(
                    value = speechPitch,
                    onValueChange = { speechPitch = it },
                    onValueChangeFinished = {
                        onUpdateProfile(mapOf("speechPitch" to speechPitch.toDouble()), null)
                    },
                    valueRange = 0.7f..1.4f,
                    colors = SliderDefaults.colors(thumbColor = colors.accentPurple, activeTrackColor = colors.accentPurple)
                )

                if (availableVoices.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Installed Voices", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        availableVoices.take(10).forEach { voice ->
                            val selected = profile?.voiceName == voice.id
                            Surface(
                                modifier = Modifier.clickable {
                                    onUpdateProfile(mapOf("voiceName" to voice.id), "Voice updated")
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) colors.accentCyan.copy(alpha = 0.2f) else colors.backgroundTop.copy(alpha = 0.35f),
                                border = BorderStroke(1.dp, if (selected) colors.accentCyan else colors.glassBorder)
                            ) {
                                Text(
                                    text = voice.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) colors.accentCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { onTestVoice("Namaste! I am AMINA AI, your intelligent personal companion.") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Outlined.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Test AMINA Voice")
                }
            }
        }

        // Privacy & Permissions Hub
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
            ) {
                Text("Privacy & Device Status", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NeonStatusPill("MIC: ${if (micGranted) "ON" else "OFF"}", if (micGranted) colors.success else colors.warning)
                    NeonStatusPill("CAM: ${if (camGranted) "ON" else "OFF"}", if (camGranted) colors.success else colors.warning)
                    NeonStatusPill("LOC: ${if (locGranted) "ON" else "OFF"}", if (locGranted) colors.success else colors.warning)
                    NeonStatusPill("NOTIF: ${if (notifGranted) "ON" else "OFF"}", if (notifGranted) colors.success else colors.warning)
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onClearChats,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, colors.error.copy(alpha = 0.45f))
                    ) {
                        Icon(Icons.Outlined.DeleteSweep, contentDescription = null, tint = colors.error, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Clear Chats", color = colors.error)
                    }
                    OutlinedButton(
                        onClick = onClearMemories,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.5f))
                    ) {
                        Icon(Icons.Outlined.DeleteSweep, contentDescription = null, tint = colors.warning, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Clear Memory", color = colors.warning)
                    }
                }
            }
        }
    }
}
