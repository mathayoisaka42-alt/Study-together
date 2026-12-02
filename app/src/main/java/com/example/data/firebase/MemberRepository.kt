package com.example.data.firebase

import com.example.data.model.ActiveMemberContext
import com.example.data.model.ContentAttachment
import com.example.data.model.MemberPreferenceRecord
import com.example.data.model.MemberStatus
import com.example.data.model.SharedContent
import com.example.data.model.SpaceMember
import com.example.data.model.SpaceNotification
import com.example.data.model.SpaceUsernameLookup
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

class MemberRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUid(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Google authentication session required.")
    }

    suspend fun lookupSpaceByAdminUsername(rawUsername: String): Result<SpaceUsernameLookup> {
        requireUid()
        val username = InputValidators.normalizeUsername(rawUsername)
        if (!InputValidators.isValidAdminUsername(username)) {
            return Result.failure(IllegalArgumentException("Enter a valid Admin username (3–30 lowercase letters, numbers, underscores)."))
        }
        val docRef = db.collection("space_usernames").document(username)
        return try {
            val snap = docRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("UNI-LINK space '@$username' was not found."))
            }
            val lookup = snap.toObject(SpaceUsernameLookup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Unable to load space metadata."))
            if (!lookup.active) {
                return Result.failure(IllegalStateException("UNI-LINK space '@$username' is currently paused by its Admin."))
            }
            Result.success(lookup)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun authenticateMemberInSpace(
        spaceLookup: SpaceUsernameLookup,
        rawRegNumber: String,
        rawPassword: String
    ): Result<ActiveMemberContext> {
        val uid = requireUid()
        val regKey = InputValidators.normalizeRegKey(rawRegNumber)
        if (!InputValidators.isValidRegNumber(rawRegNumber) || rawPassword.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter your registration number and password."))
        }

        val memberRef = db.collection("spaces").document(spaceLookup.spaceId).collection("members").document(regKey)
        return try {
            val snap = memberRef.get().await()
            if (!snap.exists()) {
                // Never disclose whether reg number exists in another UNI-LINK space
                return Result.failure(IllegalStateException("Invalid registration number or password for this UNI-LINK space."))
            }
            val member = snap.toObject(SpaceMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Invalid registration number or password for this UNI-LINK space."))

            if (!PasswordHasher.verifyPassword(rawPassword, member.passwordSalt, member.passwordHash)) {
                return Result.failure(IllegalStateException("Invalid registration number or password for this UNI-LINK space."))
            }

            when (member.memberStatus) {
                MemberStatus.PENDING -> return Result.failure(IllegalStateException("Your account is pending Admin approval."))
                MemberStatus.SUSPENDED -> return Result.failure(IllegalStateException("Your account has been suspended by the space Admin."))
                MemberStatus.ACTIVE -> Unit
            }

            // Bind current Google auth UID and establish server-verified active_session
            memberRef.update(
                mapOf(
                    "boundUid" to uid,
                    "lastLoginAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val sessionRef = db.collection("spaces").document(spaceLookup.spaceId)
                .collection("active_sessions").document(uid)
            val existingSession = sessionRef.get().await()
            if (existingSession.exists()) {
                sessionRef.update(
                    mapOf(
                        "regKey" to regKey,
                        "memberName" to member.fullName,
                        "status" to "ACTIVE",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                sessionRef.set(
                    mapOf(
                        "spaceId" to spaceLookup.spaceId,
                        "regKey" to regKey,
                        "memberName" to member.fullName,
                        "status" to "ACTIVE",
                        "authUid" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(
                ActiveMemberContext(
                    spaceId = spaceLookup.spaceId,
                    spaceUsername = spaceLookup.username,
                    spaceName = spaceLookup.spaceName,
                    regKey = regKey,
                    memberName = member.fullName,
                    authUid = uid
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, memberRef.path)
            Result.failure(e)
        }
    }

    fun observePublishedContent(spaceId: String): Flow<List<SharedContent>> = flow {
        val uid = requireUid()
        val path = "spaces/$spaceId/shared_content"
        emitAll(
            db.collection("spaces").document(spaceId).collection("shared_content")
                .whereEqualTo("spaceId", spaceId)
                .whereEqualTo("published", true)
                .whereEqualTo("approved", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SharedContent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .catch { e -> handleStreamError(e, OperationType.LIST, path, uid) }
        )
    }

    fun observeNotifications(spaceId: String): Flow<List<SpaceNotification>> = flow {
        val uid = requireUid()
        val path = "spaces/$spaceId/notifications"
        emitAll(
            db.collection("spaces").document(spaceId).collection("notifications")
                .whereEqualTo("spaceId", spaceId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SpaceNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { e -> handleStreamError(e, OperationType.LIST, path, uid) }
        )
    }

    fun observeSavedItems(ownerUid: String): Flow<List<MemberPreferenceRecord>> = flow {
        val uid = requireUid()
        if (uid != ownerUid) throw SecurityException("Owner mismatch")
        val path = "private_workspaces/$ownerUid/saved_items"
        emitAll(
            db.collection("private_workspaces").document(ownerUid).collection("saved_items")
                .snapshots()
                .map { snap ->
                    snap.toObjects(MemberPreferenceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { e -> handleStreamError(e, OperationType.LIST, path, uid) }
        )
    }

    fun observeRecentItems(ownerUid: String): Flow<List<MemberPreferenceRecord>> = flow {
        val uid = requireUid()
        if (uid != ownerUid) throw SecurityException("Owner mismatch")
        val path = "private_workspaces/$ownerUid/recent_items"
        emitAll(
            db.collection("private_workspaces").document(ownerUid).collection("recent_items")
                .snapshots()
                .map { snap ->
                    snap.toObjects(MemberPreferenceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { e -> handleStreamError(e, OperationType.LIST, path, uid) }
        )
    }

    fun observeReadNotifications(ownerUid: String): Flow<Set<String>> = flow {
        val uid = requireUid()
        if (uid != ownerUid) throw SecurityException("Owner mismatch")
        val path = "private_workspaces/$ownerUid/read_notifications"
        emitAll(
            db.collection("private_workspaces").document(ownerUid).collection("read_notifications")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .catch { e -> handleStreamError(e, OperationType.LIST, path, uid) }
        )
    }

    suspend fun toggleSaveItem(spaceId: String, item: SharedContent, currentlySaved: Boolean): Result<Unit> {
        val uid = requireUid()
        val ref = db.collection("private_workspaces").document(uid).collection("saved_items").document(item.id)
        return try {
            if (currentlySaved) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "ownerUid" to uid,
                        "spaceId" to spaceId,
                        "refId" to item.id,
                        "title" to item.title.take(180),
                        "sectionType" to item.sectionType,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun recordRecentView(spaceId: String, item: SharedContent): Result<Unit> {
        val uid = requireUid()
        val ref = db.collection("private_workspaces").document(uid).collection("recent_items").document(item.id)
        return try {
            ref.set(
                mapOf(
                    "ownerUid" to uid,
                    "spaceId" to spaceId,
                    "refId" to item.id,
                    "title" to item.title.take(180),
                    "sectionType" to item.sectionType,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(spaceId: String, notif: SpaceNotification): Result<Unit> {
        val uid = requireUid()
        val ref = db.collection("private_workspaces").document(uid).collection("read_notifications").document(notif.id)
        return try {
            ref.set(
                mapOf(
                    "ownerUid" to uid,
                    "spaceId" to spaceId,
                    "refId" to notif.id,
                    "title" to notif.title.take(180),
                    "sectionType" to notif.sectionType,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun fetchAttachment(spaceId: String, attachmentId: String): Result<ContentAttachment> {
        requireUid()
        val ref = db.collection("spaces").document(spaceId).collection("attachments").document(attachmentId)
        return try {
            val snap = ref.get().await()
            val att = snap.toObject(ContentAttachment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Attachment not found."))
            Result.success(att)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, ref.path)
            Result.failure(e)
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
