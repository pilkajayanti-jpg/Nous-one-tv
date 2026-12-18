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
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AdCampaign
import com.example.data.model.Article
import com.example.data.model.Bookmark
import com.example.data.model.Category
import com.example.data.model.LiveChannel
import com.example.data.model.UiState
import com.example.ui.components.ArticleMediaImage
import com.example.ui.components.ArticleNewsCard
import com.example.ui.components.BreakingNewsTickerBar
import com.example.ui.components.ResponsiveNativeAdCard
import com.example.ui.theme.BroadcastElectricCyan
import com.example.ui.theme.BroadcastLiveRed
import com.example.ui.theme.BroadcastNavy
import com.example.ui.theme.EditorialGold
import com.example.util.ShareHelper

@Composable
fun HomeNewsScreen(
    articlesState: UiState<List<Article>>,
    categoriesState: UiState<List<Category>>,
    adsState: UiState<List<AdCampaign>>,
    channelsState: UiState<List<LiveChannel>>,
    bookmarksState: UiState<List<Bookmark>>,
    selectedCategoryId: String,
    searchQuery: String,
    showBookmarksOnly: Boolean,
    isSignedIn: Boolean,
    onSelectCategory: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleBookmarksOnly: () -> Unit,
    onOpenArticle: (Article) -> Unit,
    onToggleBookmark: (Article, Boolean) -> Unit,
    onShareArticle: (Article) -> Unit,
    onCopyArticleLink: (Article) -> Unit,
    onAdImpression: (String) -> Unit,
    onAdClick: (AdCampaign) -> Unit,
    onOpenLiveTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bookmarkedIds = remember(bookmarksState) {
        (bookmarksState as? UiState.Success)?.data?.map { it.articleId }?.toSet() ?: emptySet()
    }
    val categories = (categoriesState as? UiState.Success)?.data ?: emptyList()
    val ads = (adsState as? UiState.Success)?.data ?: emptyList()
    val tickerText = (channelsState as? UiState.Success)?.data?.firstOrNull()?.tickerText
        ?: "Selamat datang di Nous One TV — Berpikir Tajam, Mengungkap Kebenaran. Saksikan siaran langsung 24 jam."

    Column(modifier = modifier.fillMaxSize()) {
        BreakingNewsTickerBar(
            tickerText = tickerText,
            onClick = onOpenLiveTab
        )

        when (articlesState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
                }
            }

            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = articlesState.message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            is UiState.Success -> {
                val allArticles = articlesState.data
                val filteredArticles = remember(allArticles, selectedCategoryId, searchQuery, showBookmarksOnly, bookmarkedIds) {
                    allArticles.filter { article ->
                        val matchesCat = selectedCategoryId == "ALL" || article.categoryId == selectedCategoryId
                        val matchesSearch = searchQuery.isBlank() ||
                            article.title.contains(searchQuery, ignoreCase = true) ||
                            article.summary.contains(searchQuery, ignoreCase = true) ||
                            article.categoryName.contains(searchQuery, ignoreCase = true)
                        val matchesBookmark = !showBookmarksOnly || bookmarkedIds.contains(article.id)
                        matchesCat && matchesSearch && matchesBookmark
                    }
                }
                val headlines = remember(allArticles) {
                    allArticles.filter { it.articleType == "headline" }.ifEmpty { allArticles.take(3) }
                }
                val feedAds = remember(ads) { ads.filter { it.placement == "feed" || it.placement == "banner" } }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChange,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("news_search_input"),
                                placeholder = { Text("Cari berita utama, topik, atau kategori...") },
                                leadingIcon = {
                                    Icon(Icons.Default.Search, contentDescription = null)
                                },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { onSearchQueryChange("") }) {
                                            Icon(Icons.Default.Close, contentDescription = "Hapus pencarian")
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp)
                            )

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                item {
                                    FilterChip(
                                        selected = selectedCategoryId == "ALL" && !showBookmarksOnly,
                                        onClick = {
                                            if (showBookmarksOnly) onToggleBookmarksOnly()
                                            onSelectCategory("ALL")
                                        },
                                        label = { Text("Semua Berita") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = BroadcastNavy,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                                if (isSignedIn) {
                                    item {
                                        FilterChip(
                                            selected = showBookmarksOnly,
                                            onClick = onToggleBookmarksOnly,
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Default.Bookmark,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            label = { Text("Disimpan (${bookmarkedIds.size})") },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.secondary,
                                                selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                                            )
                                        )
                                    }
                                }
                                items(categories, key = { it.id }) { cat ->
                                    FilterChip(
                                        selected = selectedCategoryId == cat.id,
                                        onClick = { onSelectCategory(cat.id) },
                                        label = { Text(cat.name) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = BroadcastElectricCyan,
                                            selectedLabelColor = BroadcastNavy
                                        )
                                    )
                                }
                            }
                        }
                    }

                    if (selectedCategoryId == "ALL" && searchQuery.isBlank() && !showBookmarksOnly && headlines.isNotEmpty()) {
                        item {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.TrendingUp,
                                            contentDescription = null,
                                            tint = BroadcastLiveRed,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "BERITA UTAMA",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                    Text(
                                        text = "Pilihan Redaksi",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(headlines, key = { "hero_${it.id}" }) { hero ->
                                        HeadlineHeroCard(
                                            article = hero,
                                            onClick = { onOpenArticle(hero) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (showBookmarksOnly) "ARTIKEL TERSIMPAN" else "ARTIKEL TERBARU",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "${filteredArticles.size} berita",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (filteredArticles.isEmpty()) {
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Newspaper,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "Belum ada berita pada filter ini",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Coba pilih kategori lain atau ketuk tombol Tulis Berita untuk menerbitkan berita baru.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        filteredArticles.forEachIndexed { index, article ->
                            item(key = article.id) {
                                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    ArticleNewsCard(
                                        article = article,
                                        isBookmarked = bookmarkedIds.contains(article.id),
                                        isSignedIn = isSignedIn,
                                        onClick = { onOpenArticle(article) },
                                        onBookmarkClick = {
                                            onToggleBookmark(article, bookmarkedIds.contains(article.id))
                                        },
                                        onCopyLinkClick = {
                                            val link = ShareHelper.buildArticleLink(article.id)
                                            ShareHelper.copyLinkToClipboard(context, article.title, link)
                                            onCopyArticleLink(article)
                                        },
                                        onShareClick = {
                                            ShareHelper.shareArticle(context, article) {
                                                onShareArticle(article)
                                            }
                                        }
                                    )
                                }
                            }

                            if (feedAds.isNotEmpty() && (index + 1) % 3 == 0) {
                                val ad = feedAds[((index + 1) / 3 - 1) % feedAds.size]
                                item(key = "ad_slot_${index}_${ad.id}") {
                                    LaunchedEffect(ad.id) {
                                        onAdImpression(ad.id)
                                    }
                                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                        ResponsiveNativeAdCard(
                                            ad = ad,
                                            onAdClick = {
                                                onAdClick(ad)
                                                ShareHelper.openExternalUrl(context, ad.targetUrl)
                                            }
                                        )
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
private fun HeadlineHeroCard(
    article: Article,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .width(308.dp)
            .height(224.dp)
            .clickable(onClick = onClick)
            .testTag("headline_hero_${article.id}"),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            ArticleMediaImage(
                imageData = article.imageData,
                categoryName = article.categoryName,
                articleType = article.articleType,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.12f),
                                Color.Black.copy(alpha = 0.45f),
                                Color(0xFF060E1B).copy(alpha = 0.94f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = BroadcastLiveRed
                    ) {
                        Text(
                            text = "HEADLINE",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (article.articleType == "advertorial") EditorialGold else BroadcastElectricCyan
                    ) {
                        Text(
                            text = article.categoryName.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = BroadcastNavy,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (!article.videoStreamUrl.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color.Black.copy(alpha = 0.7f)
                        ) {
                            Text(
                                text = "VIDEO",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Column {
                    Text(
                        text = article.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${article.authorName} • ${ShareHelper.formatCompactNumber(article.viewsCount)} dibaca • ${article.readMinutes} mnt",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.82f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
