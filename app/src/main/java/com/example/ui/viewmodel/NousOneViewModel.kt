package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AdCampaign
import com.example.data.model.Article
import com.example.data.model.Bookmark
import com.example.data.model.Category
import com.example.data.model.Comment
import com.example.data.model.LiveChannel
import com.example.data.model.NewsNotification
import com.example.data.model.ThemeMode
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.NousOneRepository
import com.example.data.repository.ThemePreferencesRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class NousOneViewModel(
    private val repository: NousOneRepository,
    private val themePrefs: ThemePreferencesRepository,
    val currentUserId: String?,
    val currentUserName: String,
    val currentUserEmail: String,
    val currentUserPhotoUrl: String?
) : ViewModel() {

    val isSignedIn: Boolean get() = !currentUserId.isNullOrBlank()

    private companion object {
        const val TAG = "NousOneVM"
        const val STOP_TIMEOUT_MS = 5000L
    }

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

    val articlesState: StateFlow<UiState<List<Article>>> =
        repository.observePublishedArticles().toUiStateFlow("Gagal memuat artikel berita")

    val myArticlesState: StateFlow<UiState<List<Article>>> =
        repository.observeMyArticles(currentUserId).toUiStateFlow("Gagal memuat daftar pos redaksi")

    val categoriesState: StateFlow<UiState<List<Category>>> =
        repository.observeCategories().toUiStateFlow("Gagal memuat kategori")

    val myCategoriesState: StateFlow<UiState<List<Category>>> =
        repository.observeMyCategories(currentUserId).toUiStateFlow("Gagal memuat kategori saya")

    val liveChannelsState: StateFlow<UiState<List<LiveChannel>>> =
        repository.observeLiveChannels().toUiStateFlow("Gagal memuat kanal siaran langsung")

    val activeAdsState: StateFlow<UiState<List<AdCampaign>>> =
        repository.observeActiveAds().toUiStateFlow("Gagal memuat iklan")

    val myAdsState: StateFlow<UiState<List<AdCampaign>>> =
        repository.observeMyAds(currentUserId).toUiStateFlow("Gagal memuat kampanye iklan")

    val notificationsState: StateFlow<UiState<List<NewsNotification>>> =
        repository.observeNotifications().toUiStateFlow("Gagal memuat notifikasi")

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
        if (isSignedIn) {
            viewModelScope.launch {
                repository.incrementArticleMetric(articleId, "viewsCount")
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
        onPublished: () -> Unit
    ) {
        if (!requireAuthOrPrompt()) return
        viewModelScope.launch {
            _isSubmitting.value = true
            repository.publishArticle(
                authorName = currentUserName,
                title = title,
                summary = summary,
                content = content,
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
                val msg = if (status == "draft") {
                    "Artikel disimpan sebagai draf di dasbor redaksi."
                } else {
                    "Artikel berhasil diterbitkan ke portal Nous One TV!"
                }
                _snackbarEvents.tryEmit(msg)
                onPublished()
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal menerbitkan artikel.")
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
        onUpdated: () -> Unit
    ) {
        if (!requireAuthOrPrompt()) return
        viewModelScope.launch {
            _isSubmitting.value = true
            repository.updateArticle(
                articleId = articleId,
                authorName = currentUserName,
                title = title,
                summary = summary,
                content = content,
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
                _snackbarEvents.tryEmit("Pos berita berhasil diperbarui.")
                onUpdated()
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Gagal memperbarui pos.")
            }
            _isSubmitting.value = false
        }
    }

    fun updateArticleStatus(articleId: String, status: String) {
        if (!requireAuthOrPrompt()) return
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
        if (!requireAuthOrPrompt()) return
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
}
