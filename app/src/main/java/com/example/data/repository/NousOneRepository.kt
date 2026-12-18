package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AdCampaign
import com.example.data.model.Article
import com.example.data.model.Bookmark
import com.example.data.model.Category
import com.example.data.model.Comment
import com.example.data.model.EditorialBoxEntry
import com.example.data.model.LiveCameraNode
import com.example.data.model.LiveChannel
import com.example.data.model.NewsNotification
import com.example.data.model.SimulcastPlatform
import com.example.data.model.SimulcastTarget
import com.example.data.model.UserProfile
import com.example.util.VideoStreamHelper
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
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

class NousOneRepository(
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
            ?: throw IllegalStateException("Silakan masuk dengan Google terlebih dahulu.")
    }

    private fun isAdminUser(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals("pilkajayanti@gmail.com", ignoreCase = true) && user.isEmailVerified
    }

    private fun <T> Flow<T>.guardFirestoreErrors(uid: String?, operation: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && (uid == null || auth.currentUser?.uid == uid)) {
                handleFirestoreError(exceptionToLog, operation, path)
            }
            throw error
        }

    fun observePublishedArticles(): Flow<List<Article>> =
        db.collection("articles")
            .whereEqualTo("status", "published")
            .snapshots()
            .map { snapshot ->
                val list = snapshot.toObjects(Article::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .map { art ->
                        art.copy(videoStreamUrl = VideoStreamHelper.resolveOptionalPlayableUrl(art.videoStreamUrl))
                    }
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                if (list.isEmpty() && auth.currentUser == null) GuestEditorialFallback.articles else list
            }
            .guardFirestoreErrors(null, OperationType.LIST, "articles")

    fun observeMyArticles(userId: String?): Flow<List<Article>> = flow {
        if (userId.isNullOrBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("articles")
                .whereEqualTo("authorId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Article::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { art ->
                            art.copy(videoStreamUrl = VideoStreamHelper.resolveOptionalPlayableUrl(art.videoStreamUrl))
                        }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .guardFirestoreErrors(userId, OperationType.LIST, "articles")
        )
    }

    fun observeCategories(): Flow<List<Category>> =
        db.collection("categories")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snapshot ->
                val list = snapshot.toObjects(Category::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.sortOrder }
                if (list.isEmpty() && auth.currentUser == null) GuestEditorialFallback.categories else list
            }
            .guardFirestoreErrors(null, OperationType.LIST, "categories")

    fun observeMyCategories(userId: String?): Flow<List<Category>> = flow {
        if (userId.isNullOrBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("categories")
                .whereEqualTo("createdBy", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Category::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.sortOrder }
                }
                .guardFirestoreErrors(userId, OperationType.LIST, "categories")
        )
    }

    fun observeApprovedComments(articleId: String): Flow<List<Comment>> =
        db.collection("comments")
            .whereEqualTo("articleId", articleId)
            .whereEqualTo("status", "approved")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Comment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .guardFirestoreErrors(null, OperationType.LIST, "comments")

    fun observeMyCommentsOnArticle(articleId: String, userId: String?): Flow<List<Comment>> = flow {
        if (userId.isNullOrBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("comments")
                .whereEqualTo("articleId", articleId)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Comment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .guardFirestoreErrors(userId, OperationType.LIST, "comments")
        )
    }

    fun observeModerationComments(userId: String?): Flow<List<Comment>> = flow {
        if (userId.isNullOrBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("comments")
                .whereEqualTo("articleAuthorId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Comment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .guardFirestoreErrors(userId, OperationType.LIST, "comments")
        )
    }

    fun observeActiveAds(): Flow<List<AdCampaign>> =
        db.collection("ads")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snapshot ->
                val list = snapshot.toObjects(AdCampaign::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                if (list.isEmpty() && auth.currentUser == null) GuestEditorialFallback.ads else list
            }
            .guardFirestoreErrors(null, OperationType.LIST, "ads")

    fun observeMyAds(userId: String?): Flow<List<AdCampaign>> = flow {
        if (userId.isNullOrBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("ads")
                .whereEqualTo("ownerId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(AdCampaign::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .guardFirestoreErrors(userId, OperationType.LIST, "ads")
        )
    }

    fun observeLiveChannels(): Flow<List<LiveChannel>> =
        db.collection("live_channels")
            .whereEqualTo("live", true)
            .snapshots()
            .map { snapshot ->
                val list = snapshot.toObjects(LiveChannel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .map { ch -> ch.copy(streamUrl = VideoStreamHelper.resolvePlayableUrl(ch.streamUrl)) }
                    .sortedByDescending { it.viewerCount }
                if (list.isEmpty() && auth.currentUser == null) GuestEditorialFallback.channels else list
            }
            .guardFirestoreErrors(null, OperationType.LIST, "live_channels")

    fun observeLiveCameras(channelId: String?, userId: String?): Flow<List<LiveCameraNode>> = flow {
        if (channelId.isNullOrBlank() || userId.isNullOrBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("live_cameras")
                .whereEqualTo("channelId", channelId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(LiveCameraNode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<LiveCameraNode> {
                                when (it.status) {
                                    "on_air" -> 0
                                    "standby" -> 1
                                    else -> 2
                                }
                            }.thenBy { it.cameraName.lowercase() }
                        )
                }
                .guardFirestoreErrors(userId, OperationType.LIST, "live_cameras")
        )
    }

    fun observeSimulcastTargets(channelId: String?, userId: String?): Flow<List<SimulcastTarget>> = flow {
        if (channelId.isNullOrBlank() || userId.isNullOrBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("simulcast_targets")
                .whereEqualTo("ownerId", userId)
                .whereEqualTo("channelId", channelId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SimulcastTarget::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<SimulcastTarget> {
                            when (it.platform) {
                                "youtube" -> 0
                                "tiktok" -> 1
                                "facebook" -> 2
                                "instagram" -> 3
                                else -> 4
                            }
                        }.thenBy { it.label.lowercase() })
                }
                .guardFirestoreErrors(userId, OperationType.LIST, "simulcast_targets")
        )
    }

    fun observeEditorialBoxEntries(): Flow<List<EditorialBoxEntry>> =
        db.collection("editorial_box")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snapshot ->
                val list = snapshot.toObjects(EditorialBoxEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareBy<EditorialBoxEntry> { it.section }.thenBy { it.sortOrder })
                if (list.isEmpty() && auth.currentUser == null) EditorialBoxDefaults.entries else list
            }
            .guardFirestoreErrors(null, OperationType.LIST, "editorial_box")

    fun observeMyEditorialBoxEntries(userId: String?): Flow<List<EditorialBoxEntry>> = flow {
        if (userId.isNullOrBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("editorial_box")
                .whereEqualTo("createdBy", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(EditorialBoxEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<EditorialBoxEntry> { it.section }.thenBy { it.sortOrder })
                }
                .guardFirestoreErrors(userId, OperationType.LIST, "editorial_box")
        )
    }

    fun observeNotifications(): Flow<List<NewsNotification>> =
        db.collection("notifications")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snapshot ->
                val list = snapshot.toObjects(NewsNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                if (list.isEmpty() && auth.currentUser == null) GuestEditorialFallback.notifications else list
            }
            .guardFirestoreErrors(null, OperationType.LIST, "notifications")

    fun observeUserProfile(userId: String?): Flow<UserProfile?> = flow {
        if (userId.isNullOrBlank() || auth.currentUser?.uid != userId) {
            emit(null)
            return@flow
        }
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .guardFirestoreErrors(userId, OperationType.GET, "users/$userId")
        )
    }

    fun observeBookmarks(userId: String?): Flow<List<Bookmark>> = flow {
        if (userId.isNullOrBlank() || auth.currentUser?.uid != userId) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("users").document(userId).collection("bookmarks")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Bookmark::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .guardFirestoreErrors(userId, OperationType.LIST, "users/$userId/bookmarks")
        )
    }

    suspend fun ensureUserProfileAndBootstrap(displayName: String, email: String, photoUrl: String?): Result<Unit> {
        var docPath = "users"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            val existingUser = userRef.get().await()
            if (!existingUser.exists()) {
                val safeName = displayName.trim().ifBlank { "Pemirsa Nous One" }.take(80)
                val profileMap = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to email.take(120),
                    "role" to "reader",
                    "articlesReadCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!photoUrl.isNullOrBlank()) {
                    profileMap["photoUrl"] = photoUrl.take(500)
                }
                userRef.set(profileMap).await()
            }

            val existingCategories = db.collection("categories").whereEqualTo("active", true).limit(1).get().await()
            if (existingCategories.isEmpty) {
                seedInitialCategories(uid)
            }

            val existingChannels = db.collection("live_channels").whereEqualTo("live", true).limit(1).get().await()
            if (existingChannels.isEmpty) {
                seedInitialLiveChannels(uid)
            }

            val existingArticles = db.collection("articles").whereEqualTo("status", "published").limit(1).get().await()
            if (existingArticles.isEmpty) {
                seedInitialArticlesAndComments(uid, displayName.ifBlank { "Redaksi Nous One TV" })
            }

            val existingAds = db.collection("ads").whereEqualTo("active", true).limit(1).get().await()
            if (existingAds.isEmpty) {
                seedInitialAds(uid)
            }

            val existingNotifs = db.collection("notifications").whereEqualTo("active", true).limit(1).get().await()
            if (existingNotifs.isEmpty) {
                seedInitialNotifications(uid)
            }

            val existingEditorialBox = db.collection("editorial_box").whereEqualTo("active", true).limit(1).get().await()
            if (existingEditorialBox.isEmpty) {
                seedInitialEditorialBox(uid)
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun seedInitialCategories(uid: String) {
        val defaults = listOf(
            Triple("cat_nasional", "Nasional", "#00B4D8"),
            Triple("cat_politik", "Politik", "#E50914"),
            Triple("cat_ekonomi", "Ekonomi & Bisnis", "#10B981"),
            Triple("cat_teknologi", "Teknologi", "#38BDF8"),
            Triple("cat_hukum", "Hukum & Kriminal", "#F59E0B"),
            Triple("cat_olahraga", "Olahraga", "#6366F1"),
            Triple("cat_internasional", "Internasional", "#0EA5E9")
        )
        defaults.forEachIndexed { index, (id, name, color) ->
            val slug = name.lowercase().replace(" & ", "-").replace(" ", "-")
            val data = mapOf(
                "createdBy" to uid,
                "name" to name,
                "slug" to slug,
                "colorHex" to color,
                "active" to true,
                "sortOrder" to (index + 1).toLong(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("categories").document(id).set(data).await()
        }
    }

    private suspend fun seedInitialLiveChannels(uid: String) {
        GuestEditorialFallback.channels.forEach { ch ->
            val payload = mapOf(
                "ownerId" to uid,
                "name" to ch.name,
                "programTitle" to ch.programTitle,
                "programHost" to ch.programHost,
                "streamUrl" to ch.streamUrl,
                "tickerText" to ch.tickerText,
                "scheduleSummary" to ch.scheduleSummary,
                "viewerCount" to ch.viewerCount,
                "live" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("live_channels").document(ch.id).set(payload).await()
        }
    }

    private suspend fun seedInitialArticlesAndComments(uid: String, authorName: String) {
        GuestEditorialFallback.articles.forEach { art ->
            val payload = mapOf(
                "authorId" to uid,
                "authorName" to if (art.id == "art_news_02") authorName else art.authorName,
                "title" to art.title,
                "summary" to art.summary,
                "content" to art.content,
                "categoryId" to art.categoryId,
                "categoryName" to art.categoryName,
                "articleType" to art.articleType,
                "status" to "published",
                "sponsorName" to art.sponsorName,
                "sponsorCtaUrl" to art.sponsorCtaUrl,
                "videoStreamUrl" to art.videoStreamUrl,
                "readMinutes" to art.readMinutes,
                "viewsCount" to art.viewsCount,
                "likesCount" to art.likesCount,
                "sharesCount" to art.sharesCount,
                "commentsCount" to art.commentsCount,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            db.collection("articles").document(art.id).set(payload).await()
        }

        val approvedComment = mapOf(
            "articleId" to "art_headline_01",
            "articleAuthorId" to uid,
            "userId" to uid,
            "authorName" to "Pembaca Setia Nous One",
            "content" to "Sangat mengapresiasi ketegasan redaksi dalam verifikasi fakta sebelum tayang. Terus jaga independensi!",
            "status" to "pending",
            "flaggedCount" to 0L,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("comments").document("cmt_seed_01").set(approvedComment).await()
        db.collection("comments").document("cmt_seed_01").update(
            mapOf("status" to "approved", "updatedAt" to FieldValue.serverTimestamp())
        ).await()

        val pendingComment = mapOf(
            "articleId" to "art_headline_01",
            "articleAuthorId" to uid,
            "userId" to uid,
            "authorName" to "Andi Pratama",
            "content" to "Mohon liputan lanjutan tentang kesiapan TV digital di wilayah Indonesia Timur, terima kasih redaksi!",
            "status" to "pending",
            "flaggedCount" to 0L,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("comments").document("cmt_seed_02").set(pendingComment).await()
    }

    private suspend fun seedInitialAds(uid: String) {
        GuestEditorialFallback.ads.forEach { ad ->
            val payload = mapOf(
                "ownerId" to uid,
                "sponsorName" to ad.sponsorName,
                "title" to ad.title,
                "description" to ad.description,
                "ctaLabel" to ad.ctaLabel,
                "targetUrl" to ad.targetUrl,
                "placement" to ad.placement,
                "adType" to ad.adType,
                "active" to true,
                "impressions" to ad.impressions,
                "clicks" to ad.clicks,
                "budgetLabel" to ad.budgetLabel,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("ads").document(ad.id).set(payload).await()
        }
    }

    private suspend fun seedInitialNotifications(uid: String) {
        GuestEditorialFallback.notifications.forEach { notif ->
            val payload = mapOf(
                "senderId" to uid,
                "title" to notif.title,
                "body" to notif.body,
                "categoryName" to notif.categoryName,
                "articleId" to notif.articleId,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            db.collection("notifications").document(notif.id).set(payload).await()
        }
    }

    private suspend fun seedInitialEditorialBox(uid: String) {
        EditorialBoxDefaults.entries.forEach { entry ->
            val payload = mapOf(
                "createdBy" to uid,
                "section" to entry.section,
                "roleTitle" to entry.roleTitle,
                "memberName" to entry.memberName,
                "sortOrder" to entry.sortOrder,
                "active" to entry.active,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("editorial_box").document(entry.id).set(payload).await()
        }
    }

    suspend fun publishArticle(
        authorName: String,
        title: String,
        summary: String,
        content: String,
        categoryId: String,
        categoryName: String,
        articleType: String,
        status: String = "published",
        sponsorName: String?,
        sponsorCtaUrl: String?,
        imageData: String?,
        videoStreamUrl: String?,
        sendPushAlert: Boolean
    ): Result<String> {
        var docPath = "articles"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanSummary = summary.trim()
            val cleanContent = content.trim()
            require(cleanTitle.length in 5..220) { "Judul harus 5-220 karakter." }
            require(cleanSummary.length in 5..500) { "Ringkasan harus 5-500 karakter." }
            require(cleanContent.length in 10..20000) { "Isi berita minimal 10 karakter." }
            require(categoryId.isNotBlank()) { "Kategori wajib dipilih." }
            require(status in listOf("published", "draft", "archived")) { "Status artikel tidak valid." }

            val docRef = db.collection("articles").document()
            docPath = docRef.path
            val wordCount = cleanContent.split(Regex("\\s+")).size
            val readMin = (wordCount / 180L).coerceIn(1L, 45L)

            val payload = mapOf(
                "authorId" to uid,
                "authorName" to authorName.trim().ifBlank { "Kontributor Nous One" }.take(80),
                "title" to cleanTitle,
                "summary" to cleanSummary,
                "content" to cleanContent,
                "categoryId" to categoryId,
                "categoryName" to categoryName.take(50),
                "articleType" to articleType,
                "status" to status,
                "sponsorName" to sponsorName?.trim()?.takeIf { it.isNotBlank() }?.take(100),
                "sponsorCtaUrl" to sponsorCtaUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500),
                "imageData" to imageData?.takeIf { it.isNotBlank() }?.take(450_000),
                "videoStreamUrl" to videoStreamUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500),
                "readMinutes" to readMin,
                "viewsCount" to 1L,
                "likesCount" to 0L,
                "sharesCount" to 0L,
                "commentsCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()

            if (sendPushAlert && status == "published") {
                val notifRef = db.collection("notifications").document()
                val notifPayload = mapOf(
                    "senderId" to uid,
                    "title" to cleanTitle.take(150),
                    "body" to cleanSummary.take(400),
                    "categoryName" to categoryName.take(50),
                    "articleId" to docRef.id,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                notifRef.set(notifPayload).await()
            }

            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateArticle(
        articleId: String,
        authorName: String,
        title: String,
        summary: String,
        content: String,
        categoryId: String,
        categoryName: String,
        articleType: String,
        status: String,
        sponsorName: String?,
        sponsorCtaUrl: String?,
        imageData: String?,
        videoStreamUrl: String?,
        sendPushAlert: Boolean
    ): Result<Unit> {
        val docPath = "articles/$articleId"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanSummary = summary.trim()
            val cleanContent = content.trim()
            require(cleanTitle.length in 5..220) { "Judul harus 5-220 karakter." }
            require(cleanSummary.length in 5..500) { "Ringkasan harus 5-500 karakter." }
            require(cleanContent.length in 10..20000) { "Isi berita minimal 10 karakter." }
            require(categoryId.isNotBlank()) { "Kategori wajib dipilih." }
            require(status in listOf("published", "draft", "archived")) { "Status artikel tidak valid." }

            val wordCount = cleanContent.split(Regex("\\s+")).size
            val readMin = (wordCount / 180L).coerceIn(1L, 45L)

            val updates = mapOf<String, Any>(
                "authorName" to authorName.trim().ifBlank { "Kontributor Nous One" }.take(80),
                "title" to cleanTitle,
                "summary" to cleanSummary,
                "content" to cleanContent,
                "categoryId" to categoryId,
                "categoryName" to categoryName.take(50),
                "articleType" to articleType,
                "status" to status,
                "sponsorName" to (sponsorName?.trim()?.takeIf { it.isNotBlank() }?.take(100) ?: FieldValue.delete()),
                "sponsorCtaUrl" to (sponsorCtaUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500) ?: FieldValue.delete()),
                "imageData" to (imageData?.takeIf { it.isNotBlank() }?.take(450_000) ?: FieldValue.delete()),
                "videoStreamUrl" to (videoStreamUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500) ?: FieldValue.delete()),
                "readMinutes" to readMin,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("articles").document(articleId).update(updates).await()

            if (sendPushAlert && status == "published") {
                val notifRef = db.collection("notifications").document()
                val notifPayload = mapOf(
                    "senderId" to uid,
                    "title" to cleanTitle.take(150),
                    "body" to cleanSummary.take(400),
                    "categoryName" to categoryName.take(50),
                    "articleId" to articleId,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                notifRef.set(notifPayload).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateArticleStatus(articleId: String, status: String): Result<Unit> {
        val docPath = "articles/$articleId"
        return try {
            requireUserId()
            require(status in listOf("published", "draft", "archived")) { "Status tidak valid." }
            db.collection("articles").document(articleId).update(
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteArticle(articleId: String): Result<Unit> {
        val docPath = "articles/$articleId"
        return try {
            requireUserId()
            db.collection("articles").document(articleId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createCategory(name: String, colorHex: String, sortOrder: Long): Result<Unit> {
        var docPath = "categories"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            require(cleanName.length in 2..50) { "Nama kategori harus 2-50 karakter." }
            val slug = cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "kategori" }.take(50)
            val docRef = db.collection("categories").document()
            docPath = docRef.path
            val payload = mapOf(
                "createdBy" to uid,
                "name" to cleanName,
                "slug" to slug,
                "colorHex" to colorHex.take(10),
                "active" to true,
                "sortOrder" to sortOrder.coerceIn(0L, 1000L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleCategoryActive(categoryId: String, active: Boolean): Result<Unit> {
        val docPath = "categories/$categoryId"
        return try {
            requireUserId()
            require(categoryId.isNotBlank()) { "ID kategori tidak valid." }
            db.collection("categories").document(categoryId).update(
                mapOf(
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCategory(categoryId: String): Result<Unit> {
        val docPath = "categories/$categoryId"
        return try {
            requireUserId()
            require(categoryId.isNotBlank()) { "ID kategori tidak valid." }
            db.collection("categories").document(categoryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitComment(
        article: Article,
        authorName: String,
        content: String
    ): Result<Unit> {
        var docPath = "comments"
        return try {
            val uid = requireUserId()
            val cleanContent = content.trim()
            require(cleanContent.isNotEmpty() && cleanContent.length <= 1000) {
                "Komentar harus antara 1 hingga 1000 karakter."
            }
            val docRef = db.collection("comments").document()
            docPath = docRef.path
            val payload = mapOf(
                "articleId" to article.id,
                "articleAuthorId" to article.authorId,
                "userId" to uid,
                "authorName" to authorName.trim().ifBlank { "Pembaca Nous One" }.take(80),
                "content" to cleanContent,
                "status" to "pending",
                "flaggedCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun moderateComment(comment: Comment, newStatus: String): Result<Unit> {
        val docPath = "comments/${comment.id}"
        return try {
            requireUserId()
            require(newStatus in listOf("approved", "rejected", "pending"))
            db.collection("comments").document(comment.id).update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (newStatus == "approved" && comment.status != "approved") {
                runCatching {
                    db.collection("articles").document(comment.articleId).update(
                        mapOf(
                            "commentsCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun flagComment(commentId: String): Result<Unit> {
        val docPath = "comments/$commentId"
        return try {
            requireUserId()
            db.collection("comments").document(commentId).update(
                mapOf(
                    "flaggedCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteComment(commentId: String): Result<Unit> {
        val docPath = "comments/$commentId"
        return try {
            requireUserId()
            db.collection("comments").document(commentId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun incrementArticleMetric(articleId: String, field: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val docPath = "articles/$articleId"
        return try {
            require(field in listOf("viewsCount", "likesCount", "sharesCount"))
            db.collection("articles").document(articleId).update(
                mapOf(
                    field to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (field == "viewsCount") {
                runCatching {
                    db.collection("users").document(uid).update(
                        mapOf(
                            "articlesReadCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleBookmark(article: Article, currentlyBookmarked: Boolean): Result<Unit> {
        var docPath = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("bookmarks").document(article.id)
            docPath = ref.path
            if (currentlyBookmarked) {
                ref.delete().await()
            } else {
                val payload = mapOf(
                    "articleId" to article.id,
                    "title" to article.title.take(220),
                    "categoryName" to article.categoryName.take(50),
                    "authorName" to article.authorName.take(80),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createAdCampaign(
        sponsorName: String,
        title: String,
        description: String,
        ctaLabel: String,
        targetUrl: String,
        placement: String,
        adType: String,
        budgetLabel: String,
        imageData: String?
    ): Result<Unit> {
        var docPath = "ads"
        return try {
            val uid = requireUserId()
            require(sponsorName.trim().length in 2..100) { "Nama sponsor minimal 2 karakter." }
            require(title.trim().length in 3..150) { "Judul iklan minimal 3 karakter." }
            require(description.trim().length in 5..400) { "Deskripsi iklan minimal 5 karakter." }
            require(ctaLabel.trim().length in 2..40) { "Teks tombol CTA minimal 2 karakter." }
            require(targetUrl.trim().length in 5..500) { "URL tujuan minimal 5 karakter." }

            val docRef = db.collection("ads").document()
            docPath = docRef.path
            val payload = mapOf(
                "ownerId" to uid,
                "sponsorName" to sponsorName.trim(),
                "title" to title.trim(),
                "description" to description.trim(),
                "ctaLabel" to ctaLabel.trim(),
                "targetUrl" to targetUrl.trim(),
                "imageData" to imageData?.takeIf { it.isNotBlank() }?.take(450_000),
                "placement" to placement,
                "adType" to adType,
                "active" to true,
                "impressions" to 1L,
                "clicks" to 0L,
                "budgetLabel" to budgetLabel.trim().ifBlank { "Paket Reguler" }.take(60),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleAdActive(adId: String, active: Boolean): Result<Unit> {
        val docPath = "ads/$adId"
        return try {
            requireUserId()
            db.collection("ads").document(adId).update(
                mapOf("active" to active, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun incrementAdMetric(adId: String, field: String): Result<Unit> {
        if (auth.currentUser == null) return Result.success(Unit)
        val docPath = "ads/$adId"
        return try {
            requireUserId()
            require(field in listOf("impressions", "clicks"))
            db.collection("ads").document(adId).update(
                mapOf(
                    field to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendBreakingNotification(
        title: String,
        body: String,
        categoryName: String,
        articleId: String? = null
    ): Result<Unit> {
        var docPath = "notifications"
        return try {
            val uid = requireUserId()
            require(title.trim().length in 2..150) { "Judul notifikasi minimal 2 karakter." }
            require(body.trim().length in 5..400) { "Isi notifikasi minimal 5 karakter." }
            val docRef = db.collection("notifications").document()
            docPath = docRef.path
            val payload = mapOf(
                "senderId" to uid,
                "title" to title.trim(),
                "body" to body.trim(),
                "categoryName" to categoryName.take(50),
                "articleId" to articleId?.takeIf { it.isNotBlank() },
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateLiveChannelInfo(
        channelId: String,
        programTitle: String,
        tickerText: String,
        streamUrl: String
    ): Result<Unit> {
        val docPath = "live_channels/$channelId"
        return try {
            requireUserId()
            require(programTitle.trim().length in 2..140)
            require(tickerText.trim().length in 5..600)
            require(streamUrl.trim().length in 5..500)
            db.collection("live_channels").document(channelId).update(
                mapOf(
                    "programTitle" to programTitle.trim(),
                    "tickerText" to tickerText.trim(),
                    "streamUrl" to streamUrl.trim(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createLiveChannel(
        name: String,
        programTitle: String,
        programHost: String,
        streamUrl: String,
        tickerText: String
    ): Result<String> {
        var docPath = "live_channels"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            val cleanProgram = programTitle.trim()
            val cleanHost = programHost.trim().ifBlank { "Tim Redaksi Nous One" }
            val cleanStream = streamUrl.trim().ifBlank { VideoStreamHelper.STREAM_STUDIO_UTAMA_HLS }
            val cleanTicker = tickerText.trim().ifBlank {
                "LIVE MULTI-KAMERA: Siaran langsung terhubung dengan beberapa kamera ponsel di lapangan."
            }
            require(cleanName.length in 2..80) { "Nama kanal studio harus 2-80 karakter." }
            require(cleanProgram.length in 2..140) { "Judul program harus 2-140 karakter." }
            require(cleanHost.length in 2..80) { "Nama host/sutradara harus 2-80 karakter." }
            require(cleanStream.length in 5..500) { "URL stream utama minimal 5 karakter." }
            require(cleanTicker.length in 5..600) { "Teks ticker minimal 5 karakter." }

            val docRef = db.collection("live_channels").document()
            docPath = docRef.path
            val payload = mapOf(
                "ownerId" to uid,
                "name" to cleanName,
                "programTitle" to cleanProgram,
                "programHost" to cleanHost,
                "streamUrl" to cleanStream,
                "tickerText" to cleanTicker,
                "scheduleSummary" to "LIVE NOW - Studio Multi-Kamera RTMP | Real-Time Director Switcher",
                "viewerCount" to 1L,
                "live" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun registerOrUpdateCameraNode(
        existingCameraId: String?,
        channelId: String,
        ownerName: String,
        cameraName: String,
        cameraRole: String,
        deviceModel: String,
        rtmpServerUrl: String,
        streamKey: String,
        playbackUrl: String?,
        lensFacing: String,
        resolution: String,
        bitrateKbps: Long,
        status: String,
        audioMuted: Boolean
    ): Result<String> {
        var docPath = "live_cameras"
        return try {
            val uid = requireUserId()
            val cleanChannelId = channelId.trim()
            val cleanCameraName = cameraName.trim()
            val cleanRole = cameraRole.trim().ifBlank { "Kamera Lapangan" }
            val cleanModel = deviceModel.trim().ifBlank { "Android Phone" }.take(80)
            val cleanRtmpUrl = rtmpServerUrl.trim()
            val cleanStreamKey = streamKey.trim()
            val cleanPlaybackUrl = playbackUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500)

            require(cleanChannelId.isNotBlank()) { "Pilih kanal siaran tujuan terlebih dahulu." }
            require(cleanCameraName.length in 2..80) { "Nama kamera harus 2-80 karakter." }
            require(cleanRole.length in 2..60) { "Peran kamera harus 2-60 karakter." }
            require(cleanRtmpUrl.length in 5..500) { "URL server RTMP harus diisi (minimal 5 karakter)." }
            require(cleanStreamKey.length in 2..140) { "Stream key RTMP minimal 2 karakter." }
            require(lensFacing in listOf("back", "front")) { "Arah lensa tidak valid." }
            require(resolution in listOf("480p", "720p", "1080p")) { "Resolusi tidak valid." }
            require(status in listOf("standby", "on_air", "offline")) { "Status kamera tidak valid." }
            val clampedBitrate = bitrateKbps.coerceIn(300L, 15000L)

            if (!existingCameraId.isNullOrBlank()) {
                val ref = db.collection("live_cameras").document(existingCameraId)
                docPath = ref.path
                val updates = mutableMapOf<String, Any>(
                    "ownerName" to ownerName.trim().ifBlank { "Kameramen Nous One" }.take(80),
                    "cameraName" to cleanCameraName,
                    "cameraRole" to cleanRole,
                    "deviceModel" to cleanModel,
                    "rtmpServerUrl" to cleanRtmpUrl,
                    "streamKey" to cleanStreamKey,
                    "playbackUrl" to (cleanPlaybackUrl ?: FieldValue.delete()),
                    "lensFacing" to lensFacing,
                    "resolution" to resolution,
                    "bitrateKbps" to clampedBitrate,
                    "status" to status,
                    "audioMuted" to audioMuted,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updates).await()
                Result.success(existingCameraId)
            } else {
                val docRef = db.collection("live_cameras").document()
                docPath = docRef.path
                val payload = mapOf(
                    "channelId" to cleanChannelId,
                    "ownerId" to uid,
                    "ownerName" to ownerName.trim().ifBlank { "Kameramen Nous One" }.take(80),
                    "cameraName" to cleanCameraName,
                    "cameraRole" to cleanRole,
                    "deviceModel" to cleanModel,
                    "rtmpServerUrl" to cleanRtmpUrl,
                    "streamKey" to cleanStreamKey,
                    "playbackUrl" to cleanPlaybackUrl,
                    "lensFacing" to lensFacing,
                    "resolution" to resolution,
                    "bitrateKbps" to clampedBitrate,
                    "status" to status,
                    "audioMuted" to audioMuted,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
                Result.success(docRef.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCameraNodeStatus(cameraId: String, status: String): Result<Unit> {
        val docPath = "live_cameras/$cameraId"
        return try {
            requireUserId()
            require(status in listOf("standby", "on_air", "offline"))
            db.collection("live_cameras").document(cameraId).update(
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun switchActiveBroadcastCamera(
        channel: LiveChannel,
        targetCamera: LiveCameraNode,
        allCamerasInChannel: List<LiveCameraNode>
    ): Result<Unit> {
        var docPath = "live_cameras/${targetCamera.id}"
        return try {
            val uid = requireUserId()
            val isChannelDirector = channel.ownerId == uid || isAdminUser()

            // Demote currently on_air cameras that this user is allowed to update
            allCamerasInChannel
                .filter { it.id != targetCamera.id && it.status == "on_air" }
                .filter { isChannelDirector || it.ownerId == uid }
                .forEach { other ->
                    docPath = "live_cameras/${other.id}"
                    db.collection("live_cameras").document(other.id).update(
                        mapOf(
                            "status" to "standby",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }

            if (isChannelDirector || targetCamera.ownerId == uid) {
                docPath = "live_cameras/${targetCamera.id}"
                db.collection("live_cameras").document(targetCamera.id).update(
                    mapOf(
                        "status" to "on_air",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                throw IllegalStateException("Hanya sutradara/pemilik kanal yang dapat menayangkan kamera perangkat lain.")
            }

            if (isChannelDirector) {
                docPath = "live_channels/${channel.id}"
                val channelUpdates = mutableMapOf<String, Any>(
                    "activeCameraId" to targetCamera.id,
                    "activeCameraName" to targetCamera.cameraName.take(80),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val targetPlayback = targetCamera.playbackUrl?.trim().orEmpty()
                if (targetPlayback.startsWith("http://", ignoreCase = true) ||
                    targetPlayback.startsWith("https://", ignoreCase = true)
                ) {
                    channelUpdates["streamUrl"] = targetPlayback.take(500)
                }
                db.collection("live_channels").document(channel.id).update(channelUpdates).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCameraNode(cameraId: String): Result<Unit> {
        val docPath = "live_cameras/$cameraId"
        return try {
            requireUserId()
            db.collection("live_cameras").document(cameraId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertEditorialBoxEntry(
        entryId: String?,
        section: String,
        roleTitle: String,
        memberName: String,
        sortOrder: Long,
        active: Boolean
    ): Result<String> {
        var docPath = "editorial_box"
        return try {
            val uid = requireUserId()
            val cleanSection = if (section == "kontak") "kontak" else "pimpinan"
            val cleanRole = roleTitle.trim()
            val cleanMember = memberName.trim()
            val safeOrder = sortOrder.coerceIn(0L, 1000L)
            require(cleanRole.length in 2..100) { "Jabatan / label harus 2-100 karakter." }
            require(cleanMember.length in 1..160) { "Nama / detail wajib diisi (maksimal 160 karakter)." }

            if (!entryId.isNullOrBlank()) {
                val ref = db.collection("editorial_box").document(entryId)
                docPath = ref.path
                val existingSnap = ref.get().await()
                if (existingSnap.exists()) {
                    ref.update(
                        mapOf(
                            "section" to cleanSection,
                            "roleTitle" to cleanRole,
                            "memberName" to cleanMember,
                            "sortOrder" to safeOrder,
                            "active" to active,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    val payload = mapOf(
                        "createdBy" to uid,
                        "section" to cleanSection,
                        "roleTitle" to cleanRole,
                        "memberName" to cleanMember,
                        "sortOrder" to safeOrder,
                        "active" to active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    ref.set(payload).await()
                }
                Result.success(entryId)
            } else {
                val docRef = db.collection("editorial_box").document()
                docPath = docRef.path
                val payload = mapOf(
                    "createdBy" to uid,
                    "section" to cleanSection,
                    "roleTitle" to cleanRole,
                    "memberName" to cleanMember,
                    "sortOrder" to safeOrder,
                    "active" to active,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(docRef.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateEditorialBoxSortOrders(orderedEntries: List<Pair<String, Long>>): Result<Unit> {
        val firstId = orderedEntries.firstOrNull()?.first ?: return Result.success(Unit)
        val docPath = "editorial_box/$firstId"
        return try {
            requireUserId()
            val batch = db.batch()
            orderedEntries.forEach { (id, order) ->
                val ref = db.collection("editorial_box").document(id)
                batch.update(
                    ref,
                    mapOf(
                        "sortOrder" to order.coerceIn(0L, 1000L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteEditorialBoxEntry(entryId: String): Result<Unit> {
        val docPath = "editorial_box/$entryId"
        return try {
            requireUserId()
            db.collection("editorial_box").document(entryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun resetEditorialBoxDefaults(): Result<Unit> {
        val docPath = "editorial_box"
        return try {
            val uid = requireUserId()
            val existingMine = db.collection("editorial_box").whereEqualTo("createdBy", uid).get().await()
            existingMine.documents.forEach { doc ->
                doc.reference.delete().await()
            }
            seedInitialEditorialBox(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertSimulcastTarget(
        targetId: String?,
        channelId: String,
        platform: String,
        label: String,
        rtmpServerUrl: String,
        streamKey: String,
        watchUrl: String?,
        enabled: Boolean
    ): Result<String> {
        var docPath = "simulcast_targets"
        return try {
            val uid = requireUserId()
            val cleanChannelId = channelId.trim()
            val cleanPlatform = if (platform in listOf("youtube", "tiktok", "facebook", "instagram", "custom")) {
                platform
            } else {
                "custom"
            }
            val cleanLabel = label.trim().ifBlank {
                SimulcastPlatform.fromKey(cleanPlatform)?.displayName ?: "Platform RTMP"
            }.take(80)
            val cleanRtmpUrl = rtmpServerUrl.trim()
            val cleanKey = streamKey.trim()
            val cleanWatch = watchUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500)

            require(cleanChannelId.isNotBlank()) { "Kanal siaran tujuan wajib dipilih." }
            require(cleanLabel.length in 2..80) { "Label platform harus 2-80 karakter." }
            require(cleanRtmpUrl.length in 5..500) { "URL server RTMP/RTMPS harus diisi." }
            require(cleanKey.length in 1..240) { "Stream key platform wajib diisi." }

            if (!targetId.isNullOrBlank()) {
                val ref = db.collection("simulcast_targets").document(targetId)
                docPath = ref.path
                val updates = mutableMapOf<String, Any>(
                    "platform" to cleanPlatform,
                    "label" to cleanLabel,
                    "rtmpServerUrl" to cleanRtmpUrl,
                    "streamKey" to cleanKey,
                    "watchUrl" to (cleanWatch ?: FieldValue.delete()),
                    "enabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.update(updates).await()
                Result.success(targetId)
            } else {
                val docRef = db.collection("simulcast_targets").document()
                docPath = docRef.path
                val payload = mapOf(
                    "channelId" to cleanChannelId,
                    "ownerId" to uid,
                    "platform" to cleanPlatform,
                    "label" to cleanLabel,
                    "rtmpServerUrl" to cleanRtmpUrl,
                    "streamKey" to cleanKey,
                    "watchUrl" to cleanWatch,
                    "enabled" to enabled,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
                Result.success(docRef.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleSimulcastTargetEnabled(targetId: String, enabled: Boolean): Result<Unit> {
        val docPath = "simulcast_targets/$targetId"
        return try {
            requireUserId()
            db.collection("simulcast_targets").document(targetId).update(
                mapOf(
                    "enabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSimulcastTarget(targetId: String): Result<Unit> {
        val docPath = "simulcast_targets/$targetId"
        return try {
            requireUserId()
            db.collection("simulcast_targets").document(targetId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateLiveChannelSimulcastLinks(
        channelId: String,
        youtubeLiveUrl: String?,
        tiktokLiveUrl: String?,
        facebookLiveUrl: String?,
        instagramLiveUrl: String?
    ): Result<Unit> {
        val docPath = "live_channels/$channelId"
        return try {
            requireUserId()
            val updates = mapOf<String, Any>(
                "youtubeLiveUrl" to (youtubeLiveUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500) ?: FieldValue.delete()),
                "tiktokLiveUrl" to (tiktokLiveUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500) ?: FieldValue.delete()),
                "facebookLiveUrl" to (facebookLiveUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500) ?: FieldValue.delete()),
                "instagramLiveUrl" to (instagramLiveUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500) ?: FieldValue.delete()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("live_channels").document(channelId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun incrementLiveViewerCount(channelId: String): Result<Unit> {
        if (auth.currentUser == null) return Result.success(Unit)
        val docPath = "live_channels/$channelId"
        return try {
            db.collection("live_channels").document(channelId).update(
                mapOf(
                    "viewerCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }
}

object EditorialBoxDefaults {
    val entries: List<EditorialBoxEntry> = listOf(
        EditorialBoxEntry(id = "ed_pimpinan_01", section = "pimpinan", roleTitle = "Pemimpin Umum", memberName = "Ir. Hendrawan Kusuma", sortOrder = 1L, active = true),
        EditorialBoxEntry(id = "ed_pimpinan_02", section = "pimpinan", roleTitle = "Pemimpin Redaksi / Penanggung Jawab", memberName = "Dr. Ratna Sari Dewi, M.Si.", sortOrder = 2L, active = true),
        EditorialBoxEntry(id = "ed_pimpinan_03", section = "pimpinan", roleTitle = "Wakil Pemimpin Redaksi", memberName = "Bima Prakoso", sortOrder = 3L, active = true),
        EditorialBoxEntry(id = "ed_pimpinan_04", section = "pimpinan", roleTitle = "Redaktur Pelaksana TV & Streaming", memberName = "Raka Pradipta", sortOrder = 4L, active = true),
        EditorialBoxEntry(id = "ed_pimpinan_05", section = "pimpinan", roleTitle = "Redaktur Pelaksana Portal Online", memberName = "Nadia Larasati", sortOrder = 5L, active = true),
        EditorialBoxEntry(id = "ed_pimpinan_06", section = "pimpinan", roleTitle = "Koordinator Liputan Nasional", memberName = "Dimas Wicaksono", sortOrder = 6L, active = true),
        EditorialBoxEntry(id = "ed_pimpinan_07", section = "pimpinan", roleTitle = "Kepala Desk Ekonomi & Bisnis", memberName = "Siti Rahmawati", sortOrder = 7L, active = true),
        EditorialBoxEntry(id = "ed_pimpinan_08", section = "pimpinan", roleTitle = "Kepala Divisi Teknologi & Analitik", memberName = "Fajar Nugroho", sortOrder = 8L, active = true),
        EditorialBoxEntry(id = "ed_kontak_01", section = "kontak", roleTitle = "Gedung Redaksi", memberName = "Menara Nous One Lt. 14-16, Jl. Jenderal Sudirman Kav. 52, Jakarta Selatan", sortOrder = 1L, active = true),
        EditorialBoxEntry(id = "ed_kontak_02", section = "kontak", roleTitle = "Email Redaksi & Hak Jawab", memberName = "redaksi@nousonetv.id", sortOrder = 2L, active = true),
        EditorialBoxEntry(id = "ed_kontak_03", section = "kontak", roleTitle = "Layanan Iklan & Advertorial", memberName = "bisnis@nousonetv.id", sortOrder = 3L, active = true),
        EditorialBoxEntry(id = "ed_kontak_04", section = "kontak", roleTitle = "Telepon Newsroom", memberName = "(021) 5099-1001", sortOrder = 4L, active = true)
    )
}

private object GuestEditorialFallback {
    val categories = listOf(
        Category(id = "cat_nasional", name = "Nasional", slug = "nasional", colorHex = "#00B4D8", active = true, sortOrder = 1L),
        Category(id = "cat_politik", name = "Politik", slug = "politik", colorHex = "#E50914", active = true, sortOrder = 2L),
        Category(id = "cat_ekonomi", name = "Ekonomi & Bisnis", slug = "ekonomi-bisnis", colorHex = "#10B981", active = true, sortOrder = 3L),
        Category(id = "cat_teknologi", name = "Teknologi", slug = "teknologi", colorHex = "#38BDF8", active = true, sortOrder = 4L),
        Category(id = "cat_hukum", name = "Hukum & Kriminal", slug = "hukum-kriminal", colorHex = "#F59E0B", active = true, sortOrder = 5L),
        Category(id = "cat_olahraga", name = "Olahraga", slug = "olahraga", colorHex = "#6366F1", active = true, sortOrder = 6L),
        Category(id = "cat_internasional", name = "Internasional", slug = "internasional", colorHex = "#0EA5E9", active = true, sortOrder = 7L)
    )

    val channels = listOf(
        LiveChannel(
            id = "ch_nous_utama",
            name = "Nous One Utama HD",
            programTitle = "NOUS PETANG: Liputan Khusus Transformasi Ekonomi Digital",
            programHost = "Raka Pradipta & Nadia Larasati",
            streamUrl = VideoStreamHelper.STREAM_STUDIO_UTAMA_HLS,
            tickerText = "BREAKING: Bank Indonesia pertahankan suku bunga acuan demi stabilitas nilai tukar • Kementerian Komdigi perluas jaringan 5G di 12 kota prioritas • Bursa saham Asia menguat di penutupan sesi sore.",
            scheduleSummary = "17:00 WIB - Nous Petang | 19:00 WIB - Prime Report | 20:30 WIB - Dialog Tajam | 22:00 WIB - Kilas Malam",
            viewerCount = 18420L,
            live = true
        ),
        LiveChannel(
            id = "ch_nous_bisnis",
            name = "Nous One Bisnis & Pasar",
            programTitle = "MARKET CLOSING: Analisis IHSG & Sektor Energi Terbarukan",
            programHost = "Dimas Wicaksono",
            streamUrl = VideoStreamHelper.STREAM_BISNIS_HLS,
            tickerText = "BURSA: IHSG menguat +0,84% ke level 7.420 • Investasi energi hijau kuartal IV naik 24% YoY • Startup fintech lokal raih pendanaan Seri B.",
            scheduleSummary = "09:00 WIB - Market Open | 14:00 WIB - Bisnis Hari Ini | 16:30 WIB - Closing Bell | 20:00 WIB - CEO Talk",
            viewerCount = 7290L,
            live = true
        ),
        LiveChannel(
            id = "ch_nous_parlemen",
            name = "Nous One Parlemen & Hukum",
            programTitle = "SIDANG TERBUKA: Rapat Kerja Pembahasan RUU Perlindungan Data",
            programHost = "Siti Rahmawati",
            streamUrl = VideoStreamHelper.STREAM_PARLEMEN_HLS,
            tickerText = "PARLEMEN: Komisi I soroti keamanan siber layanan publik • KPK gelar konferensi pers pencegahan korupsi pengadaan digital.",
            scheduleSummary = "10:00 WIB - Live Parlemen | 13:00 WIB - Fakta Hukum | 18:30 WIB - Sorot Kebijakan",
            viewerCount = 5130L,
            live = true
        )
    )

    val articles = listOf(
        Article(
            id = "art_headline_01",
            authorName = "Tim Investigasi Nous One",
            title = "Transformasi Penyiaran Nasional: Peran Media Independen di Era AI & Disinformasi",
            summary = "Redaksi Nous One TV membedah tantangan verifikasi fakta waktu nyata serta standar jurnalisme presisi menghadapi banjir informasi digital.",
            content = "JAKARTA — Lanskap penyiaran televisi dan media daring Indonesia memasuki babak baru pada penghujung tahun ini. Di tengah kecepatan arus informasi media sosial, publik menuntut verifikasi cepat tanpa mengorbankan akurasi jurnalistik.\n\nDalam laporan khusus Nous One TV, penguatan ruang redaksi terpadu (converged newsroom) menjadi kunci. Setiap informasi yang masuk melalui kanal warga maupun koresponden daerah melewati tiga lapis pemeriksaan fakta sebelum tayang di layar kaca dan portal berita.\n\n\"Kecepatan tanpa ketepatan hanya akan memperkeruh ruang publik. Prinsip kami jelas: berpikir tajam, mengungkap kebenaran,\" tegas jajaran Dewan Redaksi dalam forum diskusi tahunan di Jakarta.",
            categoryId = "cat_nasional",
            categoryName = "Nasional",
            articleType = "headline",
            status = "published",
            videoStreamUrl = VideoStreamHelper.STREAM_STUDIO_UTAMA_HLS,
            readMinutes = 5L,
            viewsCount = 24850L,
            likesCount = 1420L,
            sharesCount = 685L,
            commentsCount = 1L
        ),
        Article(
            id = "art_news_02",
            authorName = "Redaksi Nous One TV",
            title = "IHSG Ditutup Menguat di Tengah Optimisme Sektor Infrastruktur & Teknologi",
            summary = "Investor asing mencatatkan beli bersih pada saham perbankan besar dan emiten telekomunikasi nasional.",
            content = "JAKARTA — Indeks Harga Saham Gabungan (IHSG) mengakhiri perdagangan sore ini di zona hijau dengan kenaikan 0,84 persen. Sektor teknologi dan infrastruktur jaringan memimpin penguatan seiring sentimen positif belanja modal kuartal keempat.\n\nAnalis pasar modal menilai fundamental emiten domestik tetap solid, didukung stabilitas konsumsi rumah tangga dan ekspansi pusat data nasional.",
            categoryId = "cat_ekonomi",
            categoryName = "Ekonomi & Bisnis",
            articleType = "news",
            status = "published",
            videoStreamUrl = VideoStreamHelper.STREAM_SINTEL_MP4,
            readMinutes = 3L,
            viewsCount = 14320L,
            likesCount = 615L,
            sharesCount = 240L,
            commentsCount = 0L
        ),
        Article(
            id = "art_adv_03",
            authorName = "Nous Brand Studio",
            title = "Membangun Ekosistem Kota Pintar Hemat Energi Bersama Nusantara Cloud",
            summary = "Solusi pusat data rendah emisi dan analitik lalu lintas real-time mulai diadopsi pemerintah daerah.",
            content = "ADVERTORIAL — Efisiensi layanan publik kini bergantung pada infrastruktur komputasi awan yang andal dan ramah lingkungan. Nusantara Cloud menghadirkan arsitektur server berbasis energi surya yang mampu memangkas konsumsi listrik hingga 38 persen.\n\nMelalui kemitraan dengan dinas perhubungan dan layanan darurat daerah, pemantauan kemacetan dan respons kebencanaan dapat diproses dalam hitungan milidetik.",
            categoryId = "cat_teknologi",
            categoryName = "Teknologi",
            articleType = "advertorial",
            status = "published",
            sponsorName = "Nusantara Cloud Indonesia",
            sponsorCtaUrl = "https://example.com/nusantara-cloud",
            videoStreamUrl = VideoStreamHelper.STREAM_BUNNY_MOVIE_MP4,
            readMinutes = 4L,
            viewsCount = 9640L,
            likesCount = 312L,
            sharesCount = 118L,
            commentsCount = 0L
        ),
        Article(
            id = "art_news_04",
            authorName = "Biro Politik Nous One",
            title = "Parlemen & Pemerintah Sepakati Peta Jalan Tata Kelola Keamanan Siber Nasional",
            summary = "Pembentukan tim respons insiden siber lintas kementerian ditargetkan beroperasi penuh awal tahun depan.",
            content = "SENAYAN — Rapat kerja gabungan menghasilkan kesepakatan strategis terkait penguatan audit keamanan sistem pemerintahan berbasis elektronik. Seluruh instansi pengelola data kependudukan diwajibkan menerapkan enkripsi berstandar internasional dan uji penetrasi berkala.\n\nPengamat kebijakan publik menyambut baik langkah ini sebagai fondasi kepercayaan warga terhadap layanan digital negara.",
            categoryId = "cat_politik",
            categoryName = "Politik",
            articleType = "headline",
            status = "published",
            videoStreamUrl = VideoStreamHelper.STREAM_BUNNY_MP4,
            readMinutes = 4L,
            viewsCount = 18910L,
            likesCount = 890L,
            sharesCount = 412L,
            commentsCount = 0L
        ),
        Article(
            id = "art_news_05",
            authorName = "Desk Olahraga Nous One",
            title = "Timnas Matangkan Taktik Transisi Cepat Jelang Laga Tandang Kualifikasi",
            summary = "Sesi latihan tertutup menyoroti kedisiplinan lini tengah dan efektivitas bola mati.",
            content = "SURABAYA — Skuad Garuda menjalani pemusatan latihan intensif dengan fokus pada transisi bertahan ke menyerang dalam waktu kurang dari enam detik. Pelatih kepala menekankan pentingnya komunikasi antarbek saat menghadapi tekanan tinggi lawan.",
            categoryId = "cat_olahraga",
            categoryName = "Olahraga",
            articleType = "news",
            status = "published",
            videoStreamUrl = VideoStreamHelper.STREAM_PARLEMEN_HLS,
            readMinutes = 3L,
            viewsCount = 21540L,
            likesCount = 1760L,
            sharesCount = 530L,
            commentsCount = 0L
        )
    )

    val ads = listOf(
        AdCampaign(
            id = "ad_seed_feed",
            sponsorName = "Bank Mandiri Digital",
            title = "Investasi Reksa Dana Mulai Rp 100 Ribu Langsung dari Ponsel",
            description = "Pantau portofolio secara real-time dengan biaya transaksi transparan dan diawasi OJK.",
            ctaLabel = "Pelajari Paket",
            targetUrl = "https://example.com/investasi-digital",
            placement = "feed",
            adType = "banner",
            active = true,
            impressions = 34200L,
            clicks = 1890L,
            budgetLabel = "Rp 15.000.000 / Bulan"
        ),
        AdCampaign(
            id = "ad_seed_player",
            sponsorName = "Garuda Fiber Broadband",
            title = "Streaming Berita 4K Tanpa Buffering dengan Jaringan Fiber Simetris",
            description = "Promo berlangganan khusus pemirsa setia Nous One TV sepanjang bulan ini.",
            ctaLabel = "Cek Jangkauan",
            targetUrl = "https://example.com/garuda-fiber",
            placement = "player",
            adType = "advertorial",
            active = true,
            impressions = 21900L,
            clicks = 1340L,
            budgetLabel = "Rp 22.500.000 / Kuartal"
        )
    )

    val notifications = listOf(
        NewsNotification(
            id = "notif_seed_01",
            title = "BREAKING: Siaran Khusus Ekonomi Digital",
            body = "Saksikan dialog eksklusif bersama pengamat ekonomi nasional sekarang di Nous One Utama HD.",
            categoryName = "Nasional",
            articleId = "art_headline_01",
            active = true
        ),
        NewsNotification(
            id = "notif_seed_02",
            title = "Update Pasar: IHSG Menguat 0,84%",
            body = "Sektor infrastruktur jaringan dan teknologi memimpin penguatan bursa di penutupan sore.",
            categoryName = "Ekonomi & Bisnis",
            articleId = "art_news_02",
            active = true
        )
    )
}
