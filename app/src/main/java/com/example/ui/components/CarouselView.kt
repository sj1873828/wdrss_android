package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import java.net.URLEncoder
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.ViewDay
import androidx.compose.material.icons.filled.ViewHeadline
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.data.model.Article
import com.example.data.model.ViewMode
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkCardBorder
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WdAccentBlue
import com.example.ui.theme.WdAccentYellow
import com.example.util.ScrollSeenRules
import kotlinx.coroutines.flow.distinctUntilChanged

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CarouselView(
    articles: List<Article>,
    currentGroup: String? = null,
    isSelectionMode: Boolean = false,
    onArticleClick: (Article) -> Unit,
    onHomeClick: () -> Unit,
    onFavoriteClick: (Article) -> Unit,
    onToggleSaved: (Article) -> Unit = {},
    onAiSummaryClick: (Article) -> Unit,
    onTtsClick: (Article) -> Unit,
    onCopyArticle: (Article) -> Unit = {},
    onAddToTtsPlaylist: (Article) -> Unit = {},
    onShareTelegram: (Article) -> Unit = {},
    onSendToTtsStudio: (Article) -> Unit = {},
    onSendToWdMsg: (Article) -> Unit = {},
    onLocalRssSyncClick: () -> Unit = {},
    onServerSyncClick: () -> Unit = {},
    onCloudDownloadClick: () -> Unit = {},
    onViewModeChange: (ViewMode) -> Unit = {},
    onSettingsClick: () -> Unit = {},
    isGroupTranslated: Boolean = false,
    onToggleGroupTranslation: () -> Unit = {},
    floatingHeader: @Composable () -> Unit = {},
    onArticlesSeenOnScroll: (List<Article>) -> Unit = {},
    onLoadMore: () -> Unit = {},
    onMarkReadAndArchive: (Article) -> Unit = {},
    onSendToDropbox: (Article) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showTopHeader by remember { mutableStateOf(false) }

    if (articles.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(DarkBackground)
                .pointerInput(Unit) {
                    var cumulativeDragY = 0f
                    detectVerticalDragGestures(
                        onDragStart = { cumulativeDragY = 0f },
                        onVerticalDrag = { _, dragAmount ->
                            cumulativeDragY += dragAmount
                            if (cumulativeDragY > 36f) {
                                showTopHeader = true
                            } else if (cumulativeDragY < -36f) {
                                showTopHeader = false
                            }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Text("No hay artículos para mostrar en el carrusel", color = TextSecondary)

            AnimatedVisibility(
                visible = showTopHeader,
                enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 10.dp, vertical = 10.dp)
                    .fillMaxWidth()
            ) {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkBackground.copy(alpha = 0.94f)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, DarkCardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(14.dp, RoundedCornerShape(18.dp))
                ) {
                    floatingHeader()
                }
            }
        }
        return
    }

    val pagerState = key(currentGroup) {
        rememberPagerState(pageCount = { articles.size })
    }
    val latestArticles by rememberUpdatedState(articles)
    val latestGroup by rememberUpdatedState(currentGroup)
    val latestSelectionMode by rememberUpdatedState(isSelectionMode)
    var showActionToolbar by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showArticleOptionsMenu by remember { mutableStateOf(false) }

    // Mark carousel articles as seen only once a forward page change actually settles
    LaunchedEffect(pagerState, currentGroup) {
        val tracker = ScrollSeenRules.CarouselTracker()
        snapshotFlow {
            Pair(pagerState.currentPage, pagerState.isScrollInProgress)
        }
            .distinctUntilChanged()
            .collect { (page, scrolling) ->
                val currentList = latestArticles
                if (currentList.isEmpty()) return@collect
                val seenIndices = tracker.evaluate(
                    groupId = latestGroup,
                    isSelectionMode = latestSelectionMode,
                    currentPage = page,
                    isScrollInProgress = scrolling,
                    totalItemsCount = currentList.size
                )
                if (seenIndices.isNotEmpty()) {
                    val seenItems = seenIndices.mapNotNull { currentList.getOrNull(it) }
                    if (seenItems.isNotEmpty()) {
                        onArticlesSeenOnScroll(seenItems)
                    }
                }
                if (page >= (currentList.size - 3).coerceAtLeast(0)) {
                    onLoadMore()
                }
            }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                var cumulativeDragY = 0f
                var gestureHandled = false
                detectVerticalDragGestures(
                    onDragStart = {
                        cumulativeDragY = 0f
                        gestureHandled = false
                    },
                    onVerticalDrag = { _, dragAmount ->
                        cumulativeDragY += dragAmount
                        if (!gestureHandled) {
                            if (cumulativeDragY > 36f) {
                                gestureHandled = true
                                if (showActionToolbar) {
                                    showActionToolbar = false
                                } else {
                                    showTopHeader = true
                                }
                            } else if (cumulativeDragY < -36f) {
                                gestureHandled = true
                                if (showTopHeader) {
                                    showTopHeader = false
                                } else {
                                    showActionToolbar = true
                                }
                            }
                        }
                    }
                )
            }
            .testTag("carousel_container")
    ) {
        HorizontalPager(
            state = pagerState,
            key = { index -> articles.getOrNull(index)?.hash ?: index },
            beyondViewportPageCount = 0,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val article = articles.getOrNull(page) ?: return@HorizontalPager
            val imageRequest = remember(article.image, context) {
                if (article.image.isBlank()) null else {
                    ImageRequest.Builder(context)
                        .data(article.image)
                        .size(900, 1200)
                        .precision(Precision.INEXACT)
                        .crossfade(false)
                        .build()
                }
            }
            val timeAgo = remember(article.timestamp) { formatTimeAgo(article.timestamp) }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .combinedClickable(
                        onClick = { onArticleClick(article) },
                        onLongClick = { showActionToolbar = !showActionToolbar }
                    )
            ) {
                // Background Image
                if (imageRequest != null) {
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(DarkBackground)
                    )
                }

                // Smooth Gradient Overlays (top & bottom)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.45f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.65f),
                                    Color.Black.copy(alpha = 0.95f)
                                ),
                                startY = 0f
                            )
                        )
                )

                // Texts at bottom
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 20.dp, end = 20.dp, bottom = 95.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = article.sourceTitle.uppercase(),
                            color = WdAccentBlue,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = timeAgo,
                            color = TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = article.displayTitle,
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 30.sp,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Top Slide Counter (e.g. 1 / 45)
        AnimatedVisibility(
            visible = !showTopHeader,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 24.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "${pagerState.currentPage + 1} / ${articles.size}",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Floating Top Header (revealed when dragging down in Carousel mode)
        AnimatedVisibility(
            visible = showTopHeader,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(horizontal = 10.dp, vertical = 10.dp)
                .fillMaxWidth()
        ) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = DarkBackground.copy(alpha = 0.94f)),
                border = androidx.compose.foundation.BorderStroke(1.dp, DarkCardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(14.dp, RoundedCornerShape(18.dp))
                    .testTag("carousel_floating_header")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    floatingHeader()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showTopHeader = false }
                            .padding(top = 2.dp, bottom = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(38.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(TextSecondary.copy(alpha = 0.55f))
                        )
                    }
                }
            }
        }

        // Floating Bottom Toolbar with full Material action icons integrated!
        AnimatedVisibility(
            visible = showActionToolbar,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 12.dp, vertical = 20.dp)
                .fillMaxWidth()
        ) {
            val currentArticle = articles.getOrNull(pagerState.currentPage)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(30.dp))
                    .background(Color(0xFF1E1E1E).copy(alpha = 0.95f))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left Side Action Icons (Material Mode Order)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Favorite (Star)
                    IconButton(
                        onClick = { currentArticle?.let { onFavoriteClick(it) } },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = if (currentArticle?.isFavorite == true) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = "Favorito",
                            tint = WdAccentYellow,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Guardar / Bookmark
                    IconButton(
                        onClick = { currentArticle?.let { onToggleSaved(it) } },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = if (currentArticle?.isSaved == true) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = "Guardar",
                            tint = WdAccentYellow,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Share
                    IconButton(
                        onClick = {
                            currentArticle?.let { art ->
                                val sendIntent = Intent().apply {
                                    action = Intent.ACTION_SEND
                                    putExtra(Intent.EXTRA_TEXT, "${art.title}\n${art.link}")
                                    type = "text/plain"
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Compartir artículo"))
                            }
                        },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Compartir", tint = Color.White, modifier = Modifier.size(20.dp))
                    }

                    // TTS Reading
                    IconButton(
                        onClick = { currentArticle?.let { onTtsClick(it) } },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(Icons.Default.VolumeUp, contentDescription = "Leer voz", tint = Color.White, modifier = Modifier.size(20.dp))
                    }

                    // Enviar a TTS Studio
                    IconButton(
                        onClick = { currentArticle?.let { onSendToTtsStudio(it) } },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(Icons.Default.Headphones, contentDescription = "TTS Studio", tint = WdAccentBlue, modifier = Modifier.size(20.dp))
                    }

                    // Agregar a la Lista TTS
                    IconButton(
                        onClick = { currentArticle?.let { onAddToTtsPlaylist(it) } },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(Icons.Default.PlaylistAdd, contentDescription = "Agregar a la Lista TTS", tint = WdAccentBlue, modifier = Modifier.size(20.dp))
                    }

                    // Open in Browser
                    IconButton(
                        onClick = {
                            currentArticle?.let { art ->
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(art.link))
                                context.startActivity(intent)
                            }
                        },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(Icons.Default.OpenInBrowser, contentDescription = "Navegador", tint = Color.White, modifier = Modifier.size(20.dp))
                    }

                    // Mark Read & Archive (Check)
                    IconButton(
                        onClick = { currentArticle?.let { onMarkReadAndArchive(it) } }
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircleOutline,
                            contentDescription = "Marcar leído y archivar",
                            tint = if (currentArticle?.isRead == true) WdAccentBlue else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Right Side: 3 Horizontal Bars Menu (Article Options) + 3 Vertical Dots Menu (App Options)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Icono de 3 barras horizontales (Opciones de Artículo en modo Material)
                    Box {
                        IconButton(
                            onClick = { showArticleOptionsMenu = true },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(Icons.Default.Menu, contentDescription = "Opciones del Artículo", tint = Color.White, modifier = Modifier.size(20.dp))
                        }

                        DropdownMenu(
                            expanded = showArticleOptionsMenu,
                            onDismissRequest = { showArticleOptionsMenu = false },
                            modifier = Modifier.background(DarkSurfaceVariant)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Copiar Artículo", color = TextPrimary) },
                                leadingIcon = { Icon(Icons.Default.Description, contentDescription = null, tint = WdAccentBlue) },
                                onClick = {
                                    currentArticle?.let { onCopyArticle(it) }
                                    showArticleOptionsMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Copiar enlace", color = TextPrimary) },
                                leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null, tint = WdAccentBlue) },
                                onClick = {
                                    currentArticle?.let { art ->
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        val clip = ClipData.newPlainText("Enlace", art.link)
                                        clipboard.setPrimaryClip(clip)
                                        Toast.makeText(context, "Enlace copiado al portapapeles", Toast.LENGTH_SHORT).show()
                                    }
                                    showArticleOptionsMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Copiar título y enlace", color = TextPrimary) },
                                leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null, tint = WdAccentBlue) },
                                onClick = {
                                    currentArticle?.let { art ->
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        val clip = ClipData.newPlainText("Artículo", "${art.title}\n${art.link}")
                                        clipboard.setPrimaryClip(clip)
                                        Toast.makeText(context, "Título y enlace copiados", Toast.LENGTH_SHORT).show()
                                    }
                                    showArticleOptionsMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Enviar por Telegram", color = TextPrimary) },
                                leadingIcon = { Icon(Icons.Default.Send, contentDescription = null, tint = WdAccentBlue) },
                                onClick = {
                                    currentArticle?.let { onShareTelegram(it) }
                                    showArticleOptionsMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Compartir con otras apps", color = TextPrimary) },
                                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null, tint = Color.White) },
                                onClick = {
                                    currentArticle?.let { art ->
                                        val sendIntent = Intent().apply {
                                            action = Intent.ACTION_SEND
                                            putExtra(Intent.EXTRA_TEXT, "${art.title}\n${art.link}")
                                            type = "text/plain"
                                        }
                                        context.startActivity(Intent.createChooser(sendIntent, "Compartir artículo"))
                                    }
                                    showArticleOptionsMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Enviar a wdmsg", color = WdAccentBlue) },
                                leadingIcon = { Icon(Icons.Default.Forum, contentDescription = null, tint = WdAccentBlue) },
                                onClick = {
                                    currentArticle?.let { onSendToWdMsg(it) }
                                    showArticleOptionsMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Enviar a TTS Studio", color = WdAccentBlue) },
                                leadingIcon = { Icon(Icons.Default.Headphones, contentDescription = null, tint = WdAccentBlue) },
                                onClick = {
                                    currentArticle?.let { onSendToTtsStudio(it) }
                                    showArticleOptionsMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Agregar a la Lista TTS", color = WdAccentBlue) },
                                leadingIcon = { Icon(Icons.Default.PlaylistAdd, contentDescription = null, tint = WdAccentBlue) },
                                onClick = {
                                    currentArticle?.let { onAddToTtsPlaylist(it) }
                                    showArticleOptionsMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Abrir con wdReadability", color = WdAccentBlue) },
                                leadingIcon = { Icon(Icons.Default.AutoStories, contentDescription = null, tint = WdAccentBlue) },
                                onClick = {
                                    currentArticle?.let { art ->
                                        val encoded = try { URLEncoder.encode(art.link, "UTF-8") } catch (_: Exception) { art.link }
                                        val wdUrl = "http://192.168.1.116/dav/web/readability/index.html?url=$encoded"
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(wdUrl))
                                        context.startActivity(intent)
                                    }
                                    showArticleOptionsMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Enviar a Dropbox (articulos.txt)", color = WdAccentBlue) },
                                leadingIcon = { Icon(Icons.Default.CloudUpload, contentDescription = null, tint = WdAccentBlue) },
                                onClick = {
                                    currentArticle?.let { onSendToDropbox(it) }
                                    showArticleOptionsMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Marcar leído y archivar", color = TextPrimary) },
                                leadingIcon = { Icon(Icons.Default.CheckCircleOutline, contentDescription = null, tint = WdAccentBlue) },
                                onClick = {
                                    currentArticle?.let { onMarkReadAndArchive(it) }
                                    showArticleOptionsMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Resumen por IA", color = WdAccentYellow) },
                                leadingIcon = { Icon(Icons.Default.Psychology, contentDescription = null, tint = WdAccentYellow) },
                                onClick = {
                                    currentArticle?.let { onAiSummaryClick(it) }
                                    showArticleOptionsMenu = false
                                }
                            )
                        }
                    }

                    // Icono de 3 puntos vertical (Ajustes / Inicio / Navegación General)
                    Box {
                        IconButton(
                            onClick = { showMoreMenu = true },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Navegación", tint = Color.White, modifier = Modifier.size(20.dp))
                        }

                    DropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false },
                        modifier = Modifier.background(DarkSurfaceVariant)
                    ) {
                        DropdownMenuItem(
                            text = { Text("Inicio (Home)", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.Home, contentDescription = null, tint = WdAccentBlue) },
                            onClick = {
                                onHomeClick()
                                showMoreMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (isGroupTranslated) "Mostrar texto original" else "Traducir títulos", color = WdAccentBlue) },
                            leadingIcon = { Icon(Icons.Default.Translate, contentDescription = null, tint = WdAccentBlue) },
                            onClick = {
                                onToggleGroupTranslation()
                                showMoreMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Sincronizar todos los RSS en local", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.RssFeed, contentDescription = null, tint = WdAccentBlue) },
                            onClick = {
                                onLocalRssSyncClick()
                                showMoreMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Sincronizar Servidor", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White) },
                            onClick = {
                                onServerSyncClick()
                                showMoreMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Descargar de la nube", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.CloudDownload, contentDescription = null, tint = WdAccentBlue) },
                            onClick = {
                                onCloudDownloadClick()
                                showMoreMenu = false
                            }
                        )
                        HorizontalDivider(color = DarkCardBorder)
                        DropdownMenuItem(
                            text = { Text("Modo Material", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.ViewHeadline, contentDescription = null, tint = TextSecondary) },
                            onClick = {
                                onViewModeChange(ViewMode.MATERIAL)
                                showMoreMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Modo Lista", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.ViewHeadline, contentDescription = null, tint = TextSecondary) },
                            onClick = {
                                onViewModeChange(ViewMode.LIST)
                                showMoreMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Modo Portadas Grandes", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.ViewDay, contentDescription = null, tint = TextSecondary) },
                            onClick = {
                                onViewModeChange(ViewMode.COVERS)
                                showMoreMenu = false
                            }
                        )
                        HorizontalDivider(color = DarkCardBorder)
                        DropdownMenuItem(
                            text = { Text("Ajustes", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null, tint = WdAccentBlue) },
                            onClick = {
                                onSettingsClick()
                                showMoreMenu = false
                            }
                        )
                    }
                }
            }
        }
    }
}
}
