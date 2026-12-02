package com.example.ui.screens.member

import android.util.Base64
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import com.example.data.model.ContentSectionType
import com.example.data.model.SharedContent
import com.example.data.model.UiState
import com.example.security.InputValidators
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.FilePreviewDialog
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.GoldAccent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberSectionScreen(
    sectionType: ContentSectionType,
    viewModel: MemberViewModel,
    onBack: () -> Unit
) {
    val contentState by viewModel.sharedContentState.collectAsStateWithLifecycle()
    val savedItems by viewModel.savedItems.collectAsStateWithLifecycle()
    val previewAtt by viewModel.previewAttachment.collectAsStateWithLifecycle()

    val savedIds = remember(savedItems) { savedItems.map { it.refId }.toSet() }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFolder by remember { mutableStateOf<String?>(null) }
    var detailItem by remember { mutableStateOf<SharedContent?>(null) }

    val sectionItems = remember(contentState, sectionType) {
        ((contentState as? UiState.Success)?.data ?: emptyList())
            .filter { it.section == sectionType }
    }

    val folders = remember(sectionItems) {
        sectionItems.map { it.folderName.ifBlank { "Root" } }.distinct().sorted()
    }

    val filtered = remember(sectionItems, searchQuery, selectedFolder) {
        val q = searchQuery.trim().lowercase()
        sectionItems.filter { item ->
            val matchFolder = selectedFolder == null || item.folderName.ifBlank { "Root" } == selectedFolder
            val matchQuery = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.description.lowercase().contains(q) ||
                item.category.lowercase().contains(q) ||
                item.subject.lowercase().contains(q) ||
                item.authorName.lowercase().contains(q) ||
                item.academicYear.lowercase().contains(q)
            matchFolder && matchQuery
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(sectionType.pluralLabel) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("member_section_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Dashboard")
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
            item {
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search ${sectionType.pluralLabel}") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("member_section_search_input")
                )
            }

            if (folders.size > 1) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedFolder == null,
                                onClick = { selectedFolder = null },
                                label = { Text("All Folders") }
                            )
                        }
                        items(folders) { folder ->
                            FilterChip(
                                selected = selectedFolder == folder,
                                onClick = { selectedFolder = folder },
                                label = { Text(folder) }
                            )
                        }
                    }
                }
            }

            if (contentState is UiState.Error) {
                item { ErrorBanner((contentState as UiState.Error).message) }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.LibraryBooks,
                        title = "No ${sectionType.pluralLabel} available",
                        subtitle = "Approved items published by your space Admin will appear here."
                    )
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    val isSaved = item.id in savedIds
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.recordRecent(item)
                                detailItem = item
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${item.category} • ${item.folderName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold
                                )
                                IconButton(
                                    onClick = { viewModel.toggleSaved(item, isSaved) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                        contentDescription = if (isSaved) "Remove bookmark" else "Save resource",
                                        tint = if (isSaved) GoldAccent else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (item.description.isNotBlank()) {
                                Text(
                                    text = item.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 4
                                )
                            }
                            val meta = listOfNotNull(
                                item.subject.takeIf { it.isNotBlank() }?.let { "Subject: $it" },
                                item.academicYear.takeIf { it.isNotBlank() }?.let { "Year: $it" },
                                item.authorName.takeIf { it.isNotBlank() }?.let { "Author: $it" },
                                item.deadlineText.takeIf { it.isNotBlank() }?.let { "Deadline: $it" },
                                item.publishedDateText.takeIf { it.isNotBlank() }?.let { "Date: $it" }
                            )
                            if (meta.isNotEmpty()) {
                                Text(
                                    text = meta.joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (item.attachmentName.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        viewModel.recordRecent(item)
                                        viewModel.openAttachment(item.attachmentId)
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("${item.attachmentName} (${InputValidators.formatBytes(item.attachmentSizeBytes)})")
                                    Spacer(Modifier.width(6.dp))
                                    Icon(Icons.Filled.Visibility, contentDescription = "Preview & Download", modifier = Modifier.size(16.dp))
                                }
                            }
                            Text(
                                text = "Updated ${formatTimestamp(item.updatedAt ?: item.createdAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }

    detailItem?.let { item ->
        AlertDialog(
            onDismissRequest = { detailItem = null },
            title = { Text(item.title) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("${item.section.label} • ${item.category} / ${item.folderName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    if (item.deadlineText.isNotBlank()) {
                        Text("Deadline: ${item.deadlineText}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                    }
                    if (item.authorName.isNotBlank()) {
                        Text("Author: ${item.authorName}", style = MaterialTheme.typography.labelMedium)
                    }
                    if (item.academicYear.isNotBlank()) {
                        Text("Academic Year: ${item.academicYear}", style = MaterialTheme.typography.labelMedium)
                    }
                    Text(item.description.ifBlank { "No additional description provided." }, style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                if (item.attachmentId.isNotBlank()) {
                    TextButton(onClick = {
                        detailItem = null
                        viewModel.openAttachment(item.attachmentId)
                    }) {
                        Text("Open Attachment")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { detailItem = null }) { Text("Close") }
            }
        )
    }

    previewAtt?.let { att ->
        val decoded = remember(att.id) {
            runCatching { Base64.decode(att.payloadBase64, Base64.NO_WRAP) }.getOrElse { ByteArray(0) }
        }
        FilePreviewDialog(
            fileName = att.fileName,
            mimeType = att.mimeType,
            bytes = decoded,
            onDismiss = viewModel::clearPreviewAttachment
        )
    }
}
