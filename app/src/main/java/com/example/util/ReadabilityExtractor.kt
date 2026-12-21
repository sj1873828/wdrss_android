package com.example.util

import android.util.Log
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

object ReadabilityExtractor {

    private const val TAG = "ReadabilityExtractor"
    private val HORIZONTAL_SPACE_REGEX = Regex("[ \\t]+")
    private val EXCESS_NEWLINES_REGEX = Regex("\\n{3,}")
    private val UNWANTED_SELECTORS = arrayOf(
        "script", "style", "noscript", "iframe", "svg", "canvas", "object", "embed",
        "nav", "footer", "aside",
        "body > header", "#site-header", ".site-header", "#masthead", ".masthead-container",
        ".cookie-banner", "[class*='cookie']", "[id*='cookie']",
        ".ad-container", ".ad-banner", ".ad-box", ".ad-slot", ".adsbygoogle", ".advertisement",
        "[class^='ad-']", "[class*=' ad-']", "[class$='-ad']", "[id^='ad-']", "[id*='-ad-']",
        ".sidebar", "#sidebar", "[class*='sidebar']",
        ".social-share", ".share-buttons", "[class*='social-share']", "[class*='share-bar']",
        ".comments", "#comments", "[class*='comments']",
        ".popup", "#popup", ".newsletter", "#newsletter", ".modal", "#modal"
    )
    private val PREFERRED_SELECTORS = arrayOf(
        ".article-content",
        "article",
        "[itemprop='articleBody']",
        ".article-body",
        ".article__body",
        ".blob.js-post-images-container",
        ".entry-content",
        ".post-content",
        ".story-body",
        ".c-detail__body",
        ".c-entry-content",
        ".news-content",
        "#article-body",
        "#articleBody",
        "#main-content",
        "main",
        "[role='main']"
    )

    data class ExtractedArticle(
        val title: String,
        val text: String,
        val imageUrl: String? = null
    )

    fun extract(html: String, pageUrl: String? = null): ExtractedArticle {
        if (html.isBlank()) {
            return ExtractedArticle(title = "", text = "")
        }

        try {
            val doc: Document = if (!pageUrl.isNullOrBlank()) {
                Jsoup.parse(html, pageUrl)
            } else {
                Jsoup.parse(html)
            }

            // Extract title
            val metaTitle = doc.select("meta[property=og:title]").attr("content").ifBlank {
                doc.select("meta[name=twitter:title]").attr("content").ifBlank {
                    doc.title()
                }
            }

            // Extract hero image if available
            val heroImage = doc.select("meta[property=og:image]").attr("content").ifBlank {
                doc.select("meta[name=twitter:image]").attr("content").ifBlank {
                    doc.select("meta[itemprop=image]").attr("content").ifBlank {
                        doc.select("article img, main img, .article-body img").first()?.absUrl("src")
                    }
                }
            }.let { if (it.isNullOrBlank()) null else it }

            for (selector in UNWANTED_SELECTORS) {
                try {
                    doc.select(selector).remove()
                } catch (_: Exception) {}
            }

            var bestContainer: Element? = null
            for (selector in PREFERRED_SELECTORS) {
                val found = doc.select(selector)
                for (el in found) {
                    val textLen = el.text().length
                    if (textLen > 200) {
                        bestContainer = el
                        break
                    }
                }
                if (bestContainer != null) break
            }

            // Scoring heuristic if no preferred container found
            if (bestContainer == null) {
                var maxScore = 0
                val candidates = doc.select("div, section, article, main")
                for (candidate in candidates) {
                    val text = candidate.text()
                    val textLength = text.length
                    if (textLength < 150) continue

                    val paragraphs = candidate.select("p")
                    var score = 0

                    for (p in paragraphs) {
                        val pText = p.text().trim()
                        if (pText.length > 25) {
                            score += 25
                            score += pText.count { it == ',' || it == '.' || it == ';' }
                        }
                    }

                    // Penalize link density
                    val linksText = candidate.select("a").text().length
                    if (textLength > 0) {
                        val linkDensity = linksText.toDouble() / textLength.toDouble()
                        if (linkDensity > 0.4) {
                            score = (score * 0.2).toInt()
                        }
                    }

                    if (score > maxScore) {
                        maxScore = score
                        bestContainer = candidate
                    }
                }
            }

            val targetElement = bestContainer ?: doc.body() ?: doc

            // Check if there is an entradilla / lead summary outside targetElement
            val entradillaList = mutableListOf<String>()
            val entradillaElements = doc.select(".post-entradilla, .article-lead, .lead, .c-detail__lead, .entry-summary")
            if (entradillaElements.isNotEmpty()) {
                val targetText = targetElement.text()
                for (el in entradillaElements) {
                    val eText = el.text().trim()
                    if (eText.length >= 20 && !targetText.contains(eText)) {
                        entradillaList.add(eText)
                    }
                }
            }

            // Extract paragraphs, headings, blockquotes, lists from targetElement
            val contentElements = targetElement.select("h1, h2, h3, h4, h5, h6, p, blockquote, li")
            val cleanParagraphs = mutableListOf<String>()

            // Prepend lead entradilla if found
            cleanParagraphs.addAll(entradillaList)

            if (contentElements.isNotEmpty()) {
                for (el in contentElements) {
                    val pText = el.text().trim()
                    // Filter out short noise, social prompts, comment counts, author datelines
                    if (pText.length < 15 && !(el.tagName().startsWith("h") && pText.length >= 3)) {
                        continue
                    }
                    if (pText.startsWith("1 comentario") || pText.startsWith("Comentarios") ||
                        pText.startsWith("Compartir en ") || pText.contains("FacebookTwitter") ||
                        pText.startsWith("Imagen |") || pText.contains("Foto:") && pText.length < 40) {
                        continue
                    }
                    cleanParagraphs.add(pText)
                }
            }

            val fullText = if (cleanParagraphs.isNotEmpty()) {
                cleanParagraphs.distinct().joinToString("\n\n")
            } else {
                targetElement.wholeText()
                    .replace(HORIZONTAL_SPACE_REGEX, " ")
                    .replace(EXCESS_NEWLINES_REGEX, "\n\n")
                    .trim()
            }

            return ExtractedArticle(
                title = metaTitle.trim(),
                text = fullText.trim(),
                imageUrl = heroImage
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error in ReadabilityExtractor: ${e.message}", e)
            return ExtractedArticle(
                title = "",
                text = ""
            )
        }
    }
}
