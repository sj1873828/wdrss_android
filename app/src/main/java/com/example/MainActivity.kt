package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ViewMode
import com.example.ui.components.GroupChipsNav
import com.example.ui.components.HeaderBar
import com.example.ui.components.SshTerminalBottomBar
import com.example.ui.screens.ArticlesScreen
import com.example.ui.screens.BatchDeleteDialog
import com.example.ui.screens.FeedEditorDialog
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ManageGroupsDialog
import com.example.ui.screens.LocalStorageScreen
import com.example.ui.screens.ReaderScreen
import com.example.ui.screens.SettingsDialog
import com.example.ui.screens.StatusInfoDialog
import com.example.ui.screens.TitularKeywordsDialog
import com.example.ui.screens.TtsPlaylistScreen
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MyApplicationTheme {
                MainContent(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun MainContent(viewModel: MainViewModel) {
    val context = androidx.compose.ui.platform.LocalContext.current

    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
        val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
            contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
        ) { isGranted ->
            if (!isGranted) {
                android.util.Log.w("MainActivity", "POST_NOTIFICATIONS permission denied")
            }
        }
        LaunchedEffect(Unit) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val currentGroup by viewModel.currentGroup.collectAsStateWithLifecycle()
    val isPrivateGroup by viewModel.isPrivateGroup.collectAsStateWithLifecycle()
    val currentFilterSource by viewModel.currentFilterSource.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val isSearchVisible by viewModel.isSearchVisible.collectAsStateWithLifecycle()
    val showAllArticles by viewModel.showAllArticles.collectAsStateWithLifecycle()
    val viewMode by viewModel.viewMode.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val isLocalRssSyncing by viewModel.isLocalRssSyncing.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    val isSelectionMode by viewModel.isSelectionMode.collectAsStateWithLifecycle()
    val selectedHashes by viewModel.selectedHashes.collectAsStateWithLifecycle()
    val currentReaderArticle by viewModel.currentReaderArticle.collectAsStateWithLifecycle()
    val isFetchingFullContent by viewModel.isFetchingFullContent.collectAsStateWithLifecycle()
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val articles by viewModel.articles.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val ttsCurrentParagraphIndex by viewModel.ttsCurrentParagraphIndex.collectAsStateWithLifecycle()
    val articleFontSize by viewModel.articleFontSize.collectAsStateWithLifecycle()
    val lastSyncTime by viewModel.lastSyncTime.collectAsStateWithLifecycle()

    val isSshRunning by viewModel.isSshRunning.collectAsStateWithLifecycle()
    val sshLogs by viewModel.sshLogs.collectAsStateWithLifecycle()
    val isTerminalVisible by viewModel.isTerminalVisible.collectAsStateWithLifecycle()
    val isTerminalExpanded by viewModel.isTerminalExpanded.collectAsStateWithLifecycle()

    val isActiveGroupForeignLanguage by viewModel.isActiveGroupForeignLanguage.collectAsStateWithLifecycle()
    val isGroupTranslated by viewModel.isGroupTranslated.collectAsStateWithLifecycle()
    val isTranslatingGroup by viewModel.isTranslatingGroup.collectAsStateWithLifecycle()
    val isReaderTranslated by viewModel.isReaderTranslated.collectAsStateWithLifecycle()
    val isTranslatingArticle by viewModel.isTranslatingArticle.collectAsStateWithLifecycle()

    val showSettingsDialog by viewModel.showSettingsDialog.collectAsStateWithLifecycle()
    val showFeedEditorDialog by viewModel.showFeedEditorDialog.collectAsStateWithLifecycle()
    val showManageGroupsDialog by viewModel.showManageGroupsDialog.collectAsStateWithLifecycle()
    val manageableGroups by viewModel.manageableGroups.collectAsStateWithLifecycle()
    val isLoadingManageableGroups by viewModel.isLoadingManageableGroups.collectAsStateWithLifecycle()
    val showBatchDeleteDialog by viewModel.showBatchDeleteDialog.collectAsStateWithLifecycle()
    val showTitularKeywordsDialog by viewModel.showTitularKeywordsDialog.collectAsStateWithLifecycle()
    val showWdMsgDialog by viewModel.showWdMsgDialog.collectAsStateWithLifecycle()
    val wdMsgArticle by viewModel.wdMsgArticle.collectAsStateWithLifecycle()
    val titularKeywords by viewModel.titularKeywords.collectAsStateWithLifecycle()
    val dateFilterHours by viewModel.dateFilterHours.collectAsStateWithLifecycle()
    val isLoadingArchive by viewModel.isLoadingArchive.collectAsStateWithLifecycle()
    val showStatusDialog by viewModel.showStatusDialog.collectAsStateWithLifecycle()
    val statusInfo by viewModel.statusInfo.collectAsStateWithLifecycle()
    val isLoadingStatus by viewModel.isLoadingStatus.collectAsStateWithLifecycle()

    // OrgCast TTS Playlist Player States
    val showTtsPlaylistScreen by viewModel.showTtsPlaylistScreen.collectAsStateWithLifecycle()
    val ttsPlaylist by viewModel.ttsPlaylist.collectAsStateWithLifecycle()
    val ttsCurrentArticleHash by viewModel.ttsCurrentArticleHash.collectAsStateWithLifecycle()
    val currentPlaylistArticleIndex by viewModel.currentPlaylistArticleIndexState.collectAsStateWithLifecycle()
    val activeTtsChunks by viewModel.activeTtsChunksFlow.collectAsStateWithLifecycle()
    val ttsSpeed by viewModel.ttsSpeed.collectAsStateWithLifecycle()
    val isAiSummariesPlaylistMode by viewModel.isAiSummariesPlaylistMode.collectAsStateWithLifecycle()
    val redownloadingArticleHash by viewModel.redownloadingArticleHash.collectAsStateWithLifecycle()

    // Local Storage SQLite Index States
    val localTracks by viewModel.localTracks.collectAsStateWithLifecycle()
    val localFolders by viewModel.localFolders.collectAsStateWithLifecycle()
    val localTrackCount by viewModel.localTrackCount.collectAsStateWithLifecycle()
    val localAudioCount by viewModel.localAudioCount.collectAsStateWithLifecycle()
    val localFolderCount by viewModel.localFolderCount.collectAsStateWithLifecycle()
    val localSyncState by viewModel.localStorageSyncState.collectAsStateWithLifecycle()
    val localSearchQuery by viewModel.localSearchQuery.collectAsStateWithLifecycle()
    val selectedLocalFolderPath by viewModel.selectedLocalFolderPath.collectAsStateWithLifecycle()
    val localStorageTab by viewModel.localStorageTab.collectAsStateWithLifecycle()
    val localMediaFilter by viewModel.localMediaFilter.collectAsStateWithLifecycle()
    val hasLocalStoragePermission by viewModel.hasLocalStoragePermission.collectAsStateWithLifecycle()
    val globalSearchLocalMatches by viewModel.globalSearchLocalMatches.collectAsStateWithLifecycle()
    val currentPlayingLocalTrack by viewModel.currentPlayingLocalTrack.collectAsStateWithLifecycle()
    val isLocalAudioPlaying by viewModel.isLocalAudioPlaying.collectAsStateWithLifecycle()
    val localAudioPositionMs by viewModel.localAudioPositionMs.collectAsStateWithLifecycle()
    val localAudioDurationMs by viewModel.localAudioDurationMs.collectAsStateWithLifecycle()

    val storagePermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onLocalStoragePermissionResult(granted)
    }

    val safFolderLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        viewModel.onSafFolderSelected(uri)
    }

    val requestStoragePermissionAction = {
        val perm = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            android.Manifest.permission.READ_MEDIA_AUDIO
        } else {
            android.Manifest.permission.READ_EXTERNAL_STORAGE
        }
        storagePermissionLauncher.launch(perm)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val articlesListState = rememberLazyListState()

    // Reset scroll to top ONLY when user changes group
    LaunchedEffect(currentGroup) {
        articlesListState.scrollToItem(0)
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(DarkBackground)
        ) {
            // Main Feed / Home View (kept mounted so scroll position is preserved when viewing articles)
            Column(modifier = Modifier.fillMaxSize()) {
                    val isCarouselMode = viewMode == ViewMode.CAROUSEL && currentGroup != null

                    val titleText = when (currentGroup) {
                        null, "" -> "wdrss"
                        "local_storage" -> "Almacenamiento"
                        "relevantes" -> "Relevantes"
                        "favoritos" -> "Favoritos"
                        "guardar" -> "Guardar"
                        "resumenes", "resumen" -> "Resúmenes"
                        else -> currentGroup!!.replaceFirstChar { it.uppercase() }
                    }

                    val subtitleText = if (currentGroup == "local_storage") {
                        "$localTrackCount archivos ($localAudioCount pistas) • $localFolderCount carpetas"
                    } else if (lastSyncTime.isNotBlank()) {
                        "Actualizado: $lastSyncTime  •  ${articles.size} artículos"
                    } else {
                        "${articles.size} artículos"
                    }

                    val renderHeaderBar: @Composable (androidx.compose.ui.graphics.Color) -> Unit = { bgColor ->
                        HeaderBar(
                            title = titleText,
                            subtitle = subtitleText,
                            isHome = currentGroup == null,
                            isSyncing = isSyncing,
                            isLocalRssSyncing = isLocalRssSyncing,
                            showAllArticles = showAllArticles,
                            isSearchVisible = isSearchVisible,
                            searchQuery = searchQuery,
                            currentViewMode = viewMode,
                            onHomeClick = { viewModel.goHome() },
                            onSearchToggle = { viewModel.toggleSearch() },
                            onSearchQueryChange = { viewModel.setSearchQuery(it) },
                            onLocalRssSyncClick = { viewModel.syncActiveGroupLocalRss() },
                            onSyncAllLocalRssClick = { viewModel.syncAllFeedsLocalRss() },
                            onCloudDownloadClick = { viewModel.downloadAllFeedsFromCloud() },
                            onSyncClick = { viewModel.syncAll() },
                            onPlayTtsPlaylistClick = { viewModel.playTtsPlaylist() },
                            isSshRunning = isSshRunning,
                            onSshSyncClick = { viewModel.executeSshSync() },
                            isForeignLanguageGroup = isActiveGroupForeignLanguage,
                            isGroupTranslated = isGroupTranslated,
                            isTranslatingGroup = isTranslatingGroup,
                            onTranslateGroupClick = { viewModel.toggleGroupTranslation() },
                            onShowReadToggle = { viewModel.toggleShowAllArticles() },
                            onSettingsClick = { viewModel.showSettingsDialog.value = true },
                            onViewModeChange = { viewModel.setViewMode(it) },
                            onTimelineEditToggle = { viewModel.toggleSelectionMode() },
                            onOpenFeedEditor = { viewModel.showFeedEditorDialog.value = true },
                            onOpenManageGroups = { viewModel.openManageGroups() },
                            onOpenCheckFeeds = {
                                viewModel.syncAll()
                            },
                            onOpenBatchDelete = { viewModel.showBatchDeleteDialog.value = true },
                            onOpenTagGenerator = {
                                // Tag generator
                            },
                            onOpenTitularKeywords = { viewModel.showTitularKeywordsDialog.value = true },
                            onOpenStatus = { viewModel.openStatusModal() },
                            onOpenLocalStorage = { viewModel.selectGroup("local_storage", false) },
                            onClearSaved = {
                                // Clear saved
                            },
                            containerColor = bgColor
                        )
                    }

                    if (!isCarouselMode) {
                        renderHeaderBar(DarkBackground)

                        // Horizontal Group Chips Nav
                        GroupChipsNav(
                            groups = groups,
                            selectedGroupId = currentGroup,
                            onGroupSelected = { id, isPriv ->
                                viewModel.selectGroup(id, isPriv)
                            }
                        )
                    }

                    // Instant SQLite search match shortcut when searching outside Local Storage
                    if (isSearchVisible && searchQuery.isNotBlank() && currentGroup != "local_storage" && globalSearchLocalMatches.isNotEmpty()) {
                        Surface(
                            onClick = { viewModel.openLocalStorageFromGlobalSearch() },
                            color = com.example.ui.theme.WdAccentBlue.copy(alpha = 0.16f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .testTag("global_search_local_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${globalSearchLocalMatches.size} archivos en Almacenamiento Interno coinciden con \"$searchQuery\" — Ver",
                                    color = com.example.ui.theme.WdAccentBlue,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    // Body: Home Screen vs Local Storage SQLite Index vs Articles Screen
                    if (currentGroup == null) {
                        HomeScreen(
                            groups = groups,
                            localTrackCount = localTrackCount,
                            localFolderCount = localFolderCount,
                            onSelectGroup = { id, isPriv ->
                                viewModel.selectGroup(id, isPriv)
                            }
                        )
                    } else if (currentGroup == "local_storage") {
                        LocalStorageScreen(
                            tracks = localTracks,
                            folders = localFolders,
                            totalTrackCount = localTrackCount,
                            totalAudioCount = localAudioCount,
                            totalFolderCount = localFolderCount,
                            syncState = localSyncState,
                            searchQuery = localSearchQuery.ifEmpty { searchQuery },
                            selectedFolderPath = selectedLocalFolderPath,
                            activeTab = localStorageTab,
                            mediaFilter = localMediaFilter,
                            hasStoragePermission = hasLocalStoragePermission,
                            currentPlayingTrack = currentPlayingLocalTrack,
                            isAudioPlaying = isLocalAudioPlaying,
                            audioPositionMs = localAudioPositionMs,
                            audioDurationMs = localAudioDurationMs,
                            onSearchQueryChange = { viewModel.setLocalSearchQuery(it) },
                            onSelectFolder = { viewModel.setSelectedLocalFolder(it) },
                            onSelectTab = { viewModel.setLocalStorageTab(it) },
                            onSelectMediaFilter = { viewModel.setLocalMediaFilter(it) },
                            onRequestPermission = requestStoragePermissionAction,
                            onAddSafFolder = { safFolderLauncher.launch(null) },
                            onIncrementalSync = { viewModel.syncLocalStorage(forceFullResync = false) },
                            onFullResync = { viewModel.syncLocalStorage(forceFullResync = true) },
                            onCancelSync = { viewModel.cancelLocalStorageSync() },
                            onTrackClick = { viewModel.playOrToggleLocalTrack(it) },
                            onSeekAudio = { viewModel.seekLocalAudio(it) },
                            onNextTrack = { viewModel.playNextLocalTrack() },
                            onPrevTrack = { viewModel.playPrevLocalTrack() },
                            onStopAudio = { viewModel.stopLocalAudio() },
                            onBackHome = { viewModel.goHome() }
                        )
                    } else {
                        ArticlesScreen(
                            articles = articles,
                            viewMode = viewMode,
                            currentGroup = currentGroup,
                            selectedSource = currentFilterSource,
                            isSelectionMode = isSelectionMode,
                            selectedHashes = selectedHashes,
                            onArticleClick = { viewModel.openReader(it) },
                            onToggleSelect = { viewModel.toggleArticleSelection(it.hash) },
                            onSourceSelected = { viewModel.setFilterSource(it) },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onToggleSaved = { viewModel.toggleSaved(it) },
                            onReadAloud = { viewModel.startCarouselTts(it) },
                            onCarouselTts = { viewModel.startCarouselTts(it) },
                            onSummarizeAi = { viewModel.generateAiSummary(it) },
                            onCopyArticle = { viewModel.copyArticleToClipboard(context, it) },
                            onAddToTtsPlaylist = { viewModel.addToTtsPlaylist(it) },
                            onShareTelegram = { viewModel.sendTelegram(it, "") },
                            onShareNtfy = { },
                            onSendToTtsStudio = { viewModel.sendToTtsStudio(it) },
                            onSendToWdMsg = { viewModel.openWdMsgDialog(it) },
                            onHomeClick = { viewModel.goHome() },
                            onLocalRssSyncClick = { viewModel.syncAllFeedsLocalRss() },
                            onServerSyncClick = { viewModel.syncAll() },
                            onCloudDownloadClick = { viewModel.downloadAllFeedsFromCloud() },
                            onViewModeChange = { viewModel.setViewMode(it) },
                            onSettingsClick = { viewModel.showSettingsDialog.value = true },
                            isGroupTranslated = isGroupTranslated,
                            onToggleGroupTranslation = { viewModel.toggleGroupTranslation() },
                            carouselFloatingHeader = {
                                renderHeaderBar(androidx.compose.ui.graphics.Color.Transparent)
                            },
                            onArticlesSeenOnScroll = { seenList ->
                                viewModel.markArticlesAsSeenOnScroll(seenList)
                            },
                            onSaveSelected = { viewModel.saveSelected() },
                            onFavoriteSelected = { viewModel.favoriteSelected() },
                            onDeleteSelected = { viewModel.deleteSelected() },
                            onCancelSelection = { viewModel.clearSelection() },
                            onLoadMore = { viewModel.onLoadMoreCurrentGroup() },
                            selectedDateHours = dateFilterHours,
                            onDateHoursSelected = { viewModel.setDateFilterHours(it) },
                            isLoadingArchive = isLoadingArchive,
                            onMarkReadAndArchive = { viewModel.markReadAndArchive(it) },
                            onSendToDropbox = { viewModel.sendToDropbox(it) },
                            listState = articlesListState
                        )
                    }
                }

            // Reader Screen (Overlay when active)
            if (currentReaderArticle != null) {
                ReaderScreen(
                    article = currentReaderArticle!!,
                    isSpeaking = isSpeaking,
                    currentTtsParagraphIndex = ttsCurrentParagraphIndex,
                    isFetchingFullContent = isFetchingFullContent,
                    isTranslated = isReaderTranslated,
                    isTranslating = isTranslatingArticle,
                    fontSize = articleFontSize,
                    onIncreaseFontSize = { viewModel.increaseArticleFontSize() },
                    onDecreaseFontSize = { viewModel.decreaseArticleFontSize() },
                    onSeekTts = { chunkIndex ->
                        viewModel.seekTtsToParagraph(currentReaderArticle!!, chunkIndex)
                    },
                    onBack = { viewModel.closeReader() },
                    onToggleFavorite = { viewModel.toggleFavorite(currentReaderArticle!!) },
                    onToggleSaved = { viewModel.toggleSaved(currentReaderArticle!!) },
                    onReadAloud = {
                        viewModel.toggleTtsForArticle(currentReaderArticle!!)
                    },
                    onGenerateAiSummary = { isShort ->
                        viewModel.generateAiSummary(currentReaderArticle!!, isShort)
                    },
                    onCopyArticle = {
                        viewModel.copyArticleToClipboard(context, currentReaderArticle!!)
                    },
                    onAddToTtsPlaylist = {
                        viewModel.addToTtsPlaylist(currentReaderArticle!!)
                    },
                    onShareTelegram = {
                        viewModel.sendTelegram(currentReaderArticle!!, "")
                    },
                    onShareNtfy = {
                        // Ntfy
                    },
                    onSendToTtsStudio = {
                        viewModel.sendToTtsStudio(currentReaderArticle!!)
                    },
                    onOpenWdReadability = {
                        viewModel.openWdReadability(context, currentReaderArticle!!)
                    },
                    onToggleTranslate = {
                        viewModel.toggleReaderTranslation()
                    }
                )
            }

            // OrgCast TTS Playlist Screen (Overlay when active)
            if (showTtsPlaylistScreen) {
                TtsPlaylistScreen(
                    playlist = ttsPlaylist,
                    currentArticleHash = ttsCurrentArticleHash,
                    currentArticleIndex = currentPlaylistArticleIndex,
                    isSpeaking = isSpeaking,
                    currentParagraphIndex = ttsCurrentParagraphIndex,
                    activeChunks = activeTtsChunks,
                    ttsSpeed = ttsSpeed,
                    isAiSummariesOnly = isAiSummariesPlaylistMode,
                    onToggleAiSummariesOnly = { viewModel.toggleAiSummariesPlaylistMode() },
                    onPlayPause = {
                        val currentArt = ttsPlaylist.getOrNull(currentPlaylistArticleIndex)
                        if (currentArt != null) {
                            viewModel.toggleTtsForArticle(currentArt)
                        } else {
                            viewModel.playTtsPlaylist()
                        }
                    },
                    onPlayItem = { index ->
                        viewModel.playPlaylistItem(index)
                    },
                    onNextArticle = { viewModel.nextPlaylistArticle() },
                    onPrevArticle = { viewModel.prevPlaylistArticle() },
                    onNextChunk = { viewModel.nextChunk() },
                    onPrevChunk = { viewModel.prevChunk() },
                    onSeekChunk = { chunkIndex ->
                        val currentArt = ttsPlaylist.getOrNull(currentPlaylistArticleIndex)
                        if (currentArt != null) {
                            viewModel.seekTtsToParagraph(currentArt, chunkIndex)
                        }
                    },
                    onCycleSpeed = { viewModel.cycleTtsSpeed() },
                    onRemoveItem = { hash -> viewModel.removeFromPlaylist(hash) },
                    onClearPlaylist = { viewModel.clearTtsPlaylist() },
                    onClose = { viewModel.showTtsPlaylistScreen.value = false },
                    onLoadWebDavArticles = { viewModel.loadOrgCastArticlesFromWebDav() },
                    redownloadingArticleHash = redownloadingArticleHash,
                    onRedownloadArticle = { viewModel.redownloadOrgArticle(it) }
                )
            }

            // SSH Terminal Bottom Bar
            SshTerminalBottomBar(
                isVisible = isTerminalVisible,
                isRunning = isSshRunning,
                isExpanded = isTerminalExpanded,
                logs = sshLogs,
                onClose = { viewModel.closeTerminal() },
                onClear = { viewModel.clearTerminalLogs() },
                onToggleExpand = { viewModel.toggleTerminalExpanded() },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    // Settings Dialog
    if (showSettingsDialog) {
        val app = (androidx.compose.ui.platform.LocalContext.current.applicationContext as WdApplication)
        SettingsDialog(
            prefs = app.preferencesManager,
            openAiService = app.openAiService,
            libreTranslateService = app.libreTranslateService,
            viewModel = viewModel,
            onDismiss = { viewModel.showSettingsDialog.value = false },
            onSaveAll = { url, user, pass, proxy, ttsStudioUrl, autoSync, notifs, gemini, tgToken, tgUsers, ntfyTopic, openAiUrl, openAiKey, openAiModel, prompts, activePromptIndex, ttsSpeed, sshHost, sshPort, sshUser, sshPass, sshSummaryCommand, sshShowTerminal, sshKeyPath, sshKeyUri, sshKeyContent, sshCommands, libreTranslateUrl, libreTranslateApiKey, libreTranslateSourceLang, libreTranslateTargetLang ->
                viewModel.saveAllSettings(
                    url, user, pass, proxy, ttsStudioUrl, autoSync, notifs,
                    gemini, tgToken, tgUsers, ntfyTopic,
                    openAiUrl, openAiKey, openAiModel, prompts, activePromptIndex, ttsSpeed,
                    sshHost, sshPort, sshUser, sshPass, sshSummaryCommand, sshShowTerminal, sshKeyPath, sshKeyUri, sshKeyContent, sshCommands,
                    libreTranslateUrl, libreTranslateApiKey, libreTranslateSourceLang, libreTranslateTargetLang
                )
            }
        )
    }

    // Feed Editor Dialog
    if (showFeedEditorDialog && currentGroup != null) {
        val group = currentGroup ?: "titulares"
        val initialFeeds = remember(group, showFeedEditorDialog) { viewModel.getGroupFeedsList(group) }
        val initialCsv = remember(group, showFeedEditorDialog) { viewModel.getGroupFeedsCsv(group) }
        FeedEditorDialog(
            groupName = group,
            initialFeeds = initialFeeds,
            initialCsvContent = initialCsv,
            onDismiss = { viewModel.showFeedEditorDialog.value = false },
            onSaveFeeds = { feeds ->
                val csv = feeds.joinToString("\n") { "${it.name}, ${it.url}" }
                viewModel.saveGroupFeeds(group, csv)
            },
            onSaveCsvContent = { rawCsv ->
                viewModel.saveGroupFeeds(group, rawCsv)
            }
        )
    }

    // Editar grupo: grupos visibles en la pantalla principal
    if (showManageGroupsDialog) {
        ManageGroupsDialog(
            entries = manageableGroups,
            isLoading = isLoadingManageableGroups,
            onDismiss = { viewModel.showManageGroupsDialog.value = false },
            onSave = { selected -> viewModel.saveManageGroups(selected) }
        )
    }

    // Batch Delete Dialog
    if (showBatchDeleteDialog) {
        BatchDeleteDialog(
            onDismiss = { viewModel.showBatchDeleteDialog.value = false },
            onDeleteOlderThan = { days ->
                viewModel.batchDeleteOldArticles(days)
            }
        )
    }

    // Titular Keywords Dialog
    if (showTitularKeywordsDialog) {
        TitularKeywordsDialog(
            initialKeywords = titularKeywords,
            onDismiss = { viewModel.showTitularKeywordsDialog.value = false },
            onSaveKeywords = { keywords ->
                viewModel.saveTitularKeywords(keywords)
            }
        )
    }

    // WdMsg Dialog
    if (showWdMsgDialog && wdMsgArticle != null) {
        com.example.ui.screens.WdMsgDialog(
            article = wdMsgArticle!!,
            onDismiss = { viewModel.closeWdMsgDialog() },
            onSend = { dest, text ->
                viewModel.sendToWdMsg(wdMsgArticle!!, dest, text)
            }
        )
    }

    // Status & Sync Info Dialog
    if (showStatusDialog) {
        StatusInfoDialog(
            statusInfo = statusInfo,
            isLoading = isLoadingStatus,
            onDismiss = { viewModel.closeStatusModal() }
        )
    }
}
