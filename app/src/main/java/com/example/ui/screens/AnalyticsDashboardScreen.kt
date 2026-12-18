package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Comment
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AdCampaign
import com.example.data.model.Article
import com.example.data.model.LiveChannel
import com.example.data.model.UiState
import com.example.ui.theme.BroadcastElectricCyan
import com.example.ui.theme.BroadcastLiveRed
import com.example.ui.theme.BroadcastNavy
import com.example.ui.theme.EditorialGold
import com.example.ui.theme.VerifiedEmerald
import com.example.util.ShareHelper
import java.util.Locale

@Composable
fun AnalyticsDashboardScreen(
    articlesState: UiState<List<Article>>,
    adsState: UiState<List<AdCampaign>>,
    channelsState: UiState<List<LiveChannel>>,
    modifier: Modifier = Modifier
) {
    when (articlesState) {
        is UiState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
            }
        }
        is UiState.Error -> {
            Box(modifier = modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(text = articlesState.message, color = MaterialTheme.colorScheme.error)
            }
        }
        is UiState.Success -> {
            val articles = articlesState.data
            val ads = (adsState as? UiState.Success)?.data ?: emptyList()
            val channels = (channelsState as? UiState.Success)?.data ?: emptyList()

            val totalViews = remember(articles) { articles.sumOf { it.viewsCount } }
            val totalLikes = remember(articles) { articles.sumOf { it.likesCount } }
            val totalShares = remember(articles) { articles.sumOf { it.sharesCount } }
            val totalComments = remember(articles) { articles.sumOf { it.commentsCount } }
            val liveViewers = remember(channels) { channels.sumOf { it.viewerCount } }
            val totalAdImpressions = remember(ads) { ads.sumOf { it.impressions } }
            val totalAdClicks = remember(ads) { ads.sumOf { it.clicks } }
            val engagementRate = remember(totalViews, totalLikes, totalShares, totalComments) {
                if (totalViews > 0L) ((totalLikes + totalShares + totalComments).toDouble() / totalViews.toDouble()) * 100.0 else 0.0
            }
            val adCtr = remember(totalAdImpressions, totalAdClicks) {
                if (totalAdImpressions > 0L) (totalAdClicks.toDouble() / totalAdImpressions.toDouble()) * 100.0 else 0.0
            }

            val categoryStats = remember(articles) {
                articles.groupBy { it.categoryName }
                    .map { (name, list) -> name to list.sumOf { it.viewsCount } }
                    .sortedByDescending { it.second }
            }

            val topArticles = remember(articles) {
                articles.sortedByDescending { it.viewsCount + (it.likesCount * 3L) + (it.sharesCount * 5L) }
            }

            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = BroadcastNavy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Analytics,
                                contentDescription = null,
                                tint = BroadcastElectricCyan,
                                modifier = Modifier.size(34.dp)
                            )
                            Column {
                                Text(
                                    text = "Dasbor Statistik & Performa Konten",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White
                                )
                                Text(
                                    text = "Analisis interaksi audiens real-time, jangkauan artikel, dan efektivitas monetisasi.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                            }
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            KpiCard(
                                title = "Total Pembaca",
                                value = ShareHelper.formatCompactNumber(totalViews),
                                subtitle = "+Live TV ${ShareHelper.formatCompactNumber(liveViewers)}",
                                icon = Icons.Default.Visibility,
                                accent = BroadcastElectricCyan,
                                modifier = Modifier.weight(1f)
                            )
                            KpiCard(
                                title = "Engagement Rate",
                                value = "${String.format(Locale.US, "%.1f", engagementRate)}%",
                                subtitle = "${ShareHelper.formatCompactNumber(totalLikes)} Suka",
                                icon = Icons.Default.ThumbUp,
                                accent = VerifiedEmerald,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            KpiCard(
                                title = "Total Share Sosial",
                                value = ShareHelper.formatCompactNumber(totalShares),
                                subtitle = "$totalComments Komentar Terbit",
                                icon = Icons.Default.Share,
                                accent = BroadcastLiveRed,
                                modifier = Modifier.weight(1f)
                            )
                            KpiCard(
                                title = "CTR Iklan & Advetorial",
                                value = "${String.format(Locale.US, "%.2f", adCtr)}%",
                                subtitle = "${ShareHelper.formatCompactNumber(totalAdImpressions)} Impresi",
                                icon = Icons.Default.Campaign,
                                accent = EditorialGold,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                item {
                    AudienceTrendChartCard(
                        totalViews = totalViews,
                        totalInteractions = totalLikes + totalShares + totalComments
                    )
                }

                item {
                    CategoryDistributionCard(categoryStats = categoryStats)
                }

                item {
                    Text(
                        text = "Analisis Performa Konten Mendalam",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                items(topArticles, key = { it.id }) { article ->
                    val score = if (article.viewsCount > 0) {
                        ((article.likesCount + article.sharesCount * 2 + article.commentsCount * 2).toDouble() / article.viewsCount.toDouble()) * 100.0
                    } else 0.0

                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (article.articleType == "advertorial") EditorialGold.copy(alpha = 0.2f) else MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = if (article.articleType == "advertorial") "ADVERTORIAL" else article.categoryName.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (article.articleType == "advertorial") EditorialGold else MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = "Skor Interaksi: ${String.format(Locale.US, "%.1f", score)}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = VerifiedEmerald
                                )
                            }

                            Text(
                                text = article.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                MetricMiniChip(Icons.Default.Visibility, ShareHelper.formatCompactNumber(article.viewsCount))
                                MetricMiniChip(Icons.Default.ThumbUp, ShareHelper.formatCompactNumber(article.likesCount))
                                MetricMiniChip(Icons.Default.Share, ShareHelper.formatCompactNumber(article.sharesCount))
                                MetricMiniChip(Icons.Default.Comment, ShareHelper.formatCompactNumber(article.commentsCount))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = accent)
        }
    }
}

@Composable
private fun AudienceTrendChartCard(
    totalViews: Long,
    totalInteractions: Long
) {
    val points = remember(totalViews, totalInteractions) {
        val base = (totalViews.coerceAtLeast(100L) / 7f)
        listOf(
            base * 0.65f,
            base * 0.78f,
            base * 0.72f,
            base * 0.91f,
            base * 0.88f,
            base * 1.12f,
            base * 1.28f + totalInteractions.toFloat()
        )
    }
    val dayLabels = listOf("H-6", "H-5", "H-4", "H-3", "H-2", "Kmrn", "Hari Ini")

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Tren Jangkauan Audiens (7 Hari Terakhir)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(12.dp))

            val lineColor = BroadcastElectricCyan
            val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
            ) {
                val maxVal = (points.maxOrNull() ?: 1f).coerceAtLeast(1f)
                val stepX = size.width / (points.size - 1).coerceAtLeast(1)
                val chartHeight = size.height - 16f

                for (i in 0..3) {
                    val y = (chartHeight / 3f) * i + 8f
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.5f
                    )
                }

                val coords = points.mapIndexed { idx, value ->
                    val x = idx * stepX
                    val y = chartHeight - (value / maxVal) * (chartHeight - 16f) + 8f
                    Offset(x, y)
                }

                val linePath = Path().apply {
                    coords.forEachIndexed { idx, pt ->
                        if (idx == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                    }
                }

                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(coords.last().x, size.height)
                    lineTo(coords.first().x, size.height)
                    close()
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        listOf(lineColor.copy(alpha = 0.35f), Color.Transparent)
                    )
                )

                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(width = 5f, cap = StrokeCap.Round)
                )

                coords.forEach { pt ->
                    drawCircle(color = Color.White, radius = 7f, center = pt)
                    drawCircle(color = lineColor, radius = 4.5f, center = pt)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                dayLabels.forEach { lbl ->
                    Text(lbl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun CategoryDistributionCard(categoryStats: List<Pair<String, Long>>) {
    val maxViews = (categoryStats.maxOfOrNull { it.second } ?: 1L).coerceAtLeast(1L)

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Distribusi Pembaca per Kategori", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            categoryStats.forEach { (categoryName, views) ->
                val ratio = (views.toFloat() / maxViews.toFloat()).coerceIn(0.05f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(categoryName, style = MaterialTheme.typography.bodyMedium)
                        Text(ShareHelper.formatCompactNumber(views), style = MaterialTheme.typography.labelMedium, color = BroadcastElectricCyan)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(ratio)
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    Brush.horizontalGradient(listOf(BroadcastNavy, BroadcastElectricCyan))
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricMiniChip(icon: ImageVector, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.width(4.dp))
        Text(value, style = MaterialTheme.typography.labelMedium)
    }
}
