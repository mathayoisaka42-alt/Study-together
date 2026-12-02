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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.data.model.MemberStatus
import com.example.data.model.SpaceMember
import com.example.data.model.UiState
import com.example.security.PasswordHasher
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.StatusPill
import com.example.ui.components.formatTimestamp

@Composable
fun AdminAddMemberScreen(
    onAddMember: (
        fullName: String,
        regNumber: String,
        username: String,
        status: MemberStatus,
        password: String,
        onSuccess: () -> Unit
    ) -> Unit
) {
    var fullName by remember { mutableStateOf("") }
    var regNumber by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(MemberStatus.ACTIVE) }
    var password by remember { mutableStateOf(PasswordHasher.generateSecureTemporaryPassword()) }
    var localError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.PersonAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Authorize New Space Member", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = "Credentials are hashed with PBKDF2WithHmacSHA256 and salted before saving. Plaintext passwords are never stored.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                localError?.let { ErrorBanner(it, onDismiss = { localError = null }) }

                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Full Name *") },
                    leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_member_name_input")
                )

                OutlinedTextField(
                    value = regNumber,
                    onValueChange = { regNumber = it },
                    label = { Text("Registration Number (Unique in Space) *") },
                    leadingIcon = { Icon(Icons.Filled.Badge, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_member_reg_input")
                )

                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Member Username (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Account Approval Status", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MemberStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Initial Member Password *") },
                    leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { password = PasswordHasher.generateSecureTemporaryPassword() }) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Generate secure password")
                        }
                    },
                    supportingText = { Text("Share this securely with the member for initial login.") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_member_password_input")
                )

                Button(
                    onClick = {
                        if (fullName.trim().length < 2 || regNumber.trim().length < 2 || password.length < 6) {
                            localError = "Enter a valid full name, registration number, and 6+ character password."
                            return@Button
                        }
                        localError = null
                        onAddMember(fullName, regNumber, username, status, password) {
                            fullName = ""
                            regNumber = ""
                            username = ""
                            password = PasswordHasher.generateSecureTemporaryPassword()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("add_member_submit_button")
                ) {
                    Text("Add & Authorize Member")
                }
            }
        }
    }
}

@Composable
fun AdminManageMembersScreen(
    membersState: UiState<List<SpaceMember>>,
    onChangeStatus: (SpaceMember, MemberStatus) -> Unit,
    onResetPassword: (SpaceMember, String, () -> Unit) -> Unit,
    onDeleteMember: (SpaceMember) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<MemberStatus?>(null) }
    var resetTarget by remember { mutableStateOf<SpaceMember?>(null) }
    var deleteTarget by remember { mutableStateOf<SpaceMember?>(null) }

    val members = (membersState as? UiState.Success)?.data ?: emptyList()
    val filtered = remember(members, searchQuery, statusFilter) {
        val q = searchQuery.trim().lowercase()
        members.filter { m ->
            val matchStatus = statusFilter == null || m.memberStatus == statusFilter
            val matchQuery = q.isEmpty() ||
                m.fullName.lowercase().contains(q) ||
                m.regNumber.lowercase().contains(q) ||
                m.username.lowercase().contains(q)
            matchStatus && matchQuery
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search members by name or registration no.") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manage_members_search_input")
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = statusFilter == null,
                    onClick = { statusFilter = null },
                    label = { Text("All (${members.size})") }
                )
                MemberStatus.entries.forEach { st ->
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = st },
                        label = { Text(st.label) }
                    )
                }
            }
        }

        if (membersState is UiState.Error) {
            item { ErrorBanner(membersState.message) }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Person,
                    title = "No members found",
                    subtitle = "Use ADD MEMBERS to authorize members in your UNI-LINK space."
                )
            }
        } else {
            items(filtered, key = { it.id }) { member ->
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(member.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Reg: ${member.regNumber}" + if (member.username.isNotBlank()) " • @${member.username}" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            StatusPill(member.memberStatus)
                        }
                        Text(
                            text = "Added: ${formatTimestamp(member.createdAt)}" +
                                if (member.lastLoginAt != null) " • Last login: ${formatTimestamp(member.lastLoginAt)}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (member.memberStatus != MemberStatus.ACTIVE) {
                                OutlinedButton(
                                    onClick = { onChangeStatus(member, MemberStatus.ACTIVE) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(4.dp))
                                    Text("Activate")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { onChangeStatus(member, MemberStatus.SUSPENDED) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(4.dp))
                                    Text("Suspend")
                                }
                            }
                            OutlinedButton(
                                onClick = { resetTarget = member },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("Reset Key")
                            }
                            IconButton(
                                onClick = { deleteTarget = member },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "Revoke member", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }

    resetTarget?.let { target ->
        var newPass by remember { mutableStateOf(PasswordHasher.generateSecureTemporaryPassword()) }
        AlertDialog(
            onDismissRequest = { resetTarget = null },
            title = { Text("Reset Credential") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Set a new password for ${target.fullName} (${target.regNumber}).")
                    OutlinedTextField(
                        value = newPass,
                        onValueChange = { newPass = it },
                        label = { Text("New Temporary Password") },
                        trailingIcon = {
                            IconButton(onClick = { newPass = PasswordHasher.generateSecureTemporaryPassword() }) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Regenerate")
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onResetPassword(target, newPass) { resetTarget = null }
                }) {
                    Text("Save New Credential")
                }
            },
            dismissButton = {
                TextButton(onClick = { resetTarget = null }) { Text("Cancel") }
            }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "Revoke Member Access?",
            message = "Remove ${target.fullName} (${target.regNumber}) from your space? Their active session will be terminated.",
            confirmLabel = "Revoke",
            onConfirm = {
                onDeleteMember(target)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}
