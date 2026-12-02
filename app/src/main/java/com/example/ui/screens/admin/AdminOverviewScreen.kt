package com.example.ui.screens.admin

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
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ContentSectionType
import com.example.data.model.MemberStatus
import com.example.data.model.SharedContent
import com.example.data.model.SpaceMember
import com.example.data.model.UiState
import com.example.data.model.UniLinkSpace
import com.example.ui.components.BarDistributionChart
import com.example.ui.components.ChartBarEntry
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.PublishPill
import com.example.ui.components.StatMetricCard
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.BlueSecondary
import com.example.ui.theme.DangerRed
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber

@Composable
fun AdminOverviewScreen(
    space: UniLinkSpace?,
    membersState: UiState<List<SpaceMember>>,
    contentState: UiState<List<SharedContent>>,
    onNavigateTo: (AdminNavItem) -> Unit = {}
) {
    val members = (membersState as? UiState.Success)?.data
    val contents = (contentState as? UiState.Success)?.data

    val totalMembersText = members?.size?.toString() ?: "—"
    val activeMembers = members?.count { it.memberStatus == MemberStatus.ACTIVE } ?: 0
    val suspendedMembers = members?.count { it.memberStatus == MemberStatus.SUSPENDED } ?: 0

    val publishedCount = contents?.count { it.published && it.approved }
    val pendingApprovalsCount = contents?.count { !it.published || !it.approved }
    val recentUploadsCount = contents?.size

    val infoCount = contents?.count { it.section == ContentSectionType.INFO } ?: 0
    val notesCount = contents?.count { it.section == ContentSectionType.NOTES } ?: 0
    val assignmentsCount = contents?.count { it.section == ContentSectionType.ASSIGNMENT } ?: 0
    val papersCount = contents?.count { it.section == ContentSectionType.PAPERS } ?: 0
    val booksCount = contents?.count { it.section == ContentSectionType.BOOKS } ?: 0

    val recentUploads = contents?.take(5) ?: emptyList()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = NavyPrimary),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "ADMIN • ADMINISTRATION PORTAL",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldAccent,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Admin Dashboard",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Manage your knowledge space. • ${space?.spaceName ?: "UNI-LINK"} (@${space?.username ?: "..."})",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                }
            }
        }

        if (membersState is UiState.Error) {
            item { ErrorBanner(membersState.message) }
        }
        if (contentState is UiState.Error) {
            item { ErrorBanner(contentState.message) }
        }

        if (membersState is UiState.Loading || contentState is UiState.Loading) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        }

        // Primary 4 KPIs populated directly from Firestore
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatMetricCard("Members", totalMembersText, Icons.Filled.Group, NavyPrimary, Modifier.weight(1f))
                StatMetricCard("Published content", publishedCount?.toString() ?: "—", Icons.Filled.CheckCircle, SuccessGreen, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatMetricCard("Pending approvals", pendingApprovalsCount?.toString() ?: "—", Icons.Filled.PendingActions, WarningAmber, Modifier.weight(1f))
                StatMetricCard("Recent uploads", recentUploadsCount?.toString() ?: "—", Icons.Filled.CloudUpload, BlueSecondary, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatMetricCard("Active Members", activeMembers.toString(), Icons.Filled.CheckCircle, SuccessGreen, Modifier.weight(1f))
                StatMetricCard("Suspended", suspendedMembers.toString(), Icons.Filled.Block, DangerRed, Modifier.weight(1f))
            }
        }

        // CONTENT MANAGEMENT Quick-Jump Grid
        item {
            Text("CONTENT MANAGEMENT", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AdminQuickTile(
                        title = "INFO",
                        subtitle = "Manage information ($infoCount)",
                        icon = Icons.Filled.Campaign,
                        accent = NavyPrimary,
                        onClick = { onNavigateTo(AdminNavItem.INFO) },
                        modifier = Modifier.weight(1f)
                    )
                    AdminQuickTile(
                        title = "NOTES",
                        subtitle = "Manage learning notes ($notesCount)",
                        icon = Icons.Filled.Description,
                        accent = BlueSecondary,
                        onClick = { onNavigateTo(AdminNavItem.NOTES) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AdminQuickTile(
                        title = "ASSIGNMENT",
                        subtitle = "Manage assignments ($assignmentsCount)",
                        icon = Icons.Filled.Assignment,
                        accent = WarningAmber,
                        onClick = { onNavigateTo(AdminNavItem.ASSIGNMENT) },
                        modifier = Modifier.weight(1f)
                    )
                    AdminQuickTile(
                        title = "PAPERS",
                        subtitle = "Manage past papers ($papersCount)",
                        icon = Icons.Filled.FolderCopy,
                        accent = SuccessGreen,
                        onClick = { onNavigateTo(AdminNavItem.PAPERS) },
                        modifier = Modifier.weight(1f)
                    )
                }
                AdminQuickTile(
                    title = "BOOKS",
                    subtitle = "Manage digital books ($booksCount)",
                    icon = Icons.Filled.MenuBook,
                    accent = BlueSecondary,
                    onClick = { onNavigateTo(AdminNavItem.BOOKS) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // MEMBER MANAGEMENT Quick-Jump Cards
        item {
            Text("MEMBER MANAGEMENT", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AdminQuickTile(
                    title = "Add Members",
                    subtitle = "Register & issue credentials",
                    icon = Icons.Filled.PersonAdd,
                    accent = NavyPrimary,
                    onClick = { onNavigateTo(AdminNavItem.ADD_MEMBERS) },
                    modifier = Modifier.weight(1f)
                )
                AdminQuickTile(
                    title = "Manage Members",
                    subtitle = "Status, reset & revoke",
                    icon = Icons.Filled.ManageAccounts,
                    accent = GoldAccent,
                    onClick = { onNavigateTo(AdminNavItem.MANAGE_MEMBERS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Distribution Chart
        item {
            BarDistributionChart(
                entries = listOf(
                    ChartBarEntry("INFO", infoCount, NavyPrimary),
                    ChartBarEntry("NOTES", notesCount, BlueSecondary),
                    ChartBarEntry("ASSIGN", assignmentsCount, GoldAccent),
                    ChartBarEntry("PAPERS", papersCount, WarningAmber),
                    ChartBarEntry("BOOKS", booksCount, SuccessGreen)
                )
            )
        }

        // Recent Uploads
        item {
            Text("Recent Uploads", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (recentUploads.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Description,
                    title = "No shared uploads yet",
                    subtitle = "Tap any Content Management module above to publish Info, Notes, Assignments, Past Papers, or Books."
                )
            }
        } else {
            items(recentUploads, key = { "upload_${it.id}" }) { item ->
                OverviewContentRow(item)
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun AdminQuickTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                color = accent.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.padding(7.dp).size(20.dp))
            }
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun OverviewContentRow(item: SharedContent) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = item.section.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    text = "${item.category} • ${formatTimestamp(item.updatedAt ?: item.createdAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            PublishPill(published = item.published, approved = item.approved)
        }
    }
}
