package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Article
import com.example.data.model.ViewMode
import com.example.util.ScrollSeenRules
import com.example.util.VisibleItemWindow
import com.example.ui.components.ArticleCoversItem
import com.example.ui.components.ArticleListItem
import com.example.ui.components.ArticleMaterialItem
import com.example.ui.components.CarouselView
import com.example.ui.components.SelectionToolbar
import com.example.ui.components.SourceItem
import com.example.ui.components.SourcesCarousel
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkCardBorder
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WdAccentBlue
import kotlinx.coroutines.launch

private data class TimelineViewportSnapshot(
    val firstVisibleIndex: Int,
    val firstVisibleOffset: Int,
    val visibleItems: List<VisibleItemWindow>,
    val viewportStart: Int,
    val viewportEnd: Int,
    val isScrollInProgress: Boolean,
    val totalItemsCount: Int
)

@Composable
fun ArticlesScreen(
    articles: List<Article>,
    viewMode: ViewMode,
    currentGroup: String? = null,
    selectedSource: String?,
    isSelectionMode: Boolean,
    selectedHashes: Set<String>,
    onArticleClick: (Article) -> Unit,
    onToggleSelect: (Article) -> Unit,
    onSourceSelected: (String?) -> Unit,
    onToggleFavorite: (Article) -> Unit,
    onToggleSaved: (Article) -> Unit,
    onReadAloud: (Article) -> Unit,
    onCarouselTts: (Article) -> Unit = {},
    onSummarizeAi: (Article) -> Unit,
    onCopyArticle: (Article) -> Unit = {},
    onAddToTtsPlaylist: (Article) -> Unit = {},
    onShareTelegram: (Article) -> Unit,
    onShareNtfy: (Article) -> Unit,
    onSendToTtsStudio: (Article) -> Unit,
    onSendToWdMsg: (Article) -> Unit,
    onHomeClick: () -> Unit,
    onLocalRssSyncClick: () -> Unit = {},
    onServerSyncClick: () -> Unit = {},
    onCloudDownloadClick: () -> Unit = {},
    onViewModeChange: (ViewMode) -> Unit = {},
    onSettingsClick: () -> Unit = {},
    isGroupTranslated: Boolean = false,
    onToggleGroupTranslation: () -> Unit = {},
    carouselFloatingHeader: @Composable () -> Unit = {},
    onArticlesSeenOnScroll: (List<Article>) -> Unit = {},
    onSaveSelected: () -> Unit,
    onFavoriteSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    onCancelSelection: () -> Unit,
    onLoadMore: () -> Unit = {},
    selectedDateHours: Int = 0,
    onDateHoursSelected: (Int) -> Unit = {},
    isLoadingArchive: Boolean = false,
    onMarkReadAndArchive: (Article) -> Unit = {},
    onSendToDropbox: (Article) -> Unit = {},
    listState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val hapticFeedback = LocalHapticFeedback.current

    val latestArticles by rememberUpdatedState(articles)
    val latestIsSelectionMode by rememberUpdatedState(isSelectionMode)
    val latestGroup by rememberUpdatedState(currentGroup)
    var suppressSeenForProgrammaticJump by remember { mutableStateOf(false) }

    // Lazy archive trigger when scrolling near bottom of list
    LaunchedEffect(listState, viewMode, currentGroup) {
        if (viewMode == ViewMode.CAROUSEL) return@LaunchedEffect
        snapshotFlow {
            val info = listState.layoutInfo
            val lastIdx = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            val total = info.totalItemsCount
            total > 0 && lastIdx >= (total - 4).coerceAtLeast(0)
        }
            .distinctUntilChanged()
            .collect { nearEnd ->
                if (nearEnd && latestArticles.isNotEmpty()) onLoadMore()
            }
    }

    LaunchedEffect(listState, viewMode, currentGroup) {
        if (viewMode == ViewMode.CAROUSEL) return@LaunchedEffect
        val tracker = ScrollSeenRules.TimelineTracker()
        snapshotFlow {
            val layoutInfo = listState.layoutInfo
            TimelineViewportSnapshot(
                firstVisibleIndex = listState.firstVisibleItemIndex,
                firstVisibleOffset = listState.firstVisibleItemScrollOffset,
                visibleItems = layoutInfo.visibleItemsInfo.map {
                    VisibleItemWindow(index = it.index, offset = it.offset, size = it.size)
                },
                viewportStart = layoutInfo.viewportStartOffset,
                viewportEnd = layoutInfo.viewportEndOffset,
                isScrollInProgress = listState.isScrollInProgress,
                totalItemsCount = layoutInfo.totalItemsCount
            )
        }
            .distinctUntilChanged()
            .collect { snap ->
                if (suppressSeenForProgrammaticJump) {
                    if (!snap.isScrollInProgress) {
                        tracker.reset()
                    }
                    return@collect
                }
                val seenIndices = tracker.evaluate(
                    groupId = latestGroup,
                    isSelectionMode = latestIsSelectionMode,
                    firstVisibleIndex = snap.firstVisibleIndex,
                    firstVisibleOffset = snap.firstVisibleOffset,
                    visibleItems = snap.visibleItems,
                    viewportStart = snap.viewportStart,
                    viewportEnd = snap.viewportEnd,
                    isScrollInProgress = snap.isScrollInProgress,
                    totalItemsCount = snap.totalItemsCount
                )
                val snapshot = latestArticles
                if (seenIndices.isNotEmpty() && snapshot.isNotEmpty()) {
                    val seenArticles = seenIndices.mapNotNull { idx -> snapshot.getOrNull(idx) }
                    if (seenArticles.isNotEmpty()) {
                        onArticlesSeenOnScroll(seenArticles)
                    }
                }
            }
    }

    val currentArticleIndex by remember(listState) {
        derivedStateOf {
            val visible = listState.layoutInfo.visibleItemsInfo
            val first = visible.firstOrNull() ?: return@derivedStateOf 0
            val lastIdx = (latestArticles.size - 1).coerceAtLeast(0)
            if (visible.size > 1 && (-first.offset) > (first.size * 0.55f)) {
                (first.index + 1).coerceAtMost(lastIdx)
            } else {
                first.index.coerceIn(0, lastIdx)
            }
        }
    }

    // Extract unique sources for the sources carousel
    val sources = remember(articles) {
        val map = mutableMapOf<String, SourceItem>()
        articles.forEach { art ->
            val title = art.sourceTitle.ifBlank { "General" }
            val existing = map[title]
            if (existing == null) {
                map[title] = SourceItem(title = title, imageUrl = art.sourceImage, count = 1)
            } else {
                map[title] = existing.copy(count = existing.count + 1)
            }
        }
        map.values.sortedByDescending { it.count }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        if (viewMode == ViewMode.CAROUSEL) {
            CarouselView(
                articles = articles,
                currentGroup = currentGroup,
                isSelectionMode = isSelectionMode,
                onArticleClick = onArticleClick,
                onHomeClick = onHomeClick,
                onFavoriteClick = onToggleFavorite,
                onToggleSaved = onToggleSaved,
                onAiSummaryClick = onSummarizeAi,
                onTtsClick = onCarouselTts,
                onCopyArticle = onCopyArticle,
                onAddToTtsPlaylist = onAddToTtsPlaylist,
                onShareTelegram = onShareTelegram,
                onSendToTtsStudio = onSendToTtsStudio,
                onSendToWdMsg = onSendToWdMsg,
                onLocalRssSyncClick = onLocalRssSyncClick,
                onServerSyncClick = onServerSyncClick,
                onCloudDownloadClick = onCloudDownloadClick,
                onViewModeChange = onViewModeChange,
                onSettingsClick = onSettingsClick,
                isGroupTranslated = isGroupTranslated,
                onToggleGroupTranslation = onToggleGroupTranslation,
                floatingHeader = carouselFloatingHeader,
                onArticlesSeenOnScroll = onArticlesSeenOnScroll,
                onLoadMore = onLoadMore,
                onMarkReadAndArchive = onMarkReadAndArchive,
                onSendToDropbox = onSendToDropbox
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                // Sources Carousel at top
                if (sources.isNotEmpty()) {
                    SourcesCarousel(
                        sources = sources,
                        selectedSource = selectedSource,
                        onSourceSelected = onSourceSelected
                    )
                }

                // Date Filter Bar (Todo / 24h / 3 días / Semana / Mes)
                DateFilterChipsBar(
                    selectedHours = selectedDateHours,
                    onHoursSelected = onDateHoursSelected
                )

                if (articles.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isLoadingArchive) "Cargando archivo histórico..." else "No se encontraron artículos.",
                            color = TextSecondary
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(
                            top = 8.dp,
                            bottom = if (isSelectionMode) 88.dp else 80.dp,
                            start = if (viewMode == ViewMode.LIST) 0.dp else 16.dp,
                            end = if (viewMode == ViewMode.LIST) 0.dp else 16.dp
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("articles_list")
                    ) {
                        items(
                            items = articles,
                            key = { it.hash },
                            contentType = { viewMode }
                        ) { article ->
                            val isSelected = selectedHashes.contains(article.hash)

                            when (viewMode) {
                                ViewMode.LIST -> {
                                    ArticleListItem(
                                        article = article,
                                        isSelected = isSelected,
                                        isSelectionMode = isSelectionMode,
                                        onClick = { onArticleClick(article) },
                                        onLongClick = { onToggleSelect(article) },
                                        onToggleSelect = { onToggleSelect(article) },
                                        onMarkReadAndArchive = { onMarkReadAndArchive(article) }
                                    )
                                }
                                ViewMode.COVERS -> {
                                    ArticleCoversItem(
                                        article = article,
                                        isSelected = isSelected,
                                        isSelectionMode = isSelectionMode,
                                        onClick = { onArticleClick(article) },
                                        onToggleSelect = { onToggleSelect(article) },
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                }
                                ViewMode.MATERIAL -> {
                                    ArticleMaterialItem(
                                        article = article,
                                        isSelected = isSelected,
                                        isSelectionMode = isSelectionMode,
                                        onClick = { onArticleClick(article) },
                                        onToggleSelect = { onToggleSelect(article) },
                                        onToggleFavorite = { onToggleFavorite(article) },
                                        onToggleSaved = { onToggleSaved(article) },
                                        onReadAloud = { onReadAloud(article) },
                                        onSummarizeAi = { onSummarizeAi(article) },
                                        onCopyArticle = { onCopyArticle(article) },
                                        onAddToTtsPlaylist = { onAddToTtsPlaylist(article) },
                                        onShareTelegram = { onShareTelegram(article) },
                                        onShareNtfy = { onShareNtfy(article) },
                                        onSendToTtsStudio = { onSendToTtsStudio(article) },
                                        onSendToWdMsg = { onSendToWdMsg(article) },
                                        onMarkReadAndArchive = { onMarkReadAndArchive(article) },
                                        onSendToDropbox = { onSendToDropbox(article) },
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                }
                                else -> Unit
                            }
                        }

                        if (isLoadingArchive) {
                            item(key = "archive_loading_footer", contentType = "footer") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 14.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = WdAccentBlue
                                    )
                                    Text(
                                        text = "  Cargando archivo histórico...",
                                        color = TextSecondary,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating Timeline Scroll Navigation Buttons (Bottom Left: Up / Prev / Long-press Top; Bottom Right: Down / Next / Long-press Bottom)
        val showScrollNavButtons = viewMode != ViewMode.CAROUSEL &&
            articles.isNotEmpty() &&
            !isSelectionMode

        AnimatedVisibility(
            visible = showScrollNavButtons,
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut() + scaleOut(targetScale = 0.85f),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, bottom = 18.dp)
        ) {
            TimelineScrollNavButton(
                isUp = true,
                contentDescription = "Artículo anterior. Mantén pulsado para ir al primer artículo del grupo",
                testTag = "timeline_prev_article_button",
                onClick = {
                    val prevIndex = (currentArticleIndex - 1).coerceAtLeast(0)
                    coroutineScope.launch {
                        listState.animateScrollToItem(prevIndex)
                    }
                },
                onLongClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    coroutineScope.launch {
                        suppressSeenForProgrammaticJump = true
                        try {
                            listState.animateScrollToItem(0)
                        } finally {
                            suppressSeenForProgrammaticJump = false
                        }
                    }
                }
            )
        }

        AnimatedVisibility(
            visible = showScrollNavButtons,
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut() + scaleOut(targetScale = 0.85f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 18.dp)
        ) {
            TimelineScrollNavButton(
                isUp = false,
                contentDescription = "Artículo siguiente. Mantén pulsado para ir al último artículo del grupo",
                testTag = "timeline_next_article_button",
                onClick = {
                    val lastIdx = (articles.size - 1).coerceAtLeast(0)
                    val nextIndex = (currentArticleIndex + 1).coerceAtMost(lastIdx)
                    coroutineScope.launch {
                        listState.animateScrollToItem(nextIndex)
                    }
                },
                onLongClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    val lastIdx = (articles.size - 1).coerceAtLeast(0)
                    coroutineScope.launch {
                        suppressSeenForProgrammaticJump = true
                        try {
                            listState.animateScrollToItem(lastIdx)
                        } finally {
                            suppressSeenForProgrammaticJump = false
                        }
                    }
                }
            )
        }

        // Floating Selection Toolbar
        SelectionToolbar(
            selectedCount = selectedHashes.size,
            isVisible = isSelectionMode,
            onSaveClick = onSaveSelected,
            onFavoriteClick = onFavoriteSelected,
            onDeleteClick = onDeleteSelected,
            onCancelClick = onCancelSelection,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 20.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TimelineScrollNavButton(
    isUp: Boolean,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val containerColor = DarkSurface.copy(alpha = 0.85f)
    val borderColor = TextSecondary.copy(alpha = 0.65f)
    val iconColor = TextPrimary.copy(alpha = 0.9f)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(50.dp)
            .clip(CircleShape)
            .background(containerColor)
            .border(width = 1.5.dp, color = borderColor, shape = CircleShape)
            .combinedClickable(
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .semantics {
                this.contentDescription = contentDescription
            }
            .testTag(testTag)
    ) {
        Canvas(modifier = Modifier.size(24.dp)) {
            val strokePx = 1.9.dp.toPx()
            val cx = size.width / 2f
            val cy = size.height / 2f
            val radius = (size.minDimension / 2f) - strokePx / 2f

            drawCircle(
                color = iconColor,
                radius = radius,
                style = Stroke(width = strokePx)
            )

            val halfWidth = radius * 0.44f
            val halfHeight = radius * 0.22f
            val chevronPath = Path().apply {
                if (isUp) {
                    moveTo(cx - halfWidth, cy + halfHeight)
                    lineTo(cx, cy - halfHeight)
                    lineTo(cx + halfWidth, cy + halfHeight)
                } else {
                    moveTo(cx - halfWidth, cy - halfHeight)
                    lineTo(cx, cy + halfHeight)
                    lineTo(cx + halfWidth, cy - halfHeight)
                }
            }
            drawPath(
                path = chevronPath,
                color = iconColor,
                style = Stroke(
                    width = strokePx,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}

@Composable
private fun DateFilterChipsBar(
    selectedHours: Int,
    onHoursSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val options = remember {
        listOf(
            0 to "Todo",
            24 to "24 h",
            72 to "3 días",
            168 to "Semana",
            720 to "Mes"
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEach { (hours, label) ->
            val selected = selectedHours == hours
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (selected) WdAccentBlue.copy(alpha = 0.22f) else DarkSurfaceVariant)
                    .border(
                        width = 1.dp,
                        color = if (selected) WdAccentBlue else DarkCardBorder,
                        shape = RoundedCornerShape(18.dp)
                    )
                    .clickable(role = Role.Tab) { onHoursSelected(hours) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("date_chip_$hours")
            ) {
                Text(
                    text = label,
                    color = if (selected) WdAccentBlue else TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}

