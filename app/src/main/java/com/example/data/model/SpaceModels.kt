package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class AuthorizedAdmin(
    @DocumentId val id: String = "",
    val email: String = "",
    val displayName: String = "",
    val grantedByUid: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val spaceId: String = "",
    val spaceUsername: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SpaceUsernameLookup(
    @DocumentId val id: String = "",
    val username: String = "",
    val spaceId: String = "",
    val spaceName: String = "",
    val adminUid: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UniLinkSpace(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val username: String = "",
    val spaceName: String = "",
    val description: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SpaceMember(
    @DocumentId val id: String = "",
    val spaceId: String = "",
    val regNumber: String = "",
    val fullName: String = "",
    val username: String = "",
    val status: String = MemberStatus.PENDING.name,
    val passwordSalt: String = "",
    val passwordHash: String = "",
    val boundUid: String = "",
    val lastLoginAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val memberStatus: MemberStatus get() = MemberStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class ActiveMemberSession(
    @DocumentId val id: String = "",
    val spaceId: String = "",
    val regKey: String = "",
    val memberName: String = "",
    val status: String = MemberStatus.ACTIVE.name,
    val authUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SharedContent(
    @DocumentId val id: String = "",
    val spaceId: String = "",
    val sectionType: String = ContentSectionType.INFO.name,
    val title: String = "",
    val description: String = "",
    val category: String = "",
    val folderName: String = "",
    val subject: String = "",
    val academicYear: String = "",
    val authorName: String = "",
    val deadlineText: String = "",
    val publishedDateText: String = "",
    val published: Boolean = false,
    val approved: Boolean = true,
    val attachmentId: String = "",
    val attachmentName: String = "",
    val attachmentMime: String = "",
    val attachmentSizeBytes: Long = 0L,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val section: ContentSectionType get() = ContentSectionType.fromRaw(sectionType)
}

@Keep
@IgnoreExtraProperties
data class ContentAttachment(
    @DocumentId val id: String = "",
    val spaceId: String = "",
    val contentId: String = "",
    val fileName: String = "",
    val mimeType: String = "",
    val sizeBytes: Long = 0L,
    val sha256: String = "",
    val payloadBase64: String = "",
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SpaceNotification(
    @DocumentId val id: String = "",
    val spaceId: String = "",
    val sectionType: String = ContentSectionType.INFO.name,
    val contentId: String = "",
    val title: String = "",
    val message: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val section: ContentSectionType get() = ContentSectionType.fromRaw(sectionType)
}

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val spaceId: String = "",
    val actorUid: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
