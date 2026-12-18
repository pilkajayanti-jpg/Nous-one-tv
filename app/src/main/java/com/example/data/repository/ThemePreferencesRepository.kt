package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.Article
import com.example.data.model.EditorialBoxEntry
import com.example.data.model.SimulcastTarget
import com.example.data.model.ThemeMode
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "nous_one_prefs")

class ThemePreferencesRepository(private val context: Context) {
    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val pushAlertsEnabledKey = booleanPreferencesKey("push_alerts_enabled")
    private val lastNotifiedIdKey = stringPreferencesKey("last_notified_id")
    private val adminSessionActiveKey = booleanPreferencesKey("admin_session_active")
    private val adminUsernameKey = stringPreferencesKey("admin_username")
    private val customAdminHashKey = stringPreferencesKey("admin_custom_hash")
    private val localEditorialBoxJsonKey = stringPreferencesKey("local_editorial_box_json")
    private val localSimulcastTargetsJsonKey = stringPreferencesKey("local_simulcast_targets_json")
    private val localArticlesJsonKey = stringPreferencesKey("local_articles_json")
    private val localArticleViewDeltasJsonKey = stringPreferencesKey("local_article_view_deltas_json")
    private val localLiveViewDeltasJsonKey = stringPreferencesKey("local_live_view_deltas_json")

    val themeModeFlow: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[themeModeKey] ?: ThemeMode.SYSTEM.name
        ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
    }

    val pushAlertsEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[pushAlertsEnabledKey] ?: true
    }

    val lastNotifiedIdFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[lastNotifiedIdKey]
    }

    val adminSessionActiveFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[adminSessionActiveKey] ?: false
    }

    val adminUsernameFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[adminUsernameKey]
    }

    val customAdminHashFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[customAdminHashKey]
    }

    val localEditorialBoxFlow: Flow<List<EditorialBoxEntry>?> = context.dataStore.data.map { prefs ->
        val raw = prefs[localEditorialBoxJsonKey] ?: return@map null
        runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        EditorialBoxEntry(
                            id = obj.optString("id"),
                            createdBy = obj.optString("createdBy"),
                            section = obj.optString("section", "pimpinan"),
                            roleTitle = obj.optString("roleTitle"),
                            memberName = obj.optString("memberName"),
                            sortOrder = obj.optLong("sortOrder", i.toLong()),
                            active = obj.optBoolean("active", true)
                        )
                    )
                }
            }.sortedBy { it.sortOrder }
        }.getOrNull()
    }

    val localSimulcastTargetsFlow: Flow<List<SimulcastTarget>> = context.dataStore.data.map { prefs ->
        val raw = prefs[localSimulcastTargetsJsonKey] ?: return@map emptyList()
        runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val watch = obj.optString("watchUrl").takeIf { it.isNotBlank() }
                    add(
                        SimulcastTarget(
                            id = obj.optString("id"),
                            channelId = obj.optString("channelId"),
                            ownerId = obj.optString("ownerId"),
                            platform = obj.optString("platform", "youtube"),
                            label = obj.optString("label"),
                            rtmpServerUrl = obj.optString("rtmpServerUrl"),
                            streamKey = obj.optString("streamKey"),
                            watchUrl = watch,
                            enabled = obj.optBoolean("enabled", true)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    val localArticlesFlow: Flow<List<Article>> = context.dataStore.data.map { prefs ->
        parseArticlesJson(prefs[localArticlesJsonKey])
    }

    val localArticleViewDeltasFlow: Flow<Map<String, Long>> = context.dataStore.data.map { prefs ->
        parseLongMapJson(prefs[localArticleViewDeltasJsonKey])
    }

    val localLiveViewDeltasFlow: Flow<Map<String, Long>> = context.dataStore.data.map { prefs ->
        parseLongMapJson(prefs[localLiveViewDeltasJsonKey])
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[themeModeKey] = mode.name
        }
    }

    suspend fun setPushAlertsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[pushAlertsEnabledKey] = enabled
        }
    }

    suspend fun setLastNotifiedId(id: String) {
        context.dataStore.edit { prefs ->
            prefs[lastNotifiedIdKey] = id
        }
    }

    suspend fun setAdminSession(active: Boolean, username: String?) {
        context.dataStore.edit { prefs ->
            prefs[adminSessionActiveKey] = active
            if (active && !username.isNullOrBlank()) {
                prefs[adminUsernameKey] = username
            } else {
                prefs.remove(adminUsernameKey)
            }
        }
    }

    suspend fun setCustomAdminHash(hash: String) {
        context.dataStore.edit { prefs ->
            prefs[customAdminHashKey] = hash
        }
    }

    suspend fun saveLocalEditorialBox(entries: List<EditorialBoxEntry>) {
        val arr = JSONArray()
        entries.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("createdBy", item.createdBy)
                    put("section", item.section)
                    put("roleTitle", item.roleTitle)
                    put("memberName", item.memberName)
                    put("sortOrder", item.sortOrder)
                    put("active", item.active)
                }
            )
        }
        context.dataStore.edit { prefs ->
            prefs[localEditorialBoxJsonKey] = arr.toString()
        }
    }

    suspend fun clearLocalEditorialBox() {
        context.dataStore.edit { prefs ->
            prefs.remove(localEditorialBoxJsonKey)
        }
    }

    suspend fun saveLocalSimulcastTargets(targets: List<SimulcastTarget>) {
        val arr = JSONArray()
        targets.forEach { target ->
            arr.put(
                JSONObject().apply {
                    put("id", target.id)
                    put("channelId", target.channelId)
                    put("ownerId", target.ownerId)
                    put("platform", target.platform)
                    put("label", target.label)
                    put("rtmpServerUrl", target.rtmpServerUrl)
                    put("streamKey", target.streamKey)
                    put("watchUrl", target.watchUrl ?: "")
                    put("enabled", target.enabled)
                }
            )
        }
        context.dataStore.edit { prefs ->
            prefs[localSimulcastTargetsJsonKey] = arr.toString()
        }
    }

    suspend fun upsertLocalArticle(article: Article) {
        context.dataStore.edit { prefs ->
            val current = parseArticlesJson(prefs[localArticlesJsonKey]).toMutableList()
            val idx = current.indexOfFirst { it.id == article.id }
            if (idx >= 0) {
                current[idx] = article
            } else {
                current.add(0, article)
            }
            prefs[localArticlesJsonKey] = serializeArticlesJson(current)
        }
    }

    suspend fun updateLocalArticleStatus(articleId: String, status: String) {
        context.dataStore.edit { prefs ->
            val current = parseArticlesJson(prefs[localArticlesJsonKey])
            val updated = current.map { art ->
                if (art.id == articleId) art.copy(status = status, updatedAt = Timestamp(Date())) else art
            }
            prefs[localArticlesJsonKey] = serializeArticlesJson(updated)
        }
    }

    suspend fun deleteLocalArticle(articleId: String) {
        context.dataStore.edit { prefs ->
            val current = parseArticlesJson(prefs[localArticlesJsonKey])
            prefs[localArticlesJsonKey] = serializeArticlesJson(current.filterNot { it.id == articleId })
        }
    }

    suspend fun incrementLocalArticleView(articleId: String) {
        context.dataStore.edit { prefs ->
            val map = parseLongMapJson(prefs[localArticleViewDeltasJsonKey]).toMutableMap()
            map[articleId] = (map[articleId] ?: 0L) + 1L
            prefs[localArticleViewDeltasJsonKey] = serializeLongMapJson(map)
        }
    }

    suspend fun incrementLocalLiveView(channelId: String) {
        context.dataStore.edit { prefs ->
            val map = parseLongMapJson(prefs[localLiveViewDeltasJsonKey]).toMutableMap()
            map[channelId] = (map[channelId] ?: 0L) + 1L
            prefs[localLiveViewDeltasJsonKey] = serializeLongMapJson(map)
        }
    }

    private fun parseLongMapJson(raw: String?): Map<String, Long> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    put(key, obj.optLong(key, 0L))
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun serializeLongMapJson(map: Map<String, Long>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    private fun parseArticlesJson(raw: String?): List<Article> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val createdMs = obj.optLong("createdAtMs", System.currentTimeMillis())
                    val updatedMs = obj.optLong("updatedAtMs", createdMs)
                    add(
                        Article(
                            id = obj.optString("id"),
                            authorId = obj.optString("authorId"),
                            authorName = obj.optString("authorName"),
                            title = obj.optString("title"),
                            summary = obj.optString("summary"),
                            content = obj.optString("content"),
                            categoryId = obj.optString("categoryId"),
                            categoryName = obj.optString("categoryName"),
                            articleType = obj.optString("articleType", "news"),
                            status = obj.optString("status", "published"),
                            sponsorName = obj.optString("sponsorName").takeIf { it.isNotBlank() },
                            sponsorCtaUrl = obj.optString("sponsorCtaUrl").takeIf { it.isNotBlank() },
                            imageData = obj.optString("imageData").takeIf { it.isNotBlank() },
                            videoStreamUrl = obj.optString("videoStreamUrl").takeIf { it.isNotBlank() },
                            readMinutes = obj.optLong("readMinutes", 3L),
                            viewsCount = obj.optLong("viewsCount", 1L),
                            likesCount = obj.optLong("likesCount", 0L),
                            sharesCount = obj.optLong("sharesCount", 0L),
                            commentsCount = obj.optLong("commentsCount", 0L),
                            createdAt = Timestamp(Date(createdMs)),
                            updatedAt = Timestamp(Date(updatedMs))
                        )
                    )
                }
            }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }.getOrDefault(emptyList())
    }

    private fun serializeArticlesJson(list: List<Article>): String {
        val arr = JSONArray()
        list.forEach { art ->
            val createdMs = art.createdAt?.toDate()?.time ?: System.currentTimeMillis()
            val updatedMs = art.updatedAt?.toDate()?.time ?: createdMs
            arr.put(
                JSONObject().apply {
                    put("id", art.id)
                    put("authorId", art.authorId)
                    put("authorName", art.authorName)
                    put("title", art.title)
                    put("summary", art.summary)
                    put("content", art.content)
                    put("categoryId", art.categoryId)
                    put("categoryName", art.categoryName)
                    put("articleType", art.articleType)
                    put("status", art.status)
                    put("sponsorName", art.sponsorName ?: "")
                    put("sponsorCtaUrl", art.sponsorCtaUrl ?: "")
                    put("imageData", art.imageData ?: "")
                    put("videoStreamUrl", art.videoStreamUrl ?: "")
                    put("readMinutes", art.readMinutes)
                    put("viewsCount", art.viewsCount)
                    put("likesCount", art.likesCount)
                    put("sharesCount", art.sharesCount)
                    put("commentsCount", art.commentsCount)
                    put("createdAtMs", createdMs)
                    put("updatedAtMs", updatedMs)
                }
            )
        }
        return arr.toString()
    }
}
