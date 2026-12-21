package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Feed
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FeedGroup
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkCardBorder
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WdAccentBlue
import com.example.ui.theme.WdAccentYellow

@Composable
fun GroupChipsNav(
    groups: List<FeedGroup>,
    selectedGroupId: String?,
    onGroupSelected: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(DarkBackground)
            .horizontalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // "Inicio" Chip
        val isInicio = selectedGroupId == null || selectedGroupId.isBlank()
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(if (isInicio) WdAccentBlue.copy(alpha = 0.2f) else DarkSurfaceVariant)
                .border(
                    width = 1.dp,
                    color = if (isInicio) WdAccentBlue else DarkCardBorder,
                    shape = RoundedCornerShape(20.dp)
                )
                .clickable { onGroupSelected("", false) }
                .padding(horizontal = 14.dp, vertical = 7.dp)
                .testTag("group_chip_inicio")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Home,
                    contentDescription = "Inicio",
                    tint = if (isInicio) WdAccentBlue else TextSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Inicio",
                    color = if (isInicio) WdAccentBlue else TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // "Archivos" (Internal Storage SQLite Index) Chip
        val isLocalStorage = selectedGroupId == "local_storage"
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(if (isLocalStorage) WdAccentBlue.copy(alpha = 0.25f) else DarkSurfaceVariant)
                .border(
                    width = 1.dp,
                    color = if (isLocalStorage) WdAccentBlue else DarkCardBorder,
                    shape = RoundedCornerShape(20.dp)
                )
                .clickable { onGroupSelected("local_storage", false) }
                .padding(horizontal = 14.dp, vertical = 7.dp)
                .testTag("group_chip_local_storage")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Storage,
                    contentDescription = "Almacenamiento Interno",
                    tint = if (isLocalStorage) WdAccentBlue else TextSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Archivos",
                    color = if (isLocalStorage) WdAccentBlue else TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // "Titulares" Chip (Primary default news stream)
        val isTitulares = selectedGroupId == "titulares"
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(if (isTitulares) WdAccentBlue.copy(alpha = 0.25f) else DarkSurfaceVariant)
                .border(
                    width = 1.dp,
                    color = if (isTitulares) WdAccentBlue else DarkCardBorder,
                    shape = RoundedCornerShape(20.dp)
                )
                .clickable { onGroupSelected("titulares", false) }
                .padding(horizontal = 14.dp, vertical = 7.dp)
                .testTag("group_chip_titulares")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Feed,
                    contentDescription = null,
                    tint = if (isTitulares) WdAccentBlue else TextSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Titulares",
                    color = if (isTitulares) WdAccentBlue else TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // "Relevantes" Chip
        val isRelevantes = selectedGroupId == "relevantes"
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(if (isRelevantes) WdAccentYellow.copy(alpha = 0.2f) else DarkSurfaceVariant)
                .border(
                    width = 1.dp,
                    color = if (isRelevantes) WdAccentYellow else DarkCardBorder,
                    shape = RoundedCornerShape(20.dp)
                )
                .clickable { onGroupSelected("relevantes", false) }
                .padding(horizontal = 14.dp, vertical = 7.dp)
                .testTag("group_chip_relevantes")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Whatshot,
                    contentDescription = null,
                    tint = if (isRelevantes) WdAccentYellow else TextSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Relevantes",
                    color = if (isRelevantes) WdAccentYellow else TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // "Resúmenes" Chip
        val isResumenes = selectedGroupId == "resumenes" || selectedGroupId == "resumen"
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(if (isResumenes) WdAccentYellow.copy(alpha = 0.2f) else DarkSurfaceVariant)
                .border(
                    width = 1.dp,
                    color = if (isResumenes) WdAccentYellow else DarkCardBorder,
                    shape = RoundedCornerShape(20.dp)
                )
                .clickable { onGroupSelected("resumenes", false) }
                .padding(horizontal = 14.dp, vertical = 7.dp)
                .testTag("group_chip_resumenes")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Psychology,
                    contentDescription = null,
                    tint = if (isResumenes) WdAccentYellow else TextSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Resúmenes",
                    color = if (isResumenes) WdAccentYellow else TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Normal Group Chips (skipping titulares, relevantes & resumenes)
        for (g in groups) {
            if (g.id == "titulares" || g.id == "relevantes" || g.id == "resumenes" || g.id == "resumen") continue
            val isSelected = selectedGroupId == g.id
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (isSelected) WdAccentBlue.copy(alpha = 0.2f) else DarkSurfaceVariant)
                    .border(
                        width = 1.dp,
                        color = if (isSelected) WdAccentBlue else DarkCardBorder,
                        shape = RoundedCornerShape(20.dp)
                    )
                    .clickable { onGroupSelected(g.id, g.isPrivate) }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
                    .testTag("group_chip_${g.id}")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (g.isPrivate) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Privado",
                            tint = TextSecondary,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = g.name,
                        color = if (isSelected) WdAccentBlue else TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
        }
    }
}
