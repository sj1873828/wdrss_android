package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.data.model.Article
import com.example.data.model.SpritzConfig
import com.example.data.model.SpritzToken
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
import kotlinx.coroutines.delay

@Composable
fun ReaderScreen(
    article: Article,
    isSpeaking: Boolean,
    currentTtsParagraphIndex: Int = -1,
    isFetchingFullContent: Boolean = false,
    fontSize: Int = 17,
    onIncreaseFontSize: () -> Unit = {},
    onDecreaseFontSize: () -> Unit = {},
    onSeekTts: (Int) -> Unit = {},
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleSaved: () -> Unit,
    onReadAloud: () -> Unit,
    onGenerateAiSummary: (Boolean) -> Unit,
    onCopyArticle: () -> Unit = {},
    onAddToTtsPlaylist: () -> Unit = {},
    onShareTelegram: () -> Unit,
    onShareNtfy: () -> Unit,
    onSendToTtsStudio: () -> Unit = {},
    onOpenWdReadability: () -> Unit = {},
    isTranslated: Boolean = false,
    isTranslating: Boolean = false,
    onToggleTranslate: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scrollState = rememberScrollState()

    var isSpritzActive by remember { mutableStateOf(false) }
    var isFocusActive by remember { mutableStateOf(false) }
    val spritzConfig by remember { mutableStateOf(SpritzConfig()) }
    var previewImageUrl by remember { mutableStateOf<String?>(null) }
    var showTopMenu by remember { mutableStateOf(false) }
    var showAiMenu by remember { mutableStateOf(false) }

    val displayTitle = if (isTranslated && !article.translatedTitle.isNullOrBlank()) {
        article.translatedTitle
    } else {
        article.title
    }
    val rawContent = if (isTranslated && !article.translatedContent.isNullOrBlank()) {
        article.translatedContent
    } else {
        (article.offlineContent ?: article.description).ifBlank { "Cargando contenido..." }
    }
    val paragraphs = remember(rawContent, article.aiSummary) {
        com.example.ui.viewmodel.MainViewModel.prepareArticleChunks("", rawContent, article.aiSummary)
    }



    val tokens = remember(rawContent) {
        val words = rawContent.split(Regex("\\s+")).filter { it.isNotBlank() }
        words.map { SpritzToken.fromWord(it, spritzConfig) }
    }

    // Fullscreen Image Zoom Preview Dialog
    if (previewImageUrl != null) {
        ImageZoomPreviewDialog(
            imageUrl = previewImageUrl!!,
            onDismiss = { previewImageUrl = null }
        )
    }

    var swipeOffsetX by remember { mutableFloatStateOf(0f) }
    var hasTriggeredBack by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
            .graphicsLayer {
                translationX = swipeOffsetX
            }
            .pointerInput(isSpritzActive) {
                if (isSpritzActive) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = {
                        swipeOffsetX = 0f
                        hasTriggeredBack = false
                    },
                    onDragEnd = {
                        if (!hasTriggeredBack && kotlin.math.abs(swipeOffsetX) > 50f) {
                            hasTriggeredBack = true
                            onBack()
                        }
                        swipeOffsetX = 0f
                    },
                    onDragCancel = {
                        swipeOffsetX = 0f
                        hasTriggeredBack = false
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        swipeOffsetX += dragAmount
                        if (!hasTriggeredBack && (swipeOffsetX < -60f || swipeOffsetX > 60f)) {
                            hasTriggeredBack = true
                            onBack()
                        }
                    }
                )
            }
    ) {
        if (isSpritzActive) {
            // Spritz RSVP Speed-Reading overlay
            SpritzOverlayView(
                tokens = tokens,
                config = spritzConfig,
                onClose = { isSpritzActive = false }
            )
        } else {
            // Standard Article Reader View
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .padding(bottom = 90.dp)
            ) {
                // Header navigation & Source
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(38.dp)
                            .background(DarkSurfaceVariant, CircleShape)
                            .testTag("reader_back_button")
                    ) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Volver", tint = Color.White)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = article.sourceTitle.uppercase(),
                            color = WdAccentBlue,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = formatTimeAgo(article.timestamp),
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }

                    // Share
                    IconButton(
                        onClick = {
                            val sendIntent = Intent().apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TEXT, "$displayTitle\n${article.link}")
                                type = "text/plain"
                            }
                            val shareIntent = Intent.createChooser(sendIntent, "Compartir artículo")
                            context.startActivity(shareIntent)
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .background(DarkSurfaceVariant, CircleShape)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Compartir", tint = Color.White, modifier = Modifier.size(19.dp))
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    // Open in Browser
                    IconButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(article.link))
                            context.startActivity(intent)
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .background(DarkSurfaceVariant, CircleShape)
                    ) {
                        Icon(Icons.Default.OpenInBrowser, contentDescription = "Original", tint = Color.White, modifier = Modifier.size(19.dp))
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    // 3-dot More Options Menu
                    Box {
                        IconButton(
                            onClick = { showTopMenu = true },
                            modifier = Modifier
                                .size(38.dp)
                                .background(DarkSurfaceVariant, CircleShape)
                        ) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Más opciones", tint = Color.White, modifier = Modifier.size(19.dp))
                        }

                        DropdownMenu(
                            expanded = showTopMenu,
                            onDismissRequest = { showTopMenu = false },
                            modifier = Modifier.background(DarkSurfaceVariant)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Copiar Artículo", color = TextPrimary) },
                                leadingIcon = { Icon(Icons.Default.Description, contentDescription = null, tint = WdAccentBlue) },
                                onClick = {
                                    onCopyArticle()
                                    showTopMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Copiar enlace", color = TextPrimary) },
                                leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null, tint = WdAccentBlue) },
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val clip = ClipData.newPlainText("Enlace", article.link)
                                    clipboard.setPrimaryClip(clip)
                                    Toast.makeText(context, "Enlace copiado al portapapeles", Toast.LENGTH_SHORT).show()
                                    showTopMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Copiar título y enlace", color = TextPrimary) },
                                leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null, tint = WdAccentBlue) },
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val clip = ClipData.newPlainText("Artículo", "${article.title}\n${article.link}")
                                    clipboard.setPrimaryClip(clip)
                                    Toast.makeText(context, "Título y enlace copiados", Toast.LENGTH_SHORT).show()
                                    showTopMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Enviar por Telegram", color = TextPrimary) },
                                leadingIcon = { Icon(Icons.Default.Send, contentDescription = null, tint = WdAccentBlue) },
                                onClick = {
                                    onShareTelegram()
                                    showTopMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Resumen Breve por IA", color = WdAccentYellow) },
                                leadingIcon = { Icon(Icons.Default.Psychology, contentDescription = null, tint = WdAccentYellow) },
                                onClick = {
                                    onGenerateAiSummary(true)
                                    showTopMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Enviar a TTS Studio", color = WdAccentBlue) },
                                leadingIcon = { Icon(Icons.Default.Headphones, contentDescription = null, tint = WdAccentBlue) },
                                onClick = {
                                    onSendToTtsStudio()
                                    showTopMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Agregar a la Lista TTS", color = WdAccentBlue) },
                                leadingIcon = { Icon(Icons.Default.PlaylistAdd, contentDescription = null, tint = WdAccentBlue) },
                                onClick = {
                                    onAddToTtsPlaylist()
                                    showTopMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Abrir con wdReadability", color = WdAccentBlue) },
                                leadingIcon = { Icon(Icons.Default.AutoStories, contentDescription = null, tint = WdAccentBlue) },
                                onClick = {
                                    onOpenWdReadability()
                                    showTopMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Traducir",
                                        color = if (isTranslated) WdAccentYellow else WdAccentBlue,
                                        fontWeight = if (isTranslated) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Translate,
                                        contentDescription = null,
                                        tint = if (isTranslated) WdAccentYellow else WdAccentBlue
                                    )
                                },
                                trailingIcon = if (isTranslated) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Traducido",
                                            tint = WdAccentYellow,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else null,
                                modifier = Modifier.testTag("reader_translate_menu_item"),
                                onClick = {
                                    onToggleTranslate()
                                    showTopMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Abrir en navegador", color = TextPrimary) },
                                leadingIcon = { Icon(Icons.Default.OpenInBrowser, contentDescription = null, tint = TextSecondary) },
                                onClick = {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(article.link))
                                    context.startActivity(intent)
                                    showTopMenu = false
                                }
                            )
                        }
                    }
                }

                if (isFetchingFullContent || isTranslating) {
                    Spacer(modifier = Modifier.height(12.dp))
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = if (isTranslating && !isFetchingFullContent) WdAccentYellow else WdAccentBlue,
                        trackColor = DarkSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isFetchingFullContent) {
                            "Descargando artículo completo con Readability..."
                        } else {
                            "Traduciendo artículo con LibreTranslate..."
                        },
                        color = if (isTranslating && !isFetchingFullContent) WdAccentYellow else WdAccentBlue,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Title (clickable to seek TTS to title, highlighted if chunk 0)
                val isTitleActive = isSpeaking && currentTtsParagraphIndex == 0
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isTitleActive) WdAccentBlue.copy(alpha = 0.25f) else Color.Transparent)
                        .then(if (isTitleActive) Modifier.border(1.5.dp, WdAccentBlue, RoundedCornerShape(8.dp)) else Modifier)
                        .clickable { onSeekTts(0) }
                        .padding(if (isTitleActive) 10.dp else 0.dp)
                ) {
                    Column {
                        if (isTitleActive) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 6.dp)) {
                                Icon(Icons.Default.VolumeUp, contentDescription = null, tint = WdAccentBlue, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Leyendo título...", color = WdAccentBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text(
                            text = displayTitle,
                            color = Color.White,
                            fontSize = (fontSize + 7).sp,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = (fontSize + 14).sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Hero Image with click-to-preview & zoom
                if (article.image.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(230.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { previewImageUrl = article.image }
                    ) {
                        val heroImageRequest = remember(article.image, context) {
                            ImageRequest.Builder(context)
                                .data(article.image)
                                .size(960, 600)
                                .precision(Precision.INEXACT)
                                .crossfade(false)
                                .build()
                        }
                        AsyncImage(
                            model = heroImageRequest,
                            contentDescription = "Toca la imagen para ver en pantalla completa",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        // Zoom hint badge
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                                .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.ZoomIn,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Ampliar",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                // AI Summary Card if present
                if (!article.aiSummary.isNullOrBlank()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = DarkSurfaceVariant),
                        shape = RoundedCornerShape(12.dp),
                        border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(WdAccentYellow)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Psychology, contentDescription = null, tint = WdAccentYellow)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Resumen por IA", color = WdAccentYellow, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = article.aiSummary,
                                color = TextPrimary,
                                fontSize = 14.sp,
                                lineHeight = 21.sp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Artículo",
                        color = WdAccentBlue,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                HorizontalDivider(color = DarkCardBorder, thickness = 1.dp)
                Spacer(modifier = Modifier.height(16.dp))

                // Full Article Body with active TTS paragraph highlighting
                if (isFocusActive) {
                    FocusModeBody(rawContent = rawContent)
                } else {
                    if (isSpeaking) {
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E3A5F)),
                            border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(WdAccentBlue)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                                .clickable { onReadAloud() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VolumeUp,
                                    contentDescription = null,
                                    tint = WdAccentBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                val progressLabel = if (currentTtsParagraphIndex == 0) {
                                    "Leyendo título del artículo..."
                                } else {
                                    "Leyendo párrafo $currentTtsParagraphIndex de ${paragraphs.size}"
                                }
                                Text(
                                    text = progressLabel,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "Pausar",
                                    color = WdAccentBlue,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        paragraphs.forEachIndexed { pIndex, pText ->
                            val chunkIdx = pIndex + 1
                            val isCurrent = isSpeaking && currentTtsParagraphIndex == chunkIdx
                            val isDone = isSpeaking && currentTtsParagraphIndex > chunkIdx

                            val bgColor = when {
                                isCurrent -> Color(0xFF1B324D)
                                else -> Color.Transparent
                            }
                            val textColor = when {
                                isCurrent -> Color.White
                                isDone -> TextSecondary
                                else -> Color(0xFFE2E2E2)
                            }
                            val fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(bgColor)
                                    .then(
                                        if (isCurrent) {
                                            Modifier.border(2.dp, WdAccentBlue, RoundedCornerShape(10.dp))
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable { onSeekTts(chunkIdx) }
                                    .padding(
                                        horizontal = if (isCurrent) 14.dp else 4.dp,
                                        vertical = if (isCurrent) 12.dp else 4.dp
                                    )
                            ) {
                                Row(verticalAlignment = Alignment.Top) {
                                    if (isCurrent) {
                                        Icon(
                                            imageVector = Icons.Default.VolumeUp,
                                            contentDescription = "Leyendo párrafo",
                                            tint = WdAccentBlue,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .padding(top = 2.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                    } else if (isDone) {
                                        Text(
                                            text = "✓ ",
                                            color = TextSecondary,
                                            fontSize = (fontSize - 2).sp,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = pText,
                                        color = textColor,
                                        fontSize = fontSize.sp,
                                        lineHeight = (fontSize * 1.6).sp,
                                        fontWeight = fontWeight,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Floating Bar
            Card(
                shape = RoundedCornerShape(40.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1C1C1E).copy(alpha = 0.95f)),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(DarkCardBorder)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Star / Favorite
                    IconButton(onClick = onToggleFavorite, modifier = Modifier.size(38.dp)) {
                        Icon(
                            imageVector = if (article.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = "Favorito",
                            tint = if (article.isFavorite) WdAccentYellow else Color.White
                        )
                    }

                    // Save / Bookmark
                    IconButton(onClick = onToggleSaved, modifier = Modifier.size(38.dp)) {
                        Icon(
                            imageVector = if (article.isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = "Guardar",
                            tint = if (article.isSaved) WdAccentYellow else Color.White
                        )
                    }

                    // -A Font Size Decrease
                    IconButton(
                        onClick = onDecreaseFontSize,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("font_decrease_button")
                    ) {
                        Text(
                            text = "-A",
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                    }

                    // +A Font Size Increase
                    IconButton(
                        onClick = onIncreaseFontSize,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("font_increase_button")
                    ) {
                        Text(
                            text = "+A",
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp
                        )
                    }

                    // Spritz (Speed reading)
                    IconButton(
                        onClick = { isSpritzActive = true },
                        modifier = Modifier.size(38.dp).testTag("spritz_button")
                    ) {
                        Icon(Icons.Default.FlashOn, contentDescription = "Lectura Rápida Spritz", tint = WdAccentBlue)
                    }

                    // Focus Mode (Guided reading)
                    IconButton(
                        onClick = { isFocusActive = !isFocusActive },
                        modifier = Modifier.size(38.dp).testTag("focus_button")
                    ) {
                        Icon(
                            Icons.Default.TrackChanges,
                            contentDescription = "Lectura Guiada",
                            tint = if (isFocusActive) WdAccentBlue else Color.White
                        )
                    }

                    // AI Summary button & menu
                    Box {
                        IconButton(
                            onClick = { showAiMenu = true },
                            modifier = Modifier.size(38.dp).testTag("ai_summary_button")
                        ) {
                            Icon(Icons.Default.Psychology, contentDescription = "Resumen IA", tint = WdAccentYellow)
                        }

                        DropdownMenu(
                            expanded = showAiMenu,
                            onDismissRequest = { showAiMenu = false },
                            modifier = Modifier.background(DarkSurfaceVariant)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Resumen Breve por IA", color = TextPrimary) },
                                leadingIcon = { Icon(Icons.Default.Psychology, contentDescription = null, tint = WdAccentYellow) },
                                onClick = {
                                    onGenerateAiSummary(true)
                                    showAiMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Resumen Completo por IA", color = TextPrimary) },
                                leadingIcon = { Icon(Icons.Default.Psychology, contentDescription = null, tint = WdAccentBlue) },
                                onClick = {
                                    onGenerateAiSummary(false)
                                    showAiMenu = false
                                }
                            )
                        }
                    }

                    // TTS Voice Audio
                    IconButton(onClick = onReadAloud, modifier = Modifier.size(38.dp)) {
                        Icon(
                            imageVector = if (isSpeaking) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                            contentDescription = "Leer Voz",
                            tint = if (isSpeaking) WdRed else Color.White
                        )
                    }

                    // Share (Compartir)
                    IconButton(
                        onClick = {
                            val sendIntent = Intent().apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TEXT, "$displayTitle\n${article.link}")
                                type = "text/plain"
                            }
                            val shareIntent = Intent.createChooser(sendIntent, "Compartir artículo")
                            context.startActivity(shareIntent)
                        },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Compartir", tint = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun FocusModeBody(rawContent: String) {
    val sentences = remember(rawContent) { rawContent.split(Regex("(?<=[.!?])\\s+")) }
    var currentSentenceIndex by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(true) }

    LaunchedEffect(isPlaying, currentSentenceIndex) {
        if (isPlaying && currentSentenceIndex < sentences.size - 1) {
            val words = sentences[currentSentenceIndex].split(" ").size
            val duration = (words * 300L).coerceAtLeast(1500L)
            delay(duration)
            currentSentenceIndex++
        }
    }

    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { if (currentSentenceIndex > 0) currentSentenceIndex-- },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(Icons.Default.FastRewind, contentDescription = "Atrás", tint = Color.White)
            }
            IconButton(
                onClick = { isPlaying = !isPlaying },
                modifier = Modifier.size(42.dp).background(DarkSurfaceVariant, CircleShape)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = "Pausa/Play",
                    tint = WdAccentBlue
                )
            }
            IconButton(
                onClick = { if (currentSentenceIndex < sentences.size - 1) currentSentenceIndex++ },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(Icons.Default.FastForward, contentDescription = "Adelante", tint = Color.White)
            }
        }

        sentences.forEachIndexed { index, sentence ->
            val isCurrent = index == currentSentenceIndex
            val isPast = index < currentSentenceIndex

            Text(
                text = sentence,
                color = when {
                    isCurrent -> WdAccentYellow
                    isPast -> TextMuted
                    else -> TextSecondary.copy(alpha = 0.4f)
                },
                fontSize = if (isCurrent) 20.sp else 16.sp,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                lineHeight = 28.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { currentSentenceIndex = index }
                    .padding(vertical = 4.dp)
            )
        }
    }
}

@Composable
fun SpritzOverlayView(
    tokens: List<SpritzToken>,
    config: SpritzConfig,
    onClose: () -> Unit
) {
    if (tokens.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            Text("Sin texto para procesar.", color = Color.White)
        }
        return
    }

    var currentIndex by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(false) }
    var wpm by remember { mutableIntStateOf(config.wpm) }

    val currentToken = tokens.getOrNull(currentIndex) ?: tokens.first()

    LaunchedEffect(isPlaying, currentIndex, wpm) {
        if (isPlaying && currentIndex < tokens.size - 1) {
            val baseDelay = (60000 / wpm) * currentToken.delayMultiplier
            delay(baseDelay.toLong().coerceAtLeast(40L))
            currentIndex++
        } else if (currentIndex >= tokens.size - 1) {
            isPlaying = false
        }
    }

    val progress = (currentIndex + 1).toFloat() / tokens.size.toFloat()
    val wordsRemaining = tokens.size - currentIndex
    val minutesLeft = (wordsRemaining / wpm)
    val secondsLeft = ((wordsRemaining % wpm) * 60) / wpm

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(20.dp)
            .testTag("spritz_overlay")
    ) {
        // Top Close and Settings
        Row(
            modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Lectura Rápida (${wpm} WPM)",
                color = WdAccentBlue,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "Cerrar Spritz", tint = Color.White)
            }
        }

        // Center RSVP Word Box with Red Pivot marker
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Guide line top
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(2.dp)
                    .background(Color(0xFF444444))
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Spritz word container with pivot
            val word = currentToken.word
            val pivotIdx = currentToken.pivot.coerceIn(0, word.length - 1)
            val left = word.substring(0, pivotIdx)
            val pivot = word[pivotIdx].toString()
            val right = if (pivotIdx + 1 <= word.length) word.substring(pivotIdx + 1) else ""

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = left,
                    color = Color.White,
                    fontSize = 38.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = pivot,
                    color = WdRed,
                    fontSize = 40.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(30.dp)
                )
                Text(
                    text = right,
                    color = Color.White,
                    fontSize = 38.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Guide line bottom
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(2.dp)
                    .background(Color(0xFF444444))
            )
        }

        // Bottom Controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Progress and remaining time
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = WdAccentBlue,
                trackColor = Color(0xFF333333)
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("${currentIndex + 1} / ${tokens.size}", color = TextSecondary, fontSize = 12.sp)
                Text("Restante: ${minutesLeft}m ${secondsLeft}s", color = TextSecondary, fontSize = 12.sp)
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Controls row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                IconButton(
                    onClick = { currentIndex = (currentIndex - 20).coerceAtLeast(0) },
                    modifier = Modifier.size(46.dp).background(DarkSurfaceVariant, CircleShape)
                ) {
                    Icon(Icons.Default.FastRewind, contentDescription = "Atrás", tint = Color.White)
                }

                IconButton(
                    onClick = { isPlaying = !isPlaying },
                    modifier = Modifier.size(56.dp).background(WdAccentBlue, CircleShape)
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Pausa / Play",
                        tint = Color.Black,
                        modifier = Modifier.size(30.dp)
                    )
                }

                IconButton(
                    onClick = { currentIndex = (currentIndex + 20).coerceAtMost(tokens.size - 1) },
                    modifier = Modifier.size(46.dp).background(DarkSurfaceVariant, CircleShape)
                ) {
                    Icon(Icons.Default.FastForward, contentDescription = "Adelante", tint = Color.White)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Speed slider
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(0.9f)
            ) {
                Text("Velocidad: ", color = TextSecondary, fontSize = 12.sp)
                Slider(
                    value = wpm.toFloat(),
                    onValueChange = { wpm = it.toInt() },
                    valueRange = 150f..900f,
                    steps = 15,
                    colors = SliderDefaults.colors(thumbColor = WdAccentBlue, activeTrackColor = WdAccentBlue),
                    modifier = Modifier.weight(1f)
                )
                Text("${wpm} wpm", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun ImageZoomPreviewDialog(
    imageUrl: String,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
        ) {
            // Interactive Image with pan and pinch-to-zoom
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (scale > 1.2f) {
                                    scale = 1f
                                    offsetX = 0f
                                    offsetY = 0f
                                } else {
                                    scale = 2.5f
                                }
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 6f)
                            if (scale > 1f) {
                                offsetX += pan.x
                                offsetY += pan.y
                            } else {
                                offsetX = 0f
                                offsetY = 0f
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                val zoomCtx = LocalContext.current
                val zoomRequest = remember(imageUrl, zoomCtx) {
                    ImageRequest.Builder(zoomCtx)
                        .data(imageUrl)
                        .size(1440, 1440)
                        .precision(Precision.INEXACT)
                        .crossfade(false)
                        .build()
                }
                AsyncImage(
                    model = zoomRequest,
                    contentDescription = "Vista ampliada de la imagen",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offsetX,
                            translationY = offsetY
                        )
                )
            }

            // Top action bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 24.dp)
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(42.dp)
                        .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cerrar",
                        tint = Color.White
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Zoom level badge
                    if (scale > 1.05f) {
                        Box(
                            modifier = Modifier
                                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "${String.format(java.util.Locale.US, "%.1f", scale)}x",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        IconButton(
                            onClick = {
                                scale = 1f
                                offsetX = 0f
                                offsetY = 0f
                            },
                            modifier = Modifier
                                .size(42.dp)
                                .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.RestartAlt,
                                contentDescription = "Restablecer zoom",
                                tint = Color.White
                            )
                        }
                    }
                }
            }

            // Bottom hint
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "Pellizca para zoom • Doble toque para ampliar",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 12.sp
                )
            }
        }
    }
}
