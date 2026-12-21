package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import android.content.Intent
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import com.example.data.remote.LibreTranslateLanguage
import com.example.data.remote.LibreTranslateService
import com.example.ui.viewmodel.MainViewModel
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.PreferencesManager
import com.example.data.remote.OpenAiCompatibleService
import com.example.ui.theme.DarkCardBorder
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WdAccentBlue
import com.example.ui.theme.WdAccentYellow
import com.example.ui.theme.WdRed
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun SettingsDialog(
    prefs: PreferencesManager,
    openAiService: OpenAiCompatibleService? = null,
    libreTranslateService: LibreTranslateService? = null,
    viewModel: MainViewModel? = null,
    onDismiss: () -> Unit,
    onSaveAll: (
        url: String,
        user: String,
        pass: String,
        proxy: String,
        ttsStudioUrl: String,
        autoSync: Boolean,
        notifs: Boolean,
        gemini: String,
        tgToken: String,
        tgUsers: String,
        ntfyTopic: String,
        openAiUrl: String,
        openAiKey: String,
        openAiModel: String,
        prompts: List<String>,
        activePromptIndex: Int,
        ttsSpeed: Float,
        sshHost: String,
        sshPort: Int,
        sshUser: String,
        sshPass: String,
        sshSummaryCommand: String,
        sshShowTerminal: Boolean,
        sshKeyPath: String,
        sshKeyUri: String,
        sshKeyContent: String,
        sshCommands: List<String>,
        libreTranslateUrl: String,
        libreTranslateApiKey: String,
        libreTranslateSourceLang: String,
        libreTranslateTargetLang: String
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var webdavUrl by remember { mutableStateOf("") }
    var webdavUser by remember { mutableStateOf("") }
    var webdavPass by remember { mutableStateOf("") }
    var proxyUrl by remember { mutableStateOf("") }
    var ttsStudioUrl by remember { mutableStateOf("") }
    var showTtsEnginesDialog by remember { mutableStateOf(false) }
    var autoSyncEnabled by remember { mutableStateOf(true) }
    var notificationsEnabled by remember { mutableStateOf(true) }
    var geminiApiKey by remember { mutableStateOf("") }
    var telegramToken by remember { mutableStateOf("") }
    var telegramUsers by remember { mutableStateOf("") }
    var ntfyTopic by remember { mutableStateOf("") }

    // SSH state
    var sshHost by remember { mutableStateOf("") }
    var sshPortText by remember { mutableStateOf("22") }
    var sshUser by remember { mutableStateOf("root") }
    var sshPass by remember { mutableStateOf("") }
    var sshSummaryCommand by remember { mutableStateOf(PreferencesManager.DEFAULT_SSH_SUMMARY_COMMAND) }
    var sshShowTerminal by remember { mutableStateOf(true) }
    var sshKeyPath by remember { mutableStateOf(".ssh/id_rsa") }
    var sshKeyUri by remember { mutableStateOf("") }
    var sshKeyContent by remember { mutableStateOf("") }
    var showKeyContentEditor by remember { mutableStateOf(false) }
    var sshCommandsList by remember { mutableStateOf<List<String>>(listOf(PreferencesManager.DEFAULT_SSH_COMMAND)) }
    var newSshCommandInput by remember { mutableStateOf("") }

    val keyPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            sshKeyUri = uri.toString()
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {}
            val docName = try {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (cursor.moveToFirst() && nameIndex >= 0) cursor.getString(nameIndex) else null
                }
            } catch (_: Exception) { null }
            if (!docName.isNullOrBlank()) {
                sshKeyPath = docName
            }
        }
    }

    // OpenAI Provider & Prompts states
    var openAiBaseUrl by remember { mutableStateOf("") }
    var openAiApiKey by remember { mutableStateOf("") }
    var openAiModel by remember { mutableStateOf("") }
    var showApiKey by remember { mutableStateOf(false) }

    var isSearchingModels by remember { mutableStateOf(false) }
    var availableModels by remember { mutableStateOf<List<String>>(emptyList()) }
    var showModelDropdown by remember { mutableStateOf(false) }
    var modelSearchMessage by remember { mutableStateOf<String?>(null) }
    var modelSearchIsError by remember { mutableStateOf(false) }

    var promptsList by remember { mutableStateOf<List<String>>(emptyList()) }
    var activePromptIndex by remember { mutableIntStateOf(0) }
    var newPromptInput by remember { mutableStateOf("") }
    var ttsSpeedValue by remember { mutableStateOf(1.0f) }

    var testPromptInput by remember { mutableStateOf("") }
    var testAiResponse by remember { mutableStateOf("") }
    var isTestingAi by remember { mutableStateOf(false) }

    // LibreTranslate states
    var libreTranslateUrl by remember { mutableStateOf(PreferencesManager.DEFAULT_LIBRETRANSLATE_URL) }
    var libreTranslateApiKey by remember { mutableStateOf("") }
    var showLibreTranslateApiKey by remember { mutableStateOf(false) }
    var libreTranslateSourceLang by remember { mutableStateOf(PreferencesManager.DEFAULT_LIBRETRANSLATE_SOURCE_LANG) }
    var libreTranslateTargetLang by remember { mutableStateOf(PreferencesManager.DEFAULT_LIBRETRANSLATE_TARGET_LANG) }
    var availableTranslateLanguages by remember { mutableStateOf(LibreTranslateService.COMMON_LANGUAGES) }
    var showSourceLangDropdown by remember { mutableStateOf(false) }
    var showTargetLangDropdown by remember { mutableStateOf(false) }
    var isLoadingTranslateLanguages by remember { mutableStateOf(false) }
    var isTestingLibreTranslate by remember { mutableStateOf(false) }
    var libreTranslateTestResult by remember { mutableStateOf<String?>(null) }
    var libreTranslateTestIsError by remember { mutableStateOf(false) }

    // JSON Import/Export states
    var showImportDialog by remember { mutableStateOf(false) }
    var importJsonText by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        webdavUrl = prefs.webdavUrl.first()
        webdavUser = prefs.webdavUser.first()
        webdavPass = prefs.webdavPass.first()
        proxyUrl = prefs.proxyUrl.first()
        ttsStudioUrl = prefs.ttsStudioUrl.first()
        autoSyncEnabled = prefs.autoSyncEnabled.first()
        notificationsEnabled = prefs.notificationsEnabled.first()
        geminiApiKey = prefs.geminiApiKey.first()
        telegramToken = prefs.telegramToken.first()
        telegramUsers = prefs.telegramUsers.first()
        ntfyTopic = prefs.ntfyConfig.first()

        openAiBaseUrl = prefs.openaiBaseUrl.first()
        openAiApiKey = prefs.openaiApiKey.first()
        openAiModel = prefs.openaiModel.first()
        ttsSpeedValue = prefs.ttsSpeed.first()

        val savedPrompts = prefs.aiPrompts.first()
        promptsList = if (savedPrompts.isEmpty()) listOf(PreferencesManager.DEFAULT_AI_PROMPT) else savedPrompts
        activePromptIndex = prefs.activeAiPromptIndex.first().coerceIn(0, (promptsList.size - 1).coerceAtLeast(0))

        sshHost = prefs.sshHost.first()
        sshPortText = prefs.sshPort.first().toString()
        sshUser = prefs.sshUser.first()
        sshPass = prefs.sshPass.first()
        sshSummaryCommand = prefs.sshSummaryCommand.first()
        sshShowTerminal = prefs.sshShowTerminal.first()
        sshKeyPath = prefs.sshKeyPath.first()
        sshKeyUri = prefs.sshKeyUri.first()
        sshKeyContent = prefs.sshKeyContent.first()
        val savedCommands = prefs.sshCommands.first()
        sshCommandsList = if (savedCommands.isEmpty()) listOf(PreferencesManager.DEFAULT_SSH_COMMAND) else savedCommands

        libreTranslateUrl = prefs.libreTranslateUrl.first()
        libreTranslateApiKey = prefs.libreTranslateApiKey.first()
        libreTranslateSourceLang = prefs.libreTranslateSourceLang.first()
        libreTranslateTargetLang = prefs.libreTranslateTargetLang.first()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(DarkCardBorder)),
            modifier = modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 680.dp)
                .padding(vertical = 12.dp)
                .testTag("settings_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Ajustes de la Aplicación",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(16.dp))

                // SECTION 1: PROVEEDOR DE IA CON API OPENAI
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurfaceVariant),
                    border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(WdAccentYellow)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Psychology, contentDescription = null, tint = WdAccentYellow, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text("Proveedor de IA (API OpenAI)", color = WdAccentYellow, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                Text("OpenAI, OpenRouter, Groq, Ollama, DeepSeek, etc.", color = TextSecondary, fontSize = 11.sp)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // URL del proveedor
                        Text("URL del proveedor de IA (API OpenAI):", color = TextSecondary, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = openAiBaseUrl,
                            onValueChange = { openAiBaseUrl = it },
                            singleLine = true,
                            placeholder = { Text("https://api.openai.com/v1") },
                            colors = textFieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("setting_openai_url")
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Token / Clave API
                        Text("Token / API Key:", color = TextSecondary, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = openAiApiKey,
                            onValueChange = { openAiApiKey = it },
                            singleLine = true,
                            placeholder = { Text("sk-...") },
                            visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showApiKey = !showApiKey }) {
                                    Icon(
                                        imageVector = if (showApiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Mostrar/Ocultar clave",
                                        tint = TextSecondary
                                    )
                                }
                            },
                            colors = textFieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("setting_openai_key")
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Botón Buscador de Modelos y Selector
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    if (openAiService == null) {
                                        Toast.makeText(context, "Servicio de IA no disponible", Toast.LENGTH_SHORT).show()
                                        return@Button
                                    }
                                    if (openAiBaseUrl.isBlank()) {
                                        modelSearchMessage = "Introduce la URL del proveedor primero"
                                        modelSearchIsError = true
                                        return@Button
                                    }
                                    isSearchingModels = true
                                    modelSearchMessage = null
                                    coroutineScope.launch {
                                        val result = openAiService.fetchModels(openAiBaseUrl, openAiApiKey)
                                        isSearchingModels = false
                                        result.onSuccess { models ->
                                            availableModels = models
                                            modelSearchIsError = false
                                            if (models.isNotEmpty()) {
                                                modelSearchMessage = "¡${models.size} modelos encontrados! Elige uno."
                                                showModelDropdown = true
                                            } else {
                                                modelSearchMessage = "No se encontraron modelos disponibles."
                                            }
                                        }.onFailure { err ->
                                            modelSearchIsError = true
                                            modelSearchMessage = "Error: ${err.message}"
                                        }
                                    }
                                },
                                enabled = !isSearchingModels,
                                colors = ButtonDefaults.buttonColors(containerColor = WdAccentBlue),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.testTag("search_models_button")
                            ) {
                                if (isSearchingModels) {
                                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Buscando...", color = Color.White, fontSize = 13.sp)
                                } else {
                                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Buscador", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            if (availableModels.isNotEmpty()) {
                                Box {
                                    Button(
                                        onClick = { showModelDropdown = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2C3E50)),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text("Seleccionar (${availableModels.size})", fontSize = 12.sp, color = Color.White)
                                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                    }
                                    DropdownMenu(
                                        expanded = showModelDropdown,
                                        onDismissRequest = { showModelDropdown = false },
                                        modifier = Modifier.heightIn(max = 280.dp)
                                    ) {
                                        availableModels.forEach { m ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = m,
                                                        color = if (m == openAiModel) WdAccentBlue else TextPrimary,
                                                        fontWeight = if (m == openAiModel) FontWeight.Bold else FontWeight.Normal
                                                    )
                                                },
                                                onClick = {
                                                    openAiModel = m
                                                    showModelDropdown = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (modelSearchMessage != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = modelSearchMessage!!,
                                color = if (modelSearchIsError) WdRed else WdAccentBlue,
                                fontSize = 12.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Modelo Seleccionado
                        Text("Modelo de IA a utilizar:", color = TextSecondary, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = openAiModel,
                            onValueChange = { openAiModel = it },
                            singleLine = true,
                            placeholder = { Text("gpt-4o-mini") },
                            colors = textFieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("setting_openai_model")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // SECTION 2: GESTIÓN DE PROMPTS PARA RESÚMENES
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurfaceVariant),
                    border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(DarkCardBorder)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Prompts para Resúmenes con IA",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Selecciona con el botón cuál será el prompt por defecto para los resúmenes, o reordena con las flechas:",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Lista de prompts existentes
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            promptsList.forEachIndexed { index, promptText ->
                                val isSelected = index == activePromptIndex
                                Card(
                                    shape = RoundedCornerShape(8.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isSelected) Color(0xFF1E3A5F) else Color(0xFF262628)
                                    ),
                                    border = CardDefaults.outlinedCardBorder().copy(
                                        brush = androidx.compose.ui.graphics.SolidColor(if (isSelected) WdAccentBlue else DarkCardBorder)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            // Radio / Activo button
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .clickable { activePromptIndex = index }
                                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                                    contentDescription = "Seleccionar",
                                                    tint = if (isSelected) WdAccentBlue else TextSecondary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = if (isSelected) "Por defecto (Activo)" else "Establecer por defecto",
                                                    color = if (isSelected) WdAccentBlue else TextSecondary,
                                                    fontSize = 12.sp,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                                )
                                            }

                                            Spacer(modifier = Modifier.weight(1f))

                                            // Mover arriba
                                            IconButton(
                                                onClick = {
                                                    if (index > 0) {
                                                        val list = promptsList.toMutableList()
                                                        val item = list.removeAt(index)
                                                        list.add(index - 1, item)
                                                        promptsList = list
                                                        if (activePromptIndex == index) activePromptIndex = index - 1
                                                        else if (activePromptIndex == index - 1) activePromptIndex = index
                                                    }
                                                },
                                                enabled = index > 0,
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.ArrowUpward,
                                                    contentDescription = "Subir",
                                                    tint = if (index > 0) TextPrimary else TextSecondary.copy(alpha = 0.3f),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }

                                            // Mover abajo
                                            IconButton(
                                                onClick = {
                                                    if (index < promptsList.size - 1) {
                                                        val list = promptsList.toMutableList()
                                                        val item = list.removeAt(index)
                                                        list.add(index + 1, item)
                                                        promptsList = list
                                                        if (activePromptIndex == index) activePromptIndex = index + 1
                                                        else if (activePromptIndex == index + 1) activePromptIndex = index
                                                    }
                                                },
                                                enabled = index < promptsList.size - 1,
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.ArrowDownward,
                                                    contentDescription = "Bajar",
                                                    tint = if (index < promptsList.size - 1) TextPrimary else TextSecondary.copy(alpha = 0.3f),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }

                                            // Eliminar (solo si hay más de 1 prompt)
                                            if (promptsList.size > 1) {
                                                IconButton(
                                                    onClick = {
                                                        val list = promptsList.toMutableList()
                                                        list.removeAt(index)
                                                        promptsList = list
                                                        if (activePromptIndex >= promptsList.size) {
                                                            activePromptIndex = (promptsList.size - 1).coerceAtLeast(0)
                                                        }
                                                    },
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = WdRed, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = promptText,
                                            color = TextPrimary,
                                            fontSize = 13.sp,
                                            lineHeight = 18.sp
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Agregar nuevo prompt
                        Text("Añadir nuevo prompt personalizado:", color = TextSecondary, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = newPromptInput,
                                onValueChange = { newPromptInput = it },
                                placeholder = { Text("Escribe aquí tu prompt...") },
                                colors = textFieldColors(),
                                minLines = 2,
                                maxLines = 3,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    val trimmed = newPromptInput.trim()
                                    if (trimmed.isNotBlank()) {
                                        promptsList = promptsList + trimmed
                                        newPromptInput = ""
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = WdAccentBlue),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Añadir", fontSize = 12.sp)
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = DarkCardBorder)
                        Spacer(modifier = Modifier.height(10.dp))

                        // Test IA Connection input and response
                        Text("Probar conexión con IA (Enviar mensaje):", color = WdAccentYellow, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = testPromptInput,
                            onValueChange = { testPromptInput = it },
                            placeholder = { Text("Escribe un mensaje para probar la IA...") },
                            colors = textFieldColors(),
                            minLines = 2,
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth().testTag("test_ai_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                if (openAiService == null) {
                                    testAiResponse = "Servicio de IA no disponible"
                                    return@Button
                                }
                                if (openAiBaseUrl.isBlank()) {
                                    testAiResponse = "Introduce la URL del proveedor de IA"
                                    return@Button
                                }
                                isTestingAi = true
                                testAiResponse = "Enviando mensaje de prueba..."
                                coroutineScope.launch {
                                    val result = openAiService.generateChatSummary(
                                        baseUrl = openAiBaseUrl,
                                        apiKey = openAiApiKey,
                                        model = openAiModel,
                                        systemPrompt = "Eres un asistente útil y directo.",
                                        articleTitle = "Mensaje de Prueba",
                                        articleContent = testPromptInput.ifBlank { "Hola, confirma que la conexión funciona correctamente." }
                                    )
                                    isTestingAi = false
                                    result.onSuccess { resp ->
                                        testAiResponse = resp
                                    }.onFailure { err ->
                                        testAiResponse = "Error: ${err.message}"
                                    }
                                }
                            },
                            enabled = !isTestingAi,
                            colors = ButtonDefaults.buttonColors(containerColor = WdAccentBlue),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth().testTag("test_ai_button")
                        ) {
                            if (isTestingAi) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Probando conexión...", color = Color.White)
                            } else {
                                Text("Enviar Mensaje de Prueba", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }

                        if (testAiResponse.isNotBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Card(
                                shape = RoundedCornerShape(8.dp),
                                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text("Respuesta de la IA:", color = WdAccentYellow, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(testAiResponse, color = TextPrimary, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // SECTION: LIBRETRANSLATE
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurfaceVariant),
                    border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(WdAccentBlue)),
                    modifier = Modifier.fillMaxWidth().testTag("libretranslate_settings_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Translate, contentDescription = null, tint = WdAccentBlue, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text("LibreTranslate (Traducción)", color = WdAccentBlue, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                Text("Traduce grupos con prefijo de idioma (ej: _en_sync.txt) y artículos", color = TextSecondary, fontSize = 11.sp)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text("URL de LibreTranslate:", color = TextSecondary, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = libreTranslateUrl,
                            onValueChange = { libreTranslateUrl = it },
                            singleLine = true,
                            placeholder = { Text(PreferencesManager.DEFAULT_LIBRETRANSLATE_URL) },
                            colors = textFieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("setting_libretranslate_url")
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text("API Key (Opcional):", color = TextSecondary, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = libreTranslateApiKey,
                            onValueChange = { libreTranslateApiKey = it },
                            singleLine = true,
                            placeholder = { Text("Opcional si tu servidor LibreTranslate la requiere") },
                            visualTransformation = if (showLibreTranslateApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showLibreTranslateApiKey = !showLibreTranslateApiKey }) {
                                    Icon(
                                        imageVector = if (showLibreTranslateApiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Mostrar/Ocultar clave LibreTranslate",
                                        tint = TextSecondary
                                    )
                                }
                            },
                            colors = textFieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("setting_libretranslate_api_key")
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Selectores de idioma origen y destino
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Idioma de origen (auto por defecto)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Idioma origen:", color = TextSecondary, fontSize = 12.sp)
                                Spacer(modifier = Modifier.height(4.dp))
                                val sourceLabel = availableTranslateLanguages
                                    .firstOrNull { it.code.equals(libreTranslateSourceLang, ignoreCase = true) }
                                    ?.name ?: libreTranslateSourceLang
                                Box {
                                    Button(
                                        onClick = { showSourceLangDropdown = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = DarkSurface),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, DarkCardBorder),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth().testTag("setting_libretranslate_source_lang")
                                    ) {
                                        Text(
                                            text = sourceLabel,
                                            color = TextPrimary,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(Icons.Default.ArrowDropDown, contentDescription = "Seleccionar idioma de origen", tint = TextSecondary)
                                    }
                                    DropdownMenu(
                                        expanded = showSourceLangDropdown,
                                        onDismissRequest = { showSourceLangDropdown = false },
                                        modifier = Modifier.heightIn(max = 260.dp)
                                    ) {
                                        availableTranslateLanguages.forEach { lang ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = lang.name,
                                                        color = if (lang.code.equals(libreTranslateSourceLang, ignoreCase = true)) WdAccentBlue else TextPrimary,
                                                        fontWeight = if (lang.code.equals(libreTranslateSourceLang, ignoreCase = true)) FontWeight.Bold else FontWeight.Normal
                                                    )
                                                },
                                                onClick = {
                                                    libreTranslateSourceLang = lang.code
                                                    showSourceLangDropdown = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            // Idioma destino ("es" por defecto)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Idioma destino:", color = TextSecondary, fontSize = 12.sp)
                                Spacer(modifier = Modifier.height(4.dp))
                                val targetLanguages = availableTranslateLanguages.filter { !it.code.equals("auto", ignoreCase = true) }
                                val targetLabel = targetLanguages
                                    .firstOrNull { it.code.equals(libreTranslateTargetLang, ignoreCase = true) }
                                    ?.name ?: libreTranslateTargetLang
                                Box {
                                    Button(
                                        onClick = { showTargetLangDropdown = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = DarkSurface),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, DarkCardBorder),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth().testTag("setting_libretranslate_target_lang")
                                    ) {
                                        Text(
                                            text = targetLabel,
                                            color = TextPrimary,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(Icons.Default.ArrowDropDown, contentDescription = "Seleccionar idioma de destino", tint = TextSecondary)
                                    }
                                    DropdownMenu(
                                        expanded = showTargetLangDropdown,
                                        onDismissRequest = { showTargetLangDropdown = false },
                                        modifier = Modifier.heightIn(max = 260.dp)
                                    ) {
                                        targetLanguages.forEach { lang ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = lang.name,
                                                        color = if (lang.code.equals(libreTranslateTargetLang, ignoreCase = true)) WdAccentBlue else TextPrimary,
                                                        fontWeight = if (lang.code.equals(libreTranslateTargetLang, ignoreCase = true)) FontWeight.Bold else FontWeight.Normal
                                                    )
                                                },
                                                onClick = {
                                                    libreTranslateTargetLang = lang.code
                                                    showTargetLangDropdown = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (libreTranslateService == null) {
                                        libreTranslateTestResult = "Servicio LibreTranslate no disponible"
                                        libreTranslateTestIsError = true
                                        return@Button
                                    }
                                    isLoadingTranslateLanguages = true
                                    libreTranslateTestResult = null
                                    coroutineScope.launch {
                                        val res = libreTranslateService.fetchLanguages(libreTranslateUrl)
                                        isLoadingTranslateLanguages = false
                                        res.onSuccess { serverLangs ->
                                            val autoOpt = LibreTranslateLanguage("auto", "Auto (Detectar idioma)")
                                            val merged = listOf(autoOpt) + serverLangs.filter { !it.code.equals("auto", ignoreCase = true) }
                                            if (merged.size > 1) {
                                                availableTranslateLanguages = merged
                                                libreTranslateTestResult = "${serverLangs.size} idiomas cargados desde el servidor."
                                                libreTranslateTestIsError = false
                                            } else {
                                                libreTranslateTestResult = "El servidor no devolvió idiomas."
                                                libreTranslateTestIsError = true
                                            }
                                        }.onFailure { err ->
                                            libreTranslateTestResult = "Error obteniendo idiomas: ${err.message}"
                                            libreTranslateTestIsError = true
                                        }
                                    }
                                },
                                enabled = !isLoadingTranslateLanguages,
                                colors = ButtonDefaults.buttonColors(containerColor = DarkSurface),
                                border = androidx.compose.foundation.BorderStroke(1.dp, WdAccentBlue),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f).testTag("refresh_translate_languages_button")
                            ) {
                                if (isLoadingTranslateLanguages) {
                                    CircularProgressIndicator(color = WdAccentBlue, modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.Refresh, contentDescription = null, tint = WdAccentBlue, modifier = Modifier.size(16.dp))
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Idiomas", color = WdAccentBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = {
                                    if (libreTranslateService == null) {
                                        libreTranslateTestResult = "Servicio LibreTranslate no disponible"
                                        libreTranslateTestIsError = true
                                        return@Button
                                    }
                                    isTestingLibreTranslate = true
                                    libreTranslateTestResult = null
                                    coroutineScope.launch {
                                        val res = libreTranslateService.translate(
                                            baseUrl = libreTranslateUrl,
                                            text = "Hello world",
                                            source = libreTranslateSourceLang,
                                            target = libreTranslateTargetLang,
                                            apiKey = libreTranslateApiKey
                                        )
                                        isTestingLibreTranslate = false
                                        res.onSuccess { translated ->
                                            libreTranslateTestResult = "Prueba OK ($libreTranslateSourceLang -> $libreTranslateTargetLang): \"$translated\""
                                            libreTranslateTestIsError = false
                                        }.onFailure { err ->
                                            libreTranslateTestResult = "Error: ${err.message}"
                                            libreTranslateTestIsError = true
                                        }
                                    }
                                },
                                enabled = !isTestingLibreTranslate,
                                colors = ButtonDefaults.buttonColors(containerColor = WdAccentBlue),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f).testTag("test_libretranslate_button")
                            ) {
                                if (isTestingLibreTranslate) {
                                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Probando...", color = Color.White, fontSize = 12.sp)
                                } else {
                                    Icon(Icons.Default.Translate, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Probar", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        if (!libreTranslateTestResult.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = libreTranslateTestResult!!,
                                color = if (libreTranslateTestIsError) WdRed else WdAccentBlue,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = DarkCardBorder)
                Spacer(modifier = Modifier.height(14.dp))

                // SECTION 3: WEBDAV Y PROXY
                Text("Servidor WebDAV y Rutas:", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(10.dp))

                Text("URL Servidor WebDAV:", color = TextSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = webdavUrl,
                    onValueChange = { webdavUrl = it },
                    singleLine = true,
                    placeholder = { Text("http://192.168.1.116/dav/apps/wdrss/") },
                    colors = textFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("setting_webdav_url")
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Usuario:", color = TextSecondary, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = webdavUser,
                            onValueChange = { webdavUser = it },
                            singleLine = true,
                            colors = textFieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("setting_webdav_user")
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Contraseña:", color = TextSecondary, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = webdavPass,
                            onValueChange = { webdavPass = it },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            colors = textFieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("setting_webdav_pass")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text("Ruta Proxy All Origins / Readability:", color = TextSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = proxyUrl,
                    onValueChange = { proxyUrl = it },
                    singleLine = true,
                    placeholder = { Text("https://api.allorigins.win/raw?url=") },
                    colors = textFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("setting_proxy_url")
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = proxyUrl.contains("allorigins"),
                        onClick = { proxyUrl = "https://api.allorigins.win/raw?url=" },
                        label = { Text("AllOrigins", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = WdAccentBlue.copy(alpha = 0.2f),
                            selectedLabelColor = WdAccentBlue
                        )
                    )
                    FilterChip(
                        selected = proxyUrl.contains("192.168.1.116"),
                        onClick = { proxyUrl = "http://192.168.1.116:94/raw?url=" },
                        label = { Text("Local 94", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = WdAccentBlue.copy(alpha = 0.2f),
                            selectedLabelColor = WdAccentBlue
                        )
                    )
                    FilterChip(
                        selected = proxyUrl.contains("corsproxy"),
                        onClick = { proxyUrl = "https://corsproxy.io/?" },
                        label = { Text("CORS", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = WdAccentBlue.copy(alpha = 0.2f),
                            selectedLabelColor = WdAccentBlue
                        )
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text("Ruta archivo Listas TTS Studio (listas.json):", color = TextSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = ttsStudioUrl,
                    onValueChange = { ttsStudioUrl = it },
                    singleLine = true,
                    placeholder = { Text("/dav/TTS_Audios/listas/listas.json") },
                    colors = textFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("setting_tts_studio_url")
                )

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = DarkCardBorder)
                Spacer(modifier = Modifier.height(14.dp))

                // TTS Speed Slider
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Velocidad de Lectura TTS:", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = String.format(java.util.Locale.US, "%.1fx", ttsSpeedValue),
                            color = WdAccentBlue,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Slider(
                        value = ttsSpeedValue,
                        onValueChange = { ttsSpeedValue = it },
                        valueRange = 0.5f..2.5f,
                        steps = 7,
                        modifier = Modifier.fillMaxWidth().testTag("setting_tts_speed_slider")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Button to open "Ajustes de Motores y voz TTS"
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkSurfaceVariant),
                        border = androidx.compose.foundation.BorderStroke(1.dp, WdAccentBlue.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showTtsEnginesDialog = true }
                            .testTag("open_tts_engines_settings_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = WdAccentBlue,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Ajustes de Motores y voz TTS",
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Motores instalados, tonos, voces y exclusiones",
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                tint = WdAccentBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = DarkCardBorder)
                Spacer(modifier = Modifier.height(14.dp))

                // SECTION: CONEXIÓN SSH Y SERVIDOR
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurfaceVariant),
                    border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(WdAccentBlue)),
                    modifier = Modifier.fillMaxWidth().testTag("ssh_settings_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Terminal, contentDescription = null, tint = WdAccentBlue, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text("Conexión SSH y Servidor", color = WdAccentBlue, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                Text("Configuración de servidor y comandos de sincronización", color = TextSecondary, fontSize = 11.sp)
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Servidor SSH
                        Text("Servidor SSH (URL o dirección del servidor):", color = TextSecondary, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = sshHost,
                            onValueChange = { sshHost = it },
                            singleLine = true,
                            placeholder = { Text("192.168.1.116") },
                            colors = textFieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("setting_ssh_host")
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Puerto, Usuario y Contraseña
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Puerto:", color = TextSecondary, fontSize = 12.sp)
                                Spacer(modifier = Modifier.height(4.dp))
                                OutlinedTextField(
                                    value = sshPortText,
                                    onValueChange = { sshPortText = it.filter { ch -> ch.isDigit() } },
                                    singleLine = true,
                                    placeholder = { Text("22") },
                                    colors = textFieldColors(),
                                    modifier = Modifier.fillMaxWidth().testTag("setting_ssh_port")
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Usuario:", color = TextSecondary, fontSize = 12.sp)
                                Spacer(modifier = Modifier.height(4.dp))
                                OutlinedTextField(
                                    value = sshUser,
                                    onValueChange = { sshUser = it },
                                    singleLine = true,
                                    placeholder = { Text("root") },
                                    colors = textFieldColors(),
                                    modifier = Modifier.fillMaxWidth().testTag("setting_ssh_user")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Contraseña SSH (opcional si usa id_rsa)
                        Text("Contraseña SSH (Opcional si usas id_rsa):", color = TextSecondary, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = sshPass,
                            onValueChange = { sshPass = it },
                            singleLine = true,
                            placeholder = { Text("Contraseña SSH del servidor") },
                            visualTransformation = PasswordVisualTransformation(),
                            colors = textFieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("setting_ssh_pass")
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Comando para Resumen por SSH
                        Text("Comando para Resumen por SSH (\$ARTICULO):", color = WdAccentYellow, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = sshSummaryCommand,
                            onValueChange = { sshSummaryCommand = it },
                            minLines = 2,
                            maxLines = 4,
                            colors = textFieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("setting_ssh_summary_command")
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Por defecto: docker exec -it duckduckgo-chat-api duckchat --prompt \"\$ARTICULO\" --model gpt-6-luna | tail -n +2",
                            color = TextSecondary,
                            fontSize = 10.5.sp
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Checkbox terminal
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { sshShowTerminal = !sshShowTerminal }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            androidx.compose.material3.Checkbox(
                                checked = sshShowTerminal,
                                onCheckedChange = { sshShowTerminal = it },
                                colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = WdAccentBlue)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text("Terminal", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text("Mostrar el comando ejecutado y la terminal a pie de pantalla", color = TextSecondary, fontSize = 11.sp)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Clave privada id_rsa selector
                        Text("Archivo de clave privada id_rsa:", color = TextSecondary, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = sshKeyPath,
                                onValueChange = { sshKeyPath = it },
                                singleLine = true,
                                placeholder = { Text(".ssh/id_rsa") },
                                colors = textFieldColors(),
                                modifier = Modifier.weight(1f).testTag("setting_ssh_key_path")
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = { keyPickerLauncher.launch(arrayOf("*/*")) },
                                colors = ButtonDefaults.buttonColors(containerColor = WdAccentBlue),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.testTag("setting_ssh_pick_key_button")
                            ) {
                                Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Examinar", fontSize = 12.sp)
                            }
                        }
                        Text(
                            text = "Se busca por defecto en la carpeta .ssh de la raíz del almacenamiento interno",
                            color = TextSecondary.copy(alpha = 0.8f),
                            fontSize = 10.5.sp,
                            modifier = Modifier.padding(top = 4.dp, start = 2.dp)
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // Optional text editor for id_rsa
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showKeyContentEditor = !showKeyContentEditor },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (showKeyContentEditor) Icons.Default.ArrowDropDown else Icons.Default.ArrowDownward,
                                contentDescription = null,
                                tint = WdAccentBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (showKeyContentEditor) "Ocultar editor de texto de id_rsa" else "Pegar clave id_rsa en texto (Opcional)",
                                color = WdAccentBlue,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (showKeyContentEditor) {
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = sshKeyContent,
                                onValueChange = { sshKeyContent = it },
                                placeholder = { Text("-----BEGIN OPENSSH PRIVATE KEY-----\n...") },
                                colors = textFieldColors(),
                                minLines = 3,
                                maxLines = 6,
                                modifier = Modifier.fillMaxWidth().testTag("setting_ssh_key_content")
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = DarkCardBorder)
                        Spacer(modifier = Modifier.height(12.dp))

                        // Comandos a ejecutar en el servidor
                        Column {
                            Text("Comandos a ejecutar en el servidor:", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text("Se ejecutarán secuencialmente uno tras otro al finalizar cada uno", color = TextSecondary, fontSize = 11.sp)
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Lista de comandos configurados
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            sshCommandsList.forEachIndexed { index, cmdText ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF0F1520))
                                        .border(1.dp, DarkCardBorder, RoundedCornerShape(8.dp))
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${index + 1}.",
                                        color = WdAccentYellow,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                    OutlinedTextField(
                                        value = cmdText,
                                        onValueChange = { newText ->
                                            val updated = sshCommandsList.toMutableList()
                                            updated[index] = newText
                                            sshCommandsList = updated
                                        },
                                        colors = textFieldColors(),
                                        singleLine = false,
                                        maxLines = 3,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Column {
                                        if (index > 0) {
                                            IconButton(
                                                onClick = {
                                                    val updated = sshCommandsList.toMutableList()
                                                    val item = updated.removeAt(index)
                                                    updated.add(index - 1, item)
                                                    sshCommandsList = updated
                                                },
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Icon(Icons.Default.ArrowUpward, contentDescription = "Subir", tint = TextSecondary, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        if (index < sshCommandsList.size - 1) {
                                            IconButton(
                                                onClick = {
                                                    val updated = sshCommandsList.toMutableList()
                                                    val item = updated.removeAt(index)
                                                    updated.add(index + 1, item)
                                                    sshCommandsList = updated
                                                },
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Icon(Icons.Default.ArrowDownward, contentDescription = "Bajar", tint = TextSecondary, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                    if (sshCommandsList.size > 1) {
                                        IconButton(
                                            onClick = {
                                                val updated = sshCommandsList.toMutableList()
                                                updated.removeAt(index)
                                                sshCommandsList = updated
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = WdRed, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Agregar comando adicional
                        Text("Añadir comando adicional:", color = TextSecondary, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newSshCommandInput,
                                onValueChange = { newSshCommandInput = it },
                                placeholder = { Text("Ej: /usr/bin/python ...") },
                                colors = textFieldColors(),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    val trimmed = newSshCommandInput.trim()
                                    if (trimmed.isNotBlank()) {
                                        sshCommandsList = sshCommandsList + trimmed
                                        newSshCommandInput = ""
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = WdAccentBlue),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Añadir", fontSize = 12.sp)
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(
                            onClick = {
                                sshCommandsList = listOf(PreferencesManager.DEFAULT_SSH_COMMAND)
                            }
                        ) {
                            Text("Restaurar comando por defecto (sync_wdrss.py)", color = TextSecondary, fontSize = 11.5.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = DarkCardBorder)
                Spacer(modifier = Modifier.height(14.dp))

                // SECTION 4: SINCRONIZACIÓN Y NOTIFICACIONES
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Sincronización en segundo plano", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Bajo consumo de batería", color = TextSecondary, fontSize = 11.sp)
                    }
                    Switch(
                        checked = autoSyncEnabled,
                        onCheckedChange = { autoSyncEnabled = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = WdAccentBlue)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Notificaciones de nuevos feeds", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Avisa al recibir artículos nuevos", color = TextSecondary, fontSize = 11.sp)
                    }
                    Switch(
                        checked = notificationsEnabled,
                        onCheckedChange = { notificationsEnabled = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = WdAccentBlue)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = DarkCardBorder)
                Spacer(modifier = Modifier.height(14.dp))

                // SECTION 5: OTRAS CLAVES (GEMINI, TELEGRAM)
                Text("Otras Integraciones:", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(10.dp))

                Text("Clave API Gemini (Opcional):", color = TextSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = geminiApiKey,
                    onValueChange = { geminiApiKey = it },
                    singleLine = true,
                    placeholder = { Text("Clave Gemini alternativa") },
                    visualTransformation = PasswordVisualTransformation(),
                    colors = textFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text("Telegram Bot Token:", color = TextSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = telegramToken,
                    onValueChange = { telegramToken = it },
                    singleLine = true,
                    placeholder = { Text("123456:ABC-DEF...") },
                    colors = textFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text("Telegram Chat IDs (Nombre,ID por línea):", color = TextSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = telegramUsers,
                    onValueChange = { telegramUsers = it },
                    minLines = 2,
                    maxLines = 3,
                    placeholder = { Text("Juan,123456789") },
                    colors = textFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(20.dp))

                // REGISTROS Y DIAGNÓSTICO (LOGS)
                val isLogsEnabled by if (viewModel != null) viewModel.diagnosticLogsEnabled.collectAsState() else remember { mutableStateOf(false) }
                var showClearLogsConfirmDialog by remember { mutableStateOf(false) }
                var logFileSizeText by remember { mutableStateOf(viewModel?.getDiagnosticLogsFileSize() ?: "0 B") }

                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurfaceVariant),
                    border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(if (isLogsEnabled) WdAccentBlue else DarkCardBorder)),
                    modifier = Modifier.fillMaxWidth().testTag("diagnostic_logs_settings_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.BugReport,
                                    contentDescription = null,
                                    tint = if (isLogsEnabled) WdAccentBlue else TextSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Registros de Diagnóstico (Logs)",
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        text = if (isLogsEnabled) "Logs HABILITADOS (Tamaño: $logFileSizeText)" else "Logs DESHABILITADOS (Tamaño: $logFileSizeText)",
                                        color = if (isLogsEnabled) WdAccentBlue else TextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Switch(
                                checked = isLogsEnabled,
                                onCheckedChange = { enabled ->
                                    viewModel?.setDiagnosticLogsEnabled(enabled)
                                    logFileSizeText = viewModel?.getDiagnosticLogsFileSize() ?: "0 B"
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = WdAccentBlue,
                                    uncheckedThumbColor = TextSecondary,
                                    uncheckedTrackColor = DarkSurface
                                ),
                                modifier = Modifier.testTag("enable_diagnostic_logs_switch")
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = if (isLogsEnabled) {
                                "La aplicación registrará de forma privada eventos, errores capturados y excepciones no controladas. Límite máximo: 150 KB (se purgan registros antiguos)."
                            } else {
                                "Los registros están deshabilitados. No se escribirá ninguna actividad. Al activarlos se continuará guardando registros de forma segura."
                            },
                            color = TextSecondary,
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Copiar logs button
                            Button(
                                onClick = {
                                    val logs = viewModel?.getDiagnosticLogsText() ?: ""
                                    if (logs.isBlank() || logs == "No hay registros guardados.") {
                                        Toast.makeText(context, "No hay logs registrados para copiar.", Toast.LENGTH_SHORT).show()
                                    } else {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        val clip = ClipData.newPlainText("Logs_de_Diagnostico_WdRSS", logs)
                                        clipboard.setPrimaryClip(clip)
                                        Toast.makeText(
                                            context,
                                            "Logs copiados al portapapeles (${logs.length} caracteres)",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = WdAccentBlue),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("copy_logs_button")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copiar logs", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }

                            // Borrar logs button
                            Button(
                                onClick = {
                                    showClearLogsConfirmDialog = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = DarkSurface),
                                border = androidx.compose.foundation.BorderStroke(1.dp, WdRed),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("clear_logs_button")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, tint = WdRed, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Borrar logs", color = WdRed, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }

                // DIÁLOGO DE CONFIRMACIÓN PARA BORRAR LOGS
                if (showClearLogsConfirmDialog) {
                    AlertDialog(
                        onDismissRequest = { showClearLogsConfirmDialog = false },
                        title = {
                            Text("¿Borrar registros de diagnóstico?", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        },
                        text = {
                            Text(
                                "Se eliminará el archivo local de logs. Los eventos y excepciones registradas hasta el momento se perderán definitivamente.",
                                color = TextSecondary,
                                fontSize = 13.sp
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    showClearLogsConfirmDialog = false
                                    val success = viewModel?.clearDiagnosticLogs() ?: false
                                    logFileSizeText = viewModel?.getDiagnosticLogsFileSize() ?: "0 B"
                                    if (success) {
                                        Toast.makeText(context, "Registros de diagnóstico borrados.", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "No había registros para borrar.", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = WdRed)
                            ) {
                                Text("Borrar", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showClearLogsConfirmDialog = false }) {
                                Text("Cancelar", color = TextSecondary)
                            }
                        },
                        containerColor = DarkSurface,
                        titleContentColor = TextPrimary,
                        textContentColor = TextSecondary
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // GESTIÓN DE PARÁMETROS (JSON)
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurfaceVariant),
                    border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(DarkCardBorder)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Parámetros de la Aplicación",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Exporta o importa la configuración completa (servidor, proxies, IA, SSH y selectores) en formato JSON.",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    coroutineScope.launch {
                                        try {
                                            val jsonString = prefs.exportAllSettingsJson()
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            val clip = ClipData.newPlainText("Configuracion_wdrss.json", jsonString)
                                            clipboard.setPrimaryClip(clip)
                                            Toast.makeText(context, "Parámetros exportados y copiados al portapapeles en formato JSON", Toast.LENGTH_LONG).show()
                                        } catch (e: Exception) {
                                            Toast.makeText(context, "Error al exportar: ${e.message}", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = WdAccentBlue),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("export_json_button")
                            ) {
                                Icon(Icons.Default.FileUpload, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Exportar JSON", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }

                            Button(
                                onClick = {
                                    importJsonText = ""
                                    importError = null
                                    showImportDialog = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = DarkSurface),
                                border = androidx.compose.foundation.BorderStroke(1.dp, WdAccentBlue),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("import_json_button")
                            ) {
                                Icon(Icons.Default.FileDownload, contentDescription = null, tint = WdAccentBlue, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Importar JSON", color = WdAccentBlue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }

                // DIÁLOGO PARA IMPORTAR JSON
                if (showImportDialog) {
                    Dialog(
                        onDismissRequest = { showImportDialog = false },
                        properties = DialogProperties(usePlatformDefaultWidth = false)
                    ) {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = DarkSurface),
                            border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(DarkCardBorder)),
                            modifier = Modifier
                                .fillMaxWidth(0.95f)
                                .padding(16.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .padding(18.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.FileDownload, contentDescription = null, tint = WdAccentBlue, modifier = Modifier.size(22.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Importar Parámetros JSON", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Pega aquí el contenido JSON con los parámetros de la aplicación. Se validará su estructura antes de aplicarlos.",
                                    color = TextSecondary,
                                    fontSize = 12.sp
                                )
                                Spacer(modifier = Modifier.height(12.dp))

                                OutlinedTextField(
                                    value = importJsonText,
                                    onValueChange = {
                                        importJsonText = it
                                        importError = null
                                    },
                                    placeholder = { Text("{\n  \"webdav_url\": \"...\",\n  ...\n}", color = TextSecondary.copy(alpha = 0.5f), fontSize = 12.sp) },
                                    minLines = 8,
                                    maxLines = 14,
                                    colors = textFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                if (importError != null) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = importError!!,
                                        color = WdRed,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(onClick = { showImportDialog = false }) {
                                        Text("Cancelar", color = TextSecondary)
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Button(
                                        onClick = {
                                            if (importJsonText.isBlank()) {
                                                importError = "El área de texto JSON está vacía."
                                                return@Button
                                            }
                                            coroutineScope.launch {
                                                val res = prefs.importAllSettingsJson(importJsonText)
                                                res.onSuccess {
                                                    Toast.makeText(context, "Parámetros importados correctamente", Toast.LENGTH_SHORT).show()
                                                    showImportDialog = false
                                                    // Refresh fields in current SettingsDialog
                                                    webdavUrl = prefs.webdavUrl.first()
                                                    webdavUser = prefs.webdavUser.first()
                                                    webdavPass = prefs.webdavPass.first()
                                                    proxyUrl = prefs.proxyUrl.first()
                                                    ttsStudioUrl = prefs.ttsStudioUrl.first()
                                                    autoSyncEnabled = prefs.autoSyncEnabled.first()
                                                    notificationsEnabled = prefs.notificationsEnabled.first()
                                                    geminiApiKey = prefs.geminiApiKey.first()
                                                    telegramToken = prefs.telegramToken.first()
                                                    telegramUsers = prefs.telegramUsers.first()
                                                    ntfyTopic = prefs.ntfyConfig.first()
                                                    openAiBaseUrl = prefs.openaiBaseUrl.first()
                                                    openAiApiKey = prefs.openaiApiKey.first()
                                                    openAiModel = prefs.openaiModel.first()
                                                    promptsList = prefs.aiPrompts.first()
                                                    activePromptIndex = prefs.activeAiPromptIndex.first()
                                                    ttsSpeedValue = prefs.ttsSpeed.first()
                                                    sshHost = prefs.sshHost.first()
                                                    sshPortText = prefs.sshPort.first().toString()
                                                    sshUser = prefs.sshUser.first()
                                                    sshPass = prefs.sshPass.first()
                                                    sshSummaryCommand = prefs.sshSummaryCommand.first()
                                                    sshShowTerminal = prefs.sshShowTerminal.first()
                                                    sshKeyPath = prefs.sshKeyPath.first()
                                                    sshKeyUri = prefs.sshKeyUri.first()
                                                    sshKeyContent = prefs.sshKeyContent.first()
                                                    sshCommandsList = prefs.sshCommands.first()
                                                    libreTranslateUrl = prefs.libreTranslateUrl.first()
                                                    libreTranslateApiKey = prefs.libreTranslateApiKey.first()
                                                    libreTranslateSourceLang = prefs.libreTranslateSourceLang.first()
                                                    libreTranslateTargetLang = prefs.libreTranslateTargetLang.first()
                                                }.onFailure { e ->
                                                    importError = "JSON no válido o estructura incompatible. No se han modificado los parámetros actuales."
                                                }
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = WdAccentBlue),
                                        modifier = Modifier.testTag("confirm_import_json_button")
                                    ) {
                                        Text("Importar", color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // ACTION BUTTONS
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancelar", color = TextSecondary)
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Button(
                        onClick = {
                            val finalPrompts = if (promptsList.isEmpty()) listOf(PreferencesManager.DEFAULT_AI_PROMPT) else promptsList
                            val finalActiveIndex = activePromptIndex.coerceIn(0, finalPrompts.lastIndex)
                            onSaveAll(
                                webdavUrl,
                                webdavUser,
                                webdavPass,
                                proxyUrl,
                                ttsStudioUrl,
                                autoSyncEnabled,
                                notificationsEnabled,
                                geminiApiKey,
                                telegramToken,
                                telegramUsers,
                                ntfyTopic,
                                openAiBaseUrl,
                                openAiApiKey,
                                openAiModel,
                                finalPrompts,
                                finalActiveIndex,
                                ttsSpeedValue,
                                sshHost,
                                sshPortText.toIntOrNull() ?: 22,
                                sshUser,
                                sshPass,
                                sshSummaryCommand,
                                sshShowTerminal,
                                sshKeyPath,
                                sshKeyUri,
                                sshKeyContent,
                                sshCommandsList.filter { it.isNotBlank() },
                                libreTranslateUrl,
                                libreTranslateApiKey,
                                libreTranslateSourceLang,
                                libreTranslateTargetLang
                            )
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = WdRed),
                        modifier = Modifier.testTag("save_settings_button")
                    ) {
                        Text("Guardar", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showTtsEnginesDialog && viewModel != null) {
        TtsEnginesDialog(
            viewModel = viewModel,
            onDismiss = {
                showTtsEnginesDialog = false
                coroutineScope.launch {
                    ttsSpeedValue = prefs.ttsSpeed.first()
                }
            }
        )
    }
}

@Composable
private fun textFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = WdAccentBlue,
    unfocusedBorderColor = DarkCardBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedContainerColor = DarkSurfaceVariant,
    unfocusedContainerColor = DarkSurfaceVariant
)
