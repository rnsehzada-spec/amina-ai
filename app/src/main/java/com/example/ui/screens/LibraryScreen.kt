package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CalendarHelper
import com.example.data.model.AsyncState
import com.example.data.model.Conversation
import com.example.data.model.MemoryItem
import com.example.data.model.ReminderItem
import com.example.data.model.SavedNote
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.example.ui.components.GlassCard
import com.example.ui.components.NeonStatusPill
import com.example.ui.components.SourceChipsRow
import com.example.ui.theme.AminaTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LibraryScreen(
    initialTab: Int,
    conversationsState: AsyncState<List<Conversation>>,
    tasksState: AsyncState<List<TaskItem>>,
    remindersState: AsyncState<List<ReminderItem>>,
    memoriesState: AsyncState<List<MemoryItem>>,
    savedNotesState: AsyncState<List<SavedNote>>,
    onOpenConversation: (String) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onTogglePinConversation: (Conversation) -> Unit,
    onAddTask: (String, String, TaskPriority, String) -> Unit,
    onToggleTask: (TaskItem) -> Unit,
    onDeleteTask: (String) -> Unit,
    onAddReminder: (String, String, Long) -> Unit,
    onToggleReminder: (ReminderItem) -> Unit,
    onDeleteReminder: (ReminderItem) -> Unit,
    onAddMemory: (String, String) -> Unit,
    onToggleMemory: (MemoryItem) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onDeleteNote: (String) -> Unit
) {
    val colors = AminaTheme.colors
    val context = LocalContext.current
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 3)) }
    var searchQuery by remember { mutableStateOf("") }

    var showTaskDialog by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var showMemoryDialog by remember { mutableStateOf(false) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        showReminderDialog = true
    }

    val tabs = listOf("Chats", "Tasks", "Reminders", "Memory")

    val conversations = (conversationsState as? AsyncState.Success)?.data.orEmpty()
        .filter { searchQuery.isBlank() || it.title.contains(searchQuery, true) || it.lastMessagePreview.contains(searchQuery, true) }
    val tasks = (tasksState as? AsyncState.Success)?.data.orEmpty()
        .filter { searchQuery.isBlank() || it.title.contains(searchQuery, true) }
    val reminders = (remindersState as? AsyncState.Success)?.data.orEmpty()
        .filter { searchQuery.isBlank() || it.title.contains(searchQuery, true) }
    val memories = (memoriesState as? AsyncState.Success)?.data.orEmpty()
    val notes = (savedNotesState as? AsyncState.Success)?.data.orEmpty()
        .filter { searchQuery.isBlank() || it.title.contains(searchQuery, true) || it.content.contains(searchQuery, true) }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (selectedTab in 1..3) {
                FloatingActionButton(
                    onClick = {
                        when (selectedTab) {
                            1 -> showTaskDialog = true
                            2 -> {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    showReminderDialog = true
                                }
                            }
                            3 -> showMemoryDialog = true
                        }
                    },
                    containerColor = colors.accentCyan,
                    contentColor = Color(0xFF001A24),
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .testTag("library_fab")
                ) {
                    Icon(imageVector = Icons.Outlined.Add, contentDescription = "Add item")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .padding(top = 12.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Library",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    placeholder = { Text("Search chats, tasks, reminders…") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tabs.forEachIndexed { idx, label ->
                        val active = selectedTab == idx
                        Surface(
                            modifier = Modifier
                                .clickable { selectedTab = idx }
                                .testTag("library_tab_$idx"),
                            shape = CircleShape,
                            color = if (active) colors.accentCyan.copy(alpha = 0.2f) else colors.glassSurface,
                            border = BorderStroke(1.dp, if (active) colors.accentCyan else colors.glassBorder)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) colors.accentCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(top = 6.dp, bottom = 84.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        if (conversations.isEmpty()) {
                            item { EmptyLibraryCard("No saved chats yet. Start a conversation with AMINA!") }
                        } else {
                            items(conversations, key = { it.id }) { conv ->
                                GlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { onOpenConversation(conv.id) }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = conv.title,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                NeonStatusPill(text = conv.modeEnum().label, showDot = false)
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = conv.lastMessagePreview.ifBlank { "Tap to resume conversation" },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(onClick = { onTogglePinConversation(conv) }) {
                                            Icon(
                                                imageVector = Icons.Outlined.PushPin,
                                                contentDescription = "Pin chat",
                                                tint = if (conv.pinned) colors.accentCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(onClick = { onDeleteConversation(conv.id) }) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = stringResource(R.string.cd_delete),
                                                tint = colors.error,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    1 -> {
                        if (tasks.isEmpty()) {
                            item { EmptyLibraryCard("No tasks yet. Tap + to create a daily task.") }
                        } else {
                            items(tasks, key = { it.id }) { task ->
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { onToggleTask(task) }) {
                                            Icon(
                                                imageVector = if (task.completed) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                                contentDescription = "Toggle complete",
                                                tint = if (task.completed) colors.success else colors.accentCyan
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = task.title,
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "${task.category} • ${task.priorityEnum().label}${if (task.notes.isNotBlank()) " • ${task.notes}" else ""}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(onClick = { onDeleteTask(task.id) }) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = stringResource(R.string.cd_delete),
                                                tint = colors.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    2 -> {
                        if (reminders.isEmpty()) {
                            item { EmptyLibraryCard("No reminders scheduled. Tap + to set a notification alert.") }
                        } else {
                            items(reminders, key = { it.id }) { rem ->
                                val timeLabel = remember(rem.triggerAtMs) {
                                    SimpleDateFormat("EEE, MMM d • h:mm a", Locale.getDefault())
                                        .format(Date(rem.triggerAtMs))
                                }
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = rem.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = timeLabel,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.accentCyan
                                            )
                                            if (rem.notes.isNotBlank()) {
                                                Text(
                                                    text = rem.notes,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        IconButton(onClick = {
                                            CalendarHelper.openInsertEvent(context, rem.title, rem.notes, rem.triggerAtMs)
                                        }) {
                                            Icon(
                                                imageVector = Icons.Outlined.CalendarToday,
                                                contentDescription = stringResource(R.string.cd_add_calendar),
                                                tint = colors.accentPurple,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Switch(
                                            checked = rem.enabled,
                                            onCheckedChange = { onToggleReminder(rem) }
                                        )
                                        IconButton(onClick = { onDeleteReminder(rem) }) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = stringResource(R.string.cd_delete),
                                                tint = colors.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    3 -> {
                        item {
                            Text(
                                text = "User-Approved Memories",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.accentCyan
                            )
                        }
                        if (memories.isEmpty()) {
                            item { EmptyLibraryCard("Add facts or preferences you want AMINA to remember across conversations.") }
                        } else {
                            items(memories, key = { it.id }) { mem ->
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = mem.fact,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = mem.category,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.accentPurple
                                            )
                                        }
                                        Switch(
                                            checked = mem.approved,
                                            onCheckedChange = { onToggleMemory(mem) }
                                        )
                                        IconButton(onClick = { onDeleteMemory(mem.id) }) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = stringResource(R.string.cd_delete),
                                                tint = colors.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Saved Answers & Research",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.accentPurple
                            )
                        }
                        if (notes.isEmpty()) {
                            item { EmptyLibraryCard("Bookmark any AMINA reply from Chat to keep it here.") }
                        } else {
                            items(notes, key = { it.id }) { note ->
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            NeonStatusPill(text = note.tag, accentColor = colors.accentPurple, showDot = false)
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = note.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = note.content,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 4,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (note.sources.isNotEmpty()) {
                                                Spacer(modifier = Modifier.height(6.dp))
                                                SourceChipsRow(sources = note.sources)
                                            }
                                        }
                                        IconButton(onClick = { onDeleteNote(note.id) }) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = stringResource(R.string.cd_delete),
                                                tint = colors.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTaskDialog) {
        AddTaskDialog(
            onDismiss = { showTaskDialog = false },
            onSave = { title, notesText, priority, category ->
                onAddTask(title, notesText, priority, category)
                showTaskDialog = false
            }
        )
    }

    if (showReminderDialog) {
        AddReminderDialog(
            onDismiss = { showReminderDialog = false },
            onSave = { title, notesText, triggerMs ->
                onAddReminder(title, notesText, triggerMs)
                showReminderDialog = false
            }
        )
    }

    if (showMemoryDialog) {
        AddMemoryDialog(
            onDismiss = { showMemoryDialog = false },
            onSave = { fact, category ->
                onAddMemory(fact, category)
                showMemoryDialog = false
            }
        )
    }
}

@Composable
private fun EmptyLibraryCard(message: String) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AddTaskDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, TaskPriority, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Personal") }
    var priority by remember { mutableStateOf(TaskPriority.MEDIUM) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Daily Task") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Task title") }, singleLine = true)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (optional)") })
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TaskPriority.entries.forEach { p ->
                        Surface(
                            modifier = Modifier.clickable { priority = p },
                            shape = RoundedCornerShape(10.dp),
                            color = if (priority == p) AminaTheme.colors.accentCyan.copy(alpha = 0.25f) else Color.Transparent,
                            border = BorderStroke(1.dp, if (priority == p) AminaTheme.colors.accentCyan else AminaTheme.colors.glassBorder)
                        ) {
                            Text(
                                text = p.label,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (title.isNotBlank()) onSave(title, notes, priority, category) },
                enabled = title.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddReminderDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, Long) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var delayMinutes by remember { mutableIntStateOf(30) }
    val options = listOf(10 to "10m", 30 to "30m", 60 to "1h", 180 to "3h", 1440 to "Tomorrow")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Schedule Reminder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Remind me to…") }, singleLine = true)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (optional)") })
                Text("Notify in:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    options.forEach { (mins, label) ->
                        Surface(
                            modifier = Modifier.clickable { delayMinutes = mins },
                            shape = RoundedCornerShape(10.dp),
                            color = if (delayMinutes == mins) AminaTheme.colors.accentCyan.copy(alpha = 0.25f) else Color.Transparent,
                            border = BorderStroke(1.dp, if (delayMinutes == mins) AminaTheme.colors.accentCyan else AminaTheme.colors.glassBorder)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(title, notes, System.currentTimeMillis() + delayMinutes * 60_000L)
                    }
                },
                enabled = title.isNotBlank()
            ) { Text("Schedule") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddMemoryDialog(
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var fact by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Preference") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Approved Memory") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = fact,
                    onValueChange = { fact = it },
                    label = { Text("What should AMINA remember?") },
                    placeholder = { Text("e.g., Explain coding concepts in Hinglish") }
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (fact.isNotBlank()) onSave(fact, category) },
                enabled = fact.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = AminaTheme.colors.accentCyan, contentColor = Color(0xFF001A24))
            ) { Text("Remember") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
