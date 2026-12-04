package com.example.data.repository

import android.content.Context
import android.os.Build
import com.example.R
import com.example.core.AppPreferences
import com.example.core.E2EECryptoManager
import com.example.core.OperationType
import com.example.core.PhoneContactsHelper
import com.example.core.handleFirestoreError
import com.example.data.model.ContactRecord
import com.example.data.model.ContactSyncResult
import com.example.data.model.DeviceSession
import com.example.data.model.MatchedPhoneContact
import com.example.data.model.PhoneDirectoryEntry
import com.example.data.model.PrivateAccount
import com.example.data.model.UnmatchedPhoneContact
import com.example.data.model.UserProfile
import com.example.data.model.UserSettings
import com.example.data.model.VaultItem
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
import java.util.UUID

class AuthAndProfileRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeMyProfile(uid: String): Flow<UserProfile?> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val ref = db.collection("users").document(uid)
        emitAll(
            ref.snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, ref.path)
                    }
                    throw error
                }
        )
    }

    fun observePrivateAccount(uid: String): Flow<PrivateAccount?> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val ref = db.collection("users").document(uid).collection("private").document("account")
        emitAll(
            ref.snapshots()
                .map { it.toObject(PrivateAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, ref.path)
                    }
                    throw error
                }
        )
    }

    fun observeSettings(uid: String): Flow<UserSettings> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val ref = db.collection("users").document(uid).collection("settings").document("app")
        emitAll(
            ref.snapshots()
                .map {
                    it.toObject(UserSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: UserSettings(userId = uid)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, ref.path)
                    }
                    throw error
                }
        )
    }

    fun observeDiscoverableUsers(uid: String): Flow<List<UserProfile>> = flow {
        requireUserId()
        val query = db.collection("users").whereEqualTo("discoverable", true)
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.userId != uid }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, "users")
                    }
                    throw error
                }
        )
    }

    fun observeContacts(uid: String): Flow<List<ContactRecord>> = flow {
        requireUserId()
        val col = db.collection("users").document(uid).collection("contacts")
        emitAll(
            col.snapshots()
                .map { it.toObjects(ContactRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, col.path)
                    }
                    throw error
                }
        )
    }

    fun observeDevices(uid: String): Flow<List<DeviceSession>> = flow {
        requireUserId()
        val col = db.collection("users").document(uid).collection("devices")
        emitAll(
            col.snapshots()
                .map { it.toObjects(DeviceSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, col.path)
                    }
                    throw error
                }
        )
    }

    fun observeVaultItems(uid: String): Flow<List<VaultItem>> = flow {
        requireUserId()
        val col = db.collection("users").document(uid).collection("vault")
        emitAll(
            col.snapshots()
                .map { it.toObjects(VaultItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, col.path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserInitialized(
        displayNameFallback: String,
        email: String?,
        prefs: AppPreferences? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            val keyInfo = E2EECryptoManager.ensureIdentityKeyPairAsync(uid, prefs)
            val publicKey = keyInfo?.publicKeyBase64
            val activeKeyId = keyInfo?.keyId
            val localDeviceKeys = E2EECryptoManager.getDevicePublicKeysMap(uid)

            if (!snap.exists()) {
                val safeName = displayNameFallback.trim().ifBlank { "ChatNova User" }.take(60)
                val baseUsername = safeName.lowercase()
                    .replace(Regex("[^a-z0-9_]"), "_")
                    .trim('_')
                    .ifBlank { "nova" }
                    .take(18) + "_" + uid.take(4).lowercase()
                val cleanUsername = baseUsername.replace(Regex("[^a-z0-9_\\-]"), "_").take(30)
                val chatNovaId = "CN-${uid.take(4).uppercase()}-${(1000..9999).random()}"

                val profilePayload = mapOf(
                    "userId" to uid,
                    "username" to cleanUsername,
                    "chatNovaId" to chatNovaId,
                    "displayName" to safeName,
                    "bio" to "Hey there! I'm on ChatNova.",
                    "avatarHue" to ((uid.hashCode().and(0x7fffffff)) % 360).toLong(),
                    "publicKeyBase64" to publicKey,
                    "activeKeyId" to activeKeyId,
                    "devicePublicKeys" to localDeviceKeys.entries.take(12).associate { it.key to it.value },
                    "discoverable" to true,
                    "online" to true,
                    "showOnlineStatus" to true,
                    "showLastSeen" to true,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                userRef.set(profilePayload).await()

                val usernameRef = db.collection("usernames").document(cleanUsername)
                if (!usernameRef.get().await().exists()) {
                    usernameRef.set(
                        mapOf(
                            "userId" to uid,
                            "username" to cleanUsername,
                            "displayName" to safeName,
                            "chatNovaId" to chatNovaId,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } else {
                val existingProfile = snap.toObject(UserProfile::class.java)
                val mergedDeviceKeys = LinkedHashMap<String, String>()
                existingProfile?.devicePublicKeys?.forEach { (k, v) ->
                    if (k.isNotBlank() && v.isNotBlank()) mergedDeviceKeys[k] = v
                }
                existingProfile?.publicKeyBase64?.takeIf { it.isNotBlank() }?.let { legacyPub ->
                    val legacyId = E2EECryptoManager.keyIdFromPublicKey(legacyPub)
                    mergedDeviceKeys.putIfAbsent(legacyId, legacyPub)
                }
                localDeviceKeys.forEach { (k, v) -> mergedDeviceKeys[k] = v }
                val boundedDeviceKeys = mergedDeviceKeys.entries
                    .toList()
                    .takeLast(12)
                    .associate { it.key to it.value }

                val updates = mutableMapOf<String, Any>(
                    "online" to true,
                    "lastSeen" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (boundedDeviceKeys.isNotEmpty()) {
                    updates["devicePublicKeys"] = boundedDeviceKeys
                }
                if (publicKey != null && existingProfile?.publicKeyBase64.isNullOrBlank()) {
                    updates["publicKeyBase64"] = publicKey
                }
                if (activeKeyId != null && existingProfile?.activeKeyId.isNullOrBlank()) {
                    updates["activeKeyId"] = activeKeyId
                }
                userRef.update(updates).await()
            }

            val privRef = userRef.collection("private").document("account")
            val authPhone = auth.currentUser?.phoneNumber?.takeIf { it.isNotBlank() }
            if (!privRef.get().await().exists()) {
                val privPayload = mapOf(
                    "userId" to uid,
                    "email" to email?.take(160),
                    "phone" to authPhone?.take(32),
                    "twoStepEnabled" to false,
                    "appLockEnabled" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                privRef.set(privPayload).await()
            } else if (authPhone != null) {
                runCatching {
                    privRef.update(
                        mapOf(
                            "phone" to authPhone.take(32),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            if (authPhone != null) {
                runCatching { registerPhoneInDirectory(authPhone, "+92") }
            }

            val settingsRef = userRef.collection("settings").document("app")
            if (!settingsRef.get().await().exists()) {
                settingsRef.set(
                    mapOf(
                        "userId" to uid,
                        "themeMode" to "DARK",
                        "accentPreset" to "EMERALD",
                        "themePreset" to "OBSIDIAN_EMERALD",
                        "fontScale" to 1.0,
                        "dataSaver" to false,
                        "aiEnabled" to true,
                        "readReceipts" to true,
                        "notificationsEnabled" to true,
                        "autoTranslateLang" to "English",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val deviceId = ("android_" + Build.MODEL.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")).take(48)
            val deviceRef = userRef.collection("devices").document(deviceId)
            if (!deviceRef.get().await().exists()) {
                val devPayload = mapOf(
                    "userId" to uid,
                    "deviceName" to "${Build.MANUFACTURER} ${Build.MODEL}".take(100),
                    "platform" to "Android ${Build.VERSION.RELEASE}",
                    "keyId" to activeKeyId,
                    "publicKeyBase64" to publicKey,
                    "active" to true,
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                deviceRef.set(devPayload).await()
            } else {
                val devUpdates = mutableMapOf<String, Any>(
                    "active" to true,
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (activeKeyId != null) devUpdates["keyId"] = activeKeyId
                if (publicKey != null) devUpdates["publicKeyBase64"] = publicKey
                deviceRef.update(devUpdates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun fetchProfilesByIds(uids: List<String>): Map<String, UserProfile> {
        val cleanIds = uids.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) return emptyMap()
        val result = LinkedHashMap<String, UserProfile>()
        for (targetUid in cleanIds) {
            runCatching {
                val snap = db.collection("users").document(targetUid).get().await()
                val profile = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (profile != null) {
                    result[targetUid] = profile
                }
            }
        }
        return result
    }

    suspend fun uploadEncryptedKeyBackup(passphrase: String): Result<Int> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (passphrase.length < 4) {
            return Result.failure(IllegalArgumentException("Use at least 4 characters for your recovery passphrase"))
        }
        val blob = E2EECryptoManager.exportEncryptedKeyBackup(uid, passphrase)
            ?: return Result.failure(IllegalStateException("No local encryption keys available to back up"))
        val path = "users/$uid/private/account"
        return try {
            db.document(path).update(
                mapOf(
                    "e2eeKeyBackupBlob" to blob.encryptedBlobBase64,
                    "e2eeKeyBackupSalt" to blob.saltBase64,
                    "e2eeKeyBackupIv" to blob.ivBase64,
                    "e2eeKeyBackupUpdatedAtMs" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(blob.keyCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun restoreEncryptedKeyBackup(passphrase: String, prefs: AppPreferences?): Result<Int> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/private/account"
        return try {
            val snap = db.document(path).get().await()
            val acct = snap.toObject(PrivateAccount::class.java)
                ?: return Result.failure(IllegalStateException("No encrypted key backup found"))
            val blob = acct.e2eeKeyBackupBlob
            val salt = acct.e2eeKeyBackupSalt
            val iv = acct.e2eeKeyBackupIv
            if (blob.isNullOrBlank() || salt.isNullOrBlank() || iv.isNullOrBlank()) {
                return Result.failure(IllegalStateException("No recovery key backup saved on your account yet"))
            }
            val restoreRes = E2EECryptoManager.importEncryptedKeyBackup(
                uid = uid,
                passphrase = passphrase,
                encryptedBlobBase64 = blob,
                saltBase64 = salt,
                ivBase64 = iv,
                prefs = prefs
            )
            if (restoreRes.isSuccess) {
                val userRef = db.collection("users").document(uid)
                val existing = userRef.get().await().toObject(UserProfile::class.java)
                val merged = LinkedHashMap<String, String>().apply {
                    existing?.devicePublicKeys?.let { putAll(it) }
                    putAll(E2EECryptoManager.getDevicePublicKeysMap(uid))
                }.entries.toList().takeLast(12).associate { it.key to it.value }
                if (merged.isNotEmpty()) {
                    userRef.update(
                        mapOf(
                            "devicePublicKeys" to merged,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            restoreRes
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        displayName: String,
        username: String,
        bio: String,
        photoBase64: String? = null,
        discoverable: Boolean = true,
        showOnlineStatus: Boolean = true,
        showLastSeen: Boolean = true,
        photoVisibility: String = "EVERYONE",
        lastSeenVisibility: String = "EVERYONE",
        aboutVisibility: String = "EVERYONE"
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanName = displayName.trim().take(60)
        val cleanUser = username.trim().lowercase().replace(Regex("[^a-z0-9_\\-]"), "_").take(30)
        val cleanBio = bio.trim().take(200)
        if (cleanName.isEmpty() || cleanUser.length < 3) {
            return Result.failure(IllegalArgumentException("Display name and username (min 3 chars) are required."))
        }
        if (photoBase64 != null && photoBase64.length > 250000) {
            return Result.failure(IllegalArgumentException("Profile photo is too large. Choose a smaller image."))
        }
        val validVis = setOf("EVERYONE", "CONTACTS", "NOBODY")
        val safePhotoVis = if (photoVisibility in validVis) photoVisibility else "EVERYONE"
        val safeSeenVis = if (lastSeenVisibility in validVis) lastSeenVisibility else "EVERYONE"
        val safeAboutVis = if (aboutVisibility in validVis) aboutVisibility else "EVERYONE"
        return try {
            val userRef = db.collection("users").document(uid)
            val existing = userRef.get().await().toObject(UserProfile::class.java)
            val safeNovaId = (existing?.chatNovaId ?: "CN-USER").trim().ifBlank { "CN-USER" }.padEnd(3, '0').take(32)
            if (existing != null && existing.username != cleanUser) {
                val targetClaim = db.collection("usernames").document(cleanUser).get().await()
                if (targetClaim.exists() && targetClaim.getString("userId") != uid) {
                    return Result.failure(IllegalStateException("@$cleanUser is already taken."))
                }
                if (targetClaim.exists()) {
                    db.collection("usernames").document(cleanUser).update(
                        mapOf(
                            "displayName" to cleanName,
                            "chatNovaId" to safeNovaId,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    db.collection("usernames").document(cleanUser).set(
                        mapOf(
                            "userId" to uid,
                            "username" to cleanUser,
                            "displayName" to cleanName,
                            "chatNovaId" to safeNovaId,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                if (existing.username.isNotBlank()) {
                    runCatching { db.collection("usernames").document(existing.username).delete().await() }
                }
            }
            val updates = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "username" to cleanUser,
                "bio" to cleanBio,
                "discoverable" to discoverable,
                "showOnlineStatus" to showOnlineStatus,
                "showLastSeen" to showLastSeen,
                "photoVisibility" to safePhotoVis,
                "lastSeenVisibility" to safeSeenVis,
                "aboutVisibility" to safeAboutVis,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (photoBase64 != null) {
                updates["photoBase64"] = photoBase64
            }
            userRef.update(updates).await()
            if (existing?.phoneHash != null) {
                runCatching {
                    db.collection("phone_directory").document(existing.phoneHash).update(
                        mapOf(
                            "displayName" to cleanName,
                            "username" to cleanUser,
                            "chatNovaId" to safeNovaId,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun updatePrivateAccount(
        phone: String?,
        twoStepEnabled: Boolean,
        appLockEnabled: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/private/account"
        return try {
            val updates = mutableMapOf<String, Any>(
                "twoStepEnabled" to twoStepEnabled,
                "appLockEnabled" to appLockEnabled,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!phone.isNullOrBlank()) {
                updates["phone"] = phone.trim().take(32)
            }
            val docRef = db.document(path)
            try {
                docRef.update(updates).await()
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                    val createPayload = mutableMapOf<String, Any>(
                        "userId" to uid,
                        "twoStepEnabled" to twoStepEnabled,
                        "appLockEnabled" to appLockEnabled,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (!phone.isNullOrBlank()) {
                        createPayload["phone"] = phone.trim().take(32)
                    }
                    docRef.set(createPayload).await()
                } else {
                    throw e
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSettings(settings: UserSettings): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/settings/app"
        val safeThemeMode = if (settings.themeMode in listOf("DARK", "LIGHT", "SYSTEM")) settings.themeMode else "DARK"
        val safeAccent = if (settings.accentPreset in listOf("EMERALD", "CYAN", "GOLD", "VIOLET")) settings.accentPreset else "EMERALD"
        val safeThemePreset = if (settings.themePreset in listOf("OBSIDIAN_EMERALD", "MIDNIGHT_SAPPHIRE", "ROYAL_AMETHYST", "CRIMSON_PULSE", "SOLAR_GOLD")) settings.themePreset else "OBSIDIAN_EMERALD"
        val safeLang = settings.autoTranslateLang.trim().ifBlank { "English" }.take(40)
        val safeStatusPrivacy = if (settings.statusPrivacyMode in listOf("MY_CONTACTS", "MY_CONTACTS_EXCEPT", "ONLY_SHARE_WITH")) settings.statusPrivacyMode else "MY_CONTACTS"
        val updates = mapOf(
            "themeMode" to safeThemeMode,
            "accentPreset" to safeAccent,
            "themePreset" to safeThemePreset,
            "fontScale" to settings.fontScale.coerceIn(0.85, 1.35),
            "dataSaver" to settings.dataSaver,
            "aiEnabled" to settings.aiEnabled,
            "readReceipts" to settings.readReceipts,
            "notificationsEnabled" to settings.notificationsEnabled,
            "autoTranslateLang" to safeLang,
            "statusPrivacyMode" to safeStatusPrivacy,
            "statusExcludedUids" to settings.statusExcludedUids.take(500),
            "statusIncludedUids" to settings.statusIncludedUids.take(500),
            "mutedStatusAuthorUids" to settings.mutedStatusAuthorUids.take(500),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            val docRef = db.document(path)
            try {
                docRef.update(updates).await()
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                    docRef.set(
                        updates + mapOf(
                            "userId" to uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    throw e
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun lookupByUsername(usernameInput: String): Result<UserProfile?> {
        requireUserId()
        val trimmed = usernameInput.trim().removePrefix("@")
        val clean = trimmed.lowercase().replace(Regex("[^a-z0-9_\\-]"), "")
        if (clean.length < 3) return Result.success(null)
        return try {
            val claim = db.collection("usernames").document(clean).get().await()
            val targetUid = claim.getString("userId")
            if (!targetUid.isNullOrBlank()) {
                val profile = db.collection("users").document(targetUid).get().await()
                    .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (profile != null) return Result.success(profile)
            }
            val discoverableSnap = db.collection("users")
                .whereEqualTo("discoverable", true)
                .get()
                .await()
            val matched = discoverableSnap
                .toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .firstOrNull {
                    it.username.equals(clean, ignoreCase = true) ||
                        it.chatNovaId.equals(trimmed, ignoreCase = true) ||
                        it.displayName.equals(trimmed, ignoreCase = true)
                }
            Result.success(matched)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "usernames/$clean")
            Result.failure(e)
        }
    }

    suspend fun getUserProfileById(targetUid: String): Result<UserProfile?> {
        requireUserId()
        if (targetUid.isBlank()) return Result.success(null)
        return try {
            val profile = db.collection("users").document(targetUid).get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "users/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun registerPhoneInDirectory(
        phoneInput: String,
        defaultDialCode: String
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val e164 = PhoneContactsHelper.normalizeToE164(phoneInput, defaultDialCode)
            ?: return Result.failure(IllegalArgumentException("Enter a valid phone number with country code."))
        val hash = PhoneContactsHelper.computePhoneHash(e164)
        return try {
            val userRef = db.collection("users").document(uid)
            val profile = userRef.get().await().toObject(UserProfile::class.java)
            if (profile?.phoneHash != null && profile.phoneHash != hash) {
                runCatching { db.collection("phone_directory").document(profile.phoneHash).delete().await() }
            }
            val dirRef = db.collection("phone_directory").document(hash)
            val dirSnap = dirRef.get().await()
            val cleanName = (profile?.displayName ?: "ChatNova User").trim().ifBlank { "ChatNova User" }.take(60)
            val cleanUser = (profile?.username ?: "user_${uid.take(4)}").trim().padEnd(3, '_').take(30)
            val cleanNovaId = (profile?.chatNovaId ?: "CN-0000").trim().padEnd(3, '0').take(32)
            if (dirSnap.exists() && dirSnap.getString("userId") == uid) {
                dirRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "username" to cleanUser,
                        "chatNovaId" to cleanNovaId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else if (!dirSnap.exists()) {
                dirRef.set(
                    mapOf(
                        "userId" to uid,
                        "phoneHash" to hash,
                        "displayName" to cleanName,
                        "username" to cleanUser,
                        "chatNovaId" to cleanNovaId,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            userRef.update(
                mapOf(
                    "phoneHash" to hash,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.document("users/$uid/private/account").update(
                mapOf(
                    "phone" to e164,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(e164)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "phone_directory/$hash")
            Result.failure(e)
        }
    }

    suspend fun lookupByPhone(phoneInput: String, defaultDialCode: String): Result<UserProfile?> {
        requireUserId()
        val e164 = PhoneContactsHelper.normalizeToE164(phoneInput, defaultDialCode)
            ?: return Result.success(null)
        val hash = PhoneContactsHelper.computePhoneHash(e164)
        return try {
            val dirSnap = db.collection("phone_directory").document(hash).get().await()
            val targetUid = dirSnap.getString("userId")
            if (targetUid.isNullOrBlank()) return Result.success(null)
            val profile = db.collection("users").document(targetUid).get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "phone_directory/$hash")
            Result.failure(e)
        }
    }

    suspend fun syncPhoneContacts(
        context: Context,
        defaultDialCode: String
    ): Result<ContactSyncResult> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val deviceContacts = PhoneContactsHelper.readDeviceContacts(context, defaultDialCode)
            val matched = mutableListOf<MatchedPhoneContact>()
            val unmatched = mutableListOf<UnmatchedPhoneContact>()
            for (dc in deviceContacts) {
                val snap = runCatching { db.collection("phone_directory").document(dc.phoneHash).get().await() }.getOrNull()
                val targetUid = snap?.getString("userId")
                if (!targetUid.isNullOrBlank() && targetUid != uid) {
                    val peerProfile = runCatching {
                        db.collection("users").document(targetUid).get().await()
                            .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }.getOrNull()
                    if (peerProfile != null) {
                        saveContact(peerProfile)
                        matched += MatchedPhoneContact(
                            deviceName = dc.name,
                            phoneDisplay = dc.normalizedE164,
                            profile = peerProfile
                        )
                        continue
                    }
                }
                if (targetUid != uid) {
                    unmatched += UnmatchedPhoneContact(
                        deviceName = dc.name,
                        phoneDisplay = dc.normalizedE164
                    )
                }
            }
            Result.success(
                ContactSyncResult(
                    matched = matched.distinctBy { it.profile.userId },
                    unmatchedToInvite = unmatched
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "phone_directory")
            Result.failure(e)
        }
    }

    suspend fun saveContact(
        peer: UserProfile,
        category: String = "PERSONAL",
        favorite: Boolean = false
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (peer.userId.isBlank() || peer.userId == uid) return Result.success(Unit)
        val path = "users/$uid/contacts/${peer.userId}"
        val safeDisplay = peer.displayName.trim().ifBlank { "ChatNova User" }.take(60)
        val safeUser = peer.username.trim().ifBlank { "user_${peer.userId.take(4)}" }.padEnd(3, '_').take(30)
        val safeNovaId = peer.chatNovaId.trim().ifBlank { "CN-USER" }.padEnd(3, '0').take(32)
        val safeCategory = if (category in listOf("PERSONAL", "FAMILY", "FRIENDS", "WORK", "IMPORTANT")) category else "PERSONAL"
        return try {
            val ref = db.document(path)
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "displayName" to safeDisplay,
                        "username" to safeUser,
                        "chatNovaId" to safeNovaId,
                        "category" to safeCategory,
                        "favorite" to favorite,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "contactUid" to peer.userId,
                        "displayName" to safeDisplay,
                        "username" to safeUser,
                        "chatNovaId" to safeNovaId,
                        "category" to safeCategory,
                        "favorite" to favorite,
                        "blocked" to false,
                        "muted" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleBlockContact(contactUid: String, blocked: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/contacts/$contactUid"
        return try {
            val ref = db.document(path)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(mapOf("blocked" to blocked, "updatedAt" to FieldValue.serverTimestamp())).await()
            } else {
                val peer = db.collection("users").document(contactUid).get().await()
                    .toObject(UserProfile::class.java)
                val safeDisplay = (peer?.displayName ?: "User").trim().ifBlank { "User" }.take(60)
                val safeUsername = (peer?.username ?: "user_cn").trim().ifBlank { "user_cn" }.padEnd(3, '_').take(30)
                val safeNovaId = (peer?.chatNovaId ?: "CN-USER").trim().ifBlank { "CN-USER" }.padEnd(3, '0').take(32)
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "contactUid" to contactUid,
                        "displayName" to safeDisplay,
                        "username" to safeUsername,
                        "chatNovaId" to safeNovaId,
                        "category" to "PERSONAL",
                        "favorite" to false,
                        "blocked" to blocked,
                        "muted" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFavoriteContact(contactUid: String, favorite: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/contacts/$contactUid"
        return try {
            db.document(path).update(
                mapOf("favorite" to favorite, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addVaultItem(title: String, content: String, itemType: String = "NOTE"): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanTitle = title.trim().take(120)
        val cleanContent = content.trim().take(4000)
        if (cleanTitle.isEmpty() || cleanContent.isEmpty()) {
            return Result.failure(IllegalArgumentException("Title and content are required."))
        }
        val safeType = if (itemType in listOf("NOTE", "MEDIA_REF", "KEY")) itemType else "NOTE"
        val itemId = "vault_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "users/$uid/vault/$itemId"
        return try {
            db.document(path).set(
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "content" to cleanContent,
                    "itemType" to safeType,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteVaultItem(itemId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/vault/$itemId"
        return try {
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeDevice(deviceId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/devices/$deviceId"
        return try {
            val devSnap = db.document(path).get().await()
            val revokedKeyId = devSnap.getString("keyId")
            db.document(path).delete().await()
            if (!revokedKeyId.isNullOrBlank()) {
                runCatching {
                    val userRef = db.collection("users").document(uid)
                    val profile = userRef.get().await().toObject(UserProfile::class.java)
                    if (profile != null && profile.devicePublicKeys.containsKey(revokedKeyId)) {
                        val updatedKeys = profile.devicePublicKeys.toMutableMap().apply { remove(revokedKeyId) }
                        userRef.update(
                            mapOf(
                                "devicePublicKeys" to updatedKeys,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAccountData(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val userRef = db.collection("users").document(uid)
            val profile = userRef.get().await().toObject(UserProfile::class.java)
            if (profile != null && profile.username.isNotBlank()) {
                runCatching { db.collection("usernames").document(profile.username).delete().await() }
            }
            runCatching { userRef.collection("private").document("account").delete().await() }
            runCatching { userRef.collection("settings").document("app").delete().await() }
            userRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
            Result.failure(e)
        }
    }
}
