package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.ViewDay
import androidx.compose.material.icons.filled.ViewHeadline
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ViewMode
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkCardBorder
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WdAccentBlue
import com.example.ui.theme.WdAccentYellow
import com.example.ui.theme.WdRed

@Composable
fun HeaderBar(
    title: String,
    subtitle: String,
    isHome: Boolean,
    isSyncing: Boolean,
    isLocalRssSyncing: Boolean = false,
    showAllArticles: Boolean,
    isSearchVisible: Boolean,
    searchQuery: String,
    currentViewMode: ViewMode,
    onHomeClick: () -> Unit,
    onSearchToggle: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onLocalRssSyncClick: () -> Unit = {},
    onSyncAllLocalRssClick: () -> Unit = onLocalRssSyncClick,
    onCloudDownloadClick: () -> Unit,
    onSyncClick: () -> Unit,
    onPlayTtsPlaylistClick: () -> Unit = {},
    isSshRunning: Boolean = false,
    onSshSyncClick: () -> Unit = {},
    isForeignLanguageGroup: Boolean = false,
    isGroupTranslated: Boolean = false,
    isTranslatingGroup: Boolean = false,
    onTranslateGroupClick: () -> Unit = {},
    onShowReadToggle: () -> Unit,
    onSettingsClick: () -> Unit,
    onViewModeChange: (ViewMode) -> Unit,
    onTimelineEditToggle: () -> Unit,
    onOpenFeedEditor: () -> Unit,
    onOpenManageGroups: () -> Unit = {},
    onOpenCheckFeeds: () -> Unit,
    onOpenBatchDelete: () -> Unit,
    onOpenTagGenerator: () -> Unit,
    onOpenTitularKeywords: () -> Unit = {},
    onOpenStatus: () -> Unit = {},
    onOpenLocalStorage: () -> Unit = {},
    onClearSaved: () -> Unit,
    containerColor: Color = DarkBackground,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }

    val isAnySyncRunning = isSyncing || isLocalRssSyncing || isSshRunning
    val rotation = if (isAnySyncRunning) {
        val infiniteTransition = rememberInfiniteTransition(label = "sync_spin")
        val animated by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(1000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "spin_angle"
        )
        animated
    } else {
        0f
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(containerColor)
            .padding(start = 16.dp, end = 0.dp, top = 8.dp, bottom = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // App Title and Subtitle
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    color = TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        color = TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Top Icons (no circular backgrounds, only Search, Cloud Download, Show Read, and 3-dots Menu)
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Search Toggle
                IconButton(
                    onClick = onSearchToggle,
                    modifier = Modifier
                        .size(38.dp)
                        .testTag("search_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Buscar",
                        tint = if (isSearchVisible) WdAccentBlue else Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                // Local RSS Sync Button (directly to the LEFT of CloudDownload icon)
                IconButton(
                    onClick = onLocalRssSyncClick,
                    modifier = Modifier
                        .size(38.dp)
                        .testTag("local_rss_sync_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.RssFeed,
                        contentDescription = "Sincronizar RSS del grupo actual",
                        tint = if (isLocalRssSyncing) WdAccentYellow else Color.White,
                        modifier = Modifier
                            .size(21.dp)
                            .rotate(if (isLocalRssSyncing) rotation else 0f)
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                // Cloud Download Button (download all synced feeds to local app)
                IconButton(
                    onClick = onCloudDownloadClick,
                    modifier = Modifier
                        .size(38.dp)
                        .testTag("cloud_download_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudDownload,
                        contentDescription = "Descargar feeds sincronizados",
                        tint = WdAccentBlue,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                if (isForeignLanguageGroup) {
                    // Translate Group Toggle Button (replaces SSH Sync button for foreign-language groups like _en_sync.txt)
                    IconButton(
                        onClick = onTranslateGroupClick,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("translate_group_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Translate,
                            contentDescription = if (isGroupTranslated) "Mostrar texto original" else "Traducir títulos",
                            tint = when {
                                isTranslatingGroup -> WdAccentYellow
                                isGroupTranslated -> WdAccentBlue
                                else -> Color.White
                            },
                            modifier = Modifier.size(21.dp)
                        )
                    }
                } else {
                    // SSH Sync Button (to the right of CloudDownload icon)
                    IconButton(
                        onClick = onSshSyncClick,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("ssh_sync_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Sync,
                            contentDescription = "Sincronizar por SSH",
                            tint = if (isSshRunning) WdAccentYellow else Color.White,
                            modifier = Modifier
                                .size(21.dp)
                                .rotate(if (isSshRunning) rotation else 0f)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(4.dp))

                // Show Read Toggle (Eye icon to the LEFT of the 3-dot vertical menu)
                IconButton(
                    onClick = onShowReadToggle,
                    modifier = Modifier
                        .size(38.dp)
                        .testTag("show_read_toggle")
                ) {
                    Icon(
                        imageVector = if (showAllArticles) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = if (showAllArticles) "Ocultar leídos" else "Ver leídos",
                        tint = if (showAllArticles) WdAccentYellow else Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }

                // More Menu Dropdown (contains Home, Sincronizar, Sincronizar por SSH, Ajustes, and tools)
                Box {
                    IconButton(
                        onClick = { showMenu = !showMenu },
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("menu_more_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Opciones",
                            tint = Color.White,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        modifier = Modifier.background(DarkSurfaceVariant)
                    ) {
                        DropdownMenuItem(
                            text = { Text("Inicio (Home)", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.Home, contentDescription = null, tint = WdAccentBlue) },
                            onClick = { onHomeClick(); showMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Almacenamiento Interno (SQLite)", color = WdAccentBlue) },
                            leadingIcon = { Icon(Icons.Default.Storage, contentDescription = null, tint = WdAccentBlue) },
                            onClick = { onOpenLocalStorage(); showMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text(if (isLocalRssSyncing) "Sincronizando todos los RSS..." else "Sincronizar todos los RSS en local", color = if (isLocalRssSyncing) WdAccentYellow else TextPrimary) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.RssFeed,
                                    contentDescription = null,
                                    tint = if (isLocalRssSyncing) WdAccentYellow else WdAccentBlue,
                                    modifier = Modifier.rotate(if (isLocalRssSyncing) rotation else 0f)
                                )
                            },
                            onClick = { onSyncAllLocalRssClick(); showMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text(if (isSyncing) "Sincronizando Servidor..." else "Sincronizar Servidor", color = if (isSyncing) WdRed else TextPrimary) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    tint = if (isSyncing) WdRed else Color.White,
                                    modifier = Modifier.rotate(if (isSyncing) rotation else 0f)
                                )
                            },
                            onClick = { onSyncClick(); showMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Leer Lista TTS", color = WdAccentYellow) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.PlaylistPlay,
                                    contentDescription = null,
                                    tint = WdAccentYellow
                                )
                            },
                            onClick = { onPlayTtsPlaylistClick(); showMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text(if (isSshRunning) "Sincronizando por SSH..." else "Sincronizar por SSH", color = if (isSshRunning) WdAccentYellow else TextPrimary) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Terminal,
                                    contentDescription = null,
                                    tint = if (isSshRunning) WdAccentYellow else WdAccentBlue
                                )
                            },
                            onClick = { onSshSyncClick(); showMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Estado y última sincronización", color = WdAccentBlue) },
                            leadingIcon = { Icon(Icons.Default.Info, contentDescription = null, tint = WdAccentBlue) },
                            onClick = { onOpenStatus(); showMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Ajustes y Servidor WebDAV", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null, tint = WdAccentBlue) },
                            onClick = { onSettingsClick(); showMenu = false }
                        )
                        HorizontalDivider(color = DarkCardBorder)
                        DropdownMenuItem(
                            text = { Text("Portadas Grandes", color = TextPrimary) },
                            onClick = { onViewModeChange(ViewMode.COVERS); showMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Carrusel", color = TextPrimary) },
                            onClick = { onViewModeChange(ViewMode.CAROUSEL); showMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Material", color = TextPrimary) },
                            onClick = { onViewModeChange(ViewMode.MATERIAL); showMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Lista", color = TextPrimary) },
                            onClick = { onViewModeChange(ViewMode.LIST); showMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Edición timeline (Selección)", color = WdAccentBlue) },
                            onClick = { onTimelineEditToggle(); showMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Editar palabras clave Titulares", color = WdAccentYellow) },
                            onClick = { onOpenTitularKeywords(); showMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Editar grupo", color = TextPrimary) },
                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, tint = WdAccentBlue) },
                            onClick = { onOpenManageGroups(); showMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Editar y Agregar Feeds", color = TextPrimary) },
                            onClick = { onOpenFeedEditor(); showMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Chequear Feeds", color = TextPrimary) },
                            onClick = { onOpenCheckFeeds(); showMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Generar Etiquetas Titulares (IA)", color = TextPrimary) },
                            onClick = { onOpenTagGenerator(); showMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Borrar Artículos antiguos", color = TextPrimary) },
                            onClick = { onOpenBatchDelete(); showMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Borrar Guardados", color = MaterialTheme.colorScheme.error) },
                            onClick = { onClearSaved(); showMenu = false }
                        )
                    }
                }
            }
        }

        // Search Input Bar (when open)
        if (isSearchVisible) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Filtrar noticias...", color = TextSecondary) },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = WdAccentBlue,
                    unfocusedBorderColor = DarkCardBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedContainerColor = DarkSurfaceVariant,
                    unfocusedContainerColor = DarkSurfaceVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_input_field")
            )
        }
    }
}
