package com.example.ui.screens.privateworkspace

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.DecryptedFolder
import com.example.data.model.UiState
import com.example.security.InputValidators
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.FilePreviewDialog
import com.example.ui.components.SuccessBanner
import com.example.ui.theme.GoldAccent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivateFoldersScreen(
    viewModel: PrivateWorkspaceViewModel,
    onBack: () -> Unit
) {
    val foldersState by viewModel.foldersState.collectAsStateWithLifecycle()
    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    val filesState by viewModel.filesState.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    val folders = (foldersState as? UiState.Success)?.data ?: emptyList()
    val notes = (notesState as? UiState.Success)?.data ?: emptyList()
    val files = (filesState as? UiState.Success)?.data ?: emptyList()

    var showCreate by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<DecryptedFolder?>(null) }
    var deleteTarget by remember { mutableStateOf<DecryptedFolder?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Personal Folders") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreate = true },
                modifier = Modifier.testTag("private_folders_add_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Create Personal Folder")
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
                }
            }
            if (folders.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Folder,
                        title = "No personal folders yet",
                        subtitle = "Organize your private notes, books, and files into encrypted folders.",
                        actionLabel = "New Folder",
                        onAction = { showCreate = true }
                    )
                }
            } else {
                items(folders, key = { it.id }) { folder ->
                    val noteCount = notes.count { it.folderId == folder.id }
                    val fileCount = files.count { it.folderId == folder.id }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 12.dp)
                            ) {
                                Text(folder.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "$noteCount notes • $fileCount files",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { renameTarget = folder }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                Icon(Icons.Filled.DriveFileRenameOutline, contentDescription = "Rename folder")
                            }
                            IconButton(onClick = { deleteTarget = folder }, modifier = Modifier.minimumInteractiveComponentSize()) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete folder", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Create Encrypted Folder") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Folder Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = { viewModel.saveFolder(null, name) { showCreate = false } }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } }
        )
    }

    renameTarget?.let { target ->
        var name by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Folder") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Folder Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = { viewModel.saveFolder(target.id, name) { renameTarget = null } }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete Folder?",
            message = "Delete personal folder '${target.name}'?",
            onConfirm = {
                viewModel.deleteFolder(target.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivatePinsScreen(
    viewModel: PrivateWorkspaceViewModel,
    onBack: () -> Unit,
    onOpenNotepad: () -> Unit
) {
    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    val filesState by viewModel.filesState.collectAsStateWithLifecycle()

    val pinnedNotes = ((notesState as? UiState.Success)?.data ?: emptyList()).filter { it.pinned }
    val pinnedFiles = ((filesState as? UiState.Success)?.data ?: emptyList()).filter { it.pinned }
    var previewPayload by remember { mutableStateOf<Triple<String, String, ByteArray>?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Pinned Private Resources") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Spacer(Modifier.height(4.dp)) }

            if (pinnedNotes.isEmpty() && pinnedFiles.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.PushPin,
                        title = "Nothing pinned yet",
                        subtitle = "Pin important notes, books, pictures, or documents for quick access here."
                    )
                }
            } else {
                if (pinnedNotes.isNotEmpty()) {
                    item { Text("Pinned Notes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    items(pinnedNotes, key = { "pin_n_${it.id}" }) { note ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            onClick = onOpenNotepad
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.PushPin, contentDescription = null, tint = GoldAccent)
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 12.dp)
                                ) {
                                    Text(note.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(note.body, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                                }
                                TextButton(onClick = {
                                    viewModel.saveNote(note.id, note.folderId, note.title, note.body, false, true)
                                }) {
                                    Text("Unpin")
                                }
                            }
                        }
                    }
                }

                if (pinnedFiles.isNotEmpty()) {
                    item { Text("Pinned Files & Books", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    items(pinnedFiles, key = { "pin_f_${it.id}" }) { file ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            onClick = {
                                val bytes = viewModel.decryptFileForPreview(file)
                                if (bytes != null) previewPayload = Triple(file.fileName, file.mimeType, bytes)
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.PushPin, contentDescription = null, tint = GoldAccent)
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 12.dp)
                                ) {
                                    Text(file.fileName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(InputValidators.formatBytes(file.sizeBytes), style = MaterialTheme.typography.bodySmall)
                                }
                                TextButton(onClick = {
                                    viewModel.updateFileMeta(file, file.fileName, file.folderId, false)
                                }) {
                                    Text("Unpin")
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }

    previewPayload?.let { (name, mime, bytes) ->
        FilePreviewDialog(
            fileName = name,
            mimeType = mime,
            bytes = bytes,
            onDismiss = { previewPayload = null }
        )
    }
}
