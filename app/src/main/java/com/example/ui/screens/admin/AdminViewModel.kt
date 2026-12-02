package com.example.ui.screens.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.AdminRepository
import com.example.data.firebase.unwrapFirestoreMessage
import com.example.data.model.AuditLog
import com.example.data.model.AuthorizedAdmin
import com.example.data.model.ContentAttachment
import com.example.data.model.ContentSectionType
import com.example.data.model.MemberStatus
import com.example.data.model.PickedFilePayload
import com.example.data.model.SharedContent
import com.example.data.model.SpaceMember
import com.example.data.model.UiState
import com.example.data.model.UniLinkSpace
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AdminViewModel(
    private val repository: AdminRepository,
    val spaceId: String,
    val isRootAdmin: Boolean
) : ViewModel() {

    val spaceState: StateFlow<UiState<UniLinkSpace?>> = repository.observeSpace(spaceId)
        .map<UniLinkSpace?, UiState<UniLinkSpace?>> { UiState.Success(it) }
        .catch { error -> emitUnwrappedError(error, "Failed to load space") { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val membersState: StateFlow<UiState<List<SpaceMember>>> = repository.observeMembers(spaceId)
        .map<List<SpaceMember>, UiState<List<SpaceMember>>> { UiState.Success(it) }
        .catch { error -> emitUnwrappedError(error, "Failed to load members") { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val contentState: StateFlow<UiState<List<SharedContent>>> = repository.observeSharedContent(spaceId)
        .map<List<SharedContent>, UiState<List<SharedContent>>> { UiState.Success(it) }
        .catch { error -> emitUnwrappedError(error, "Failed to load shared content") { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val auditLogsState: StateFlow<UiState<List<AuditLog>>> = repository.observeAuditLogs(spaceId)
        .map<List<AuditLog>, UiState<List<AuditLog>>> { UiState.Success(it) }
        .catch { error -> emitUnwrappedError(error, "Failed to load audit logs") { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val authorizedAdminsState: StateFlow<UiState<List<AuthorizedAdmin>>> =
        (if (isRootAdmin) repository.observeAuthorizedAdmins() else flowOf(emptyList()))
            .map<List<AuthorizedAdmin>, UiState<List<AuthorizedAdmin>>> { UiState.Success(it) }
            .catch { error -> emitUnwrappedError(error, "Failed to load authorized admins") { emit(it) } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _actionMessage = MutableStateFlow<Pair<Boolean, String>?>(null)
    val actionMessage = _actionMessage.asStateFlow()

    private val _previewAttachment = MutableStateFlow<ContentAttachment?>(null)
    val previewAttachment = _previewAttachment.asStateFlow()

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun clearPreviewAttachment() {
        _previewAttachment.value = null
    }

    fun addMember(
        fullName: String,
        regNumber: String,
        username: String,
        status: MemberStatus,
        password: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.addMember(spaceId, fullName, regNumber, username, status, password)
                .onSuccess {
                    _actionMessage.value = true to "Member '$fullName' added successfully."
                    onSuccess()
                }
                .onFailure {
                    _actionMessage.value = false to unwrapFirestoreMessage(it, "Failed to add member.")
                }
        }
    }

    fun updateMemberStatus(member: SpaceMember, status: MemberStatus) {
        viewModelScope.launch {
            repository.updateMemberStatus(spaceId, member, status)
                .onSuccess {
                    _actionMessage.value = true to "${member.fullName} is now ${status.label}."
                }
                .onFailure {
                    _actionMessage.value = false to unwrapFirestoreMessage(it, "Failed to update status.")
                }
        }
    }

    fun resetMemberPassword(member: SpaceMember, newPassword: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.resetMemberPassword(spaceId, member, newPassword)
                .onSuccess {
                    _actionMessage.value = true to "Credential reset for ${member.fullName}."
                    onSuccess()
                }
                .onFailure {
                    _actionMessage.value = false to unwrapFirestoreMessage(it, "Failed to reset password.")
                }
        }
    }

    fun deleteMember(member: SpaceMember) {
        viewModelScope.launch {
            repository.deleteMember(spaceId, member)
                .onSuccess {
                    _actionMessage.value = true to "Revoked and removed ${member.fullName}."
                }
                .onFailure {
                    _actionMessage.value = false to unwrapFirestoreMessage(it, "Failed to remove member.")
                }
        }
    }

    fun saveSharedContent(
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
        pickedAttachment: PickedFilePayload?,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveSharedContent(
                spaceId = spaceId,
                existingId = existingId,
                sectionType = sectionType,
                title = title,
                description = description,
                category = category,
                folderName = folderName,
                subject = subject,
                academicYear = academicYear,
                authorName = authorName,
                deadlineText = deadlineText,
                publishedDateText = publishedDateText,
                published = published,
                approved = approved,
                pickedAttachment = pickedAttachment
            ).onSuccess {
                _actionMessage.value = true to "${sectionType.label} saved successfully."
                onSuccess()
            }.onFailure {
                _actionMessage.value = false to unwrapFirestoreMessage(it, "Failed to save content.")
            }
        }
    }

    fun togglePublish(item: SharedContent, publish: Boolean) {
        viewModelScope.launch {
            repository.togglePublishContent(spaceId, item, publish)
                .onSuccess {
                    _actionMessage.value = true to if (publish) "Published '${item.title}'." else "Unpublished '${item.title}'."
                }
                .onFailure {
                    _actionMessage.value = false to unwrapFirestoreMessage(it, "Failed to update publication state.")
                }
        }
    }

    fun deleteContent(item: SharedContent) {
        viewModelScope.launch {
            repository.deleteSharedContent(spaceId, item)
                .onSuccess {
                    _actionMessage.value = true to "Deleted '${item.title}'."
                }
                .onFailure {
                    _actionMessage.value = false to unwrapFirestoreMessage(it, "Failed to delete item.")
                }
        }
    }

    fun loadAttachmentForPreview(attachmentId: String) {
        viewModelScope.launch {
            repository.fetchAttachment(spaceId, attachmentId)
                .onSuccess { att -> _previewAttachment.value = att }
                .onFailure { _actionMessage.value = false to unwrapFirestoreMessage(it, "Failed to load attachment.") }
        }
    }

    fun updateSpaceSettings(
        currentUsername: String,
        newUsername: String,
        spaceName: String,
        description: String,
        active: Boolean
    ) {
        viewModelScope.launch {
            repository.updateSpaceSettings(currentUsername, newUsername, spaceName, description, active)
                .onSuccess {
                    _actionMessage.value = true to "Space settings updated."
                }
                .onFailure {
                    _actionMessage.value = false to unwrapFirestoreMessage(it, "Failed to update space settings.")
                }
        }
    }

    fun authorizeAdminEmail(email: String, displayName: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.authorizeAdminEmail(email, displayName)
                .onSuccess {
                    _actionMessage.value = true to "Authorized Admin '$email'."
                    onSuccess()
                }
                .onFailure {
                    _actionMessage.value = false to unwrapFirestoreMessage(it, "Failed to authorize Admin.")
                }
        }
    }

    private suspend inline fun emitUnwrappedError(
        error: Throwable,
        fallback: String,
        emitFn: (UiState.Error) -> Unit
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        emitFn(UiState.Error(root.localizedMessage ?: fallback))
    }
}
