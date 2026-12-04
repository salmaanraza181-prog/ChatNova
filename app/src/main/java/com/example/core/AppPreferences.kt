package com.example.core

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom

private val Context.chatNovaDataStore: DataStore<Preferences> by preferencesDataStore(name = "chatnova_prefs")

class AppPreferences(private val context: Context) {
    val appContext: Context = context.applicationContext

    private fun pinHashKey(uid: String) = stringPreferencesKey("pin_hash_$uid")
    private fun pinSaltKey(uid: String) = stringPreferencesKey("pin_salt_$uid")
    private fun biometricLockKey(uid: String) = booleanPreferencesKey("biometric_lock_$uid")
    private fun lockedChatsKey(uid: String) = stringSetPreferencesKey("locked_chats_$uid")
    private fun draftKey(uid: String, chatId: String) = stringPreferencesKey("draft_${uid}_$chatId")
    private fun chatWallpaperKey(uid: String, chatId: String) = stringPreferencesKey("wallpaper_${uid}_$chatId")
    private fun customColorKey(uid: String, chatId: String) = stringPreferencesKey("bubble_color_${uid}_$chatId")
    private fun notifSoundKey(uid: String) = booleanPreferencesKey("notif_sound_$uid")
    private fun notifVibrateKey(uid: String) = booleanPreferencesKey("notif_vibrate_$uid")
    private fun notifReactionsKey(uid: String) = booleanPreferencesKey("notif_reactions_$uid")
    private fun notifPreviewKey(uid: String) = booleanPreferencesKey("notif_preview_$uid")
    private fun locallySeenStatusesKey(uid: String) = stringSetPreferencesKey("locally_seen_statuses_$uid")
    private fun e2eeKeyRingKey(uid: String) = stringPreferencesKey("e2ee_keyring_v2_$uid")
    private fun e2eeLocalWrapKey(uid: String) = stringPreferencesKey("e2ee_local_wrap_$uid")
    private fun cachedChatPreviewKey(uid: String, chatId: String) = stringPreferencesKey("chat_preview_${uid}_$chatId")

    fun observeHasPin(uid: String): Flow<Boolean> = context.chatNovaDataStore.data.map { prefs ->
        !prefs[pinHashKey(uid)].isNullOrBlank()
    }

    fun observeBiometricEnabled(uid: String): Flow<Boolean> = context.chatNovaDataStore.data.map { prefs ->
        prefs[biometricLockKey(uid)] ?: false
    }

    fun observeLockedChatIds(uid: String): Flow<Set<String>> = context.chatNovaDataStore.data.map { prefs ->
        prefs[lockedChatsKey(uid)] ?: emptySet()
    }

    fun observeLocallySeenStatusIds(uid: String): Flow<Set<String>> = context.chatNovaDataStore.data.map { prefs ->
        prefs[locallySeenStatusesKey(uid)] ?: emptySet()
    }

    suspend fun markStatusSeenLocally(uid: String, statusId: String) {
        context.chatNovaDataStore.edit { prefs ->
            val updated = (prefs[locallySeenStatusesKey(uid)] ?: emptySet()).toMutableSet()
            updated.add(statusId)
            prefs[locallySeenStatusesKey(uid)] = updated
        }
    }

    suspend fun saveE2eeKeyRingJson(uid: String, json: String) {
        context.chatNovaDataStore.edit { prefs ->
            prefs[e2eeKeyRingKey(uid)] = json
        }
    }

    fun observeE2eeKeyRingJson(uid: String): Flow<String?> = context.chatNovaDataStore.data.map { prefs ->
        prefs[e2eeKeyRingKey(uid)]
    }

    suspend fun saveLocalFallbackWrapKey(uid: String, keyBase64: String) {
        context.chatNovaDataStore.edit { prefs ->
            prefs[e2eeLocalWrapKey(uid)] = keyBase64
        }
    }

    fun observeLocalFallbackWrapKey(uid: String): Flow<String?> = context.chatNovaDataStore.data.map { prefs ->
        prefs[e2eeLocalWrapKey(uid)]
    }

    fun observeCachedChatPreviews(uid: String): Flow<Map<String, String>> = context.chatNovaDataStore.data.map { prefs ->
        val prefix = "chat_preview_${uid}_"
        prefs.asMap().entries.mapNotNull { (key, value) ->
            if (key.name.startsWith(prefix) && value is String) {
                key.name.removePrefix(prefix) to value
            } else null
        }.toMap()
    }

    suspend fun saveCachedChatPreview(uid: String, chatId: String, preview: String) {
        context.chatNovaDataStore.edit { prefs ->
            if (preview.isBlank()) prefs.remove(cachedChatPreviewKey(uid, chatId))
            else prefs[cachedChatPreviewKey(uid, chatId)] = preview.take(240)
        }
    }

    fun observeDraft(uid: String, chatId: String): Flow<String> = context.chatNovaDataStore.data.map { prefs ->
        prefs[draftKey(uid, chatId)] ?: ""
    }

    fun observeChatTheme(uid: String, chatId: String): Flow<Pair<String, String>> = context.chatNovaDataStore.data.map { prefs ->
        (prefs[chatWallpaperKey(uid, chatId)] ?: "OBSIDIAN") to (prefs[customColorKey(uid, chatId)] ?: "EMERALD")
    }

    fun observeNotificationPrefs(uid: String): Flow<Map<String, Boolean>> = context.chatNovaDataStore.data.map { prefs ->
        mapOf(
            "sound" to (prefs[notifSoundKey(uid)] ?: true),
            "vibrate" to (prefs[notifVibrateKey(uid)] ?: true),
            "reactions" to (prefs[notifReactionsKey(uid)] ?: true),
            "preview" to (prefs[notifPreviewKey(uid)] ?: true)
        )
    }

    suspend fun setNotificationPref(uid: String, key: String, value: Boolean) {
        context.chatNovaDataStore.edit { prefs ->
            when (key) {
                "sound" -> prefs[notifSoundKey(uid)] = value
                "vibrate" -> prefs[notifVibrateKey(uid)] = value
                "reactions" -> prefs[notifReactionsKey(uid)] = value
                "preview" -> prefs[notifPreviewKey(uid)] = value
            }
        }
    }

    suspend fun clearDraftsAndCache(uid: String): Int {
        var clearedDrafts = 0
        context.chatNovaDataStore.edit { prefs ->
            val keysToRemove = prefs.asMap().keys.filter { it.name.startsWith("draft_${uid}_") }
            clearedDrafts = keysToRemove.size
            keysToRemove.forEach { prefs.remove(it) }
        }
        runCatching {
            context.cacheDir?.listFiles()?.forEach { file ->
                file.deleteRecursively()
            }
        }
        return clearedDrafts
    }

    suspend fun savePin(uid: String, pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hash = hashPin(pin, saltB64)
        context.chatNovaDataStore.edit { prefs ->
            prefs[pinSaltKey(uid)] = saltB64
            prefs[pinHashKey(uid)] = hash
        }
    }

    suspend fun clearPin(uid: String) {
        context.chatNovaDataStore.edit { prefs ->
            prefs.remove(pinSaltKey(uid))
            prefs.remove(pinHashKey(uid))
        }
    }

    suspend fun verifyPin(uid: String, pin: String): Boolean {
        var valid = false
        context.chatNovaDataStore.edit { prefs ->
            val salt = prefs[pinSaltKey(uid)]
            val storedHash = prefs[pinHashKey(uid)]
            if (!salt.isNullOrBlank() && !storedHash.isNullOrBlank()) {
                valid = MessageDigest.isEqual(
                    hashPin(pin, salt).toByteArray(),
                    storedHash.toByteArray()
                )
            }
        }
        return valid
    }

    suspend fun setBiometricEnabled(uid: String, enabled: Boolean) {
        context.chatNovaDataStore.edit { prefs ->
            prefs[biometricLockKey(uid)] = enabled
        }
    }

    suspend fun toggleChatLock(uid: String, chatId: String, locked: Boolean) {
        context.chatNovaDataStore.edit { prefs ->
            val current = (prefs[lockedChatsKey(uid)] ?: emptySet()).toMutableSet()
            if (locked) current.add(chatId) else current.remove(chatId)
            prefs[lockedChatsKey(uid)] = current
        }
    }

    suspend fun saveDraft(uid: String, chatId: String, draft: String) {
        context.chatNovaDataStore.edit { prefs ->
            if (draft.isBlank()) prefs.remove(draftKey(uid, chatId))
            else prefs[draftKey(uid, chatId)] = draft
        }
    }

    suspend fun saveChatTheme(uid: String, chatId: String, wallpaper: String, bubbleColor: String) {
        context.chatNovaDataStore.edit { prefs ->
            prefs[chatWallpaperKey(uid, chatId)] = wallpaper
            prefs[customColorKey(uid, chatId)] = bubbleColor
        }
    }

    private fun hashPin(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$salt:$pin".toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(digest, Base64.NO_WRAP)
    }
}
