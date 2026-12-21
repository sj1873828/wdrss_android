package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.data.model.TtsEngineEntry
import com.example.data.model.ViewMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "wdrss_settings")

class PreferencesManager(private val context: Context) {

    companion object {
        val KEY_WEBDAV_URL = stringPreferencesKey("webdav_url")
        val KEY_WEBDAV_USER = stringPreferencesKey("webdav_user")
        val KEY_WEBDAV_PASS = stringPreferencesKey("webdav_pass_v2")
        val KEY_PROXY_URL = stringPreferencesKey("proxy_url")
        val KEY_VIEW_MODE = stringPreferencesKey("view_mode")
        val KEY_AUTO_SYNC_ENABLED = booleanPreferencesKey("auto_sync_enabled")
        val KEY_AUTO_SYNC_INTERVAL = intPreferencesKey("auto_sync_interval")
        val KEY_NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val KEY_GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val KEY_TELEGRAM_TOKEN = stringPreferencesKey("telegram_token")
        val KEY_TELEGRAM_USERS = stringPreferencesKey("telegram_users")
        val KEY_NTFY_CONFIG = stringPreferencesKey("ntfy_config")
        val KEY_SPRITZ_WPM = intPreferencesKey("spritz_wpm")
        val KEY_SHOW_ALL = booleanPreferencesKey("show_all_articles")
        val KEY_LAST_SYNC_TIME = stringPreferencesKey("last_sync_time")
        val KEY_TTS_STUDIO_URL = stringPreferencesKey("tts_studio_url")
        val KEY_ARTICLE_FONT_SIZE = intPreferencesKey("article_font_size")
        val KEY_OPENAI_BASE_URL = stringPreferencesKey("openai_base_url")
        val KEY_OPENAI_API_KEY = stringPreferencesKey("openai_api_key")
        val KEY_OPENAI_MODEL = stringPreferencesKey("openai_model")
        val KEY_AI_PROMPTS = stringPreferencesKey("ai_prompts_json")
        val KEY_ACTIVE_AI_PROMPT_INDEX = intPreferencesKey("active_ai_prompt_index")
        val KEY_TTS_SPEED = floatPreferencesKey("tts_speed")
        val KEY_TTS_PITCH = floatPreferencesKey("tts_pitch")
        val KEY_TTS_ENGINE_ID = stringPreferencesKey("tts_engine_id")
        val KEY_TTS_LANGUAGE = stringPreferencesKey("tts_language")
        val KEY_TTS_VOICE = stringPreferencesKey("tts_voice")
        val KEY_TTS_BLOCK_SIZE = stringPreferencesKey("tts_block_size")
        val KEY_TTS_ENGINES_LIST = stringPreferencesKey("tts_engines_list_json")
        val KEY_TTS_EXCLUDED_PATTERNS = stringPreferencesKey("tts_excluded_patterns_json")
        val KEY_DIAGNOSTIC_LOGS_ENABLED = booleanPreferencesKey("diagnostic_logs_enabled")

        // SSH settings keys
        val KEY_SSH_HOST = stringPreferencesKey("ssh_host")
        val KEY_SSH_PORT = intPreferencesKey("ssh_port")
        val KEY_SSH_USER = stringPreferencesKey("ssh_user")
        val KEY_SSH_PASS = stringPreferencesKey("ssh_pass")
        val KEY_SSH_SUMMARY_COMMAND = stringPreferencesKey("ssh_summary_command")
        val KEY_SSH_KEY_PATH = stringPreferencesKey("ssh_key_path")
        val KEY_SSH_KEY_URI = stringPreferencesKey("ssh_key_uri")
        val KEY_SSH_KEY_CONTENT = stringPreferencesKey("ssh_key_content")
        val KEY_SSH_COMMANDS = stringPreferencesKey("ssh_commands_json")
        val KEY_SSH_SHOW_TERMINAL = booleanPreferencesKey("ssh_show_terminal")

        const val DEFAULT_WEBDAV_URL = "http://192.168.1.116/dav/apps/wdrss/"
        const val DEFAULT_WEBDAV_USER = "angel"
        const val DEFAULT_WEBDAV_PASS = ""
        const val DEFAULT_PROXY_URL = "http://192.168.1.116:94/raw?url="
        const val DEFAULT_TTS_STUDIO_URL = "http://192.168.1.116/dav/TTS_Audios/listas/listas.json"
        const val DEFAULT_ARTICLE_FONT_SIZE = 17
        const val DEFAULT_OPENAI_BASE_URL = "https://api.openai.com/v1"
        const val DEFAULT_OPENAI_MODEL = "gpt-4o-mini"
        const val DEFAULT_AI_PROMPT = "Resume este artículo de forma clara, concisa y estructurada en español, destacando los puntos clave y conclusiones principales:"
        const val DEFAULT_TTS_SPEED = 1.0f
        const val DEFAULT_TTS_PITCH = 1.0f
        const val DEFAULT_TTS_LANGUAGE = "es-ES"
        const val DEFAULT_TTS_BLOCK_SIZE = "RECOMMENDED" // "RECOMMENDED", "COMPACT", "LARGE"
        val DEFAULT_EXCLUDED_PATTERNS = listOf("**", "*", "###", "##", "#", "---", "--", "___", "==", ">", "```", "~~~")
        val DEFAULT_TTS_ENGINES = listOf(
            com.example.data.model.TtsEngineEntry(
                id = "default_system",
                name = "Motor del Sistema Android",
                provider = "system",
                isActive = true
            ),
            com.example.data.model.TtsEngineEntry(
                id = "com.google.android.tts",
                name = "Google TTS",
                provider = "google",
                packageName = "com.google.android.tts"
            )
        )

        // LibreTranslate settings keys
        val KEY_LIBRETRANSLATE_URL = stringPreferencesKey("libretranslate_url")
        val KEY_LIBRETRANSLATE_API_KEY = stringPreferencesKey("libretranslate_api_key")
        val KEY_LIBRETRANSLATE_SOURCE_LANG = stringPreferencesKey("libretranslate_source_lang")
        val KEY_LIBRETRANSLATE_TARGET_LANG = stringPreferencesKey("libretranslate_target_lang")

        // SSH defaults
        const val DEFAULT_SSH_HOST = "192.168.1.116"
        const val DEFAULT_SSH_PORT = 22
        const val DEFAULT_SSH_USER = "root"
        const val DEFAULT_SSH_KEY_PATH = ".ssh/id_rsa"
        const val DEFAULT_SSH_COMMAND = "/usr/bin/python /dav/apps/wdrss/sync_wdrss.py /dav/apps/wdrss/ >/dev/null 2>&1"
        const val DEFAULT_SSH_SUMMARY_COMMAND = "docker exec -it duckduckgo-chat-api duckchat --prompt \"\$ARTICULO\" --model gpt-6-luna | tail -n +2"

        // LibreTranslate defaults
        const val DEFAULT_LIBRETRANSLATE_URL = "http://192.168.1.116:5001/"
        const val DEFAULT_LIBRETRANSLATE_SOURCE_LANG = "auto"
        const val DEFAULT_LIBRETRANSLATE_TARGET_LANG = "es"
    }

    val ttsStudioUrl: Flow<String> = context.dataStore.data.map {
        it[KEY_TTS_STUDIO_URL] ?: DEFAULT_TTS_STUDIO_URL
    }

    val webdavUrl: Flow<String> = context.dataStore.data.map {
        it[KEY_WEBDAV_URL] ?: DEFAULT_WEBDAV_URL
    }

    val webdavUser: Flow<String> = context.dataStore.data.map {
        it[KEY_WEBDAV_USER] ?: DEFAULT_WEBDAV_USER
    }

    val webdavPass: Flow<String> = context.dataStore.data.map {
        it[KEY_WEBDAV_PASS] ?: DEFAULT_WEBDAV_PASS
    }

    val proxyUrl: Flow<String> = context.dataStore.data.map {
        it[KEY_PROXY_URL] ?: DEFAULT_PROXY_URL
    }

    val viewMode: Flow<ViewMode> = context.dataStore.data.map {
        val name = it[KEY_VIEW_MODE] ?: ViewMode.MATERIAL.name
        try { ViewMode.valueOf(name) } catch (_: Exception) { ViewMode.MATERIAL }
    }

    val autoSyncEnabled: Flow<Boolean> = context.dataStore.data.map {
        it[KEY_AUTO_SYNC_ENABLED] ?: true
    }

    val autoSyncInterval: Flow<Int> = context.dataStore.data.map {
        it[KEY_AUTO_SYNC_INTERVAL] ?: 30
    }

    val notificationsEnabled: Flow<Boolean> = context.dataStore.data.map {
        it[KEY_NOTIFICATIONS_ENABLED] ?: true
    }

    val geminiApiKey: Flow<String> = context.dataStore.data.map {
        it[KEY_GEMINI_API_KEY] ?: ""
    }

    val telegramToken: Flow<String> = context.dataStore.data.map {
        it[KEY_TELEGRAM_TOKEN] ?: ""
    }

    val telegramUsers: Flow<String> = context.dataStore.data.map {
        it[KEY_TELEGRAM_USERS] ?: ""
    }

    val ntfyConfig: Flow<String> = context.dataStore.data.map {
        it[KEY_NTFY_CONFIG] ?: ""
    }

    val spritzWpm: Flow<Int> = context.dataStore.data.map {
        it[KEY_SPRITZ_WPM] ?: 400
    }

    val showAllArticles: Flow<Boolean> = context.dataStore.data.map {
        it[KEY_SHOW_ALL] ?: false
    }

    val lastSyncTime: Flow<String> = context.dataStore.data.map {
        it[KEY_LAST_SYNC_TIME] ?: ""
    }

    val libreTranslateUrl: Flow<String> = context.dataStore.data.map {
        it[KEY_LIBRETRANSLATE_URL] ?: DEFAULT_LIBRETRANSLATE_URL
    }

    val libreTranslateApiKey: Flow<String> = context.dataStore.data.map {
        it[KEY_LIBRETRANSLATE_API_KEY] ?: ""
    }

    val libreTranslateSourceLang: Flow<String> = context.dataStore.data.map {
        it[KEY_LIBRETRANSLATE_SOURCE_LANG] ?: DEFAULT_LIBRETRANSLATE_SOURCE_LANG
    }

    val libreTranslateTargetLang: Flow<String> = context.dataStore.data.map {
        it[KEY_LIBRETRANSLATE_TARGET_LANG] ?: DEFAULT_LIBRETRANSLATE_TARGET_LANG
    }

    suspend fun saveWebdavCredentials(url: String, user: String, pass: String) {
        context.dataStore.edit {
            it[KEY_WEBDAV_URL] = if (url.endsWith("/")) url else "$url/"
            it[KEY_WEBDAV_USER] = user
            it[KEY_WEBDAV_PASS] = pass
        }
    }

    suspend fun saveProxyUrl(url: String) {
        context.dataStore.edit {
            it[KEY_PROXY_URL] = url
        }
    }

    suspend fun saveViewMode(mode: ViewMode) {
        context.dataStore.edit {
            it[KEY_VIEW_MODE] = mode.name
        }
    }

    suspend fun saveAutoSyncSettings(enabled: Boolean, intervalMinutes: Int) {
        context.dataStore.edit {
            it[KEY_AUTO_SYNC_ENABLED] = enabled
            it[KEY_AUTO_SYNC_INTERVAL] = intervalMinutes
        }
    }

    suspend fun saveNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit {
            it[KEY_NOTIFICATIONS_ENABLED] = enabled
        }
    }

    suspend fun saveGeminiApiKey(key: String) {
        context.dataStore.edit {
            it[KEY_GEMINI_API_KEY] = key
        }
    }

    suspend fun saveTelegramConfig(token: String, users: String) {
        context.dataStore.edit {
            it[KEY_TELEGRAM_TOKEN] = token
            it[KEY_TELEGRAM_USERS] = users
        }
    }

    suspend fun saveNtfyConfig(config: String) {
        context.dataStore.edit {
            it[KEY_NTFY_CONFIG] = config
        }
    }

    suspend fun saveSpritzWpm(wpm: Int) {
        context.dataStore.edit {
            it[KEY_SPRITZ_WPM] = wpm
        }
    }

    suspend fun setShowAllArticles(show: Boolean) {
        context.dataStore.edit {
            it[KEY_SHOW_ALL] = show
        }
    }

    suspend fun saveLastSyncTime(timeStr: String) {
        context.dataStore.edit {
            it[KEY_LAST_SYNC_TIME] = timeStr
        }
    }

    suspend fun saveTtsStudioUrl(url: String) {
        context.dataStore.edit {
            it[KEY_TTS_STUDIO_URL] = url
        }
    }

    suspend fun saveLibreTranslateConfig(
        url: String,
        apiKey: String,
        sourceLang: String = DEFAULT_LIBRETRANSLATE_SOURCE_LANG,
        targetLang: String = DEFAULT_LIBRETRANSLATE_TARGET_LANG
    ) {
        val cleanUrl = url.trim().ifBlank { DEFAULT_LIBRETRANSLATE_URL }
        val normalizedUrl = if (cleanUrl.endsWith("/")) cleanUrl else "$cleanUrl/"
        context.dataStore.edit {
            it[KEY_LIBRETRANSLATE_URL] = normalizedUrl
            it[KEY_LIBRETRANSLATE_API_KEY] = apiKey.trim()
            it[KEY_LIBRETRANSLATE_SOURCE_LANG] = sourceLang.trim().ifBlank { DEFAULT_LIBRETRANSLATE_SOURCE_LANG }
            it[KEY_LIBRETRANSLATE_TARGET_LANG] = targetLang.trim().ifBlank { DEFAULT_LIBRETRANSLATE_TARGET_LANG }
        }
    }

    val articleFontSize: Flow<Int> = context.dataStore.data.map {
        it[KEY_ARTICLE_FONT_SIZE] ?: DEFAULT_ARTICLE_FONT_SIZE
    }

    val openaiBaseUrl: Flow<String> = context.dataStore.data.map {
        it[KEY_OPENAI_BASE_URL] ?: DEFAULT_OPENAI_BASE_URL
    }

    val openaiApiKey: Flow<String> = context.dataStore.data.map {
        it[KEY_OPENAI_API_KEY] ?: ""
    }

    val openaiModel: Flow<String> = context.dataStore.data.map {
        it[KEY_OPENAI_MODEL] ?: DEFAULT_OPENAI_MODEL
    }

    val aiPrompts: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val jsonStr = prefs[KEY_AI_PROMPTS]
        if (jsonStr.isNullOrBlank()) {
            listOf(DEFAULT_AI_PROMPT)
        } else {
            try {
                val array = org.json.JSONArray(jsonStr)
                val list = mutableListOf<String>()
                for (i in 0 until array.length()) {
                    list.add(array.getString(i))
                }
                if (list.isEmpty()) listOf(DEFAULT_AI_PROMPT) else list
            } catch (_: Exception) {
                listOf(DEFAULT_AI_PROMPT)
            }
        }
    }

    val activeAiPromptIndex: Flow<Int> = context.dataStore.data.map {
        it[KEY_ACTIVE_AI_PROMPT_INDEX] ?: 0
    }

    suspend fun saveArticleFontSize(size: Int) {
        context.dataStore.edit {
            it[KEY_ARTICLE_FONT_SIZE] = size.coerceIn(12, 34)
        }
    }

    suspend fun saveOpenAiConfig(baseUrl: String, apiKey: String, model: String) {
        context.dataStore.edit {
            it[KEY_OPENAI_BASE_URL] = baseUrl.trim()
            it[KEY_OPENAI_API_KEY] = apiKey.trim()
            it[KEY_OPENAI_MODEL] = model.trim()
        }
    }

    suspend fun saveAiPrompts(prompts: List<String>, activeIndex: Int) {
        val array = org.json.JSONArray()
        prompts.forEach { array.put(it) }
        context.dataStore.edit {
            it[KEY_AI_PROMPTS] = array.toString()
            it[KEY_ACTIVE_AI_PROMPT_INDEX] = activeIndex.coerceIn(0, (prompts.size - 1).coerceAtLeast(0))
        }
    }

    val diagnosticLogsEnabled: Flow<Boolean> = context.dataStore.data.map {
        it[KEY_DIAGNOSTIC_LOGS_ENABLED] ?: false
    }

    suspend fun saveDiagnosticLogsEnabled(enabled: Boolean) {
        context.dataStore.edit {
            it[KEY_DIAGNOSTIC_LOGS_ENABLED] = enabled
        }
    }

    val ttsSpeed: Flow<Float> = context.dataStore.data.map {
        it[KEY_TTS_SPEED] ?: DEFAULT_TTS_SPEED
    }

    suspend fun saveTtsSpeed(speed: Float) {
        context.dataStore.edit {
            it[KEY_TTS_SPEED] = speed.coerceIn(0.5f, 3.0f)
        }
    }

    val ttsPitch: Flow<Float> = context.dataStore.data.map {
        it[KEY_TTS_PITCH] ?: DEFAULT_TTS_PITCH
    }

    suspend fun saveTtsPitch(pitch: Float) {
        context.dataStore.edit {
            it[KEY_TTS_PITCH] = pitch.coerceIn(0.5f, 2.0f)
        }
    }

    val activeTtsEngineId: Flow<String> = context.dataStore.data.map {
        it[KEY_TTS_ENGINE_ID] ?: "default_system"
    }

    suspend fun saveActiveTtsEngineId(engineId: String) {
        context.dataStore.edit {
            it[KEY_TTS_ENGINE_ID] = engineId
        }
    }

    val ttsLanguage: Flow<String> = context.dataStore.data.map {
        it[KEY_TTS_LANGUAGE] ?: DEFAULT_TTS_LANGUAGE
    }

    suspend fun saveTtsLanguage(lang: String) {
        context.dataStore.edit {
            it[KEY_TTS_LANGUAGE] = lang
        }
    }

    val ttsVoice: Flow<String> = context.dataStore.data.map {
        it[KEY_TTS_VOICE] ?: ""
    }

    suspend fun saveTtsVoice(voice: String) {
        context.dataStore.edit {
            it[KEY_TTS_VOICE] = voice
        }
    }

    val ttsBlockSize: Flow<String> = context.dataStore.data.map {
        it[KEY_TTS_BLOCK_SIZE] ?: DEFAULT_TTS_BLOCK_SIZE
    }

    suspend fun saveTtsBlockSize(size: String) {
        context.dataStore.edit {
            it[KEY_TTS_BLOCK_SIZE] = size
        }
    }

    val ttsExcludedPatterns: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val raw = prefs[KEY_TTS_EXCLUDED_PATTERNS]
        if (raw.isNullOrBlank()) {
            DEFAULT_EXCLUDED_PATTERNS
        } else {
            try {
                val array = org.json.JSONArray(raw)
                val list = mutableListOf<String>()
                for (i in 0 until array.length()) {
                    list.add(array.getString(i))
                }
                if (list.isEmpty()) DEFAULT_EXCLUDED_PATTERNS else list
            } catch (_: Exception) {
                DEFAULT_EXCLUDED_PATTERNS
            }
        }
    }

    suspend fun saveTtsExcludedPatterns(patterns: List<String>) {
        val array = org.json.JSONArray()
        patterns.forEach { if (it.isNotBlank()) array.put(it) }
        context.dataStore.edit {
            it[KEY_TTS_EXCLUDED_PATTERNS] = array.toString()
        }
    }

    val ttsEngines: Flow<List<TtsEngineEntry>> = context.dataStore.data.map { prefs ->
        val raw = prefs[KEY_TTS_ENGINES_LIST]
        val activeId = prefs[KEY_TTS_ENGINE_ID] ?: "default_system"
        if (raw.isNullOrBlank()) {
            listOf(
                TtsEngineEntry(
                    id = "default_system",
                    name = "Motor del Sistema Android",
                    provider = "system",
                    isActive = activeId == "default_system" || activeId.isBlank()
                ),
                TtsEngineEntry(
                    id = "com.google.android.tts",
                    name = "Google TTS",
                    provider = "google",
                    packageName = "com.google.android.tts",
                    isActive = activeId == "com.google.android.tts" || activeId == "google_tts"
                )
            )
        } else {
            try {
                val array = org.json.JSONArray(raw)
                val list = mutableListOf<TtsEngineEntry>()
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val id = obj.optString("id", java.util.UUID.randomUUID().toString())
                    list.add(
                        TtsEngineEntry(
                            id = id,
                            name = obj.optString("name", "Motor TTS"),
                            provider = obj.optString("provider", "system"),
                            baseUrl = obj.optString("baseUrl", ""),
                            apiKey = obj.optString("apiKey", ""),
                            isActive = (id == activeId),
                            packageName = obj.optString("packageName", ""),
                            voice = obj.optString("voice", ""),
                            language = obj.optString("language", "es-ES")
                        )
                    )
                }
                list
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    suspend fun saveTtsEngines(engines: List<TtsEngineEntry>) {
        val array = org.json.JSONArray()
        engines.forEach { e ->
            val obj = org.json.JSONObject().apply {
                put("id", e.id)
                put("name", e.name)
                put("provider", e.provider)
                put("baseUrl", e.baseUrl)
                put("apiKey", e.apiKey)
                put("isActive", e.isActive)
                put("packageName", e.packageName)
                put("voice", e.voice)
                put("language", e.language)
            }
            array.put(obj)
        }
        val active = engines.find { it.isActive }?.id
        context.dataStore.edit {
            it[KEY_TTS_ENGINES_LIST] = array.toString()
            if (active != null) {
                it[KEY_TTS_ENGINE_ID] = active
            }
        }
    }

    suspend fun setActivePromptIndex(index: Int) {
        context.dataStore.edit {
            it[KEY_ACTIVE_AI_PROMPT_INDEX] = index
        }
    }

    val sshHost: Flow<String> = context.dataStore.data.map {
        it[KEY_SSH_HOST] ?: DEFAULT_SSH_HOST
    }

    val sshPort: Flow<Int> = context.dataStore.data.map {
        it[KEY_SSH_PORT] ?: DEFAULT_SSH_PORT
    }

    val sshUser: Flow<String> = context.dataStore.data.map {
        it[KEY_SSH_USER] ?: DEFAULT_SSH_USER
    }

    val sshPass: Flow<String> = context.dataStore.data.map {
        it[KEY_SSH_PASS] ?: ""
    }

    val sshSummaryCommand: Flow<String> = context.dataStore.data.map {
        it[KEY_SSH_SUMMARY_COMMAND] ?: DEFAULT_SSH_SUMMARY_COMMAND
    }

    val sshKeyPath: Flow<String> = context.dataStore.data.map {
        it[KEY_SSH_KEY_PATH] ?: DEFAULT_SSH_KEY_PATH
    }

    val sshKeyUri: Flow<String> = context.dataStore.data.map {
        it[KEY_SSH_KEY_URI] ?: ""
    }

    val sshKeyContent: Flow<String> = context.dataStore.data.map {
        it[KEY_SSH_KEY_CONTENT] ?: ""
    }

    val sshShowTerminal: Flow<Boolean> = context.dataStore.data.map {
        it[KEY_SSH_SHOW_TERMINAL] ?: true
    }

    val sshCommands: Flow<List<String>> = context.dataStore.data.map { prefs ->
        val jsonStr = prefs[KEY_SSH_COMMANDS]
        if (jsonStr.isNullOrBlank()) {
            listOf(DEFAULT_SSH_COMMAND)
        } else {
            try {
                val array = org.json.JSONArray(jsonStr)
                val list = mutableListOf<String>()
                for (i in 0 until array.length()) {
                    val cmd = array.getString(i).trim()
                    if (cmd.isNotEmpty()) list.add(cmd)
                }
                if (list.isEmpty()) listOf(DEFAULT_SSH_COMMAND) else list
            } catch (_: Exception) {
                listOf(DEFAULT_SSH_COMMAND)
            }
        }
    }

    suspend fun saveSshConfig(
        host: String,
        port: Int,
        user: String,
        pass: String = "",
        summaryCommand: String = DEFAULT_SSH_SUMMARY_COMMAND,
        showTerminal: Boolean = true,
        keyPath: String = DEFAULT_SSH_KEY_PATH,
        keyUri: String = "",
        keyContent: String = "",
        commands: List<String> = emptyList()
    ) {
        val array = org.json.JSONArray()
        commands.forEach { if (it.isNotBlank()) array.put(it.trim()) }
        context.dataStore.edit {
            it[KEY_SSH_HOST] = host.trim()
            it[KEY_SSH_PORT] = port.coerceIn(1, 65535)
            it[KEY_SSH_USER] = user.trim().ifEmpty { DEFAULT_SSH_USER }
            it[KEY_SSH_PASS] = pass
            it[KEY_SSH_SUMMARY_COMMAND] = summaryCommand.trim().ifEmpty { DEFAULT_SSH_SUMMARY_COMMAND }
            it[KEY_SSH_SHOW_TERMINAL] = showTerminal
            it[KEY_SSH_KEY_PATH] = keyPath.trim().ifEmpty { DEFAULT_SSH_KEY_PATH }
            it[KEY_SSH_KEY_URI] = keyUri.trim()
            it[KEY_SSH_KEY_CONTENT] = keyContent.trim()
            if (commands.isNotEmpty()) {
                it[KEY_SSH_COMMANDS] = if (array.length() > 0) array.toString() else org.json.JSONArray().put(DEFAULT_SSH_COMMAND).toString()
            }
        }
    }

    suspend fun saveSshCommands(commands: List<String>) {
        val array = org.json.JSONArray()
        commands.forEach { if (it.isNotBlank()) array.put(it.trim()) }
        context.dataStore.edit {
            it[KEY_SSH_COMMANDS] = if (array.length() > 0) array.toString() else org.json.JSONArray().put(DEFAULT_SSH_COMMAND).toString()
        }
    }

    suspend fun exportAllSettingsJson(): String {
        val prefs = context.dataStore.data.first()
        val json = org.json.JSONObject()

        // WebDAV & Proxy
        json.put("webdav_url", prefs[KEY_WEBDAV_URL] ?: DEFAULT_WEBDAV_URL)
        json.put("webdav_user", prefs[KEY_WEBDAV_USER] ?: DEFAULT_WEBDAV_USER)
        json.put("webdav_pass", prefs[KEY_WEBDAV_PASS] ?: DEFAULT_WEBDAV_PASS)
        json.put("proxy_url", prefs[KEY_PROXY_URL] ?: DEFAULT_PROXY_URL)
        json.put("tts_studio_url", prefs[KEY_TTS_STUDIO_URL] ?: DEFAULT_TTS_STUDIO_URL)

        // View Mode & General
        json.put("view_mode", prefs[KEY_VIEW_MODE] ?: ViewMode.MATERIAL.name)
        json.put("auto_sync_enabled", prefs[KEY_AUTO_SYNC_ENABLED] ?: true)
        json.put("auto_sync_interval", prefs[KEY_AUTO_SYNC_INTERVAL] ?: 30)
        json.put("notifications_enabled", prefs[KEY_NOTIFICATIONS_ENABLED] ?: true)
        json.put("article_font_size", prefs[KEY_ARTICLE_FONT_SIZE] ?: DEFAULT_ARTICLE_FONT_SIZE)
        json.put("tts_speed", (prefs[KEY_TTS_SPEED] ?: DEFAULT_TTS_SPEED).toDouble())
        json.put("tts_pitch", (prefs[KEY_TTS_PITCH] ?: DEFAULT_TTS_PITCH).toDouble())
        json.put("tts_engine_id", prefs[KEY_TTS_ENGINE_ID] ?: "default_system")
        json.put("tts_language", prefs[KEY_TTS_LANGUAGE] ?: DEFAULT_TTS_LANGUAGE)
        json.put("tts_voice", prefs[KEY_TTS_VOICE] ?: "")
        json.put("tts_engines_list_json", prefs[KEY_TTS_ENGINES_LIST] ?: "")
        json.put("tts_excluded_patterns_json", prefs[KEY_TTS_EXCLUDED_PATTERNS] ?: "")
        json.put("diagnostic_logs_enabled", prefs[KEY_DIAGNOSTIC_LOGS_ENABLED] ?: false)
        json.put("spritz_wpm", prefs[KEY_SPRITZ_WPM] ?: 400)
        json.put("show_all_articles", prefs[KEY_SHOW_ALL] ?: false)

        // AI & OpenAI
        json.put("gemini_api_key", prefs[KEY_GEMINI_API_KEY] ?: "")
        json.put("openai_base_url", prefs[KEY_OPENAI_BASE_URL] ?: DEFAULT_OPENAI_BASE_URL)
        json.put("openai_api_key", prefs[KEY_OPENAI_API_KEY] ?: "")
        json.put("openai_model", prefs[KEY_OPENAI_MODEL] ?: DEFAULT_OPENAI_MODEL)
        json.put("ai_prompts_json", prefs[KEY_AI_PROMPTS] ?: "[\"$DEFAULT_AI_PROMPT\"]")
        json.put("active_ai_prompt_index", prefs[KEY_ACTIVE_AI_PROMPT_INDEX] ?: 0)

        // Messaging (Telegram & Ntfy)
        json.put("telegram_token", prefs[KEY_TELEGRAM_TOKEN] ?: "")
        json.put("telegram_users", prefs[KEY_TELEGRAM_USERS] ?: "")
        json.put("ntfy_config", prefs[KEY_NTFY_CONFIG] ?: "")

        // SSH settings
        json.put("ssh_host", prefs[KEY_SSH_HOST] ?: DEFAULT_SSH_HOST)
        json.put("ssh_port", prefs[KEY_SSH_PORT] ?: DEFAULT_SSH_PORT)
        json.put("ssh_user", prefs[KEY_SSH_USER] ?: DEFAULT_SSH_USER)
        json.put("ssh_pass", prefs[KEY_SSH_PASS] ?: "")
        json.put("ssh_summary_command", prefs[KEY_SSH_SUMMARY_COMMAND] ?: DEFAULT_SSH_SUMMARY_COMMAND)
        json.put("ssh_show_terminal", prefs[KEY_SSH_SHOW_TERMINAL] ?: true)
        json.put("ssh_key_path", prefs[KEY_SSH_KEY_PATH] ?: DEFAULT_SSH_KEY_PATH)
        json.put("ssh_key_uri", prefs[KEY_SSH_KEY_URI] ?: "")
        json.put("ssh_key_content", prefs[KEY_SSH_KEY_CONTENT] ?: "")
        json.put("ssh_commands_json", prefs[KEY_SSH_COMMANDS] ?: "[\"$DEFAULT_SSH_COMMAND\"]")

        // LibreTranslate settings
        json.put("libretranslate_url", prefs[KEY_LIBRETRANSLATE_URL] ?: DEFAULT_LIBRETRANSLATE_URL)
        json.put("libretranslate_api_key", prefs[KEY_LIBRETRANSLATE_API_KEY] ?: "")
        json.put("libretranslate_source_lang", prefs[KEY_LIBRETRANSLATE_SOURCE_LANG] ?: DEFAULT_LIBRETRANSLATE_SOURCE_LANG)
        json.put("libretranslate_target_lang", prefs[KEY_LIBRETRANSLATE_TARGET_LANG] ?: DEFAULT_LIBRETRANSLATE_TARGET_LANG)

        return json.toString(2)
    }

    suspend fun importAllSettingsJson(jsonStr: String): Result<Unit> {
        return try {
            val trimmed = jsonStr.trim()
            if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) {
                return Result.failure(IllegalArgumentException("El texto no es un objeto JSON válido."))
            }
            val json = org.json.JSONObject(trimmed)

            // Validate that it looks like our app's configuration (at least some known keys)
            val hasKnownKeys = json.has("webdav_url") || json.has("proxy_url") || json.has("openai_base_url") ||
                    json.has("ssh_host") || json.has("gemini_api_key") || json.has("tts_speed") ||
                    json.has("libretranslate_url")
            if (!hasKnownKeys) {
                return Result.failure(IllegalArgumentException("El JSON no tiene una estructura compatible con los parámetros de la aplicación."))
            }

            context.dataStore.edit { prefs ->
                if (json.has("webdav_url")) prefs[KEY_WEBDAV_URL] = json.getString("webdav_url")
                if (json.has("webdav_user")) prefs[KEY_WEBDAV_USER] = json.getString("webdav_user")
                if (json.has("webdav_pass")) prefs[KEY_WEBDAV_PASS] = json.getString("webdav_pass")
                if (json.has("proxy_url")) prefs[KEY_PROXY_URL] = json.getString("proxy_url")
                if (json.has("tts_studio_url")) prefs[KEY_TTS_STUDIO_URL] = json.getString("tts_studio_url")

                if (json.has("view_mode")) prefs[KEY_VIEW_MODE] = json.getString("view_mode")
                if (json.has("auto_sync_enabled")) prefs[KEY_AUTO_SYNC_ENABLED] = json.getBoolean("auto_sync_enabled")
                if (json.has("auto_sync_interval")) prefs[KEY_AUTO_SYNC_INTERVAL] = json.getInt("auto_sync_interval")
                if (json.has("notifications_enabled")) prefs[KEY_NOTIFICATIONS_ENABLED] = json.getBoolean("notifications_enabled")
                if (json.has("article_font_size")) prefs[KEY_ARTICLE_FONT_SIZE] = json.getInt("article_font_size")
                if (json.has("tts_speed")) prefs[KEY_TTS_SPEED] = json.getDouble("tts_speed").toFloat()
                if (json.has("tts_pitch")) prefs[KEY_TTS_PITCH] = json.getDouble("tts_pitch").toFloat()
                if (json.has("tts_engine_id")) prefs[KEY_TTS_ENGINE_ID] = json.getString("tts_engine_id")
                if (json.has("tts_language")) prefs[KEY_TTS_LANGUAGE] = json.getString("tts_language")
                if (json.has("tts_voice")) prefs[KEY_TTS_VOICE] = json.getString("tts_voice")
                if (json.has("tts_engines_list_json")) prefs[KEY_TTS_ENGINES_LIST] = json.getString("tts_engines_list_json")
                if (json.has("tts_excluded_patterns_json")) prefs[KEY_TTS_EXCLUDED_PATTERNS] = json.getString("tts_excluded_patterns_json")
                if (json.has("diagnostic_logs_enabled")) prefs[KEY_DIAGNOSTIC_LOGS_ENABLED] = json.getBoolean("diagnostic_logs_enabled")
                if (json.has("spritz_wpm")) prefs[KEY_SPRITZ_WPM] = json.getInt("spritz_wpm")
                if (json.has("show_all_articles")) prefs[KEY_SHOW_ALL] = json.getBoolean("show_all_articles")

                if (json.has("gemini_api_key")) prefs[KEY_GEMINI_API_KEY] = json.getString("gemini_api_key")
                if (json.has("openai_base_url")) prefs[KEY_OPENAI_BASE_URL] = json.getString("openai_base_url")
                if (json.has("openai_api_key")) prefs[KEY_OPENAI_API_KEY] = json.getString("openai_api_key")
                if (json.has("openai_model")) prefs[KEY_OPENAI_MODEL] = json.getString("openai_model")
                if (json.has("ai_prompts_json")) prefs[KEY_AI_PROMPTS] = json.getString("ai_prompts_json")
                if (json.has("active_ai_prompt_index")) prefs[KEY_ACTIVE_AI_PROMPT_INDEX] = json.getInt("active_ai_prompt_index")

                if (json.has("telegram_token")) prefs[KEY_TELEGRAM_TOKEN] = json.getString("telegram_token")
                if (json.has("telegram_users")) prefs[KEY_TELEGRAM_USERS] = json.getString("telegram_users")
                if (json.has("ntfy_config")) prefs[KEY_NTFY_CONFIG] = json.getString("ntfy_config")

                if (json.has("ssh_host")) prefs[KEY_SSH_HOST] = json.getString("ssh_host")
                if (json.has("ssh_port")) prefs[KEY_SSH_PORT] = json.getInt("ssh_port")
                if (json.has("ssh_user")) prefs[KEY_SSH_USER] = json.getString("ssh_user")
                if (json.has("ssh_pass")) prefs[KEY_SSH_PASS] = json.getString("ssh_pass")
                if (json.has("ssh_summary_command")) prefs[KEY_SSH_SUMMARY_COMMAND] = json.getString("ssh_summary_command")
                if (json.has("ssh_show_terminal")) prefs[KEY_SSH_SHOW_TERMINAL] = json.getBoolean("ssh_show_terminal")
                if (json.has("ssh_key_path")) prefs[KEY_SSH_KEY_PATH] = json.getString("ssh_key_path")
                if (json.has("ssh_key_uri")) prefs[KEY_SSH_KEY_URI] = json.getString("ssh_key_uri")
                if (json.has("ssh_key_content")) prefs[KEY_SSH_KEY_CONTENT] = json.getString("ssh_key_content")
                if (json.has("ssh_commands_json")) prefs[KEY_SSH_COMMANDS] = json.getString("ssh_commands_json")

                if (json.has("libretranslate_url")) prefs[KEY_LIBRETRANSLATE_URL] = json.getString("libretranslate_url")
                if (json.has("libretranslate_api_key")) prefs[KEY_LIBRETRANSLATE_API_KEY] = json.getString("libretranslate_api_key")
                if (json.has("libretranslate_source_lang")) prefs[KEY_LIBRETRANSLATE_SOURCE_LANG] = json.getString("libretranslate_source_lang")
                if (json.has("libretranslate_target_lang")) prefs[KEY_LIBRETRANSLATE_TARGET_LANG] = json.getString("libretranslate_target_lang")
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
