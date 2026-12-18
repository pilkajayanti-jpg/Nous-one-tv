package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ThemeMode(val label: String) {
    SYSTEM("Ikuti Sistem"),
    LIGHT("Mode Terang"),
    DARK("Mode Gelap")
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val role: String = "reader",
    val articlesReadCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Bookmark(
    @DocumentId val id: String = "",
    val articleId: String = "",
    val title: String = "",
    val categoryName: String = "",
    val authorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Category(
    @DocumentId val id: String = "",
    val createdBy: String = "",
    val name: String = "",
    val slug: String = "",
    val colorHex: String = "#00B4D8",
    val active: Boolean = true,
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Article(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val title: String = "",
    val summary: String = "",
    val content: String = "",
    val categoryId: String = "",
    val categoryName: String = "",
    val articleType: String = "news", // "headline" | "news" | "advertorial"
    val status: String = "published", // "published" | "draft" | "archived"
    val sponsorName: String? = null,
    val sponsorCtaUrl: String? = null,
    val imageData: String? = null,
    val videoStreamUrl: String? = null,
    val readMinutes: Long = 3L,
    val viewsCount: Long = 0L,
    val likesCount: Long = 0L,
    val sharesCount: Long = 0L,
    val commentsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Comment(
    @DocumentId val id: String = "",
    val articleId: String = "",
    val articleAuthorId: String = "",
    val userId: String = "",
    val authorName: String = "",
    val content: String = "",
    val status: String = "pending", // "pending" | "approved" | "rejected"
    val flaggedCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdCampaign(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val sponsorName: String = "",
    val title: String = "",
    val description: String = "",
    val ctaLabel: String = "",
    val targetUrl: String = "",
    val imageData: String? = null,
    val placement: String = "feed", // "feed" | "banner" | "player"
    val adType: String = "banner", // "banner" | "advertorial"
    val active: Boolean = true,
    val impressions: Long = 0L,
    val clicks: Long = 0L,
    val budgetLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LiveChannel(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val programTitle: String = "",
    val programHost: String = "",
    val streamUrl: String = "",
    val tickerText: String = "",
    val scheduleSummary: String = "",
    val viewerCount: Long = 0L,
    val live: Boolean = true,
    val activeCameraId: String? = null,
    val activeCameraName: String? = null,
    val youtubeLiveUrl: String? = null,
    val tiktokLiveUrl: String? = null,
    val facebookLiveUrl: String? = null,
    val instagramLiveUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LiveCameraNode(
    @DocumentId val id: String = "",
    val channelId: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val cameraName: String = "",
    val cameraRole: String = "Kamera Lapangan",
    val deviceModel: String = "",
    val rtmpServerUrl: String = "",
    val streamKey: String = "",
    val playbackUrl: String? = null,
    val lensFacing: String = "back", // "back" | "front"
    val resolution: String = "720p", // "480p" | "720p" | "1080p"
    val bitrateKbps: Long = 2000L,
    val status: String = "standby", // "standby" | "on_air" | "offline"
    val audioMuted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class SimulcastPlatform(
    val key: String,
    val displayName: String,
    val defaultRtmpUrl: String,
    val watchUrlHint: String
) {
    YOUTUBE(
        key = "youtube",
        displayName = "YouTube Live",
        defaultRtmpUrl = "rtmps://a.rtmps.youtube.com/live2",
        watchUrlHint = "https://youtube.com/live/..."
    ),
    TIKTOK(
        key = "tiktok",
        displayName = "TikTok Live",
        defaultRtmpUrl = "rtmps://push-rtmp-l11-sg.tiktokcdn.com/game",
        watchUrlHint = "https://www.tiktok.com/@akun/live"
    ),
    FACEBOOK(
        key = "facebook",
        displayName = "Facebook Live",
        defaultRtmpUrl = "rtmps://live-api-s.facebook.com:443/rtmp/",
        watchUrlHint = "https://www.facebook.com/..."
    ),
    INSTAGRAM(
        key = "instagram",
        displayName = "Instagram Live",
        defaultRtmpUrl = "rtmps://live-upload.instagram.com:443/rtmp/",
        watchUrlHint = "https://www.instagram.com/.../live/"
    );

    companion object {
        fun fromKey(key: String?): SimulcastPlatform? =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) }
    }
}

@Keep
@IgnoreExtraProperties
data class SimulcastTarget(
    @DocumentId val id: String = "",
    val channelId: String = "",
    val ownerId: String = "",
    val platform: String = "youtube", // "youtube" | "tiktok" | "facebook" | "instagram" | "custom"
    val label: String = "",
    val rtmpServerUrl: String = "",
    val streamKey: String = "",
    val watchUrl: String? = null,
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EditorialBoxEntry(
    @DocumentId val id: String = "",
    val createdBy: String = "",
    val section: String = "pimpinan", // "pimpinan" | "kontak"
    val roleTitle: String = "",
    val memberName: String = "",
    val sortOrder: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NewsNotification(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val title: String = "",
    val body: String = "",
    val categoryName: String = "",
    val articleId: String? = null,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)
