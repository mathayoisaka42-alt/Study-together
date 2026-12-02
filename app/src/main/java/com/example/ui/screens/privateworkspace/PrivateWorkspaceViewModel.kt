package com.example.ui.screens.privateworkspace

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.PrivateWorkspaceRepository
import com.example.data.firebase.unwrapFirestoreMessage
import com.example.data.model.DecryptedFile
import com.example.data.model.DecryptedFolder
import com.example.data.model.DecryptedNote
import com.example.data.model.PickedFilePayload
import com.example.data.model.PrivateVaultMeta
import com.example.data.model.UiState
import com.example.security.PrivateVaultCrypto
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.crypto.SecretKey

sealed interface VaultLockState {
    data object Checking : VaultLockState
    data object NeedsSetup : VaultLockState
    data class SetupRecoveryCreated(val recoveryKey: String) : VaultLockState
    data class Locked(val meta: PrivateVaultMeta) : VaultLockState
    data object Unlocked : VaultLockState
    data class Error(val message: String) : VaultLockState
}

@OptIn(ExperimentalCoroutinesApi::class)
class PrivateWorkspaceViewModel(
    private val repository: PrivateWorkspaceRepository,
    val ownerUid: String
) : ViewModel() {

    private val _vaultState = MutableStateFlow<VaultLockState>(VaultLockState.Checking)
    val vaultState = _vaultState.asStateFlow()

    private val _unlockedKey = MutableStateFlow<SecretKey?>(null)

    private val _actionMessage = MutableStateFlow<Pair<Boolean, String>?>(null)
    val actionMessage = _actionMessage.asStateFlow()

    val foldersState: StateFlow<UiState<List<DecryptedFolder>>> = _unlockedKey
        .flatMapLatest { key ->
            if (key == null) flowOf(UiState.Success(emptyList()))
            else repository.observeFolders(ownerUid, key)
                .map<List<DecryptedFolder>, UiState<List<DecryptedFolder>>> { UiState.Success(it) }
                .catch { error -> emitUnwrappedError(error, "Failed to load folders") { emit(it) } }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val notesState: StateFlow<UiState<List<DecryptedNote>>> = _unlockedKey
        .flatMapLatest { key ->
            if (key == null) flowOf(UiState.Success(emptyList()))
            else repository.observeNotes(ownerUid, key)
                .map<List<DecryptedNote>, UiState<List<DecryptedNote>>> { UiState.Success(it) }
                .catch { error -> emitUnwrappedError(error, "Failed to load private notes") { emit(it) } }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val filesState: StateFlow<UiState<List<DecryptedFile>>> = _unlockedKey
        .flatMapLatest { key ->
            if (key == null) flowOf(UiState.Success(emptyList()))
            else repository.observeFiles(ownerUid, key)
                .map<List<DecryptedFile>, UiState<List<DecryptedFile>>> { UiState.Success(it) }
                .catch { error -> emitUnwrappedError(error, "Failed to load private files") { emit(it) } }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    init {
        checkVaultStatus()
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun checkVaultStatus() {
        _vaultState.value = VaultLockState.Checking
        viewModelScope.launch {
            repository.loadVaultMeta(ownerUid)
                .onSuccess { meta ->
                    _vaultState.value = if (meta == null) {
                        VaultLockState.NeedsSetup
                    } else if (_unlockedKey.value != null) {
                        VaultLockState.Unlocked
                    } else {
                        VaultLockState.Locked(meta)
                    }
                }
                .onFailure { err ->
                    _vaultState.value = VaultLockState.Error(unwrapFirestoreMessage(err, "Unable to load private vault."))
                }
        }
    }

    fun createVault(passphrase: String) {
        viewModelScope.launch {
            repository.createVault(ownerUid, passphrase)
                .onSuccess { (key, recoveryKey) ->
                    _unlockedKey.value = key
                    _vaultState.value = VaultLockState.SetupRecoveryCreated(recoveryKey)
                }
                .onFailure { err ->
                    _actionMessage.value = false to unwrapFirestoreMessage(err, "Failed to initialize vault.")
                }
        }
    }

    fun acknowledgeRecoveryAndEnter() {
        if (_unlockedKey.value != null) {
            _vaultState.value = VaultLockState.Unlocked
        } else {
            checkVaultStatus()
        }
    }

    fun unlockWithPassphrase(meta: PrivateVaultMeta, passphrase: String) {
        val key = PrivateVaultCrypto.unlockWithPassphrase(
            passphrase = passphrase,
            saltBase64 = meta.saltBase64,
            keyCheckCiphertext = meta.keyCheckCiphertext,
            keyCheckIv = meta.keyCheckIv
        )
        if (key != null) {
            _unlockedKey.value = key
            _vaultState.value = VaultLockState.Unlocked
            _actionMessage.value = null
        } else {
            _actionMessage.value = false to "Incorrect Vault Passphrase."
        }
    }

    fun unlockWithRecoveryKey(meta: PrivateVaultMeta, recoveryCode: String) {
        val key = PrivateVaultCrypto.unlockWithRecoveryKey(
            recoveryCode = recoveryCode,
            recoverySaltBase64 = meta.recoverySaltBase64,
            recoveryWrappedKey = meta.recoveryWrappedKey,
            recoveryWrapIv = meta.recoveryWrapIv,
            keyCheckCiphertext = meta.keyCheckCiphertext,
            keyCheckIv = meta.keyCheckIv
        )
        if (key != null) {
            _unlockedKey.value = key
            _vaultState.value = VaultLockState.Unlocked
            _actionMessage.value = true to "Unlocked using Recovery Key."
        } else {
            _actionMessage.value = false to "Invalid Recovery Key."
        }
    }

    fun lockVault() {
        _unlockedKey.value = null
        checkVaultStatus()
    }

    fun saveFolder(folderId: String?, name: String, onDone: () -> Unit = {}) {
        val key = _unlockedKey.value ?: return
        viewModelScope.launch {
            repository.saveFolder(ownerUid, key, folderId, name)
                .onSuccess {
                    _actionMessage.value = true to "Folder saved."
                    onDone()
                }
                .onFailure { _actionMessage.value = false to unwrapFirestoreMessage(it, "Failed to save folder.") }
        }
    }

    fun deleteFolder(folderId: String) {
        viewModelScope.launch {
            repository.deleteFolder(ownerUid, folderId)
                .onSuccess { _actionMessage.value = true to "Folder deleted." }
                .onFailure { _actionMessage.value = false to unwrapFirestoreMessage(it, "Failed to delete folder.") }
        }
    }

    fun saveNote(
        noteId: String?,
        folderId: String,
        title: String,
        body: String,
        pinned: Boolean,
        silent: Boolean = false,
        onSavedId: (String) -> Unit = {}
    ) {
        val key = _unlockedKey.value ?: return
        viewModelScope.launch {
            repository.saveNote(ownerUid, key, noteId, folderId, title, body, pinned)
                .onSuccess { savedId ->
                    if (!silent) {
                        _actionMessage.value = true to "Encrypted note saved."
                    }
                    onSavedId(savedId)
                }
                .onFailure {
                    _actionMessage.value = false to unwrapFirestoreMessage(it, "Failed to save note.")
                }
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            repository.deleteNote(ownerUid, noteId)
                .onSuccess { _actionMessage.value = true to "Note deleted." }
                .onFailure { _actionMessage.value = false to unwrapFirestoreMessage(it, "Failed to delete note.") }
        }
    }

    fun uploadFile(folderId: String, payload: PickedFilePayload, onDone: () -> Unit = {}) {
        val key = _unlockedKey.value ?: return
        viewModelScope.launch {
            repository.uploadEncryptedFile(ownerUid, key, folderId, payload)
                .onSuccess {
                    _actionMessage.value = true to "Encrypted '${payload.fileName}' and stored securely."
                    onDone()
                }
                .onFailure { _actionMessage.value = false to unwrapFirestoreMessage(it, "Failed to upload file.") }
        }
    }

    fun updateFileMeta(file: DecryptedFile, newName: String, folderId: String, pinned: Boolean, onDone: () -> Unit = {}) {
        val key = _unlockedKey.value ?: return
        viewModelScope.launch {
            repository.updatePrivateFileMeta(ownerUid, key, file.id, newName, folderId, pinned)
                .onSuccess {
                    _actionMessage.value = true to "File updated."
                    onDone()
                }
                .onFailure { _actionMessage.value = false to unwrapFirestoreMessage(it, "Failed to update file.") }
        }
    }

    fun deleteFile(fileId: String) {
        viewModelScope.launch {
            repository.deletePrivateFile(ownerUid, fileId)
                .onSuccess { _actionMessage.value = true to "File deleted." }
                .onFailure { _actionMessage.value = false to unwrapFirestoreMessage(it, "Failed to delete file.") }
        }
    }

    fun decryptFileForPreview(file: DecryptedFile): ByteArray? {
        val key = _unlockedKey.value ?: return null
        return repository.decryptFileBytes(file, key).getOrElse {
            _actionMessage.value = false to "Unable to decrypt file."
            null
        }
    }

    override fun onCleared() {
        super.onCleared()
        _unlockedKey.value = null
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
