package com.example.ui.screens.privateworkspace

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PrivateSecurityNoticeBadge
import com.example.ui.theme.BlueSecondary
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivateHubScreen(
    viewModel: PrivateWorkspaceViewModel,
    onBackToMemberDashboard: () -> Unit,
    onOpenNotepad: () -> Unit,
    onOpenBooks: () -> Unit,
    onOpenPictures: () -> Unit,
    onOpenFiles: () -> Unit,
    onOpenFolders: () -> Unit,
    onOpenPins: () -> Unit
) {
    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    val filesState by viewModel.filesState.collectAsStateWithLifecycle()
    val foldersState by viewModel.foldersState.collectAsStateWithLifecycle()

    val notes = (notesState as? UiState.Success)?.data ?: emptyList()
    val files = (filesState as? UiState.Success)?.data ?: emptyList()
    val folders = (foldersState as? UiState.Success)?.data ?: emptyList()

    val booksCount = files.count { it.mimeType.contains("pdf", ignoreCase = true) || it.mimeType.startsWith("text/") || it.mimeType.contains("document", ignoreCase = true) }
    val picturesCount = files.count { it.mimeType.startsWith("image/", ignoreCase = true) }
    val pinnedCount = notes.count { it.pinned } + files.count { it.pinned }

    var privateSearch by remember { mutableStateOf("") }

    val matchingNotes = remember(notes, privateSearch) {
        val q = privateSearch.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else notes.filter { it.title.lowercase().contains(q) || it.body.lowercase().contains(q) }
    }
    val matchingFiles = remember(files, privateSearch) {
        val q = privateSearch.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else files.filter { it.fileName.lowercase().contains(q) || it.mimeType.lowercase().contains(q) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("MY PRIVATE SPACE") },
                navigationIcon = {
                    IconButton(onClick = onBackToMemberDashboard, modifier = Modifier.testTag("private_hub_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Member Dashboard")
                    }
                },
                actions = {
                    IconButton(
                        onClick = viewModel::lockVault,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("private_lock_vault_button")
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = "Lock Private Vault", tint = GoldAccent)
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Spacer(Modifier.height(4.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = NavyPrimary),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "MY PRIVATE SPACE",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldAccent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Your personal digital workspace.",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Only you can access your content",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                PrivateSecurityNoticeBadge()
            }

            item {
                // Separate Private Search (never mixed with shared search results)
                OutlinedTextField(
                    value = privateSearch,
                    onValueChange = { privateSearch = it },
                    label = { Text("Private Search (Encrypted notes & personal files only)") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("private_search_input")
                )
            }

            if (privateSearch.isNotBlank()) {
                item {
                    Text(
                        text = "Private Results (${matchingNotes.size + matchingFiles.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (matchingNotes.isEmpty() && matchingFiles.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Search,
                            title = "No private matches",
                            subtitle = "Private search covers only your encrypted personal notes and files."
                        )
                    }
                } else {
                    items(matchingNotes, key = { "pn_${it.id}" }) { note ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenNotepad)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("PRIVATE NOTE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                Text(note.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(note.body, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                            }
                        }
                    }
                    items(matchingFiles, key = { "pf_${it.id}" }) { file ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenFiles)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("PRIVATE FILE", style = MaterialTheme.typography.labelSmall, color = GoldAccent)
                                Text(file.fileName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                // 6 Personal Workspace Modules matching Section 4 layout
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PrivateHubTile(
                            title = "MY NOTEPAD",
                            subtitle = "Write, edit and save notes (${notes.size})",
                            icon = Icons.Filled.EditNote,
                            accent = NavyPrimary,
                            onClick = onOpenNotepad,
                            testTag = "private_tile_notepad",
                            modifier = Modifier.weight(1f)
                        )
                        PrivateHubTile(
                            title = "MY BOOKS",
                            subtitle = "Personal book collection ($booksCount)",
                            icon = Icons.Filled.MenuBook,
                            accent = BlueSecondary,
                            onClick = onOpenBooks,
                            testTag = "private_tile_books",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PrivateHubTile(
                            title = "MY PICTURES",
                            subtitle = "Store your pictures ($picturesCount)",
                            icon = Icons.Filled.Image,
                            accent = WarningAmber,
                            onClick = onOpenPictures,
                            testTag = "private_tile_pictures",
                            modifier = Modifier.weight(1f)
                        )
                        PrivateHubTile(
                            title = "MY FILES",
                            subtitle = "Manage personal documents (${files.size})",
                            icon = Icons.Filled.FolderOpen,
                            accent = BlueSecondary,
                            onClick = onOpenFiles,
                            testTag = "private_tile_files",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PrivateHubTile(
                            title = "MY FOLDERS",
                            subtitle = "Organize your resources (${folders.size})",
                            icon = Icons.Filled.Folder,
                            accent = SuccessGreen,
                            onClick = onOpenFolders,
                            testTag = "private_tile_folders",
                            modifier = Modifier.weight(1f)
                        )
                        PrivateHubTile(
                            title = "MY PINS",
                            subtitle = "Keep important items nearby ($pinnedCount)",
                            icon = Icons.Filled.PushPin,
                            accent = GoldAccent,
                            onClick = onOpenPins,
                            testTag = "private_tile_pins",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun PrivateHubTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .height(132.dp)
            .testTag(testTag)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                color = accent.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.padding(8.dp).size(22.dp))
            }
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
