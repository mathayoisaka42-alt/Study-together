package com.example.ui.screens.privateworkspace

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.DecryptedFolder
import com.example.data.model.DecryptedNote
import com.example.data.model.UiState
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.SuccessBanner
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.GoldAccent
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivateNotepadScreen(
    viewModel: PrivateWorkspaceViewModel,
    onBack: () -> Unit
) {
    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    val foldersState by viewModel.foldersState.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    val notes = (notesState as? UiState.Success)?.data ?: emptyList()
    val folders = (foldersState as? UiState.Success)?.data ?: emptyList()

    var editingNote by remember { mutableStateOf<DecryptedNote?>(null) }
    var isEditorOpen by remember { mutableStateOf(false) }

    if (isEditorOpen) {
        PrivateNoteEditorView(
            initialNote = editingNote,
            folders = folders,
            onSave = { id, folderId, title, body, pinned, silent, onId ->
                viewModel.saveNote(id, folderId, title, body, pinned, silent, onId)
            },
            onClose = { isEditorOpen = false }
        )
        return
    }

    var searchQuery by remember { mutableStateOf("") }
    var folderFilter by remember { mutableStateOf<String?>(null) }
    var deleteTarget by remember { mutableStateOf<DecryptedNote?>(null) }

    val filtered = remember(notes, searchQuery, folderFilter) {
        val q = searchQuery.trim().lowercase()
        notes.filter { note ->
            val matchFolder = folderFilter == null || note.folderId == folderFilter
            val matchQuery = q.isEmpty() ||
                note.title.lowercase().contains(q) ||
                note.body.lowercase().contains(q)
            matchFolder && matchQuery
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Private Notepad") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("notepad_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingNote = null
                    isEditorOpen = true
                },
                modifier = Modifier.testTag("notepad_new_note_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "New Private Note")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Spacer(Modifier.height(4.dp))
                actionMessage?.let { (ok, msg) ->
                    if (ok) SuccessBanner(msg, onDismiss = viewModel::clearMessage)
                    else ErrorBanner(msg, onDismiss = viewModel::clearMessage)
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search personal notes") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("notepad_search_input")
                )
            }

            if (folders.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = folderFilter == null,
                                onClick = { folderFilter = null },
                                label = { Text("All") }
                            )
                        }
                        items(folders, key = { it.id }) { folder ->
                            FilterChip(
                                selected = folderFilter == folder.id,
                                onClick = { folderFilter = folder.id },
                                label = { Text(folder.name) }
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.EditNote,
                        title = "No private notes yet",
                        subtitle = "Create a personal note. Everything is auto-saved and AES-256-GCM encrypted before leaving your device.",
                        actionLabel = "Create Note",
                        onAction = {
                            editingNote = null
                            isEditorOpen = true
                        }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { note ->
                    val folderName = folders.firstOrNull { it.id == note.folderId }?.name ?: "Default"
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                editingNote = note
                                isEditorOpen = true
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = folderName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Row {
                                    IconButton(
                                        onClick = {
                                            viewModel.saveNote(
                                                noteId = note.id,
                                                folderId = note.folderId,
                                                title = note.title,
                                                body = note.body,
                                                pinned = !note.pinned,
                                                silent = true
                                            )
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = if (note.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                            contentDescription = if (note.pinned) "Unpin note" else "Pin note",
                                            tint = if (note.pinned) GoldAccent else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { deleteTarget = note },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete note", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                            Text(note.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (note.body.isNotBlank()) {
                                Text(
                                    text = note.body,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "Created ${formatTimestamp(note.createdAt)} • Edited ${formatTimestamp(note.updatedAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete Private Note?",
            message = "Permanently delete '${target.title}'? This cannot be undone.",
            onConfirm = {
                viewModel.deleteNote(target.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PrivateNoteEditorView(
    initialNote: DecryptedNote?,
    folders: List<DecryptedFolder>,
    onSave: (
        noteId: String?,
        folderId: String,
        title: String,
        body: String,
        pinned: Boolean,
        silent: Boolean,
        onSavedId: (String) -> Unit
    ) -> Unit,
    onClose: () -> Unit
) {
    var activeNoteId by remember(initialNote?.id) { mutableStateOf(initialNote?.id) }
    var title by remember(initialNote?.id) { mutableStateOf(initialNote?.title ?: "") }
    var body by remember(initialNote?.id) { mutableStateOf(initialNote?.body ?: "") }
    var folderId by remember(initialNote?.id) { mutableStateOf(initialNote?.folderId ?: "default") }
    var pinned by remember(initialNote?.id) { mutableStateOf(initialNote?.pinned ?: false) }
    var saveStatusText by remember { mutableStateOf("All changes encrypted & saved") }
    var isDirty by remember { mutableStateOf(false) }

    // Debounced auto-save to protect against accidental loss of unsaved work
    LaunchedEffect(title, body, folderId, pinned) {
        if (!isDirty) return@LaunchedEffect
        if (title.isBlank() && body.isBlank()) return@LaunchedEffect
        saveStatusText = "Auto-saving..."
        delay(1200L)
        onSave(activeNoteId, folderId, title, body, pinned, true) { newId ->
            activeNoteId = newId
            isDirty = false
            saveStatusText = "Auto-saved (AES-256-GCM)"
        }
    }

    fun saveAndClose() {
        if (isDirty && (title.isNotBlank() || body.isNotBlank())) {
            onSave(activeNoteId, folderId, title, body, pinned, false) {
                onClose()
            }
        } else {
            onClose()
        }
    }

    BackHandler { saveAndClose() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(if (activeNoteId == null) "New Encrypted Note" else "Edit Note")
                        Text(saveStatusText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = ::saveAndClose, modifier = Modifier.testTag("note_editor_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Save and go back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            pinned = !pinned
                            isDirty = true
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = "Pin note",
                            tint = if (pinned) GoldAccent else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = {
                            onSave(activeNoteId, folderId, title, body, pinned, false) { newId ->
                                activeNoteId = newId
                                isDirty = false
                                saveStatusText = "Saved (AES-256-GCM)"
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("note_editor_save_button")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = "Save note")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (folders.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = folderId == "default",
                            onClick = { folderId = "default"; isDirty = true },
                            label = { Text("Default") }
                        )
                    }
                    items(folders, key = { it.id }) { folder ->
                        FilterChip(
                            selected = folderId == folder.id,
                            onClick = { folderId = folder.id; isDirty = true },
                            label = { Text(folder.name) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it; isDirty = true },
                label = { Text("Note Title") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("note_editor_title_input")
            )

            OutlinedTextField(
                value = body,
                onValueChange = { body = it; isDirty = true },
                label = { Text("Write your personal note...") },
                minLines = 12,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("note_editor_body_input")
            )

            initialNote?.let {
                Text(
                    text = "Created: ${formatTimestamp(it.createdAt)} • Last modified: ${formatTimestamp(it.updatedAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
