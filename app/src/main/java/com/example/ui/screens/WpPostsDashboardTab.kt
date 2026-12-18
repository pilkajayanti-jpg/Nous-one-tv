package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.data.model.Article
import com.example.data.model.UiState
import com.example.ui.components.ArticleMediaImage
import com.example.ui.theme.BroadcastDeepBlue
import com.example.ui.theme.BroadcastElectricCyan
import com.example.ui.theme.BroadcastLiveRed
import com.example.ui.theme.BroadcastNavy
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.VerifiedEmerald
import com.example.util.PrintHelper
import com.example.util.ShareHelper

@Composable
fun WpPostsDashboardTab(
    myArticlesState: UiState<List<Article>>,
    publishedArticlesState: UiState<List<Article>>,
    onCreateNewPost: () -> Unit,
    onEditPost: (Article) -> Unit,
    onUpdateStatus: (String, String) -> Unit,
    onDeletePost: (String) -> Unit,
    onOpenPreviewArticle: (Article) -> Unit,
    onCopyPostLink: (Article) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("ALL") }
    var articlePendingDelete by remember { mutableStateOf<Article?>(null) }

    val myList = (myArticlesState as? UiState.Success)?.data ?: emptyList()
    val pubList = (publishedArticlesState as? UiState.Success)?.data ?: emptyList()
    val combinedPosts = remember(myList, pubList) {
        (myList + pubList).distinctBy { it.id }
    }

    val publishedCount = combinedPosts.count { it.status == "published" }
    val draftCount = combinedPosts.count { it.status == "draft" }
    val videoCount = combinedPosts.count { !it.videoStreamUrl.isNullOrBlank() }
    val archivedCount = combinedPosts.count { it.status == "archived" }

    val filteredPosts = remember(combinedPosts, searchQuery, statusFilter) {
        combinedPosts.filter { post ->
            val matchesFilter = when (statusFilter) {
                "published" -> post.status == "published"
                "draft" -> post.status == "draft"
                "video" -> !post.videoStreamUrl.isNullOrBlank()
                "archived" -> post.status == "archived"
                else -> true
            }
            val matchesSearch = searchQuery.isBlank() ||
                post.title.contains(searchQuery, ignoreCase = true) ||
                post.categoryName.contains(searchQuery, ignoreCase = true) ||
                post.authorName.contains(searchQuery, ignoreCase = true)
            matchesFilter && matchesSearch
        }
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
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "NOUS ONE CMS • DASBOR POS",
                                style = MaterialTheme.typography.labelSmall,
                                color = BroadcastElectricCyan
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Kelola Artikel & Video Berita",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Button(
                            onClick = onCreateNewPost,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BroadcastElectricCyan,
                                contentColor = BroadcastNavy
                            ),
                            modifier = Modifier.testTag("wp_add_new_post_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Pos Baru")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WpStatBox("Total Pos", combinedPosts.size.toString(), Color.White, Modifier.weight(1f))
                        WpStatBox("Terbit", publishedCount.toString(), VerifiedEmerald, Modifier.weight(1f))
                        WpStatBox("Draf", draftCount.toString(), EditorialGold, Modifier.weight(1f))
                        WpStatBox("Video", videoCount.toString(), BroadcastElectricCyan, Modifier.weight(1f))
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wp_posts_search_input"),
                placeholder = { Text("Cari pos berdasarkan judul, kategori, atau jurnalis...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Bersihkan")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val filters = listOf(
                    Triple("ALL", "Semua (${combinedPosts.size})", BroadcastNavy),
                    Triple("published", "Terbit ($publishedCount)", VerifiedEmerald),
                    Triple("draft", "Draf ($draftCount)", EditorialGold),
                    Triple("video", "Video ($videoCount)", BroadcastLiveRed),
                    Triple("archived", "Arsip ($archivedCount)", BroadcastDeepBlue)
                )
                items(filters) { (key, label, activeColor) ->
                    FilterChip(
                        selected = statusFilter == key,
                        onClick = { statusFilter = key },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = activeColor,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        if (myArticlesState is UiState.Loading && combinedPosts.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
                }
            }
        } else if (filteredPosts.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Article,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(42.dp)
                        )
                        Text("Belum ada pos pada filter ini", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Klik 'Pos Baru' untuk menulis berita atau menambahkan video liputan seperti di WordPress.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = onCreateNewPost) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tulis Pos Sekarang")
                        }
                    }
                }
            }
        } else {
            items(filteredPosts, key = { it.id }) { post ->
                WpPostRowCard(
                    post = post,
                    onEdit = { onEditPost(post) },
                    onTogglePublish = {
                        val nextStatus = if (post.status == "published") "draft" else "published"
                        onUpdateStatus(post.id, nextStatus)
                    },
                    onPreview = { onOpenPreviewArticle(post) },
                    onCopyLink = {
                        val link = ShareHelper.buildArticleLink(post.id)
                        ShareHelper.copyLinkToClipboard(context, post.title, link)
                        onCopyPostLink(post)
                    },
                    onPrint = {
                        PrintHelper.printArticle(context, post)
                    },
                    onDelete = { articlePendingDelete = post }
                )
            }
        }
    }

    val targetDelete = articlePendingDelete
    if (targetDelete != null) {
        AlertDialog(
            onDismissRequest = { articlePendingDelete = null },
            title = { Text("Hapus Pos Berita?") },
            text = {
                Text("Pos \"${targetDelete.title}\" akan dihapus permanen dari portal dan dasbor redaksi.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePost(targetDelete.id)
                        articlePendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BroadcastLiveRed)
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { articlePendingDelete = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun WpStatBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.08f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun WpPostRowCard(
    post: Article,
    onEdit: () -> Unit,
    onTogglePublish: () -> Unit,
    onPreview: () -> Unit,
    onCopyLink: () -> Unit,
    onPrint: () -> Unit,
    onDelete: () -> Unit
) {
    val statusColor = when (post.status) {
        "published" -> VerifiedEmerald
        "draft" -> EditorialGold
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusLabel = when (post.status) {
        "published" -> "TERBIT"
        "draft" -> "DRAF"
        else -> "ARSIP"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .testTag("wp_post_row_${post.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 86.dp, height = 72.dp)
                        .clip(RoundedCornerShape(10.dp))
                ) {
                    ArticleMediaImage(
                        imageData = post.imageData,
                        categoryName = post.categoryName,
                        articleType = post.articleType,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (!post.videoStreamUrl.isNullOrBlank()) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayCircle,
                                contentDescription = "Video",
                                tint = BroadcastElectricCyan,
                                modifier = Modifier
                                    .padding(2.dp)
                                    .size(14.dp)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = statusColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = post.categoryName.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        if (!post.videoStreamUrl.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = BroadcastLiveRed
                            ) {
                                Text(
                                    text = "VIDEO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = post.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = "${post.authorName} • ${ShareHelper.formatTimestamp(post.createdAt)} • ${ShareHelper.formatCompactNumber(post.viewsCount)} dibaca",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("wp_edit_post_${post.id}")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Sunting", style = MaterialTheme.typography.labelMedium)
                }

                if (post.status != "archived") {
                    OutlinedButton(
                        onClick = onTogglePublish,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Publish, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (post.status == "published") "Jadikan Draf" else "Terbitkan",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                if (post.status == "published") {
                    IconButton(onClick = onPreview, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Default.Visibility,
                            contentDescription = "Lihat Pos",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onCopyLink, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = Icons.Default.Link,
                            contentDescription = "Salin Link Pos",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onPrint,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("wp_print_post_${post.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Print,
                        contentDescription = "Cetak Berita",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Hapus Pos",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
