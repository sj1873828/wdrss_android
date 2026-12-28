package com.example.ui.viewmodel
import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import android.media.MediaPlayer
import androidx.core.content.FileProvider
import com.example.WdApplication
import com.example.data.local.ArticleEntity
import com.example.data.model.Article
import com.example.data.model.FeedGroup
import com.example.data.model.GroupStatusInfo
import com.example.data.model.GroupVisibility
import com.example.data.model.LocalFolder
import com.example.data.model.LocalMediaFilter
import com.example.data.model.LocalStorageSyncState
import com.example.data.model.LocalStorageTab
import com.example.data.model.LocalTrack
import com.example.data.model.NtfyProfile
import com.example.data.model.RssFeed
import com.example.data.model.SpritzConfig
import com.example.data.model.TelegramUser
import com.example.data.model.TtsEngineEntry
import com.example.data.model.ViewMode
import com.example.data.local.GroupEntity
import com.example.data.remote.LocalRssService
import com.example.data.remote.WebDavService
import com.example.util.DiagnosticLogger
import com.example.util.ReadabilityExtractor
import com.example.util.ScrollSeenRules
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.util.Locale
class MainViewModel(application: Application) : AndroidViewModel(application) {
private val app = application as WdApplication
private val db = app.database
private val prefs = app.preferencesManager
private val webDavService = app.webDavService
private val geminiService = app.geminiAiService
private val openAiService = app.openAiService
private val telegramService = app.telegramService
private val ntfyService = app.ntfyService
private val sshService = app.sshService
private val localRssService = app.localRssService
private val libreTranslateService = app.libreTranslateService
private val syncManager = app.syncManager
private val localStorageRepo = app.localStorageRepository
private var tts: TextToSpeech? = null
private var isTtsInitialized = false
// State flows - Default to "titulares" on startup as requested
private val _currentGroup = MutableStateFlow<String?>("titulares")
val currentGroup: StateFlow<String?> = _currentGroup.asStateFlow()
private val _isPrivateGroup = MutableStateFlow(false)
val isPrivateGroup: StateFlow<Boolean> = _isPrivateGroup.asStateFlow()
private val _currentFilterSource = MutableStateFlow<String?>(null)
val currentFilterSource: StateFlow<String?> = _currentFilterSource.asStateFlow()
private val _searchQuery = MutableStateFlow("")
val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()
private val _isSearchVisible = MutableStateFlow(false)
val isSearchVisible: StateFlow<Boolean> = _isSearchVisible.asStateFlow()
val showAllArticles = prefs.showAllArticles.stateIn(
viewModelScope, SharingStarted.Eagerly, false
)
val viewMode = prefs.viewMode.stateIn(
viewModelScope, SharingStarted.Eagerly, ViewMode.MATERIAL
)
val lastSyncTime = prefs.lastSyncTime.stateIn(
viewModelScope, SharingStarted.Eagerly, ""
)
private val _isSyncing = MutableStateFlow(false)
val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()
private val _isLocalRssSyncing = MutableStateFlow(false)
val isLocalRssSyncing: StateFlow<Boolean> = _isLocalRssSyncing.asStateFlow()
private val _statusMessage = MutableStateFlow<String?>(null)
val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()
private val _isSelectionMode = MutableStateFlow(false)
val isSelectionMode: StateFlow<Boolean> = _isSelectionMode.asStateFlow()
private val _selectedHashes = MutableStateFlow<Set<String>>(emptySet())
val selectedHashes: StateFlow<Set<String>> = _selectedHashes.asStateFlow()
private val _currentReaderArticle = MutableStateFlow<Article?>(null)
val currentReaderArticle: StateFlow<Article?> = _currentReaderArticle.asStateFlow()
private val _isFetchingFullContent = MutableStateFlow(false)
val isFetchingFullContent: StateFlow<Boolean> = _isFetchingFullContent.asStateFlow()
// LibreTranslate states
val libreTranslateUrl: StateFlow<String> = prefs.libreTranslateUrl.stateIn(
viewModelScope, SharingStarted.Eagerly, com.example.data.local.PreferencesManager.DEFAULT_LIBRETRANSLATE_URL
)
val libreTranslateApiKey: StateFlow<String> = prefs.libreTranslateApiKey.stateIn(
viewModelScope, SharingStarted.Eagerly, ""
)
val libreTranslateSourceLang: StateFlow<String> = prefs.libreTranslateSourceLang.stateIn(
viewModelScope, SharingStarted.Eagerly, com.example.data.local.PreferencesManager.DEFAULT_LIBRETRANSLATE_SOURCE_LANG
)
val libreTranslateTargetLang: StateFlow<String> = prefs.libreTranslateTargetLang.stateIn(
viewModelScope, SharingStarted.Eagerly, com.example.data.local.PreferencesManager.DEFAULT_LIBRETRANSLATE_TARGET_LANG
)
private val _isGroupTranslated = MutableStateFlow(false)
val isGroupTranslated: StateFlow<Boolean> = _isGroupTranslated.asStateFlow()
private val _isTranslatingGroup = MutableStateFlow(false)
val isTranslatingGroup: StateFlow<Boolean> = _isTranslatingGroup.asStateFlow()
private val _isReaderTranslated = MutableStateFlow(false)
val isReaderTranslated: StateFlow<Boolean> = _isReaderTranslated.asStateFlow()
private val _isTranslatingArticle = MutableStateFlow(false)
val isTranslatingArticle: StateFlow<Boolean> = _isTranslatingArticle.asStateFlow()
private var groupTranslationJob: kotlinx.coroutines.Job? = null
private var readerFetchJob: kotlinx.coroutines.Job? = null
private var readerTranslationJob: kotlinx.coroutines.Job? = null
private val _groups = MutableStateFlow<List<FeedGroup>>(emptyList())
val groups: StateFlow<List<FeedGroup>> = _groups.asStateFlow()
val activeGroupSourceLang: StateFlow<String?> = combine(_currentGroup, _groups) { group, groupsList ->
if (group.isNullOrBlank() || group in listOf("favoritos", "guardar", "relevantes", "resumenes", "resumen", "tts", "local_storage")) {
null
} else {
val matched = groupsList.firstOrNull { it.id.equals(group, ignoreCase = true) }
matched?.sourceLang
?: WebDavService.extractGroupLanguage(matched?.syncFileName ?: "", group)
}
}.stateIn(viewModelScope, SharingStarted.Eagerly, null)
val isActiveGroupForeignLanguage: StateFlow<Boolean> = combine(
activeGroupSourceLang,
libreTranslateTargetLang
) { srcLang, targetLang ->
srcLang != null && !srcLang.equals(targetLang, ignoreCase = true)
}.stateIn(viewModelScope, SharingStarted.Eagerly, false)
val spritzConfig = MutableStateFlow(SpritzConfig())
// Dialog flags
val showSettingsDialog = MutableStateFlow(false)
val showFeedEditorDialog = MutableStateFlow(false)
val showManageGroupsDialog = MutableStateFlow(false)
private val _manageableGroups = MutableStateFlow<List<GroupVisibility>>(emptyList())
val manageableGroups: StateFlow<List<GroupVisibility>> = _manageableGroups.asStateFlow()
private val _isLoadingManageableGroups = MutableStateFlow(false)
val isLoadingManageableGroups: StateFlow<Boolean> = _isLoadingManageableGroups.asStateFlow()
val showCheckFeedsDialog = MutableStateFlow(false)
val showBatchDeleteDialog = MutableStateFlow(false)
val showTagGeneratorDialog = MutableStateFlow(false)
val showTelegramShareDialog = MutableStateFlow(false)
val showNtfyDialog = MutableStateFlow(false)
val showTitularKeywordsDialog = MutableStateFlow(false)
val showWdMsgDialog = MutableStateFlow(false)
val wdMsgArticle = MutableStateFlow<Article?>(null)
val showStatusDialog = MutableStateFlow(false)
// Lazy historical archive & date filter & status states
private val _archiveLoadedGroups = MutableStateFlow<Set<String>>(emptySet())
private val archiveInFlightGroups = mutableSetOf<String>()
private val _isLoadingArchive = MutableStateFlow(false)
val isLoadingArchive: StateFlow<Boolean> = _isLoadingArchive.asStateFlow()
private val _dateFilterHours = MutableStateFlow(0)
val dateFilterHours: StateFlow<Int> = _dateFilterHours.asStateFlow()
private val _statusInfo = MutableStateFlow<GroupStatusInfo?>(null)
val statusInfo: StateFlow<GroupStatusInfo?> = _statusInfo.asStateFlow()
private val _isLoadingStatus = MutableStateFlow(false)
val isLoadingStatus: StateFlow<Boolean> = _isLoadingStatus.asStateFlow()
// Titular filter keywords
private val _titularKeywords = MutableStateFlow<List<String>>(emptyList())
val titularKeywords: StateFlow<List<String>> = _titularKeywords.asStateFlow()
// TTS state
private val _isSpeaking = MutableStateFlow(false)
val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()
private val _ttsCurrentArticleHash = MutableStateFlow<String?>(null)
val ttsCurrentArticleHash: StateFlow<String?> = _ttsCurrentArticleHash.asStateFlow()
private val _ttsCurrentParagraphIndex = MutableStateFlow<Int>(-1)
val ttsCurrentParagraphIndex: StateFlow<Int> = _ttsCurrentParagraphIndex.asStateFlow()
private var activeTtsChunks: List<String> = emptyList()
// Playlist TTS State
private val _ttsPlaylist = MutableStateFlow<List<Article>>(emptyList())
val ttsPlaylist: StateFlow<List<Article>> = _ttsPlaylist.asStateFlow()
var isPlaylistPlaying = false
var currentPlaylistArticleIndex = 0
val currentPlaylistArticleIndexState = MutableStateFlow(0)
val showTtsPlaylistScreen = MutableStateFlow(false)
val isAiSummariesPlaylistMode = MutableStateFlow(false)
private val _activeTtsChunks = MutableStateFlow<List<String>>(emptyList())
val activeTtsChunksFlow: StateFlow<List<String>> = _activeTtsChunks.asStateFlow()
private var wakeLock: android.os.PowerManager.WakeLock? = null
private fun acquireWakeLock() {
try {
if (wakeLock == null) {
val pm = app.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
wakeLock = pm.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "wdrss:tts_wake_lock")
wakeLock?.setReferenceCounted(false)
}
if (wakeLock?.isHeld != true) {
wakeLock?.acquire(2 * 60 * 60 * 1000L) // 2 hours max
}
} catch (e: Exception) {
Log.w("MainViewModel", "WakeLock acquire error: ${e.message}")
}
}
private fun releaseWakeLock() {
try {
if (wakeLock?.isHeld == true) {
wakeLock?.release()
}
} catch (e: Exception) {
Log.w("MainViewModel", "WakeLock release error: ${e.message}")
}
}
// Article font size persistent flow
val articleFontSize: StateFlow<Int> = prefs.articleFontSize
.stateIn(viewModelScope, SharingStarted.Lazily, com.example.data.local.PreferencesManager.DEFAULT_ARTICLE_FONT_SIZE)
val ttsSpeed: StateFlow<Float> = prefs.ttsSpeed
.stateIn(viewModelScope, SharingStarted.Lazily, com.example.data.local.PreferencesManager.DEFAULT_TTS_SPEED)
val ttsPitch: StateFlow<Float> = prefs.ttsPitch
.stateIn(viewModelScope, SharingStarted.Lazily, com.example.data.local.PreferencesManager.DEFAULT_TTS_PITCH)
val activeTtsEngineId: StateFlow<String> = prefs.activeTtsEngineId
.stateIn(viewModelScope, SharingStarted.Lazily, "default_system")
val ttsLanguage: StateFlow<String> = prefs.ttsLanguage
.stateIn(viewModelScope, SharingStarted.Lazily, com.example.data.local.PreferencesManager.DEFAULT_TTS_LANGUAGE)
val ttsVoice: StateFlow<String> = prefs.ttsVoice
.stateIn(viewModelScope, SharingStarted.Lazily, "")
val ttsEngines: StateFlow<List<TtsEngineEntry>> = prefs.ttsEngines
.stateIn(viewModelScope, SharingStarted.Lazily, com.example.data.local.PreferencesManager.DEFAULT_TTS_ENGINES)
val ttsExcludedPatterns: StateFlow<List<String>> = prefs.ttsExcludedPatterns
.stateIn(viewModelScope, SharingStarted.Lazily, com.example.data.local.PreferencesManager.DEFAULT_EXCLUDED_PATTERNS)
val ttsBlockSize: StateFlow<String> = prefs.ttsBlockSize
.stateIn(viewModelScope, SharingStarted.Lazily, com.example.data.local.PreferencesManager.DEFAULT_TTS_BLOCK_SIZE)
private val _redownloadingArticleHash = MutableStateFlow<String?>(null)
val redownloadingArticleHash: StateFlow<String?> = _redownloadingArticleHash.asStateFlow()
val diagnosticLogsEnabled: StateFlow<Boolean> = prefs.diagnosticLogsEnabled
.stateIn(viewModelScope, SharingStarted.Lazily, false)
private val _availableSystemEngines = MutableStateFlow<List<Pair<String, String>>>(emptyList())
val availableSystemEngines: StateFlow<List<Pair<String, String>>> = _availableSystemEngines.asStateFlow()
private val _availableVoices = MutableStateFlow<List<String>>(emptyList())
val availableVoices: StateFlow<List<String>> = _availableVoices.asStateFlow()
// AI Queue & Timer State
private val aiSummaryQueue = mutableListOf<Pair<Article, Boolean>>()
private val _aiQueueCount = MutableStateFlow(0)
val aiQueueCount: StateFlow<Int> = _aiQueueCount.asStateFlow()
private val _aiTimerSeconds = MutableStateFlow(0)
val aiTimerSeconds: StateFlow<Int> = _aiTimerSeconds.asStateFlow()
private var aiQueueJob: kotlinx.coroutines.Job? = null
// SSH Sync & Terminal State
private val _isSshRunning = MutableStateFlow(false)
val isSshRunning: StateFlow<Boolean> = _isSshRunning.asStateFlow()
private val _sshLogs = MutableStateFlow<List<String>>(emptyList())
val sshLogs: StateFlow<List<String>> = _sshLogs.asStateFlow()
private val _isTerminalVisible = MutableStateFlow(false)
val isTerminalVisible: StateFlow<Boolean> = _isTerminalVisible.asStateFlow()
private val _isTerminalExpanded = MutableStateFlow(false)
val isTerminalExpanded: StateFlow<Boolean> = _isTerminalExpanded.asStateFlow()
fun increaseArticleFontSize() {
viewModelScope.launch {
val cur = articleFontSize.value
if (cur < 32) {
prefs.saveArticleFontSize(cur + 2)
}
}
}
fun decreaseArticleFontSize() {
viewModelScope.launch {
val cur = articleFontSize.value
if (cur > 12) {
prefs.saveArticleFontSize(cur - 2)
}
}
}
private val _sessionViewedHashes = MutableStateFlow<Set<String>>(emptySet())
private val pendingScrollReadHashes = mutableSetOf<String>()
private var scrollReadFlushJob: kotlinx.coroutines.Job? = null
private val pendingWebDavReadUploads = mutableSetOf<String>()
private var webDavReadUploadJob: kotlinx.coroutines.Job? = null
private data class ArticlesFilterState(
val group: String?,
val query: String,
val showAll: Boolean,
val sessionViewed: Set<String>
)
// Scoped reactive Room Flow: observes ONLY the active group/collection instead of the entire DB table
private val rawArticles = combine(_currentGroup, _searchQuery, showAllArticles, _sessionViewedHashes) { group, query, showAll, sessionViewed ->
ArticlesFilterState(group, query, showAll, sessionViewed)
}
private val translationDisplayState = combine(_isGroupTranslated, libreTranslateTargetLang) { translated, targetLang ->
Pair(translated, targetLang)
}
@OptIn(ExperimentalCoroutinesApi::class)
private val scopedDbArticles = combine(_currentGroup, _archiveLoadedGroups) { group, loadedArchive ->
group to loadedArchive
}.flatMapLatest { (group, loadedArchive) ->
when (group) {
null, "", "local_storage" -> flowOf(emptyList())
"favoritos" -> db.articleDao().getFavoriteArticles()
"guardar" -> db.articleDao().getSavedArticles()
"resumenes", "resumen" -> db.articleDao().getSummaryArticles()
"relevantes" -> db.articleDao().getRelevantArticles()
else -> {
val norm = WebDavService.normalizeGroupId(group)
val includeArchived = norm in loadedArchive
db.articleDao().getArticlesByGroupScoped(norm, includeArchived)
}
}
}.conflate()
val articles: StateFlow<List<Article>> = combine(
rawArticles,
_currentFilterSource,
_dateFilterHours,
translationDisplayState,
scopedDbArticles
) { filterState, filterSource, dateHours, (groupTranslated, targetLang), dbArticles ->
val (group, query, showAll, sessionViewed) = filterState
val isSpecialGroup = group in listOf("favoritos", "guardar", "resumenes", "resumen", "relevantes")
val cutoffMs = if (dateHours > 0) System.currentTimeMillis() - dateHours * 3_600_000L else 0L
dbArticles.filter { entity ->
val matchesQuery = if (query.isBlank()) true else {
entity.title.contains(query, ignoreCase = true) ||
entity.description.contains(query, ignoreCase = true) ||
(entity.translatedTitle?.contains(query, ignoreCase = true) == true) ||
(entity.translatedDescription?.contains(query, ignoreCase = true) == true)
}
val matchesSource = if (filterSource == null) true else {
entity.sourceTitle.equals(filterSource, ignoreCase = true)
}
val matchesDate = if (cutoffMs <= 0L) true else {
entity.timestamp >= cutoffMs
}
val matchesRead = isSpecialGroup || showAll || !entity.isRead || sessionViewed.contains(entity.hash)
matchesQuery && matchesSource && matchesDate && matchesRead
}.map { entity ->
val showTrans = groupTranslated && entity.translatedLang.equals(targetLang, ignoreCase = true)
entity.toDomain(showTranslated = showTrans)
}
.distinctBy { article ->
if (article.link.isNotBlank()) article.link.trim().lowercase()
else if (article.hash.isNotBlank()) article.hash
else article.title.trim().lowercase()
}
}
.conflate()
.distinctUntilChanged()
.flowOn(Dispatchers.Default)
.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
// -------------------------------------------------------------------------
// Persistent Internal Storage SQLite Index, Incremental Sync & Audio Player
// -------------------------------------------------------------------------
// Declared above init so syncLocalStorageIfPermitted() never accesses uninitialized fields.
val localStorageSyncState: StateFlow<LocalStorageSyncState> = localStorageRepo.syncState
private val _localSearchQuery = MutableStateFlow("")
val localSearchQuery: StateFlow<String> = _localSearchQuery.asStateFlow()
private val _selectedLocalFolderPath = MutableStateFlow<String?>(null)
val selectedLocalFolderPath: StateFlow<String?> = _selectedLocalFolderPath.asStateFlow()
private val _localStorageTab = MutableStateFlow(LocalStorageTab.TRACKS)
val localStorageTab: StateFlow<LocalStorageTab> = _localStorageTab.asStateFlow()
private val _localMediaFilter = MutableStateFlow(LocalMediaFilter.ALL)
val localMediaFilter: StateFlow<LocalMediaFilter> = _localMediaFilter.asStateFlow()
private val _hasLocalStoragePermission = MutableStateFlow(localStorageRepo.hasStorageReadPermission())
val hasLocalStoragePermission: StateFlow<Boolean> = _hasLocalStoragePermission.asStateFlow()
val localTrackCount: StateFlow<Int> = localStorageRepo.observeTrackCount()
.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
val localAudioCount: StateFlow<Int> = localStorageRepo.observeAudioCount()
.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
val localFolderCount: StateFlow<Int> = localStorageRepo.observeFolderCount()
.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
private val effectiveLocalQuery = combine(_localSearchQuery, _searchQuery, _currentGroup) { localQ, globalQ, group ->
when {
localQ.isNotBlank() -> localQ
group == "local_storage" -> globalQ
else -> ""
}
}
@OptIn(ExperimentalCoroutinesApi::class)
val localTracks: StateFlow<List<LocalTrack>> = combine(
effectiveLocalQuery,
_selectedLocalFolderPath,
_localMediaFilter
) { q, folder, filter ->
Triple(q, folder, filter)
}.flatMapLatest { (q, folder, filter) ->
localStorageRepo.observeTracks(q, folder, filter)
}.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
@OptIn(ExperimentalCoroutinesApi::class)
val localFolders: StateFlow<List<LocalFolder>> = effectiveLocalQuery
.flatMapLatest { q -> localStorageRepo.observeFolders(q) }
.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
@OptIn(ExperimentalCoroutinesApi::class)
val globalSearchLocalMatches: StateFlow<List<LocalTrack>> = _searchQuery
.flatMapLatest { q ->
if (q.isBlank()) flowOf(emptyList())
else localStorageRepo.observeTracks(q, null, LocalMediaFilter.ALL)
}
.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
private var localStorageSyncJob: kotlinx.coroutines.Job? = null
private var localMediaPlayer: MediaPlayer? = null
private var localPlaybackTickerJob: kotlinx.coroutines.Job? = null
private val _currentPlayingLocalTrack = MutableStateFlow<LocalTrack?>(null)
val currentPlayingLocalTrack: StateFlow<LocalTrack?> = _currentPlayingLocalTrack.asStateFlow()
private val _isLocalAudioPlaying = MutableStateFlow(false)
val isLocalAudioPlaying: StateFlow<Boolean> = _isLocalAudioPlaying.asStateFlow()
private val _localAudioPositionMs = MutableStateFlow(0L)
val localAudioPositionMs: StateFlow<Long> = _localAudioPositionMs.asStateFlow()
private val _localAudioDurationMs = MutableStateFlow(0L)
val localAudioDurationMs: StateFlow<Long> = _localAudioDurationMs.asStateFlow()
init {
initTts()
loadGroups()
loadTitularKeywords()
// Ensure "titulares" is downloaded on app start
syncTitularesOnStart()
// Trigger non-blocking incremental SQLite sync of internal storage if permitted
syncLocalStorageIfPermitted()
}
private var isSpeechPausedByUser = false
fun initTts(targetPackage: String? = null, onReady: (() -> Unit)? = null) {
try {
tts?.stop()
tts?.shutdown()
} catch (_: Exception) {}
val activeId = activeTtsEngineId.value
val pkg = targetPackage ?: when (activeId) {
"default_system", "" -> null
"google_tts", "com.google.android.tts" -> "com.google.android.tts"
else -> {
val found = ttsEngines.value.firstOrNull { it.id == activeId }
found?.packageName ?: activeId
}
}
val listener = TextToSpeech.OnInitListener { status ->
if (status == TextToSpeech.SUCCESS) {
tts?.setSpeechRate(ttsSpeed.value)
tts?.setPitch(ttsPitch.value)
val langCode = ttsLanguage.value
try {
val loc = Locale.forLanguageTag(langCode)
val res = tts?.setLanguage(loc)
if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
tts?.setLanguage(Locale("es", "ES"))
}
} catch (_: Exception) {
tts?.setLanguage(Locale("es", "ES"))
}
// Detect installed engines
try {
val sysEngines = tts?.engines?.map { it.name to it.label } ?: emptyList()
_availableSystemEngines.value = sysEngines
} catch (_: Exception) {}
// Detect available voices for this engine
try {
val rawVoices = tts?.voices?.map { it.name }?.sorted() ?: emptyList()
val activeId = activeTtsEngineId.value
val isEleven = activeId.contains("elevenlabs", ignoreCase = true) || (pkg ?: "").contains("elevenlabs", ignoreCase = true)
val isVenice = activeId.contains("venice", ignoreCase = true) || (pkg ?: "").contains("venice", ignoreCase = true)
val filteredVoices = rawVoices.filter { v ->
val lower = v.lowercase()
val isVoiceEleven = lower.contains("elevenlabs") || lower.contains("eleven_labs") || lower.contains("11labs")
val isVoiceVenice = lower.contains("venice")
if (isVoiceEleven && !isEleven) false
else if (isVoiceVenice && !isVenice) false
else true
}
_availableVoices.value = filteredVoices
} catch (_: Exception) {}
// Apply selected voice if set
val chosenVoice = ttsVoice.value
if (chosenVoice.isNotBlank()) {
try {
val voiceObj = tts?.voices?.firstOrNull { it.name == chosenVoice }
if (voiceObj != null) {
tts?.voice = voiceObj
}
} catch (_: Exception) {}
}
setupTtsUtteranceProgressListener()
isTtsInitialized = true
onReady?.invoke()
} else {
Log.e("MainViewModel", "TextToSpeech init failed for pkg '$pkg' with status: $status")
if (!pkg.isNullOrBlank()) {
_statusMessage.value = "Motor '$pkg' seleccionado (inicialización pendiente)."
} else {
_statusMessage.value = "Error al iniciar motor de voz TTS"
}
}
}
tts = if (!pkg.isNullOrBlank()) {
TextToSpeech(app, listener, pkg)
} else {
TextToSpeech(app, listener)
}
}
private fun setupTtsUtteranceProgressListener() {
tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
override fun onStart(utteranceId: String?) {
_isSpeaking.value = true
}
override fun onDone(utteranceId: String?) {
viewModelScope.launch {
if (!isSpeechPausedByUser && utteranceId?.startsWith("wdrss_p_") == true) {
val currentIdx = _ttsCurrentParagraphIndex.value
val nextIdx = currentIdx + 1
if (nextIdx < activeTtsChunks.size) {
_ttsCurrentParagraphIndex.value = nextIdx
speakCurrentChunk()
} else if (isPlaylistPlaying) {
val nextArtIdx = currentPlaylistArticleIndex + 1
if (nextArtIdx < _ttsPlaylist.value.size) {
currentPlaylistArticleIndex = nextArtIdx
startPlaylistArticle(nextArtIdx)
} else {
isPlaylistPlaying = false
_isSpeaking.value = false
_ttsCurrentParagraphIndex.value = -1
releaseWakeLock()
_statusMessage.value = "Lectura de lista TTS completada"
}
} else {
_isSpeaking.value = false
_ttsCurrentParagraphIndex.value = -1
releaseWakeLock()
_statusMessage.value = "Lectura completada"
}
} else if (utteranceId == "wdrss_last_utterance" || utteranceId == "wdrss_utterance" || utteranceId == "test_voice") {
_isSpeaking.value = false
releaseWakeLock()
}
}
}
override fun onError(utteranceId: String?) {
viewModelScope.launch {
if (!isSpeechPausedByUser && utteranceId?.startsWith("wdrss_p_") == true) {
val currentIdx = _ttsCurrentParagraphIndex.value
val nextIdx = currentIdx + 1
if (nextIdx < activeTtsChunks.size) {
_ttsCurrentParagraphIndex.value = nextIdx
speakCurrentChunk()
} else if (isPlaylistPlaying) {
val nextArtIdx = currentPlaylistArticleIndex + 1
if (nextArtIdx < _ttsPlaylist.value.size) {
currentPlaylistArticleIndex = nextArtIdx
startPlaylistArticle(nextArtIdx)
} else {
isPlaylistPlaying = false
_isSpeaking.value = false
_ttsCurrentParagraphIndex.value = -1
releaseWakeLock()
}
} else {
_isSpeaking.value = false
_ttsCurrentParagraphIndex.value = -1
releaseWakeLock()
}
} else {
_isSpeaking.value = false
releaseWakeLock()
}
}
}
})
}
fun saveTtsPitch(pitch: Float) {
viewModelScope.launch {
prefs.saveTtsPitch(pitch)
tts?.setPitch(pitch)
}
}
fun saveTtsSpeed(speed: Float) {
viewModelScope.launch {
prefs.saveTtsSpeed(speed)
tts?.setSpeechRate(speed)
}
}
fun saveTtsLanguage(language: String) {
viewModelScope.launch {
prefs.saveTtsLanguage(language)
try {
val loc = Locale.forLanguageTag(language)
tts?.setLanguage(loc)
} catch (_: Exception) {}
}
}
fun saveTtsVoice(voice: String) {
viewModelScope.launch {
prefs.saveTtsVoice(voice)
try {
val voiceObj = tts?.voices?.firstOrNull { it.name == voice }
if (voiceObj != null) {
tts?.voice = voiceObj
}
} catch (_: Exception) {}
}
}
fun setActiveTtsEngine(id: String) {
viewModelScope.launch {
val normalizedId = if (id == "google_tts") "com.google.android.tts" else id
prefs.saveActiveTtsEngineId(normalizedId)
val pkg = when (normalizedId) {
"default_system", "" -> null
else -> normalizedId
}
// Sync with ttsEngines list so it marks the selected engine active
val currentEngines = ttsEngines.value.toMutableList()
val existing = currentEngines.firstOrNull { it.id == normalizedId || (pkg != null && it.packageName == pkg) }
val updated = if (existing != null) {
currentEngines.map {
it.copy(isActive = (it.id == normalizedId || (pkg != null && it.packageName == pkg)))
}
} else {
currentEngines.map { it.copy(isActive = false) } + com.example.data.model.TtsEngineEntry(
id = normalizedId,
name = availableSystemEngines.value.firstOrNull { it.first == normalizedId }?.second ?: normalizedId,
provider = if (pkg != null) "system_engine" else "system",
packageName = pkg ?: "",
isActive = true
)
}
prefs.saveTtsEngines(updated)
// Re-initialize TTS with the selected engine package
initTts(pkg) {
val label = availableSystemEngines.value.firstOrNull { it.first == normalizedId }?.second
?: if (pkg == null) "Motor de Voz del Sistema" else normalizedId
_statusMessage.value = "Motor TTS activo: $label"
}
}
}
fun addTtsEngine(entry: TtsEngineEntry) {
viewModelScope.launch {
val list = ttsEngines.value.toMutableList()
list.add(entry)
prefs.saveTtsEngines(list)
}
}
fun updateTtsEngine(entry: TtsEngineEntry) {
viewModelScope.launch {
val list = ttsEngines.value.map { if (it.id == entry.id) entry else it }
prefs.saveTtsEngines(list)
}
}
fun deleteTtsEngine(id: String) {
viewModelScope.launch {
val list = ttsEngines.value.filter { it.id != id }
prefs.saveTtsEngines(list)
if (activeTtsEngineId.value == id) {
val fallbackId = list.firstOrNull()?.id ?: "default_system"
prefs.saveActiveTtsEngineId(fallbackId)
initTts()
}
}
}
fun reorderTtsEngines(fromIndex: Int, toIndex: Int) {
viewModelScope.launch {
val list = ttsEngines.value.toMutableList()
if (fromIndex in list.indices && toIndex in list.indices) {
val item = list.removeAt(fromIndex)
list.add(toIndex, item)
prefs.saveTtsEngines(list)
}
}
}
fun addExcludedPattern(pattern: String) {
viewModelScope.launch {
val trimmed = pattern.trim()
if (trimmed.isNotBlank() && !ttsExcludedPatterns.value.contains(trimmed)) {
val list = ttsExcludedPatterns.value + trimmed
prefs.saveTtsExcludedPatterns(list)
}
}
}
fun removeExcludedPattern(pattern: String) {
viewModelScope.launch {
val list = ttsExcludedPatterns.value.filter { it != pattern }
prefs.saveTtsExcludedPatterns(list)
}
}
fun resetExcludedPatterns() {
viewModelScope.launch {
prefs.saveTtsExcludedPatterns(com.example.data.local.PreferencesManager.DEFAULT_EXCLUDED_PATTERNS)
}
}
fun testTtsVoice(sampleText: String? = null) {
viewModelScope.launch {
val text = sampleText?.ifBlank { null } ?: "Esta es una prueba de voz con el motor y tono seleccionados."
if (tts == null || !isTtsInitialized) {
initTts {
tts?.setPitch(ttsPitch.value)
tts?.setSpeechRate(ttsSpeed.value)
tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "test_voice")
}
} else {
tts?.setPitch(ttsPitch.value)
tts?.setSpeechRate(ttsSpeed.value)
tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "test_voice")
}
}
}
fun saveTtsBlockSize(size: String) {
viewModelScope.launch {
prefs.saveTtsBlockSize(size)
}
}
fun exportTtsSettingsJson(): String {
val root = org.json.JSONObject()
root.put("pitch", ttsPitch.value.toDouble())
root.put("speed", ttsSpeed.value.toDouble())
root.put("language", ttsLanguage.value)
root.put("voice", ttsVoice.value)
root.put("blockSize", ttsBlockSize.value)
root.put("activeEngineId", activeTtsEngineId.value)
val exArray = org.json.JSONArray()
ttsExcludedPatterns.value.forEach { exArray.put(it) }
root.put("excludedPatterns", exArray)
return root.toString(2)
}
fun importTtsSettingsJson(jsonStr: String): Boolean {
return try {
val root = org.json.JSONObject(jsonStr)
viewModelScope.launch {
if (root.has("pitch")) prefs.saveTtsPitch(root.optDouble("pitch", 1.0).toFloat())
if (root.has("speed")) prefs.saveTtsSpeed(root.optDouble("speed", 1.0).toFloat())
if (root.has("language")) prefs.saveTtsLanguage(root.optString("language", "es-ES"))
if (root.has("voice")) prefs.saveTtsVoice(root.optString("voice", ""))
if (root.has("blockSize")) prefs.saveTtsBlockSize(root.optString("blockSize", "RECOMMENDED"))
if (root.has("activeEngineId")) prefs.saveActiveTtsEngineId(root.optString("activeEngineId", "default_system"))
if (root.has("excludedPatterns")) {
val arr = root.optJSONArray("excludedPatterns")
if (arr != null) {
val list = mutableListOf<String>()
for (i in 0 until arr.length()) list.add(arr.getString(i))
prefs.saveTtsExcludedPatterns(list)
}
}
initTts()
}
true
} catch (e: Exception) {
Log.e("MainViewModel", "Error importing TTS config: ${e.message}", e)
false
}
}
fun getGroupFeedsCsv(groupName: String): String {
val normGroup = WebDavService.normalizeGroupId(groupName)
try {
val cacheDir = File(app.filesDir, "wdrss_cache")
val localFile = File(cacheDir, "${normGroup}.txt")
if (localFile.exists()) {
val text = localFile.readText(Charsets.UTF_8).trim()
if (text.isNotBlank()) return text
}
} catch (e: Exception) {
Log.w("MainViewModel", "Error reading local feeds csv: ${e.message}")
}
val defaultList = LocalRssService.DEFAULT_GROUP_FEEDS[normGroup]
?: LocalRssService.DEFAULT_GROUP_FEEDS["titulares"]
?: emptyList()
return defaultList.joinToString("\n") { "${it.name}, ${it.url}" }
}
fun getGroupFeedsList(groupName: String): List<RssFeed> {
val csv = getGroupFeedsCsv(groupName)
val feeds = mutableListOf<RssFeed>()
csv.lines().forEach { line ->
val parts = line.split(",")
if (parts.size >= 2) {
val name = parts[0].trim()
val url = parts.drop(1).joinToString(",").trim()
if (url.startsWith("http://") || url.startsWith("https://")) {
feeds.add(RssFeed(name, url))
}
}
}
return feeds
}
fun saveGroupFeeds(groupName: String, csvContent: String) {
viewModelScope.launch(Dispatchers.IO) {
val normGroup = WebDavService.normalizeGroupId(groupName)
try {
val cacheDir = File(app.filesDir, "wdrss_cache")
if (!cacheDir.exists()) cacheDir.mkdirs()
val localFile = File(cacheDir, "${normGroup}.txt")
localFile.writeText(csvContent.trim(), Charsets.UTF_8)
val url = prefs.webdavUrl.first()
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
if (url.isNotBlank()) {
val fileUrl = webDavService.buildSafeUrl(url, "${normGroup}.txt")
webDavService.putFileContent(fileUrl, user, pass, csvContent.trim(), "text/plain; charset=utf-8")
}
_statusMessage.value = "Feeds de '$normGroup' guardados y actualizados"
com.example.util.DiagnosticLogger.logInfo("MainViewModel", "Feeds guardados para grupo $normGroup")
} catch (e: Exception) {
Log.e("MainViewModel", "Error saving feeds: ${e.message}", e)
_statusMessage.value = "Error al guardar feeds: ${e.message}"
}
}
}
fun redownloadOrgArticle(article: Article) {
if (_redownloadingArticleHash.value != null) return
viewModelScope.launch(Dispatchers.IO) {
_redownloadingArticleHash.value = article.hash
_statusMessage.value = "Descargando artículo con Readability..."
try {
val proxy = prefs.proxyUrl.first()
val html = webDavService.fetchArticleHtmlThroughProxy(proxy, article.link)
if (html.isNotBlank()) {
val extracted = ReadabilityExtractor.extract(html, article.link)
val fullText = extracted.text.ifBlank { article.description }
if (fullText.isNotBlank()) {
// 1. Update Room database
db.articleDao().updateOfflineContent(article.hash, fullText)
val updatedArt = article.copy(offlineContent = fullText)
// 2. Replace entry in articulos.org on WebDAV server
val url = prefs.webdavUrl.first().ifBlank { "http://192.168.1.116/dav/apps/wdrss/" }
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
webDavService.saveFullArticleToOrg(url, user, pass, updatedArt, "articulos.org")
// 3. Update in-memory ttsPlaylist
_ttsPlaylist.value = _ttsPlaylist.value.map {
if (it.hash == article.hash) updatedArt else it
}
// 4. If this article is currently active in TTS, update chunks
if (_ttsCurrentArticleHash.value == article.hash) {
val newChunks = prepareArticleChunks(
updatedArt.title,
fullText,
updatedArt.aiSummary,
ttsExcludedPatterns.value,
ttsBlockSize.value
)
activeTtsChunks = newChunks
_activeTtsChunks.value = newChunks
}
_statusMessage.value = "Artículo descargado y actualizado en articulos.org"
com.example.util.DiagnosticLogger.logInfo("MainViewModel", "Artículo '${article.title}' descargado con Readability y guardado en articulos.org")
} else {
_statusMessage.value = "No se pudo extraer texto legible con Readability"
}
} else {
_statusMessage.value = "No se pudo descargar el artículo (sin conexión)"
}
} catch (e: Exception) {
Log.e("MainViewModel", "Error re-downloading article: ${e.message}", e)
_statusMessage.value = "Error al descargar artículo: ${e.message}"
} finally {
_redownloadingArticleHash.value = null
}
}
}
private fun syncTitularesOnStart() {
viewModelScope.launch(Dispatchers.IO) {
// Delay background sync so the app startup and first frame render are 100% instant and lag-free
delay(1800L)
try {
val singleRes = syncManager.syncSingleGroup("titulares", isPrivate = false)
singleRes.onSuccess {
Log.d("MainViewModel", "Titulares synced in background on launch: $it new articles")
}
} catch (e: Exception) {
Log.w("MainViewModel", "Initial background sync: ${e.message}")
}
}
}
fun setDiagnosticLogsEnabled(enabled: Boolean) {
viewModelScope.launch {
prefs.saveDiagnosticLogsEnabled(enabled)
com.example.util.DiagnosticLogger.setLoggingEnabled(enabled)
if (enabled) {
com.example.util.DiagnosticLogger.logInfo("MainViewModel", "Registros de diagnóstico activados por el usuario.")
}
}
}
fun getDiagnosticLogsText(): String {
return com.example.util.DiagnosticLogger.getLogsText(app)
}
fun getDiagnosticLogsFileSize(): String {
return com.example.util.DiagnosticLogger.getLogFileSizeFormatted(app)
}
fun clearDiagnosticLogs(): Boolean {
val result = com.example.util.DiagnosticLogger.clearLogs(app)
if (result && diagnosticLogsEnabled.value) {
com.example.util.DiagnosticLogger.logInfo("MainViewModel", "Registros de diagnóstico borrados por el usuario.")
}
return result
}
fun loadGroups() {
viewModelScope.launch {
// 1. Immediately populate from local Room database cache
try {
val cached = db.articleDao().getAllGroups().first()
if (cached.isNotEmpty()) {
_groups.value = cached.map {
val syncFile = it.syncFileName.ifBlank { "${it.id}.json" }
val remoteBase = it.remoteBaseName.ifBlank {
WebDavService.extractRemoteBaseName(syncFile).ifBlank { it.id }
}
FeedGroup(
id = it.id,
name = it.name,
isPrivate = it.isPrivate,
syncFileName = syncFile,
sourceLang = WebDavService.extractGroupLanguage(syncFile, it.id),
remoteBaseName = remoteBase
)
}
}
} catch (e: Exception) {
Log.w("MainViewModel", "Could not load cached groups: ${e.message}")
}
// 2. Refresh from server in background
launch(Dispatchers.IO) {
try {
val url = prefs.webdavUrl.first()
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
val loaded = webDavService.getGroupList(url, user, pass)
if (loaded.isNotEmpty()) {
_groups.value = loaded
val entities = loaded.map {
GroupEntity(
id = it.id,
name = it.name,
isPrivate = it.isPrivate,
lastSync = System.currentTimeMillis(),
syncFileName = it.syncFileName,
remoteBaseName = it.remoteBaseName
)
}
db.articleDao().insertGroups(entities)
}
} catch (e: Exception) {
Log.w("MainViewModel", "Group refresh failed: ${e.message}")
}
}
}
}
fun openManageGroups() {
showManageGroupsDialog.value = true
_isLoadingManageableGroups.value = true
viewModelScope.launch(Dispatchers.IO) {
try {
val url = prefs.webdavUrl.first()
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
_manageableGroups.value = webDavService.getManageableGroups(url, user, pass)
} catch (e: Exception) {
Log.w("MainViewModel", "Manageable groups load failed: ${e.message}")
_manageableGroups.value = emptyList()
} finally {
_isLoadingManageableGroups.value = false
}
}
}
fun saveManageGroups(selected: List<GroupVisibility>) {
viewModelScope.launch(Dispatchers.IO) {
val url = prefs.webdavUrl.first()
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
val success = webDavService.saveVisibleGroups(url, user, pass, selected.map { it.gruposFileLine })
if (success) {
showManageGroupsDialog.value = false
_statusMessage.value = "Grupos guardados"
// Refresca la lista visible desde el servidor y retira de la caché
// local los grupos que ya no se muestran.
val selectedIds = selected.map { it.group.id }.toSet()
try {
db.articleDao().getAllGroups().first()
.filter { it.id !in selectedIds && it.id != "favoritos" && it.id != "guardar" }
.forEach { db.articleDao().deleteGroup(it.id) }
} catch (e: Exception) {
Log.w("MainViewModel", "Cached groups cleanup failed: ${e.message}")
}
loadGroups()
} else {
_statusMessage.value = "Error al guardar grupos"
}
}
}
fun loadTitularKeywords() {
viewModelScope.launch(Dispatchers.IO) {
val url = prefs.webdavUrl.first()
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
val keywords = webDavService.getFilterKeywords(url, user, pass)
_titularKeywords.value = keywords
}
}
fun saveTitularKeywords(keywords: List<String>) {
viewModelScope.launch(Dispatchers.IO) {
val url = prefs.webdavUrl.first()
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
val success = webDavService.saveFilterKeywords(url, user, pass, keywords)
if (success) {
_titularKeywords.value = keywords
_statusMessage.value = "Palabras clave de Titulares guardadas"
} else {
_statusMessage.value = "Error al guardar en el servidor"
}
}
}
private fun resolveGroupSourceLang(groupId: String?): String? {
if (groupId.isNullOrBlank() || groupId in listOf("favoritos", "guardar", "relevantes", "resumenes", "resumen", "tts")) {
return null
}
val matched = _groups.value.firstOrNull { it.id.equals(groupId, ignoreCase = true) }
return matched?.sourceLang ?: WebDavService.extractGroupLanguage(matched?.syncFileName ?: "", groupId)
}
fun selectGroup(groupName: String, isPrivate: Boolean = false) {
flushPendingScrollReadHashesAsync()
if (groupName == "local_storage") {
groupTranslationJob?.cancel()
_isTranslatingGroup.value = false
_currentGroup.value = "local_storage"
_isPrivateGroup.value = false
_currentFilterSource.value = null
_dateFilterHours.value = 0
_selectedHashes.value = emptySet()
_isSelectionMode.value = false
syncLocalStorageIfPermitted()
return
}
val norm = WebDavService.normalizeGroupId(groupName)
groupTranslationJob?.cancel()
_isTranslatingGroup.value = false
_currentGroup.value = norm
_isPrivateGroup.value = isPrivate
_currentFilterSource.value = null
_dateFilterHours.value = 0
_selectedHashes.value = emptySet()
_isSelectionMode.value = false
if (norm == "relevantes") {
refreshRelevantesView()
return
}
val srcLang = resolveGroupSourceLang(norm)
val targetLang = libreTranslateTargetLang.value.ifBlank { "es" }
val isForeign = srcLang != null && !srcLang.equals(targetLang, ignoreCase = true)
_isGroupTranslated.value = isForeign
// Fetch group JSON (stage 1) and auto-translate if it is a foreign-language group
viewModelScope.launch(Dispatchers.IO) {
if (isForeign && _isGroupTranslated.value) {
translateGroupArticlesInternal(norm, srcLang)
}
syncManager.syncSingleGroup(norm, isPrivate)
if (isForeign && _currentGroup.value == norm && _isGroupTranslated.value) {
translateGroupArticlesInternal(norm, srcLang)
}
}
}
fun onLoadMoreCurrentGroup() {
loadArchiveForCurrentGroup()
}
fun setDateFilterHours(hours: Int) {
_dateFilterHours.value = hours
if (hours > 0) {
loadArchiveForCurrentGroup()
}
}
fun loadArchiveForCurrentGroup() {
val group = _currentGroup.value ?: return
val norm = WebDavService.normalizeGroupId(group)
if (norm.isBlank() || norm in listOf("favoritos", "guardar", "relevantes", "resumenes", "resumen", "tts")) {
return
}
if (norm in _archiveLoadedGroups.value) return
val shouldStart = synchronized(archiveInFlightGroups) {
archiveInFlightGroups.add(norm)
}
if (!shouldStart) return
viewModelScope.launch(Dispatchers.IO) {
_isLoadingArchive.value = true
try {
val matched = _groups.value.firstOrNull { it.id.equals(norm, ignoreCase = true) }
?: FeedGroup(
id = norm,
name = WebDavService.cleanCategoryTitle(norm),
isPrivate = _isPrivateGroup.value,
syncFileName = "${norm}.json",
remoteBaseName = norm
)
syncManager.syncArchiveForGroup(matched)
_archiveLoadedGroups.value = _archiveLoadedGroups.value + norm
} catch (e: Exception) {
Log.w("MainViewModel", "Error loading historical archive for $norm: ${e.message}")
} finally {
synchronized(archiveInFlightGroups) {
archiveInFlightGroups.remove(norm)
}
_isLoadingArchive.value = false
}
}
}
fun refreshRelevantesView() {
viewModelScope.launch(Dispatchers.IO) {
try {
val url = prefs.webdavUrl.first()
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
if (url.isBlank()) return@launch
val keywords = webDavService.downloadRelevantesJson(url, user, pass)
if (keywords.isEmpty()) {
_statusMessage.value = "Aún no hay palabras clave en relevantes.json"
return@launch
}
// Fetch latest JSON for syncable groups with bounded concurrency
val syncable = _groups.value.filterNot {
it.id in listOf("favoritos", "guardar", "relevantes", "resumenes", "resumen", "tts", "local_storage")
}
if (syncable.isNotEmpty()) {
val semaphore = Semaphore(2)
coroutineScope {
syncable.map { grp ->
async {
semaphore.withPermit {
try {
val downloaded = webDavService.downloadGroupArticles(app, url, user, pass, grp)
if (downloaded.isNotEmpty()) {
db.articleDao().upsertGroupArticlesTransactional(
groupName = grp.id,
articles = downloaded,
archivePreviousActive = false,
isArchivedBatch = false,
preserveActiveIfNotArchived = true
)
}
} catch (_: Exception) {}
}
}
}.awaitAll()
}
}
// Score active DB articles against relevantes.json keywords without loading large content blobs
val kwWeights = keywords.associate { it.norm to it.count }
val wordRegex = Regex("[a-z0-9]+")
val activeRows = db.articleDao().getActiveArticlesForRelevanceOnce()
val scoreUpdates = ArrayList<Pair<String, Int>>()
for (ent in activeRows) {
val normTitle = WebDavService.normalizeKeywordText(ent.title)
val normDesc = WebDavService.normalizeKeywordText(ent.description)
var score = 0
for (m in wordRegex.findAll(normTitle)) {
val w = kwWeights[m.value] ?: continue
score += w * 3
}
for (m in wordRegex.findAll(normDesc)) {
val w = kwWeights[m.value] ?: continue
score += w
}
if (score != ent.relevanceScore) {
scoreUpdates.add(ent.hash to score)
}
}
if (scoreUpdates.isNotEmpty()) {
db.articleDao().updateRelevanceScoresTransactional(scoreUpdates)
}
} catch (e: Exception) {
Log.w("MainViewModel", "Error refreshing relevantes: ${e.message}")
}
}
}
fun toggleGroupTranslation() {
val group = _currentGroup.value ?: return
if (_isGroupTranslated.value) {
groupTranslationJob?.cancel()
_isTranslatingGroup.value = false
_isGroupTranslated.value = false
_statusMessage.value = "Mostrando títulos originales"
} else {
_isGroupTranslated.value = true
val detectedLang = resolveGroupSourceLang(group)
groupTranslationJob?.cancel()
groupTranslationJob = viewModelScope.launch(Dispatchers.IO) {
translateGroupArticlesInternal(group, detectedLang)
}
}
}
private suspend fun translateGroupArticlesInternal(groupId: String, detectedLang: String?) {
val targetLang = prefs.libreTranslateTargetLang.first().ifBlank { "es" }
val configuredSource = prefs.libreTranslateSourceLang.first().ifBlank { "auto" }
val baseUrl = prefs.libreTranslateUrl.first()
val apiKey = prefs.libreTranslateApiKey.first()
if (baseUrl.isBlank()) {
_statusMessage.value = "Configura la URL de LibreTranslate en Ajustes"
return
}
val effectiveSource = if (configuredSource.equals("auto", ignoreCase = true)) "auto" else configuredSource
val fallbackSource = detectedLang ?: "en"
val groupArticles = db.articleDao().getActiveHeadersForTranslationOnce(groupId)
val pending = groupArticles.filter {
it.translatedTitle.isNullOrBlank() || !it.translatedLang.equals(targetLang, ignoreCase = true)
}
if (pending.isEmpty()) return
_isTranslatingGroup.value = true
var connectionFailedError: String? = null
try {
for (batch in pending.chunked(4)) {
if (_currentGroup.value != groupId || !_isGroupTranslated.value) break
if (connectionFailedError != null) break
coroutineScope {
batch.map { art ->
async {
if (!_isGroupTranslated.value) return@async
val titleRes = libreTranslateService.translate(
baseUrl = baseUrl,
text = art.title,
source = effectiveSource,
target = targetLang,
apiKey = apiKey,
fallbackSource = fallbackSource
)
titleRes.onSuccess { translatedTitle ->
val snippetToTranslate = art.description.trim().take(500)
val translatedDesc = if (snippetToTranslate.isNotBlank()) {
libreTranslateService.translate(
baseUrl = baseUrl,
text = snippetToTranslate,
source = effectiveSource,
target = targetLang,
apiKey = apiKey,
fallbackSource = fallbackSource
).getOrNull() ?: art.description
} else {
""
}
db.articleDao().updateHeaderTranslation(
hash = art.hash,
translatedTitle = translatedTitle,
translatedDescription = translatedDesc,
lang = targetLang
)
}.onFailure { err ->
connectionFailedError = err.message ?: "Error de conexión"
}
}
}.forEach { it.await() }
}
yield()
}
if (connectionFailedError != null) {
_statusMessage.value = "Error LibreTranslate: $connectionFailedError"
}
} catch (e: kotlinx.coroutines.CancellationException) {
throw e
} catch (e: Exception) {
Log.e("MainViewModel", "Error translating group $groupId: ${e.message}", e)
_statusMessage.value = "Error al traducir grupo: ${e.message}"
} finally {
_isTranslatingGroup.value = false
}
}
fun goHome() {
flushPendingScrollReadHashesAsync()
groupTranslationJob?.cancel()
_isTranslatingGroup.value = false
_isGroupTranslated.value = false
_currentGroup.value = null
_currentFilterSource.value = null
_dateFilterHours.value = 0
_selectedHashes.value = emptySet()
_isSelectionMode.value = false
_isSearchVisible.value = false
_searchQuery.value = ""
}
fun toggleSearch() {
_isSearchVisible.value = !_isSearchVisible.value
if (!_isSearchVisible.value) {
_searchQuery.value = ""
}
}
fun setSearchQuery(query: String) {
_searchQuery.value = query
if (query.isNotBlank()) {
loadArchiveForCurrentGroup()
}
}
fun setFilterSource(source: String?) {
_currentFilterSource.value = source
}
fun setViewMode(mode: ViewMode) {
viewModelScope.launch(Dispatchers.IO) {
prefs.saveViewMode(mode)
}
}
fun toggleShowAllArticles() {
viewModelScope.launch(Dispatchers.IO) {
val newShowAll = !showAllArticles.value
prefs.setShowAllArticles(newShowAll)
if (!newShowAll) {
scrollReadFlushJob?.cancel()
val pending = synchronized(pendingScrollReadHashes) {
val copy = pendingScrollReadHashes.toList()
pendingScrollReadHashes.clear()
copy
}
if (pending.isNotEmpty()) {
db.articleDao().markMultipleAsReadTransactional(pending)
}
_sessionViewedHashes.value = emptySet()
}
}
}
private fun flushPendingScrollReadHashesAsync() {
scrollReadFlushJob?.cancel()
val pending = synchronized(pendingScrollReadHashes) {
val copy = pendingScrollReadHashes.toList()
pendingScrollReadHashes.clear()
copy
}
if (pending.isEmpty()) return
_sessionViewedHashes.value = _sessionViewedHashes.value + pending
viewModelScope.launch(Dispatchers.IO) {
try {
db.articleDao().markMultipleAsReadTransactional(pending)
} catch (e: Exception) {
Log.e("MainViewModel", "Error flushing pending scroll reads: ${e.message}", e)
}
}
}
fun markArticlesAsSeenOnScroll(seenArticles: List<Article>) {
if (seenArticles.isEmpty() || _isSelectionMode.value || !ScrollSeenRules.isEligibleGroup(_currentGroup.value)) {
return
}
val currentSession = _sessionViewedHashes.value
val newlySeen = ArrayList<String>()
synchronized(pendingScrollReadHashes) {
for (art in seenArticles) {
if (!art.isRead && !currentSession.contains(art.hash) && pendingScrollReadHashes.add(art.hash)) {
newlySeen.add(art.hash)
}
}
}
if (newlySeen.isEmpty()) return
synchronized(pendingWebDavReadUploads) {
pendingWebDavReadUploads.addAll(newlySeen)
}
scrollReadFlushJob?.cancel()
scrollReadFlushJob = viewModelScope.launch(Dispatchers.IO) {
delay(400L)
val batch = synchronized(pendingScrollReadHashes) {
val copy = pendingScrollReadHashes.toList()
pendingScrollReadHashes.clear()
copy
}
if (batch.isNotEmpty()) {
_sessionViewedHashes.value = _sessionViewedHashes.value + batch
try {
db.articleDao().markMultipleAsReadTransactional(batch)
} catch (e: Exception) {
Log.e("MainViewModel", "Error marking scrolled articles as read: ${e.message}", e)
}
}
}
webDavReadUploadJob?.cancel()
webDavReadUploadJob = viewModelScope.launch(Dispatchers.IO) {
delay(1800L)
val batch = synchronized(pendingWebDavReadUploads) {
val copy = pendingWebDavReadUploads.toList()
pendingWebDavReadUploads.clear()
copy
}
if (batch.isNotEmpty()) {
try {
val url = prefs.webdavUrl.first()
if (url.isNotBlank()) {
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
webDavService.uploadReadHashesBatch(url, user, pass, batch)
}
} catch (e: Exception) {
Log.w("MainViewModel", "Error uploading scrolled read hashes: ${e.message}")
}
}
}
}
fun toggleRead(article: Article) {
viewModelScope.launch(Dispatchers.IO) {
val newReadStatus = !article.isRead
if (!newReadStatus) {
synchronized(pendingScrollReadHashes) {
pendingScrollReadHashes.remove(article.hash)
}
_sessionViewedHashes.value = _sessionViewedHashes.value - article.hash
}
db.articleDao().setReadStatus(article.hash, newReadStatus)
if (newReadStatus) {
uploadReadToServer(article)
}
}
}
fun markAllAsRead() {
viewModelScope.launch(Dispatchers.IO) {
scrollReadFlushJob?.cancel()
synchronized(pendingScrollReadHashes) {
pendingScrollReadHashes.clear()
}
_sessionViewedHashes.value = emptySet()
val group = _currentGroup.value
if (group != null) {
db.articleDao().markAllAsReadInGroup(group)
} else {
db.articleDao().markMultipleAsReadTransactional(articles.value.map { it.hash })
}
_statusMessage.value = "Todos marcados como leídos"
}
}
private fun trackKeywordsInBackground(article: Article) {
if (article.title.isBlank()) return
viewModelScope.launch(Dispatchers.IO) {
try {
val url = prefs.webdavUrl.first()
if (url.isNotBlank()) {
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
webDavService.registerArticleKeywordsToWebDav(url, user, pass, article.title)
}
} catch (_: Exception) {}
}
}
fun markReadAndArchive(article: Article) {
_sessionViewedHashes.value = _sessionViewedHashes.value - article.hash
viewModelScope.launch(Dispatchers.IO) {
try {
db.articleDao().markReadAndArchive(article.hash)
val url = prefs.webdavUrl.first()
if (url.isNotBlank()) {
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
val normGroup = WebDavService.normalizeGroupId(article.groupName)
val matched = _groups.value.firstOrNull { it.id.equals(normGroup, ignoreCase = true) }
?: FeedGroup(
id = normGroup,
name = WebDavService.cleanCategoryTitle(normGroup),
isPrivate = _isPrivateGroup.value,
syncFileName = "${normGroup}.json",
remoteBaseName = normGroup
)
webDavService.markReadAndArchiveOnWebDav(app, url, user, pass, matched, article)
}
_statusMessage.value = "Marcado como leído y archivado"
} catch (e: Exception) {
Log.w("MainViewModel", "Error archiving article: ${e.message}")
_statusMessage.value = "Marcado como leído localmente"
}
}
}
fun openStatusModal() {
showStatusDialog.value = true
_isLoadingStatus.value = true
viewModelScope.launch(Dispatchers.IO) {
try {
val groupId = WebDavService.normalizeGroupId(_currentGroup.value ?: "titulares")
val matched = _groups.value.firstOrNull { it.id.equals(groupId, ignoreCase = true) }
?: FeedGroup(
id = groupId,
name = WebDavService.cleanCategoryTitle(groupId),
isPrivate = _isPrivateGroup.value,
syncFileName = "${groupId}.json",
remoteBaseName = groupId
)
val currentList = articles.value
val loadedCount = currentList.size
val unreadCount = currentList.count { !it.isRead }
val pendingArchive = groupId !in _archiveLoadedGroups.value
val url = prefs.webdavUrl.first()
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
_statusInfo.value = webDavService.fetchGroupStatusInfo(
baseUrl = url,
user = user,
pass = pass,
group = matched,
loadedCount = loadedCount,
unreadCount = unreadCount,
pendingArchive = pendingArchive
)
} catch (e: Exception) {
Log.w("MainViewModel", "Error fetching status info: ${e.message}")
} finally {
_isLoadingStatus.value = false
}
}
}
fun closeStatusModal() {
showStatusDialog.value = false
}
private suspend fun resolveFullArticle(article: Article): Article {
if (!article.offlineContent.isNullOrBlank() && !article.translatedContent.isNullOrBlank()) {
return article
}
val ent = db.articleDao().getArticleByHash(article.hash) ?: return article
return article.copy(
offlineContent = article.offlineContent ?: ent.offlineContent,
translatedTitle = article.translatedTitle ?: ent.translatedTitle,
translatedDescription = article.translatedDescription ?: ent.translatedDescription,
translatedContent = article.translatedContent ?: ent.translatedContent,
translatedLang = article.translatedLang ?: ent.translatedLang
)
}
fun sendToDropbox(article: Article) {
trackKeywordsInBackground(article)
viewModelScope.launch(Dispatchers.IO) {
_statusMessage.value = "Extrayendo artículo con Readability..."
try {
val hydrated = resolveFullArticle(article)
var cleanText = hydrated.offlineContent?.trim() ?: ""
if (cleanText.length < 250 && hydrated.link.isNotBlank()) {
val proxy = prefs.proxyUrl.first()
val html = webDavService.fetchArticleHtmlThroughProxy(proxy, hydrated.link)
if (html.isNotBlank()) {
val extracted = ReadabilityExtractor.extract(html, hydrated.link)
if (extracted.text.isNotBlank()) {
cleanText = extracted.text.trim()
db.articleDao().updateOfflineContent(hydrated.hash, cleanText)
if (_currentReaderArticle.value?.hash == hydrated.hash) {
_currentReaderArticle.value = _currentReaderArticle.value?.copy(offlineContent = cleanText)
}
}
}
}
if (cleanText.isBlank()) {
cleanText = hydrated.description.trim()
}
if (cleanText.isBlank()) {
_statusMessage.value = "No hay texto para guardar en articulos.txt"
return@launch
}
val url = prefs.webdavUrl.first().ifBlank { "http://192.168.1.116/dav/apps/wdrss/" }
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
val res = webDavService.appendToDropboxArticulos(
baseUrl = url,
user = user,
pass = pass,
title = hydrated.displayTitle,
cleanText = cleanText
)
res.onSuccess {
_statusMessage.value = "Enviado a Dropbox (articulos.txt)"
}.onFailure { err ->
_statusMessage.value = "Error Dropbox: ${err.message}"
}
} catch (e: Exception) {
_statusMessage.value = "Error enviando a Dropbox: ${e.message}"
}
}
}
fun toggleFavorite(article: Article) {
viewModelScope.launch(Dispatchers.IO) {
val newFav = !article.isFavorite
db.articleDao().setFavorite(article.hash, newFav)
if (newFav) {
trackKeywordsInBackground(article)
val url = prefs.webdavUrl.first()
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
webDavService.appendToSpecialFile(url, user, pass, "favoritos_sync.txt", article)
_statusMessage.value = "Añadido a Favoritos"
}
}
}
fun toggleSaved(article: Article) {
viewModelScope.launch(Dispatchers.IO) {
val newSaved = !article.isSaved
db.articleDao().setSaved(article.hash, newSaved)
if (newSaved) {
trackKeywordsInBackground(article)
val url = prefs.webdavUrl.first()
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
webDavService.appendToSpecialFile(url, user, pass, "guardar_sync.txt", article)
_statusMessage.value = "Guardado para leer más tarde"
}
}
}
fun openReader(article: Article) {
readerFetchJob?.cancel()
readerTranslationJob?.cancel()
_isTranslatingArticle.value = false
val shouldAutoTranslate = isActiveGroupForeignLanguage.value && _isGroupTranslated.value
_isReaderTranslated.value = shouldAutoTranslate
_currentReaderArticle.value = article
trackKeywordsInBackground(article)
viewModelScope.launch(Dispatchers.IO) {
val hydrated = resolveFullArticle(article)
if (_currentReaderArticle.value?.hash == article.hash && hydrated != article) {
_currentReaderArticle.value = hydrated
}
db.articleDao().setReadStatus(article.hash, true)
uploadReadToServer(hydrated)
// Always extract full clean article directly with Readability (and translate if active)
fetchArticleContent(hydrated, autoTranslateAfterFetch = shouldAutoTranslate)
}
}
private fun uploadReadToServer(article: Article) {
viewModelScope.launch(Dispatchers.IO) {
try {
val url = prefs.webdavUrl.first()
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
webDavService.uploadReadHash(url, user, pass, article.hash)
webDavService.uploadLeidoArticle(url, user, pass, article)
} catch (e: Exception) {
Log.w("MainViewModel", "Error uploading read state to server: ${e.message}")
}
}
}
fun closeReader() {
stopSpeech()
readerFetchJob?.cancel()
readerTranslationJob?.cancel()
_isFetchingFullContent.value = false
_isTranslatingArticle.value = false
_isReaderTranslated.value = false
_ttsCurrentArticleHash.value = null
_ttsCurrentParagraphIndex.value = -1
_currentReaderArticle.value = null
}
private fun fetchArticleContent(article: Article, autoTranslateAfterFetch: Boolean = false) {
readerFetchJob = viewModelScope.launch(Dispatchers.IO) {
_isFetchingFullContent.value = true
try {
val proxy = prefs.proxyUrl.first()
val html = webDavService.fetchArticleHtmlThroughProxy(proxy, article.link)
if (html.isNotBlank()) {
val extracted = ReadabilityExtractor.extract(html, article.link)
val fullCleanText = extracted.text.ifBlank { article.description }
if (fullCleanText.isNotBlank()) {
db.articleDao().updateOfflineContent(article.hash, fullCleanText)
if (_currentReaderArticle.value?.hash == article.hash) {
val heroImg = if (article.image.isBlank() && !extracted.imageUrl.isNullOrBlank()) extracted.imageUrl else article.image
_currentReaderArticle.value = _currentReaderArticle.value?.copy(
offlineContent = fullCleanText,
image = heroImg
)
}
}
}
} catch (e: Exception) {
Log.e("MainViewModel", "Error in fetchArticleContent Readability: ${e.message}", e)
} finally {
_isFetchingFullContent.value = false
}
if (autoTranslateAfterFetch && _isReaderTranslated.value && _currentReaderArticle.value?.hash == article.hash) {
translateReaderArticleInternal(article.hash)
}
}
}
fun toggleReaderTranslation() {
val current = _currentReaderArticle.value ?: return
if (_isReaderTranslated.value) {
readerTranslationJob?.cancel()
_isTranslatingArticle.value = false
_isReaderTranslated.value = false
_statusMessage.value = "Mostrando texto original"
} else {
_isReaderTranslated.value = true
readerTranslationJob?.cancel()
readerTranslationJob = viewModelScope.launch(Dispatchers.IO) {
// Si Readability aún está descargando el texto completo, esperamos a que termine primero
try {
readerFetchJob?.join()
} catch (_: Exception) {}
if (_currentReaderArticle.value?.hash == current.hash && _isReaderTranslated.value) {
translateReaderArticleInternal(current.hash)
}
}
}
}
private suspend fun translateReaderArticleInternal(articleHash: String) {
val latest = _currentReaderArticle.value ?: return
if (latest.hash != articleHash) return
val targetLang = prefs.libreTranslateTargetLang.first().ifBlank { "es" }
val configuredSource = prefs.libreTranslateSourceLang.first().ifBlank { "auto" }
val baseUrl = prefs.libreTranslateUrl.first()
val apiKey = prefs.libreTranslateApiKey.first()
if (baseUrl.isBlank()) {
_statusMessage.value = "Configura la URL de LibreTranslate en Ajustes"
return
}
// Si ya tenemos título y contenido traducido al idioma destino, lo mostramos sin re-traducir
if (!latest.translatedTitle.isNullOrBlank() &&
!latest.translatedContent.isNullOrBlank() &&
latest.translatedLang.equals(targetLang, ignoreCase = true)
) {
return
}
val groupSource = resolveGroupSourceLang(latest.groupName) ?: activeGroupSourceLang.value
val effectiveSource = if (configuredSource.equals("auto", ignoreCase = true)) "auto" else configuredSource
val fallbackSource = groupSource ?: "en"
val bodyToTranslate = (latest.offlineContent ?: latest.description).trim()
_isTranslatingArticle.value = true
try {
val translatedTitle = if (!latest.translatedTitle.isNullOrBlank() && latest.translatedLang.equals(targetLang, ignoreCase = true)) {
latest.translatedTitle
} else {
libreTranslateService.translate(
baseUrl = baseUrl,
text = latest.title,
source = effectiveSource,
target = targetLang,
apiKey = apiKey,
fallbackSource = fallbackSource
).getOrElse { err ->
_statusMessage.value = "Error al traducir título: ${err.message}"
_isReaderTranslated.value = false
return
}
}
val translatedBody = if (bodyToTranslate.isNotBlank()) {
libreTranslateService.translateLongText(
baseUrl = baseUrl,
text = bodyToTranslate,
source = effectiveSource,
target = targetLang,
apiKey = apiKey,
fallbackSource = fallbackSource
).getOrElse { err ->
_statusMessage.value = "Error al traducir artículo: ${err.message}"
_isReaderTranslated.value = false
return
}
} else {
""
}
db.articleDao().updateArticleContentTranslation(
hash = latest.hash,
translatedTitle = translatedTitle,
translatedContent = translatedBody,
lang = targetLang
)
if (_currentReaderArticle.value?.hash == latest.hash) {
_currentReaderArticle.value = _currentReaderArticle.value?.copy(
translatedTitle = translatedTitle,
translatedContent = translatedBody,
translatedLang = targetLang
)
}
} catch (e: kotlinx.coroutines.CancellationException) {
throw e
} catch (e: Exception) {
Log.e("MainViewModel", "Error translating reader article: ${e.message}", e)
_statusMessage.value = "Error al traducir artículo: ${e.message}"
} finally {
_isTranslatingArticle.value = false
}
}
fun syncAll(isManualDownload: Boolean = false) {
viewModelScope.launch(Dispatchers.IO) {
_isSyncing.value = true
_statusMessage.value = "Descargando feeds y archivos a local..."
val result = syncManager.syncAllFeeds(isBackground = false)
result.onSuccess { summary ->
_statusMessage.value = "Descargados ${summary.newArticles} nuevos artículos de ${summary.groupsSynced} categorías a local"
loadGroups()
}.onFailure { err ->
_statusMessage.value = "Error al sincronizar: ${err.message}"
}
_isSyncing.value = false
}
}
fun downloadAllFeedsFromCloud() {
syncAll(isManualDownload = true)
}
/**
* Sincroniza ÚNICAMENTE los feeds RSS del grupo o columna que actualmente está abierto.
* Guarda en Room, actualiza la caché local y sube los cambios (<grupo>_sync.txt) al servidor WebDAV.
*/
fun syncActiveGroupLocalRss() {
if (_isLocalRssSyncing.value) {
_statusMessage.value = "Ya hay una sincronización RSS en curso..."
return
}
viewModelScope.launch(Dispatchers.IO) {
_isLocalRssSyncing.value = true
try {
val webdavUrl = prefs.webdavUrl.first()
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
val activeGroup = _currentGroup.value
val activeTarget = if (activeGroup.isNullOrBlank() || activeGroup in listOf("relevantes", "favoritos", "guardar", "resumen", "tts")) {
"titulares"
} else {
activeGroup
}
val normTarget = WebDavService.normalizeGroupId(activeTarget)
val targetGroupObj = _groups.value.firstOrNull { it.id.equals(normTarget, ignoreCase = true) }
val activeCleanName = WebDavService.cleanCategoryTitle(activeTarget)
_statusMessage.value = "Sincronizando RSS del grupo: $activeCleanName..."
com.example.util.DiagnosticLogger.logInfo("MainViewModel", "Iniciando sincronización RSS local solo para grupo activo: $activeCleanName")
val activeResult = localRssService.syncGroupRssDirectly(
context = app,
groupName = normTarget,
database = db,
webDavService = webDavService,
webdavUrl = webdavUrl,
user = user,
pass = pass,
isPrivate = targetGroupObj?.isPrivate ?: _isPrivateGroup.value,
remoteBaseName = targetGroupObj?.remoteBaseName ?: ""
)
val newArticlesCount = activeResult.getOrDefault(0)
val timestampStr = com.example.util.SafeDateFormat.format("dd/MM HH:mm", java.util.Date())
prefs.saveLastSyncTime(timestampStr)
val uploadNotice = if (webdavUrl.isNotBlank()) " y subido al servidor" else ""
_statusMessage.value = "Grupo '$activeCleanName' sincronizado ($newArticlesCount noticias nuevas)$uploadNotice"
com.example.util.DiagnosticLogger.logInfo("MainViewModel", "Grupo '$activeCleanName' sincronizado ($newArticlesCount nuevas)$uploadNotice")
} catch (e: Exception) {
Log.e("MainViewModel", "Error sincronizando RSS del grupo activo: ${e.message}", e)
_statusMessage.value = "Error al sincronizar grupo: ${e.message}"
com.example.util.DiagnosticLogger.logError("MainViewModel", "Error sincronizando RSS del grupo activo", e)
} finally {
_isLocalRssSyncing.value = false
}
}
}
/**
* Sincroniza TODOS los feeds RSS en local:
* Primero sincroniza el grupo abierto para actualización inmediata,
* y luego el resto de grupos en paralelo acotado, subiendo .json y .xml al servidor WebDAV.
*/
fun syncAllFeedsLocalRss() {
if (_isLocalRssSyncing.value) {
_statusMessage.value = "La sincronización de todos los RSS ya está en curso..."
return
}
viewModelScope.launch(Dispatchers.IO) {
_isLocalRssSyncing.value = true
try {
val webdavUrl = prefs.webdavUrl.first()
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
// 1. Determine active current group
val activeGroup = _currentGroup.value
val activeTarget = if (activeGroup.isNullOrBlank() || activeGroup in listOf("relevantes", "favoritos", "guardar", "resumen", "tts")) {
"titulares"
} else {
activeGroup
}
val normActiveTarget = WebDavService.normalizeGroupId(activeTarget)
val activeGroupObj = _groups.value.firstOrNull { it.id.equals(normActiveTarget, ignoreCase = true) }
val activeCleanName = WebDavService.cleanCategoryTitle(activeTarget)
_statusMessage.value = "Sincronizando grupo prioritario: $activeCleanName..."
com.example.util.DiagnosticLogger.logInfo("MainViewModel", "Iniciando sincronización de todos los RSS (prioritario: $activeCleanName)")
// Sync priority group FIRST so the current column updates immediately
val activeResult = localRssService.syncGroupRssDirectly(
context = app,
groupName = normActiveTarget,
database = db,
webDavService = webDavService,
webdavUrl = webdavUrl,
user = user,
pass = pass,
isPrivate = activeGroupObj?.isPrivate ?: _isPrivateGroup.value,
remoteBaseName = activeGroupObj?.remoteBaseName ?: ""
)
var totalNewArticles = activeResult.getOrDefault(0)
_statusMessage.value = "Grupo $activeCleanName actualizado. Descargando resto de grupos..."
// 2. Fetch all other groups with bounded concurrency (3)
val allGroupsList = if (_groups.value.isNotEmpty()) {
_groups.value
} else {
listOf(
FeedGroup(id = "titulares", name = "Titulares", syncFileName = "titulares.json"),
FeedGroup(id = "general", name = "General", syncFileName = "general.json"),
FeedGroup(id = "tecnologia", name = "Tecnología", syncFileName = "tecnologia.json"),
FeedGroup(id = "noticias", name = "Noticias", syncFileName = "noticias.json")
)
}
val remainingGroups = allGroupsList.filter {
val normId = WebDavService.normalizeGroupId(it.id)
normId != normActiveTarget && normId !in listOf("favoritos", "guardar", "relevantes", "resumenes", "resumen", "tts")
}
val groupSemaphore = Semaphore(3)
val remainingCounts = coroutineScope {
remainingGroups.map { grp ->
async {
groupSemaphore.withPermit {
val normId = WebDavService.normalizeGroupId(grp.id)
localRssService.syncGroupRssDirectly(
context = app,
groupName = normId,
database = db,
webDavService = webDavService,
webdavUrl = webdavUrl,
user = user,
pass = pass,
isPrivate = grp.isPrivate,
remoteBaseName = grp.remoteBaseName
).getOrDefault(0)
}
}
}.awaitAll()
}
totalNewArticles += remainingCounts.sum()
val timestampStr = com.example.util.SafeDateFormat.format("dd/MM HH:mm", java.util.Date())
prefs.saveLastSyncTime(timestampStr)
val uploadNotice = if (webdavUrl.isNotBlank()) " y subidos al servidor" else ""
_statusMessage.value = "Sincronización de todos los RSS completada ($totalNewArticles noticias nuevas)$uploadNotice"
com.example.util.DiagnosticLogger.logInfo("MainViewModel", "Sincronización de todos los RSS completada ($totalNewArticles nuevas)$uploadNotice")
} catch (e: Exception) {
Log.e("MainViewModel", "Error en sincronización de todos los RSS: ${e.message}", e)
_statusMessage.value = "Error en sincronización RSS local: ${e.message}"
com.example.util.DiagnosticLogger.logError("MainViewModel", "Error en sincronización de todos los RSS", e)
} finally {
_isLocalRssSyncing.value = false
}
}
}
fun syncLocalRssDirectly() {
syncAllFeedsLocalRss()
}
fun toggleSelectionMode() {
_isSelectionMode.value = !_isSelectionMode.value
if (!_isSelectionMode.value) {
_selectedHashes.value = emptySet()
}
}
fun toggleArticleSelection(hash: String) {
val current = _selectedHashes.value.toMutableSet()
if (current.contains(hash)) current.remove(hash) else current.add(hash)
_selectedHashes.value = current
if (current.isNotEmpty()) _isSelectionMode.value = true
}
fun clearSelection() {
_selectedHashes.value = emptySet()
_isSelectionMode.value = false
}
fun deleteSelected() {
viewModelScope.launch(Dispatchers.IO) {
val hashesSet = _selectedHashes.value
val hashes = hashesSet.toList()
val selectedItems = articles.value.filter { it.hash in hashesSet }
db.articleDao().deleteByHashes(hashes)
clearSelection()
_statusMessage.value = "Artículos eliminados"
// Also remove from remote .json & _archivo.json on WebDAV
try {
val url = prefs.webdavUrl.first()
if (url.isNotBlank() && selectedItems.isNotEmpty()) {
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
selectedItems.groupBy { WebDavService.normalizeGroupId(it.groupName) }.forEach { (normGroup, items) ->
val links = items.mapNotNull { it.link.takeIf(String::isNotBlank) }.toSet()
if (links.isNotEmpty() && normGroup.isNotBlank()) {
val matched = _groups.value.firstOrNull { it.id.equals(normGroup, ignoreCase = true) }
?: FeedGroup(
id = normGroup,
name = WebDavService.cleanCategoryTitle(normGroup),
isPrivate = _isPrivateGroup.value,
syncFileName = "${normGroup}.json",
remoteBaseName = normGroup
)
webDavService.removeLinksFromGroupRemoteFiles(app, url, user, pass, matched, links)
}
}
}
} catch (e: Exception) {
Log.w("MainViewModel", "Error removing selected articles from WebDAV: ${e.message}")
}
}
}
fun saveSelected() {
val hashes = _selectedHashes.value.toList()
clearSelection()
if (hashes.isEmpty()) return
viewModelScope.launch(Dispatchers.IO) {
db.articleDao().setSavedBatch(hashes, true)
_statusMessage.value = "Artículos guardados"
}
}
fun favoriteSelected() {
val hashes = _selectedHashes.value.toList()
clearSelection()
if (hashes.isEmpty()) return
viewModelScope.launch(Dispatchers.IO) {
db.articleDao().setFavoriteBatch(hashes, true)
_statusMessage.value = "Añadidos a favoritos"
}
}
fun speakText(text: String) {
if (_isSpeaking.value) {
stopSpeech()
_statusMessage.value = "Lectura de voz pausada"
return
}
if (text.isBlank()) {
_statusMessage.value = "No hay texto para leer"
return
}
if (!isTtsInitialized || tts == null) {
_statusMessage.value = "Iniciando motor de voz TTS..."
initTts {
doSpeak(text)
}
return
}
doSpeak(text)
}
private fun doSpeak(text: String) {
val clean = text.replace(Regex("<[^>]+>"), " ")
.replace(Regex("\\s+"), " ")
.trim()
if (clean.isBlank()) {
_statusMessage.value = "No hay texto para leer"
return
}
val maxLen = try {
TextToSpeech.getMaxSpeechInputLength().coerceIn(1000, 3500)
} catch (_: Exception) {
3000
}
val chunks = mutableListOf<String>()
var remaining = clean
while (remaining.length > maxLen) {
var splitIdx = remaining.lastIndexOf(". ", maxLen)
if (splitIdx < 500) splitIdx = remaining.lastIndexOf(" ", maxLen)
if (splitIdx < 500) splitIdx = maxLen
chunks.add(remaining.substring(0, splitIdx + 1).trim())
remaining = remaining.substring(splitIdx + 1).trim()
}
if (remaining.isNotBlank()) {
chunks.add(remaining)
}
_statusMessage.value = "Leyendo en voz alta..."
_isSpeaking.value = true
for (i in chunks.indices) {
val queueMode = if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
val utteranceId = if (i == chunks.lastIndex) "wdrss_last_utterance" else "wdrss_chunk_$i"
tts?.speak(chunks[i], queueMode, null, utteranceId)
}
}
private var mediaNotificationManager: com.example.util.TtsMediaNotificationManager? = null
private fun initNotificationManagerIfNeeded() {
if (mediaNotificationManager == null) {
mediaNotificationManager = com.example.util.TtsMediaNotificationManager(
context = app,
onPlay = { resumeSpeech() },
onPause = { pauseSpeech() },
onNext = { nextTtsChunkOrArticle() },
onPrev = { prevTtsChunkOrArticle() },
onStop = { stopSpeech() }
)
}
}
private fun updateMediaNotification() {
val currentArt = _ttsPlaylist.value.find { it.hash == _ttsCurrentArticleHash.value }
?: articles.value.find { it.hash == _ttsCurrentArticleHash.value }
?: _currentReaderArticle.value
if (currentArt != null) {
initNotificationManagerIfNeeded()
mediaNotificationManager?.updateNotification(
article = currentArt,
isSpeaking = _isSpeaking.value,
currentChunkIndex = _ttsCurrentParagraphIndex.value.coerceAtLeast(0),
totalChunks = activeTtsChunks.size.coerceAtLeast(1)
)
}
}
fun resumeSpeech() {
isSpeechPausedByUser = false
_isSpeaking.value = true
speakCurrentChunk()
}
fun pauseSpeech() {
isSpeechPausedByUser = true
_isSpeaking.value = false
tts?.stop()
updateMediaNotification()
}
fun nextTtsChunkOrArticle() {
if (isPlaylistPlaying) {
nextPlaylistArticle()
} else {
val nextIdx = _ttsCurrentParagraphIndex.value + 1
if (nextIdx < activeTtsChunks.size) {
_ttsCurrentParagraphIndex.value = nextIdx
speakCurrentChunk()
}
}
}
fun prevTtsChunkOrArticle() {
if (isPlaylistPlaying) {
prevPlaylistArticle()
} else {
val prevIdx = (_ttsCurrentParagraphIndex.value - 1).coerceAtLeast(0)
_ttsCurrentParagraphIndex.value = prevIdx
speakCurrentChunk()
}
}
fun startTtsForArticle(article: Article, startChunkIndex: Int = 0) {
stopSpeech()
isSpeechPausedByUser = false
isPlaylistPlaying = false
_ttsCurrentArticleHash.value = article.hash
val useTranslation = (_currentReaderArticle.value?.hash == article.hash && _isReaderTranslated.value) ||
(article.showTranslated && !article.translatedTitle.isNullOrBlank())
val effectiveTitle = if (useTranslation && !article.translatedTitle.isNullOrBlank()) article.translatedTitle else article.title
val bodyText = if (useTranslation && !article.translatedContent.isNullOrBlank()) {
article.translatedContent
} else if (useTranslation && !article.translatedDescription.isNullOrBlank() && article.offlineContent.isNullOrBlank()) {
article.translatedDescription
} else {
(article.offlineContent ?: article.description).ifBlank { "" }
}
activeTtsChunks = prepareArticleChunks(effectiveTitle, bodyText, article.aiSummary, ttsExcludedPatterns.value)
_activeTtsChunks.value = activeTtsChunks
if (activeTtsChunks.isEmpty()) {
_statusMessage.value = "No hay contenido para leer"
return
}
val clampedIdx = startChunkIndex.coerceIn(0, activeTtsChunks.lastIndex)
_ttsCurrentParagraphIndex.value = clampedIdx
acquireWakeLock()
if (!isTtsInitialized || tts == null) {
_statusMessage.value = "Iniciando motor de voz TTS..."
initTts {
speakCurrentChunk()
}
} else {
speakCurrentChunk()
}
// Background Readability extraction for all modes (Material, List, Covers, Carousel)
viewModelScope.launch(Dispatchers.IO) {
val hydrated = resolveFullArticle(article)
val needsExtraction = hydrated.offlineContent.isNullOrBlank() ||
hydrated.offlineContent == hydrated.description ||
hydrated.offlineContent!!.length < 250
if (needsExtraction && hydrated.link.isNotBlank()) {
try {
val proxy = prefs.proxyUrl.first()
val html = webDavService.fetchArticleHtmlThroughProxy(proxy, hydrated.link)
if (html.isNotBlank()) {
val extracted = ReadabilityExtractor.extract(html, hydrated.link)
val fullText = extracted.text.ifBlank { hydrated.description }
if (fullText.isNotBlank()) {
db.articleDao().updateOfflineContent(hydrated.hash, fullText)
val updatedArt = hydrated.copy(offlineContent = fullText)
val url = prefs.webdavUrl.first().ifBlank { "http://192.168.1.116/dav/apps/wdrss/" }
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
webDavService.saveFullArticleToOrg(url, user, pass, updatedArt, "articulos.org")
if (_ttsCurrentArticleHash.value == hydrated.hash) {
val newChunks = prepareArticleChunks(hydrated.title, fullText, hydrated.aiSummary, ttsExcludedPatterns.value)
activeTtsChunks = newChunks
_activeTtsChunks.value = newChunks
Log.d("MainViewModel", "TTS chunks updated in background with Readability: ${newChunks.size}")
}
}
}
} catch (e: Exception) {
Log.w("MainViewModel", "Background Readability fetch error during TTS: ${e.message}")
}
} else if (!hydrated.offlineContent.isNullOrBlank()) {
try {
if (_ttsCurrentArticleHash.value == hydrated.hash && article.offlineContent.isNullOrBlank()) {
val newChunks = prepareArticleChunks(effectiveTitle, hydrated.offlineContent, hydrated.aiSummary, ttsExcludedPatterns.value)
activeTtsChunks = newChunks
_activeTtsChunks.value = newChunks
}
val url = prefs.webdavUrl.first().ifBlank { "http://192.168.1.116/dav/apps/wdrss/" }
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
webDavService.saveFullArticleToOrg(url, user, pass, hydrated, "articulos.org")
} catch (_: Exception) {}
}
}
}
fun toggleTtsForArticle(article: Article) {
if (_isSpeaking.value && _ttsCurrentArticleHash.value == article.hash) {
stopSpeech()
_statusMessage.value = "Lectura en voz alta pausada"
return
}
isSpeechPausedByUser = false
startTtsForArticle(article, 0)
}
fun seekTtsToParagraph(article: Article, chunkIndex: Int) {
isSpeechPausedByUser = false
startTtsForArticle(article, chunkIndex)
}
fun addToTtsPlaylist(article: Article) {
val current = _ttsPlaylist.value.filter { it.hash != article.hash }
_ttsPlaylist.value = listOf(article) + current
_statusMessage.value = "Añadido a Lista TTS (Total: ${_ttsPlaylist.value.size})"
viewModelScope.launch(Dispatchers.IO) {
var fullArticle = resolveFullArticle(article)
if (fullArticle != article) {
_ttsPlaylist.value = _ttsPlaylist.value.map {
if (it.hash == fullArticle.hash) fullArticle else it
}
}
if (fullArticle.offlineContent.isNullOrBlank() || fullArticle.offlineContent == fullArticle.description || fullArticle.offlineContent!!.length < 250) {
try {
val proxy = prefs.proxyUrl.first()
val html = webDavService.fetchArticleHtmlThroughProxy(proxy, fullArticle.link)
if (html.isNotBlank()) {
val extracted = ReadabilityExtractor.extract(html, fullArticle.link)
val fullText = extracted.text.ifBlank { fullArticle.description }
if (fullText.isNotBlank()) {
db.articleDao().updateOfflineContent(fullArticle.hash, fullText)
fullArticle = fullArticle.copy(offlineContent = fullText)
_ttsPlaylist.value = _ttsPlaylist.value.map {
if (it.hash == fullArticle.hash) fullArticle else it
}
}
}
} catch (e: Exception) {
Log.w("MainViewModel", "Error extracting full text before saving to articulos.org: ${e.message}")
}
}
val url = prefs.webdavUrl.first().ifBlank { "http://192.168.1.116/dav/apps/wdrss/" }
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
webDavService.saveFullArticleToOrg(url, user, pass, fullArticle, "articulos.org")
}
}
fun playTtsPlaylist() {
val list = _ttsPlaylist.value
showTtsPlaylistScreen.value = true
if (list.isEmpty()) {
_statusMessage.value = "La lista TTS está vacía. Añade artículos primero."
return
}
stopSpeech()
isSpeechPausedByUser = false
isPlaylistPlaying = true
currentPlaylistArticleIndex = 0
currentPlaylistArticleIndexState.value = 0
val modeStr = if (isAiSummariesPlaylistMode.value) "Resúmenes IA" else "Artículos"
_statusMessage.value = "Iniciando lectura de Lista TTS ($modeStr, ${list.size} notas)..."
if (!isTtsInitialized || tts == null) {
initTts {
startPlaylistArticle(0)
}
} else {
startPlaylistArticle(0)
}
}
fun startPlaylistArticle(articleIndex: Int) {
val list = _ttsPlaylist.value
if (articleIndex < 0 || articleIndex >= list.size) return
currentPlaylistArticleIndex = articleIndex
currentPlaylistArticleIndexState.value = articleIndex
val article = list[articleIndex]
_ttsCurrentArticleHash.value = article.hash
val isLast = (articleIndex == list.size - 1) && list.size > 1
if (isAiSummariesPlaylistMode.value) {
val prefix = if (isLast) "Último resumen por IA" else "Resumen ${articleIndex + 1}"
val numberedTitle = "$prefix, ${article.title}"
val summaryText = if (!article.aiSummary.isNullOrBlank()) {
article.aiSummary
} else {
"Este artículo aún no tiene resumen con IA guardado. ${article.description}"
}
activeTtsChunks = prepareArticleChunks(numberedTitle, "", summaryText, ttsExcludedPatterns.value)
} else {
val prefix = if (isLast) "Último artículo" else "Artículo ${articleIndex + 1}"
val numberedTitle = "$prefix, ${article.title}"
val bodyText = (article.offlineContent ?: article.description).ifBlank { "" }
activeTtsChunks = prepareArticleChunks(numberedTitle, bodyText, article.aiSummary, ttsExcludedPatterns.value)
}
_activeTtsChunks.value = activeTtsChunks
_ttsCurrentParagraphIndex.value = 0
acquireWakeLock()
speakCurrentChunk()
}
fun loadOrgCastArticlesFromWebDav() {
viewModelScope.launch(Dispatchers.IO) {
try {
val url = prefs.webdavUrl.first().ifBlank { "http://192.168.1.116/dav/apps/wdrss/" }
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
val articlesFromOrg = webDavService.fetchOrgArticles(url, user, pass, "articulos.org")
val summariesFromOrg = if (isAiSummariesPlaylistMode.value) {
webDavService.fetchOrgArticles(url, user, pass, "resumenes_ia.org")
} else emptyList()
val combined = (articlesFromOrg + summariesFromOrg).distinctBy { it.hash }
if (combined.isNotEmpty()) {
val currentList = _ttsPlaylist.value
val currentHashes = currentList.map { it.hash }.toSet()
val newItems = combined.filter { it.hash !in currentHashes }
val updatedList = newItems + currentList
_ttsPlaylist.value = updatedList
_statusMessage.value = "Cargados ${combined.size} artículos de articulos.org"
}
} catch (e: Exception) {
Log.w("MainViewModel", "Error loading articles from articulos.org: ${e.message}")
}
}
}
fun loadAiSummariesFromOrg() {
viewModelScope.launch(Dispatchers.IO) {
try {
val url = prefs.webdavUrl.first().ifBlank { "http://192.168.1.116/dav/apps/wdrss/" }
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
val summariesFromOrg = webDavService.fetchOrgArticles(url, user, pass, "resumenes_ia.org")
if (summariesFromOrg.isNotEmpty()) {
val currentHashes = _ttsPlaylist.value.map { it.hash }.toSet()
val newEntries = summariesFromOrg.filter { it.hash !in currentHashes }
if (newEntries.isNotEmpty()) {
_ttsPlaylist.value = _ttsPlaylist.value + newEntries
}
}
} catch (e: Exception) {
Log.w("MainViewModel", "Error loading summaries from resumenes_ia.org: ${e.message}")
}
}
}
fun toggleAiSummariesPlaylistMode() {
isAiSummariesPlaylistMode.value = !isAiSummariesPlaylistMode.value
val modeName = if (isAiSummariesPlaylistMode.value) "Modo Resúmenes IA activado" else "Modo Artículos completos activado"
_statusMessage.value = modeName
if (isAiSummariesPlaylistMode.value) {
loadAiSummariesFromOrg()
}
if (isPlaylistPlaying && _ttsPlaylist.value.isNotEmpty()) {
startPlaylistArticle(currentPlaylistArticleIndex)
}
}
fun playPlaylistItem(index: Int) {
val list = _ttsPlaylist.value
if (index < 0 || index >= list.size) return
stopSpeech()
isSpeechPausedByUser = false
isPlaylistPlaying = true
currentPlaylistArticleIndex = index
currentPlaylistArticleIndexState.value = index
if (!isTtsInitialized || tts == null) {
initTts {
startPlaylistArticle(index)
}
} else {
startPlaylistArticle(index)
}
}
fun nextPlaylistArticle() {
val nextIdx = currentPlaylistArticleIndex + 1
if (nextIdx < _ttsPlaylist.value.size) {
playPlaylistItem(nextIdx)
} else {
_statusMessage.value = "Fin de la lista de reproducción"
}
}
fun prevPlaylistArticle() {
val prevIdx = currentPlaylistArticleIndex - 1
if (prevIdx >= 0) {
playPlaylistItem(prevIdx)
} else {
_statusMessage.value = "Primer artículo de la lista"
}
}
fun nextChunk() {
val cur = _ttsCurrentParagraphIndex.value
if (cur < activeTtsChunks.lastIndex) {
isSpeechPausedByUser = false
_ttsCurrentParagraphIndex.value = cur + 1
speakCurrentChunk()
}
}
fun prevChunk() {
val cur = _ttsCurrentParagraphIndex.value
if (cur > 0) {
isSpeechPausedByUser = false
_ttsCurrentParagraphIndex.value = cur - 1
speakCurrentChunk()
}
}
fun cycleTtsSpeed() {
val speeds = listOf(1.0f, 1.3f, 1.5f, 1.75f, 2.0f, 2.25f)
val cur = ttsSpeed.value
val next = speeds.firstOrNull { it > cur + 0.05f } ?: speeds.first()
viewModelScope.launch {
prefs.saveTtsSpeed(next)
tts?.setSpeechRate(next)
_statusMessage.value = "Velocidad TTS: ×$next"
}
}
fun removeFromPlaylist(hash: String) {
val articleToRemove = _ttsPlaylist.value.firstOrNull { it.hash == hash }
val filtered = _ttsPlaylist.value.filter { it.hash != hash }
_ttsPlaylist.value = filtered
if (currentPlaylistArticleIndex >= filtered.size) {
currentPlaylistArticleIndex = (filtered.size - 1).coerceAtLeast(0)
currentPlaylistArticleIndexState.value = currentPlaylistArticleIndex
}
_statusMessage.value = "Nota eliminada de la lista"
// Also delete from WebDAV .org file asynchronously
if (articleToRemove != null) {
viewModelScope.launch(Dispatchers.IO) {
try {
val url = prefs.webdavUrl.first()
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
if (url.isNotBlank()) {
webDavService.removeArticleFromOrg(url, user, pass, articleToRemove, "articulos.org")
if (!articleToRemove.aiSummary.isNullOrBlank()) {
webDavService.removeArticleFromOrg(url, user, pass, articleToRemove, "resumenes_ia.org")
}
}
} catch (e: Exception) {
Log.e("MainViewModel", "Error deleting article from WebDAV .org: ${e.message}")
}
}
}
}
fun clearTtsPlaylist() {
stopSpeech()
_ttsPlaylist.value = emptyList()
currentPlaylistArticleIndex = 0
currentPlaylistArticleIndexState.value = 0
activeTtsChunks = emptyList()
_activeTtsChunks.value = emptyList()
_statusMessage.value = "Lista de reproducción vaciada"
}
fun startCarouselTts(article: Article) {
stopSpeech()
isSpeechPausedByUser = false
isPlaylistPlaying = false
_ttsCurrentArticleHash.value = article.hash
// 1. Immediately begin reading the title and whatever offline text is present
val initialBody = (article.offlineContent ?: article.description).ifBlank { "" }
activeTtsChunks = prepareArticleChunks(article.title, initialBody, article.aiSummary, ttsExcludedPatterns.value)
_activeTtsChunks.value = activeTtsChunks
_ttsCurrentParagraphIndex.value = 0
acquireWakeLock()
if (!isTtsInitialized || tts == null) {
_statusMessage.value = "Iniciando motor de voz TTS..."
initTts {
speakCurrentChunk()
}
} else {
speakCurrentChunk()
}
// 2. Concurrently in background, hydrate/extract full article content using Readability
viewModelScope.launch(Dispatchers.IO) {
var fullArticle = resolveFullArticle(article)
val needsExtraction = fullArticle.offlineContent.isNullOrBlank() ||
fullArticle.offlineContent == fullArticle.description ||
fullArticle.offlineContent!!.length < 250
if (needsExtraction && fullArticle.link.isNotBlank()) {
try {
val proxy = prefs.proxyUrl.first()
val html = webDavService.fetchArticleHtmlThroughProxy(proxy, fullArticle.link)
if (html.isNotBlank()) {
val extracted = ReadabilityExtractor.extract(html, fullArticle.link)
val fullText = extracted.text.ifBlank { fullArticle.description }
if (fullText.isNotBlank()) {
db.articleDao().updateOfflineContent(fullArticle.hash, fullText)
fullArticle = fullArticle.copy(offlineContent = fullText)
if (_ttsCurrentArticleHash.value == fullArticle.hash) {
val newChunks = prepareArticleChunks(fullArticle.title, fullText, fullArticle.aiSummary, ttsExcludedPatterns.value)
activeTtsChunks = newChunks
_activeTtsChunks.value = newChunks
Log.d("MainViewModel", "TTS chunks updated with Readability: ${newChunks.size}")
}
}
}
} catch (e: Exception) {
Log.w("MainViewModel", "Background Readability fetch error: ${e.message}")
}
} else if (!fullArticle.offlineContent.isNullOrBlank() && _ttsCurrentArticleHash.value == fullArticle.hash && article.offlineContent.isNullOrBlank()) {
val newChunks = prepareArticleChunks(fullArticle.title, fullArticle.offlineContent!!, fullArticle.aiSummary, ttsExcludedPatterns.value)
activeTtsChunks = newChunks
_activeTtsChunks.value = newChunks
}
try {
val url = prefs.webdavUrl.first().ifBlank { "http://192.168.1.116/dav/apps/wdrss/" }
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
webDavService.saveFullArticleToOrg(url, user, pass, fullArticle, "articulos.org")
} catch (_: Exception) {}
}
}
fun copyArticleToClipboard(context: Context, article: Article) {
trackKeywordsInBackground(article)
viewModelScope.launch(Dispatchers.IO) {
_statusMessage.value = "Descargando artículo con Readability..."
val hydrated = resolveFullArticle(article)
var fullText = hydrated.offlineContent ?: ""
if (fullText.isBlank() || fullText.length < 250) {
try {
val proxy = prefs.proxyUrl.first()
val html = webDavService.fetchArticleHtmlThroughProxy(proxy, hydrated.link)
if (html.isNotBlank()) {
val extracted = ReadabilityExtractor.extract(html, hydrated.link)
val extractedText = extracted.text.ifBlank { hydrated.description }
if (extractedText.isNotBlank()) {
fullText = extractedText
db.articleDao().updateOfflineContent(hydrated.hash, fullText)
if (_currentReaderArticle.value?.hash == hydrated.hash) {
_currentReaderArticle.value = _currentReaderArticle.value?.copy(offlineContent = fullText)
}
}
}
} catch (e: Exception) {
Log.w("MainViewModel", "Error fetching article text: ${e.message}")
}
}
if (fullText.isBlank()) {
fullText = hydrated.description
}
val fullArticle = hydrated.copy(offlineContent = fullText)
val url = prefs.webdavUrl.first().ifBlank { "http://192.168.1.116/dav/apps/wdrss/" }
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
webDavService.saveFullArticleToOrg(url, user, pass, fullArticle, "articulos.org")
withContext(Dispatchers.Main) {
val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
val clip = android.content.ClipData.newPlainText("Artículo", "${hydrated.title}\n\n$fullText")
clipboard.setPrimaryClip(clip)
_statusMessage.value = "Artículo y título copiados al portapapeles"
android.widget.Toast.makeText(context, "Artículo copiado al portapapeles", android.widget.Toast.LENGTH_SHORT).show()
}
}
}
private fun speakCurrentChunk() {
if (isSpeechPausedByUser) return
val idx = _ttsCurrentParagraphIndex.value
if (idx < 0 || idx >= activeTtsChunks.size) {
_isSpeaking.value = false
_ttsCurrentParagraphIndex.value = -1
mediaNotificationManager?.dismissNotification()
return
}
val chunkText = activeTtsChunks[idx]
_isSpeaking.value = true
acquireWakeLock()
_statusMessage.value = if (idx == 0) "Leyendo título..." else "Leyendo párrafo $idx de ${activeTtsChunks.size - 1}"
updateMediaNotification()
tts?.setSpeechRate(ttsSpeed.value)
val utteranceId = "wdrss_p_${idx}_${System.currentTimeMillis()}"
val params = android.os.Bundle()
val speakResult = tts?.speak(chunkText, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
if (speakResult == TextToSpeech.ERROR) {
Log.e("MainViewModel", "TextToSpeech speak error on chunk $idx")
try {
tts?.language = Locale.getDefault()
tts?.speak(chunkText, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
} catch (e: Exception) {
Log.e("MainViewModel", "Fallback speak failed: ${e.message}")
}
}
}
fun stopSpeech() {
isSpeechPausedByUser = true
isPlaylistPlaying = false
releaseWakeLock()
tts?.stop()
_isSpeaking.value = false
mediaNotificationManager?.dismissNotification()
}
fun generateAiSummary(article: Article, isShort: Boolean = false) {
trackKeywordsInBackground(article)
aiSummaryQueue.add(Pair(article, isShort))
_aiQueueCount.value = aiSummaryQueue.size
_statusMessage.value = "Añadido a cola IA (Pendientes: ${aiSummaryQueue.size})"
startAiQueueProcessorIfNeeded()
}
private fun startAiQueueProcessorIfNeeded() {
if (aiQueueJob?.isActive == true) return
aiQueueJob = viewModelScope.launch(Dispatchers.IO) {
while (aiSummaryQueue.isNotEmpty()) {
val (rawArticle, isShort) = aiSummaryQueue.removeAt(0)
val article = resolveFullArticle(rawArticle)
_aiQueueCount.value = aiSummaryQueue.size
_statusMessage.value = "Generando resumen IA: ${article.title} (Restantes: ${aiSummaryQueue.size})"
_aiTimerSeconds.value = 0
val timerJob = launch {
while (true) {
delay(1000)
_aiTimerSeconds.value++
}
}
try {
val openAiKey = prefs.openaiApiKey.first()
val openAiUrl = prefs.openaiBaseUrl.first()
val openAiModel = prefs.openaiModel.first()
val prompts = prefs.aiPrompts.first()
val activePromptIdx = prefs.activeAiPromptIndex.first()
val basePrompt = prompts.getOrNull(activePromptIdx) ?: com.example.data.local.PreferencesManager.DEFAULT_AI_PROMPT
val activePrompt = if (isShort) "$basePrompt (Hazlo breve en 2 o 3 oraciones clave)." else basePrompt
val textContent = article.offlineContent ?: article.description
if (openAiKey.isNotBlank()) {
val result = openAiService.generateChatSummary(
baseUrl = openAiUrl,
apiKey = openAiKey,
model = openAiModel,
systemPrompt = activePrompt,
articleTitle = article.title,
articleContent = textContent
)
result.onSuccess { summary ->
saveSummaryForArticle(article, summary)
_statusMessage.value = "Resumen generado (${_aiTimerSeconds.value}s)"
DiagnosticLogger.logInfo("MainViewModel", "Resumen IA generado correctamente para '${article.title}'")
}.onFailure { err ->
_statusMessage.value = "Error IA: ${err.message}"
DiagnosticLogger.logError("MainViewModel", "Error al generar resumen IA con OpenAI para '${article.title}': ${err.message}", err)
}
} else {
val key = prefs.geminiApiKey.first()
val result = geminiService.generateSummary(article.title, textContent, isShort, key)
result.onSuccess { summary ->
saveSummaryForArticle(article, summary)
_statusMessage.value = "Resumen IA generado (${_aiTimerSeconds.value}s)"
DiagnosticLogger.logInfo("MainViewModel", "Resumen Gemini generado correctamente para '${article.title}'")
}.onFailure { err ->
_statusMessage.value = "Error IA: ${err.message}"
DiagnosticLogger.logError("MainViewModel", "Error al generar resumen Gemini para '${article.title}': ${err.message}", err)
}
}
} catch (e: Exception) {
_statusMessage.value = "Error IA: ${e.message}"
} finally {
timerJob.cancel()
_aiTimerSeconds.value = 0
}
}
_aiQueueCount.value = 0
}
}
fun saveSummaryForArticle(article: Article, summaryText: String) {
viewModelScope.launch(Dispatchers.IO) {
val now = System.currentTimeMillis()
db.articleDao().updateAiSummaryWithTimestamp(article.hash, summaryText, now)
if (_currentReaderArticle.value?.hash == article.hash) {
_currentReaderArticle.value = _currentReaderArticle.value?.copy(aiSummary = summaryText, timestamp = now)
}
try {
val url = prefs.webdavUrl.first()
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
val updatedArticle = article.copy(aiSummary = summaryText, timestamp = now)
webDavService.appendToSpecialFile(url, user, pass, "Resúmenes_sync.txt", updatedArticle)
webDavService.appendToSpecialFile(url, user, pass, "resumenes_sync.txt", updatedArticle)
webDavService.appendToSpecialFile(url, user, pass, "Resumen_sync.txt", updatedArticle)
// Save to /dav/apps/wdlinks/resumenes_ia.org in Org-mode format
webDavService.saveAiSummaryToOrg(url, user, pass, article, summaryText)
} catch (e: Exception) {
Log.w("MainViewModel", "Error saving summary to server: ${e.message}")
}
}
}
fun generateSshSummary(article: Article) {
viewModelScope.launch(Dispatchers.IO) {
_statusMessage.value = "Generando resumen por SSH..."
try {
val hydrated = resolveFullArticle(article)
val host = prefs.sshHost.first()
val port = prefs.sshPort.first()
val user = prefs.sshUser.first()
val pass = prefs.sshPass.first()
val keyPath = prefs.sshKeyPath.first()
val keyUri = prefs.sshKeyUri.first()
val keyContent = prefs.sshKeyContent.first()
val rawCommand = prefs.sshSummaryCommand.first().ifBlank {
com.example.data.local.PreferencesManager.DEFAULT_SSH_SUMMARY_COMMAND
}
if (host.isBlank()) {
_statusMessage.value = "Configura el Servidor SSH en Ajustes primero"
return@launch
}
val rawArticleText = (hydrated.offlineContent ?: hydrated.description).ifBlank { hydrated.title }
val sanitizedText = rawArticleText
.replace("'", "")
.replace("\"", "")
.replace("`", "")
.replace("\r", " ")
.replace("\n", " ")
.trim()
val commandToRun = rawCommand.replace("\$ARTICULO", sanitizedText)
val showTerminal = prefs.sshShowTerminal.first()
if (showTerminal) {
_isTerminalVisible.value = true
appendSshLog("[SSH] ===== Ejecutando resumen por SSH =====")
appendSshLog("[SSH] $ $commandToRun")
}
val result = sshService.executeSingleCommand(
context = app,
host = host,
port = port,
user = user,
pass = pass,
keyPath = keyPath,
keyUri = keyUri,
keyContent = keyContent,
command = commandToRun
)
result.onSuccess { summaryOutput ->
if (showTerminal) {
appendSshLog(summaryOutput)
appendSshLog("[SSH] ===== Resumen SSH completado con éxito =====")
}
val cleanSummary = summaryOutput.trim()
if (cleanSummary.isNotBlank()) {
saveSummaryForArticle(article, cleanSummary)
_statusMessage.value = "Resumen por SSH generado y guardado"
} else {
_statusMessage.value = "Resumen SSH devolvió respuesta vacía"
}
}.onFailure { err ->
if (showTerminal) {
appendSshLog("[ERROR] Falló el resumen SSH: ${err.message}")
}
_statusMessage.value = "Error SSH: ${err.message}"
DiagnosticLogger.logError("MainViewModel", "Error en ejecución SSH para '${article.title}': ${err.message}", err)
}
} catch (e: Exception) {
_statusMessage.value = "Error al ejecutar resumen SSH: ${e.message}"
DiagnosticLogger.logError("MainViewModel", "Excepción al ejecutar resumen SSH: ${e.message}", e)
}
}
}
fun sendTelegram(article: Article, chatId: String) {
viewModelScope.launch(Dispatchers.IO) {
val token = prefs.telegramToken.first()
val result = telegramService.sendMessage(token, chatId, article)
result.onSuccess {
_statusMessage.value = "Enviado por Telegram"
}.onFailure { err ->
_statusMessage.value = "Error Telegram: ${err.message}"
}
}
}
fun sendNtfy(article: Article, profile: NtfyProfile) {
viewModelScope.launch(Dispatchers.IO) {
val result = ntfyService.sendNotification(profile, article)
result.onSuccess {
_statusMessage.value = "Notificación Ntfy enviada"
}.onFailure { err ->
_statusMessage.value = "Error Ntfy: ${err.message}"
}
}
}
fun batchDeleteOldArticles(days: Int) {
viewModelScope.launch(Dispatchers.IO) {
val cutoff = System.currentTimeMillis() - (days * 24 * 60 * 60 * 1000L)
val deleted = db.articleDao().deleteOlderThan(cutoff)
_statusMessage.value = "Borrados $deleted artículos con más de $days días"
}
}
fun saveWebdavSettings(url: String, user: String, pass: String, proxy: String, ttsStudioUrl: String = "") {
viewModelScope.launch {
prefs.saveWebdavCredentials(url, user, pass)
prefs.saveProxyUrl(proxy)
if (ttsStudioUrl.isNotBlank()) {
prefs.saveTtsStudioUrl(ttsStudioUrl)
}
_statusMessage.value = "Configuración WebDAV guardada"
loadGroups()
syncAll()
}
}
fun saveAllSettings(
webdavUrl: String,
webdavUser: String,
webdavPass: String,
proxyUrl: String,
ttsStudioUrl: String,
autoSyncEnabled: Boolean,
notificationsEnabled: Boolean,
geminiApiKey: String,
telegramToken: String,
telegramUsers: String,
ntfyTopic: String,
openAiUrl: String,
openAiKey: String,
openAiModel: String,
prompts: List<String>,
activePromptIndex: Int,
ttsSpeed: Float,
sshHost: String = "",
sshPort: Int = 22,
sshUser: String = "root",
sshPass: String = "",
sshSummaryCommand: String = "",
sshShowTerminal: Boolean = true,
sshKeyPath: String = ".ssh/id_rsa",
sshKeyUri: String = "",
sshKeyContent: String = "",
sshCommands: List<String> = emptyList(),
libreTranslateUrl: String = com.example.data.local.PreferencesManager.DEFAULT_LIBRETRANSLATE_URL,
libreTranslateApiKey: String = "",
libreTranslateSourceLang: String = com.example.data.local.PreferencesManager.DEFAULT_LIBRETRANSLATE_SOURCE_LANG,
libreTranslateTargetLang: String = com.example.data.local.PreferencesManager.DEFAULT_LIBRETRANSLATE_TARGET_LANG
) {
viewModelScope.launch {
DiagnosticLogger.logInfo("MainViewModel", "Configuración de la aplicación actualizada y guardada por el usuario.")
prefs.saveWebdavCredentials(webdavUrl, webdavUser, webdavPass)
prefs.saveProxyUrl(proxyUrl)
if (ttsStudioUrl.isNotBlank()) {
prefs.saveTtsStudioUrl(ttsStudioUrl)
}
prefs.saveAutoSyncSettings(autoSyncEnabled, 30)
prefs.saveNotificationsEnabled(notificationsEnabled)
prefs.saveGeminiApiKey(geminiApiKey)
prefs.saveTelegramConfig(telegramToken, telegramUsers)
prefs.saveNtfyConfig(ntfyTopic)
prefs.saveOpenAiConfig(openAiUrl, openAiKey, openAiModel)
prefs.saveAiPrompts(prompts, activePromptIndex)
prefs.saveTtsSpeed(ttsSpeed)
prefs.saveLibreTranslateConfig(
url = libreTranslateUrl,
apiKey = libreTranslateApiKey,
sourceLang = libreTranslateSourceLang,
targetLang = libreTranslateTargetLang
)
if (sshHost.isNotBlank() || sshCommands.isNotEmpty() || sshPass.isNotBlank() || sshSummaryCommand.isNotBlank()) {
prefs.saveSshConfig(
host = sshHost,
port = sshPort,
user = sshUser,
pass = sshPass,
summaryCommand = sshSummaryCommand,
showTerminal = sshShowTerminal,
keyPath = sshKeyPath,
keyUri = sshKeyUri,
keyContent = sshKeyContent,
commands = sshCommands
)
}
_statusMessage.value = "Ajustes guardados correctamente"
loadGroups()
syncAll()
}
}
fun saveSshSettings(
host: String,
port: Int,
user: String,
keyPath: String,
keyUri: String,
keyContent: String,
commands: List<String>
) {
viewModelScope.launch {
prefs.saveSshConfig(
host = host,
port = port,
user = user,
keyPath = keyPath,
keyUri = keyUri,
keyContent = keyContent,
commands = commands
)
_statusMessage.value = "Configuración SSH guardada"
}
}
fun clearStatusMessage() {
_statusMessage.value = null
}
fun sendToTtsStudio(article: Article) {
trackKeywordsInBackground(article)
viewModelScope.launch(Dispatchers.IO) {
_statusMessage.value = "Extrayendo contenido completo con Readability..."
var fullArticle = resolveFullArticle(article)
if (fullArticle.offlineContent.isNullOrBlank() || fullArticle.offlineContent == fullArticle.description || fullArticle.offlineContent!!.length < 250) {
try {
val proxy = prefs.proxyUrl.first()
val html = webDavService.fetchArticleHtmlThroughProxy(proxy, fullArticle.link)
if (html.isNotBlank()) {
val extracted = ReadabilityExtractor.extract(html, fullArticle.link)
val fullText = extracted.text.ifBlank { fullArticle.description }
db.articleDao().updateOfflineContent(fullArticle.hash, fullText)
fullArticle = fullArticle.copy(offlineContent = fullText)
}
} catch (e: Exception) {
Log.w("MainViewModel", "Error extracting full text before sending to TTS: ${e.message}")
}
}
_statusMessage.value = "Enviando a TTS Studio..."
val baseWebdav = prefs.webdavUrl.first().ifBlank { "http://192.168.1.116/dav/apps/wdrss/" }
val configuredTts = prefs.ttsStudioUrl.first().ifBlank { "/dav/TTS_Audios/listas/listas.json" }
val ttsUrl = if (configuredTts.startsWith("http://") || configuredTts.startsWith("https://")) {
configuredTts
} else if (configuredTts.startsWith("/")) {
try {
val uri = java.net.URI(baseWebdav)
val origin = "${uri.scheme}://${uri.authority}"
"$origin$configuredTts"
} catch (_: Exception) {
webDavService.buildSafeUrl(baseWebdav, configuredTts.removePrefix("/"))
}
} else {
webDavService.buildSafeUrl(baseWebdav, configuredTts)
}
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
val result = webDavService.sendToTtsStudio(ttsUrl, user, pass, fullArticle)
result.onSuccess {
_statusMessage.value = "Enviado a TTS Studio y articulos.org"
}.onFailure { err ->
_statusMessage.value = "Error TTS Studio: ${err.message}"
}
}
}
fun openWdReadability(context: Context, article: Article) {
viewModelScope.launch {
try {
val baseWebdav = prefs.webdavUrl.first().ifBlank { "http://192.168.1.116/dav/apps/wdrss/" }
val baseUrl = try {
val uri = java.net.URI(baseWebdav)
"${uri.scheme}://${uri.authority}/dav/web/readability/index.html?url="
} catch (_: Exception) {
"http://192.168.1.116/dav/web/readability/index.html?url="
}
val encodedArticleUrl = java.net.URLEncoder.encode(article.link, "UTF-8")
val fullUrl = "$baseUrl$encodedArticleUrl"
val intent = Intent(Intent.ACTION_VIEW, Uri.parse(fullUrl)).apply {
addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
context.startActivity(intent)
_statusMessage.value = "Abriendo en wdReadability"
} catch (e: Exception) {
_statusMessage.value = "Error al abrir wdReadability: ${e.message}"
}
}
}
fun openWdMsgDialog(article: Article) {
wdMsgArticle.value = article
showWdMsgDialog.value = true
}
fun closeWdMsgDialog() {
showWdMsgDialog.value = false
wdMsgArticle.value = null
}
fun sendToWdMsg(article: Article, destination: String, messageText: String) {
viewModelScope.launch(Dispatchers.IO) {
_statusMessage.value = "Enviando a wdmsg..."
try {
val url = prefs.webdavUrl.first().ifBlank { "http://192.168.1.116/dav/apps/wdrss/" }
val user = prefs.webdavUser.first()
val pass = prefs.webdavPass.first()
val chatUrl = webDavService.buildSafeUrl(url, "../../wdmsg/chats/$destination.json")
val currentJson = webDavService.getFileContent(chatUrl, user, pass) ?: ""
val rootObj = if (currentJson.isNotBlank()) {
try { org.json.JSONObject(currentJson) } catch (_: Exception) { org.json.JSONObject() }
} else {
org.json.JSONObject()
}
val messages = rootObj.optJSONArray("messages") ?: org.json.JSONArray().also { rootObj.put("messages", it) }
val now = System.currentTimeMillis()
val msgObj = org.json.JSONObject().apply {
put("id", "msg_$now")
put("timestamp", now)
put("author", "wdrss_user")
put("text", messageText)
put("url", article.link)
put("title", article.title)
}
messages.put(msgObj)
val success = webDavService.putFileContent(chatUrl, user, pass, rootObj.toString(2), "application/json; charset=utf-8")
if (success) {
_statusMessage.value = "Enviado a wdmsg con éxito"
} else {
_statusMessage.value = "Error al subir a wdmsg"
}
} catch (e: Exception) {
_statusMessage.value = "Error wdmsg: ${e.message}"
}
closeWdMsgDialog()
}
}
private fun extractReadableText(html: String): String {
return html
.replace(SCRIPT_TAG_REGEX, "")
.replace(STYLE_TAG_REGEX, "")
.replace(HTML_TAG_REGEX, " ")
.replace("&nbsp;", " ")
.replace("&amp;", "&")
.replace("&lt;", "<")
.replace("&gt;", ">")
.replace("&quot;", "\"")
.replace(WHITESPACE_REGEX, " ")
.trim()
}
companion object {
private val SCRIPT_TAG_REGEX = Regex("<script[^>]*>([\\S\\s]*?)</script>", RegexOption.IGNORE_CASE)
private val STYLE_TAG_REGEX = Regex("<style[^>]*>([\\S\\s]*?)</style>", RegexOption.IGNORE_CASE)
private val HTML_TAG_REGEX = Regex("<[^>]+>")
private val WHITESPACE_REGEX = Regex("\\s+")
private val PARA_SPLIT_REGEX = Regex("\\n{2,}|\n(?=[A-ZÁÉÍÓÚ])|(?<=\\n)")
private val SENTENCE_SPLIT_REGEX = Regex("(?<=[.?!])\\s+")
private val URL_REGEX = Regex("https?://\\S+")
private val ORG_LINK_REGEX = Regex("\\[\\[.*?\\]\\[(.*?)\\]\\]")
private val MD_LINK_REGEX = Regex("\\[(.*?)\\]\\(.*?\\)")
private val LIST_PREFIX_REGEX = Regex("^[-+*•]\\s+")
fun prepareArticleChunks(
title: String,
body: String,
summary: String? = null,
excludedPatterns: List<String> = emptyList(),
blockSize: String = "RECOMMENDED"
): List<String> {
val targetCharLimit = when (blockSize) {
"COMPACT" -> 750
"LARGE" -> 2200
else -> 1500
}
val chunks = mutableListOf<String>()
if (title.isNotBlank()) {
var cleanTitle = if (title.startsWith("Artículo") || title.startsWith("Último artículo")) title else "Título: $title"
for (pat in excludedPatterns) {
if (pat.isNotBlank()) cleanTitle = cleanTitle.replace(pat, " ")
}
chunks.add(WHITESPACE_REGEX.replace(cleanTitle, " ").trim())
}
if (!summary.isNullOrBlank()) {
var cleanSummary = WHITESPACE_REGEX.replace(HTML_TAG_REGEX.replace(summary, " "), " ").trim()
for (pat in excludedPatterns) {
if (pat.isNotBlank()) cleanSummary = cleanSummary.replace(pat, " ")
}
cleanSummary = WHITESPACE_REGEX.replace(cleanSummary, " ").trim()
if (cleanSummary.isNotBlank()) {
chunks.add("Resumen con IA: $cleanSummary")
}
}
if (body.isBlank()) return chunks
val rawParagraphs = body.split(PARA_SPLIT_REGEX)
.asSequence()
.map { it.trim() }
.filter { it.isNotBlank() }
val processedLines = mutableListOf<String>()
for (p in rawParagraphs) {
if (p.length > targetCharLimit) {
val parts = p.split(SENTENCE_SPLIT_REGEX)
var current = ""
for (part in parts) {
if (current.length + part.length > targetCharLimit && current.isNotBlank()) {
processedLines.add(current.trim())
current = part
} else {
current = if (current.isEmpty()) part else "$current $part"
}
}
if (current.isNotBlank()) {
processedLines.add(current.trim())
}
} else {
processedLines.add(p)
}
}
for (line in processedLines) {
var clean = URL_REGEX.replace(line, "")
clean = HTML_TAG_REGEX.replace(clean, " ")
clean = ORG_LINK_REGEX.replace(clean, "$1")
clean = MD_LINK_REGEX.replace(clean, "$1")
clean = LIST_PREFIX_REGEX.replace(clean, "")
for (pat in excludedPatterns) {
if (pat.isNotBlank()) {
clean = clean.replace(pat, " ")
}
}
clean = WHITESPACE_REGEX.replace(clean, " ").trim()
if (clean.length > 3) {
chunks.add(clean)
}
}
return if (chunks.isEmpty() && title.isNotBlank()) listOf("Título: $title") else chunks
}
}
fun appendSshLog(line: String) {
val current = _sshLogs.value
val updated = if (current.size >= 500) {
current.subList(current.size - 499, current.size) + line
} else {
current + line
}
_sshLogs.value = updated
}
fun clearTerminalLogs() {
_sshLogs.value = emptyList()
}
fun closeTerminal() {
_isTerminalVisible.value = false
}
fun openTerminal() {
_isTerminalVisible.value = true
}
fun toggleTerminalExpanded() {
_isTerminalExpanded.value = !_isTerminalExpanded.value
}
fun executeSshSync() {
if (_isSshRunning.value) {
_statusMessage.value = "La sincronización SSH ya está en curso..."
_isTerminalVisible.value = true
return
}
_isTerminalVisible.value = true
appendSshLog("[SSH] ===== Iniciando proceso de Sincronización SSH =====")
viewModelScope.launch(Dispatchers.IO) {
_isSshRunning.value = true
try {
val host = prefs.sshHost.first()
val port = prefs.sshPort.first()
val user = prefs.sshUser.first()
val keyPath = prefs.sshKeyPath.first()
val keyUri = prefs.sshKeyUri.first()
val keyContent = prefs.sshKeyContent.first()
val commands = prefs.sshCommands.first()
val result = sshService.executeCommandsSequentially(
context = app,
host = host,
port = port,
user = user,
keyPath = keyPath,
keyUri = keyUri,
keyContent = keyContent,
commands = commands
) { logLine ->
appendSshLog(logLine)
}
result.onSuccess {
appendSshLog("[SSH] ===== Sincronización SSH finalizada exitosamente =====")
_statusMessage.value = "Sincronización SSH completada"
// After the server script updates feeds, sync local database from WebDAV
syncAll()
}.onFailure { err ->
appendSshLog("[ERROR] Falló la sincronización SSH: ${err.message}")
_statusMessage.value = "Error SSH: ${err.message}"
}
} catch (e: Exception) {
appendSshLog("[ERROR] Error inesperado en SSH: ${e.message}")
_statusMessage.value = "Error SSH: ${e.message}"
} finally {
_isSshRunning.value = false
}
}
}
// Local storage state properties are declared above init to preserve Kotlin initialization order.
fun setLocalSearchQuery(query: String) {
_localSearchQuery.value = query
}
fun setSelectedLocalFolder(folderPath: String?) {
_selectedLocalFolderPath.value = folderPath
if (folderPath != null) {
_localStorageTab.value = LocalStorageTab.TRACKS
}
}
fun setLocalStorageTab(tab: LocalStorageTab) {
_localStorageTab.value = tab
}
fun setLocalMediaFilter(filter: LocalMediaFilter) {
_localMediaFilter.value = filter
}
fun syncLocalStorageIfPermitted() {
val hasPerm = localStorageRepo.hasStorageReadPermission()
_hasLocalStoragePermission.value = hasPerm
if (hasPerm || localStorageRepo.hasAnyPersistedSafFolder()) {
syncLocalStorage(forceFullResync = false)
}
}
fun onLocalStoragePermissionResult(granted: Boolean) {
_hasLocalStoragePermission.value = granted || localStorageRepo.hasStorageReadPermission()
if (_hasLocalStoragePermission.value) {
syncLocalStorage(forceFullResync = false)
} else {
_statusMessage.value = "Permiso denegado. Puedes añadir una carpeta manualmente con SAF."
}
}
fun onSafFolderSelected(uri: Uri?) {
if (uri == null) return
localStorageRepo.persistSafFolderPermission(uri)
syncLocalStorage(forceFullResync = false)
}
fun syncLocalStorage(forceFullResync: Boolean = false) {
if (localStorageSyncJob?.isActive == true) {
if (!forceFullResync) return
localStorageSyncJob?.cancel()
}
localStorageSyncJob = viewModelScope.launch {
localStorageRepo.syncInternalStorage(forceFullResync = forceFullResync)
}
}
fun cancelLocalStorageSync() {
localStorageSyncJob?.cancel()
localStorageSyncJob = null
}
fun openLocalStorageFromGlobalSearch() {
val q = _searchQuery.value
_localSearchQuery.value = q
_selectedLocalFolderPath.value = null
_localStorageTab.value = LocalStorageTab.TRACKS
selectGroup("local_storage", false)
}
fun playOrToggleLocalTrack(track: LocalTrack) {
if (!track.isAudio) {
openLocalFileExternal(app, track)
return
}
val current = _currentPlayingLocalTrack.value
val player = localMediaPlayer
if (current?.path == track.path && player != null) {
try {
if (player.isPlaying) {
player.pause()
_isLocalAudioPlaying.value = false
localPlaybackTickerJob?.cancel()
} else {
player.start()
_isLocalAudioPlaying.value = true
startLocalPlaybackTicker()
}
} catch (e: Exception) {
startFreshLocalTrack(track)
}
return
}
startFreshLocalTrack(track)
}
private fun startFreshLocalTrack(track: LocalTrack) {
localPlaybackTickerJob?.cancel()
try {
localMediaPlayer?.release()
} catch (_: Exception) {}
localMediaPlayer = null
try {
// Pause RSS TTS if active so audio streams never overlap
if (_isSpeaking.value) {
stopSpeech()
}
val player = MediaPlayer()
val uri = Uri.parse(track.uriString)
if (track.uriString.startsWith("content://")) {
player.setDataSource(app, uri)
} else if (File(track.path).exists()) {
player.setDataSource(track.path)
} else {
player.setDataSource(app, uri)
}
player.setOnPreparedListener { mp ->
mp.start()
_currentPlayingLocalTrack.value = track
_isLocalAudioPlaying.value = true
_localAudioDurationMs.value = mp.duration.toLong().coerceAtLeast(track.durationMs)
_localAudioPositionMs.value = 0L
startLocalPlaybackTicker()
}
player.setOnCompletionListener {
_isLocalAudioPlaying.value = false
localPlaybackTickerJob?.cancel()
playNextLocalTrack()
}
player.setOnErrorListener { _, what, extra ->
Log.w("MainViewModel", "MediaPlayer error $what/$extra for ${track.fileName}")
_isLocalAudioPlaying.value = false
_statusMessage.value = "No se pudo reproducir ${track.title}"
true
}
_currentPlayingLocalTrack.value = track
player.prepareAsync()
localMediaPlayer = player
} catch (e: Exception) {
Log.e("MainViewModel", "Error playing local track ${track.path}: ${e.message}", e)
_isLocalAudioPlaying.value = false
_statusMessage.value = "Error abriendo pista: ${e.message}"
}
}
private fun startLocalPlaybackTicker() {
localPlaybackTickerJob?.cancel()
localPlaybackTickerJob = viewModelScope.launch {
while (_isLocalAudioPlaying.value) {
val player = localMediaPlayer ?: break
try {
if (player.isPlaying) {
_localAudioPositionMs.value = player.currentPosition.toLong()
val dur = player.duration.toLong()
if (dur > 0L) _localAudioDurationMs.value = dur
}
} catch (_: Exception) {
break
}
delay(400L)
}
}
}
fun seekLocalAudio(positionMs: Long) {
try {
localMediaPlayer?.seekTo(positionMs.toInt().coerceAtLeast(0))
_localAudioPositionMs.value = positionMs
} catch (_: Exception) {}
}
fun playNextLocalTrack() {
val current = _currentPlayingLocalTrack.value ?: return
val audioTracks = localTracks.value.filter { it.isAudio }
if (audioTracks.isEmpty()) return
val idx = audioTracks.indexOfFirst { it.path == current.path }
val next = if (idx >= 0 && idx + 1 < audioTracks.size) audioTracks[idx + 1] else audioTracks.first()
startFreshLocalTrack(next)
}
fun playPrevLocalTrack() {
val current = _currentPlayingLocalTrack.value ?: return
val audioTracks = localTracks.value.filter { it.isAudio }
if (audioTracks.isEmpty()) return
val idx = audioTracks.indexOfFirst { it.path == current.path }
val prev = if (idx > 0) audioTracks[idx - 1] else audioTracks.last()
startFreshLocalTrack(prev)
}
fun stopLocalAudio() {
localPlaybackTickerJob?.cancel()
try {
localMediaPlayer?.stop()
localMediaPlayer?.release()
} catch (_: Exception) {}
localMediaPlayer = null
_isLocalAudioPlaying.value = false
_currentPlayingLocalTrack.value = null
_localAudioPositionMs.value = 0L
_localAudioDurationMs.value = 0L
}
fun openLocalFileExternal(context: Context, track: LocalTrack) {
try {
val targetUri: Uri = if (track.uriString.startsWith("content://")) {
Uri.parse(track.uriString)
} else {
val file = File(track.path)
FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}
val intent = Intent(Intent.ACTION_VIEW).apply {
setDataAndType(targetUri, track.mimeType.ifBlank { "*/*" })
addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
}
context.startActivity(intent)
} catch (e: Exception) {
_statusMessage.value = "No hay aplicación compatible para abrir ${track.fileName}"
}
}
override fun onCleared() {
super.onCleared()
localPlaybackTickerJob?.cancel()
runCatching { localMediaPlayer?.release() }
localMediaPlayer = null
mediaNotificationManager?.release()
tts?.shutdown()
}
}
