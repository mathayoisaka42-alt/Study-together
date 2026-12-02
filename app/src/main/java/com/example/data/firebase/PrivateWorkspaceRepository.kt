package com.example.data.firebase

import android.util.Base64
import com.example.data.model.DecryptedFile
import com.example.data.model.DecryptedFolder
import com.example.data.model.DecryptedNote
import com.example.data.model.PickedFilePayload
import com.example.data.model.PrivateFileDoc
import com.example.data.model.PrivateFolderDoc
import com.example.data.model.PrivateNoteDoc
import com.example.data.model.PrivateVaultMeta
import com.example.security.InputValidators
import com.example.security.PrivateVaultCrypto
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import javax.crypto.SecretKey

class PrivateWorkspaceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireOwnerUid(expectedOwnerUid: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Authentication required to access Private Workspace.")
        check(uid == expectedOwnerUid) { "Owner mismatch: access denied." }
        return uid
    }

    suspend fun loadVaultMeta(ownerUid: String): Result<PrivateVaultMeta?> {
        val uid = requireOwnerUid(ownerUid)
        val ref = db.collection("private_workspaces").document(uid)
            .collection("vault_meta").document("config")
        return try {
            val snap = ref.get().await()
            val meta = if (snap.exists()) {
                snap.toObject(PrivateVaultMeta::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            Result.success(meta)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, ref.path)
            Result.failure(e)
        }
    }

    suspend fun createVault(
        ownerUid: String,
        passphrase: String
    ): Result<Pair<SecretKey, String>> {
        val uid = requireOwnerUid(ownerUid)
        if (passphrase.length < 6) {
            return Result.failure(IllegalArgumentException("Vault passphrase must be at least 6 characters."))
        }
        val ref = db.collection("private_workspaces").document(uid)
            .collection("vault_meta").document("config")
        return try {
            val bundle = PrivateVaultCrypto.initializeVault(passphrase)
            ref.set(
                mapOf(
                    "ownerUid" to uid,
                    "saltBase64" to bundle.saltBase64,
                    "keyCheckCiphertext" to bundle.keyCheckCiphertext,
                    "keyCheckIv" to bundle.keyCheckIv,
                    "recoverySaltBase64" to bundle.recoverySaltBase64,
                    "recoveryWrappedKey" to bundle.recoveryWrappedKey,
                    "recoveryWrapIv" to bundle.recoveryWrapIv,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(bundle.vaultKey to bundle.recoveryKeyFormatted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    fun observeFolders(ownerUid: String, key: SecretKey): Flow<List<DecryptedFolder>> = flow {
        val uid = requireOwnerUid(ownerUid)
        val path = "private_workspaces/$uid/private_folders"
        emitAll(
            db.collection("private_workspaces").document(uid).collection("private_folders")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PrivateFolderDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .mapNotNull { doc ->
                            runCatching {
                                DecryptedFolder(
                                    id = doc.id,
                                    name = PrivateVaultCrypto.decryptText(doc.encryptedName, doc.iv, key),
                                    createdAt = doc.createdAt,
                                    updatedAt = doc.updatedAt
                                )
                            }.getOrNull()
                        }
                        .sortedBy { it.name.lowercase() }
                }
                .catch { e -> handleStreamError(e, OperationType.LIST, path, uid) }
        )
    }

    fun observeNotes(ownerUid: String, key: SecretKey): Flow<List<DecryptedNote>> = flow {
        val uid = requireOwnerUid(ownerUid)
        val path = "private_workspaces/$uid/private_notes"
        emitAll(
            db.collection("private_workspaces").document(uid).collection("private_notes")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PrivateNoteDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .mapNotNull { doc ->
                            runCatching {
                                DecryptedNote(
                                    id = doc.id,
                                    folderId = doc.folderId,
                                    title = PrivateVaultCrypto.decryptText(doc.encryptedTitle, doc.titleIv, key),
                                    body = PrivateVaultCrypto.decryptText(doc.encryptedBody, doc.bodyIv, key),
                                    pinned = doc.pinned,
                                    createdAt = doc.createdAt,
                                    updatedAt = doc.updatedAt
                                )
                            }.getOrNull()
                        }
                        .sortedWith(compareByDescending<DecryptedNote> { it.pinned }.thenByDescending { it.updatedAt?.seconds ?: 0L })
                }
                .catch { e -> handleStreamError(e, OperationType.LIST, path, uid) }
        )
    }

    fun observeFiles(ownerUid: String, key: SecretKey): Flow<List<DecryptedFile>> = flow {
        val uid = requireOwnerUid(ownerUid)
        val path = "private_workspaces/$uid/private_files"
        emitAll(
            db.collection("private_workspaces").document(uid).collection("private_files")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PrivateFileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .mapNotNull { doc ->
                            runCatching {
                                DecryptedFile(
                                    id = doc.id,
                                    folderId = doc.folderId,
                                    fileName = PrivateVaultCrypto.decryptText(doc.encryptedFileName, doc.nameIv, key),
                                    mimeType = doc.mimeType,
                                    sizeBytes = doc.sizeBytes,
                                    encryptedPayloadBase64 = doc.encryptedPayloadBase64,
                                    payloadIv = doc.payloadIv,
                                    pinned = doc.pinned,
                                    createdAt = doc.createdAt,
                                    updatedAt = doc.updatedAt
                                )
                            }.getOrNull()
                        }
                        .sortedWith(compareByDescending<DecryptedFile> { it.pinned }.thenByDescending { it.updatedAt?.seconds ?: 0L })
                }
                .catch { e -> handleStreamError(e, OperationType.LIST, path, uid) }
        )
    }

    suspend fun saveFolder(ownerUid: String, key: SecretKey, folderId: String?, name: String): Result<Unit> {
        val uid = requireOwnerUid(ownerUid)
        val cleanName = name.trim()
        if (cleanName.isEmpty() || cleanName.length > 80) {
            return Result.failure(IllegalArgumentException("Folder name must be 1–80 characters."))
        }
        val colRef = db.collection("private_workspaces").document(uid).collection("private_folders")
        val docRef = if (folderId.isNullOrBlank()) colRef.document() else colRef.document(folderId)
        return try {
            val enc = PrivateVaultCrypto.encryptText(cleanName, key)
            if (folderId.isNullOrBlank()) {
                docRef.set(
                    mapOf(
                        "ownerUid" to uid,
                        "encryptedName" to enc.ciphertextBase64,
                        "iv" to enc.ivBase64,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "encryptedName" to enc.ciphertextBase64,
                        "iv" to enc.ivBase64,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteFolder(ownerUid: String, folderId: String): Result<Unit> {
        val uid = requireOwnerUid(ownerUid)
        val ref = db.collection("private_workspaces").document(uid).collection("private_folders").document(folderId)
        return try {
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun saveNote(
        ownerUid: String,
        key: SecretKey,
        noteId: String?,
        folderId: String,
        title: String,
        body: String,
        pinned: Boolean
    ): Result<String> {
        val uid = requireOwnerUid(ownerUid)
        val cleanTitle = title.trim().ifBlank { "Untitled Note" }.take(200)
        val colRef = db.collection("private_workspaces").document(uid).collection("private_notes")
        val docRef = if (noteId.isNullOrBlank()) colRef.document() else colRef.document(noteId)
        return try {
            val encTitle = PrivateVaultCrypto.encryptText(cleanTitle, key)
            val encBody = PrivateVaultCrypto.encryptText(body, key)
            if (noteId.isNullOrBlank()) {
                docRef.set(
                    mapOf(
                        "ownerUid" to uid,
                        "folderId" to folderId.ifBlank { "default" },
                        "encryptedTitle" to encTitle.ciphertextBase64,
                        "titleIv" to encTitle.ivBase64,
                        "encryptedBody" to encBody.ciphertextBase64,
                        "bodyIv" to encBody.ivBase64,
                        "pinned" to pinned,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "folderId" to folderId.ifBlank { "default" },
                        "encryptedTitle" to encTitle.ciphertextBase64,
                        "titleIv" to encTitle.ivBase64,
                        "encryptedBody" to encBody.ciphertextBase64,
                        "bodyIv" to encBody.ivBase64,
                        "pinned" to pinned,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteNote(ownerUid: String, noteId: String): Result<Unit> {
        val uid = requireOwnerUid(ownerUid)
        val ref = db.collection("private_workspaces").document(uid).collection("private_notes").document(noteId)
        return try {
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun uploadEncryptedFile(
        ownerUid: String,
        key: SecretKey,
        folderId: String,
        payload: PickedFilePayload
    ): Result<Unit> {
        val uid = requireOwnerUid(ownerUid)
        if (payload.bytes.size > InputValidators.MAX_INLINE_FILE_BYTES) {
            return Result.failure(
                IllegalArgumentException("Encrypted vault file exceeds ${InputValidators.formatBytes(InputValidators.MAX_INLINE_FILE_BYTES.toLong())} limit.")
            )
        }
        if (!InputValidators.isAllowedMimeType(payload.mimeType)) {
            return Result.failure(IllegalArgumentException("Unsupported file type: ${payload.mimeType}"))
        }

        val ref = db.collection("private_workspaces").document(uid).collection("private_files").document()
        return try {
            val encName = PrivateVaultCrypto.encryptText(payload.fileName.take(180), key)
            val encBytes = PrivateVaultCrypto.encryptBytes(payload.bytes, key)
            ref.set(
                mapOf(
                    "ownerUid" to uid,
                    "folderId" to folderId.ifBlank { "default" },
                    "encryptedFileName" to encName.ciphertextBase64,
                    "nameIv" to encName.ivBase64,
                    "mimeType" to payload.mimeType.take(100),
                    "sizeBytes" to payload.bytes.size.toLong(),
                    "encryptedPayloadBase64" to encBytes.ciphertextBase64,
                    "payloadIv" to encBytes.ivBase64,
                    "pinned" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun updatePrivateFileMeta(
        ownerUid: String,
        key: SecretKey,
        fileId: String,
        newFileName: String,
        folderId: String,
        pinned: Boolean
    ): Result<Unit> {
        val uid = requireOwnerUid(ownerUid)
        val cleanName = newFileName.trim()
        if (cleanName.isEmpty() || cleanName.length > 180) {
            return Result.failure(IllegalArgumentException("File name must be 1–180 characters."))
        }
        val ref = db.collection("private_workspaces").document(uid).collection("private_files").document(fileId)
        return try {
            val encName = PrivateVaultCrypto.encryptText(cleanName, key)
            ref.update(
                mapOf(
                    "folderId" to folderId.ifBlank { "default" },
                    "encryptedFileName" to encName.ciphertextBase64,
                    "nameIv" to encName.ivBase64,
                    "pinned" to pinned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun deletePrivateFile(ownerUid: String, fileId: String): Result<Unit> {
        val uid = requireOwnerUid(ownerUid)
        val ref = db.collection("private_workspaces").document(uid).collection("private_files").document(fileId)
        return try {
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    fun decryptFileBytes(file: DecryptedFile, key: SecretKey): Result<ByteArray> = runCatching {
        PrivateVaultCrypto.decryptBytes(file.encryptedPayloadBase64, file.payloadIv, key)
    }

    private fun handleStreamError(error: Throwable, op: OperationType, path: String, expectedUid: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val ex = firestoreError ?: (error as? Exception)
        if (ex != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(ex, op, path)
        }
        throw error
    }
}
