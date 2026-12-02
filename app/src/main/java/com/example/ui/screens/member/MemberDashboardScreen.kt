package com.example.ui.screens.member

import android.util.Base64
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.firebase.signOutUser
import com.example.data.model.ContentSectionType
import com.example.data.model.SharedContent
import com.example.data.model.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.FilePreviewDialog
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.BlueSecondary
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberDashboardScreen(
    viewModel: MemberViewModel,
    onOpenSection: (ContentSectionType) -> Unit,
    onOpenPrivateWorkspace: () -> Unit,
    onOpenProfile: () -> Unit,
    onLoggedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val contentState by viewModel.sharedContentState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val readIds by viewModel.readNotificationIds.collectAsStateWithLifecycle()
    val savedItems by viewModel.savedItems.collectAsStateWithLifecycle()
    val recentItems by viewModel.recentItems.collectAsStateWithLifecycle()
    val previewAtt by viewModel.previewAttachment.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var showNotifications by remember { mutableStateOf(false) }

    val allContent = (contentState as? UiState.Success)?.data ?: emptyList()
    val notifications = (notificationsState as? UiState.Success)?.data ?: emptyList()
    val unreadCount = notifications.count { it.id !in readIds }

    val searchResults = remember(allContent, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else allContent.filter {
            it.title.lowercase().contains(q) ||
                it.description.lowercase().contains(q) ||
                it.category.lowercase().contains(q) ||
                it.subject.lowercase().contains(q)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(viewModel.memberContext.spaceName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = "@${viewModel.memberContext.spaceUsername} • ${viewModel.memberContext.memberName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showNotifications = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("member_notifications_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadCount > 0) {
                                    Badge { Text(unreadCount.toString()) }
                                }
                            }
                        ) {
                            Icon(Icons.Filled.Notifications, contentDescription = "Notifications")
                        }
                    }
                    IconButton(
                        onClick = onOpenProfile,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("member_profile_button")
                    ) {
                        Icon(Icons.Filled.Person, contentDescription = "Member Profile")
                    }
                    IconButton(
                        onClick = {
                            signOutUser(credentialManager, scope) { onLoggedOut() }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("member_logout_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Logout")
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
                            text = "MEMBER",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldAccent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "My Learning Space",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Your knowledge. Your resources. Your progress.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                statusMessage?.let {
                    ErrorBanner(it, onDismiss = viewModel::clearStatusMessage)
                    Spacer(Modifier.height(8.dp))
                }
                if (contentState is UiState.Error) {
                    ErrorBanner((contentState as UiState.Error).message)
                    Spacer(Modifier.height(8.dp))
                }
                // Shared Content Search ONLY (never mixes private content)
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search your resources...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("member_shared_search_input")
                )
            }

            if (searchQuery.isNotBlank()) {
                item {
                    Text(
                        text = "Shared Search Results (${searchResults.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (searchResults.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Search,
                            title = "No matching shared content",
                            subtitle = "Private workspace items are searched separately inside PRIVATE."
                        )
                    }
                } else {
                    items(searchResults, key = { "sr_${it.id}" }) { item ->
                        SharedQuickItemCard(
                            item = item,
                            onClick = {
                                viewModel.recordRecent(item)
                                onOpenSection(item.section)
                            }
                        )
                    }
                }
            } else {
                // 6 Required Feature Cards: INFO, NOTES, ASSIGNMENT, PAPERS, BOOKS, PRIVATE
                item {
                    Text("YOUR LIBRARY", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DashboardFeatureCard(
                            title = "INFO",
                            subtitle = "Updates and information (${allContent.count { it.section == ContentSectionType.INFO }})",
                            icon = Icons.Filled.Campaign,
                            accent = NavyPrimary,
                            onClick = { onOpenSection(ContentSectionType.INFO) },
                            testTag = "card_info",
                            modifier = Modifier.weight(1f)
                        )
                        DashboardFeatureCard(
                            title = "NOTES",
                            subtitle = "Learning notes (${allContent.count { it.section == ContentSectionType.NOTES }})",
                            icon = Icons.Filled.Description,
                            accent = BlueSecondary,
                            onClick = { onOpenSection(ContentSectionType.NOTES) },
                            testTag = "card_notes",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DashboardFeatureCard(
                            title = "ASSIGNMENT",
                            subtitle = "Academic tasks (${allContent.count { it.section == ContentSectionType.ASSIGNMENT }})",
                            icon = Icons.Filled.Assignment,
                            accent = WarningAmber,
                            onClick = { onOpenSection(ContentSectionType.ASSIGNMENT) },
                            testTag = "card_assignment",
                            modifier = Modifier.weight(1f)
                        )
                        DashboardFeatureCard(
                            title = "PAPERS",
                            subtitle = "Past papers (${allContent.count { it.section == ContentSectionType.PAPERS }})",
                            icon = Icons.Filled.FolderCopy,
                            accent = SuccessGreen,
                            onClick = { onOpenSection(ContentSectionType.PAPERS) },
                            testTag = "card_papers",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DashboardFeatureCard(
                            title = "BOOKS",
                            subtitle = "Digital books (${allContent.count { it.section == ContentSectionType.BOOKS }})",
                            icon = Icons.Filled.MenuBook,
                            accent = BlueSecondary,
                            onClick = { onOpenSection(ContentSectionType.BOOKS) },
                            testTag = "card_books",
                            modifier = Modifier.weight(1f)
                        )
                        DashboardFeatureCard(
                            title = "PRIVATE",
                            subtitle = "Your personal space",
                            icon = Icons.Filled.Lock,
                            accent = GoldAccent,
                            containerColor = NavyPrimary,
                            contentColor = Color.White,
                            onClick = onOpenPrivateWorkspace,
                            testTag = "card_private",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // QUICK ACCESS: Saved resources & Recently viewed
                item {
                    Text("QUICK ACCESS", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                }
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.Bookmark, contentDescription = null, tint = GoldAccent)
                        Text("Saved resources (${savedItems.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
                if (savedItems.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Bookmark,
                            title = "No saved resources yet",
                            subtitle = "Bookmark items in INFO, NOTES, ASSIGNMENT, PAPERS, or BOOKS for instant access."
                        )
                    }
                } else {
                    items(savedItems.take(5), key = { "saved_${it.id}" }) { saved ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenSection(ContentSectionType.fromRaw(saved.sectionType)) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(saved.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(saved.sectionType, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                }
                                Icon(Icons.Filled.Bookmark, contentDescription = "Saved", tint = GoldAccent)
                            }
                        }
                    }
                }

                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Recently viewed (${recentItems.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
                if (recentItems.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.History,
                            title = "No recent activity yet",
                            subtitle = "Resources you open across your space library will appear here."
                        )
                    }
                } else {
                    items(recentItems.take(5), key = { "recent_${it.id}" }) { rec ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenSection(ContentSectionType.fromRaw(rec.sectionType)) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rec.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${rec.sectionType} • ${formatTimestamp(rec.createdAt)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(20.dp)) }
        }
    }

    if (showNotifications) {
        AlertDialog(
            onDismissRequest = { showNotifications = false },
            title = { Text("Notifications ($unreadCount unread)") },
            text = {
                if (notifications.isEmpty()) {
                    Text("No notifications yet for this space.")
                } else {
                    LazyColumn(
                        modifier = Modifier.height(320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(notifications, key = { it.id }) { notif ->
                            val isRead = notif.id in readIds
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isRead) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.markNotificationRead(notif)
                                        showNotifications = false
                                        onOpenSection(notif.section)
                                    }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(notif.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                        if (!isRead) {
                                            Surface(color = GoldAccent, shape = CircleShape) {
                                                Text("NEW", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                            }
                                        }
                                    }
                                    Text(notif.message, style = MaterialTheme.typography.bodySmall)
                                    Text(formatTimestamp(notif.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNotifications = false }) { Text("Close") }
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

@Composable
private fun DashboardFeatureCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Card(
        modifier = modifier
            .height(124.dp)
            .testTag(testTag)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = containerColor),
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
                color = accent.copy(alpha = 0.16f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier
                        .padding(8.dp)
                        .size(22.dp)
                )
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.78f)
                )
            }
        }
    }
}

@Composable
private fun SharedQuickItemCard(
    item: SharedContent,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "${item.section.label.uppercase()} • ${item.category}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Bold
            )
            Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (item.description.isNotBlank()) {
                Text(item.description, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
