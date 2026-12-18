package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.example.data.model.AdCampaign
import com.example.data.model.Article
import com.example.data.model.Comment
import com.example.data.model.UiState
import com.example.ui.components.ArticleMediaImage
import com.example.ui.components.ResponsiveNativeAdCard
import com.example.ui.theme.BroadcastElectricCyan
import com.example.ui.theme.BroadcastLiveRed
import com.example.ui.theme.BroadcastNavy
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.VerifiedEmerald
import com.example.util.PrintHelper
import com.example.util.ShareHelper
import com.example.util.VideoStreamHelper

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArticleDetailScreen(
    article: Article,
    commentsState: UiState<List<Comment>>,
    activeAds: List<AdCampaign>,
    isBookmarked: Boolean,
    isSubmittingComment: Boolean,
    isSignedIn: Boolean,
    onRequireSignIn: () -> Unit,
    onBack: () -> Unit,
    onLike: () -> Unit,
    onToggleBookmark: () -> Unit,
    onShare: () -> Unit,
    onCopyLink: (String, String) -> Unit,
    onVideoPlaybackStarted: () -> Unit = {},
    onSubmitComment: (String, () -> Unit) -> Unit,
    onFlagComment: (String) -> Unit,
    onAdImpression: (String) -> Unit,
    onAdClick: (AdCampaign) -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var commentDraft by remember { mutableStateOf("") }
    val hasVideo = !article.videoStreamUrl.isNullOrBlank()
    var showVideoPlayer by remember(article.id) { mutableStateOf(hasVideo) }
    val bannerAd = activeAds.firstOrNull()

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = article.categoryName,
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("article_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                },
                actions = {
                    if (isSignedIn) {
                        IconButton(
                            onClick = onToggleBookmark,
                            modifier = Modifier.testTag("detail_bookmark_button")
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = "Simpan Artikel"
                            )
                        }
                    } else {
                        IconButton(
                            onClick = {
                                val url = ShareHelper.buildArticleLink(article.id)
                                ShareHelper.copyLinkToClipboard(context, article.title, url)
                                onCopyLink(article.title, url)
                                scope.launch {
                                    snackbarHostState.showSnackbar("Tautan berita berhasil disalin!")
                                }
                            },
                            modifier = Modifier.testTag("detail_copy_link_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Link,
                                contentDescription = "Salin Tautan Artikel"
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            PrintHelper.printArticle(context, article) { result ->
                                result.onFailure { err ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(err.localizedMessage ?: "Gagal mencetak berita.")
                                    }
                                }
                            }
                        },
                        modifier = Modifier.testTag("detail_print_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Print,
                            contentDescription = "Cetak Berita"
                        )
                    }
                    IconButton(
                        onClick = {
                            ShareHelper.shareArticle(context, article) { onShare() }
                        },
                        modifier = Modifier.testTag("detail_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Bagikan ke Media Sosial"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (article.articleType == "advertorial") EditorialGold else MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = if (article.articleType == "advertorial") "ADVERTORIAL BERBAYAR" else article.categoryName.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (article.articleType == "advertorial") BroadcastNavy else MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                    if (hasVideo) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = BroadcastLiveRed
                        ) {
                            Text(
                                text = "VIDEO BERITA",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${article.readMinutes} mnt baca",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                Text(
                    text = article.title,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Oleh ${article.authorName}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Diterbitkan ${ShareHelper.formatTimestamp(article.createdAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = ShareHelper.formatCompactNumber(article.viewsCount),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            if (hasVideo) {
                val videoUrl = article.videoStreamUrl ?: ""
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = showVideoPlayer,
                            onClick = { showVideoPlayer = true },
                            label = { Text("Tonton Video") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.PlayCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BroadcastLiveRed,
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White
                            ),
                            modifier = Modifier.testTag("toggle_watch_video_chip")
                        )
                        FilterChip(
                            selected = !showVideoPlayer,
                            onClick = { showVideoPlayer = false },
                            label = { Text("Foto Liputan") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Image,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.testTag("toggle_article_photo_chip")
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        IconButton(
                            onClick = {
                                ShareHelper.shareVideoLink(
                                    context = context,
                                    title = article.title,
                                    videoUrl = videoUrl,
                                    articleId = article.id,
                                    onShared = onShare
                                )
                            },
                            modifier = Modifier.testTag("share_video_link_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Bagikan Link Video",
                                tint = BroadcastElectricCyan
                            )
                        }
                    }
                }
            }

            item {
                val videoUrl = article.videoStreamUrl
                if (showVideoPlayer && !videoUrl.isNullOrBlank()) {
                    ArticleVideoPlayer(
                        streamUrl = videoUrl,
                        onPlaybackStarted = onVideoPlaybackStarted,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(16.dp))
                            .testTag("article_video_player")
                    )
                } else {
                    ArticleMediaImage(
                        imageData = article.imageData,
                        categoryName = article.categoryName,
                        articleType = article.articleType,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                ) {
                    Text(
                        text = article.summary,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            item {
                Text(
                    text = article.content,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (article.articleType == "advertorial" && !article.sponsorName.isNullOrBlank()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "DISPOSORI OLEH ${article.sponsorName.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Artikel advertorial resmi bekerja sama dengan ${article.sponsorName}.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            if (!article.sponsorCtaUrl.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = { ShareHelper.openExternalUrl(context, article.sponsorCtaUrl) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = EditorialGold,
                                        contentColor = Color(0xFF1E1B18)
                                    )
                                ) {
                                    Text("Kunjungi Situs Sponsor")
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (isSignedIn) {
                            OutlinedButton(
                                onClick = onLike,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("like_article_button")
                            ) {
                                Icon(Icons.Default.ThumbUp, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Suka (${article.likesCount})")
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    val url = ShareHelper.buildArticleLink(article.id)
                                    ShareHelper.copyLinkToClipboard(context, article.title, url)
                                    onCopyLink("Tautan berita", url)
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Tautan berita berhasil disalin!")
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("copy_article_link_button")
                            ) {
                                Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Salin Link")
                            }
                        }
                        Button(
                            onClick = {
                                ShareHelper.shareArticle(context, article) { onShare() }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("share_social_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BroadcastElectricCyan,
                                contentColor = BroadcastNavy
                            )
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Bagikan Link")
                        }
                    }

                    val videoUrl = article.videoStreamUrl
                    if (!videoUrl.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = {
                                ShareHelper.shareVideoLink(
                                    context = context,
                                    title = article.title,
                                    videoUrl = videoUrl,
                                    articleId = article.id,
                                    onShared = onShare
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("share_video_bottom_button")
                        ) {
                            Icon(Icons.Default.PlayCircle, contentDescription = null, tint = BroadcastLiveRed, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Bagikan Link Video Berita")
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            PrintHelper.printArticle(context, article) { result ->
                                result.onFailure { err ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(err.localizedMessage ?: "Gagal mencetak berita.")
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("print_article_button")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cetak Berita / Simpan PDF")
                    }
                }
            }

            if (bannerAd != null) {
                item {
                    LaunchedEffect(bannerAd.id) { onAdImpression(bannerAd.id) }
                    ResponsiveNativeAdCard(
                        ad = bannerAd,
                        onAdClick = {
                            onAdClick(bannerAd)
                            ShareHelper.openExternalUrl(context, bannerAd.targetUrl)
                        }
                    )
                }
            }

            item {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = "Diskusi & Komentar Pembaca (Termoderasi)",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))

                if (isSignedIn) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = commentDraft,
                            onValueChange = { commentDraft = it },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("comment_input"),
                            placeholder = { Text("Tulis komentar Anda...") },
                            maxLines = 3,
                            shape = RoundedCornerShape(14.dp)
                        )
                        Button(
                            onClick = {
                                onSubmitComment(commentDraft) { commentDraft = "" }
                            },
                            enabled = commentDraft.isNotBlank() && !isSubmittingComment,
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("submit_comment_button")
                        ) {
                            if (isSubmittingComment) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Kirim Komentar")
                            }
                        }
                    }
                } else {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Ingin berdiskusi atau menyimpan berita?",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Masuk gratis dengan Akun Google untuk menulis komentar.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = onRequireSignIn,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BroadcastElectricCyan,
                                    contentColor = BroadcastNavy
                                ),
                                modifier = Modifier.testTag("comment_signin_prompt_button")
                            ) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Masuk")
                            }
                        }
                    }
                }
            }

            when (commentsState) {
                is UiState.Loading -> {
                    item {
                        CircularProgressIndicator(modifier = Modifier.padding(8.dp))
                    }
                }
                is UiState.Error -> {
                    item {
                        Text(
                            text = commentsState.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                is UiState.Success -> {
                    val comments = commentsState.data
                    if (comments.isEmpty()) {
                        item {
                            Text(
                                text = "Belum ada komentar yang tampil. Jadilah pembaca pertama yang berdiskusi!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        items(comments, key = { it.id }) { comment ->
                            CommentCard(
                                comment = comment,
                                onFlag = { onFlagComment(comment.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun ArticleVideoPlayer(
    streamUrl: String,
    onPlaybackStarted: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isPlaying by remember(streamUrl) { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var reportedPlaybackForUrl by remember(streamUrl) { mutableStateOf(false) }

    val initialUrl = remember(streamUrl) {
        VideoStreamHelper.resolvePlayableUrl(streamUrl)
            .ifBlank { VideoStreamHelper.FALLBACK_STREAM_URL }
    }
    var currentStreamUrl by remember(initialUrl) { mutableStateOf(initialUrl) }
    var attemptedFallback by remember(initialUrl) { mutableStateOf(false) }
    var playbackError by remember(initialUrl) { mutableStateOf<String?>(null) }

    val exoPlayer = remember(context) {
        VideoStreamHelper.buildResilientExoPlayer(
            context = context,
            repeatMode = Player.REPEAT_MODE_ONE,
            playWhenReady = true
        )
    }

    DisposableEffect(exoPlayer, initialUrl) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                if (!attemptedFallback && currentStreamUrl != VideoStreamHelper.FALLBACK_STREAM_URL) {
                    attemptedFallback = true
                    currentStreamUrl = VideoStreamHelper.FALLBACK_STREAM_URL
                } else {
                    playbackError = "Video berita gagal dimuat."
                    isPlaying = false
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    playbackError = null
                    if (exoPlayer.playWhenReady && !reportedPlaybackForUrl) {
                        reportedPlaybackForUrl = true
                        onPlaybackStarted()
                    }
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (playing && !reportedPlaybackForUrl) {
                    reportedPlaybackForUrl = true
                    onPlaybackStarted()
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
        }
    }

    LaunchedEffect(currentStreamUrl) {
        playbackError = null
        exoPlayer.setMediaItem(MediaItem.fromUri(currentStreamUrl))
        exoPlayer.prepare()
        exoPlayer.play()
        isPlaying = true
    }

    LaunchedEffect(isMuted) {
        exoPlayer.volume = if (isMuted) 0f else 1f
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            exoPlayer.release()
        }
    }

    Box(
        modifier = modifier.background(Color.Black)
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = true
                }
            },
            update = { view ->
                view.player = exoPlayer
            },
            modifier = Modifier.fillMaxSize()
        )

        if (playbackError != null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.78f))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = playbackError ?: "",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        playbackError = null
                        exoPlayer.setMediaItem(MediaItem.fromUri(currentStreamUrl))
                        exoPlayer.prepare()
                        exoPlayer.play()
                    }
                ) {
                    Text("Putar Ulang", color = Color.White)
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(6.dp),
            color = BroadcastLiveRed,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
        ) {
            Text(
                text = "NOUS ONE TV • VIDEO",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.6f)
            ) {
                IconButton(
                    onClick = {
                        if (exoPlayer.isPlaying) {
                            exoPlayer.pause()
                            isPlaying = false
                        } else {
                            exoPlayer.play()
                            isPlaying = true
                        }
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Jeda Video" else "Putar Video",
                        tint = Color.White
                    )
                }
            }
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.6f)
            ) {
                IconButton(
                    onClick = { isMuted = !isMuted },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = if (isMuted) "Nyalakan Suara" else "Bisukan",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun CommentCard(
    comment: Comment,
    onFlag: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = comment.authorName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = ShareHelper.formatTimestamp(comment.createdAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (comment.status == "approved") VerifiedEmerald.copy(alpha = 0.15f) else EditorialGold.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = if (comment.status == "approved") "TERVERIFIKASI" else "MENUNGGU MODERASI",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (comment.status == "approved") VerifiedEmerald else EditorialGold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    if (comment.status == "approved") {
                        IconButton(
                            onClick = onFlag,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.Default.Flag,
                                contentDescription = "Laporkan komentar",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = comment.content,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
