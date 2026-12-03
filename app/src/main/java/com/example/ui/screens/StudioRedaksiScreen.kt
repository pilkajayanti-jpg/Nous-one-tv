package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Verified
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
import androidx.compose.runtime.Composable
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
import com.example.data.model.UiState
import com.example.ui.theme.BroadcastElectricCyan
import com.example.ui.theme.BroadcastLiveRed
import com.example.ui.theme.BroadcastNavy
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.VerifiedEmerald
import com.example.util.ImageCompressionHelper
import com.example.util.ShareHelper
import kotlinx.coroutines.launch

@Composable
fun StudioRedaksiScreen(
    categoriesState: UiState<List<Category>>,
    myArticlesState: UiState<List<Article>>,
    publishedArticlesState: UiState<List<Article>>,
    moderationCommentsState: UiState<List<Comment>>,
    myAdsState: UiState<List<AdCampaign>>,
    isSubmitting: Boolean,
    isSignedIn: Boolean,
    onRequireSignIn: () -> Unit,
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
        onPublished: () -> Unit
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
        onUpdated: () -> Unit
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
    modifier: Modifier = Modifier
) {
    var selectedSubTab by remember { mutableIntStateOf(0) }
    var editingArticle by remember { mutableStateOf<Article?>(null) }

    BackHandler(enabled = selectedSubTab != 0) {
        if (selectedSubTab == 1) {
            editingArticle = null
        }
        selectedSubTab = 0
    }

    val subTabs = listOf(
        "Dasbor & Pos",
        if (editingArticle != null) "Sunting Pos" else "+ Tulis Pos / Video",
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

        if (!isSignedIn && selectedSubTab != 4) {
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
                        text = "Masuk dengan Akun Google untuk menulis, menyunting, menerbitkan pos berita & video, atau memoderasi komentar.",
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
                        Text("Masuk")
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
                categories = (categoriesState as? UiState.Success)?.data ?: emptyList(),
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
                        ) {
                            onDone()
                            editingArticle = null
                            selectedSubTab = 0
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
                        ) {
                            onDone()
                            editingArticle = null
                            selectedSubTab = 0
                        }
                    }
                }
            )
            2 -> ModerationQueueTab(
                moderationState = moderationCommentsState,
                onModerate = onModerateComment,
                onDelete = onDeleteComment
            )
            3 -> AdsAndAdvertorialTab(
                myAdsState = myAdsState,
                isSubmitting = isSubmitting,
                onCreateAd = onCreateAdCampaign,
                onToggleActive = onToggleAdActive
            )
            else -> EditorialBoxTab()
        }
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
                            text = "Impresi: ${ShareHelper.formatCompactNumber(ad.impressions)} • Klik: ${ShareHelper.formatCompactNumber(ad.clicks)} • CTR: ${String.format("%.2f", ctr)}%",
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
fun EditorialBoxTab() {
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
                    Image(
                        painter = painterResource(id = R.drawable.logo_nous_one_tv),
                        contentDescription = "Nous One TV",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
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

        item {
            EditorialRoleCard(
                title = "Susunan Pimpinan & Redaksi",
                entries = listOf(
                    "Pemimpin Umum" to "Ir. Hendrawan Kusuma",
                    "Pemimpin Redaksi / Penanggung Jawab" to "Dr. Ratna Sari Dewi, M.Si.",
                    "Wakil Pemimpin Redaksi" to "Bima Prakoso",
                    "Redaktur Pelaksana TV & Streaming" to "Raka Pradipta",
                    "Redaktur Pelaksana Portal Online" to "Nadia Larasati",
                    "Koordinator Liputan Nasional" to "Dimas Wicaksono",
                    "Kepala Desk Ekonomi & Bisnis" to "Siti Rahmawati",
                    "Kepala Divisi Teknologi & Analitik" to "Fajar Nugroho"
                )
            )
        }

        item {
            EditorialRoleCard(
                title = "Alamat Redaksi & Kontak Resmi",
                entries = listOf(
                    "Gedung Redaksi" to "Menara Nous One Lt. 14-16, Jl. Jenderal Sudirman Kav. 52, Jakarta Selatan",
                    "Email Redaksi & Hak Jawab" to "redaksi@nousonetv.id",
                    "Layanan Iklan & Advertorial" to "bisnis@nousonetv.id",
                    "Telepon Newsroom" to "(021) 5099-1001"
                )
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
}

@Composable
private fun EditorialRoleCard(
    title: String,
    entries: List<Pair<String, String>>
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            HorizontalDivider()
            entries.forEach { (role, value) ->
                Column(modifier = Modifier.padding(vertical = 2.dp)) {
                    Text(role, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    Text(value, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
