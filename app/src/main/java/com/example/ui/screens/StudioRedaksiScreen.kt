package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AdCampaign
import com.example.data.model.Article
import com.example.data.model.Category
import com.example.data.model.Comment
import com.example.data.model.EditorialBoxEntry
import com.example.data.model.UiState
import com.example.data.repository.EditorialBoxDefaults
import com.example.data.repository.GuestEditorialFallback
import com.example.ui.theme.BroadcastElectricCyan
import com.example.ui.theme.BroadcastLiveRed
import com.example.ui.theme.BroadcastNavy
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.VerifiedEmerald
import com.example.util.ImageCompressionHelper
import com.example.util.PrintHelper
import com.example.util.ShareHelper
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun StudioRedaksiScreen(
    categoriesState: UiState<List<Category>>,
    myCategoriesState: UiState<List<Category>> = UiState.Success(emptyList()),
    myArticlesState: UiState<List<Article>>,
    publishedArticlesState: UiState<List<Article>>,
    moderationCommentsState: UiState<List<Comment>>,
    myAdsState: UiState<List<AdCampaign>>,
    editorialBoxState: UiState<List<EditorialBoxEntry>> = UiState.Success(EditorialBoxDefaults.entries),
    currentUserId: String? = null,
    isSubmitting: Boolean,
    isSignedIn: Boolean,
    isAdminLoggedIn: Boolean = false,
    adminUsername: String? = null,
    openEditorSignal: Int = 0,
    onRequireSignIn: () -> Unit,
    onSelectCategoryToRead: (String) -> Unit = {},
    onCreateCategory: (String, String, Long, () -> Unit) -> Unit = { _, _, _, onDone -> onDone() },
    onToggleCategoryActive: (String, Boolean) -> Unit = { _, _ -> },
    onDeleteCategory: (String) -> Unit = {},
    onPublishArticle: (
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
        onPublished: (Article) -> Unit
    ) -> Unit,
    onUpdateArticle: (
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
    ) -> Unit,
    onUpdateArticleStatus: (String, String) -> Unit,
    onDeleteArticle: (String) -> Unit,
    onOpenArticlePreview: (Article) -> Unit,
    onCopyArticleLink: (Article) -> Unit,
    onModerateComment: (Comment, String) -> Unit,
    onDeleteComment: (String) -> Unit,
    onCreateAdCampaign: (
        sponsorName: String,
        title: String,
        description: String,
        ctaLabel: String,
        targetUrl: String,
        placement: String,
        adType: String,
        budgetLabel: String,
        imageData: String?,
        onCreated: () -> Unit
    ) -> Unit,
    onToggleAdActive: (String, Boolean) -> Unit,
    onUpsertEditorialBoxEntry: (
        entryId: String?,
        section: String,
        roleTitle: String,
        memberName: String,
        sortOrder: Long,
        active: Boolean,
        onSaved: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, onSaved -> onSaved() },
    onMoveEditorialBoxEntry: (EditorialBoxEntry, Boolean) -> Unit = { _, _ -> },
    onDeleteEditorialBoxEntry: (String) -> Unit = {},
    onResetEditorialBoxDefaults: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedSubTab by remember { mutableIntStateOf(if (openEditorSignal > 0) 1 else 0) }
    var editingArticle by remember { mutableStateOf<Article?>(null) }
    var justPublishedArticle by remember { mutableStateOf<Article?>(null) }

    LaunchedEffect(openEditorSignal) {
        if (openEditorSignal > 0) {
            editingArticle = null
            selectedSubTab = 1
        }
    }

    BackHandler(enabled = selectedSubTab != 0) {
        if (selectedSubTab == 1) {
            editingArticle = null
        }
        selectedSubTab = 0
    }

    val subTabs = listOf(
        "Dasbor & Pos",
        if (editingArticle != null) "Sunting Pos" else "+ Tulis Pos / Video",
        "Kategori",
        "Moderasi Komentar",
        "Iklan & Advertorial",
        "Box Redaksi"
    )

    Column(modifier = modifier.fillMaxSize()) {
        ScrollableTabRow(
            selectedTabIndex = selectedSubTab,
            containerColor = MaterialTheme.colorScheme.surface,
            edgePadding = 12.dp
        ) {
            subTabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedSubTab == index,
                    onClick = {
                        if (index != 1) {
                            editingArticle = null
                        }
                        selectedSubTab = index
                    },
                    text = { Text(title, style = MaterialTheme.typography.labelLarge) },
                    modifier = Modifier.testTag("studio_tab_$index")
                )
            }
        }

        if (!isSignedIn && selectedSubTab in listOf(0, 1)) {
            Surface(
                color = BroadcastNavy,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Icon(
                        imageVector = Icons.Default.Public,
                        contentDescription = null,
                        tint = BroadcastElectricCyan,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Publisher Terbuka NOUS1: siapa saja bebas menulis & menerbitkan berita atau video secara langsung.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = onRequireSignIn,
                        border = BorderStroke(1.dp, BroadcastElectricCyan),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BroadcastElectricCyan),
                        modifier = Modifier.testTag("studio_signin_button")
                    ) {
                        Text(if (isAdminLoggedIn) "Sinkron Cloud" else "Masuk")
                    }
                }
            }
        } else if (!isSignedIn && selectedSubTab in listOf(3, 4)) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isAdminLoggedIn) {
                            "Sesi Admin aktif (${adminUsername ?: "Nous1"}). Hubungkan Akun Google untuk moderasi komentar & kampanye iklan Cloud."
                        } else {
                            "Masuk dengan Akun Google untuk memoderasi komentar atau mengelola iklan berbayar."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onRequireSignIn,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BroadcastElectricCyan,
                            contentColor = BroadcastNavy
                        ),
                        modifier = Modifier.testTag("studio_signin_button")
                    ) {
                        Text(if (isAdminLoggedIn) "Hubungkan Google" else "Masuk")
                    }
                }
            }
        }

        when (selectedSubTab) {
            0 -> WpPostsDashboardTab(
                myArticlesState = myArticlesState,
                publishedArticlesState = publishedArticlesState,
                onCreateNewPost = {
                    editingArticle = null
                    selectedSubTab = 1
                },
                onEditPost = { post ->
                    editingArticle = post
                    selectedSubTab = 1
                },
                onUpdateStatus = onUpdateArticleStatus,
                onDeletePost = onDeleteArticle,
                onOpenPreviewArticle = onOpenArticlePreview,
                onCopyPostLink = onCopyArticleLink
            )
            1 -> WpPostEditorScreen(
                editingArticle = editingArticle,
                categories = ((categoriesState as? UiState.Success)?.data).orEmpty().ifEmpty { GuestEditorialFallback.categories },
                isSubmitting = isSubmitting,
                onCancelEdit = {
                    editingArticle = null
                    selectedSubTab = 0
                },
                onSavePost = { articleId, title, summary, content, categoryId, categoryName, articleType, status, sponsorName, sponsorCtaUrl, imageData, videoStreamUrl, sendPushAlert, onDone ->
                    if (articleId == null) {
                        onPublishArticle(
                            title,
                            summary,
                            content,
                            categoryId,
                            categoryName,
                            articleType,
                            status,
                            sponsorName,
                            sponsorCtaUrl,
                            imageData,
                            videoStreamUrl,
                            sendPushAlert
                        ) { savedArticle ->
                            onDone()
                            editingArticle = null
                            selectedSubTab = 0
                            if (savedArticle.status == "published") {
                                justPublishedArticle = savedArticle
                            }
                        }
                    } else {
                        onUpdateArticle(
                            articleId,
                            title,
                            summary,
                            content,
                            categoryId,
                            categoryName,
                            articleType,
                            status,
                            sponsorName,
                            sponsorCtaUrl,
                            imageData,
                            videoStreamUrl,
                            sendPushAlert
                        ) { savedArticle ->
                            onDone()
                            editingArticle = null
                            selectedSubTab = 0
                            if (savedArticle.status == "published") {
                                justPublishedArticle = savedArticle
                            }
                        }
                    }
                }
            )
            2 -> CategoriesContent(
                categoriesState = categoriesState,
                myCategoriesState = myCategoriesState,
                articlesState = publishedArticlesState,
                currentUserId = currentUserId,
                isSignedIn = isSignedIn,
                isAdminLoggedIn = isAdminLoggedIn,
                showInlineAddButton = true,
                onSelectCategoryToRead = onSelectCategoryToRead,
                onCreateCategory = onCreateCategory,
                onToggleCategoryActive = onToggleCategoryActive,
                onDeleteCategory = onDeleteCategory
            )
            3 -> ModerationQueueTab(
                moderationState = moderationCommentsState,
                onModerate = onModerateComment,
                onDelete = onDeleteComment
            )
            4 -> AdsAndAdvertorialTab(
                myAdsState = myAdsState,
                isSubmitting = isSubmitting,
                onCreateAd = onCreateAdCampaign,
                onToggleActive = onToggleAdActive
            )
            else -> EditorialBoxTab(
                editorialBoxState = editorialBoxState,
                isSignedIn = isSignedIn,
                isAdminLoggedIn = isAdminLoggedIn,
                adminUsername = adminUsername,
                isSubmitting = isSubmitting,
                onOpenAdminLogin = onRequireSignIn,
                onUpsertEntry = onUpsertEditorialBoxEntry,
                onMoveEntry = onMoveEditorialBoxEntry,
                onDeleteEntry = onDeleteEditorialBoxEntry,
                onResetDefaults = onResetEditorialBoxDefaults
            )
        }
    }

    val publishedTarget = justPublishedArticle
    if (publishedTarget != null) {
        AlertDialog(
            onDismissRequest = { justPublishedArticle = null },
            title = {
                Text(
                    text = "Berita Terbit & Siap Dijangkau!",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = publishedTarget.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Bagikan langsung ke media sosial atau cetak PDF agar dapat diakses semua orang.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { ShareHelper.shareArticle(context, publishedTarget) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BroadcastElectricCyan,
                            contentColor = BroadcastNavy
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("post_publish_share_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Bagikan ke Media Sosial", fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val link = ShareHelper.buildArticleLink(publishedTarget.id)
                                ShareHelper.copyLinkToClipboard(context, publishedTarget.title, link)
                                onCopyArticleLink(publishedTarget)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("post_publish_copy_button")
                        ) {
                            Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Salin Link")
                        }
                        OutlinedButton(
                            onClick = { PrintHelper.printArticle(context, publishedTarget) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("post_publish_print_button")
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Cetak PDF")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val art = publishedTarget
                        justPublishedArticle = null
                        onOpenArticlePreview(art)
                    },
                    modifier = Modifier.testTag("post_publish_open_button")
                ) {
                    Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Buka & Baca")
                }
            },
            dismissButton = {
                TextButton(onClick = { justPublishedArticle = null }) {
                    Text("Tutup")
                }
            }
        )
    }
}

@Composable
private fun ModerationQueueTab(
    moderationState: UiState<List<Comment>>,
    onModerate: (Comment, String) -> Unit,
    onDelete: (String) -> Unit
) {
    when (moderationState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
            }
        }
        is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(text = moderationState.message, color = MaterialTheme.colorScheme.error)
            }
        }
        is UiState.Success -> {
            val comments = moderationState.data
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text("Antrean Moderasi Komentar", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "Setujui, tolak, atau hapus komentar pembaca pada artikel Anda.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (comments.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Default.Gavel, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(40.dp))
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("Belum ada komentar masuk", style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                } else {
                    items(comments, key = { it.id }) { cmt ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(cmt.authorName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = when (cmt.status) {
                                            "approved" -> VerifiedEmerald.copy(alpha = 0.16f)
                                            "rejected" -> BroadcastLiveRed.copy(alpha = 0.16f)
                                            else -> EditorialGold.copy(alpha = 0.2f)
                                        }
                                    ) {
                                        Text(
                                            text = cmt.status.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = when (cmt.status) {
                                                "approved" -> VerifiedEmerald
                                                "rejected" -> BroadcastLiveRed
                                                else -> EditorialGold
                                            },
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                Text(cmt.content, style = MaterialTheme.typography.bodyMedium)

                                if (cmt.flaggedCount > 0) {
                                    Text(
                                        text = "Dilaporkan ${cmt.flaggedCount}x oleh pembaca",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BroadcastLiveRed
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onModerate(cmt, "approved") },
                                        enabled = cmt.status != "approved",
                                        colors = ButtonDefaults.buttonColors(containerColor = VerifiedEmerald),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Setujui")
                                    }
                                    OutlinedButton(
                                        onClick = { onModerate(cmt, "rejected") },
                                        enabled = cmt.status != "rejected",
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Tolak")
                                    }
                                    IconButton(onClick = { onDelete(cmt.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdsAndAdvertorialTab(
    myAdsState: UiState<List<AdCampaign>>,
    isSubmitting: Boolean,
    onCreateAd: (String, String, String, String, String, String, String, String, String?, () -> Unit) -> Unit,
    onToggleActive: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sponsorName by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var ctaLabel by remember { mutableStateOf("Pelajari Selengkapnya") }
    var targetUrl by remember { mutableStateOf("https://example.com") }
    var budgetLabel by remember { mutableStateOf("Rp 10.000.000 / Bulan") }
    var adType by remember { mutableStateOf("banner") }
    var placement by remember { mutableStateOf("feed") }
    var adImageData by remember { mutableStateOf<String?>(null) }

    val adPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                ImageCompressionHelper.compressUriToDataUri(context, uri)
                    .onSuccess { adImageData = it }
            }
        }
    }

    val ads = (myAdsState as? UiState.Success)?.data ?: emptyList()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Manajemen Iklan Berbayar & Advertorial", style = MaterialTheme.typography.headlineSmall)
            Text(
                text = "Monetisasi konten melalui slot banner responsif di feed berita, artikel, dan live player.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Pasang Kampanye Iklan Baru", style = MaterialTheme.typography.titleMedium)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = adType == "banner",
                            onClick = { adType = "banner" },
                            label = { Text("Banner Responsif") }
                        )
                        FilterChip(
                            selected = adType == "advertorial",
                            onClick = { adType = "advertorial" },
                            label = { Text("Advertorial") }
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("feed" to "Feed Berita", "player" to "Live Player", "banner" to "Reader").forEach { (key, label) ->
                            FilterChip(
                                selected = placement == key,
                                onClick = { placement = key },
                                label = { Text(label) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = sponsorName,
                        onValueChange = { sponsorName = it },
                        label = { Text("Nama Pengiklan / Brand") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Judul Promosi") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Deskripsi Singkat") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 2
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = ctaLabel,
                            onValueChange = { ctaLabel = it },
                            label = { Text("Tombol CTA") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = budgetLabel,
                            onValueChange = { budgetLabel = it },
                            label = { Text("Paket / Anggaran") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                    OutlinedTextField(
                        value = targetUrl,
                        onValueChange = { targetUrl = it },
                        label = { Text("URL Tujuan") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    OutlinedButton(
                        onClick = {
                            adPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (adImageData == null) "Unggah Gambar Banner (Opsional)" else "Gambar Banner Terpilih ✓")
                    }

                    Button(
                        onClick = {
                            onCreateAd(sponsorName, title, description, ctaLabel, targetUrl, placement, adType, budgetLabel, adImageData) {
                                sponsorName = ""
                                title = ""
                                description = ""
                                adImageData = null
                            }
                        },
                        enabled = sponsorName.trim().length >= 2 && title.trim().length >= 3 && description.trim().length >= 5 && !isSubmitting,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = EditorialGold, contentColor = Color(0xFF1E1B18))
                    ) {
                        Icon(Icons.Default.Campaign, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Luncurkan Kampanye Iklan")
                    }
                }
            }
        }

        item {
            Text("Kampanye Terdaftar (${ads.size})", style = MaterialTheme.typography.titleMedium)
        }

        items(ads, key = { it.id }) { ad ->
            val ctr = if (ad.impressions > 0) (ad.clicks.toDouble() / ad.impressions.toDouble()) * 100.0 else 0.0
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ad.sponsorName, style = MaterialTheme.typography.labelMedium, color = EditorialGold)
                        Text(ad.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Impresi: ${ShareHelper.formatCompactNumber(ad.impressions)} • Klik: ${ShareHelper.formatCompactNumber(ad.clicks)} • CTR: ${String.format(Locale.US, "%.2f", ctr)}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${ad.budgetLabel} • Slot: ${ad.placement}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Switch(
                        checked = ad.active,
                        onCheckedChange = { onToggleActive(ad.id, it) }
                    )
                }
            }
        }
    }
}

@Composable
fun EditorialBoxTab(
    editorialBoxState: UiState<List<EditorialBoxEntry>> = UiState.Success(EditorialBoxDefaults.entries),
    isSignedIn: Boolean = false,
    isAdminLoggedIn: Boolean = false,
    adminUsername: String? = null,
    isSubmitting: Boolean = false,
    onOpenAdminLogin: (() -> Unit)? = null,
    onUpsertEntry: (
        entryId: String?,
        section: String,
        roleTitle: String,
        memberName: String,
        sortOrder: Long,
        active: Boolean,
        onSaved: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, onSaved -> onSaved() },
    onMoveEntry: (EditorialBoxEntry, Boolean) -> Unit = { _, _ -> },
    onDeleteEntry: (String) -> Unit = {},
    onResetDefaults: () -> Unit = {}
) {
    val canEdit = isSignedIn || isAdminLoggedIn
    var isArrangeMode by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<EditorialBoxEntry?>(null) }
    var pendingAuthEntry by remember { mutableStateOf<EditorialBoxEntry?>(null) }
    var showAddOrEditDialog by remember { mutableStateOf(false) }
    var dialogInitialSection by remember { mutableStateOf("pimpinan") }

    LaunchedEffect(canEdit, pendingAuthEntry) {
        val target = pendingAuthEntry
        if (canEdit && target != null) {
            editingEntry = target
            dialogInitialSection = target.section
            pendingAuthEntry = null
            showAddOrEditDialog = true
        }
    }

    val allEntries = when (editorialBoxState) {
        is UiState.Success -> editorialBoxState.data
        else -> EditorialBoxDefaults.entries
    }
    val pimpinanEntries = remember(allEntries, canEdit, isArrangeMode) {
        allEntries
            .filter { it.section == "pimpinan" && (isArrangeMode || it.active) }
            .sortedBy { it.sortOrder }
    }
    val kontakEntries = remember(allEntries, canEdit, isArrangeMode) {
        allEntries
            .filter { it.section == "kontak" && (isArrangeMode || it.active) }
            .sortedBy { it.sortOrder }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = BroadcastNavy)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.logo_nous_one_tv),
                            contentDescription = "Nous One TV",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(70.dp)
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "BOX REDAKSI NOUS ONE TV",
                        style = MaterialTheme.typography.titleMedium,
                        color = BroadcastElectricCyan
                    )
                    Text(
                        text = "PT Media Cakrawala Nous Nusantara • Terverifikasi Dewan Pers",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
            }
        }

        if (!isAdminLoggedIn && onOpenAdminLogin != null) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = null,
                                tint = BroadcastNavy
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Portal Masuk Admin Redaksi",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "Masuk sebagai pengelola (${adminUsername ?: "Admin"}) untuk mengakses ruang Redaksi, mengatur susunan Box Redaksi, menerbitkan berita & video, dan mengontrol studio multi-kamera.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Button(
                            onClick = onOpenAdminLogin,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BroadcastNavy,
                                contentColor = BroadcastElectricCyan
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editorial_admin_login_button")
                        ) {
                            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Masuk Admin Redaksi", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (canEdit) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Pengaturan Susunan Box Redaksi",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Ketuk ikon Edit pada baris mana pun untuk mengubah Nama & Jabatan, atau atur urutan.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            FilterChip(
                                selected = isArrangeMode,
                                onClick = { isArrangeMode = !isArrangeMode },
                                label = { Text(if (isArrangeMode) "Selesai Atur" else "Atur Susunan") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Tune,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("toggle_arrange_editorial_button")
                            )
                        }
                        if (isArrangeMode) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        editingEntry = null
                                        dialogInitialSection = "pimpinan"
                                        showAddOrEditDialog = true
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = BroadcastNavy,
                                        contentColor = BroadcastElectricCyan
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("add_editorial_entry_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Tambah Baris")
                                }
                                OutlinedButton(
                                    onClick = onResetDefaults,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("reset_editorial_defaults_button")
                                ) {
                                    Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Reset Bawaan")
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            EditorialRoleCard(
                title = "Susunan Pimpinan & Redaksi",
                entries = pimpinanEntries,
                canEdit = canEdit,
                isArrangeMode = isArrangeMode && canEdit,
                onRequireEditAuth = { entry ->
                    pendingAuthEntry = entry
                    onOpenAdminLogin?.invoke()
                },
                onMoveUp = { onMoveEntry(it, true) },
                onMoveDown = { onMoveEntry(it, false) },
                onEdit = {
                    editingEntry = it
                    dialogInitialSection = it.section
                    showAddOrEditDialog = true
                },
                onDelete = { onDeleteEntry(it.id) }
            )
        }

        item {
            EditorialRoleCard(
                title = "Alamat Redaksi & Kontak Resmi",
                entries = kontakEntries,
                canEdit = canEdit,
                isArrangeMode = isArrangeMode && canEdit,
                onRequireEditAuth = { entry ->
                    pendingAuthEntry = entry
                    onOpenAdminLogin?.invoke()
                },
                onMoveUp = { onMoveEntry(it, true) },
                onMoveDown = { onMoveEntry(it, false) },
                onEdit = {
                    editingEntry = it
                    dialogInitialSection = it.section
                    showAddOrEditDialog = true
                },
                onDelete = { onDeleteEntry(it.id) }
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Verified, contentDescription = null, tint = BroadcastElectricCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pedoman Media Siber & Kode Etik", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = "Seluruh wartawan Nous One TV dilengkapi kartu pers resmi dan dilarang menerima imbalan dalam bentuk apa pun dari narasumber. Berita berbayar atau advertorial selalu ditandai secara eksplisit dengan label ADVERTORIAL atau IKLAN BERBAYAR demi menjaga transparansi kepada publik.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = EditorialGold, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Pengaduan pemberitaan dapat diajukan melalui mekanisme Hak Jawab dalam 2x24 jam.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }

    if (showAddOrEditDialog) {
        val currentTarget = editingEntry
        var section by remember(currentTarget, dialogInitialSection) {
            mutableStateOf(currentTarget?.section ?: dialogInitialSection)
        }
        var roleTitle by remember(currentTarget) { mutableStateOf(currentTarget?.roleTitle ?: "") }
        var memberName by remember(currentTarget) { mutableStateOf(currentTarget?.memberName ?: "") }
        var active by remember(currentTarget) { mutableStateOf(currentTarget?.active ?: true) }

        val nextOrderForSection = remember(allEntries, section, currentTarget) {
            currentTarget?.sortOrder ?: ((allEntries.filter { it.section == section }.maxOfOrNull { it.sortOrder } ?: 0L) + 1L)
        }

        AlertDialog(
            onDismissRequest = { showAddOrEditDialog = false },
            title = {
                Text(
                    when {
                        currentTarget == null -> "Tambah Susunan Box Redaksi"
                        section == "kontak" -> "Edit Label & Detail Kontak"
                        else -> "Edit Nama & Jabatan"
                    }
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Bagian Box Redaksi", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = section == "pimpinan",
                            onClick = { section = "pimpinan" },
                            label = { Text("Pimpinan & Redaksi") }
                        )
                        FilterChip(
                            selected = section == "kontak",
                            onClick = { section = "kontak" },
                            label = { Text("Alamat & Kontak") }
                        )
                    }
                    OutlinedTextField(
                        value = roleTitle,
                        onValueChange = { roleTitle = it },
                        label = { Text(if (section == "kontak") "Label Kontak" else "Jabatan") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editorial_role_input")
                    )
                    OutlinedTextField(
                        value = memberName,
                        onValueChange = { memberName = it },
                        label = { Text(if (section == "kontak") "Detail Alamat / Email / Telp" else "Nama Pejabat / Redaktur") },
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editorial_member_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Tampilkan di publik", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = active,
                            onCheckedChange = { active = it }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpsertEntry(
                            currentTarget?.id,
                            section,
                            roleTitle,
                            memberName,
                            nextOrderForSection,
                            active
                        ) {
                            showAddOrEditDialog = false
                            editingEntry = null
                        }
                    },
                    enabled = !isSubmitting && roleTitle.trim().length >= 2 && memberName.trim().isNotEmpty(),
                    modifier = Modifier.testTag("save_editorial_entry_button")
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAddOrEditDialog = false
                        editingEntry = null
                    }
                ) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun EditorialRoleCard(
    title: String,
    entries: List<EditorialBoxEntry>,
    canEdit: Boolean = false,
    isArrangeMode: Boolean = false,
    onRequireEditAuth: (EditorialBoxEntry) -> Unit = {},
    onMoveUp: (EditorialBoxEntry) -> Unit = {},
    onMoveDown: (EditorialBoxEntry) -> Unit = {},
    onEdit: (EditorialBoxEntry) -> Unit = {},
    onDelete: (EditorialBoxEntry) -> Unit = {}
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = if (canEdit) "Ketuk baris untuk edit" else "Ketuk untuk masuk & edit",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            HorizontalDivider()
            if (entries.isEmpty()) {
                Text(
                    text = "Belum ada entri di bagian ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                entries.forEachIndexed { index, entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (canEdit) onEdit(entry) else onRequireEditAuth(entry)
                            }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = entry.roleTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                if (!entry.active) {
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            text = "Tersembunyi",
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                            Text(entry.memberName, style = MaterialTheme.typography.bodyMedium)
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isArrangeMode) {
                                IconButton(
                                    onClick = { onMoveUp(entry) },
                                    enabled = index > 0,
                                    modifier = Modifier.testTag("move_up_${entry.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowUp,
                                        contentDescription = "Naikkan Urutan"
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveDown(entry) },
                                    enabled = index < entries.lastIndex,
                                    modifier = Modifier.testTag("move_down_${entry.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Turunkan Urutan"
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    if (canEdit) onEdit(entry) else onRequireEditAuth(entry)
                                },
                                modifier = Modifier.testTag(
                                    if (canEdit) "edit_editorial_${entry.id}" else "locked_edit_editorial_${entry.id}"
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit Nama & Jabatan ${entry.roleTitle}",
                                    tint = if (canEdit) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }

                            if (isArrangeMode) {
                                IconButton(
                                    onClick = { onDelete(entry) },
                                    modifier = Modifier.testTag("delete_editorial_${entry.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Hapus Baris",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                    if (index < entries.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                    }
                }
            }
        }
    }
}
