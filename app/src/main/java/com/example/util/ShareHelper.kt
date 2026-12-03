package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.model.Article
import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ShareHelper {
    const val PORTAL_BASE_URL = "https://gen-lang-client-0170910655.web.app"

    fun buildArticleLink(articleId: String): String =
        "$PORTAL_BASE_URL/?artikel=${Uri.encode(articleId)}"

    fun buildLiveChannelLink(channelId: String): String =
        "$PORTAL_BASE_URL/?live=${Uri.encode(channelId)}"

    fun shareArticle(context: Context, article: Article, onShared: () -> Unit = {}) {
        val articleUrl = buildArticleLink(article.id)
        val shareText = buildString {
            append("[NOUS ONE TV - ${article.categoryName.uppercase()}]\n")
            append("${article.title}\n\n")
            append("${article.summary}\n\n")
            append("Baca artikel selengkapnya:\n$articleUrl")
            val videoUrl = article.videoStreamUrl
            if (!videoUrl.isNullOrBlank()) {
                append("\n\nTonton video liputan langsung:\n$videoUrl")
            }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, article.title)
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan tautan berita"))
        onShared()
    }

    fun shareVideoLink(
        context: Context,
        title: String,
        videoUrl: String,
        articleId: String,
        onShared: () -> Unit = {}
    ) {
        val articleUrl = buildArticleLink(articleId)
        val shareText = buildString {
            append("[VIDEO NOUS ONE TV]\n")
            append("$title\n\n")
            append("Tonton video langsung di browser:\n$videoUrl\n\n")
            append("Baca artikel terkait:\n$articleUrl")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Video: $title")
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan link video"))
        onShared()
    }

    fun shareLiveStream(
        context: Context,
        channelId: String,
        channelName: String,
        programTitle: String,
        streamUrl: String
    ) {
        val portalUrl = buildLiveChannelLink(channelId)
        val shareText = buildString {
            append("[LIVE TV NOUS ONE] $channelName\n")
            append("Program: \"$programTitle\"\n\n")
            append("Tonton langsung via link:\n$portalUrl\n\n")
            append("Stream langsung:\n$streamUrl")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Live Streaming $channelName")
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan link siaran langsung"))
    }

    fun copyLinkToClipboard(context: Context, label: String, url: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(label, url))
    }

    fun openExternalUrl(context: Context, url: String) {
        val safeUrl = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)))
        }
    }

    fun formatCompactNumber(value: Long): String {
        return when {
            value >= 1_000_000 -> String.format(Locale("id", "ID"), "%.1f Jt", value / 1_000_000.0)
            value >= 1_000 -> String.format(Locale("id", "ID"), "%.1f Rb", value / 1_000.0)
            else -> NumberFormat.getIntegerInstance(Locale("id", "ID")).format(value)
        }
    }

    fun formatTimestamp(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: Date()
        val diffMin = ((System.currentTimeMillis() - date.time) / 60_000L).coerceAtLeast(0L)
        return when {
            diffMin < 1L -> "Baru saja"
            diffMin < 60L -> "$diffMin mnt lalu"
            diffMin < 1_440L -> "${diffMin / 60L} jam lalu"
            else -> SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(date)
        }
    }
}
