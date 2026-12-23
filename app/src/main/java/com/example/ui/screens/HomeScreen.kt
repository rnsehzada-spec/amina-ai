package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.CalendarHelper
import com.example.data.model.AminaMode
import com.example.data.model.AsyncState
import com.example.data.model.ReminderItem
import com.example.data.model.TaskItem
import com.example.data.model.UserProfile
import com.example.data.model.WeatherSnapshot
import com.example.ui.components.AminaOrb
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonStatusPill
import com.example.ui.components.OrbVisualState
import com.example.ui.theme.AminaTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    profile: UserProfile?,
    weatherState: AsyncState<WeatherSnapshot>,
    tasksState: AsyncState<List<TaskItem>>,
    remindersState: AsyncState<List<ReminderItem>>,
    wakeWordEnabled: Boolean,
    onOpenVoice: () -> Unit,
    onOpenChatWithMode: (AminaMode) -> Unit,
    onOpenLibraryTab: (Int) -> Unit,
    onToggleTask: (TaskItem) -> Unit,
    onRefreshWeather: () -> Unit,
    onFetchWeatherCoords: (Double, Double) -> Unit
) {
    val colors = AminaTheme.colors
    val context = LocalContext.current

    var currentTime by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            currentTime = Date()
            delay(30_000L)
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            fetchLastCoarseLocation(context)?.let { (lat, lon) ->
                onFetchWeatherCoords(lat, lon)
            } ?: onRefreshWeather()
        } else {
            onRefreshWeather()
        }
    }

    val timeStr = remember(currentTime) {
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(currentTime)
    }
    val dateStr = remember(currentTime) {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(currentTime)
    }
    val greeting = remember(profile, currentTime) {
        if (!profile?.customGreeting.isNullOrBlank()) {
            profile!!.customGreeting
        } else {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            val prefix = when (hour) {
                in 5..11 -> "Good morning"
                in 12..16 -> "Good afternoon"
                in 17..21 -> "Good evening"
                else -> "Late night focus"
            }
            val name = profile?.displayName?.ifBlank { "Friend" } ?: "Friend"
            "$prefix, $name"
        }
    }

    val pendingTasks = (tasksState as? AsyncState.Success)?.data
        ?.filter { !it.completed }?.take(3).orEmpty()
    val upcomingReminders = (remindersState as? AsyncState.Success)?.data
        ?.filter { it.enabled }?.take(2).orEmpty()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "AMINA AI",
                        style = MaterialTheme.typography.labelLarge.copy(
                            brush = Brush.linearGradient(
                                listOf(colors.accentCyan, colors.accentPurple)
                            )
                        )
                    )
                    NeonStatusPill(
                        text = if (wakeWordEnabled) "HEY AMINA ON" else "ONLINE",
                        accentColor = if (wakeWordEnabled) colors.success else colors.accentCyan
                    )
                }
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$dateStr  •  $timeStr  •  ${profile?.languageEnum()?.label ?: "Auto"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Hero Orb Glass Stage
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .testTag("home_orb_card"),
                elevated = true,
                borderAccent = colors.accentCyan.copy(alpha = 0.6f),
                onClick = onOpenVoice
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AminaOrb(
                        state = OrbVisualState.IDLE,
                        size = 176.dp,
                        onClick = onOpenVoice
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tap to talk with AMINA",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Voice • Web Search • Vision • Coding • Tasks",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clickable(onClick = onOpenVoice)
                                .testTag("home_talk_button"),
                            shape = RoundedCornerShape(14.dp),
                            color = colors.accentCyan.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, colors.accentCyan.copy(alpha = 0.5f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Mic,
                                    contentDescription = null,
                                    tint = colors.accentCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(
                                    text = "Voice Mode",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clickable { onOpenChatWithMode(AminaMode.AUTO) }
                                .testTag("home_ask_button"),
                            shape = RoundedCornerShape(14.dp),
                            color = colors.accentPurple.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, colors.accentPurple.copy(alpha = 0.55f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = colors.accentPurple,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(
                                    text = "Ask AMINA",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // Live Weather & Clock Card
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(colors.accentBlue.copy(alpha = 0.35f), colors.accentCyan.copy(alpha = 0.25f))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WbSunny,
                                contentDescription = null,
                                tint = colors.accentCyan,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        when (weatherState) {
                            is AsyncState.Loading -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = colors.accentCyan
                                    )
                                    Text(
                                        text = "Fetching live weather…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            is AsyncState.Error -> {
                                Column {
                                    Text(
                                        text = "Weather unavailable",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = weatherState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.warning,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            is AsyncState.Success -> {
                                val w = weatherState.data
                                Column {
                                    Text(
                                        text = "${w.temperatureC.toInt()}°C • ${w.conditionLabel}",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${w.city} • H:${w.highC.toInt()}° L:${w.lowC.toInt()}° • Wind ${w.windKmh.toInt()} km/h",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    Row {
                        IconButton(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    fetchLastCoarseLocation(context)?.let { (lat, lon) ->
                                        onFetchWeatherCoords(lat, lon)
                                    } ?: onRefreshWeather()
                                } else {
                                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LocationOn,
                                contentDescription = "Use local weather",
                                tint = colors.accentCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = onRefreshWeather) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Refresh weather",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Quick Actions Grid
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Smart Capabilities",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    QuickActionTile(
                        icon = Icons.Outlined.Search,
                        title = "Web Search",
                        subtitle = "Live sources",
                        accent = colors.accentCyan,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenChatWithMode(AminaMode.SEARCH) }
                    )
                    QuickActionTile(
                        icon = Icons.Outlined.CameraAlt,
                        title = "Vision AI",
                        subtitle = "Scan photo",
                        accent = colors.accentBlue,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenChatWithMode(AminaMode.VISION) }
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    QuickActionTile(
                        icon = Icons.Outlined.Code,
                        title = "Coding",
                        subtitle = "Build & debug",
                        accent = colors.accentPurple,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenChatWithMode(AminaMode.CODING) }
                    )
                    QuickActionTile(
                        icon = Icons.Outlined.School,
                        title = "Research",
                        subtitle = "Study & learn",
                        accent = colors.accentMagenta,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenChatWithMode(AminaMode.RESEARCH) }
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    QuickActionTile(
                        icon = Icons.Outlined.Alarm,
                        title = "Reminders",
                        subtitle = "${upcomingReminders.size} active",
                        accent = colors.warning,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenLibraryTab(2) }
                    )
                    QuickActionTile(
                        icon = Icons.Outlined.CalendarToday,
                        title = "Calendar",
                        subtitle = "Add event",
                        accent = colors.success,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            CalendarHelper.openInsertEvent(context, "AMINA Planned Event")
                        }
                    )
                }
            }
        }

        // Today's Tasks Preview
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Daily Focus",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Open Library →",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.accentCyan,
                    modifier = Modifier
                        .clickable { onOpenLibraryTab(1) }
                        .padding(vertical = 8.dp, horizontal = 4.dp)
                )
            }
        }

        if (pendingTasks.isEmpty()) {
            item {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp),
                    onClick = { onOpenLibraryTab(1) }
                ) {
                    Text(
                        text = "All clear for today. Tap to add a task or schedule a reminder.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(pendingTasks, key = { it.id }) { task ->
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp),
                    cornerRadius = 16.dp
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        IconButton(onClick = { onToggleTask(task) }) {
                            Icon(
                                imageVector = if (task.completed) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                contentDescription = "Toggle task",
                                tint = if (task.completed) colors.success else colors.accentCyan
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${task.category} • ${task.priorityEnum().label} priority",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        borderAccent = accent.copy(alpha = 0.45f),
        onClick = onClick
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun fetchLastCoarseLocation(context: Context): Pair<Double, Double>? {
    return try {
        val manager = context.getSystemService(LocationManager::class.java) ?: return null
        val loc = manager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            ?: manager.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
        loc?.let { it.latitude to it.longitude }
    } catch (_: SecurityException) {
        null
    }
}
