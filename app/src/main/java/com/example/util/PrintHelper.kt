package com.example.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.print.PrintAttributes
import android.print.PrintManager
import android.text.TextUtils
import android.util.Base64
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.R
import com.example.data.model.Article
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PrintHelper {
    private var activeWebView: WebView? = null
    @Volatile
    private var cachedLogoDataUri: String? = null

    private fun getLogoDataUri(context: Context): String? {
        cachedLogoDataUri?.let { return it }
        return runCatching {
            val raw = BitmapFactory.decodeResource(context.resources, R.drawable.logo_nous_one_tv) ?: return null
            val targetWidth = 280
            val targetHeight = (raw.height.toFloat() * targetWidth / raw.width.coerceAtLeast(1)).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(raw, targetWidth, targetHeight, true)
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.PNG, 95, out)
            if (scaled != raw) scaled.recycle()
            raw.recycle()
            val encoded = "data:image/png;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            cachedLogoDataUri = encoded
            encoded
        }.getOrNull()
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    fun printArticle(
        context: Context,
        article: Article,
        onResult: (Result<Unit>) -> Unit = {}
    ) {
        val hostContext = context.findActivity() ?: context
        val printManager = hostContext.getSystemService(Context.PRINT_SERVICE) as? PrintManager
        if (printManager == null) {
            onResult(Result.failure(IllegalStateException("Layanan cetak tidak tersedia di perangkat ini.")))
            return
        }

        runCatching {
            val webView = WebView(hostContext).apply {
                settings.javaScriptEnabled = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.loadsImagesAutomatically = true
            }
            activeWebView = webView

            var printStarted = false
            webView.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String?) {
                    if (printStarted) return
                    printStarted = true
                    runCatching {
                        val safeSlug = article.title
                            .replace(Regex("[^A-Za-z0-9\\s-]"), "")
                            .trim()
                            .take(40)
                            .ifBlank { article.id }
                        val jobName = "NousOneTV - $safeSlug"
                        val adapter = view.createPrintDocumentAdapter(jobName)
                        val attributes = PrintAttributes.Builder()
                            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                            .build()
                        printManager.print(jobName, adapter, attributes)
                        activeWebView = null
                        onResult(Result.success(Unit))
                    }.onFailure { err ->
                        activeWebView = null
                        onResult(Result.failure(err))
                    }
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    if (request?.isForMainFrame == true && !printStarted) {
                        activeWebView = null
                        onResult(Result.failure(IllegalStateException("Gagal menyiapkan halaman cetak.")))
                    }
                }
            }

            val logoDataUri = getLogoDataUri(hostContext)
            val html = buildPrintableHtml(article, logoDataUri)
            webView.loadDataWithBaseURL(ShareHelper.PORTAL_BASE_URL, html, "text/html", "UTF-8", null)
        }.onFailure { err ->
            activeWebView = null
            onResult(Result.failure(err))
        }
    }

    private fun buildPrintableHtml(article: Article, logoDataUri: String? = null): String {
        val localeId = Locale("id", "ID")
        val printedAt = SimpleDateFormat("dd MMMM yyyy, HH:mm 'WIB'", localeId).format(Date())
        val publishedDate = SimpleDateFormat("dd MMMM yyyy, HH:mm 'WIB'", localeId)
            .format(article.createdAt?.toDate() ?: Date())

        val categoryLabel = if (article.articleType == "advertorial") {
            "ADVERTORIAL BERBAYAR"
        } else {
            article.categoryName.uppercase(localeId)
        }
        val titleEsc = TextUtils.htmlEncode(article.title)
        val authorEsc = TextUtils.htmlEncode(article.authorName)
        val summaryEsc = TextUtils.htmlEncode(article.summary)
        val categoryEsc = TextUtils.htmlEncode(categoryLabel)
        val articleLink = ShareHelper.buildArticleLink(article.id)
        val linkEsc = TextUtils.htmlEncode(articleLink)

        val safeImageSrc = article.imageData?.trim()?.takeIf {
            it.startsWith("data:image/") || it.startsWith("https://") || it.startsWith("http://")
        }
        val imageHtml = if (!safeImageSrc.isNullOrBlank()) {
            val safeAttr = TextUtils.htmlEncode(safeImageSrc)
            """<figure class="hero"><img src="$safeAttr" alt="$titleEsc" /></figure>"""
        } else {
            ""
        }

        val sponsorHtml = if (article.articleType == "advertorial" && !article.sponsorName.isNullOrBlank()) {
            """<div class="sponsor">Disponsori oleh <strong>${TextUtils.htmlEncode(article.sponsorName)}</strong></div>"""
        } else {
            ""
        }

        val videoNoteHtml = if (!article.videoStreamUrl.isNullOrBlank()) {
            val videoUrlEsc = TextUtils.htmlEncode(article.videoStreamUrl)
            """<div class="video-ref"><strong>Tayangan Video Terkait:</strong> $videoUrlEsc</div>"""
        } else {
            ""
        }

        val paragraphsHtml = article.content
            .split(Regex("\\n+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n") { para ->
                val encoded = TextUtils.htmlEncode(para)
                if (para.startsWith("•") || para.startsWith("- ")) {
                    """<p class="bullet">$encoded</p>"""
                } else {
                    """<p>$encoded</p>"""
                }
            }

        return """
            <!DOCTYPE html>
            <html lang="id">
            <head>
              <meta charset="UTF-8" />
              <style>
                @page { margin: 18mm 16mm; }
                body {
                  font-family: 'Georgia', 'Times New Roman', serif;
                  color: #111827;
                  line-height: 1.65;
                  font-size: 11.5pt;
                  margin: 0;
                  padding: 0;
                }
                .masthead {
                  border-bottom: 3px solid #0B192C;
                  padding-bottom: 10px;
                  margin-bottom: 16px;
                  display: flex;
                  justify-content: space-between;
                  align-items: flex-end;
                  font-family: sans-serif;
                }
                .brand-logo {
                  height: 44px;
                  width: auto;
                  display: block;
                  margin-bottom: 4px;
                }
                .brand {
                  font-size: 20pt;
                  font-weight: 900;
                  color: #0B192C;
                  letter-spacing: 0.5px;
                }
                .brand span {
                  background: #E50914;
                  color: #ffffff;
                  padding: 2px 7px;
                  border-radius: 4px;
                  margin-left: 3px;
                }
                .tagline {
                  font-size: 8.5pt;
                  color: #475569;
                  margin-top: 2px;
                }
                .print-date {
                  font-size: 8.5pt;
                  color: #475569;
                  text-align: right;
                }
                .badge {
                  display: inline-block;
                  font-family: sans-serif;
                  font-size: 8.5pt;
                  font-weight: 700;
                  color: #0B192C;
                  background: #E0F7FA;
                  border: 1px solid #00B4D8;
                  padding: 3px 9px;
                  border-radius: 4px;
                  margin-bottom: 10px;
                }
                h1 {
                  font-size: 21pt;
                  line-height: 1.25;
                  color: #0B192C;
                  margin: 0 0 10px 0;
                }
                .meta {
                  font-family: sans-serif;
                  font-size: 9pt;
                  color: #475569;
                  border-top: 1px solid #E2E8F0;
                  border-bottom: 1px solid #E2E8F0;
                  padding: 7px 0;
                  margin-bottom: 14px;
                }
                .sponsor {
                  font-family: sans-serif;
                  font-size: 9.5pt;
                  background: #FEF3C7;
                  border-left: 4px solid #F59E0B;
                  padding: 8px 12px;
                  margin-bottom: 14px;
                }
                .hero {
                  margin: 0 0 14px 0;
                  text-align: center;
                }
                .hero img {
                  max-width: 100%;
                  max-height: 260px;
                  object-fit: cover;
                  border-radius: 6px;
                }
                .summary {
                  font-family: sans-serif;
                  font-size: 10.5pt;
                  font-weight: 600;
                  background: #F8FAFC;
                  border-left: 4px solid #00B4D8;
                  padding: 10px 14px;
                  margin-bottom: 16px;
                  color: #1E293B;
                }
                .body p {
                  margin: 0 0 11px 0;
                  text-align: justify;
                }
                .body p.bullet {
                  padding-left: 12px;
                }
                .video-ref {
                  font-family: sans-serif;
                  font-size: 9pt;
                  color: #334155;
                  background: #F1F5F9;
                  padding: 8px 12px;
                  border-radius: 6px;
                  margin-top: 14px;
                  word-break: break-all;
                }
                .footer {
                  margin-top: 24px;
                  padding-top: 10px;
                  border-top: 1.5px solid #CBD5E1;
                  font-family: sans-serif;
                  font-size: 8.5pt;
                  color: #64748B;
                }
              </style>
            </head>
            <body>
              <div class="masthead">
                <div>
                  ${if (!logoDataUri.isNullOrBlank()) """<img class="brand-logo" src="$logoDataUri" alt="NOUS1" />""" else """<div class="brand">NOUS ONE <span>TV</span></div>"""}
                  <div class="tagline">Berpikir Tajam, Mengungkap Kebenaran • Edisi Cetak Digital</div>
                </div>
                <div class="print-date">
                  Dicetak pada:<br />
                  <strong>${TextUtils.htmlEncode(printedAt)}</strong>
                </div>
              </div>

              <div class="badge">$categoryEsc</div>
              <h1>$titleEsc</h1>

              <div class="meta">
                Oleh <strong>$authorEsc</strong> • Diterbitkan ${TextUtils.htmlEncode(publishedDate)} • Estimasi baca ${article.readMinutes} menit
              </div>

              $sponsorHtml
              $imageHtml

              <div class="summary">$summaryEsc</div>
              <div class="body">$paragraphsHtml</div>

              $videoNoteHtml

              <div class="footer">
                <strong>PT Media Cakrawala Nous Nusantara — Redaksi Nous One TV</strong><br />
                Tautan resmi artikel: $linkEsc
              </div>
            </body>
            </html>
        """.trimIndent()
    }
}
