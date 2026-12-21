package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.data.model.Article
import com.example.ui.components.formatTimeAgo
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkCardBorder
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WdAccentBlue
import com.example.ui.theme.WdAccentYellow
import com.example.ui.theme.WdRed

private enum class OrgCastView {
    PLAYLIST,
    NOW_PLAYING,
    LYRICS
}

@Composable
fun TtsPlaylistScreen(
    playlist: List<Article>,
    currentArticleHash: String?,
    currentArticleIndex: Int,
    isSpeaking: Boolean,
    currentParagraphIndex: Int,
    activeChunks: List<String>,
    ttsSpeed: Float,
    isAiSummariesOnly: Boolean,
    redownloadingArticleHash: String? = null,
    onToggleAiSummariesOnly: () -> Unit,
    onPlayPause: () -> Unit,
    onPlayItem: (Int) -> Unit,
    onNextArticle: () -> Unit,
    onPrevArticle: () -> Unit,
    onNextChunk: () -> Unit,
    onPrevChunk: () -> Unit,
    onSeekChunk: (Int) -> Unit,
    onCycleSpeed: () -> Unit,
    onRemoveItem: (String) -> Unit,
    onClearPlaylist: () -> Unit,
    onClose: () -> Unit,
    onLoadWebDavArticles: () -> Unit = {},
    onRedownloadArticle: (Article) -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler {
        onClose()
    }

    LaunchedEffect(Unit) {
        onLoadWebDavArticles()
    }

    var activeView by remember { mutableStateOf(OrgCastView.PLAYLIST) }
    var searchQuery by remember { mutableStateOf("") }

    val currentArticle = playlist.getOrNull(currentArticleIndex)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0D0D0F))
            .testTag("orgcast_spa_screen")
    ) {
        // Main View Content
        when (activeView) {
            OrgCastView.PLAYLIST -> {
                PlaylistView(
                    playlist = playlist,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    currentArticleHash = currentArticleHash,
                    isSpeaking = isSpeaking,
                    isAiSummariesOnly = isAiSummariesOnly,
                    redownloadingArticleHash = redownloadingArticleHash,
                    onToggleAiSummariesOnly = onToggleAiSummariesOnly,
                    onPlayItem = { index ->
                        onPlayItem(index)
                        activeView = OrgCastView.NOW_PLAYING
                    },
                    onRemoveItem = onRemoveItem,
                    onClearPlaylist = onClearPlaylist,
                    onClose = onClose,
                    onRedownloadArticle = onRedownloadArticle
                )
            }
            OrgCastView.NOW_PLAYING -> {
                NowPlayingView(
                    article = currentArticle,
                    isSpeaking = isSpeaking,
                    currentParagraphIndex = currentParagraphIndex,
                    activeChunks = activeChunks,
                    ttsSpeed = ttsSpeed,
                    isAiSummariesOnly = isAiSummariesOnly,
                    isDownloading = currentArticle != null && redownloadingArticleHash == currentArticle.hash,
                    onPlayPause = onPlayPause,
                    onNextArticle = onNextArticle,
                    onPrevArticle = onPrevArticle,
                    onNextChunk = onNextChunk,
                    onPrevChunk = onPrevChunk,
                    onCycleSpeed = onCycleSpeed,
                    onClose = onClose,
                    onRedownload = {
                        currentArticle?.let { onRedownloadArticle(it) }
                    }
                )
            }
            OrgCastView.LYRICS -> {
                LyricsKaraokeView(
                    article = currentArticle,
                    isSpeaking = isSpeaking,
                    currentParagraphIndex = currentParagraphIndex,
                    activeChunks = activeChunks,
                    onSeekChunk = onSeekChunk,
                    onPlayPause = onPlayPause,
                    onNextChunk = onNextChunk,
                    onPrevChunk = onPrevChunk,
                    onClose = onClose
                )
            }
        }

        // Floating Bottom Navigation Pill Bar (OrgCast Style)
        FloatingNavBar(
            activeView = activeView,
            onSelectView = { activeView = it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp)
        )
    }
}

// -------------------------------------------------------------
// 1. PLAYLIST VIEW
// -------------------------------------------------------------
@Composable
private fun PlaylistView(
    playlist: List<Article>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    currentArticleHash: String?,
    isSpeaking: Boolean,
    isAiSummariesOnly: Boolean,
    redownloadingArticleHash: String? = null,
    onToggleAiSummariesOnly: () -> Unit,
    onPlayItem: (Int) -> Unit,
    onRemoveItem: (String) -> Unit,
    onClearPlaylist: () -> Unit,
    onClose: () -> Unit,
    onRedownloadArticle: (Article) -> Unit = {}
) {
    val filteredList = remember(playlist, searchQuery) {
        if (searchQuery.isBlank()) playlist else {
            playlist.filter {
                it.title.contains(searchQuery, ignoreCase = true) ||
                        it.sourceTitle.contains(searchQuery, ignoreCase = true) ||
                        (it.aiSummary ?: "").contains(searchQuery, ignoreCase = true)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 85.dp)
    ) {
        // Top Floating Action Buttons Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Mode toggle: Resúmenes IA vs Artículos
            Button(
                onClick = onToggleAiSummariesOnly,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isAiSummariesOnly) WdAccentYellow else Color(0xFF1E1E24)
                ),
                shape = RoundedCornerShape(20.dp),
                border = if (isAiSummariesOnly) null else androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("toggle_ai_summaries_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Psychology,
                    contentDescription = null,
                    tint = if (isAiSummariesOnly) Color.Black else WdAccentYellow,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isAiSummariesOnly) "Resúmenes IA (Activo)" else "Resúmenes IA",
                    color = if (isAiSummariesOnly) Color.Black else Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (playlist.isNotEmpty()) {
                    IconButton(
                        onClick = onClearPlaylist,
                        modifier = Modifier
                            .size(38.dp)
                            .background(Color(0xFF1E1E24), CircleShape)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Limpiar lista", tint = WdRed, modifier = Modifier.size(18.dp))
                    }
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(38.dp)
                        .background(Color(0xFF1E1E24), CircleShape)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Header Title
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
            Text(
                text = "OrgCast. Artículos",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                letterSpacing = (-0.5).sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${filteredList.size} notas en la lista" + if (isAiSummariesOnly) " • Modo Resúmenes IA" else "",
                fontSize = 13.sp,
                color = if (isAiSummariesOnly) WdAccentYellow else TextSecondary
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Search Bar
        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Buscar nota...", color = TextMuted, fontSize = 14.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Borrar", tint = TextSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = WdAccentBlue,
                    unfocusedBorderColor = Color(0xFF26262E),
                    focusedContainerColor = Color(0xFF1E1E24),
                    unfocusedContainerColor = Color(0xFF1E1E24),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // List
        if (filteredList.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (playlist.isEmpty()) "No hay notas en la lista TTS.\nAgrega artículos con la opción 'Agregar a la Lista TTS'." else "No se encontraron notas con '$searchQuery'",
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(filteredList) { index, article ->
                    val isActive = currentArticleHash == article.hash
                    val originalIndex = playlist.indexOfFirst { it.hash == article.hash }
                    val isDownloading = redownloadingArticleHash == article.hash
                    PlaylistItemCard(
                        article = article,
                        isActive = isActive,
                        isPlaying = isActive && isSpeaking,
                        isAiSummariesOnly = isAiSummariesOnly,
                        isDownloading = isDownloading,
                        onClick = { onPlayItem(if (originalIndex >= 0) originalIndex else index) },
                        onRemove = { onRemoveItem(article.hash) },
                        onRedownload = { onRedownloadArticle(article) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaylistItemCard(
    article: Article,
    isActive: Boolean,
    isPlaying: Boolean,
    isAiSummariesOnly: Boolean,
    isDownloading: Boolean = false,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    onRedownload: () -> Unit = {}
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isActive) Color(0xFF1E1E24) else Color(0xFF16161A)
        ),
        border = if (isActive) androidx.compose.foundation.BorderStroke(1.5.dp, WdAccentBlue) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("playlist_item_${article.hash}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Artwork / Thumbnail
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF26262E)),
                contentAlignment = Alignment.Center
            ) {
                if (article.image.isNotBlank()) {
                    val thumbCtx = LocalContext.current
                    val thumbRequest = remember(article.image, thumbCtx) {
                        ImageRequest.Builder(thumbCtx)
                            .data(article.image)
                            .size(120, 120)
                            .precision(Precision.INEXACT)
                            .crossfade(false)
                            .build()
                    }
                    AsyncImage(
                        model = thumbRequest,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Headphones,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.5f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Info
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = article.title,
                    color = if (isActive) WdAccentBlue else Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = article.sourceTitle.uppercase(),
                        color = TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "•",
                        color = TextSecondary,
                        fontSize = 10.sp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = formatTimeAgo(article.timestamp),
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    if (isAiSummariesOnly && !article.aiSummary.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "IA",
                            color = WdAccentYellow,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    val hasFullContent = !article.offlineContent.isNullOrBlank() &&
                            article.offlineContent!!.length > 200 &&
                            article.offlineContent != article.description

                    if (!hasFullContent) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFF382500))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudOff,
                                contentDescription = "Sin descargar",
                                tint = WdAccentYellow,
                                modifier = Modifier.size(10.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "Sin descargar",
                                color = WdAccentYellow,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Animated Equalizer Bars when active and playing
            if (isPlaying) {
                EqualizerBars(modifier = Modifier.padding(end = 6.dp))
            }

            val hasFullContent = !article.offlineContent.isNullOrBlank() &&
                    article.offlineContent!!.length > 200 &&
                    article.offlineContent != article.description

            // Download / Redownload Button via Readability
            if (isDownloading) {
                Box(
                    modifier = Modifier.size(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(15.dp),
                        strokeWidth = 2.dp,
                        color = WdAccentYellow
                    )
                }
            } else {
                IconButton(
                    onClick = onRedownload,
                    modifier = Modifier
                        .size(28.dp)
                        .testTag("redownload_btn_${article.hash}")
                ) {
                    Icon(
                        imageVector = if (!hasFullContent) Icons.Default.CloudDownload else Icons.Default.Refresh,
                        contentDescription = if (!hasFullContent) "Descargar con Readability" else "Volver a descargar en .org",
                        tint = if (!hasFullContent) WdAccentYellow else TextSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            val context = LocalContext.current

            // Share URL Icon
            IconButton(
                onClick = {
                    val shareUrl = article.link.ifBlank { article.title }
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareUrl)
                        putExtra(Intent.EXTRA_SUBJECT, article.title)
                    }
                    context.startActivity(Intent.createChooser(sendIntent, "Compartir enlace"))
                },
                modifier = Modifier
                    .size(28.dp)
                    .testTag("share_url_${article.hash}")
            ) {
                Icon(
                    imageVector = Icons.Default.Link,
                    contentDescription = "Compartir URL",
                    tint = TextSecondary,
                    modifier = Modifier.size(17.dp)
                )
            }

            // Share Full Article Clean Text Icon
            IconButton(
                onClick = {
                    val rawBody = (article.offlineContent ?: article.description).ifBlank { article.title }
                    val cleanBody = cleanOrgTextForSharing(rawBody)
                    val shareContent = buildString {
                        append(article.title)
                        if (cleanBody.isNotBlank()) {
                            append("\n\n")
                            append(cleanBody)
                        }
                        if (article.link.isNotBlank()) {
                            append("\n\n")
                            append(article.link)
                        }
                    }
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareContent)
                        putExtra(Intent.EXTRA_SUBJECT, article.title)
                    }
                    context.startActivity(Intent.createChooser(sendIntent, "Compartir artículo completo"))
                },
                modifier = Modifier
                    .size(28.dp)
                    .testTag("share_content_${article.hash}")
            ) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = "Compartir artículo completo",
                    tint = TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }

            // Remove Button (and delete from .org file)
            IconButton(
                onClick = onRemove,
                modifier = Modifier
                    .size(28.dp)
                    .testTag("remove_playlist_${article.hash}")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Eliminar de lista",
                    tint = TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

private fun cleanOrgTextForSharing(raw: String): String {
    if (raw.isBlank()) return ""
    return raw.lines()
        .filterNot { line ->
            val t = line.trim()
            t.startsWith("IMAGE::") || t.startsWith("FUENTE::") || t.startsWith("CREATED::") ||
            t.startsWith(":PROPERTIES:") || t.startsWith(":END:") || t == ":PROPERTIES:" || t == ":END:"
        }
        .joinToString("\n") { line ->
            var l = line
            if (l.startsWith("* ")) l = l.removePrefix("* ")
            else if (l.startsWith("** ")) l = l.removePrefix("** ")
            else if (l.startsWith("*** ")) l = l.removePrefix("*** ")
            l.replace(Regex("""\[\[.*?\]\[(.*?)\]\]"""), "$1")
                .replace(Regex("""\[\[(.*?)\]\]"""), "$1")
                .replace(Regex("""[*_~=+]"""), "")
        }
        .trim()
}

@Composable
private fun EqualizerBars(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "eq_bars")
    val h1 by transition.animateFloat(
        initialValue = 0.3f, targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(450), repeatMode = RepeatMode.Reverse),
        label = "eq1"
    )
    val h2 by transition.animateFloat(
        initialValue = 0.8f, targetValue = 0.2f,
        animationSpec = infiniteRepeatable(tween(550), repeatMode = RepeatMode.Reverse),
        label = "eq2"
    )
    val h3 by transition.animateFloat(
        initialValue = 0.4f, targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(380), repeatMode = RepeatMode.Reverse),
        label = "eq3"
    )

    Row(
        modifier = modifier.height(14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Box(modifier = Modifier.width(3.dp).height((14 * h1).dp).background(WdAccentBlue, RoundedCornerShape(2.dp)))
        Box(modifier = Modifier.width(3.dp).height((14 * h2).dp).background(WdAccentBlue, RoundedCornerShape(2.dp)))
        Box(modifier = Modifier.width(3.dp).height((14 * h3).dp).background(WdAccentBlue, RoundedCornerShape(2.dp)))
    }
}

// -------------------------------------------------------------
// 2. NOW PLAYING VIEW
// -------------------------------------------------------------
@Composable
private fun NowPlayingView(
    article: Article?,
    isSpeaking: Boolean,
    currentParagraphIndex: Int,
    activeChunks: List<String>,
    ttsSpeed: Float,
    isAiSummariesOnly: Boolean,
    isDownloading: Boolean = false,
    onPlayPause: () -> Unit,
    onNextArticle: () -> Unit,
    onPrevArticle: () -> Unit,
    onNextChunk: () -> Unit,
    onPrevChunk: () -> Unit,
    onCycleSpeed: () -> Unit,
    onClose: () -> Unit,
    onRedownload: () -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D0D0F))
    ) {
        // Ambient Blurred Artwork Background (tiny 128x128 downsample saves tens of MBs)
        val playerCtx = LocalContext.current
        if (article != null && article.image.isNotBlank()) {
            val blurRequest = remember(article.image, playerCtx) {
                ImageRequest.Builder(playerCtx)
                    .data(article.image)
                    .size(128, 128)
                    .precision(Precision.INEXACT)
                    .crossfade(false)
                    .build()
            }
            AsyncImage(
                model = blurRequest,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(50.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f))
            )
        }

        // Close button at top right
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(18.dp)
                .size(38.dp)
                .background(Color(0xFF1E1E24).copy(alpha = 0.8f), CircleShape)
        ) {
            Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.White, modifier = Modifier.size(18.dp))
        }

        if (article == null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("No hay ninguna nota seleccionada", color = TextSecondary, fontSize = 16.sp)
            }
            return
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 40.dp, bottom = 100.dp, start = 24.dp, end = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Large Square Artwork Card with Center-Bottom Floating Play Button
            var coverDragOffsetX by remember(article.hash) { mutableFloatStateOf(0f) }
            val animatedCoverOffsetX by animateFloatAsState(
                targetValue = coverDragOffsetX,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "cover_swipe_offset"
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .aspectRatio(1f),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E24)),
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = (animatedCoverOffsetX * 0.45f).coerceIn(-120f, 120f)
                            rotationZ = (animatedCoverOffsetX / 45f).coerceIn(-5f, 5f)
                        }
                        .shadow(24.dp, RoundedCornerShape(28.dp), ambientColor = Color.Black, spotColor = Color.Black)
                        .pointerInput(article.hash) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    if (coverDragOffsetX < -80f) {
                                        onNextArticle()
                                    } else if (coverDragOffsetX > 80f) {
                                        onPrevArticle()
                                    }
                                    coverDragOffsetX = 0f
                                },
                                onDragCancel = {
                                    coverDragOffsetX = 0f
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    coverDragOffsetX += dragAmount
                                }
                            )
                        }
                        .testTag("np_cover_artwork")
                ) {
                    if (article.image.isNotBlank()) {
                        val coverRequest = remember(article.image, playerCtx) {
                            ImageRequest.Builder(playerCtx)
                                .data(article.image)
                                .size(720, 720)
                                .precision(Precision.INEXACT)
                                .crossfade(false)
                                .build()
                        }
                        AsyncImage(
                            model = coverRequest,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFF1E1E24), Color(0xFF26262E))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Headphones,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.4f),
                                modifier = Modifier.size(64.dp)
                            )
                        }
                    }
                }

                // Overlapping Center-Bottom Play/Pause Overlay Button (72dp)
                Surface(
                    onClick = onPlayPause,
                    shape = CircleShape,
                    color = WdAccentBlue,
                    border = androidx.compose.foundation.BorderStroke(4.dp, Color(0xFF0D0D0F)),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .size(74.dp)
                        .align(Alignment.BottomCenter)
                        .offset(y = 36.dp)
                        .testTag("np_play_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isSpeaking) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isSpeaking) "Pausar" else "Reproducir",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(40.dp))

            // Title & Meta Info
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = article.title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    lineHeight = 26.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = (if (isAiSummariesOnly) "RESUMEN IA • " else "") + article.sourceTitle.uppercase(),
                    fontSize = 13.sp,
                    color = if (isAiSummariesOnly) WdAccentYellow else WdAccentBlue,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            val hasFullContent = !article.offlineContent.isNullOrBlank() &&
                    article.offlineContent!!.length > 200 &&
                    article.offlineContent != article.description

            if (!hasFullContent) {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF261A05)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, WdAccentYellow.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudOff,
                                contentDescription = null,
                                tint = WdAccentYellow,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Artículo no descargado",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Falta el contenido completo en .org",
                                    color = TextSecondary,
                                    fontSize = 10.sp
                                )
                            }
                        }

                        Button(
                            onClick = onRedownload,
                            enabled = !isDownloading,
                            colors = ButtonDefaults.buttonColors(containerColor = WdAccentYellow),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.testTag("np_download_readability_btn")
                        ) {
                            if (isDownloading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.Black
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.CloudDownload,
                                    contentDescription = null,
                                    tint = Color.Black,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Descargar",
                                    color = Color.Black,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Control Panel (Secondary + Progress + Main Controls)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF16161A).copy(alpha = 0.92f), RoundedCornerShape(20.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp))
                    .padding(16.dp)
            ) {
                // Secondary Controls: Prev Chunk, Indicator, Next Chunk
                val totalChunks = activeChunks.size
                val currentChunkDisplay = if (totalChunks > 0 && currentParagraphIndex >= 0) (currentParagraphIndex + 1) else 0
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onPrevChunk,
                        enabled = currentParagraphIndex > 0
                    ) {
                        Icon(
                            imageVector = Icons.Default.FastRewind,
                            contentDescription = "Bloque anterior",
                            tint = if (currentParagraphIndex > 0) Color.White else TextMuted
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Bloque $currentChunkDisplay / $totalChunks",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        if (hasFullContent) {
                            Spacer(modifier = Modifier.width(6.dp))
                            IconButton(
                                onClick = onRedownload,
                                enabled = !isDownloading,
                                modifier = Modifier.size(24.dp)
                            ) {
                                if (isDownloading) {
                                    CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.5.dp, color = WdAccentYellow)
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Volver a descargar en .org",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }

                    IconButton(
                        onClick = onNextChunk,
                        enabled = currentParagraphIndex < totalChunks - 1
                    ) {
                        Icon(
                            imageVector = Icons.Default.FastForward,
                            contentDescription = "Siguiente bloque",
                            tint = if (currentParagraphIndex < totalChunks - 1) Color.White else TextMuted
                        )
                    }
                }

                // Progress Bar
                val progressFraction = if (totalChunks > 0 && currentParagraphIndex >= 0) {
                    ((currentParagraphIndex + 1).toFloat() / totalChunks.toFloat()).coerceIn(0f, 1f)
                } else 0f

                Slider(
                    value = progressFraction,
                    onValueChange = {},
                    colors = SliderDefaults.colors(
                        thumbColor = WdAccentBlue,
                        activeTrackColor = WdAccentBlue,
                        inactiveTrackColor = Color(0xFF26262E)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${(progressFraction * 100).toInt()}%",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    Text(
                        text = "$totalChunks bloques",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Main Controls: Prev Note, Speed Pill, Next Note
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onPrevArticle,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(Icons.Default.SkipPrevious, contentDescription = "Nota anterior", tint = Color.White, modifier = Modifier.size(26.dp))
                    }

                    // Speed Pill Button (e.g. ×1.0, ×1.3, etc.)
                    Button(
                        onClick = onCycleSpeed,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF26262E)),
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)),
                        modifier = Modifier.testTag("speed_pill_btn")
                    ) {
                        Text(
                            text = "×$ttsSpeed",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }

                    IconButton(
                        onClick = onNextArticle,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(Icons.Default.SkipNext, contentDescription = "Siguiente nota", tint = Color.White, modifier = Modifier.size(26.dp))
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// 3. LYRICS / KARAOKE READER VIEW
// -------------------------------------------------------------
@Composable
private fun LyricsKaraokeView(
    article: Article?,
    isSpeaking: Boolean,
    currentParagraphIndex: Int,
    activeChunks: List<String>,
    onSeekChunk: (Int) -> Unit,
    onPlayPause: () -> Unit,
    onNextChunk: () -> Unit,
    onPrevChunk: () -> Unit,
    onClose: () -> Unit
) {
    val listState = rememberLazyListState()

    // Auto-scroll to active chunk smoothly
    LaunchedEffect(currentParagraphIndex) {
        if (currentParagraphIndex >= 0 && currentParagraphIndex < activeChunks.size) {
            val target = (currentParagraphIndex - 1).coerceAtLeast(0)
            listState.animateScrollToItem(target)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D0D0F))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 160.dp)
        ) {
            // Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = article?.title ?: "Texto del artículo",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Toca cualquier bloque para escuchar desde ahí",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(36.dp)
                        .background(Color(0xFF1E1E24), CircleShape)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }

            if (activeChunks.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No hay bloques de texto disponibles", color = TextSecondary)
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    itemsIndexed(activeChunks) { index, chunk ->
                        val isActive = index == currentParagraphIndex
                        val isDone = index < currentParagraphIndex

                        val textColor = when {
                            isActive -> Color.White
                            isDone -> TextSecondary
                            else -> TextMuted
                        }

                        val fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isActive) WdAccentBlue.copy(alpha = 0.16f) else Color.Transparent)
                                .then(if (isActive) Modifier.border(1.dp, WdAccentBlue, RoundedCornerShape(10.dp)) else Modifier)
                                .clickable { onSeekChunk(index) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.Top) {
                                if (isActive) {
                                    Text(
                                        text = "• ",
                                        color = WdAccentBlue,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                Text(
                                    text = chunk,
                                    color = textColor,
                                    fontSize = if (isActive) 17.sp else 15.sp,
                                    fontWeight = fontWeight,
                                    lineHeight = 24.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Mini Bottom Player Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 85.dp)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0xFF0D0D0F).copy(alpha = 0.95f), Color(0xFF0D0D0F))
                    )
                )
                .padding(horizontal = 24.dp, vertical = 8.dp)
        ) {
            val total = activeChunks.size
            val fraction = if (total > 0 && currentParagraphIndex >= 0) {
                ((currentParagraphIndex + 1).toFloat() / total.toFloat()).coerceIn(0f, 1f)
            } else 0f

            // Tiny progress track
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(Color(0xFF26262E), RoundedCornerShape(2.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(4.dp)
                        .background(WdAccentBlue, RoundedCornerShape(2.dp))
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onPrevChunk,
                    enabled = currentParagraphIndex > 0
                ) {
                    Icon(Icons.Default.FastRewind, contentDescription = "Bloque anterior", tint = Color.White)
                }

                Spacer(modifier = Modifier.width(18.dp))

                Surface(
                    onClick = onPlayPause,
                    shape = CircleShape,
                    color = WdAccentBlue,
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isSpeaking) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isSpeaking) "Pausar" else "Reproducir",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(18.dp))

                IconButton(
                    onClick = onNextChunk,
                    enabled = currentParagraphIndex < activeChunks.size - 1
                ) {
                    Icon(Icons.Default.FastForward, contentDescription = "Siguiente bloque", tint = Color.White)
                }
            }
        }
    }
}

// -------------------------------------------------------------
// FLOATING NAVBAR (Pill shaped with 3 OrgCast tabs)
// -------------------------------------------------------------
@Composable
private fun FloatingNavBar(
    activeView: OrgCastView,
    onSelectView: (OrgCastView) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(50.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xDD121216)),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        modifier = modifier
            .shadow(16.dp, RoundedCornerShape(50.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavBarItem(
                icon = Icons.Default.Layers,
                label = "Lista",
                isSelected = activeView == OrgCastView.PLAYLIST,
                onClick = { onSelectView(OrgCastView.PLAYLIST) }
            )

            NavBarItem(
                icon = Icons.Default.Headphones,
                label = "Reproductor",
                isSelected = activeView == OrgCastView.NOW_PLAYING,
                onClick = { onSelectView(OrgCastView.NOW_PLAYING) }
            )

            NavBarItem(
                icon = Icons.Default.MenuBook,
                label = "Texto",
                isSelected = activeView == OrgCastView.LYRICS,
                onClick = { onSelectView(OrgCastView.LYRICS) }
            )
        }
    }
}

@Composable
private fun NavBarItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(if (isSelected) Color.White.copy(alpha = 0.16f) else Color.Transparent)
            .then(if (isSelected) Modifier.border(1.5.dp, Color.White, CircleShape) else Modifier)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (isSelected) Color.White else Color.White.copy(alpha = 0.45f),
            modifier = Modifier.size(20.dp)
        )
    }
}
