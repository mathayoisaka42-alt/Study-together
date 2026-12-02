package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class PrivateVaultMeta(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val saltBase64: String = "",
    val keyCheckCiphertext: String = "",
    val keyCheckIv: String = "",
    val recoverySaltBase64: String = "",
    val recoveryWrappedKey: String = "",
    val recoveryWrapIv: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PrivateFolderDoc(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val encryptedName: String = "",
    val iv: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PrivateNoteDoc(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val folderId: String = "",
    val encryptedTitle: String = "",
    val titleIv: String = "",
    val encryptedBody: String = "",
    val bodyIv: String = "",
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PrivateFileDoc(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val folderId: String = "",
    val encryptedFileName: String = "",
    val nameIv: String = "",
    val mimeType: String = "",
    val sizeBytes: Long = 0L,
    val encryptedPayloadBase64: String = "",
    val payloadIv: String = "",
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MemberPreferenceRecord(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val spaceId: String = "",
    val refId: String = "",
    val title: String = "",
    val sectionType: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class DecryptedFolder(
    val id: String,
    val name: String,
    val createdAt: Timestamp?,
    val updatedAt: Timestamp?
)

data class DecryptedNote(
    val id: String,
    val folderId: String,
    val title: String,
    val body: String,
    val pinned: Boolean,
    val createdAt: Timestamp?,
    val updatedAt: Timestamp?
)

data class DecryptedFile(
    val id: String,
    val folderId: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val encryptedPayloadBase64: String,
    val payloadIv: String,
    val pinned: Boolean,
    val createdAt: Timestamp?,
    val updatedAt: Timestamp?
)
