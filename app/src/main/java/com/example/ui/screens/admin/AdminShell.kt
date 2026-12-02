package com.example.ui.screens.admin

import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.firebase.signOutUser
import com.example.data.model.ContentSectionType
import com.example.data.model.UiState
import com.example.ui.components.ErrorBanner
import com.example.ui.components.FilePreviewDialog
import com.example.ui.components.SuccessBanner
import com.example.ui.components.UniLinkLogoBadge
import kotlinx.coroutines.launch

enum class AdminNavItem(val label: String, val icon: ImageVector) {
    OVERVIEW("Overview", Icons.Filled.Dashboard),
    INFO("INFO", Icons.Filled.Campaign),
    NOTES("NOTES", Icons.Filled.Description),
    ASSIGNMENT("ASSIGNMENT", Icons.Filled.Assignment),
    PAPERS("PAPERS", Icons.Filled.FolderCopy),
    BOOKS("BOOKS", Icons.Filled.MenuBook),
    ADD_MEMBERS("ADD MEMBERS", Icons.Filled.PersonAdd),
    MANAGE_MEMBERS("MANAGE MEMBERS", Icons.Filled.ManageAccounts),
    CONTENT_MANAGEMENT("CONTENT MANAGEMENT", Icons.Filled.LibraryBooks),
    PROFILE("PROFILE", Icons.Filled.Person),
    SETTINGS("SETTINGS", Icons.Filled.Settings),
    LOGOUT("LOGOUT", Icons.AutoMirrored.Filled.Logout)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminShell(
    viewModel: AdminViewModel,
    onLoggedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var selectedNav by remember { mutableStateOf(AdminNavItem.OVERVIEW) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    val spaceState by viewModel.spaceState.collectAsStateWithLifecycle()
    val membersState by viewModel.membersState.collectAsStateWithLifecycle()
    val contentState by viewModel.contentState.collectAsStateWithLifecycle()
    val auditLogsState by viewModel.auditLogsState.collectAsStateWithLifecycle()
    val authorizedAdminsState by viewModel.authorizedAdminsState.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val previewAttachment by viewModel.previewAttachment.collectAsStateWithLifecycle()

    val currentSpace = (spaceState as? UiState.Success)?.data

    if (selectedNav != AdminNavItem.OVERVIEW) {
        BackHandler { selectedNav = AdminNavItem.OVERVIEW }
    }

    val drawerContent: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(12.dp)
        ) {
            UniLinkLogoBadge(compact = true, modifier = Modifier.padding(12.dp))
            Text(
                text = "Admin: @${currentSpace?.username ?: "..."}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
            Spacer(Modifier.height(10.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))

            AdminNavItem.entries.forEach { item ->
                NavigationDrawerItem(
                    label = { Text(item.label) },
                    icon = { Icon(item.icon, contentDescription = null) },
                    selected = selectedNav == item,
                    onClick = {
                        scope.launch { drawerState.close() }
                        if (item == AdminNavItem.LOGOUT) {
                            signOutUser(credentialManager, scope) {
                                onLoggedOut()
                            }
                        } else {
                            selectedNav = item
                        }
                    },
                    modifier = Modifier.testTag("admin_nav_${item.name.lowercase()}")
                )
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 840.dp

        val mainScaffold: @Composable (Boolean) -> Unit = { showHamburger ->
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text(selectedNav.label) },
                        navigationIcon = {
                            if (showHamburger) {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("admin_drawer_button")
                                ) {
                                    Icon(Icons.Filled.Menu, contentDescription = "Open Admin Navigation")
                                }
                            }
                        }
                    )
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    actionMessage?.let { (isSuccess, msg) ->
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                            if (isSuccess) {
                                SuccessBanner(msg, onDismiss = viewModel::clearActionMessage)
                            } else {
                                ErrorBanner(msg, onDismiss = viewModel::clearActionMessage)
                            }
                        }
                    }

                    when (selectedNav) {
                        AdminNavItem.OVERVIEW -> AdminOverviewScreen(
                            space = currentSpace,
                            membersState = membersState,
                            contentState = contentState,
                            onNavigateTo = { selectedNav = it }
                        )
                        AdminNavItem.INFO -> AdminContentScreen(
                            sectionFilter = ContentSectionType.INFO,
                            contentState = contentState,
                            onSaveContent = viewModel::saveSharedContent,
                            onTogglePublish = viewModel::togglePublish,
                            onDeleteContent = viewModel::deleteContent,
                            onPreviewAttachment = viewModel::loadAttachmentForPreview
                        )
                        AdminNavItem.NOTES -> AdminContentScreen(
                            sectionFilter = ContentSectionType.NOTES,
                            contentState = contentState,
                            onSaveContent = viewModel::saveSharedContent,
                            onTogglePublish = viewModel::togglePublish,
                            onDeleteContent = viewModel::deleteContent,
                            onPreviewAttachment = viewModel::loadAttachmentForPreview
                        )
                        AdminNavItem.ASSIGNMENT -> AdminContentScreen(
                            sectionFilter = ContentSectionType.ASSIGNMENT,
                            contentState = contentState,
                            onSaveContent = viewModel::saveSharedContent,
                            onTogglePublish = viewModel::togglePublish,
                            onDeleteContent = viewModel::deleteContent,
                            onPreviewAttachment = viewModel::loadAttachmentForPreview
                        )
                        AdminNavItem.PAPERS -> AdminContentScreen(
                            sectionFilter = ContentSectionType.PAPERS,
                            contentState = contentState,
                            onSaveContent = viewModel::saveSharedContent,
                            onTogglePublish = viewModel::togglePublish,
                            onDeleteContent = viewModel::deleteContent,
                            onPreviewAttachment = viewModel::loadAttachmentForPreview
                        )
                        AdminNavItem.BOOKS -> AdminContentScreen(
                            sectionFilter = ContentSectionType.BOOKS,
                            contentState = contentState,
                            onSaveContent = viewModel::saveSharedContent,
                            onTogglePublish = viewModel::togglePublish,
                            onDeleteContent = viewModel::deleteContent,
                            onPreviewAttachment = viewModel::loadAttachmentForPreview
                        )
                        AdminNavItem.ADD_MEMBERS -> AdminAddMemberScreen(
                            onAddMember = viewModel::addMember
                        )
                        AdminNavItem.MANAGE_MEMBERS -> AdminManageMembersScreen(
                            membersState = membersState,
                            onChangeStatus = viewModel::updateMemberStatus,
                            onResetPassword = viewModel::resetMemberPassword,
                            onDeleteMember = viewModel::deleteMember
                        )
                        AdminNavItem.CONTENT_MANAGEMENT -> AdminContentScreen(
                            sectionFilter = null,
                            contentState = contentState,
                            onSaveContent = viewModel::saveSharedContent,
                            onTogglePublish = viewModel::togglePublish,
                            onDeleteContent = viewModel::deleteContent,
                            onPreviewAttachment = viewModel::loadAttachmentForPreview
                        )
                        AdminNavItem.PROFILE -> AdminProfileScreen(
                            space = currentSpace,
                            isRootAdmin = viewModel.isRootAdmin,
                            authorizedAdminsState = authorizedAdminsState,
                            onAuthorizeAdmin = viewModel::authorizeAdminEmail
                        )
                        AdminNavItem.SETTINGS -> AdminSettingsScreen(
                            space = currentSpace,
                            auditLogsState = auditLogsState,
                            onUpdateSpace = viewModel::updateSpaceSettings
                        )
                        AdminNavItem.LOGOUT -> Unit
                    }
                }
            }
        }

        if (isWide) {
            PermanentNavigationDrawer(
                drawerContent = {
                    PermanentDrawerSheet(modifier = Modifier.width(260.dp)) {
                        drawerContent()
                    }
                }
            ) {
                mainScaffold(false)
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(modifier = Modifier.width(280.dp)) {
                        drawerContent()
                    }
                }
            ) {
                mainScaffold(true)
            }
        }
    }

    previewAttachment?.let { att ->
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
