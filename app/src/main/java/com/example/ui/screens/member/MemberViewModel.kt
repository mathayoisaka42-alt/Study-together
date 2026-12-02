package com.example.ui.screens.member

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.MemberRepository
import com.example.data.firebase.unwrapFirestoreMessage
import com.example.data.model.ActiveMemberContext
import com.example.data.model.ContentAttachment
import com.example.data.model.MemberPreferenceRecord
import com.example.data.model.SharedContent
import com.example.data.model.SpaceNotification
import com.example.data.model.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MemberViewModel(
    private val repository: MemberRepository,
    val memberContext: ActiveMemberContext
) : ViewModel() {

    val sharedContentState: StateFlow<UiState<List<SharedContent>>> =
        repository.observePublishedContent(memberContext.spaceId)
            .map<List<SharedContent>, UiState<List<SharedContent>>> { UiState.Success(it) }
            .catch { error -> emitUnwrappedError(error, "Failed to load shared library") { emit(it) } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val notificationsState: StateFlow<UiState<List<SpaceNotification>>> =
        repository.observeNotifications(memberContext.spaceId)
            .map<List<SpaceNotification>, UiState<List<SpaceNotification>>> { UiState.Success(it) }
            .catch { error -> emitUnwrappedError(error, "Failed to load notifications") { emit(it) } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val readNotificationIds: StateFlow<Set<String>> =
        repository.observeReadNotifications(memberContext.authUid)
            .catch { error ->
                val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fe == null && error is CancellationException) throw error
                emit(emptySet())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val savedItems: StateFlow<List<MemberPreferenceRecord>> =
        repository.observeSavedItems(memberContext.authUid)
            .catch { error ->
                val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fe == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val recentItems: StateFlow<List<MemberPreferenceRecord>> =
        repository.observeRecentItems(memberContext.authUid)
            .catch { error ->
                val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fe == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _previewAttachment = MutableStateFlow<ContentAttachment?>(null)
    val previewAttachment = _previewAttachment.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage = _statusMessage.asStateFlow()

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun clearPreviewAttachment() {
        _previewAttachment.value = null
    }

    fun openAttachment(attachmentId: String) {
        viewModelScope.launch {
            repository.fetchAttachment(memberContext.spaceId, attachmentId)
                .onSuccess { _previewAttachment.value = it }
                .onFailure { _statusMessage.value = unwrapFirestoreMessage(it, "Failed to open attachment.") }
        }
    }

    fun toggleSaved(item: SharedContent, currentlySaved: Boolean) {
        viewModelScope.launch {
            repository.toggleSaveItem(memberContext.spaceId, item, currentlySaved)
                .onFailure { _statusMessage.value = unwrapFirestoreMessage(it, "Failed to update saved item.") }
        }
    }

    fun recordRecent(item: SharedContent) {
        viewModelScope.launch {
            repository.recordRecentView(memberContext.spaceId, item)
        }
    }

    fun markNotificationRead(notif: SpaceNotification) {
        viewModelScope.launch {
            repository.markNotificationRead(memberContext.spaceId, notif)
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
