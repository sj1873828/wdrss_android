package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkCardBorder
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.DangerRed
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WdAccentBlue
import com.example.ui.theme.WdAccentYellow
import com.example.ui.viewmodel.MainViewModel
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TtsEnginesDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val activeEngineId by viewModel.activeTtsEngineId.collectAsState()
    val currentPitch by viewModel.ttsPitch.collectAsState()
    val currentSpeed by viewModel.ttsSpeed.collectAsState()
    val currentLanguage by viewModel.ttsLanguage.collectAsState()
    val currentVoice by viewModel.ttsVoice.collectAsState()
    val currentBlockSize by viewModel.ttsBlockSize.collectAsState()
    val excludedPatterns by viewModel.ttsExcludedPatterns.collectAsState()
    val availableVoices by viewModel.availableVoices.collectAsState()
    val availableSystemEngines by viewModel.availableSystemEngines.collectAsState()

    var pitchValue by remember(currentPitch) { mutableFloatStateOf(currentPitch) }
    var speedValue by remember(currentSpeed) { mutableFloatStateOf(currentSpeed) }

    var showAddCustomExclusionDialog by remember { mutableStateOf(false) }
    var customExclusionText by remember { mutableStateOf("") }
    var showImportDialog by remember { mutableStateOf(false) }
    var importJsonText by remember { mutableStateOf("") }

    var voiceFilterText by remember { mutableStateOf("") }
    var showFullVoiceList by remember { mutableStateOf(false) }

    var testPhrase by remember {
        mutableStateOf("Hola, esta es una prueba de reproducción con la voz y el motor seleccionados.")
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = DarkBackground
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
            ) {
                // Top Navigation Bar (Header)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0D0D11))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("tts_close_button")
                    ) {
                        Text(
                            text = "Cerrar",
                            color = WdAccentBlue,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        text = "Motores de Voz",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.width(54.dp))
                }

                // Scrollable Content
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    // Main Title
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 20.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = WdAccentBlue,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Ajustes de Motores y Voz TTS",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    // ========================================================
                    // 1. MOTORES DE SÍNTESIS DEL SISTEMA
                    // ========================================================
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            tint = WdAccentBlue,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Motores de Síntesis del Sistema",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Selecciona el motor TTS instalado en tu dispositivo Android para sintetizar la voz.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    // Engine 1: Default System Voice Engine
                    val isSystemSelected = activeEngineId == "default_system" || activeEngineId.isBlank()
                    TtsEngineCard(
                        title = "Motor de Voz del Sistema",
                        subtitle = "Utiliza el motor de voz por defecto configurado en Android",
                        isSelected = isSystemSelected,
                        onClick = { viewModel.setActiveTtsEngine("default_system") },
                        testTag = "engine_default_system"
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Engine 2: Google TTS
                    val isGoogleSelected = activeEngineId == "google_tts" || activeEngineId == "com.google.android.tts"
                    TtsEngineCard(
                        title = "Reconocimiento y síntesis de voz de Google",
                        subtitle = "com.google.android.tts",
                        isSelected = isGoogleSelected,
                        onClick = { viewModel.setActiveTtsEngine("com.google.android.tts") },
                        testTag = "engine_google_tts"
                    )

                    // Detected System Engines (e.g. Supertonic TTS or OEM TTS)
                    availableSystemEngines.filter { it.first != "com.google.android.tts" }.forEach { (pkg, label) ->
                        Spacer(modifier = Modifier.height(10.dp))
                        val isDetectedSelected = activeEngineId == pkg
                        TtsEngineCard(
                            title = label.ifBlank { pkg },
                            subtitle = pkg,
                            isSelected = isDetectedSelected,
                            onClick = { viewModel.setActiveTtsEngine(pkg) },
                            testTag = "engine_$pkg"
                        )
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    // ========================================================
                    // 2. CARACTERES A EXCLUIR AL LEER
                    // ========================================================
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Block,
                                contentDescription = null,
                                tint = WdAccentBlue,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Caracteres a Excluir al Leer",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        IconButton(
                            onClick = { showAddCustomExclusionDialog = true },
                            modifier = Modifier.testTag("add_custom_exclusion_icon_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Añadir exclusión",
                                tint = WdAccentBlue,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Agrega caracteres o sintaxis (como '**', '###', etc.) que se omitirán por completo al leer en voz alta. Esta lista se incluye automáticamente al exportar la configuración.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Sugerencias habituales:",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    // Habitual suggestion pills
                    val suggestionPills = listOf("**", "*", "###", "---", "—", "~~", ">")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        suggestionPills.forEach { suggestion ->
                            val isAlreadyExcluded = excludedPatterns.contains(suggestion)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isAlreadyExcluded) Color(0xFF262044) else Color(0xFF16161A),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isAlreadyExcluded) Color(0xFF5D4BB5) else DarkCardBorder
                                ),
                                modifier = Modifier
                                    .clickable {
                                        if (!isAlreadyExcluded) {
                                            viewModel.addExcludedPattern(suggestion)
                                        }
                                    }
                                    .testTag("suggestion_pill_$suggestion")
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = suggestion,
                                        color = if (isAlreadyExcluded) Color(0xFFC7B8FF) else Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Active exclusions list
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        excludedPatterns.forEach { pattern ->
                            Card(
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF16161A)),
                                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(DarkCardBorder)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = pattern,
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    IconButton(
                                        onClick = { viewModel.removeExcludedPattern(pattern) },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Eliminar",
                                            tint = Color(0xFFFF7088),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // + Agregar otra sintaxis a excluir button
                    OutlinedButton(
                        onClick = { showAddCustomExclusionDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        border = androidx.compose.foundation.BorderStroke(1.dp, DarkCardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("add_custom_exclusion_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = WdAccentBlue, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Agregar otra sintaxis a excluir",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Export / Import Config Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val json = viewModel.exportTtsSettingsJson()
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, json)
                                    putExtra(Intent.EXTRA_SUBJECT, "Configuración TTS wdrss")
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Exportar configuración TTS"))
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = WdAccentBlue),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_tts_config_btn")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Exportar Config", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }

                        OutlinedButton(
                            onClick = { showImportDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            border = androidx.compose.foundation.BorderStroke(1.dp, WdAccentBlue),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("import_tts_config_btn")
                        ) {
                            Icon(Icons.Default.FileUpload, contentDescription = null, tint = WdAccentBlue, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Importar Config", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    // ========================================================
                    // 3. DIVISIÓN DE TEXTOS EN BLOQUES
                    // ========================================================
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.FormatListNumbered,
                            contentDescription = null,
                            tint = WdAccentBlue,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "División de Textos en Bloques",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Divide automáticamente textos extensos en bloques pequeños respetando párrafos y signos de puntuación para evitar cortes o fallos en el motor TTS.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    val blockSubtitle = when (currentBlockSize) {
                        "COMPACT" -> "500 - 1000 caracteres (~80-150 palabras)"
                        "LARGE" -> "1500 - 3000 caracteres (~250-450 palabras)"
                        else -> "1000 - 2000 caracteres\n(~150-300 palabras)"
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Tamaño de bloque: ",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = blockSubtitle,
                            color = WdAccentBlue,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TtsBlockSizeButton(
                            title = "Recomendado (1000-2000)",
                            isSelected = currentBlockSize == "RECOMMENDED",
                            onClick = { viewModel.saveTtsBlockSize("RECOMMENDED") }
                        )
                        TtsBlockSizeButton(
                            title = "Compacto (500-1000)",
                            isSelected = currentBlockSize == "COMPACT",
                            onClick = { viewModel.saveTtsBlockSize("COMPACT") }
                        )
                        TtsBlockSizeButton(
                            title = "Grande (1500-3000)",
                            isSelected = currentBlockSize == "LARGE",
                            onClick = { viewModel.saveTtsBlockSize("LARGE") }
                        )
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    // ========================================================
                    // 4. IDIOMA DEL MOTOR DE VOZ
                    // ========================================================
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = null,
                            tint = WdAccentBlue,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Idioma del Motor de Voz",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Selecciona el idioma con el que sintetizará la voz.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    val languages = listOf(
                        "Automático (Sistema)" to "",
                        "Español (España)" to "es-ES",
                        "Español (Latinoamérica)" to "es-US",
                        "Català (Catalán)" to "ca-ES",
                        "English (US)" to "en-US",
                        "English (UK)" to "en-GB",
                        "Francais (Francés)" to "fr-FR",
                        "Deutsch (Alemán)" to "de-DE"
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        languages.forEach { (label, code) ->
                            val isSelected = (code.isBlank() && currentLanguage.isBlank()) || (code.isNotBlank() && currentLanguage == code)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) Color(0xFF262044) else Color(0xFF16161A),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isSelected) Color(0xFF5D4BB5) else DarkCardBorder
                                ),
                                modifier = Modifier.clickable { viewModel.saveTtsLanguage(code) }
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        color = if (isSelected) Color(0xFFC7B8FF) else Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    // ========================================================
                    // 5. VOCES DEL MOTOR TTS
                    // ========================================================
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.VolumeUp,
                            contentDescription = null,
                            tint = WdAccentBlue,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Voces del Motor TTS",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Selecciona una variante de voz específica soportada por el motor actual.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Filter search text field
                    OutlinedTextField(
                        value = voiceFilterText,
                        onValueChange = { voiceFilterText = it },
                        placeholder = { Text("Filtrar voces por nombre o idioma...", color = TextSecondary) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFF16161A),
                            unfocusedContainerColor = Color(0xFF16161A),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = WdAccentBlue,
                            unfocusedBorderColor = DarkCardBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tts_voice_filter_input")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Show full voice list checkbox
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clickable { showFullVoiceList = !showFullVoiceList }
                            .padding(vertical = 4.dp)
                    ) {
                        Checkbox(
                            checked = showFullVoiceList,
                            onCheckedChange = { showFullVoiceList = it },
                            colors = CheckboxDefaults.colors(
                                checkedColor = WdAccentBlue,
                                uncheckedColor = TextSecondary
                            )
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Mostrar listado completo",
                            color = Color.White,
                            fontSize = 13.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // List of Voices
                    val fallbackVoices = listOf(
                        "ca-ES-language (catalán-ES)",
                        "ca-es-x-caf-local (catalán-ES)",
                        "ca-es-x-caf-network (catalán-ES) [Online]",
                        "es-ES-language (español-ES)",
                        "es-US-language (español-US)",
                        "es-es-x-eea-local (español-ES)",
                        "es-es-x-eea-network (español-ES) [Online]"
                    )

                    val candidateVoices = if (availableVoices.isNotEmpty()) availableVoices else fallbackVoices
                    val isElevenLabsEngine = activeEngineId.contains("elevenlabs", ignoreCase = true)
                    val isVeniceEngine = activeEngineId.contains("venice", ignoreCase = true)

                    val filteredVoices = candidateVoices
                        .filter { voice ->
                            val lower = voice.lowercase()
                            val isVoiceEleven = lower.contains("elevenlabs") || lower.contains("eleven_labs") || lower.contains("11labs")
                            val isVoiceVenice = lower.contains("venice")
                            if (isVoiceEleven && !isElevenLabsEngine) false
                            else if (isVoiceVenice && !isVeniceEngine) false
                            else true
                        }
                        .filter { voice ->
                            voiceFilterText.isBlank() || voice.contains(voiceFilterText, ignoreCase = true)
                        }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // "Predeterminada" button
                        val isDefaultSelected = currentVoice.isBlank()
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isDefaultSelected) Color(0xFF262044) else Color(0xFF16161A),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isDefaultSelected) Color(0xFF5D4BB5) else DarkCardBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.saveTtsVoice("") }
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                                Text(
                                    text = "Predeterminada",
                                    color = if (isDefaultSelected) Color(0xFFC7B8FF) else Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = if (isDefaultSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }

                        val displayedList = if (showFullVoiceList) filteredVoices else filteredVoices.take(15)
                        displayedList.forEach { voiceItem ->
                            val isVoiceSelected = currentVoice == voiceItem
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isVoiceSelected) Color(0xFF262044) else Color(0xFF16161A),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isVoiceSelected) Color(0xFF5D4BB5) else DarkCardBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.saveTtsVoice(voiceItem) }
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                                    Text(
                                        text = voiceItem,
                                        color = if (isVoiceSelected) Color(0xFFC7B8FF) else Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = if (isVoiceSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    // ========================================================
                    // 6. VELOCIDAD DE LECTURA (SPEECH RATE)
                    // ========================================================
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = null,
                                tint = WdAccentBlue,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Velocidad de Lectura (Speech Rate)",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Text(
                            text = String.format(Locale.US, "%.2fx", speedValue),
                            color = WdAccentBlue,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Slider
                    Slider(
                        value = speedValue,
                        onValueChange = {
                            speedValue = it
                            viewModel.saveTtsSpeed(it)
                        },
                        valueRange = 0.5f..2.5f,
                        steps = 19,
                        colors = SliderDefaults.colors(
                            thumbColor = WdAccentBlue,
                            activeTrackColor = WdAccentBlue,
                            inactiveTrackColor = Color(0xFF2B2255)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tts_speed_slider")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Speed preset buttons (0.5x, 0.75x, 1.0x, 1.25x, 1.5x, 2.0x)
                    val speedPresets = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        speedPresets.forEach { preset ->
                            val isSelected = Math.abs(speedValue - preset) < 0.05f
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) Color(0xFF262044) else Color(0xFF16161A),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isSelected) Color(0xFF5D4BB5) else DarkCardBorder
                                ),
                                modifier = Modifier.clickable {
                                    speedValue = preset
                                    viewModel.saveTtsSpeed(preset)
                                }
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${preset}x",
                                        color = if (isSelected) Color(0xFFC7B8FF) else Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    // ========================================================
                    // 7. TONO DE VOZ (PITCH)
                    // ========================================================
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = WdAccentBlue,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Tono de Voz (Pitch)",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = String.format(Locale.US, "%.2fx", pitchValue),
                                color = WdAccentBlue,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            IconButton(
                                onClick = {
                                    pitchValue = 1.0f
                                    viewModel.saveTtsPitch(1.0f)
                                },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Restablecer tono",
                                    tint = WdAccentBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Pitch Slider
                    Slider(
                        value = pitchValue,
                        onValueChange = {
                            pitchValue = it
                            viewModel.saveTtsPitch(it)
                        },
                        valueRange = 0.5f..2.0f,
                        steps = 14,
                        colors = SliderDefaults.colors(
                            thumbColor = WdAccentBlue,
                            activeTrackColor = WdAccentBlue,
                            inactiveTrackColor = Color(0xFF2B2255)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tts_pitch_slider")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Pitch Presets (Grave, Normal, Agudo, Muy Agudo)
                    val pitchPresets = listOf(
                        "Grave (0.75x)" to 0.75f,
                        "Normal (1.0x)" to 1.0f,
                        "Agudo (1.25x)" to 1.25f,
                        "Muy Agudo (1.5x)" to 1.5f
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        pitchPresets.forEach { (label, value) ->
                            val isSelected = Math.abs(pitchValue - value) < 0.05f
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) Color(0xFF262044) else Color(0xFF16161A),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isSelected) Color(0xFF5D4BB5) else DarkCardBorder
                                ),
                                modifier = Modifier.clickable {
                                    pitchValue = value
                                    viewModel.saveTtsPitch(value)
                                }
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        color = if (isSelected) Color(0xFFC7B8FF) else Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    // ========================================================
                    // 8. PROBADOR DE VOZ EN TIEMPO REAL
                    // ========================================================
                    Text(
                        text = "Probador de Voz en Tiempo Real",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = testPhrase,
                        onValueChange = { testPhrase = it },
                        label = { Text("Frase de prueba", color = TextSecondary) },
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFF16161A),
                            unfocusedContainerColor = Color(0xFF16161A),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = DarkCardBorder,
                            unfocusedBorderColor = DarkCardBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tts_test_phrase_input")
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = {
                            viewModel.testTtsVoice(testPhrase)
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = WdAccentBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("test_voice_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Probar Voz Ahora",
                            color = Color.Black,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(40.dp))
                }
            }
        }
    }

    // Modal to add custom exclusion syntax
    if (showAddCustomExclusionDialog) {
        Dialog(onDismissRequest = { showAddCustomExclusionDialog = false }) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF16161A)),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(DarkCardBorder)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Agregar sintaxis a excluir",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Escribe el carácter o etiqueta a omitir al sintetizar la voz (ej: '**', '###', etc.):",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = customExclusionText,
                        onValueChange = { customExclusionText = it },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = DarkSurfaceVariant,
                            unfocusedContainerColor = DarkSurfaceVariant,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = WdAccentBlue
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showAddCustomExclusionDialog = false }) {
                            Text("Cancelar", color = TextSecondary)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (customExclusionText.isNotBlank()) {
                                    viewModel.addExcludedPattern(customExclusionText.trim())
                                    customExclusionText = ""
                                    showAddCustomExclusionDialog = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = WdAccentBlue)
                        ) {
                            Text("Agregar", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    // Modal to import JSON config
    if (showImportDialog) {
        Dialog(onDismissRequest = { showImportDialog = false }) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF16161A)),
                border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(DarkCardBorder)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Importar Configuración TTS",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Pega aquí el JSON exportado previamente:",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = importJsonText,
                        onValueChange = { importJsonText = it },
                        minLines = 4,
                        maxLines = 8,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = DarkSurfaceVariant,
                            unfocusedContainerColor = DarkSurfaceVariant,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = WdAccentBlue
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = {
                        val clip = clipboard.getText()?.text
                        if (!clip.isNullOrBlank()) {
                            importJsonText = clip
                        }
                    }) {
                        Text("Pegar desde portapapeles", color = WdAccentBlue, fontSize = 12.sp)
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showImportDialog = false }) {
                            Text("Cancelar", color = TextSecondary)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (importJsonText.isNotBlank()) {
                                    val ok = viewModel.importTtsSettingsJson(importJsonText)
                                    if (ok) {
                                        Toast.makeText(context, "Configuración TTS importada con éxito", Toast.LENGTH_SHORT).show()
                                        showImportDialog = false
                                        importJsonText = ""
                                    } else {
                                        Toast.makeText(context, "Formato JSON no válido", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = WdAccentBlue)
                        ) {
                            Text("Importar", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TtsEngineCard(
    title: String,
    subtitle: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF16161A)),
        border = androidx.compose.foundation.BorderStroke(
            if (isSelected) 1.5.dp else 1.dp,
            if (isSelected) WdAccentBlue else DarkCardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = isSelected,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(
                    selectedColor = WdAccentBlue,
                    unselectedColor = TextSecondary
                )
            )

            Spacer(modifier = Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }

            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Seleccionado",
                    tint = WdAccentBlue,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun TtsBlockSizeButton(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isSelected) Color(0xFF262044) else Color(0xFF16161A),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (isSelected) Color(0xFF5D4BB5) else DarkCardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                text = title,
                color = if (isSelected) Color(0xFFC7B8FF) else Color.White,
                fontSize = 14.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}
