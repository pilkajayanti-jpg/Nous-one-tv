package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.model.ThemeMode
import com.example.data.model.UiState
import com.example.data.repository.NousOneRepository
import com.example.data.repository.ThemePreferencesRepository
import com.example.ui.components.NousOneTopAppBar
import com.example.ui.screens.AnalyticsDashboardScreen
import com.example.ui.screens.ArticleDetailScreen
import com.example.ui.screens.CategoriesScreen
import com.example.ui.screens.EditorialBoxTab
import com.example.ui.screens.GoogleSignInDialog
import com.example.ui.screens.HomeNewsScreen
import com.example.ui.screens.LiveStreamScreen
import com.example.ui.screens.NotificationsBottomSheet
import com.example.ui.screens.ProfileSettingsDialog
import com.example.ui.screens.StudioRedaksiScreen
import com.example.ui.theme.BroadcastElectricCyan
import com.example.ui.theme.BroadcastNavy
import com.example.ui.theme.NousOneTvTheme
import com.example.ui.viewmodel.NousOneViewModel
import com.example.util.NotificationHelper
import com.example.util.attemptAutoSignIn
import com.example.util.signOut
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val pendingDeepLinkUri = MutableStateFlow<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationHelper.ensureChannel(this)
        pendingDeepLinkUri.value = intent?.data
        setContent {
            val themePrefs = remember(applicationContext) {
                ThemePreferencesRepository(applicationContext)
            }
            val themeMode by themePrefs.themeModeFlow.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val isDark = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            NousOneTvTheme(darkTheme = isDark) {
                AppNavigation(
                    themePrefs = themePrefs,
                    deepLinkUriFlow = pendingDeepLinkUri.asStateFlow(),
                    onClearDeepLink = { pendingDeepLinkUri.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingDeepLinkUri.value = intent.data
    }
}

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

private enum class MainDestination(
    val label: String,
    val icon: ImageVector,
    val tag: String
) {
    HOME("Beranda", Icons.Default.Newspaper, "nav_home"),
    LIVE("Live TV", Icons.Default.LiveTv, "nav_live"),
    CATEGORIES("Kategori", Icons.Default.Category, "nav_categories"),
    EDITORIAL_BOX("Redaksi", Icons.Default.Info, "nav_editorial_box"),
    STUDIO("Terbitkan", Icons.Default.Create, "nav_studio"),
    ANALYTICS("Statistik", Icons.Default.Analytics, "nav_analytics")
}

@Composable
fun AppNavigation(
    themePrefs: ThemePreferencesRepository,
    deepLinkUriFlow: StateFlow<Uri?>,
    onClearDeepLink: () -> Unit,
    auth: FirebaseAuth = Firebase.auth
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val sessionKey = user?.uid ?: "guest"
    key(sessionKey) {
        val viewModel: NousOneViewModel = viewModel(
            key = sessionKey,
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY])
                    val dbId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(dbId)
                    NousOneViewModel(
                        repository = NousOneRepository(db),
                        themePrefs = themePrefs,
                        currentUserId = user?.uid,
                        currentUserName = user?.displayName ?: "Pembaca Nous One",
                        currentUserEmail = user?.email ?: "",
                        currentUserPhotoUrl = user?.photoUrl?.toString(),
                        isDirectorAdmin = user?.email.equals("pilkajayanti@gmail.com", ignoreCase = true) &&
                            user?.isEmailVerified == true
                    )
                }
            }
        )
        MainNousOneShell(
            viewModel = viewModel,
            deepLinkUriFlow = deepLinkUriFlow,
            onClearDeepLink = onClearDeepLink
        )
    }
}

@Composable
private fun MainNousOneShell(
    viewModel: NousOneViewModel,
    deepLinkUriFlow: StateFlow<Uri?>,
    onClearDeepLink: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val articlesState by viewModel.articlesState.collectAsStateWithLifecycle()
    val myArticlesState by viewModel.myArticlesState.collectAsStateWithLifecycle()
    val categoriesState by viewModel.categoriesState.collectAsStateWithLifecycle()
    val myCategoriesState by viewModel.myCategoriesState.collectAsStateWithLifecycle()
    val liveChannelsState by viewModel.liveChannelsState.collectAsStateWithLifecycle()
    val liveCamerasState by viewModel.liveCamerasState.collectAsStateWithLifecycle()
    val simulcastTargetsState by viewModel.simulcastTargetsState.collectAsStateWithLifecycle()
    val editorialBoxState by viewModel.editorialBoxState.collectAsStateWithLifecycle()
    val activeAdsState by viewModel.activeAdsState.collectAsStateWithLifecycle()
    val myAdsState by viewModel.myAdsState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val moderationCommentsState by viewModel.moderationCommentsState.collectAsStateWithLifecycle()
    val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val bookmarksState by viewModel.bookmarksState.collectAsStateWithLifecycle()
    val selectedArticleCommentsState by viewModel.selectedArticleCommentsState.collectAsStateWithLifecycle()

    val selectedCategoryId by viewModel.selectedCategoryId.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val showBookmarksOnly by viewModel.showBookmarksOnly.collectAsStateWithLifecycle()
    val selectedArticleId by viewModel.selectedArticleId.collectAsStateWithLifecycle()
    val selectedChannelId by viewModel.selectedChannelId.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val pushAlertsEnabled by viewModel.pushAlertsEnabled.collectAsStateWithLifecycle()
    val lastNotifiedId by viewModel.lastNotifiedId.collectAsStateWithLifecycle()
    val isAdminLoggedIn by viewModel.isAdminLoggedIn.collectAsStateWithLifecycle()
    val adminUsername by viewModel.adminUsername.collectAsStateWithLifecycle()
    val isAdminAuthenticating by viewModel.isAdminAuthenticating.collectAsStateWithLifecycle()

    var currentDestination by remember { mutableStateOf(MainDestination.HOME) }
    var studioOpenEditorSignal by remember { mutableIntStateOf(0) }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var showSignInDialog by remember { mutableStateOf(false) }
    var signInDialogStartAdminTab by remember { mutableStateOf(true) }

    val incomingDeepLink by deepLinkUriFlow.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.authPromptEvents.collectLatest {
            signInDialogStartAdminTab = !isAdminLoggedIn
            showSignInDialog = true
        }
    }

    val destinations = remember(viewModel.isSignedIn, isAdminLoggedIn) {
        if (viewModel.isSignedIn || isAdminLoggedIn) {
            listOf(
                MainDestination.HOME,
                MainDestination.LIVE,
                MainDestination.STUDIO,
                MainDestination.EDITORIAL_BOX,
                MainDestination.ANALYTICS
            )
        } else {
            listOf(
                MainDestination.HOME,
                MainDestination.LIVE,
                MainDestination.STUDIO,
                MainDestination.CATEGORIES,
                MainDestination.EDITORIAL_BOX
            )
        }
    }

    LaunchedEffect(incomingDeepLink) {
        val uri = incomingDeepLink ?: return@LaunchedEffect
        val articleParam = uri.getQueryParameter("artikel")
            ?: uri.pathSegments.dropWhile { it != "artikel" }.getOrNull(1)
            ?: if (uri.host == "artikel") uri.pathSegments.firstOrNull() else null
        val liveParam = uri.getQueryParameter("live")
            ?: uri.pathSegments.dropWhile { it != "live" }.getOrNull(1)
            ?: if (uri.host == "live") uri.pathSegments.firstOrNull() else null

        if (!articleParam.isNullOrBlank()) {
            viewModel.openArticle(articleParam)
            onClearDeepLink()
        } else if (!liveParam.isNullOrBlank()) {
            viewModel.closeArticle()
            viewModel.selectLiveChannel(liveParam)
            currentDestination = MainDestination.LIVE
            onClearDeepLink()
        }
    }

    // Trigger real local Android push notification when a brand-new breaking alert arrives
    val latestNotif = (notificationsState as? UiState.Success)?.data?.firstOrNull()
    LaunchedEffect(latestNotif?.id, pushAlertsEnabled) {
        if (pushAlertsEnabled && latestNotif != null && latestNotif.id != lastNotifiedId) {
            NotificationHelper.showBreakingNewsNotification(
                context = context,
                notificationId = latestNotif.id.hashCode(),
                title = latestNotif.title,
                body = latestNotif.body,
                category = latestNotif.categoryName
            )
            viewModel.markNotificationDisplayed(latestNotif.id)
        }
    }

    val allArticles = (articlesState as? UiState.Success)?.data ?: emptyList()
    val myArticles = (myArticlesState as? UiState.Success)?.data ?: emptyList()
    val activeArticle = remember(allArticles, myArticles, selectedArticleId) {
        selectedArticleId?.let { id ->
            allArticles.firstOrNull { it.id == id } ?: myArticles.firstOrNull { it.id == id }
        }
    }
    val activeAds = (activeAdsState as? UiState.Success)?.data ?: emptyList()
    val bookmarks = (bookmarksState as? UiState.Success)?.data ?: emptyList()
    val unreadNotificationsCount = (notificationsState as? UiState.Success)?.data?.size ?: 0

    if (activeArticle != null) {
        ArticleDetailScreen(
            article = activeArticle,
            commentsState = selectedArticleCommentsState,
            activeAds = activeAds,
            isBookmarked = bookmarks.any { it.articleId == activeArticle.id },
            isSubmittingComment = isSubmitting,
            isSignedIn = viewModel.isSignedIn,
            onRequireSignIn = { viewModel.requestSignInPrompt() },
            onBack = { viewModel.closeArticle() },
            onLike = { viewModel.likeArticle(activeArticle.id) },
            onToggleBookmark = {
                viewModel.toggleBookmark(
                    activeArticle,
                    bookmarks.any { it.articleId == activeArticle.id }
                )
            },
            onShare = { viewModel.recordShare(activeArticle.id) },
            onCopyLink = { _, _ -> },
            onVideoPlaybackStarted = { viewModel.recordVideoPlay(activeArticle.id) },
            onSubmitComment = { text, clear -> viewModel.submitComment(activeArticle, text, clear) },
            onFlagComment = { commentId -> viewModel.flagComment(commentId) },
            onAdImpression = { adId -> viewModel.recordAdImpression(adId) },
            onAdClick = { ad -> viewModel.recordAdClick(ad.id) }
        )
    } else {
        val activeDestination = if (currentDestination in destinations) {
            currentDestination
        } else {
            destinations.first()
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isCompactWidth = maxWidth < 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                floatingActionButton = {
                    if (activeDestination == MainDestination.HOME) {
                        ExtendedFloatingActionButton(
                            onClick = {
                                studioOpenEditorSignal++
                                currentDestination = MainDestination.STUDIO
                            },
                            icon = { Icon(Icons.Default.Edit, contentDescription = null) },
                            text = { Text("Tulis Berita") },
                            containerColor = BroadcastElectricCyan,
                            contentColor = BroadcastNavy,
                            modifier = Modifier.testTag("home_publish_fab")
                        )
                    }
                },
                topBar = {
                    NousOneTopAppBar(
                        unreadNotifications = unreadNotificationsCount,
                        isSignedIn = viewModel.isSignedIn,
                        isAdminLoggedIn = isAdminLoggedIn,
                        onNotificationsClick = { showNotificationsSheet = true },
                        onLiveQuickClick = {
                            currentDestination = MainDestination.LIVE
                        },
                        onProfileClick = {
                            if (viewModel.isSignedIn || isAdminLoggedIn) {
                                showProfileDialog = true
                            } else {
                                signInDialogStartAdminTab = true
                                showSignInDialog = true
                            }
                        }
                    )
                },
                bottomBar = {
                    if (isCompactWidth) {
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            destinations.forEach { dest ->
                                NavigationBarItem(
                                    selected = activeDestination == dest,
                                    onClick = { currentDestination = dest },
                                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                                    label = { Text(dest.label, maxLines = 1) },
                                    modifier = Modifier.testTag(dest.tag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (!isCompactWidth) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            destinations.forEach { dest ->
                                NavigationRailItem(
                                    selected = activeDestination == dest,
                                    onClick = { currentDestination = dest },
                                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag(dest.tag)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (activeDestination) {
                            MainDestination.HOME -> HomeNewsScreen(
                                articlesState = articlesState,
                                categoriesState = categoriesState,
                                adsState = activeAdsState,
                                channelsState = liveChannelsState,
                                bookmarksState = bookmarksState,
                                selectedCategoryId = selectedCategoryId,
                                searchQuery = searchQuery,
                                showBookmarksOnly = showBookmarksOnly,
                                isSignedIn = viewModel.isSignedIn,
                                onSelectCategory = viewModel::selectCategory,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onToggleBookmarksOnly = viewModel::toggleBookmarksFilter,
                                onOpenArticle = { art -> viewModel.openArticle(art.id) },
                                onToggleBookmark = viewModel::toggleBookmark,
                                onShareArticle = { art -> viewModel.recordShare(art.id) },
                                onCopyArticleLink = {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Tautan berita berhasil disalin!")
                                    }
                                },
                                onAdImpression = viewModel::recordAdImpression,
                                onAdClick = { ad -> viewModel.recordAdClick(ad.id) },
                                onOpenLiveTab = {
                                    currentDestination = MainDestination.LIVE
                                }
                            )

                            MainDestination.LIVE -> LiveStreamScreen(
                                channelsState = liveChannelsState,
                                camerasState = liveCamerasState,
                                simulcastTargetsState = simulcastTargetsState,
                                selectedChannelId = selectedChannelId,
                                activeAds = activeAds,
                                currentUserId = viewModel.currentUserId ?: "",
                                isDirectorAdmin = viewModel.isDirectorAdmin,
                                isAdminLoggedIn = isAdminLoggedIn,
                                isSignedIn = viewModel.isSignedIn,
                                onRequireSignIn = { viewModel.requestSignInPrompt() },
                                onSelectChannel = viewModel::selectLiveChannel,
                                onUpdateChannel = viewModel::updateLiveChannelInfo,
                                onCreateStudioChannel = { name, prog, host, url, ticker ->
                                    viewModel.createLiveStudioChannel(name, prog, host, url, ticker)
                                },
                                onRegisterCamera = viewModel::registerCameraNode,
                                onUpdateCameraStatus = viewModel::updateCameraNodeStatus,
                                onSwitchCameraOnAir = viewModel::switchCameraOnAir,
                                onRemoveCamera = viewModel::removeCameraNode,
                                onUpsertSimulcastTarget = viewModel::upsertSimulcastTarget,
                                onToggleSimulcastTarget = viewModel::toggleSimulcastTarget,
                                onDeleteSimulcastTarget = viewModel::deleteSimulcastTarget,
                                onUpdateChannelSimulcastLinks = viewModel::updateLiveChannelSimulcastLinks,
                                onAdImpression = viewModel::recordAdImpression,
                                onAdClick = { ad -> viewModel.recordAdClick(ad.id) },
                                onLivePlaybackStarted = { channelId -> viewModel.recordLiveWatch(channelId) },
                                onCopyLiveLink = {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Link siaran langsung berhasil disalin!")
                                    }
                                }
                            )

                            MainDestination.CATEGORIES -> CategoriesScreen(
                                categoriesState = categoriesState,
                                myCategoriesState = myCategoriesState,
                                articlesState = articlesState,
                                currentUserId = viewModel.currentUserId,
                                isSignedIn = viewModel.isSignedIn,
                                isAdminLoggedIn = isAdminLoggedIn,
                                onRequireSignIn = { viewModel.requestSignInPrompt() },
                                onSelectCategoryToRead = { catId ->
                                    viewModel.selectCategory(catId)
                                    currentDestination = MainDestination.HOME
                                },
                                onCreateCategory = viewModel::createCategory,
                                onToggleCategoryActive = viewModel::toggleCategoryActive,
                                onDeleteCategory = viewModel::deleteCategory
                            )

                            MainDestination.EDITORIAL_BOX -> EditorialBoxTab(
                                editorialBoxState = editorialBoxState,
                                isSignedIn = viewModel.isSignedIn,
                                isAdminLoggedIn = isAdminLoggedIn,
                                adminUsername = adminUsername,
                                isSubmitting = isSubmitting,
                                onOpenAdminLogin = {
                                    signInDialogStartAdminTab = true
                                    showSignInDialog = true
                                },
                                onUpsertEntry = viewModel::upsertEditorialBoxEntry,
                                onMoveEntry = viewModel::moveEditorialBoxEntry,
                                onDeleteEntry = viewModel::deleteEditorialBoxEntry,
                                onResetDefaults = viewModel::resetEditorialBoxToDefaults
                            )

                            MainDestination.STUDIO -> StudioRedaksiScreen(
                                categoriesState = categoriesState,
                                myCategoriesState = myCategoriesState,
                                myArticlesState = myArticlesState,
                                publishedArticlesState = articlesState,
                                moderationCommentsState = moderationCommentsState,
                                myAdsState = myAdsState,
                                editorialBoxState = editorialBoxState,
                                currentUserId = viewModel.currentUserId,
                                isSubmitting = isSubmitting,
                                isSignedIn = viewModel.isSignedIn,
                                isAdminLoggedIn = isAdminLoggedIn,
                                adminUsername = adminUsername,
                                openEditorSignal = studioOpenEditorSignal,
                                onRequireSignIn = { viewModel.requestSignInPrompt() },
                                onSelectCategoryToRead = { catId ->
                                    viewModel.selectCategory(catId)
                                    currentDestination = MainDestination.HOME
                                },
                                onCreateCategory = viewModel::createCategory,
                                onToggleCategoryActive = viewModel::toggleCategoryActive,
                                onDeleteCategory = viewModel::deleteCategory,
                                onPublishArticle = viewModel::publishArticle,
                                onUpdateArticle = viewModel::updateArticle,
                                onUpdateArticleStatus = viewModel::updateArticleStatus,
                                onDeleteArticle = viewModel::deleteArticle,
                                onOpenArticlePreview = { art -> viewModel.openArticle(art.id) },
                                onCopyArticleLink = {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Tautan berita berhasil disalin!")
                                    }
                                },
                                onModerateComment = viewModel::moderateComment,
                                onDeleteComment = viewModel::deleteComment,
                                onCreateAdCampaign = viewModel::createAdCampaign,
                                onToggleAdActive = viewModel::toggleAdActive,
                                onUpsertEditorialBoxEntry = viewModel::upsertEditorialBoxEntry,
                                onMoveEditorialBoxEntry = viewModel::moveEditorialBoxEntry,
                                onDeleteEditorialBoxEntry = viewModel::deleteEditorialBoxEntry,
                                onResetEditorialBoxDefaults = viewModel::resetEditorialBoxToDefaults
                            )

                            MainDestination.ANALYTICS -> AnalyticsDashboardScreen(
                                articlesState = articlesState,
                                adsState = activeAdsState,
                                channelsState = liveChannelsState
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNotificationsSheet) {
        NotificationsBottomSheet(
            notificationsState = notificationsState,
            isSignedIn = viewModel.isSignedIn,
            isAdminLoggedIn = isAdminLoggedIn,
            onRequireSignIn = {
                showNotificationsSheet = false
                viewModel.requestSignInPrompt()
            },
            onDismiss = { showNotificationsSheet = false },
            onSendBreakingNotification = viewModel::sendBreakingNotification,
            onOpenArticleById = { artId -> viewModel.openArticle(artId) }
        )
    }

    if (showProfileDialog && (viewModel.isSignedIn || isAdminLoggedIn)) {
        ProfileSettingsDialog(
            displayName = viewModel.currentUserName,
            email = viewModel.currentUserEmail,
            userProfileState = userProfileState,
            themeMode = themeMode,
            pushAlertsEnabled = pushAlertsEnabled,
            bookmarksCount = bookmarks.size,
            isGoogleSignedIn = viewModel.isSignedIn,
            isAdminLoggedIn = isAdminLoggedIn,
            adminUsername = adminUsername,
            isAdminAuthenticating = isAdminAuthenticating,
            onOpenAdminLogin = {
                showProfileDialog = false
                signInDialogStartAdminTab = true
                showSignInDialog = true
            },
            onLogoutAdmin = {
                showProfileDialog = false
                viewModel.logoutAdmin()
            },
            onChangeAdminPassword = viewModel::changeAdminPassword,
            onGoogleConnectClick = {
                showProfileDialog = false
                signInDialogStartAdminTab = false
                showSignInDialog = true
            },
            onThemeModeChange = viewModel::setThemeMode,
            onPushAlertsChange = viewModel::setPushAlertsEnabled,
            onSignOut = {
                showProfileDialog = false
                signOut(credentialManager, scope)
            },
            onDismiss = { showProfileDialog = false }
        )
    }

    if (showSignInDialog) {
        GoogleSignInDialog(
            themeMode = themeMode,
            isAdminAuthenticating = isAdminAuthenticating,
            initialAdminTab = signInDialogStartAdminTab,
            onThemeModeChange = viewModel::setThemeMode,
            onAdminLogin = viewModel::loginAdmin,
            onAuthSuccess = { showSignInDialog = false },
            onDismiss = { showSignInDialog = false }
        )
    }
}
