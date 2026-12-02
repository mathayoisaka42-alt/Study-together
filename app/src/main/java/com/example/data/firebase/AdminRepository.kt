package com.example.data.firebase

import android.util.Base64
import com.example.data.model.AuthorizedAdmin
import com.example.data.model.AuditLog
import com.example.data.model.ContentAttachment
import com.example.data.model.ContentSectionType
import com.example.data.model.MemberStatus
import com.example.data.model.PickedFilePayload
import com.example.data.model.SharedContent
import com.example.data.model.SpaceMember
import com.example.data.model.UniLinkSpace
import com.example.security.InputValidators
import com.example.security.PasswordHasher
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

data class AdminVerificationResult(
    val authorized: Boolean,
    val isRootAdmin: Boolean,
    val space: UniLinkSpace?
)

class AdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    companion object {
        const val ROOT_ADMIN_EMAIL = "mathayoisaka42@gmail.com"
    }

    private fun requireAdminUid(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Admin must be signed in with Google.")
    }

    suspend fun verifyAdminAccessAndLoadSpace(): Result<AdminVerificationResult> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Not signed in."))
        val email = user.email?.trim()?.lowercase().orEmpty()
        if (email.isBlank() || !user.isEmailVerified) {
            return Result.success(AdminVerificationResult(authorized = false, isRootAdmin = false, space = null))
        }
        val isRoot = email == ROOT_ADMIN_EMAIL
        val path = "authorized_admins/$email"
        return try {
            val isAuthorized = if (isRoot) {
                true
            } else {
                val doc = db.collection("authorized_admins").document(email).get().await()
                doc.exists() && (doc.getBoolean("active") == true)
            }
            if (!isAuthorized) {
                Result.success(AdminVerificationResult(authorized = false, isRootAdmin = false, space = null))
            } else {
                val spaceSnap = db.collection("spaces").document(user.uid).get().await()
                val space = if (spaceSnap.exists()) {
                    spaceSnap.toObject(UniLinkSpace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
                Result.success(AdminVerificationResult(authorized = true, isRootAdmin = isRoot, space = space))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun provisionAdminSpace(
        rawUsername: String,
        spaceName: String,
        description: String
    ): Result<UniLinkSpace> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Admin must sign in with Google first."))
        val username = InputValidators.normalizeUsername(rawUsername)
        if (!InputValidators.isValidAdminUsername(username)) {
            return Result.failure(IllegalArgumentException("Username must be 3–30 lowercase letters, numbers, or underscores and not reserved."))
        }
        val cleanSpaceName = spaceName.trim()
        if (cleanSpaceName.length !in 2..100) {
            return Result.failure(IllegalArgumentException("Space name must be 2–100 characters."))
        }
        val cleanDesc = description.trim().take(500)
        val uid = user.uid
        val path = "spaces/$uid"

        return try {
            val usernameDoc = db.collection("space_usernames").document(username).get().await()
            if (usernameDoc.exists() && usernameDoc.getString("adminUid") != uid) {
                return Result.failure(IllegalStateException("Username '$username' is already claimed by another Admin."))
            }

            val batch = db.batch()
            val spaceRef = db.collection("spaces").document(uid)
            val lookupRef = db.collection("space_usernames").document(username)
            val profileRef = db.collection("admin_profiles").document(uid)

            val spaceData = mapOf(
                "adminUid" to uid,
                "username" to username,
                "spaceName" to cleanSpaceName,
                "description" to cleanDesc,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val lookupData = mapOf(
                "username" to username,
                "spaceId" to uid,
                "spaceName" to cleanSpaceName,
                "adminUid" to uid,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val profileData = mapOf(
                "uid" to uid,
                "email" to (user.email?.lowercase() ?: ""),
                "displayName" to (user.displayName?.takeIf { it.isNotBlank() } ?: "UNI-LINK Admin"),
                "spaceId" to uid,
                "spaceUsername" to username,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            batch.set(spaceRef, spaceData)
            batch.set(lookupRef, lookupData)
            batch.set(profileRef, profileData)
            batch.commit().await()

            writeAuditLog(uid, "PROVISION_SPACE", "space", uid, "Provisioned UNI-LINK space @$username ($cleanSpaceName)")

            val created = spaceRef.get().await()
                .toObject(UniLinkSpace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: UniLinkSpace(id = uid, adminUid = uid, username = username, spaceName = cleanSpaceName, description = cleanDesc, active = true)
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSpaceSettings(
        currentUsername: String,
        newRawUsername: String,
        spaceName: String,
        description: String,
        active: Boolean
    ): Result<Unit> {
        val uid = requireAdminUid()
        val newUsername = InputValidators.normalizeUsername(newRawUsername)
        if (!InputValidators.isValidAdminUsername(newUsername)) {
            return Result.failure(IllegalArgumentException("Invalid Admin username format."))
        }
        val cleanName = spaceName.trim()
        if (cleanName.length !in 2..100) {
            return Result.failure(IllegalArgumentException("Space name must be 2–100 characters."))
        }
        val cleanDesc = description.trim().take(500)
        val path = "spaces/$uid"

        return try {
            val changingUsername = newUsername != currentUsername
            if (changingUsername) {
                val existingTarget = db.collection("space_usernames").document(newUsername).get().await()
                if (existingTarget.exists() && existingTarget.getString("adminUid") != uid) {
                    return Result.failure(IllegalStateException("Username '$newUsername' is already taken."))
                }
            }

            val batch = db.batch()
            val spaceRef = db.collection("spaces").document(uid)
            batch.update(
                spaceRef,
                mapOf(
                    "username" to newUsername,
                    "spaceName" to cleanName,
                    "description" to cleanDesc,
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            if (changingUsername) {
                if (currentUsername.isNotBlank()) {
                    batch.delete(db.collection("space_usernames").document(currentUsername))
                }
                batch.set(
                    db.collection("space_usernames").document(newUsername),
                    mapOf(
                        "username" to newUsername,
                        "spaceId" to uid,
                        "spaceName" to cleanName,
                        "adminUid" to uid,
                        "active" to active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    db.collection("admin_profiles").document(uid),
                    mapOf(
                        "spaceUsername" to newUsername,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else if (currentUsername.isNotBlank()) {
                batch.update(
                    db.collection("space_usernames").document(currentUsername),
                    mapOf(
                        "spaceName" to cleanName,
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            writeAuditLog(uid, "UPDATE_SPACE", "space", uid, "Updated space @$newUsername (active=$active)")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeSpace(spaceId: String): Flow<UniLinkSpace?> = flow {
        val uid = requireAdminUid()
        if (uid != spaceId) throw SecurityException("Cross-space Admin access denied.")
        val path = "spaces/$spaceId"
        emitAll(
            db.collection("spaces").document(spaceId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(UniLinkSpace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    else null
                }
                .catch { e -> handleStreamError(e, OperationType.GET, path, uid) }
        )
    }

    fun observeMembers(spaceId: String): Flow<List<SpaceMember>> = flow {
        val uid = requireAdminUid()
        if (uid != spaceId) throw SecurityException("Cross-space Admin access denied.")
        val path = "spaces/$spaceId/members"
        emitAll(
            db.collection("spaces").document(spaceId).collection("members")
                .whereEqualTo("spaceId", spaceId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SpaceMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { e -> handleStreamError(e, OperationType.LIST, path, uid) }
        )
    }

    fun observeSharedContent(spaceId: String): Flow<List<SharedContent>> = flow {
        val uid = requireAdminUid()
        if (uid != spaceId) throw SecurityException("Cross-space Admin access denied.")
        val path = "spaces/$spaceId/shared_content"
        emitAll(
            db.collection("spaces").document(spaceId).collection("shared_content")
                .whereEqualTo("spaceId", spaceId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SharedContent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .catch { e -> handleStreamError(e, OperationType.LIST, path, uid) }
        )
    }

    fun observeAuditLogs(spaceId: String): Flow<List<AuditLog>> = flow {
        val uid = requireAdminUid()
        if (uid != spaceId) throw SecurityException("Cross-space Admin access denied.")
        val path = "spaces/$spaceId/audit_logs"
        emitAll(
            db.collection("spaces").document(spaceId).collection("audit_logs")
                .whereEqualTo("spaceId", spaceId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { e -> handleStreamError(e, OperationType.LIST, path, uid) }
        )
    }

    fun observeAuthorizedAdmins(): Flow<List<AuthorizedAdmin>> = flow {
        val uid = requireAdminUid()
        val path = "authorized_admins"
        emitAll(
            db.collection("authorized_admins")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AuthorizedAdmin::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { e -> handleStreamError(e, OperationType.LIST, path, uid) }
        )
    }

    suspend fun authorizeAdminEmail(rawEmail: String, displayName: String): Result<Unit> {
        val uid = requireAdminUid()
        val email = rawEmail.trim().lowercase()
        if (!InputValidators.isValidEmail(email)) {
            return Result.failure(IllegalArgumentException("Enter a valid Google email address."))
        }
        val cleanName = displayName.trim().ifBlank { email.substringBefore("@") }.take(100)
        val path = "authorized_admins/$email"
        return try {
            db.collection("authorized_admins").document(email).set(
                mapOf(
                    "email" to email,
                    "displayName" to cleanName,
                    "grantedByUid" to uid,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog(uid, "AUTHORIZE_ADMIN", "admin", email, "Authorized Google Admin $email")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addMember(
        spaceId: String,
        fullName: String,
        regNumber: String,
        username: String,
        initialStatus: MemberStatus,
        rawPassword: String
    ): Result<Unit> {
        val uid = requireAdminUid()
        if (uid != spaceId) return Result.failure(SecurityException("Cross-space write denied."))

        val cleanName = fullName.trim()
        val cleanReg = regNumber.trim()
        val regKey = InputValidators.normalizeRegKey(cleanReg)
        if (cleanName.length !in 2..120) {
            return Result.failure(IllegalArgumentException("Full name must be 2–120 characters."))
        }
        if (!InputValidators.isValidRegNumber(cleanReg)) {
            return Result.failure(IllegalArgumentException("Registration number must be 2–40 characters."))
        }
        if (rawPassword.length < 6) {
            return Result.failure(IllegalArgumentException("Initial password must be at least 6 characters."))
        }

        val docRef = db.collection("spaces").document(spaceId).collection("members").document(regKey)
        val path = docRef.path
        return try {
            val existing = docRef.get().await()
            if (existing.exists()) {
                return Result.failure(IllegalStateException("Registration number '$cleanReg' already exists in this space."))
            }
            val hashed = PasswordHasher.hashPassword(rawPassword)
            docRef.set(
                mapOf(
                    "spaceId" to spaceId,
                    "regNumber" to cleanReg,
                    "fullName" to cleanName,
                    "username" to username.trim().take(40),
                    "status" to initialStatus.name,
                    "passwordSalt" to hashed.saltBase64,
                    "passwordHash" to hashed.hashBase64,
                    "boundUid" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog(uid, "ADD_MEMBER", "member", regKey, "Added member $cleanName ($cleanReg) as ${initialStatus.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMemberStatus(
        spaceId: String,
        member: SpaceMember,
        newStatus: MemberStatus
    ): Result<Unit> {
        val uid = requireAdminUid()
        if (uid != spaceId) return Result.failure(SecurityException("Cross-space write denied."))
        val regKey = member.id.ifBlank { InputValidators.normalizeRegKey(member.regNumber) }
        val docRef = db.collection("spaces").document(spaceId).collection("members").document(regKey)
        return try {
            val batch = db.batch()
            batch.update(
                docRef,
                mapOf(
                    "status" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (member.boundUid.isNotBlank()) {
                val sessRef = db.collection("spaces").document(spaceId).collection("active_sessions").document(member.boundUid)
                if (newStatus == MemberStatus.ACTIVE) {
                    batch.update(sessRef, mapOf("status" to "ACTIVE", "updatedAt" to FieldValue.serverTimestamp()))
                } else {
                    batch.delete(sessRef)
                }
            }
            batch.commit().await()
            writeAuditLog(uid, "SET_MEMBER_STATUS", "member", regKey, "Set ${member.fullName} (${member.regNumber}) status to ${newStatus.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun resetMemberPassword(
        spaceId: String,
        member: SpaceMember,
        newRawPassword: String
    ): Result<Unit> {
        val uid = requireAdminUid()
        if (uid != spaceId) return Result.failure(SecurityException("Cross-space write denied."))
        if (newRawPassword.length < 6) {
            return Result.failure(IllegalArgumentException("Password must be at least 6 characters."))
        }
        val regKey = member.id.ifBlank { InputValidators.normalizeRegKey(member.regNumber) }
        val docRef = db.collection("spaces").document(spaceId).collection("members").document(regKey)
        return try {
            val hashed = PasswordHasher.hashPassword(newRawPassword)
            docRef.update(
                mapOf(
                    "passwordSalt" to hashed.saltBase64,
                    "passwordHash" to hashed.hashBase64,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog(uid, "RESET_MEMBER_CREDENTIAL", "member", regKey, "Reset credential for ${member.fullName} (${member.regNumber})")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteMember(spaceId: String, member: SpaceMember): Result<Unit> {
        val uid = requireAdminUid()
        if (uid != spaceId) return Result.failure(SecurityException("Cross-space write denied."))
        val regKey = member.id.ifBlank { InputValidators.normalizeRegKey(member.regNumber) }
        val docRef = db.collection("spaces").document(spaceId).collection("members").document(regKey)
        return try {
            val batch = db.batch()
            batch.delete(docRef)
            if (member.boundUid.isNotBlank()) {
                batch.delete(db.collection("spaces").document(spaceId).collection("active_sessions").document(member.boundUid))
            }
            batch.commit().await()
            writeAuditLog(uid, "REVOKE_MEMBER", "member", regKey, "Revoked & deleted member ${member.fullName} (${member.regNumber})")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveSharedContent(
        spaceId: String,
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
        pickedAttachment: PickedFilePayload?
    ): Result<Unit> {
        val uid = requireAdminUid()
        if (uid != spaceId) return Result.failure(SecurityException("Cross-space write denied."))

        val cleanTitle = title.trim()
        if (cleanTitle.length !in 2..180) {
            return Result.failure(IllegalArgumentException("Title must be 2–180 characters."))
        }
        if (pickedAttachment != null) {
            if (pickedAttachment.bytes.size > InputValidators.MAX_INLINE_FILE_BYTES) {
                return Result.failure(IllegalArgumentException("Attachment exceeds ${InputValidators.formatBytes(InputValidators.MAX_INLINE_FILE_BYTES.toLong())} limit."))
            }
            if (!InputValidators.isAllowedMimeType(pickedAttachment.mimeType)) {
                return Result.failure(IllegalArgumentException("Unsupported file type: ${pickedAttachment.mimeType}"))
            }
        }

        val colRef = db.collection("spaces").document(spaceId).collection("shared_content")
        val contentRef = if (existingId.isNullOrBlank()) colRef.document() else colRef.document(existingId)
        val contentId = contentRef.id

        return try {
            var attachmentId: String? = null
            var attachmentName: String? = null
            var attachmentMime: String? = null
            var attachmentSize: Long? = null

            if (pickedAttachment != null) {
                val attRef = db.collection("spaces").document(spaceId).collection("attachments").document()
                attachmentId = attRef.id
                attachmentName = pickedAttachment.fileName.take(180)
                attachmentMime = pickedAttachment.mimeType.take(100)
                attachmentSize = pickedAttachment.bytes.size.toLong()

                val attPayload = mapOf(
                    "spaceId" to spaceId,
                    "contentId" to contentId,
                    "fileName" to attachmentName,
                    "mimeType" to attachmentMime,
                    "sizeBytes" to attachmentSize,
                    "sha256" to InputValidators.sha256Hex(pickedAttachment.bytes),
                    "payloadBase64" to Base64.encodeToString(pickedAttachment.bytes, Base64.NO_WRAP),
                    "createdByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                attRef.set(attPayload).await()
            }

            if (existingId.isNullOrBlank()) {
                val payload = mutableMapOf<String, Any?>(
                    "spaceId" to spaceId,
                    "sectionType" to sectionType.name,
                    "title" to cleanTitle,
                    "description" to description.trim().take(4000),
                    "category" to category.trim().ifBlank { "General" }.take(80),
                    "folderName" to folderName.trim().ifBlank { "Root" }.take(80),
                    "subject" to subject.trim().take(100).ifBlank { null },
                    "academicYear" to academicYear.trim().take(30).ifBlank { null },
                    "authorName" to authorName.trim().take(120).ifBlank { null },
                    "deadlineText" to deadlineText.trim().take(60).ifBlank { null },
                    "publishedDateText" to publishedDateText.trim().take(60).ifBlank { null },
                    "published" to published,
                    "approved" to approved,
                    "attachmentId" to attachmentId,
                    "attachmentName" to attachmentName,
                    "attachmentMime" to attachmentMime,
                    "attachmentSizeBytes" to attachmentSize,
                    "createdByUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>

                contentRef.set(payload).await()
                writeAuditLog(uid, "CREATE_CONTENT", sectionType.name, contentId, "Created ${sectionType.label}: $cleanTitle")
            } else {
                val updateMap = mutableMapOf<String, Any?>(
                    "sectionType" to sectionType.name,
                    "title" to cleanTitle,
                    "description" to description.trim().take(4000),
                    "category" to category.trim().ifBlank { "General" }.take(80),
                    "folderName" to folderName.trim().ifBlank { "Root" }.take(80),
                    "subject" to subject.trim().take(100).ifBlank { null },
                    "academicYear" to academicYear.trim().take(30).ifBlank { null },
                    "authorName" to authorName.trim().take(120).ifBlank { null },
                    "deadlineText" to deadlineText.trim().take(60).ifBlank { null },
                    "publishedDateText" to publishedDateText.trim().take(60).ifBlank { null },
                    "published" to published,
                    "approved" to approved,
                    "attachmentId" to attachmentId,
                    "attachmentName" to attachmentName,
                    "attachmentMime" to attachmentMime,
                    "attachmentSizeBytes" to attachmentSize,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>

                contentRef.update(updateMap).await()
                writeAuditLog(uid, "UPDATE_CONTENT", sectionType.name, contentId, "Updated ${sectionType.label}: $cleanTitle")
            }

            if (published && approved) {
                emitNotification(
                    spaceId = spaceId,
                    sectionType = sectionType,
                    contentId = contentId,
                    title = "New ${sectionType.label}: $cleanTitle",
                    message = description.trim().ifBlank { "Published in ${category.ifBlank { sectionType.label }}" }.take(280)
                )
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, contentRef.path)
            Result.failure(e)
        }
    }

    suspend fun togglePublishContent(spaceId: String, item: SharedContent, publish: Boolean): Result<Unit> {
        val uid = requireAdminUid()
        if (uid != spaceId) return Result.failure(SecurityException("Cross-space write denied."))
        val docRef = db.collection("spaces").document(spaceId).collection("shared_content").document(item.id)
        return try {
            docRef.update(
                mapOf(
                    "published" to publish,
                    "approved" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog(
                uid,
                if (publish) "PUBLISH_CONTENT" else "UNPUBLISH_CONTENT",
                item.sectionType,
                item.id,
                "${if (publish) "Published" else "Unpublished"} ${item.title}"
            )
            if (publish) {
                emitNotification(
                    spaceId = spaceId,
                    sectionType = item.section,
                    contentId = item.id,
                    title = "New ${item.section.label}: ${item.title}",
                    message = item.description.ifBlank { "Now available in ${item.section.pluralLabel}" }.take(280)
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteSharedContent(spaceId: String, item: SharedContent): Result<Unit> {
        val uid = requireAdminUid()
        if (uid != spaceId) return Result.failure(SecurityException("Cross-space delete denied."))
        val docRef = db.collection("spaces").document(spaceId).collection("shared_content").document(item.id)
        return try {
            val batch = db.batch()
            batch.delete(docRef)
            if (item.attachmentId.isNotBlank()) {
                batch.delete(db.collection("spaces").document(spaceId).collection("attachments").document(item.attachmentId))
            }
            batch.commit().await()
            writeAuditLog(uid, "DELETE_CONTENT", item.sectionType, item.id, "Deleted ${item.section.label}: ${item.title}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun fetchAttachment(spaceId: String, attachmentId: String): Result<ContentAttachment> {
        val docRef = db.collection("spaces").document(spaceId).collection("attachments").document(attachmentId)
        return try {
            val snap = docRef.get().await()
            val att = snap.toObject(ContentAttachment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Attachment not found."))
            Result.success(att)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path)
            Result.failure(e)
        }
    }

    private suspend fun emitNotification(
        spaceId: String,
        sectionType: ContentSectionType,
        contentId: String,
        title: String,
        message: String
    ) {
        val notifRef = db.collection("spaces").document(spaceId).collection("notifications").document()
        runCatching {
            notifRef.set(
                mapOf(
                    "spaceId" to spaceId,
                    "sectionType" to sectionType.name,
                    "contentId" to contentId,
                    "title" to title.take(180),
                    "message" to message.take(300),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    private suspend fun writeAuditLog(
        spaceId: String,
        action: String,
        targetType: String,
        targetId: String,
        summary: String
    ) {
        val logRef = db.collection("spaces").document(spaceId).collection("audit_logs").document()
        runCatching {
            logRef.set(
                mapOf(
                    "spaceId" to spaceId,
                    "actorUid" to spaceId,
                    "action" to action.take(60),
                    "targetType" to targetType.take(60),
                    "targetId" to targetId.take(128),
                    "summary" to summary.take(400),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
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
