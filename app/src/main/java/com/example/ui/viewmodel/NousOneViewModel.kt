package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import com.example.data.model.ThemeMode
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.EditorialBoxDefaults
import com.example.data.repository.GuestEditorialFallback
import com.example.data.repository.NousOneRepository
import com.example.data.repository.ThemePreferencesRepository
import com.example.util.AdminAuthManager
import com.example.util.AdminAuthResult
import com.example.util.VideoStreamHelper
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object ViewerTrackingHelper {
    fun markViewedIfNew(seenKeys: MutableSet<String>, key: String): Boolean {
        val clean = key.trim()
        if (clean.isEmpty()) return false
        return seenKeys.add(clean)
    }

    fun applyArticleViewDeltas(
        articles: List<Article>,
        deltas: Map<String, Long>
    ): List<Article> {
        if (deltas.isEmpty()) return articles
        return articles.map { art ->
            val extra = deltas[art.id] ?: 0L
            if (extra > 0L) art.copy(viewsCount = art.viewsCount + extra) else art
        }
    }

    fun applyLiveViewDeltas(
        channels: List<LiveChannel>,
        deltas: Map<String, Long>
    ): List<LiveChannel> {
        if (deltas.isEmpty()) return channels
        return channels.map { ch ->
            val extra = deltas[ch.id] ?: 0L
            if (extra > 0L) ch.copy(viewerCount = ch.viewerCount + extra) else ch
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class NousOneViewModel(
    private val repository: NousOneRepository,
    private val themePrefs: ThemePreferencesRepository,
    val currentUserId: String?,
    val currentUserName: String,
    val currentUserEmail: String,
    val currentUserPhotoUrl: String?,
    val isDirectorAdmin: Boolean = false
) : ViewModel() {

    val isSignedIn: Boolean get() = !currentUserId.isNullOrBlank()

    private companion object {
        const val TAG = "NousOneVM"
        const val STOP_TIMEOUT_MS = 5000L
    }

    private val countedArticleViews = mutableSetOf<String>()
    private val countedVideoViews = mutableSetOf<String>()
    private val countedLiveViews = mutableSetOf<String>()

    private fun <T> Flow<T>.toUiStateFlow(errorLabel: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, errorLabel, rootError)
                emit(UiState.Error(rootError.localizedMessage ?: errorLabel))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val themeMode: StateFlow<ThemeMode> = themePrefs.themeModeFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = ThemeMode.SYSTEM
    )

    val pushAlertsEnabled: StateFlow<Boolean> = themePrefs.pushAlertsEnabledFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = true
    )

    val lastNotifiedId: StateFlow<String?> = themePrefs.lastNotifiedIdFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = null
    )

    val isAdminLoggedIn: StateFlow<Boolean> = themePrefs.adminSessionActiveFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = false
    )

    val adminUsername: StateFlow<String?> = themePrefs.adminUsernameFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = null
    )

    private val customAdminHash: StateFlow<String?> = themePrefs.customAdminHashFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = null
    )

    private val _isAdminAuthenticating = MutableStateFlow(false)
    val isAdminAuthenticating: StateFlow<Boolean> = _isAdminAuthenticating.asStateFlow()

    val articlesState: StateFlow<UiState<List<Article>>> = combine(
        repository.observePublishedArticles().catch { emit(GuestEditorialFallback.articles) },
        themePrefs.localArticlesFlow,
        themePrefs.localArticleViewDeltasFlow
    ) { cloudArticles, localArticles, viewDeltas ->
        val localPublished = localArticles.filter { it.status == "published" }
        val merged = (localPublished + cloudArticles)
            .distinctBy { it.id }
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        ViewerTrackingHelper.applyArticleViewDeltas(merged, viewDeltas)
    }.toUiStateFlow("Gagal memuat artikel berita")

    val myArticlesState: StateFlow<UiState<List<Article>>> = combine(
        repository.observeMyArticles(currentUserId).catch { emit(emptyList()) },
        themePrefs.localArticlesFlow,
        themePrefs.localArticleViewDeltasFlow
    ) { cloudMine, localMine, viewDeltas ->
        val merged = (localMine + cloudMine)
            .distinctBy { it.id }
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        ViewerTrackingHelper.applyArticleViewDeltas(merged, viewDeltas)
    }.toUiStateFlow("Gagal memuat daftar pos redaksi")

    val categoriesState: StateFlow<UiState<List<Category>>> =
        repository.observeCategories()
            .catch { emit(GuestEditorialFallback.categories) }
            .toUiStateFlow("Gagal memuat kategori")

    val myCategoriesState: StateFlow<UiState<List<Category>>> =
        repository.observeMyCategories(currentUserId)
            .catch { emit(emptyList()) }
            .toUiStateFlow("Gagal memuat kategori saya")

    val liveChannelsState: StateFlow<UiState<List<LiveChannel>>> = combine(
        repository.observeLiveChannels().catch { emit(GuestEditorialFallback.channels) },
        themePrefs.localSimulcastTargetsFlow,
        themePrefs.localLiveViewDeltasFlow
    ) { channels, localTargets, liveDeltas ->
        val withTargets = if (isSignedIn) {
            channels
        } else {
            channels.map { ch ->
                val chTargets = localTargets.filter { it.channelId == ch.id && !it.watchUrl.isNullOrBlank() }
                if (chTargets.isEmpty()) {
                    ch
                } else {
                    ch.copy(
                        youtubeLiveUrl = ch.youtubeLiveUrl ?: chTargets.firstOrNull { it.platform == "youtube" }?.watchUrl,
                        tiktokLiveUrl = ch.tiktokLiveUrl ?: chTargets.firstOrNull { it.platform == "tiktok" }?.watchUrl,
                        facebookLiveUrl = ch.facebookLiveUrl ?: chTargets.firstOrNull { it.platform == "facebook" }?.watchUrl,
                        instagramLiveUrl = ch.instagramLiveUrl ?: chTargets.firstOrNull { it.platform == "instagram" }?.watchUrl
                    )
                }
            }
        }
        ViewerTrackingHelper.applyLiveViewDeltas(withTargets, liveDeltas)
    }.toUiStateFlow("Gagal memuat kanal siaran langsung")

    val editorialBoxState: StateFlow<UiState<List<EditorialBoxEntry>>> = combine(
        repository.observeEditorialBoxEntries().catch { emit(EditorialBoxDefaults.entries) },
        repository.observeMyEditorialBoxEntries(currentUserId).catch { emit(emptyList()) },
        themePrefs.localEditorialBoxFlow
    ) { publicEntries, myEntries, localOverride ->
        if (localOverride != null) {
            localOverride.sortedWith(compareBy<EditorialBoxEntry> { it.section }.thenBy { it.sortOrder })
        } else if (isSignedIn) {
            val merged = (publicEntries + myEntries)
                .distinctBy { it.id }
                .sortedWith(compareBy<EditorialBoxEntry> { it.section }.thenBy { it.sortOrder })
            if (merged.isNotEmpty()) merged else EditorialBoxDefaults.entries
        } else {
            publicEntries.ifEmpty { EditorialBoxDefaults.entries }
        }
    }.toUiStateFlow("Gagal memuat susunan Box Redaksi")

    val activeAdsState: StateFlow<UiState<List<AdCampaign>>> =
        repository.observeActiveAds()
            .catch { emit(GuestEditorialFallback.ads) }
            .toUiStateFlow("Gagal memuat iklan")

    val myAdsState: StateFlow<UiState<List<AdCampaign>>> =
        repository.observeMyAds(currentUserId)
            .catch { emit(emptyList()) }
            .toUiStateFlow("Gagal memuat kampanye iklan")

    val notificationsState: StateFlow<UiState<List<NewsNotification>>> =
        repository.observeNotifications()
            .catch { emit(GuestEditorialFallback.notifications) }
            .toUiStateFlow("Gagal memuat notifikasi")

    val moderationCommentsState: StateFlow<UiState<List<Comment>>> =
        repository.observeModerationComments(currentUserId).toUiStateFlow("Gagal memuat antrean moderasi")

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toUiStateFlow("Gagal memuat profil pengguna")

    val bookmarksState: StateFlow<UiState<List<Bookmark>>> =
        repository.observeBookmarks(currentUserId).toUiStateFlow("Gagal memuat markah")

    private val _selectedCategoryId = MutableStateFlow("ALL")
    val selectedCategoryId: StateFlow<String> = _selectedCategoryId.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _showBookmarksOnly = MutableStateFlow(false)
    val showBookmarksOnly: StateFlow<Boolean> = _showBookmarksOnly.asStateFlow()

    private val _selectedArticleId = MutableStateFlow<String?>(null)
    val selectedArticleId: StateFlow<String?> = _selectedArticleId.asStateFlow()

    private val _selectedChannelId = MutableStateFlow<String?>(null)
    val selectedChannelId: StateFlow<String?> = _selectedChannelId.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    private val _authPromptEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val authPromptEvents = _authPromptEvents.asSharedFlow()

    val selectedArticleCommentsState: StateFlow<UiState<List<Comment>>> = _selectedArticleId
        .flatMapLatest { articleId ->
            if (articleId.isNullOrBlank()) {
                flowOf(emptyList())
            } else {
                combine(
                    repository.observeApprovedComments(articleId),
                    repository.observeMyCommentsOnArticle(articleId, currentUserId)
                ) { approved, mine ->
                    (approved + mine)
                        .distinctBy { it.id }
                        .filter { it.status != "rejected" }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
            }
        }
        .toUiStateFlow("Gagal memuat komentar")

    val liveCamerasState: StateFlow<UiState<List<LiveCameraNode>>> = combine(
        _selectedChannelId,
        liveChannelsState
    ) { explicitId, channelsUi ->
        val channels = (channelsUi as? UiState.Success)?.data.orEmpty()
        explicitId?.takeIf { id -> channels.any { it.id == id } } ?: channels.firstOrNull()?.id
    }.flatMapLatest { resolvedChannelId ->
        repository.observeLiveCameras(resolvedChannelId, currentUserId)
    }.toUiStateFlow("Gagal memuat daftar kamera terhubung")

    val simulcastTargetsState: StateFlow<UiState<List<SimulcastTarget>>> = combine(
        _selectedChannelId,
        liveChannelsState
    ) { explicitId, channelsUi ->
        val channels = (channelsUi as? UiState.Success)?.data.orEmpty()
        explicitId?.takeIf { id -> channels.any { it.id == id } } ?: channels.firstOrNull()?.id
    }.flatMapLatest { resolvedChannelId ->
        if (resolvedChannelId.isNullOrBlank()) {
            flowOf(emptyList())
        } else if (isSignedIn) {
            repository.observeSimulcastTargets(resolvedChannelId, currentUserId)
        } else {
            themePrefs.localSimulcastTargetsFlow.map { list ->
                list.filter { it.channelId == resolvedChannelId }
            }
        }
    }.toUiStateFlow("Gagal memuat target siaran multi-platform")

    init {
        if (!currentUserId.isNullOrBlank()) {
            viewModelScope.launch {
                val result = repository.ensureUserProfileAndBootstrap(
                    displayName = currentUserName,
                    email = currentUserEmail,
                    photoUrl = currentUserPhotoUrl
                )
                result.onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Sinkronisasi awal tertunda.")
                }
            }
        }
    }

    private fun requireAuthOrPrompt(): Boolean {
        if (!isSignedIn) {
            _authPromptEvents.tryEmit(Unit)
            return false
        }
        return true
    }

    fun requestSignInPrompt() {
        _authPromptEvents.tryEmit(Unit)
    }

    fun selectCategory(categoryId: String) {
        _selectedCategoryId.value = categoryId
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleBookmarksFilter() {
        _showBookmarksOnly.value = !_showBookmarksOnly.value
    }

    fun openArticle(articleId: String) {
        _selectedArticleId.value = articleId
        viewModelScope.launch {
            if (isSignedIn && !articleId.startsWith("local_art_")) {
                repository.incrementArticleMetric(articleId, "viewsCount")
                    .onFailure { themePrefs.incrementLocalArticleView(articleId) }
            } else {
                themePrefs.incrementLocalArticleView(articleId)
            }
        }
    }

    fun recordVideoPlay(articleId: String) {
        viewModelScope.launch {
            if (isSignedIn && !articleId.startsWith("local_art_")) {
                repository.incrementArticleMetric(articleId, "viewsCount")
                    .onFailure { themePrefs.incrementLocalArticleView(articleId) }
            } else {
                themePrefs.incrementLocalArticleView(articleId)
            }
        }
    }

    fun recordLiveWatch(channelId: String) {
        viewModelScope.launch {
            if (isSignedIn) {
                repository.incrementLiveViewerCount(channelId)
                    .onFailure { themePrefs.incrementLocalLiveView(channelId) }
            } else {
                themePrefs.incrementLocalLiveView(channelId)
            }
        }
    }

    fun closeArticle() {
        _selectedArticleId.value = null
    }

    fun selectLiveChannel(channelId: String) {
        _selectedChannelId.value = channelId
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { themePrefs.setThemeMode(mode) }
    }

    fun setPushAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch { themePrefs.setPushAlertsEnabled(enabled) }
    }

    fun markNotificationDisplayed(notifId: String) {
        viewModelScope.launch { themePrefs.setLastNotifiedId(notifId) }
    }

    fun loginAdmin(
        username: String,
        password: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (_isAdminAuthenticating.value) return
        viewModelScope.launch {
            _isAdminAuthenticating.value = true
            try {
                val storedHash = customAdminHash.value
                val result = withContext(Dispatchers.Default) {
                    AdminAuthManager.verifyCredentials(username, password, storedHash)
                }
                when (result) {
                    is AdminAuthResult.Success -> {
                        themePrefs.setAdminSession(active = true, username = result.username)
                        _snackbarEvents.tryEmit("Selamat datang, Admin ${result.username}!")
                        onSuccess()
                    }
                    is AdminAuthResult.ValidationError -> onError(result.message)
                    is AdminAuthResult.InvalidCredentials -> {
                        onError("Username atau kata sandi Admin salah. Sisa percobaan: ${result.remainingAttempts}.")
                    }
                    is AdminAuthResult.LockedOut -> {
                        onError("Terlalu banyak percobaan gagal. Coba lagi dalam ${result.remainingSeconds} detik.")
                    }
                }
            } finally {
                _isAdminAuthenticating.value = false
            }
        }
    }

    fun logoutAdmin() {
        viewModelScope.launch {
            themePrefs.setAdminSession(active = false, username = null)
            _snackbarEvents.tryEmit("Anda telah keluar dari sesi Admin.")
        }
    }

    fun changeAdminPassword(
        currentPassword: String,
        newPassword: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (_isAdminAuthenticating.value) return
        if (newPassword.length < 6) {
            onError("Kata sandi baru minimal 6 karakter.")
            return
        }
        viewModelScope.launch {
            _isAdminAuthenticating.value = true
            try {
                val activeUser = adminUsername.value ?: AdminAuthManager.ADMIN_USERNAME
                val storedHash = customAdminHash.value
                val check = withContext(Dispatchers.Default) {
                    AdminAuthManager.verifyCredentials(activeUser, currentPassword, storedHash)
                }
                when (check) {
                    is AdminAuthResult.Success -> {
                        val nextHash = withContext(Dispatchers.Default) {
                            AdminAuthManager.createPasswordHash(newPassword)
                        }
                        themePrefs.setCustomAdminHash(nextHash)
                        _snackbarEvents.tryEmit("Kata sandi Admin berhasil diperbarui.")
                        onSuccess()
                    }
                    is AdminAuthResult.LockedOut -> {
                        onError("Terlalu banyak percobaan gagal. Coba lagi dalam ${check.remainingSeconds} detik.")
                    }
                    else -> onError("Kata sandi saat ini tidak sesuai.")
                }
            } finally {
                _isAdminAuthenticating.value = false
            }
        }
    }

    fun likeArticle(articleId: String) {
        if (!requireAuthOrPrompt()) return
        viewModelScope.launch {
            repository.incrementArticleMetric(articleId, "likesCount")
                .onSuccess { _snackbarEvents.tryEmit("Anda menyukai artikel ini.") }
                .onFailure { _snackbarEvents.tryEmit("Gagal mencatat suka.") }
        }
    }

    fun recordShare(articleId: String) {
        if (!isSignedIn) return
        viewModelScope.launch {
            repository.incrementArticleMetric(articleId, "sharesCount")
        }
    }

    fun toggleBookmark(article: Article, currentlyBookmarked: Boolean) {
        if (!requireAuthOrPrompt()) return
        viewModelScope.launch {
            repository.toggleBookmark(article, currentlyBookmarked)
                .onSuccess {
                    _snackbarEvents.tryEmit(
                        if (currentlyBookmarked) "Artikel dihapus dari simpanan." else "Artikel disimpan ke bookmark."
                    )
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal memperbarui bookmark.")
                }
        }
    }

    fun submitComment(article: Article, content: String, onSuccess: () -> Unit = {}) {
        if (!requireAuthOrPrompt()) return
        viewModelScope.launch {
            _isSubmitting.value = true
            repository.submitComment(article, currentUserName, content)
                .onSuccess {
                    _snackbarEvents.tryEmit("Komentar terkirim! Menunggu moderasi redaksi.")
                    onSuccess()
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal mengirim komentar.")
                }
            _isSubmitting.value = false
        }
    }

    fun moderateComment(comment: Comment, newStatus: String) {
        if (!requireAuthOrPrompt()) return
        viewModelScope.launch {
            repository.moderateComment(comment, newStatus)
                .onSuccess {
                    val label = if (newStatus == "approved") "disetujui" else "ditolak"
                    _snackbarEvents.tryEmit("Komentar berhasil $label.")
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal memoderasi komentar.")
                }
        }
    }

    fun flagComment(commentId: String) {
        if (!requireAuthOrPrompt()) return
        viewModelScope.launch {
            repository.flagComment(commentId)
                .onSuccess { _snackbarEvents.tryEmit("Komentar dilaporkan ke tim moderasi.") }
                .onFailure { _snackbarEvents.tryEmit("Gagal melaporkan komentar.") }
        }
    }

    fun deleteComment(commentId: String) {
        if (!requireAuthOrPrompt()) return
        viewModelScope.launch {
            repository.deleteComment(commentId)
                .onSuccess { _snackbarEvents.tryEmit("Komentar dihapus.") }
                .onFailure { err -> _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal menghapus komentar.") }
        }
    }

    fun publishArticle(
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
        sendPushAlert: Boolean,
        onPublished: (Article) -> Unit
    ) {
        val cleanTitle = title.trim()
        val cleanContent = content.trim()
        val cleanSummary = summary.trim().ifBlank {
            cleanContent.replace(Regex("\\s+"), " ").take(160)
        }
        if (cleanTitle.length !in 5..220) {
            _snackbarEvents.tryEmit("Judul harus 5-220 karakter.")
            return
        }
        if (cleanContent.length !in 10..20000) {
            _snackbarEvents.tryEmit("Isi berita minimal 10 karakter.")
            return
        }
        if (cleanSummary.length !in 5..500) {
            _snackbarEvents.tryEmit("Ringkasan harus 5-500 karakter.")
            return
        }
        if (categoryId.isBlank()) {
            _snackbarEvents.tryEmit("Kategori wajib dipilih.")
            return
        }

        val effectiveAuthor = when {
            isSignedIn -> currentUserName
            isAdminLoggedIn.value -> "Redaksi (${adminUsername.value ?: AdminAuthManager.ADMIN_USERNAME})"
            else -> "Kontributor NOUS1"
        }

        viewModelScope.launch {
            _isSubmitting.value = true
            if (isSignedIn) {
                repository.publishArticle(
                    authorName = effectiveAuthor,
                    title = cleanTitle,
                    summary = cleanSummary,
                    content = cleanContent,
                    categoryId = categoryId,
                    categoryName = categoryName,
                    articleType = articleType,
                    status = status,
                    sponsorName = sponsorName,
                    sponsorCtaUrl = sponsorCtaUrl,
                    imageData = imageData,
                    videoStreamUrl = videoStreamUrl,
                    sendPushAlert = sendPushAlert
                ).onSuccess { newId ->
                    val wordCount = cleanContent.split(Regex("\\s+")).size
                    val publishedObj = Article(
                        id = newId,
                        authorId = currentUserId ?: "",
                        authorName = effectiveAuthor,
                        title = cleanTitle,
                        summary = cleanSummary,
                        content = cleanContent,
                        categoryId = categoryId,
                        categoryName = categoryName,
                        articleType = articleType,
                        status = status,
                        sponsorName = sponsorName,
                        sponsorCtaUrl = sponsorCtaUrl,
                        imageData = imageData,
                        videoStreamUrl = VideoStreamHelper.resolveOptionalPlayableUrl(videoStreamUrl),
                        readMinutes = (wordCount / 180L).coerceIn(1L, 45L),
                        viewsCount = 1L,
                        createdAt = Timestamp(Date()),
                        updatedAt = Timestamp(Date())
                    )
                    val msg = if (status == "draft") {
                        "Artikel disimpan sebagai draf di dasbor redaksi."
                    } else {
                        "Artikel berhasil diterbitkan ke portal NOUS1!"
                    }
                    _snackbarEvents.tryEmit(msg)
                    onPublished(publishedObj)
                }.onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal menerbitkan artikel.")
                }
            } else {
                val wordCount = cleanContent.split(Regex("\\s+")).size
                val now = Timestamp(Date())
                val localArticle = Article(
                    id = "local_art_${System.currentTimeMillis()}",
                    authorId = if (isAdminLoggedIn.value) "local_admin" else "local_contributor",
                    authorName = effectiveAuthor,
                    title = cleanTitle,
                    summary = cleanSummary,
                    content = cleanContent,
                    categoryId = categoryId,
                    categoryName = categoryName.take(50),
                    articleType = articleType,
                    status = status,
                    sponsorName = sponsorName?.trim()?.takeIf { it.isNotBlank() }?.take(100),
                    sponsorCtaUrl = sponsorCtaUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500),
                    imageData = imageData?.takeIf { it.isNotBlank() }?.take(450_000),
                    videoStreamUrl = VideoStreamHelper.resolveOptionalPlayableUrl(videoStreamUrl),
                    readMinutes = (wordCount / 180L).coerceIn(1L, 45L),
                    viewsCount = 1L,
                    createdAt = now,
                    updatedAt = now
                )
                themePrefs.upsertLocalArticle(localArticle)
                val msg = if (status == "draft") {
                    "Draf tersimpan di perangkat Anda."
                } else {
                    "Berita berhasil diterbitkan! Siap dibaca & dibagikan ke semua orang."
                }
                _snackbarEvents.tryEmit(msg)
                onPublished(localArticle)
            }
            _isSubmitting.value = false
        }
    }

    fun updateArticle(
        articleId: String,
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
        sendPushAlert: Boolean,
        onUpdated: (Article) -> Unit
    ) {
        val cleanTitle = title.trim()
        val cleanContent = content.trim()
        val cleanSummary = summary.trim().ifBlank {
            cleanContent.replace(Regex("\\s+"), " ").take(160)
        }
        val wordCount = cleanContent.split(Regex("\\s+")).size
        val effectiveAuthor = when {
            isSignedIn -> currentUserName
            isAdminLoggedIn.value -> "Redaksi (${adminUsername.value ?: AdminAuthManager.ADMIN_USERNAME})"
            else -> "Kontributor NOUS1"
        }

        if (!isSignedIn || articleId.startsWith("local_art_")) {
            viewModelScope.launch {
                _isSubmitting.value = true
                val existingLocal = themePrefs.localArticlesFlow.first().firstOrNull { it.id == articleId }
                val updated = (existingLocal ?: Article(id = articleId, authorId = "local_contributor", createdAt = Timestamp(Date())))
                    .copy(
                        authorName = effectiveAuthor,
                        title = cleanTitle,
                        summary = cleanSummary,
                        content = cleanContent,
                        categoryId = categoryId,
                        categoryName = categoryName,
                        articleType = articleType,
                        status = status,
                        sponsorName = sponsorName?.trim()?.takeIf { it.isNotBlank() },
                        sponsorCtaUrl = sponsorCtaUrl?.trim()?.takeIf { it.isNotBlank() },
                        imageData = imageData?.takeIf { it.isNotBlank() },
                        videoStreamUrl = VideoStreamHelper.resolveOptionalPlayableUrl(videoStreamUrl),
                        readMinutes = (wordCount / 180L).coerceIn(1L, 45L),
                        updatedAt = Timestamp(Date())
                    )
                themePrefs.upsertLocalArticle(updated)
                _snackbarEvents.tryEmit("Pos berita berhasil diperbarui.")
                onUpdated(updated)
                _isSubmitting.value = false
            }
            return
        }

        viewModelScope.launch {
            _isSubmitting.value = true
            repository.updateArticle(
                articleId = articleId,
                authorName = effectiveAuthor,
                title = cleanTitle,
                summary = cleanSummary,
                content = cleanContent,
                categoryId = categoryId,
                categoryName = categoryName,
                articleType = articleType,
                status = status,
                sponsorName = sponsorName,
                sponsorCtaUrl = sponsorCtaUrl,
                imageData = imageData,
                videoStreamUrl = videoStreamUrl,
                sendPushAlert = sendPushAlert
            ).onSuccess {
                val updatedObj = Article(
                    id = articleId,
                    authorId = currentUserId ?: "",
                    authorName = effectiveAuthor,
                    title = cleanTitle,
                    summary = cleanSummary,
                    content = cleanContent,
                    categoryId = categoryId,
                    categoryName = categoryName,
                    articleType = articleType,
                    status = status,
                    sponsorName = sponsorName,
                    sponsorCtaUrl = sponsorCtaUrl,
                    imageData = imageData,
                    videoStreamUrl = VideoStreamHelper.resolveOptionalPlayableUrl(videoStreamUrl),
                    readMinutes = (wordCount / 180L).coerceIn(1L, 45L),
                    updatedAt = Timestamp(Date())
                )
                _snackbarEvents.tryEmit("Pos berita berhasil diperbarui.")
                onUpdated(updatedObj)
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal memperbarui pos.")
            }
            _isSubmitting.value = false
        }
    }

    fun updateArticleStatus(articleId: String, status: String) {
        if (!isSignedIn || articleId.startsWith("local_art_")) {
            viewModelScope.launch {
                themePrefs.updateLocalArticleStatus(articleId, status)
                val label = when (status) {
                    "published" -> "diterbitkan"
                    "draft" -> "dipindahkan ke draf"
                    else -> "diarsipkan"
                }
                _snackbarEvents.tryEmit("Pos berhasil $label.")
            }
            return
        }
        viewModelScope.launch {
            repository.updateArticleStatus(articleId, status)
                .onSuccess {
                    val label = when (status) {
                        "published" -> "diterbitkan"
                        "draft" -> "dipindahkan ke draf"
                        else -> "diarsipkan"
                    }
                    _snackbarEvents.tryEmit("Pos berhasil $label.")
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal mengubah status pos.")
                }
        }
    }

    fun deleteArticle(articleId: String) {
        if (!isSignedIn || articleId.startsWith("local_art_")) {
            viewModelScope.launch {
                themePrefs.deleteLocalArticle(articleId)
                _snackbarEvents.tryEmit("Pos berita berhasil dihapus.")
            }
            return
        }
        viewModelScope.launch {
            repository.deleteArticle(articleId)
                .onSuccess { _snackbarEvents.tryEmit("Pos berita berhasil dihapus.") }
                .onFailure { err -> _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal menghapus pos.") }
        }
    }

    fun createCategory(name: String, colorHex: String, sortOrder: Long, onCreated: () -> Unit = {}) {
        if (!requireAuthOrPrompt()) return
        viewModelScope.launch {
            _isSubmitting.value = true
            repository.createCategory(name, colorHex, sortOrder)
                .onSuccess {
                    _snackbarEvents.tryEmit("Kategori \"$name\" berhasil ditambahkan.")
                    onCreated()
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal menambah kategori.")
                }
            _isSubmitting.value = false
        }
    }

    fun toggleCategoryActive(categoryId: String, active: Boolean) {
        if (!requireAuthOrPrompt()) return
        viewModelScope.launch {
            repository.toggleCategoryActive(categoryId, active)
                .onSuccess {
                    _snackbarEvents.tryEmit(if (active) "Kategori diaktifkan." else "Kategori dinonaktifkan.")
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal mengubah status kategori.")
                }
        }
    }

    fun deleteCategory(categoryId: String) {
        if (!requireAuthOrPrompt()) return
        viewModelScope.launch {
            repository.deleteCategory(categoryId)
                .onSuccess { _snackbarEvents.tryEmit("Kategori dihapus.") }
                .onFailure { err -> _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal menghapus kategori.") }
        }
    }

    fun createAdCampaign(
        sponsorName: String,
        title: String,
        description: String,
        ctaLabel: String,
        targetUrl: String,
        placement: String,
        adType: String,
        budgetLabel: String,
        imageData: String?,
        onCreated: () -> Unit = {}
    ) {
        if (!requireAuthOrPrompt()) return
        viewModelScope.launch {
            _isSubmitting.value = true
            repository.createAdCampaign(
                sponsorName = sponsorName,
                title = title,
                description = description,
                ctaLabel = ctaLabel,
                targetUrl = targetUrl,
                placement = placement,
                adType = adType,
                budgetLabel = budgetLabel,
                imageData = imageData
            ).onSuccess {
                _snackbarEvents.tryEmit("Kampanye iklan/advertorial berhasil diluncurkan!")
                onCreated()
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal membuat kampanye iklan.")
            }
            _isSubmitting.value = false
        }
    }

    fun toggleAdActive(adId: String, active: Boolean) {
        if (!requireAuthOrPrompt()) return
        viewModelScope.launch {
            repository.toggleAdActive(adId, active)
                .onSuccess { _snackbarEvents.tryEmit(if (active) "Iklan diaktifkan." else "Iklan dijeda.") }
                .onFailure { err -> _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal mengubah status iklan.") }
        }
    }

    fun recordAdImpression(adId: String) {
        if (!isSignedIn) return
        viewModelScope.launch {
            repository.incrementAdMetric(adId, "impressions")
        }
    }

    fun recordAdClick(adId: String) {
        if (!isSignedIn) return
        viewModelScope.launch {
            repository.incrementAdMetric(adId, "clicks")
        }
    }

    fun sendBreakingNotification(title: String, body: String, categoryName: String, onSent: () -> Unit = {}) {
        if (!requireAuthOrPrompt()) return
        viewModelScope.launch {
            _isSubmitting.value = true
            repository.sendBreakingNotification(title, body, categoryName)
                .onSuccess {
                    _snackbarEvents.tryEmit("Notifikasi Breaking News terkirim ke semua pembaca!")
                    onSent()
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal mengirim notifikasi.")
                }
            _isSubmitting.value = false
        }
    }

    fun updateLiveChannelInfo(channelId: String, programTitle: String, tickerText: String, streamUrl: String) {
        if (!requireAuthOrPrompt()) return
        viewModelScope.launch {
            _isSubmitting.value = true
            repository.updateLiveChannelInfo(channelId, programTitle, tickerText, streamUrl)
                .onSuccess { _snackbarEvents.tryEmit("Info siaran langsung diperbarui.") }
                .onFailure { err -> _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal memperbarui siaran.") }
            _isSubmitting.value = false
        }
    }

    fun createLiveStudioChannel(
        name: String,
        programTitle: String,
        programHost: String,
        streamUrl: String,
        tickerText: String,
        onCreated: (String) -> Unit = {}
    ) {
        if (!requireAuthOrPrompt()) return
        viewModelScope.launch {
            _isSubmitting.value = true
            repository.createLiveChannel(name, programTitle, programHost, streamUrl, tickerText)
                .onSuccess { newId ->
                    _selectedChannelId.value = newId
                    _snackbarEvents.tryEmit("Ruang Studio Multi-Kamera \"$name\" berhasil dibuat!")
                    onCreated(newId)
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal membuat studio baru.")
                }
            _isSubmitting.value = false
        }
    }

    fun registerCameraNode(
        existingCameraId: String?,
        channelId: String,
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
        audioMuted: Boolean,
        onSaved: (String) -> Unit = {}
    ) {
        if (!requireAuthOrPrompt()) return
        viewModelScope.launch {
            _isSubmitting.value = true
            repository.registerOrUpdateCameraNode(
                existingCameraId = existingCameraId,
                channelId = channelId,
                ownerName = currentUserName,
                cameraName = cameraName,
                cameraRole = cameraRole,
                deviceModel = deviceModel,
                rtmpServerUrl = rtmpServerUrl,
                streamKey = streamKey,
                playbackUrl = playbackUrl,
                lensFacing = lensFacing,
                resolution = resolution,
                bitrateKbps = bitrateKbps,
                status = status,
                audioMuted = audioMuted
            ).onSuccess { savedId ->
                _snackbarEvents.tryEmit("Kamera \"$cameraName\" terhubung ke ruang siaran!")
                onSaved(savedId)
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal menghubungkan kamera.")
            }
            _isSubmitting.value = false
        }
    }

    fun updateCameraNodeStatus(cameraId: String, status: String) {
        if (!isSignedIn) return
        viewModelScope.launch {
            repository.updateCameraNodeStatus(cameraId, status)
        }
    }

    fun switchCameraOnAir(
        channel: LiveChannel,
        targetCamera: LiveCameraNode,
        allCamerasInChannel: List<LiveCameraNode>
    ) {
        if (!requireAuthOrPrompt()) return
        viewModelScope.launch {
            repository.switchActiveBroadcastCamera(channel, targetCamera, allCamerasInChannel)
                .onSuccess {
                    _snackbarEvents.tryEmit("${targetCamera.cameraName} sekarang ON AIR!")
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal mengganti kamera aktif.")
                }
        }
    }

    fun removeCameraNode(cameraId: String) {
        if (!requireAuthOrPrompt()) return
        viewModelScope.launch {
            repository.deleteCameraNode(cameraId)
                .onSuccess { _snackbarEvents.tryEmit("Perangkat kamera dilepas dari ruang siaran.") }
                .onFailure { err -> _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal melepas kamera.") }
        }
    }

    private fun requireEditorOrAdmin(): Boolean {
        if (!isSignedIn && !isAdminLoggedIn.value) {
            _authPromptEvents.tryEmit(Unit)
            return false
        }
        return true
    }

    fun upsertEditorialBoxEntry(
        entryId: String?,
        section: String,
        roleTitle: String,
        memberName: String,
        sortOrder: Long,
        active: Boolean,
        onSaved: () -> Unit = {}
    ) {
        if (!requireEditorOrAdmin()) return
        val cleanSection = if (section == "kontak") "kontak" else "pimpinan"
        val cleanRole = roleTitle.trim()
        val cleanMember = memberName.trim()
        if (cleanRole.length < 2 || cleanMember.isEmpty()) {
            _snackbarEvents.tryEmit("Jabatan minimal 2 karakter dan nama wajib diisi.")
            return
        }
        viewModelScope.launch {
            _isSubmitting.value = true
            val currentList = (editorialBoxState.value as? UiState.Success)?.data ?: EditorialBoxDefaults.entries
            val id = entryId?.takeIf { it.isNotBlank() } ?: "ed_local_${System.currentTimeMillis()}"
            val updatedEntry = EditorialBoxEntry(
                id = id,
                createdBy = currentUserId ?: "local_admin",
                section = cleanSection,
                roleTitle = cleanRole.take(100),
                memberName = cleanMember.take(160),
                sortOrder = sortOrder.coerceIn(0L, 1000L),
                active = active
            )
            val next = if (currentList.any { it.id == id }) {
                currentList.map { if (it.id == id) updatedEntry else it }
            } else {
                currentList + updatedEntry
            }.sortedWith(compareBy<EditorialBoxEntry> { it.section }.thenBy { it.sortOrder })

            val cloudSaved = if (isSignedIn) {
                val res = repository.upsertEditorialBoxEntry(
                    entryId = entryId,
                    section = cleanSection,
                    roleTitle = cleanRole,
                    memberName = cleanMember,
                    sortOrder = sortOrder,
                    active = active
                )
                if (res.isSuccess) {
                    if (themePrefs.localEditorialBoxFlow.first() != null) {
                        themePrefs.saveLocalEditorialBox(next)
                    }
                    _snackbarEvents.tryEmit("Nama & jabatan Box Redaksi diperbarui.")
                    onSaved()
                    true
                } else {
                    false
                }
            } else {
                false
            }

            if (!cloudSaved) {
                themePrefs.saveLocalEditorialBox(next)
                _snackbarEvents.tryEmit("Nama & jabatan Box Redaksi tersimpan.")
                onSaved()
            }
            _isSubmitting.value = false
        }
    }

    fun moveEditorialBoxEntry(entry: EditorialBoxEntry, moveUp: Boolean) {
        if (!requireEditorOrAdmin()) return
        viewModelScope.launch {
            val allEntries = (editorialBoxState.value as? UiState.Success)?.data ?: EditorialBoxDefaults.entries
            val sectionList = allEntries
                .filter { it.section == entry.section }
                .sortedBy { it.sortOrder }
                .toMutableList()
            val idx = sectionList.indexOfFirst { it.id == entry.id }
            if (idx < 0) return@launch
            val targetIdx = if (moveUp) idx - 1 else idx + 1
            if (targetIdx !in sectionList.indices) return@launch

            val moved = sectionList.removeAt(idx)
            sectionList.add(targetIdx, moved)

            val reindexedSection = sectionList.mapIndexed { index, item ->
                item.copy(sortOrder = index + 1L)
            }
            val otherSections = allEntries.filter { it.section != entry.section }
            val reorderedAll = (otherSections + reindexedSection)
                .sortedWith(compareBy<EditorialBoxEntry> { it.section }.thenBy { it.sortOrder })

            val cloudMoved = if (isSignedIn && sectionList.all { it.createdBy == currentUserId || isDirectorAdmin }) {
                val updates = sectionList.mapIndexed { index, item -> item.id to (index + 1L) }
                repository.updateEditorialBoxSortOrders(updates).isSuccess
            } else {
                false
            }

            if (!cloudMoved || themePrefs.localEditorialBoxFlow.first() != null) {
                themePrefs.saveLocalEditorialBox(reorderedAll)
            }
            _snackbarEvents.tryEmit("Urutan Box Redaksi diperbarui.")
        }
    }

    fun deleteEditorialBoxEntry(entryId: String) {
        if (!requireEditorOrAdmin()) return
        viewModelScope.launch {
            val current = (editorialBoxState.value as? UiState.Success)?.data ?: EditorialBoxDefaults.entries
            val filtered = current.filterNot { it.id == entryId }
            val cloudDeleted = if (isSignedIn) {
                repository.deleteEditorialBoxEntry(entryId).isSuccess
            } else {
                false
            }
            if (!cloudDeleted || themePrefs.localEditorialBoxFlow.first() != null) {
                themePrefs.saveLocalEditorialBox(filtered)
            }
            _snackbarEvents.tryEmit("Baris Box Redaksi dihapus.")
        }
    }

    fun resetEditorialBoxToDefaults() {
        if (!requireEditorOrAdmin()) return
        viewModelScope.launch {
            if (isSignedIn) {
                repository.resetEditorialBoxDefaults()
            }
            themePrefs.clearLocalEditorialBox()
            _snackbarEvents.tryEmit("Susunan Box Redaksi dikembalikan ke bawaan.")
        }
    }

    fun upsertSimulcastTarget(
        targetId: String?,
        channelId: String,
        platform: String,
        label: String,
        rtmpServerUrl: String,
        streamKey: String,
        watchUrl: String?,
        enabled: Boolean,
        onSaved: () -> Unit = {}
    ) {
        if (!requireEditorOrAdmin()) return
        viewModelScope.launch {
            _isSubmitting.value = true
            if (isSignedIn) {
                repository.upsertSimulcastTarget(
                    targetId = targetId,
                    channelId = channelId,
                    platform = platform,
                    label = label,
                    rtmpServerUrl = rtmpServerUrl,
                    streamKey = streamKey,
                    watchUrl = watchUrl,
                    enabled = enabled
                ).onSuccess {
                    _snackbarEvents.tryEmit("Tujuan siaran $label tersimpan.")
                    onSaved()
                }.onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal menyimpan platform siaran.")
                }
            } else {
                val cleanUrl = rtmpServerUrl.trim()
                val cleanKey = streamKey.trim()
                if (cleanUrl.length < 5 || cleanKey.isEmpty()) {
                    _snackbarEvents.tryEmit("URL server RTMP dan Stream Key wajib diisi.")
                } else {
                    val existing = themePrefs.localSimulcastTargetsFlow.first()
                    val cleanPlatform = if (platform in listOf("youtube", "tiktok", "facebook", "instagram", "custom")) platform else "custom"
                    val resolvedId = targetId?.takeIf { it.isNotBlank() }
                        ?: "sim_local_${channelId}_${cleanPlatform}_${System.currentTimeMillis()}"
                    val newTarget = SimulcastTarget(
                        id = resolvedId,
                        channelId = channelId,
                        ownerId = "local_admin",
                        platform = cleanPlatform,
                        label = label.trim().ifBlank { SimulcastPlatform.fromKey(cleanPlatform)?.displayName ?: "Platform RTMP" }.take(80),
                        rtmpServerUrl = cleanUrl.take(500),
                        streamKey = cleanKey.take(240),
                        watchUrl = watchUrl?.trim()?.takeIf { it.isNotBlank() }?.take(500),
                        enabled = enabled
                    )
                    val next = if (existing.any { it.id == resolvedId }) {
                        existing.map { if (it.id == resolvedId) newTarget else it }
                    } else {
                        existing + newTarget
                    }
                    themePrefs.saveLocalSimulcastTargets(next)
                    _snackbarEvents.tryEmit("Tujuan siaran ${newTarget.label} tersimpan di perangkat.")
                    onSaved()
                }
            }
            _isSubmitting.value = false
        }
    }

    fun toggleSimulcastTarget(targetId: String, enabled: Boolean) {
        if (!requireEditorOrAdmin()) return
        viewModelScope.launch {
            if (isSignedIn) {
                repository.toggleSimulcastTargetEnabled(targetId, enabled)
                    .onFailure { err ->
                        _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal mengubah status platform.")
                    }
            } else {
                val existing = themePrefs.localSimulcastTargetsFlow.first()
                themePrefs.saveLocalSimulcastTargets(
                    existing.map { if (it.id == targetId) it.copy(enabled = enabled) else it }
                )
            }
        }
    }

    fun deleteSimulcastTarget(targetId: String) {
        if (!requireEditorOrAdmin()) return
        viewModelScope.launch {
            if (isSignedIn) {
                repository.deleteSimulcastTarget(targetId)
                    .onSuccess { _snackbarEvents.tryEmit("Tujuan platform dihapus.") }
                    .onFailure { err -> _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal menghapus platform.") }
            } else {
                val existing = themePrefs.localSimulcastTargetsFlow.first()
                themePrefs.saveLocalSimulcastTargets(existing.filterNot { it.id == targetId })
                _snackbarEvents.tryEmit("Tujuan platform dihapus.")
            }
        }
    }

    fun updateLiveChannelSimulcastLinks(
        channelId: String,
        youtubeLiveUrl: String?,
        tiktokLiveUrl: String?,
        facebookLiveUrl: String?,
        instagramLiveUrl: String?,
        onSaved: () -> Unit = {}
    ) {
        if (!requireAuthOrPrompt()) return
        viewModelScope.launch {
            _isSubmitting.value = true
            repository.updateLiveChannelSimulcastLinks(
                channelId = channelId,
                youtubeLiveUrl = youtubeLiveUrl,
                tiktokLiveUrl = tiktokLiveUrl,
                facebookLiveUrl = facebookLiveUrl,
                instagramLiveUrl = instagramLiveUrl
            ).onSuccess {
                _snackbarEvents.tryEmit("Tautan siaran gabungan (YouTube, TikTok, Facebook, Instagram) diperbarui.")
                onSaved()
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal menyimpan tautan siaran gabungan.")
            }
            _isSubmitting.value = false
        }
    }
}
