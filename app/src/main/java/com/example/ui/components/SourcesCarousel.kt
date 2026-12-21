package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkCardBorder
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WdAccentBlue

data class SourceItem(
    val title: String,
    val imageUrl: String = "",
    val count: Int = 0
)

@Composable
fun SourcesCarousel(
    sources: List<SourceItem>,
    selectedSource: String?,
    onSourceSelected: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    if (sources.isEmpty()) return

    val scrollState = rememberScrollState()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(DarkBackground)
            .horizontalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // "Todo" item
        val isAllSelected = selectedSource == null
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clickable { onSourceSelected(null) }
                .padding(end = 12.dp)
                .testTag("source_item_all")
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(if (isAllSelected) WdAccentBlue.copy(alpha = 0.25f) else DarkSurfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.GridView,
                    contentDescription = "Todo",
                    tint = if (isAllSelected) WdAccentBlue else Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Todo",
                color = if (isAllSelected) WdAccentBlue else TextSecondary,
                fontSize = 11.sp,
                fontWeight = if (isAllSelected) FontWeight.Bold else FontWeight.Normal
            )
        }

        // Individual Sources
        for (src in sources) {
            val isSelected = selectedSource.equals(src.title, ignoreCase = true)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clickable { onSourceSelected(src.title) }
                    .padding(end = 12.dp)
                    .width(60.dp)
                    .testTag("source_item_${src.title}")
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) WdAccentBlue.copy(alpha = 0.25f) else DarkSurfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (src.imageUrl.isNotBlank()) {
                        var isError by remember(src.imageUrl) { mutableStateOf(false) }
                        val context = LocalContext.current
                        val faviconRequest = remember(src.imageUrl, context) {
                            ImageRequest.Builder(context)
                                .data(src.imageUrl)
                                .size(72, 72)
                                .precision(Precision.INEXACT)
                                .crossfade(false)
                                .build()
                        }
                        if (!isError) {
                            AsyncImage(
                                model = faviconRequest,
                                onError = { isError = true },
                                contentDescription = src.title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            val initials = src.title.take(2).uppercase()
                            Text(
                                text = initials,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        val initials = src.title.take(2).uppercase()
                        Text(
                            text = initials,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = src.title,
                    color = if (isSelected) WdAccentBlue else TextSecondary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
    }
}
