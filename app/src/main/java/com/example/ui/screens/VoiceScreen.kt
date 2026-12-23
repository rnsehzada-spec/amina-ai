package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.AminaLanguage
import com.example.data.model.UserProfile
import com.example.service.VoiceEngineState
import com.example.ui.components.AminaOrb
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonStatusPill
import com.example.ui.components.OrbVisualState
import com.example.ui.components.SourceChipsRow
import com.example.ui.theme.AminaTheme
import com.example.viewmodel.VoiceTurn

@Composable
fun VoiceScreen(
    profile: UserProfile?,
    voiceState: VoiceEngineState,
    amplitude: Float,
    partialTranscript: String,
    isThinking: Boolean,
    errorMessage: String?,
    engineErrorMessage: String?,
    turns: List<VoiceTurn>,
    autoStartListening: Boolean,
    onAutoStartConsumed: () -> Unit,
    onStartListening: () -> Unit,
    onPauseOrResume: () -> Unit,
    onStopAll: () -> Unit,
    onRestart: () -> Unit,
    onToggleContinuous: (Boolean) -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onCycleLanguage: (AminaLanguage) -> Unit
) {
    val context = LocalContext.current
    val colors = AminaTheme.colors
    var permissionDeniedNote by remember { mutableStateOf<String?>(null) }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedNote = null
            onStartListening()
        } else {
            permissionDeniedNote = "Microphone permission is required for live voice conversations."
        }
    }

    val wakePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val micOk = result[Manifest.permission.RECORD_AUDIO] == true
        if (micOk) {
            permissionDeniedNote = null
            onToggleWakeWord(true)
        } else {
            permissionDeniedNote = "Allow microphone permission to enable Hey AMINA."
        }
    }

    fun requestMicAndListen() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            onStartListening()
        } else {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(autoStartListening) {
        if (autoStartListening) {
            onAutoStartConsumed()
            requestMicAndListen()
        }
    }

    val orbState = when {
        isThinking -> OrbVisualState.THINKING
        voiceState == VoiceEngineState.LISTENING -> OrbVisualState.LISTENING
        voiceState == VoiceEngineState.SPEAKING -> OrbVisualState.SPEAKING
        else -> OrbVisualState.IDLE
    }

    val statusText = when {
        isThinking -> "THINKING…"
        voiceState == VoiceEngineState.LISTENING -> "LISTENING"
        voiceState == VoiceEngineState.SPEAKING -> "SPEAKING"
        voiceState == VoiceEngineState.PAUSED -> "PAUSED"
        voiceState == VoiceEngineState.ERROR -> "READY TO RETRY"
        else -> "READY"
    }

    val listState = rememberLazyListState()
    LaunchedEffect(turns.size) {
        if (turns.isNotEmpty()) {
            listState.animateScrollToItem(turns.size - 1)
        }
    }

    val activeLang = profile?.languageEnum() ?: AminaLanguage.AUTO

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Voice Companion",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Natural two-way conversation",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                modifier = Modifier
                    .clickable {
                        val all = AminaLanguage.entries
                        val next = all[(all.indexOf(activeLang) + 1) % all.size]
                        onCycleLanguage(next)
                    }
                    .testTag("voice_language_chip"),
                shape = CircleShape,
                color = colors.accentPurple.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, colors.accentPurple.copy(alpha = 0.45f))
            ) {
                Text(
                    text = activeLang.nativeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.accentPurple,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        NeonStatusPill(
            text = statusText,
            accentColor = when (orbState) {
                OrbVisualState.LISTENING -> colors.accentCyan
                OrbVisualState.THINKING -> colors.accentPurple
                OrbVisualState.SPEAKING -> colors.success
                OrbVisualState.IDLE -> colors.accentBlue
            }
        )

        // Hero Interactive Orb
        AminaOrb(
            state = orbState,
            size = 220.dp,
            amplitude = amplitude,
            onClick = {
                if (voiceState == VoiceEngineState.LISTENING) onStopAll() else requestMicAndListen()
            }
        )

        if (partialTranscript.isNotBlank() && voiceState == VoiceEngineState.LISTENING) {
            Text(
                text = "\"$partialTranscript\"",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.accentCyan,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .padding(bottom = 8.dp)
            )
        }

        val shownError = permissionDeniedNote ?: errorMessage ?: engineErrorMessage
        if (!shownError.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.error.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, colors.error.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 620.dp)
                    .padding(bottom = 8.dp)
            ) {
                Text(
                    text = shownError,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        // Live Voice Transcript Feed
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 680.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            if (turns.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Try saying:\n• \"Aaj ka weather kaisa hai?\"\n• \"Summarize quantum computing simply\"\n• \"मुझे कल सुबह के लिए एक प्लान बताओ\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(turns, key = { it.id }) { turn ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (turn.isUser) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (turn.isUser) {
                                colors.accentBlue.copy(alpha = 0.24f)
                            } else {
                                colors.glassSurfaceElevated
                            },
                            border = BorderStroke(
                                1.dp,
                                if (turn.isUser) colors.accentCyan.copy(alpha = 0.45f) else colors.glassBorder
                            ),
                            modifier = Modifier.widthIn(max = 320.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = if (turn.isUser) "You" else "AMINA",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (turn.isUser) colors.accentCyan else colors.accentPurple
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = turn.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (turn.sources.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    SourceChipsRow(sources = turn.sources)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Voice Modes Strip
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp),
            cornerRadius = 18.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Continuous",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Switch(
                        checked = profile?.continuousVoice ?: true,
                        onCheckedChange = onToggleContinuous,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF001A24),
                            checkedTrackColor = colors.accentCyan
                        )
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Hey AMINA",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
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
                                onToggleWakeWord(false)
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF001A24),
                            checkedTrackColor = colors.success
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Control Dock: Restart | Big Mic | Pause/Resume | Stop
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ControlCircleButton(
                icon = Icons.Outlined.Refresh,
                contentDescription = stringResource(R.string.cd_voice_restart),
                tint = colors.accentCyan,
                onClick = onRestart
            )

            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            if (voiceState == VoiceEngineState.LISTENING) {
                                listOf(colors.error, colors.accentPurple)
                            } else {
                                listOf(colors.accentCyan, colors.accentBlue, colors.accentPurple)
                            }
                        )
                    )
                    .clickable {
                        if (voiceState == VoiceEngineState.LISTENING) onStopAll() else requestMicAndListen()
                    }
                    .testTag("voice_mic_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (voiceState == VoiceEngineState.LISTENING) Icons.Outlined.Stop else Icons.Outlined.Mic,
                    contentDescription = stringResource(R.string.cd_voice_mic),
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }

            ControlCircleButton(
                icon = if (voiceState == VoiceEngineState.PAUSED) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                contentDescription = stringResource(R.string.cd_voice_pause),
                tint = colors.accentPurple,
                onClick = onPauseOrResume
            )

            ControlCircleButton(
                icon = Icons.Outlined.Stop,
                contentDescription = stringResource(R.string.cd_voice_stop),
                tint = colors.error,
                onClick = onStopAll
            )
        }
    }
}

@Composable
private fun ControlCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = tint.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.4f))
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.size(52.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
