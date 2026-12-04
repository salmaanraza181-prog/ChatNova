package com.example.data.repository

import android.content.Context
import android.graphics.Paint
import androidx.core.graphics.PaintCompat
import com.example.BuildConfig
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.EmojiEntry
import com.example.data.model.EmojiGifUserPrefs
import com.example.data.model.GifItem
import com.example.data.model.StickerItem
import com.example.data.model.StickerPack
import com.example.data.model.UserStickerPackDoc
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.TimeUnit

sealed interface GifFeedResult {
    data class Success(val items: List<GifItem>) : GifFeedResult
    data object NotConfigured : GifFeedResult
    data class Error(val message: String) : GifFeedResult
}

class EmojiGifStickerRepository(
    private val context: Context,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id)
    ),
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    @Volatile
    private var cachedEmojis: List<EmojiEntry>? = null

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing Emoji & Sticker preferences.")
    }

    suspend fun loadAllUnicodeEmojis(): List<EmojiEntry> = withContext(Dispatchers.IO) {
        cachedEmojis?.let { return@withContext it }
        val paint = Paint()
        val parsed = mutableListOf<EmojiEntry>()
        context.assets.open("unicode_emojis.tsv").bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.forEach { raw ->
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("#")) return@forEach
                val parts = line.split('\t')
                if (parts.size >= 4) {
                    val emoji = parts[0].trim()
                    if (emoji.isNotEmpty() && PaintCompat.hasGlyph(paint, emoji)) {
                        parsed += EmojiEntry(
                            emoji = emoji,
                            name = parts[1].trim(),
                            category = parts[2].trim(),
                            keywords = parts[3].trim(),
                            supportsSkinTone = parts.getOrNull(4)?.trim() == "1"
                        )
                    }
                }
            }
        }
        cachedEmojis = parsed
        parsed
    }

    fun observeUserPrefs(uid: String): Flow<EmojiGifUserPrefs> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val ref = db.collection("users").document(uid).collection("emoji_prefs").document("state")
        emitAll(
            ref.snapshots()
                .map { snap ->
                    snap.toObject(EmojiGifUserPrefs::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: EmojiGifUserPrefs(userId = uid)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, ref.path)
                    }
                    throw error
                }
        )
    }

    fun observeCustomStickerPacks(uid: String): Flow<List<StickerPack>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        val col = db.collection("users").document(uid).collection("sticker_packs")
        emitAll(
            col.snapshots()
                .map { snap ->
                    snap.toObjects(UserStickerPackDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { doc -> docToStickerPack(doc) }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, col.path)
                    }
                    throw error
                }
        )
    }

    suspend fun recordEmojiUsed(currentPrefs: EmojiGifUserPrefs, emoji: String) {
        val uid = auth.currentUser?.uid ?: return
        val path = "users/$uid/emoji_prefs/state"
        val updatedCounts = currentPrefs.emojiCounts.toMutableMap()
        updatedCounts[emoji] = (updatedCounts[emoji] ?: 0L) + 1L
        val ordered = (listOf(emoji) + currentPrefs.recentEmojis.filter { it != emoji })
            .sortedByDescending { e ->
                val freq = updatedCounts[e] ?: 0L
                val recencyBonus = if (e == emoji) 1_000_000L else 0L
                recencyBonus + freq
            }
            .take(48)
        savePrefsMap(
            path = path,
            uid = uid,
            prefs = currentPrefs.copy(recentEmojis = ordered, emojiCounts = updatedCounts)
        )
    }

    suspend fun clearRecentEmojis(currentPrefs: EmojiGifUserPrefs): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/emoji_prefs/state"
        return savePrefsMap(
            path = path,
            uid = uid,
            prefs = currentPrefs.copy(recentEmojis = emptyList(), emojiCounts = emptyMap())
        )
    }

    suspend fun recordGifUsed(currentPrefs: EmojiGifUserPrefs, gif: GifItem) {
        val uid = auth.currentUser?.uid ?: return
        val json = gifToJson(gif)
        val existing = currentPrefs.recentGifsJson.filterNot {
            runCatching { JSONObject(it).optString("id") == gif.id }.getOrDefault(false)
        }
        val updated = (listOf(json) + existing).take(24)
        savePrefsMap(
            path = "users/$uid/emoji_prefs/state",
            uid = uid,
            prefs = currentPrefs.copy(recentGifsJson = updated)
        )
    }

    suspend fun recordStickerUsed(currentPrefs: EmojiGifUserPrefs, stickerId: String) {
        val uid = auth.currentUser?.uid ?: return
        val updated = (listOf(stickerId) + currentPrefs.recentStickerIds.filter { it != stickerId }).take(36)
        savePrefsMap(
            path = "users/$uid/emoji_prefs/state",
            uid = uid,
            prefs = currentPrefs.copy(recentStickerIds = updated)
        )
    }

    suspend fun toggleFavoriteSticker(currentPrefs: EmojiGifUserPrefs, stickerId: String): Result<Boolean> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val isFav = stickerId in currentPrefs.favoriteStickerIds
        val updated = if (isFav) {
            currentPrefs.favoriteStickerIds.filter { it != stickerId }
        } else {
            (listOf(stickerId) + currentPrefs.favoriteStickerIds).distinct().take(90)
        }
        val res = savePrefsMap(
            path = "users/$uid/emoji_prefs/state",
            uid = uid,
            prefs = currentPrefs.copy(favoriteStickerIds = updated)
        )
        return res.map { !isFav }
    }

    suspend fun togglePackInstalled(currentPrefs: EmojiGifUserPrefs, packId: String): Result<Boolean> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val installed = packId in currentPrefs.downloadedPackIds
        val updated = if (installed) {
            currentPrefs.downloadedPackIds.filter { it != packId }
        } else {
            (currentPrefs.downloadedPackIds + packId).distinct().take(48)
        }
        val res = savePrefsMap(
            path = "users/$uid/emoji_prefs/state",
            uid = uid,
            prefs = currentPrefs.copy(downloadedPackIds = updated)
        )
        return res.map { !installed }
    }

    suspend fun createCustomStickerPack(
        title: String,
        description: String,
        authorName: String,
        stickers: List<StickerItem>,
        currentPrefs: EmojiGifUserPrefs
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val packId = "custom_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val path = "users/$uid/sticker_packs/$packId"
        val stickersJson = stickers.take(24).map { sticker ->
            JSONObject().apply {
                put("id", sticker.id)
                put("packId", packId)
                put("label", sticker.label.take(40))
                put("emojiFallback", sticker.emojiFallback)
                if (!sticker.imageBase64.isNullOrBlank()) put("imageBase64", sticker.imageBase64)
                put("accentHex", sticker.accentHex)
                put("animated", sticker.animated)
            }.toString()
        }
        return try {
            db.document(path).set(
                mapOf(
                    "userId" to uid,
                    "title" to title.trim().ifBlank { "Custom Pack" }.take(80),
                    "author" to authorName.trim().ifBlank { "Me" }.take(60),
                    "description" to description.trim().take(240),
                    "animated" to stickers.any { it.animated },
                    "stickersJson" to stickersJson,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val updatedPacks = (currentPrefs.downloadedPackIds + packId).distinct().take(48)
            savePrefsMap("users/$uid/emoji_prefs/state", uid, currentPrefs.copy(downloadedPackIds = updatedPacks))
            Result.success(packId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomStickerPack(packId: String, currentPrefs: EmojiGifUserPrefs): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/sticker_packs/$packId"
        return try {
            db.document(path).delete().await()
            savePrefsMap(
                "users/$uid/emoji_prefs/state",
                uid,
                currentPrefs.copy(downloadedPackIds = currentPrefs.downloadedPackIds.filter { it != packId })
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun savePrefsMap(path: String, uid: String, prefs: EmojiGifUserPrefs): Result<Unit> {
        return try {
            val ref = db.document(path)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "recentEmojis" to prefs.recentEmojis.take(100),
                        "emojiCounts" to prefs.emojiCounts,
                        "recentGifsJson" to prefs.recentGifsJson.take(40),
                        "recentStickerIds" to prefs.recentStickerIds.take(60),
                        "favoriteStickerIds" to prefs.favoriteStickerIds.take(100),
                        "downloadedPackIds" to prefs.downloadedPackIds.take(50),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "recentEmojis" to prefs.recentEmojis.take(100),
                        "emojiCounts" to prefs.emojiCounts,
                        "recentGifsJson" to prefs.recentGifsJson.take(40),
                        "recentStickerIds" to prefs.recentStickerIds.take(60),
                        "favoriteStickerIds" to prefs.favoriteStickerIds.take(100),
                        "downloadedPackIds" to prefs.downloadedPackIds.take(50),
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

    private fun sanitizeSecret(raw: String): String {
        val trimmed = raw.trim().trim('"')
        return if (trimmed.isBlank() || trimmed.endsWith("_PLACEHOLDER")) "" else trimmed
    }

    fun isGifProviderConfigured(): Boolean {
        return sanitizeSecret(BuildConfig.GIF_BACKEND_URL).isNotBlank() ||
            sanitizeSecret(BuildConfig.GIPHY_API_KEY).isNotBlank()
    }

    suspend fun fetchGifs(query: String, category: String = "Trending"): GifFeedResult = withContext(Dispatchers.IO) {
        val backendUrl = sanitizeSecret(BuildConfig.GIF_BACKEND_URL).trimEnd('/')
        val giphyKey = sanitizeSecret(BuildConfig.GIPHY_API_KEY)
        if (backendUrl.isBlank() && giphyKey.isBlank()) {
            return@withContext GifFeedResult.NotConfigured
        }

        val cleanQuery = query.trim()
        val effectiveQuery = when {
            cleanQuery.isNotBlank() -> cleanQuery
            !category.equals("Trending", ignoreCase = true) -> category
            else -> ""
        }

        val url = if (backendUrl.isNotBlank()) {
            val encodedQ = URLEncoder.encode(effectiveQuery, "UTF-8")
            val endpoint = if (effectiveQuery.isNotBlank()) "search" else "trending"
            "$backendUrl?action=$endpoint&q=$encodedQ&limit=30"
        } else {
            val encodedKey = URLEncoder.encode(giphyKey, "UTF-8")
            if (effectiveQuery.isNotBlank()) {
                val encodedQ = URLEncoder.encode(effectiveQuery, "UTF-8")
                "https://api.giphy.com/v1/gifs/search?api_key=$encodedKey&q=$encodedQ&limit=30&rating=pg-13"
            } else {
                "https://api.giphy.com/v1/gifs/trending?api_key=$encodedKey&limit=30&rating=pg-13"
            }
        }

        return@withContext try {
            val request = Request.Builder().url(url).get().build()
            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@use GifFeedResult.Error("GIF provider returned HTTP ${response.code}")
                }
                val root = JSONObject(raw)
                val dataArr = root.optJSONArray("data") ?: JSONArray()
                val items = buildList {
                    for (i in 0 until dataArr.length()) {
                        val obj = dataArr.optJSONObject(i) ?: continue
                        val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                        val title = obj.optString("title").ifBlank { "GIF" }
                        val images = obj.optJSONObject("images")
                        val fixedWidth = images?.optJSONObject("fixed_width")
                        val downsized = images?.optJSONObject("fixed_width_small") ?: fixedWidth
                        val previewUrl = downsized?.optString("url")
                            ?.takeIf { it.isNotBlank() }
                            ?: obj.optString("previewUrl")
                        val gifUrl = fixedWidth?.optString("url")
                            ?.takeIf { it.isNotBlank() }
                            ?: obj.optString("gifUrl")
                            ?: previewUrl
                        if (previewUrl.isNotBlank() && gifUrl.isNotBlank()) {
                            add(
                                GifItem(
                                    id = id,
                                    title = title,
                                    previewUrl = previewUrl,
                                    gifUrl = gifUrl,
                                    width = fixedWidth?.optInt("width", 240) ?: 240,
                                    height = fixedWidth?.optInt("height", 200) ?: 200,
                                    category = category
                                )
                            )
                        }
                    }
                }
                GifFeedResult.Success(items)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            GifFeedResult.Error(e.localizedMessage ?: "Unable to reach GIF provider")
        }
    }

    fun parseRecentGifs(rawList: List<String>): List<GifItem> {
        return rawList.mapNotNull { raw ->
            runCatching {
                val obj = JSONObject(raw)
                GifItem(
                    id = obj.getString("id"),
                    title = obj.optString("title", "GIF"),
                    previewUrl = obj.getString("previewUrl"),
                    gifUrl = obj.getString("gifUrl"),
                    width = obj.optInt("width", 240),
                    height = obj.optInt("height", 200),
                    category = obj.optString("category", "Recent")
                )
            }.getOrNull()
        }
    }

    private fun gifToJson(gif: GifItem): String = JSONObject().apply {
        put("id", gif.id)
        put("title", gif.title)
        put("previewUrl", gif.previewUrl)
        put("gifUrl", gif.gifUrl)
        put("width", gif.width)
        put("height", gif.height)
        put("category", gif.category)
    }.toString()

    private fun docToStickerPack(doc: UserStickerPackDoc): StickerPack {
        val stickers = doc.stickersJson.mapNotNull { raw ->
            runCatching {
                val obj = JSONObject(raw)
                StickerItem(
                    id = obj.getString("id"),
                    packId = doc.id,
                    label = obj.optString("label", "Sticker"),
                    emojiFallback = obj.optString("emojiFallback", "✨"),
                    imageBase64 = obj.optString("imageBase64").takeIf { it.isNotBlank() },
                    accentHex = obj.optString("accentHex", "#00E676"),
                    animated = obj.optBoolean("animated", doc.animated)
                )
            }.getOrNull()
        }
        return StickerPack(
            id = doc.id,
            title = doc.title,
            author = doc.author,
            description = doc.description,
            animated = doc.animated,
            builtIn = false,
            stickers = stickers
        )
    }

    companion object {
        val EMOJI_CATEGORIES = listOf(
            "FREQUENT" to "Frequently Used",
            "SMILEYS" to "Smileys & Emotion",
            "PEOPLE" to "People & Body",
            "ANIMALS" to "Animals & Nature",
            "FOOD" to "Food & Drink",
            "TRAVEL" to "Travel & Places",
            "ACTIVITIES" to "Activities",
            "OBJECTS" to "Objects",
            "SYMBOLS" to "Symbols",
            "FLAGS" to "Flags"
        )

        val SKIN_TONE_MODIFIERS = listOf(
            "" to "Default",
            "\uD83C\uDFFB" to "Light",
            "\uD83C\uDFFC" to "Medium-Light",
            "\uD83C\uDFFD" to "Medium",
            "\uD83C\uDFFE" to "Medium-Dark",
            "\uD83C\uDFFF" to "Dark"
        )

        val GIF_CATEGORIES = listOf(
            "Trending",
            "Reactions",
            "Love",
            "Laugh",
            "Agree",
            "Celebrate",
            "Sad",
            "Dance",
            "Greetings"
        )

        fun applySkinTone(emoji: String, toneModifier: String): String {
            if (toneModifier.isEmpty()) return emoji
            val zwjIndex = emoji.indexOf('\u200D')
            val stripped = emoji.replace("\uFE0F", "")
            return if (zwjIndex > 0) {
                val head = emoji.substring(0, zwjIndex).replace("\uFE0F", "")
                val tail = emoji.substring(zwjIndex)
                "$head$toneModifier$tail"
            } else {
                "$stripped$toneModifier"
            }
        }

        val BUILT_IN_STICKER_PACKS: List<StickerPack> = listOf(
            StickerPack(
                id = "pack_nova_essentials",
                title = "ChatNova Essentials",
                author = "ChatNova Studio",
                description = "Signature emerald expressives & daily chat reactions",
                animated = false,
                builtIn = true,
                stickers = listOf(
                    StickerItem("stk_ess_hi", "pack_nova_essentials", "HEYY!", "👋", accentHex = "#00E676"),
                    StickerItem("stk_ess_ok", "pack_nova_essentials", "ON IT!", "🫡", accentHex = "#18E0D4"),
                    StickerItem("stk_ess_love", "pack_nova_essentials", "SO MUCH LOVE", "💚", accentHex = "#00E676"),
                    StickerItem("stk_ess_lol", "pack_nova_essentials", "HAHAHA!", "🤣", accentHex = "#FFC847"),
                    StickerItem("stk_ess_omw", "pack_nova_essentials", "ON MY WAY", "🚀", accentHex = "#3B82F6"),
                    StickerItem("stk_ess_tea", "pack_nova_essentials", "SPILL IT", "☕", accentHex = "#A855F7"),
                    StickerItem("stk_ess_yes", "pack_nova_essentials", "100% YES", "🔥", accentHex = "#FF4D6D"),
                    StickerItem("stk_ess_gn", "pack_nova_essentials", "NIGHTY NIGHT", "🌙", accentHex = "#60A5FA")
                )
            ),
            StickerPack(
                id = "pack_neon_moods",
                title = "Neon Pulse Moods",
                author = "Nova Design Lab",
                description = "Bold dark-mode badges with crisp neon glow",
                animated = false,
                builtIn = true,
                stickers = listOf(
                    StickerItem("stk_mood_vibe", "pack_neon_moods", "GOOD VIBES", "✨", accentHex = "#00E676"),
                    StickerItem("stk_mood_shook", "pack_neon_moods", "WAIT WHAT?!", "🤯", accentHex = "#FF4D6D"),
                    StickerItem("stk_mood_cry", "pack_neon_moods", "CRYING RN", "😭", accentHex = "#34B7F1"),
                    StickerItem("stk_mood_cool", "pack_neon_moods", "TOO COOL", "😎", accentHex = "#FFC847"),
                    StickerItem("stk_mood_ty", "pack_neon_moods", "THANK YOU!", "🙏", accentHex = "#A855F7"),
                    StickerItem("stk_mood_boss", "pack_neon_moods", "LEGEND", "👑", accentHex = "#FFC847")
                )
            ),
            StickerPack(
                id = "pack_animated_vibes",
                title = "Animated Motion",
                author = "ChatNova Motion",
                description = "Live-bouncing animated stickers for expressive chats",
                animated = true,
                builtIn = true,
                stickers = listOf(
                    StickerItem("stk_anim_party", "pack_animated_vibes", "PARTY TIME!", "🥳", accentHex = "#00E676", animated = true),
                    StickerItem("stk_anim_heart", "pack_animated_vibes", "HEARTBEAT", "❤️‍🔥", accentHex = "#FF4D6D", animated = true),
                    StickerItem("stk_anim_dance", "pack_animated_vibes", "GROOVIN'", "🕺", accentHex = "#A855F7", animated = true),
                    StickerItem("stk_anim_bolt", "pack_animated_vibes", "SUPERCHARGED", "⚡", accentHex = "#FFC847", animated = true),
                    StickerItem("stk_anim_clap", "pack_animated_vibes", "BRAVO!!", "👏", accentHex = "#18E0D4", animated = true),
                    StickerItem("stk_anim_rocket", "pack_animated_vibes", "LAUNCHED!", "🛸", accentHex = "#3B82F6", animated = true)
                )
            ),
            StickerPack(
                id = "pack_work_sprint",
                title = "Dev & Work Sprint",
                author = "Productivity Guild",
                description = "Quick status & standup stickers for team groups",
                animated = false,
                builtIn = true,
                stickers = listOf(
                    StickerItem("stk_wrk_ship", "pack_work_sprint", "SHIPPED!", "📦", accentHex = "#00E676"),
                    StickerItem("stk_wrk_lgtm", "pack_work_sprint", "LGTM ✅", "👍", accentHex = "#3B82F6"),
                    StickerItem("stk_wrk_focus", "pack_work_sprint", "DEEP FOCUS", "🎧", accentHex = "#A855F7"),
                    StickerItem("stk_wrk_bug", "pack_work_sprint", "BUG SQUASHED", "🪲", accentHex = "#FF4D6D"),
                    StickerItem("stk_wrk_brb", "pack_work_sprint", "BRB 5 MIN", "⏳", accentHex = "#FFC847"),
                    StickerItem("stk_wrk_call", "pack_work_sprint", "HOP ON CALL?", "📞", accentHex = "#18E0D4")
                )
            ),
            StickerPack(
                id = "pack_celebrations",
                title = "Festive & Wishes",
                author = "ChatNova Community",
                description = "Birthdays, milestones, Eid & weekend cheers",
                animated = true,
                builtIn = true,
                stickers = listOf(
                    StickerItem("stk_cel_bday", "pack_celebrations", "HAPPY BDAY!", "🎂", accentHex = "#FF4D6D", animated = true),
                    StickerItem("stk_cel_trophy", "pack_celebrations", "WINNER!", "🏆", accentHex = "#FFC847", animated = true),
                    StickerItem("stk_cel_eid", "pack_celebrations", "MUBARAK ✨", "🌙", accentHex = "#00E676", animated = true),
                    StickerItem("stk_cel_cheers", "pack_celebrations", "CHEERS!", "🥂", accentHex = "#18E0D4", animated = true)
                )
            )
        )
    }
}
