package com.example.ui.screens.admin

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Unpublished
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.model.ContentSectionType
import com.example.data.model.PickedFilePayload
import com.example.data.model.SharedContent
import com.example.data.model.UiState
import com.example.security.InputValidators
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.FileAttachmentPickerBar
import com.example.ui.components.PublishPill
import com.example.ui.components.formatTimestamp

@Composable
fun AdminContentScreen(
    sectionFilter: ContentSectionType?, // null = Unified CONTENT MANAGEMENT across all sections
    contentState: UiState<List<SharedContent>>,
    onSaveContent: (
        existingId: String?,
        sectionType: ContentSectionType,
        title: String,
        description: String,
        category: String,
        folderName: String,
        subject: String,
        academicYear: String,
        authorName: String,
        deadlineText: String,
        publishedDateText: String,
        published: Boolean,
        approved: Boolean,
        attachment: PickedFilePayload?,
        onDone: () -> Unit
    ) -> Unit,
    onTogglePublish: (SharedContent, Boolean) -> Unit,
    onDeleteContent: (SharedContent) -> Unit,
    onPreviewAttachment: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var activeChip by remember(sectionFilter) { mutableStateOf(sectionFilter) }
    var editorTarget by remember { mutableStateOf<SharedContent?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<SharedContent?>(null) }

    val allItems = (contentState as? UiState.Success)?.data ?: emptyList()
    val filtered = remember(allItems, activeChip, searchQuery) {
        val q = searchQuery.trim().lowercase()
        allItems.filter { item ->
            val matchesSection = activeChip == null || item.section == activeChip
            val matchesQuery = q.isEmpty() ||
                item.title.lowercase().contains(q) ||
                item.description.lowercase().contains(q) ||
                item.category.lowercase().contains(q) ||
                item.folderName.lowercase().contains(q) ||
                item.subject.lowercase().contains(q) ||
                item.authorName.lowercase().contains(q)
            matchesSection && matchesQuery
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editorTarget = null
                    showEditor = true
                },
                modifier = Modifier.testTag("admin_add_content_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Create Content")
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
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search ${sectionFilter?.pluralLabel ?: "all shared content"}") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_content_search_input")
                )
            }

            if (sectionFilter == null) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = activeChip == null,
                            onClick = { activeChip = null },
                            label = { Text("All") }
                        )
                        ContentSectionType.entries.take(3).forEach { sec ->
                            FilterChip(
                                selected = activeChip == sec,
                                onClick = { activeChip = sec },
                                label = { Text(sec.label) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ContentSectionType.entries.drop(3).forEach { sec ->
                            FilterChip(
                                selected = activeChip == sec,
                                onClick = { activeChip = sec },
                                label = { Text(sec.label) }
                            )
                        }
                    }
                }
            }

            if (contentState is UiState.Error) {
                item { ErrorBanner(contentState.message) }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.LibraryBooks,
                        title = "No ${activeChip?.pluralLabel ?: "content"} yet",
                        subtitle = "Tap + to create, upload files, organize folders, and publish to members.",
                        actionLabel = "Add ${activeChip?.label ?: "Item"}",
                        onAction = {
                            editorTarget = null
                            showEditor = true
                        }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { item ->
                    AdminContentCard(
                        item = item,
                        onEdit = {
                            editorTarget = item
                            showEditor = true
                        },
                        onTogglePublish = { onTogglePublish(item, !item.published) },
                        onDelete = { deleteTarget = item },
                        onPreview = {
                            if (item.attachmentId.isNotBlank()) {
                                onPreviewAttachment(item.attachmentId)
                            }
                        }
                    )
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showEditor) {
        ContentEditorDialog(
            initialItem = editorTarget,
            defaultSection = activeChip ?: ContentSectionType.INFO,
            onDismiss = { showEditor = false },
            onSave = { section, title, desc, cat, folder, subj, year, author, deadline, pubDate, pub, app, att ->
                onSaveContent(
                    editorTarget?.id,
                    section,
                    title,
                    desc,
                    cat,
                    folder,
                    subj,
                    year,
                    author,
                    deadline,
                    pubDate,
                    pub,
                    app,
                    att
                ) { showEditor = false }
            }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "Delete ${target.section.label}?",
            message = "Are you sure you want to permanently delete '${target.title}'? Members will no longer see this resource.",
            onConfirm = {
                onDeleteContent(target)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun AdminContentCard(
    item: SharedContent,
    onEdit: () -> Unit,
    onTogglePublish: () -> Unit,
    onDelete: () -> Unit,
    onPreview: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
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
                    text = "${item.section.label.uppercase()} • ${item.category} / ${item.folderName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold
                )
                PublishPill(published = item.published, approved = item.approved)
            }

            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            if (item.description.isNotBlank()) {
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3
                )
            }

            val metaParts = listOfNotNull(
                item.subject.takeIf { it.isNotBlank() }?.let { "Subject: $it" },
                item.academicYear.takeIf { it.isNotBlank() }?.let { "Year: $it" },
                item.authorName.takeIf { it.isNotBlank() }?.let { "Author: $it" },
                item.deadlineText.takeIf { it.isNotBlank() }?.let { "Deadline: $it" },
                item.publishedDateText.takeIf { it.isNotBlank() }?.let { "Date: $it" }
            )
            if (metaParts.isNotEmpty()) {
                Text(
                    text = metaParts.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (item.attachmentName.isNotBlank()) {
                OutlinedButton(
                    onClick = onPreview,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("${item.attachmentName} (${InputValidators.formatBytes(item.attachmentSizeBytes)})")
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Filled.Visibility, contentDescription = "Preview attachment", modifier = Modifier.size(16.dp))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatTimestamp(item.updatedAt ?: item.createdAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row {
                    IconButton(onClick = onTogglePublish, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(
                            imageVector = if (item.published) Icons.Filled.Unpublished else Icons.Filled.Public,
                            contentDescription = if (item.published) "Unpublish" else "Publish",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit content")
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete content", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun ContentEditorDialog(
    initialItem: SharedContent?,
    defaultSection: ContentSectionType,
    onDismiss: () -> Unit,
    onSave: (
        ContentSectionType,
        String,
        String,
        String,
        String,
        String,
        String,
        String,
        String,
        String,
        Boolean,
        Boolean,
        PickedFilePayload?
    ) -> Unit
) {
    var section by remember { mutableStateOf(initialItem?.section ?: defaultSection) }
    var title by remember { mutableStateOf(initialItem?.title ?: "") }
    var description by remember { mutableStateOf(initialItem?.description ?: "") }
    var category by remember { mutableStateOf(initialItem?.category ?: "General") }
    var folderName by remember { mutableStateOf(initialItem?.folderName ?: "Root") }
    var subject by remember { mutableStateOf(initialItem?.subject ?: "") }
    var academicYear by remember { mutableStateOf(initialItem?.academicYear ?: "") }
    var authorName by remember { mutableStateOf(initialItem?.authorName ?: "") }
    var deadlineText by remember { mutableStateOf(initialItem?.deadlineText ?: "") }
    var publishedDateText by remember { mutableStateOf(initialItem?.publishedDateText ?: "") }
    var published by remember { mutableStateOf(initialItem?.published ?: true) }
    var approved by remember { mutableStateOf(initialItem?.approved ?: true) }
    var pickedAttachment by remember { mutableStateOf<PickedFilePayload?>(null) }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initialItem == null) "Create ${section.label}" else "Edit ${section.label}")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                localError?.let { ErrorBanner(it, onDismiss = { localError = null }) }

                if (initialItem == null) {
                    Text("Module", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ContentSectionType.entries.take(3).forEach { sec ->
                            FilterChip(
                                selected = section == sec,
                                onClick = { section = sec },
                                label = { Text(sec.label) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ContentSectionType.entries.drop(3).forEach { sec ->
                            FilterChip(
                                selected = section == sec,
                                onClick = { section = sec },
                                label = { Text(sec.label) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("content_editor_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(if (section == ContentSectionType.ASSIGNMENT) "Instructions / Description" else "Description") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("content_editor_description_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("Category") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = folderName,
                        onValueChange = { folderName = it },
                        label = { Text("Folder") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (section == ContentSectionType.NOTES || section == ContentSectionType.PAPERS) {
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text("Subject / Topic") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (section == ContentSectionType.PAPERS) {
                    OutlinedTextField(
                        value = academicYear,
                        onValueChange = { academicYear = it },
                        label = { Text("Academic Year (e.g. 2025/2026)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (section == ContentSectionType.BOOKS) {
                    OutlinedTextField(
                        value = authorName,
                        onValueChange = { authorName = it },
                        label = { Text("Author Name (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (section == ContentSectionType.ASSIGNMENT) {
                    OutlinedTextField(
                        value = deadlineText,
                        onValueChange = { deadlineText = it },
                        label = { Text("Deadline (e.g. Dec 15, 2026 23:59)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (section == ContentSectionType.INFO) {
                    OutlinedTextField(
                        value = publishedDateText,
                        onValueChange = { publishedDateText = it },
                        label = { Text("Publication Date") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text("Attachment (Images, PDFs, Books, Docs)", style = MaterialTheme.typography.labelMedium)
                FileAttachmentPickerBar(
                    selectedFile = pickedAttachment,
                    existingFileName = initialItem?.attachmentName,
                    onFilePicked = { pickedAttachment = it },
                    onClearSelection = { pickedAttachment = null },
                    onError = { localError = it }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Approved for Space")
                    Switch(checked = approved, onCheckedChange = { approved = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Publish to Members")
                    Switch(checked = published, onCheckedChange = { published = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.trim().length < 2) {
                        localError = "Title must be at least 2 characters."
                        return@Button
                    }
                    onSave(
                        section,
                        title,
                        description,
                        category,
                        folderName,
                        subject,
                        academicYear,
                        authorName,
                        deadlineText,
                        publishedDateText,
                        published,
                        approved,
                        pickedAttachment
                    )
                },
                modifier = Modifier.testTag("content_editor_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
