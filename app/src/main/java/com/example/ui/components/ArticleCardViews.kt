package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import java.net.URLEncoder
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.data.model.Article
import com.example.ui.theme.DarkCardBorder
import com.example.ui.theme.DarkSeparator
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WdAccentBlue
import com.example.ui.theme.WdAccentYellow

private val ArticleCardBorder = BorderStroke(1.dp, DarkCardBorder)
private val AiSummaryCardBorder = BorderStroke(1.dp, WdAccentYellow)
private val CoversGradientBrush = Brush.verticalGradient(
    colors = listOf(
        Color.Transparent,
        Color.Black.copy(alpha = 0.5f),
        Color.Black.copy(alpha = 0.95f)
    ),
    startY = 100f
)

// Time ago helper
fun formatTimeAgo(timestamp: Long): String {
    val diff = (System.currentTimeMillis() - timestamp) / 1000
    val hours = diff / 3600
    val days = hours / 24
    return when {
        days > 0 -> "${days}d"
        hours > 0 -> "${hours}h"
        diff / 60 > 0 -> "${diff / 60}m"
        else -> "ahora"
    }
}

// 1. Compact List Item View
@Composable
fun ArticleListItem(
    article: Article,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleSelect: () -> Unit,
    onMarkReadAndArchive: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val imageRequest = remember(article.image, context) {
        if (article.image.isBlank()) null else {
            ImageRequest.Builder(context)
                .data(article.image)
                .size(176, 176)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        }
    }
    val timeAgo = remember(article.timestamp) { formatTimeAgo(article.timestamp) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable {
                if (isSelectionMode) onToggleSelect() else onClick()
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isSelectionMode) {
            IconButton(
                onClick = onToggleSelect,
                modifier = Modifier.size(32.dp).testTag("select_checkbox_${article.hash}")
            ) {
                Icon(
                    imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                    contentDescription = "Seleccionar",
                    tint = if (isSelected) WdAccentBlue else TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
        }

        // Thumbnail on Left/Right
        if (imageRequest != null) {
            AsyncImage(
                model = imageRequest,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(88.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(DarkSurfaceVariant)
            )
            Spacer(modifier = Modifier.width(14.dp))
        }

        // Texts
        Column(
            modifier = Modifier.weight(1f)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = article.sourceTitle.uppercase(),
                    color = WdAccentBlue,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = timeAgo,
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = article.displayTitle,
                color = if (article.isRead) TextMuted else TextPrimary,
                fontSize = 15.sp,
                fontWeight = if (article.isRead) FontWeight.Normal else FontWeight.Bold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 20.sp
            )
        }

        if (!isSelectionMode) {
            IconButton(
                onClick = onMarkReadAndArchive,
                modifier = Modifier.testTag("archive_read_btn_${article.hash}")
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircleOutline,
                    contentDescription = "Marcar como leído y archivar",
                    tint = if (article.isRead) WdAccentBlue else TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun ArticleCoversItem(
    article: Article,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onClick: () -> Unit,
    onToggleSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val imageRequest = remember(article.image, context) {
        if (article.image.isBlank()) null else {
            ImageRequest.Builder(context)
                .data(article.image)
                .size(480, 560)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        }
    }
    val timeAgo = remember(article.timestamp) { formatTimeAgo(article.timestamp) }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        border = ArticleCardBorder,
        modifier = modifier
            .fillMaxWidth()
            .height(340.dp)
            .clickable {
                if (isSelectionMode) onToggleSelect() else onClick()
            }
            .testTag("cover_item_${article.hash}")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Hero Image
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
                        .background(DarkSurfaceVariant)
                )
            }

            // Gradient Overlay
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CoversGradientBrush)
            )

            // Selection Checkbox if in selection mode
            if (isSelectionMode) {
                IconButton(
                    onClick = onToggleSelect,
                    modifier = Modifier
                        .padding(12.dp)
                        .align(Alignment.TopEnd)
                        .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                ) {
                    Icon(
                        imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = "Seleccionar",
                        tint = if (isSelected) WdAccentBlue else Color.White
                    )
                }
            }

            // Bottom Text
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = article.sourceTitle.uppercase(),
                        color = WdAccentBlue,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = timeAgo,
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = article.displayTitle,
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 26.sp
                )
            }
        }
    }
}

// 3. Material 3 Card Item View (with action row)
@Composable
fun ArticleMaterialItem(
    article: Article,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onClick: () -> Unit,
    onToggleSelect: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleSaved: () -> Unit,
    onReadAloud: () -> Unit,
    onSummarizeAi: () -> Unit,
    onCopyArticle: () -> Unit = {},
    onAddToTtsPlaylist: () -> Unit = {},
    onShareTelegram: () -> Unit,
    onShareNtfy: () -> Unit,
    onSendToTtsStudio: () -> Unit = {},
    onSendToWdMsg: () -> Unit = {},
    onMarkReadAndArchive: () -> Unit = {},
    onSendToDropbox: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }

    val imageRequest = remember(article.image, context) {
        if (article.image.isBlank()) null else {
            ImageRequest.Builder(context)
                .data(article.image)
                .size(560, 320)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        }
    }
    val faviconRequest = remember(article.sourceImage, article.link, context) {
        val url = if (article.sourceImage.isNotBlank()) {
            article.sourceImage
        } else {
            val d = com.example.data.remote.WebDavService.getDomain(article.link)
            if (d.isNotBlank()) "https://www.google.com/s2/favicons?domain=$d&sz=64" else ""
        }
        if (url.isBlank()) null else {
            ImageRequest.Builder(context)
                .data(url)
                .size(48, 48)
                .precision(Precision.INEXACT)
                .crossfade(false)
                .build()
        }
    }
    val timeAgo = remember(article.timestamp) { formatTimeAgo(article.timestamp) }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        border = ArticleCardBorder,
        modifier = modifier
            .fillMaxWidth()
            .clickable {
                if (isSelectionMode) onToggleSelect() else onClick()
            }
            .testTag("material_item_${article.hash}")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            // Header Image (if exists)
            if (imageRequest != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                ) {
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    if (isSelectionMode) {
                        IconButton(
                            onClick = onToggleSelect,
                            modifier = Modifier
                                .padding(10.dp)
                                .align(Alignment.TopEnd)
                                .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                        ) {
                            Icon(
                                imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = "Seleccionar",
                                tint = if (isSelected) WdAccentBlue else Color.White
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
            ) {
                // Meta row: Favicon / Source / Time
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (faviconRequest != null) {
                        AsyncImage(
                            model = faviconRequest,
                            contentDescription = null,
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = article.sourceTitle,
                        color = WdAccentBlue,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = timeAgo,
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Title
                Text(
                    text = article.displayTitle,
                    color = if (article.isRead) TextMuted else TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 22.sp
                )

                // AI Summary box if present
                if (!article.aiSummary.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Card(
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkSurfaceVariant),
                        border = AiSummaryCardBorder,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Psychology, contentDescription = null, tint = WdAccentYellow, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Resumen por IA", color = WdAccentYellow, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = article.aiSummary,
                                color = TextPrimary,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                maxLines = 6,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Artículo",
                        color = WdAccentBlue,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }

                // Description snippet
                if (article.displayDescription.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = article.displayDescription,
                        color = TextSecondary,
                        fontSize = 13.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 18.sp
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Action Bar (Material Actions)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Star / Fav
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (article.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = "Favorito",
                            tint = if (article.isFavorite) WdAccentYellow else TextSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // Save / Bookmark
                    IconButton(
                        onClick = onToggleSaved,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (article.isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = "Guardar",
                            tint = if (article.isSaved) WdAccentYellow else TextSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // Compartir (Share)
                    IconButton(
                        onClick = {
                            val sendIntent = Intent().apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TEXT, "${article.title}\n${article.link}")
                                type = "text/plain"
                            }
                            val shareIntent = Intent.createChooser(sendIntent, "Compartir artículo")
                            context.startActivity(shareIntent)
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Compartir",
                            tint = TextSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // TTS Read aloud
                    IconButton(
                        onClick = onReadAloud,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VolumeUp,
                            contentDescription = "Leer voz",
                            tint = TextSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // Enviar a TTS Studio
                    IconButton(
                        onClick = onSendToTtsStudio,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Headphones,
                            contentDescription = "Enviar a TTS Studio",
                            tint = WdAccentBlue,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // Agregar a la Lista TTS (reemplaza wdmsg en barra visible)
                    IconButton(
                        onClick = onAddToTtsPlaylist,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlaylistAdd,
                            contentDescription = "Agregar a Lista TTS",
                            tint = WdAccentBlue,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // Original Link
                    IconButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(article.link))
                            context.startActivity(intent)
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.OpenInBrowser,
                            contentDescription = "Original",
                            tint = TextSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // Mark Read & Archive (Check)
                    IconButton(
                        onClick = onMarkReadAndArchive,
                        modifier = Modifier.testTag("archive_read_btn_${article.hash}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircleOutline,
                            contentDescription = "Marcar leído y archivar",
                            tint = if (article.isRead) WdAccentBlue else TextSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // Menú 3 puntos (más a la derecha)
                    Box {
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Más",
                                tint = TextSecondary,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            modifier = Modifier.background(DarkSurfaceVariant)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Copiar Artículo", color = TextPrimary) },
                                leadingIcon = { Icon(Icons.Default.Description, contentDescription = null, tint = WdAccentBlue) },
                                onClick = {
                                    onCopyArticle()
                                    showMenu = false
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
                                    showMenu = false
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
                                    showMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Enviar por Telegram", color = TextPrimary) },
                                leadingIcon = { Icon(Icons.Default.Send, contentDescription = null, tint = WdAccentBlue) },
                                onClick = {
                                    onShareTelegram()
                                    showMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Compartir con otras apps", color = TextPrimary) },
                                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null, tint = TextSecondary) },
                                onClick = {
                                    val sendIntent = Intent().apply {
                                        action = Intent.ACTION_SEND
                                        putExtra(Intent.EXTRA_TEXT, "${article.title}\n${article.link}")
                                        type = "text/plain"
                                    }
                                    val shareIntent = Intent.createChooser(sendIntent, "Compartir artículo")
                                    context.startActivity(shareIntent)
                                    showMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Enviar a wdmsg", color = WdAccentBlue) },
                                leadingIcon = { Icon(Icons.Default.Forum, contentDescription = null, tint = WdAccentBlue) },
                                onClick = { onSendToWdMsg(); showMenu = false }
                            )
                            DropdownMenuItem(
                                text = { Text("Enviar a TTS Studio", color = WdAccentBlue) },
                                leadingIcon = { Icon(Icons.Default.Headphones, contentDescription = null, tint = WdAccentBlue) },
                                onClick = { onSendToTtsStudio(); showMenu = false }
                            )
                            DropdownMenuItem(
                                text = { Text("Agregar a la Lista TTS", color = WdAccentBlue) },
                                leadingIcon = { Icon(Icons.Default.PlaylistAdd, contentDescription = null, tint = WdAccentBlue) },
                                onClick = {
                                    onAddToTtsPlaylist()
                                    showMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Abrir con wdReadability", color = WdAccentBlue) },
                                leadingIcon = { Icon(Icons.Default.AutoStories, contentDescription = null, tint = WdAccentBlue) },
                                onClick = {
                                    val encoded = try { URLEncoder.encode(article.link, "UTF-8") } catch (_: Exception) { article.link }
                                    val wdUrl = "http://192.168.1.116/dav/web/readability/index.html?url=$encoded"
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(wdUrl))
                                    context.startActivity(intent)
                                    showMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Resumen Breve IA", color = WdAccentYellow) },
                                leadingIcon = { Icon(Icons.Default.Psychology, contentDescription = null, tint = WdAccentYellow) },
                                onClick = { onSummarizeAi(); showMenu = false }
                            )
                            DropdownMenuItem(
                                text = { Text("Enviar a Dropbox (articulos.txt)", color = WdAccentBlue) },
                                leadingIcon = { Icon(Icons.Default.CloudUpload, contentDescription = null, tint = WdAccentBlue) },
                                onClick = { onSendToDropbox(); showMenu = false }
                            )
                            DropdownMenuItem(
                                text = { Text("Marcar leído y archivar", color = TextPrimary) },
                                leadingIcon = { Icon(Icons.Default.CheckCircleOutline, contentDescription = null, tint = WdAccentBlue) },
                                onClick = { onMarkReadAndArchive(); showMenu = false }
                            )
                            DropdownMenuItem(
                                text = { Text("Enviar por Ntfy", color = TextPrimary) },
                                onClick = { onShareNtfy(); showMenu = false }
                            )
                            DropdownMenuItem(
                                text = { Text("Abrir en navegador", color = TextPrimary) },
                                leadingIcon = { Icon(Icons.Default.OpenInBrowser, contentDescription = null, tint = TextSecondary) },
                                onClick = {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(article.link))
                                    context.startActivity(intent)
                                    showMenu = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
