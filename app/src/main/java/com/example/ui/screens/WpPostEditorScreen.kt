package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.example.data.model.Article
import com.example.data.model.Category
import com.example.data.repository.GuestEditorialFallback
import com.example.ui.components.ArticleMediaImage
import com.example.ui.theme.BroadcastElectricCyan
import com.example.ui.theme.BroadcastLiveRed
import com.example.ui.theme.BroadcastNavy
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.VerifiedEmerald
import com.example.util.ImageCompressionHelper
import com.example.util.ShareHelper
import com.example.util.VideoStreamHelper
import kotlinx.coroutines.launch

@Composable
fun WpPostEditorScreen(
    editingArticle: Article?,
    categories: List<Category>,
    isSubmitting: Boolean,
    onCancelEdit: () -> Unit,
    onSavePost: (
        articleId: String?,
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
        onDone: () -> Unit
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val effectiveCategories = remember(categories) {
        categories.ifEmpty { GuestEditorialFallback.categories }
    }
    var title by remember(editingArticle?.id) { mutableStateOf(editingArticle?.title ?: "") }
    var summary by remember(editingArticle?.id) { mutableStateOf(editingArticle?.summary ?: "") }
    var content by remember(editingArticle?.id) { mutableStateOf(editingArticle?.content ?: "") }
    var selectedCat by remember(editingArticle?.id, effectiveCategories) {
        mutableStateOf(
            effectiveCategories.firstOrNull { it.id == editingArticle?.categoryId } ?: effectiveCategories.firstOrNull()
        )
    }
    var articleType by remember(editingArticle?.id) { mutableStateOf(editingArticle?.articleType ?: "news") }
    var postStatus by remember(editingArticle?.id) { mutableStateOf(editingArticle?.status ?: "published") }
    var sponsorName by remember(editingArticle?.id) { mutableStateOf(editingArticle?.sponsorName ?: "") }
    var sponsorUrl by remember(editingArticle?.id) { mutableStateOf(editingArticle?.sponsorCtaUrl ?: "https://") }
    var uploadedImageData by remember(editingArticle?.id) { mutableStateOf(editingArticle?.imageData) }
    var videoStreamUrl by remember(editingArticle?.id) { mutableStateOf(editingArticle?.videoStreamUrl ?: "") }
    var sendPushAlert by remember(editingArticle?.id) { mutableStateOf(editingArticle == null) }
    var isCompressingImage by remember { mutableStateOf(false) }
    var imageStatusError by remember { mutableStateOf<String?>(null) }
    var showVideoPreview by remember(editingArticle?.id) { mutableStateOf(false) }
    var showFullPreviewDialog by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isCompressingImage = true
            imageStatusError = null
            scope.launch {
                ImageCompressionHelper.compressUriToDataUri(context, uri)
                    .onSuccess { dataUri -> uploadedImageData = dataUri }
                    .onFailure { err -> imageStatusError = err.localizedMessage ?: "Gagal memproses foto." }
                isCompressingImage = false
            }
        }
    }

    val chosenCat = selectedCat ?: effectiveCategories.firstOrNull()
    val canSave = title.trim().length >= 5 &&
        content.trim().length >= 10 &&
        chosenCat != null &&
        !isSubmitting &&
        !isCompressingImage

    val wordCount = remember(content) {
        content.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    }
    val estMinutes = (wordCount / 180).coerceAtLeast(1)
    val slugPreview = remember(title, editingArticle?.id) {
        editingArticle?.id ?: title.trim()
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifBlank { "pos-berita-baru" }
            .take(40)
    }

    fun submitWithStatus(targetStatus: String) {
        val cat = chosenCat ?: return
        val effectiveSummary = summary.trim()
            .ifBlank { content.trim().replace(Regex("\\s+"), " ").take(160) }
        onSavePost(
            editingArticle?.id,
            title,
            effectiveSummary,
            content,
            cat.id,
            cat.name,
            articleType,
            targetStatus,
            if (articleType == "advertorial") sponsorName else null,
            if (articleType == "advertorial") sponsorUrl else null,
            uploadedImageData,
            videoStreamUrl.trim().ifBlank { null },
            sendPushAlert && targetStatus == "published"
        ) {
            if (editingArticle == null) {
                title = ""
                summary = ""
                content = ""
                sponsorName = ""
                uploadedImageData = null
                videoStreamUrl = ""
                showVideoPreview = false
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // WordPress Gutenberg-style Sticky Top Editor Action Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            shadowElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (editingArticle != null) EditorialGold.copy(alpha = 0.2f) else BroadcastNavy
                ) {
                    Text(
                        text = if (editingArticle != null) "SUNTING POS" else "POS BARU",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (editingArticle != null) EditorialGold else BroadcastElectricCyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                if (editingArticle != null) {
                    TextButton(onClick = onCancelEdit, contentPadding = PaddingValues(horizontal = 6.dp)) {
                        Text("Batal")
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                OutlinedButton(
                    onClick = { submitWithStatus("draft") },
                    enabled = canSave,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("wp_save_draft_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Draf", style = MaterialTheme.typography.labelMedium)
                }

                IconButton(
                    onClick = { showFullPreviewDialog = true },
                    modifier = Modifier.testTag("wp_preview_post_button")
                ) {
                    Icon(Icons.Default.Preview, contentDescription = "Pratinjau Pos")
                }

                Button(
                    onClick = { submitWithStatus(if (postStatus == "archived") "archived" else "published") },
                    enabled = canSave,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BroadcastElectricCyan,
                        contentColor = BroadcastNavy
                    ),
                    modifier = Modifier.testTag("publish_article_button")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Publish, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (editingArticle != null) "Perbarui" else "Terbitkan",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        if (!canSave && !isSubmitting && !isCompressingImage) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Lengkapi judul (min. 5 karakter) & naskah berita (min. 10 karakter) atau pilih Template Cepat untuk menerbitkan.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWideEditor = maxWidth >= 720.dp

            val applyTemplate: (String, String, String, String, String?) -> Unit = { tplTitle, tplSummary, tplBody, tplType, tplVideo ->
                if (title.isBlank()) title = tplTitle
                if (summary.isBlank()) summary = tplSummary
                content = if (content.isBlank()) tplBody else "$content\n\n$tplBody"
                articleType = tplType
                if (!tplVideo.isNullOrBlank() && videoStreamUrl.isBlank()) {
                    videoStreamUrl = tplVideo
                }
            }

            if (isWideEditor) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    LazyColumn(
                        modifier = Modifier.weight(1.45f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        editorCanvasItems(
                            title = title,
                            onTitleChange = { title = it },
                            slugPreview = slugPreview,
                            summary = summary,
                            onSummaryChange = { summary = it },
                            content = content,
                            onContentChange = { content = it },
                            wordCount = wordCount,
                            estMinutes = estMinutes,
                            onApplyTemplate = applyTemplate
                        )
                    }
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        editorSidebarItems(
                            title = title,
                            summary = summary,
                            wordCount = wordCount,
                            categories = effectiveCategories,
                            selectedCat = selectedCat,
                            onSelectCat = { selectedCat = it },
                            articleType = articleType,
                            onArticleTypeChange = { articleType = it },
                            postStatus = postStatus,
                            onStatusChange = { postStatus = it },
                            sendPushAlert = sendPushAlert,
                            onSendPushChange = { sendPushAlert = it },
                            sponsorName = sponsorName,
                            onSponsorNameChange = { sponsorName = it },
                            sponsorUrl = sponsorUrl,
                            onSponsorUrlChange = { sponsorUrl = it },
                            uploadedImageData = uploadedImageData,
                            isCompressingImage = isCompressingImage,
                            imageStatusError = imageStatusError,
                            onPickPhoto = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onRemovePhoto = { uploadedImageData = null },
                            videoStreamUrl = videoStreamUrl,
                            onVideoStreamUrlChange = { videoStreamUrl = it },
                            showVideoPreview = showVideoPreview,
                            onToggleVideoPreview = { showVideoPreview = !showVideoPreview }
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    editorCanvasItems(
                        title = title,
                        onTitleChange = { title = it },
                        slugPreview = slugPreview,
                        summary = summary,
                        onSummaryChange = { summary = it },
                        content = content,
                        onContentChange = { content = it },
                        wordCount = wordCount,
                        estMinutes = estMinutes,
                        onApplyTemplate = applyTemplate
                    )
                    editorSidebarItems(
                        title = title,
                        summary = summary,
                        wordCount = wordCount,
                        categories = effectiveCategories,
                        selectedCat = selectedCat,
                        onSelectCat = { selectedCat = it },
                        articleType = articleType,
                        onArticleTypeChange = { articleType = it },
                        postStatus = postStatus,
                        onStatusChange = { postStatus = it },
                        sendPushAlert = sendPushAlert,
                        onSendPushChange = { sendPushAlert = it },
                        sponsorName = sponsorName,
                        onSponsorNameChange = { sponsorName = it },
                        sponsorUrl = sponsorUrl,
                        onSponsorUrlChange = { sponsorUrl = it },
                        uploadedImageData = uploadedImageData,
                        isCompressingImage = isCompressingImage,
                        imageStatusError = imageStatusError,
                        onPickPhoto = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onRemovePhoto = { uploadedImageData = null },
                        videoStreamUrl = videoStreamUrl,
                        onVideoStreamUrlChange = { videoStreamUrl = it },
                        showVideoPreview = showVideoPreview,
                        onToggleVideoPreview = { showVideoPreview = !showVideoPreview }
                    )
                }
            }
        }
    }

    if (showFullPreviewDialog) {
        AlertDialog(
            onDismissRequest = { showFullPreviewDialog = false },
            title = { Text("Pratinjau Pos Portal Nous One TV") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(shape = RoundedCornerShape(6.dp), color = BroadcastElectricCyan) {
                            Text(
                                text = (chosenCat?.name ?: "Berita").uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = BroadcastNavy,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (videoStreamUrl.isNotBlank()) {
                            Surface(shape = RoundedCornerShape(6.dp), color = BroadcastLiveRed) {
                                Text(
                                    text = "VIDEO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = title.ifBlank { "(Tanpa Judul)" },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    if (uploadedImageData != null) {
                        ArticleMediaImage(
                            imageData = uploadedImageData,
                            categoryName = chosenCat?.name ?: "Berita",
                            articleType = articleType,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    }
                    if (videoStreamUrl.isNotBlank()) {
                        WpInlineVideoPreview(
                            streamUrl = videoStreamUrl.trim(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    }
                    val previewSummary = summary.trim().ifBlank {
                        content.trim().replace(Regex("\\s+"), " ").take(160)
                    }
                    Text(
                        text = previewSummary.ifBlank { "(Belum ada ringkasan)" },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    HorizontalDivider()
                    Text(
                        text = content.ifBlank { "(Belum ada isi artikel)" },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showFullPreviewDialog = false }) {
                    Text("Tutup")
                }
            }
        )
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.editorCanvasItems(
    title: String,
    onTitleChange: (String) -> Unit,
    slugPreview: String,
    summary: String,
    onSummaryChange: (String) -> Unit,
    content: String,
    onContentChange: (String) -> Unit,
    wordCount: Int,
    estMinutes: Int,
    onApplyTemplate: (title: String, summary: String, body: String, articleType: String, videoUrl: String?) -> Unit
) {
    item {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = BroadcastElectricCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Template Cepat Redaksi (1-Ketuk)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        OutlinedButton(
                            onClick = {
                                onApplyTemplate(
                                    "[BREAKING NEWS] Perkembangan Terkini dari Lapangan",
                                    "Laporan cepat kejadian aktual yang berdampak langsung bagi publik.",
                                    "JAKARTA — Tim liputan Nous One TV melaporkan perkembangan terbaru langsung dari lokasi kejadian.\n\nFAKTA UTAMA\n• Kronologi peristiwa mulai pukul ...\n• Pernyataan resmi pihak berwenang...\n\nDAMPAK & TINDAK LANJUT\nMasyarakat diimbau terus memantau pembaruan resmi di portal NOUS1.",
                                    "headline",
                                    null
                                )
                            },
                            modifier = Modifier.testTag("template_breaking_news")
                        ) {
                            Text("Breaking News")
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = {
                                onApplyTemplate(
                                    "[VIDEO LIPUTAN] Sorotan Khusus Redaksi Nous One TV",
                                    "Saksikan tayangan video eksklusif beserta rangkuman analisis mendalam.",
                                    "NOUS ONE TV — Berikut laporan video lengkap beserta poin wawancara bersama narasumber utama.\n\nSOROTAN VIDEO\n• Latar belakang isu...\n• Kutipan penting narasumber...",
                                    "headline",
                                    VideoStreamHelper.STREAM_STUDIO_UTAMA_HLS
                                )
                            },
                            modifier = Modifier.testTag("template_video_liputan")
                        ) {
                            Text("Liputan Video")
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = {
                                onApplyTemplate(
                                    "Laporan Lapangan: Fakta & Suara Warga di Daerah",
                                    "Liputan langsung kondisi terkini dan aspirasi masyarakat setempat.",
                                    "LAPORAN KHUSUS — Reporter Nous One TV meninjau langsung situasi di lapangan.\n\nTEMUAN LAPANGAN\nWarga menyampaikan bahwa...\n\nRESPONS PEMERINTAH\nPihak terkait menjadwalkan langkah penanganan pada...",
                                    "news",
                                    null
                                )
                            },
                            modifier = Modifier.testTag("template_laporan_lapangan")
                        ) {
                            Text("Laporan Lapangan")
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = {
                                onApplyTemplate(
                                    "Opini & Analisis Tajam: Membedah Kebijakan Publik",
                                    "Sudut pandang objektif dan analitis mengungkap kebenaran di balik isu strategis.",
                                    "ANALISIS REDAKSI — Berpikir tajam berarti melihat melampaui permukaan berita.\n\nARGUMENTASI UTAMA\n1. Konteks kebijakan saat ini...\n2. Alternatif solusi terukur...",
                                    "news",
                                    null
                                )
                            },
                            modifier = Modifier.testTag("template_opini")
                        ) {
                            Text("Opini")
                        }
                    }
                }
            }
        }
    }

    item {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Editor Artikel & Berita", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = title,
                    onValueChange = onTitleChange,
                    label = { Text("Judul Pos Berita (min. 5 karakter)") },
                    placeholder = { Text("Tambahkan judul berita utama...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("upload_title_input"),
                    maxLines = 3
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Permalink: ${ShareHelper.PORTAL_BASE_URL}/?artikel=$slugPreview",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                OutlinedTextField(
                    value = summary,
                    onValueChange = onSummaryChange,
                    label = { Text("Kutipan / Teras Berita (Excerpt)") },
                    placeholder = { Text("Ringkasan singkat yang muncul di feed dan link share...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("upload_summary_input"),
                    maxLines = 3
                )
            }
        }
    }

    item {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Blok Konten Redaksi", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val blocks = listOf(
                        Triple("+ Subjudul", Icons.Default.Title, "\n\nSUBJUDUL LIPUTAN\n"),
                        Triple("+ Kutipan", Icons.Default.FormatQuote, "\n\n\"Pernyataan resmi narasumber...\" — Narasumber.\n"),
                        Triple("+ Poin", Icons.AutoMirrored.Filled.FormatListBulleted, "\n• Poin utama laporan redaksi")
                    )
                    items(blocks) { (label, icon, snippet) ->
                        OutlinedButton(
                            onClick = { onContentChange(content + snippet) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(label, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                OutlinedTextField(
                    value = content,
                    onValueChange = onContentChange,
                    label = { Text("Isi Artikel Lengkap (min. 10 karakter)") },
                    placeholder = { Text("Ketik naskah berita atau sisipkan blok konten...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .testTag("upload_content_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "$wordCount kata • ${content.length} karakter",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Estimasi baca: $estMinutes mnt",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
private fun androidx.compose.foundation.lazy.LazyListScope.editorSidebarItems(
    title: String,
    summary: String,
    wordCount: Int,
    categories: List<Category>,
    selectedCat: Category?,
    onSelectCat: (Category) -> Unit,
    articleType: String,
    onArticleTypeChange: (String) -> Unit,
    postStatus: String,
    onStatusChange: (String) -> Unit,
    sendPushAlert: Boolean,
    onSendPushChange: (Boolean) -> Unit,
    sponsorName: String,
    onSponsorNameChange: (String) -> Unit,
    sponsorUrl: String,
    onSponsorUrlChange: (String) -> Unit,
    uploadedImageData: String?,
    isCompressingImage: Boolean,
    imageStatusError: String?,
    onPickPhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    videoStreamUrl: String,
    onVideoStreamUrlChange: (String) -> Unit,
    showVideoPreview: Boolean,
    onToggleVideoPreview: () -> Unit
) {
    item {
        val checks = listOf(
            "Judul kuat (min. 15 karakter)" to (title.trim().length >= 15),
            "Kutipan / teras berita jelas" to (summary.trim().length >= 10),
            "Naskah lengkap (min. 30 kata)" to (wordCount >= 30),
            "Gambar unggulan terpasang" to !uploadedImageData.isNullOrBlank(),
            "Kategori atau video siap tayang" to (selectedCat != null || videoStreamUrl.isNotBlank())
        )
        val passedCount = checks.count { it.second }
        val readinessProgress = passedCount / checks.size.toFloat()

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Skor Jangkauan & Kualitas Pos",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (passedCount >= 4) VerifiedEmerald.copy(alpha = 0.16f) else EditorialGold.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = "${(readinessProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (passedCount >= 4) VerifiedEmerald else EditorialGold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { readinessProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (passedCount >= 4) VerifiedEmerald else BroadcastElectricCyan
                )
                checks.forEach { (label, ok) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (ok) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (ok) VerifiedEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (ok) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    item {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Pengaturan Publikasi", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

                Text("Status Pos", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("published" to "Terbit", "draft" to "Draf", "archived" to "Arsip").forEach { (key, label) ->
                        FilterChip(
                            selected = postStatus == key,
                            onClick = { onStatusChange(key) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (key == "published") VerifiedEmerald else BroadcastNavy,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                Text("Format Pos", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("news" to "Berita", "headline" to "Berita Utama", "advertorial" to "Advertorial").forEach { (key, label) ->
                        FilterChip(
                            selected = articleType == key,
                            onClick = { onArticleTypeChange(key) },
                            label = { Text(label) }
                        )
                    }
                }

                Text("Kategori & Rubrik", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories, key = { it.id }) { cat ->
                        FilterChip(
                            selected = (selectedCat ?: categories.firstOrNull())?.id == cat.id,
                            onClick = { onSelectCat(cat) },
                            label = { Text(cat.name) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Kirim Push Alert Saat Terbit", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "Notifikasi real-time ke seluruh pembaca.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = sendPushAlert, onCheckedChange = onSendPushChange)
                }
            }
        }
    }

    if (articleType == "advertorial") {
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Mitra Sponsor Advertorial", style = MaterialTheme.typography.titleSmall, color = EditorialGold)
                    OutlinedTextField(
                        value = sponsorName,
                        onValueChange = onSponsorNameChange,
                        label = { Text("Nama Mitra / Pengiklan") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = sponsorUrl,
                        onValueChange = onSponsorUrlChange,
                        label = { Text("Tautan CTA Sponsor (https://...)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            }
        }
    }

    item {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Gambar Unggulan (Featured Image)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (uploadedImageData != null) {
                        IconButton(onClick = onRemovePhoto) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Hapus foto",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                if (uploadedImageData != null) {
                    ArticleMediaImage(
                        imageData = uploadedImageData,
                        categoryName = selectedCat?.name ?: "Berita",
                        articleType = articleType,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }

                OutlinedButton(
                    onClick = onPickPhoto,
                    enabled = !isCompressingImage,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pick_article_photo_button")
                ) {
                    if (isCompressingImage) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Mengompresi Foto...")
                    } else {
                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (uploadedImageData == null) "Unggah Foto dari Smartphone" else "Ganti Gambar Unggulan")
                    }
                }

                if (!imageStatusError.isNullOrBlank()) {
                    Text(imageStatusError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    item {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.VideoLibrary, contentDescription = null, tint = BroadcastLiveRed, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Blok Video Berita (MP4 / HLS)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }

                OutlinedTextField(
                    value = videoStreamUrl,
                    onValueChange = onVideoStreamUrlChange,
                    label = { Text("URL Stream Video Berita") },
                    placeholder = { Text("https://...mp4 atau .m3u8") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("upload_video_url_input"),
                    singleLine = true
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val presets = listOf(
                        "Studio Utama (HLS)" to VideoStreamHelper.STREAM_STUDIO_UTAMA_HLS,
                        "Laporan Ekonomi" to VideoStreamHelper.STREAM_SINTEL_MP4,
                        "Liputan Lapangan" to VideoStreamHelper.STREAM_BUNNY_MP4
                    )
                    items(presets) { (label, url) ->
                        FilterChip(
                            selected = videoStreamUrl == url,
                            onClick = { onVideoStreamUrlChange(url) },
                            label = { Text(label) }
                        )
                    }
                }

                if (videoStreamUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = onToggleVideoPreview,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.PlayCircle, contentDescription = null, tint = BroadcastLiveRed, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (showVideoPreview) "Tutup Pratinjau Video" else "Putar Pratinjau Video")
                    }
                }

                if (showVideoPreview && videoStreamUrl.isNotBlank()) {
                    WpInlineVideoPreview(
                        streamUrl = videoStreamUrl.trim(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
            }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun WpInlineVideoPreview(
    streamUrl: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val initialUrl = remember(streamUrl) {
        VideoStreamHelper.resolvePlayableUrl(streamUrl)
            .ifBlank { VideoStreamHelper.FALLBACK_STREAM_URL }
    }
    var currentUrl by remember(initialUrl) { mutableStateOf(initialUrl) }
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
                if (!attemptedFallback && currentUrl != VideoStreamHelper.FALLBACK_STREAM_URL) {
                    attemptedFallback = true
                    currentUrl = VideoStreamHelper.FALLBACK_STREAM_URL
                } else {
                    playbackError = "Video pratinjau gagal dimuat (${error.errorCodeName})."
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    playbackError = null
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    LaunchedEffect(currentUrl) {
        playbackError = null
        exoPlayer.setMediaItem(MediaItem.fromUri(currentUrl))
        exoPlayer.prepare()
        exoPlayer.play()
    }

    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    Box(modifier = modifier.background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = true
                }
            },
            update = { view -> view.player = exoPlayer },
            modifier = Modifier.fillMaxSize()
        )
        if (playbackError != null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.78f))
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = playbackError ?: "",
                    color = Color.White,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        playbackError = null
                        exoPlayer.setMediaItem(MediaItem.fromUri(currentUrl))
                        exoPlayer.prepare()
                        exoPlayer.play()
                    }
                ) {
                    Text("Putar Ulang", color = Color.White)
                }
            }
        }
    }
}
