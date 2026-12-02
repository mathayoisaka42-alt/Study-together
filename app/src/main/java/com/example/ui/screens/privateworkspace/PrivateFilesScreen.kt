package com.example.ui.screens.privateworkspace

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.data.model.DecryptedFile
import com.example.data.model.PickedFilePayload
import com.example.data.model.UiState
import com.example.security.InputValidators
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.FileAttachmentPickerBar
import com.example.ui.components.FilePreviewDialog
import com.example.ui.components.SuccessBanner
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.GoldAccent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivateFilesScreen(
    viewModel: PrivateWorkspaceViewModel,
    initialCategoryFilter: String = "ALL",
    onBack: () -> Unit
) {
    val filesState by viewModel.filesState.collectAsStateWithLifecycle()
    val foldersState by viewModel.foldersState.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    val files = (filesState as? UiState.Success)?.data ?: emptyList()
    val folders = (foldersState as? UiState.Success)?.data ?: emptyList()

    var searchQuery by remember { mutableStateOf("") }
    var categoryFilter by remember(initialCategoryFilter) { mutableStateOf(initialCategoryFilter) }
    var folderFilter by remember { mutableStateOf<String?>(null) }
    var showUploadDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<DecryptedFile?>(null) }
    var deleteTarget by remember { mutableStateOf<DecryptedFile?>(null) }
    var previewPayload by remember { mutableStateOf<Triple<String, String, ByteArray>?>(null) }

    val filtered = remember(files, searchQuery, folderFilter, categoryFilter) {
        val q = searchQuery.trim().lowercase()
        files.filter { file ->
            val matchFolder = folderFilter == null || file.folderId == folderFilter
            val matchCategory = when (categoryFilter) {
                "BOOKS" -> file.mimeType.contains("pdf", ignoreCase = true) ||
                    file.mimeType.startsWith("text/", ignoreCase = true) ||
                    file.mimeType.contains("document", ignoreCase = true) ||
                    file.mimeType.contains("word", ignoreCase = true)
                "PICTURES" -> file.mimeType.startsWith("image/", ignoreCase = true)
                else -> true
            }
            val matchQuery = q.isEmpty() ||
                file.fileName.lowercase().contains(q) ||
                file.mimeType.lowercase().contains(q)
            matchFolder && matchCategory && matchQuery
        }
    }

    val screenTitle = when (categoryFilter) {
        "BOOKS" -> "My Books"
        "PICTURES" -> "My Pictures"
        else -> "My Files"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(screenTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("private_files_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showUploadDialog = true },
                modifier = Modifier.testTag("private_files_upload_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Upload Encrypted File")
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
                    label = { Text("Search personal books, pictures, PDFs, docs") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("private_files_search_input")
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = categoryFilter == "ALL",
                            onClick = { categoryFilter = "ALL" },
                            label = { Text("All Files") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = categoryFilter == "BOOKS",
                            onClick = { categoryFilter = "BOOKS" },
                            label = { Text("My Books & Docs") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = categoryFilter == "PICTURES",
                            onClick = { categoryFilter = "PICTURES" },
                            label = { Text("My Pictures") }
                        )
                    }
                }
            }

            if (folders.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = folderFilter == null,
                                onClick = { folderFilter = null },
                                label = { Text("All Folders") }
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
                        icon = Icons.Filled.FolderOpen,
                        title = "No private files uploaded",
                        subtitle = "Upload books, pictures, PDFs, or documents. Files are AES-256-GCM encrypted in your private bucket.",
                        actionLabel = "Upload File",
                        onAction = { showUploadDialog = true }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { file ->
                    val folderName = folders.firstOrNull { it.id == file.folderId }?.name ?: "Default"
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$folderName • ${InputValidators.formatBytes(file.sizeBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Row {
                                    IconButton(
                                        onClick = {
                                            viewModel.updateFileMeta(file, file.fileName, file.folderId, !file.pinned)
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = if (file.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                            contentDescription = "Toggle pin",
                                            tint = if (file.pinned) GoldAccent else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { renameTarget = file },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Filled.DriveFileRenameOutline, contentDescription = "Rename file")
                                    }
                                    IconButton(
                                        onClick = { deleteTarget = file },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete file", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }

                            Text(file.fileName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${file.mimeType} • Uploaded ${formatTimestamp(file.createdAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = {
                                    val bytes = viewModel.decryptFileForPreview(file)
                                    if (bytes != null) {
                                        previewPayload = Triple(file.fileName, file.mimeType, bytes)
                                    }
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Decrypt, Preview & Download")
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showUploadDialog) {
        var picked by remember { mutableStateOf<PickedFilePayload?>(null) }
        var targetFolderId by remember { mutableStateOf("default") }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showUploadDialog = false },
            title = { Text("Upload Encrypted Private File") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Books, pictures, PDFs, and documents are encrypted on-device before storage.", style = MaterialTheme.typography.bodySmall)
                    err?.let { ErrorBanner(it, onDismiss = { err = null }) }
                    FileAttachmentPickerBar(
                        selectedFile = picked,
                        onFilePicked = { picked = it },
                        onClearSelection = { picked = null },
                        onError = { err = it }
                    )
                    if (folders.isNotEmpty()) {
                        Text("Destination Folder", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = targetFolderId == "default",
                                    onClick = { targetFolderId = "default" },
                                    label = { Text("Default") }
                                )
                            }
                            items(folders, key = { it.id }) { folder ->
                                FilterChip(
                                    selected = targetFolderId == folder.id,
                                    onClick = { targetFolderId = folder.id },
                                    label = { Text(folder.name) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val payload = picked ?: return@Button
                        viewModel.uploadFile(targetFolderId, payload) {
                            showUploadDialog = false
                        }
                    },
                    enabled = picked != null
                ) {
                    Text("Encrypt & Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showUploadDialog = false }) { Text("Cancel") }
            }
        )
    }

    renameTarget?.let { file ->
        var newName by remember(file.id) { mutableStateOf(file.fileName) }
        var targetFolderId by remember(file.id) { mutableStateOf(file.folderId) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Organize / Rename File") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("File Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (folders.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = targetFolderId == "default",
                                    onClick = { targetFolderId = "default" },
                                    label = { Text("Default") }
                                )
                            }
                            items(folders, key = { it.id }) { folder ->
                                FilterChip(
                                    selected = targetFolderId == folder.id,
                                    onClick = { targetFolderId = folder.id },
                                    label = { Text(folder.name) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.updateFileMeta(file, newName, targetFolderId, file.pinned) {
                        renameTarget = null
                    }
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete Private File?",
            message = "Permanently remove '${target.fileName}' from your encrypted workspace?",
            onConfirm = {
                viewModel.deleteFile(target.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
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
