package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.data.model.LocalFolder
import com.example.data.model.LocalMediaFilter
import com.example.data.model.LocalStorageSyncState
import com.example.data.model.LocalStorageTab
import com.example.data.model.LocalTrack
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
import java.io.File
import java.util.Locale

@Composable
fun LocalStorageScreen(
    tracks: List<LocalTrack>,
    folders: List<LocalFolder>,
    totalTrackCount: Int,
    totalAudioCount: Int,
    totalFolderCount: Int,
    syncState: LocalStorageSyncState,
    searchQuery: String,
    selectedFolderPath: String?,
    activeTab: LocalStorageTab,
    mediaFilter: LocalMediaFilter,
    hasStoragePermission: Boolean,
    currentPlayingTrack: LocalTrack?,
    isAudioPlaying: Boolean,
    audioPositionMs: Long,
    audioDurationMs: Long,
    onSearchQueryChange: (String) -> Unit,
    onSelectFolder: (String?) -> Unit,
    onSelectTab: (LocalStorageTab) -> Unit,
    onSelectMediaFilter: (LocalMediaFilter) -> Unit,
    onRequestPermission: () -> Unit,
    onAddSafFolder: () -> Unit,
    onIncrementalSync: () -> Unit,
    onFullResync: () -> Unit,
    onCancelSync: () -> Unit,
    onTrackClick: (LocalTrack) -> Unit,
    onSeekAudio: (Long) -> Unit,
    onNextTrack: () -> Unit,
    onPrevTrack: () -> Unit,
    onStopAudio: () -> Unit,
    onBackHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler {
        if (selectedFolderPath != null) {
            onSelectFolder(null)
        } else {
            onBackHome()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
            .testTag("local_storage_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Search & Sync Controls Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DarkSurface)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Índice SQLite · Almacenamiento",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$totalTrackCount archivos ($totalAudioCount pistas) · $totalFolderCount carpetas",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onAddSafFolder,
                            modifier = Modifier.testTag("local_add_saf_folder_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CreateNewFolder,
                                contentDescription = "Añadir carpeta SAF",
                                tint = WdAccentYellow,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                if (syncState.isSyncing) onCancelSync() else onIncrementalSync()
                            },
                            modifier = Modifier.testTag("local_incremental_sync_button")
                        ) {
                            Icon(
                                imageVector = if (syncState.isSyncing) Icons.Default.Close else Icons.Default.Sync,
                                contentDescription = if (syncState.isSyncing) "Cancelar sincronización" else "Sincronización incremental",
                                tint = if (syncState.isSyncing) WdRed else WdAccentBlue,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        IconButton(
                            onClick = onFullResync,
                            enabled = !syncState.isSyncing,
                            modifier = Modifier.testTag("local_full_resync_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Reindexar todo",
                                tint = if (syncState.isSyncing) TextMuted else TextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    shape = RoundedCornerShape(24.dp),
                    placeholder = {
                        Text(
                            text = "Buscar rutas, título, artista, álbum...",
                            color = TextSecondary,
                            fontSize = 13.sp
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Buscar",
                            tint = WdAccentBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.testTag("local_clear_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Limpiar búsqueda",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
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
                        .testTag("local_storage_search_field")
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Tabs + Media Filter Chips Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = activeTab == LocalStorageTab.TRACKS,
                        onClick = { onSelectTab(LocalStorageTab.TRACKS) },
                        label = {
                            Text(
                                text = "Archivos (${tracks.size})",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.LibraryMusic,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = WdAccentBlue.copy(alpha = 0.22f),
                            selectedLabelColor = WdAccentBlue,
                            selectedLeadingIconColor = WdAccentBlue
                        ),
                        modifier = Modifier.testTag("local_tab_tracks")
                    )

                    FilterChip(
                        selected = activeTab == LocalStorageTab.FOLDERS,
                        onClick = { onSelectTab(LocalStorageTab.FOLDERS) },
                        label = {
                            Text(
                                text = "Carpetas (${folders.size})",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Folder,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = WdAccentYellow.copy(alpha = 0.2f),
                            selectedLabelColor = WdAccentYellow,
                            selectedLeadingIconColor = WdAccentYellow
                        ),
                        modifier = Modifier.testTag("local_tab_folders")
                    )

                    if (activeTab == LocalStorageTab.TRACKS) {
                        FilterChip(
                            selected = mediaFilter == LocalMediaFilter.ALL,
                            onClick = { onSelectMediaFilter(LocalMediaFilter.ALL) },
                            label = { Text("Todo", fontSize = 12.sp) },
                            modifier = Modifier.testTag("local_filter_all")
                        )
                        FilterChip(
                            selected = mediaFilter == LocalMediaFilter.AUDIO_ONLY,
                            onClick = { onSelectMediaFilter(LocalMediaFilter.AUDIO_ONLY) },
                            label = { Text("Audio", fontSize = 12.sp) },
                            modifier = Modifier.testTag("local_filter_audio")
                        )
                        FilterChip(
                            selected = mediaFilter == LocalMediaFilter.DOCUMENTS_OTHER,
                            onClick = { onSelectMediaFilter(LocalMediaFilter.DOCUMENTS_OTHER) },
                            label = { Text("Otros", fontSize = 12.sp) },
                            modifier = Modifier.testTag("local_filter_other")
                        )
                    }
                }

                // Selected Folder Breadcrumb Pill
                if (selectedFolderPath != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        color = WdAccentBlue.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, WdAccentBlue.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.FolderOpen,
                                contentDescription = null,
                                tint = WdAccentBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = selectedFolderPath,
                                color = TextPrimary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onSelectFolder(null) },
                                modifier = Modifier.testTag("local_clear_folder_filter")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Quitar filtro de carpeta",
                                    tint = WdAccentBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Real-time Incremental Sync Progress Banner (never blocks browsing SQLite index)
            AnimatedVisibility(
                visible = syncState.isSyncing || syncState.phaseMessage.isNotBlank() || syncState.errorMessage != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                SyncProgressBanner(
                    syncState = syncState,
                    onCancel = onCancelSync
                )
            }

            // Permission Banner when storage permission is not yet granted
            if (!hasStoragePermission) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkSurfaceVariant),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .border(1.dp, WdAccentYellow.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Storage,
                                contentDescription = null,
                                tint = WdAccentYellow,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Acceso al almacenamiento interno",
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Concede permiso de lectura o añade carpetas con SAF para indexar rutas, metadatos y carátulas en SQLite.",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onRequestPermission,
                                colors = ButtonDefaults.buttonColors(containerColor = WdAccentBlue),
                                modifier = Modifier.testTag("local_grant_permission_button")
                            ) {
                                Text("Conceder permiso", color = DarkBackground, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onAddSafFolder,
                                modifier = Modifier.testTag("local_saf_fallback_button")
                            ) {
                                Text("Añadir carpeta", color = WdAccentYellow, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // Main Immediate SQLite Index Content (Tracks or Folders)
            val bottomPadding = if (currentPlayingTrack != null) 118.dp else 20.dp

            when (activeTab) {
                LocalStorageTab.TRACKS -> {
                    if (tracks.isEmpty()) {
                        EmptyLocalIndexState(
                            isSyncing = syncState.isSyncing,
                            hasQuery = searchQuery.isNotBlank(),
                            onIncrementalSync = onIncrementalSync,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = 14.dp,
                                end = 14.dp,
                                top = 8.dp,
                                bottom = bottomPadding
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .testTag("local_tracks_list")
                        ) {
                            items(
                                items = tracks,
                                key = { it.path },
                                contentType = { if (it.isAudio) "audio_track" else "generic_file" }
                            ) { track ->
                                LocalTrackCard(
                                    track = track,
                                    isPlaying = currentPlayingTrack?.path == track.path && isAudioPlaying,
                                    isSelectedTrack = currentPlayingTrack?.path == track.path,
                                    onClick = { onTrackClick(track) }
                                )
                            }
                        }
                    }
                }

                LocalStorageTab.FOLDERS -> {
                    if (folders.isEmpty()) {
                        EmptyLocalIndexState(
                            isSyncing = syncState.isSyncing,
                            hasQuery = searchQuery.isNotBlank(),
                            onIncrementalSync = onIncrementalSync,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = 14.dp,
                                end = 14.dp,
                                top = 8.dp,
                                bottom = bottomPadding
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .testTag("local_folders_list")
                        ) {
                            items(
                                items = folders,
                                key = { it.folderPath },
                                contentType = { "local_folder" }
                            ) { folder ->
                                LocalFolderCard(
                                    folder = folder,
                                    onClick = { onSelectFolder(folder.folderPath) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Audio Mini-Player
        if (currentPlayingTrack != null) {
            LocalAudioMiniPlayer(
                track = currentPlayingTrack,
                isPlaying = isAudioPlaying,
                positionMs = audioPositionMs,
                durationMs = audioDurationMs,
                onPlayPause = { onTrackClick(currentPlayingTrack) },
                onSeek = onSeekAudio,
                onNext = onNextTrack,
                onPrev = onPrevTrack,
                onClose = onStopAudio,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            )
        }
    }
}

@Composable
private fun SyncProgressBanner(
    syncState: LocalStorageSyncState,
    onCancel: () -> Unit
) {
    Surface(
        color = DarkSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, DarkCardBorder, RoundedCornerShape(12.dp))
            .testTag("local_sync_progress_banner")
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (syncState.isSyncing) Icons.Default.Sync else Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = when {
                        syncState.errorMessage != null -> WdRed
                        syncState.isSyncing -> WdAccentBlue
                        else -> Color(0xFF4CAF50)
                    },
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = syncState.phaseMessage.ifBlank { "Índice SQLite listo" },
                    color = TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (syncState.isSyncing) {
                    val pct = (syncState.progress * 100).toInt().coerceIn(0, 100)
                    Text(
                        text = "$pct%",
                        color = WdAccentBlue,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (syncState.isSyncing) {
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { syncState.progress.coerceIn(0f, 1f) },
                    color = WdAccentBlue,
                    trackColor = DarkBackground,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .testTag("local_sync_progress_bar")
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Omitidas: ${syncState.skippedFoldersCount} carp. · ${syncState.skippedTracksCount} pistas",
                        color = TextSecondary,
                        fontSize = 10.sp
                    )
                    Text(
                        text = "Nuevas/Mod: ${syncState.updatedTracksCount}",
                        color = WdAccentYellow,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun LocalTrackCard(
    track: LocalTrack,
    isPlaying: Boolean,
    isSelectedTrack: Boolean,
    onClick: () -> Unit
) {
    val coverFile = remember(track.coverPath) {
        track.coverPath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
    }
    val borderColor = if (isSelectedTrack) WdAccentBlue else DarkCardBorder

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelectedTrack) WdAccentBlue.copy(alpha = 0.12f) else DarkSurface
        ),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .testTag("local_track_item_${track.fileName}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Cover Art / File Icon Thumbnail
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.linearGradient(
                            colors = if (track.isAudio) {
                                listOf(Color(0xFF1D3557), Color(0xFF2B4C7E))
                            } else {
                                listOf(DarkSurfaceVariant, Color(0xFF2C2C34))
                            }
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (coverFile != null) {
                    val coverCtx = LocalContext.current
                    val coverReq = remember(coverFile, coverCtx) {
                        ImageRequest.Builder(coverCtx)
                            .data(coverFile)
                            .size(128, 128)
                            .precision(Precision.INEXACT)
                            .crossfade(false)
                            .build()
                    }
                    AsyncImage(
                        model = coverReq,
                        contentDescription = "Carátula de ${track.title}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = if (track.isAudio) Icons.Default.MusicNote else Icons.AutoMirrored.Filled.InsertDriveFile,
                        contentDescription = null,
                        tint = if (track.isAudio) WdAccentBlue else WdAccentYellow,
                        modifier = Modifier.size(26.dp)
                    )
                }

                if (isSelectedTrack) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.4f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "En reproducción" else "Pausado",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    color = if (isSelectedTrack) WdAccentBlue else TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val metaParts = buildList {
                    if (track.artist.isNotBlank()) add(track.artist)
                    if (track.album.isNotBlank()) add(track.album)
                    if (track.durationMs > 0L) add(formatDurationMs(track.durationMs))
                }
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" · "),
                        color = TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = "${track.folderName} · ${formatFileSize(track.sizeBytes)} · ${track.path}",
                    color = TextMuted,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (track.isAudio) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Default.AudioFile,
                    contentDescription = null,
                    tint = if (isSelectedTrack) WdAccentBlue else TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun LocalFolderCard(
    folder: LocalFolder,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, DarkCardBorder, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .testTag("local_folder_item_${folder.displayName}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(WdAccentYellow.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Folder,
                    contentDescription = null,
                    tint = WdAccentYellow,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.displayName,
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = folder.folderPath,
                    color = TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${folder.itemCount} elementos · Firma #${folder.folderSignature.take(8)}",
                    color = TextMuted,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LocalAudioMiniPlayer(
    track: LocalTrack,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val coverFile = remember(track.coverPath) {
        track.coverPath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
    }
    val safeDuration = durationMs.coerceAtLeast(1L)
    val sliderFraction = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

    Surface(
        color = DarkSurfaceVariant,
        tonalElevation = 8.dp,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, WdAccentBlue.copy(alpha = 0.45f), RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .testTag("local_audio_mini_player")
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(DarkSurface),
                    contentAlignment = Alignment.Center
                ) {
                    if (coverFile != null) {
                        val miniCtx = LocalContext.current
                        val miniReq = remember(coverFile, miniCtx) {
                            ImageRequest.Builder(miniCtx)
                                .data(coverFile)
                                .size(128, 128)
                                .precision(Precision.INEXACT)
                                .crossfade(false)
                                .build()
                        }
                        AsyncImage(
                            model = miniReq,
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = WdAccentBlue,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist.ifBlank { track.folderName },
                        color = TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(onClick = onPrev) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = "Anterior",
                        tint = TextPrimary
                    )
                }
                IconButton(
                    onClick = onPlayPause,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(WdAccentBlue.copy(alpha = 0.2f))
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pausar" else "Reproducir",
                        tint = WdAccentBlue
                    )
                }
                IconButton(onClick = onNext) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Siguiente",
                        tint = TextPrimary
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cerrar reproductor",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatDurationMs(positionMs),
                    color = TextMuted,
                    fontSize = 10.sp
                )
                Slider(
                    value = sliderFraction,
                    onValueChange = { frac -> onSeek((frac * safeDuration).toLong()) },
                    colors = SliderDefaults.colors(
                        thumbColor = WdAccentBlue,
                        activeTrackColor = WdAccentBlue,
                        inactiveTrackColor = DarkBackground
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                )
                Text(
                    text = formatDurationMs(durationMs),
                    color = TextMuted,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
private fun EmptyLocalIndexState(
    isSyncing: Boolean,
    hasQuery: Boolean,
    onIncrementalSync: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Default.Storage,
            contentDescription = null,
            tint = WdAccentBlue,
            modifier = Modifier.size(48.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = when {
                isSyncing -> "Indexando almacenamiento interno..."
                hasQuery -> "No se encontraron archivos que coincidan con la búsqueda"
                else -> "El índice SQLite está vacío"
            },
            color = TextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Pulsa Sincronizar para indexar rutas, metadatos y carátulas.",
            color = TextSecondary,
            fontSize = 12.sp
        )
        if (!isSyncing && !hasQuery) {
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onIncrementalSync,
                colors = ButtonDefaults.buttonColors(containerColor = WdAccentBlue),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Escanear almacenamiento", color = DarkBackground, fontWeight = FontWeight.Bold)
            }
        }
    }
}

private fun formatDurationMs(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = ms / 1000L
    val hours = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
    } else {
        String.format(Locale.US, "%d:%02d", mins, secs)
    }
}

private fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytes >= gb -> String.format(Locale.US, "%.1f GB", bytes / gb)
        bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
        bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
        else -> "$bytes B"
    }
}
