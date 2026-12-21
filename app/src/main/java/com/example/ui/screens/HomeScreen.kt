package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FeedGroup
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkCardBorder
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WdAccentBlue
import com.example.ui.theme.WdAccentYellow
import com.example.ui.theme.WdRed

private val HomeCardBorder = BorderStroke(1.dp, DarkCardBorder)

@Composable
fun HomeScreen(
    groups: List<FeedGroup>,
    onSelectGroup: (String, Boolean) -> Unit,
    localTrackCount: Int = 0,
    localFolderCount: Int = 0,
    modifier: Modifier = Modifier
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 150.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
            .testTag("home_grid")
    ) {
        // Local Storage SQLite Index Card
        item {
            GroupCard(
                title = if (localTrackCount > 0) {
                    "Almacenamiento\n($localTrackCount · $localFolderCount carp.)"
                } else {
                    "Almacenamiento Interno"
                },
                icon = Icons.Default.Storage,
                iconColor = WdAccentBlue,
                onClick = { onSelectGroup("local_storage", false) },
                testTag = "card_local_storage"
            )
        }

        // Special "Relevantes" Card
        item {
            GroupCard(
                title = "Relevantes",
                icon = Icons.Default.Whatshot,
                iconColor = WdAccentYellow,
                onClick = { onSelectGroup("relevantes", false) },
                testTag = "card_relevantes"
            )
        }

        // Special "Favoritos" Card
        item {
            GroupCard(
                title = "Favoritos",
                icon = Icons.Default.Star,
                iconColor = WdAccentYellow,
                onClick = { onSelectGroup("favoritos", false) },
                testTag = "card_favoritos"
            )
        }

        // Special "Guardar" (Read Later) Card
        item {
            GroupCard(
                title = "Leer Más Tarde",
                icon = Icons.Default.Bookmark,
                iconColor = WdAccentYellow,
                onClick = { onSelectGroup("guardar", false) },
                testTag = "card_guardar"
            )
        }

        // Special "Resúmenes" Card
        item {
            GroupCard(
                title = "Resúmenes",
                icon = Icons.Default.Psychology,
                iconColor = WdAccentYellow,
                onClick = { onSelectGroup("resumenes", false) },
                testTag = "card_resumenes"
            )
        }

        // Feed Groups Cards
        items(groups, key = { it.id }) { group ->
            GroupCard(
                title = group.name,
                icon = if (group.isPrivate) Icons.Default.Lock else Icons.Default.RssFeed,
                iconColor = if (group.isPrivate) WdRed else WdAccentBlue,
                isPrivate = group.isPrivate,
                onClick = { onSelectGroup(group.id, group.isPrivate) },
                testTag = "card_group_${group.id}"
            )
        }
    }
}

@Composable
fun GroupCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconColor: Color,
    isPrivate: Boolean = false,
    onClick: () -> Unit,
    testTag: String = ""
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        border = HomeCardBorder,
        modifier = Modifier
            .fillMaxWidth()
            .height(130.dp)
            .clickable { onClick() }
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(38.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
