package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.style.TextOverflow
import com.example.data.remote.WebDavService
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.model.GroupStatusInfo
import com.example.data.model.GroupVisibility
import com.example.data.model.RssFeed
import com.example.ui.theme.DarkCardBorder
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.DangerRed
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WdAccentBlue
import com.example.ui.theme.WdAccentYellow
import com.example.ui.theme.WdRed

// 1. Feed Editor Dialog
// 1. Feed Editor Dialog
@Composable
fun FeedEditorDialog(
    groupName: String,
    initialFeeds: List<RssFeed>,
    initialCsvContent: String = "",
    onDismiss: () -> Unit,
    onSaveFeeds: (List<RssFeed>) -> Unit,
    onSaveCsvContent: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val feedsList = remember { mutableStateListOf<RssFeed>().apply { addAll(initialFeeds) } }
    var isRawCsvMode by remember { mutableStateOf(false) }
    var rawCsvText by remember(initialCsvContent, initialFeeds) {
        mutableStateOf(
            if (initialCsvContent.isNotBlank()) initialCsvContent
            else initialFeeds.joinToString("\n") { "${it.name}, ${it.url}" }
        )
    }
    var newName by remember { mutableStateOf("") }
    var newUrl by remember { mutableStateOf("") }

    fun parseCsvToFeeds(csv: String): List<RssFeed> {
        val list = mutableListOf<RssFeed>()
        csv.lines().forEach { line ->
            val parts = line.split(",")
            if (parts.size >= 2) {
                val name = parts[0].trim()
                val url = parts.drop(1).joinToString(",").trim()
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    list.add(RssFeed(name, url))
                }
            }
        }
        return list
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(DarkCardBorder)),
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
                .testTag("feed_editor_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Header with title and "Editar" button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Feeds: $groupName",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isRawCsvMode) "Edición directa de archivo .txt (CSV)" else "Gestión de feeds del grupo",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }

                    // Button "Editar" / "Ver Lista"
                    OutlinedButton(
                        onClick = {
                            if (!isRawCsvMode) {
                                // Sync current visual list to raw text
                                if (rawCsvText.isBlank() && feedsList.isNotEmpty()) {
                                    rawCsvText = feedsList.joinToString("\n") { "${it.name}, ${it.url}" }
                                }
                            } else {
                                // Sync raw text back to visual list
                                val parsed = parseCsvToFeeds(rawCsvText)
                                feedsList.clear()
                                feedsList.addAll(parsed)
                            }
                            isRawCsvMode = !isRawCsvMode
                        },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = if (isRawCsvMode) WdAccentYellow else WdAccentBlue
                        ),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (isRawCsvMode) WdAccentYellow.copy(alpha = 0.6f) else WdAccentBlue.copy(alpha = 0.6f)
                        ),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("toggle_edit_raw_csv_btn")
                    ) {
                        Icon(
                            imageVector = if (isRawCsvMode) Icons.Default.Check else Icons.Default.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isRawCsvMode) "Ver lista" else "Editar",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (isRawCsvMode) {
                    // TEXTAREA MODE: Raw CSV content of the .txt file
                    Text(
                        text = "Contenido del archivo ${WebDavService.normalizeGroupId(groupName)}.txt (formato: Nombre, URL):",
                        color = WdAccentBlue,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = rawCsvText,
                        onValueChange = { rawCsvText = it },
                        placeholder = {
                            Text(
                                "El País, https://feeds.elpais.com/mrss-s/pages/ep/site/elpais.com/portada\nEl Mundo, https://e00-elmundo.uecdn.es/elmundo/rss/portada.xml",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        },
                        minLines = 8,
                        maxLines = 14,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = DarkSurfaceVariant,
                            unfocusedContainerColor = DarkSurfaceVariant,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = WdAccentBlue,
                            unfocusedBorderColor = DarkCardBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("feed_editor_textarea")
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Escribe un feed por línea: Nombre del canal, URL del feed RSS",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    // Raw Mode Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text("Cancelar", color = TextSecondary)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Button(
                            onClick = {
                                val parsed = parseCsvToFeeds(rawCsvText)
                                onSaveCsvContent?.invoke(rawCsvText)
                                onSaveFeeds(parsed)
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = WdRed),
                            modifier = Modifier.testTag("save_csv_feeds_btn")
                        ) {
                            Text("Guardar Archivo .txt", color = Color.White)
                        }
                    }
                } else {
                    // VISUAL LIST MODE
                    if (feedsList.isEmpty()) {
                        Text(
                            text = "No hay feeds registrados para este grupo. Añade uno abajo o pulsa 'Editar' para escribir el archivo .txt directamente.",
                            color = TextSecondary,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        feedsList.forEachIndexed { index, feed ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(feed.name, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text(feed.url, color = TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { feedsList.removeAt(index) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = DangerRed)
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = DarkCardBorder, modifier = Modifier.padding(vertical = 12.dp))

                    // Add new feed fields
                    Text("Añadir Nuevo Feed:", color = WdAccentBlue, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        placeholder = { Text("Nombre del medio") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = DarkSurfaceVariant,
                            unfocusedContainerColor = DarkSurfaceVariant,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = newUrl,
                        onValueChange = { newUrl = it },
                        placeholder = { Text("URL del RSS (ej: https://.../feed.xml)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = DarkSurfaceVariant,
                            unfocusedContainerColor = DarkSurfaceVariant,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            if (newName.isNotBlank() && newUrl.isNotBlank()) {
                                feedsList.add(RssFeed(newName.trim(), newUrl.trim()))
                                newName = ""
                                newUrl = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = WdAccentBlue)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Añadir a la lista", color = WdAccentBlue)
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Visual Mode Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text("Cancelar", color = TextSecondary)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Button(
                            onClick = {
                                val csv = feedsList.joinToString("\n") { "${it.name}, ${it.url}" }
                                onSaveCsvContent?.invoke(csv)
                                onSaveFeeds(feedsList.toList())
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = WdRed),
                            modifier = Modifier.testTag("save_visual_feeds_btn")
                        ) {
                            Text("Guardar Cambios", color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

// 2. Batch Delete Dialog (7 days, 15 days, 30 days, etc.)
@Composable
fun BatchDeleteDialog(
    onDismiss: () -> Unit,
    onDeleteOlderThan: (Int) -> Unit
) {
    var customDays by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(DarkCardBorder)),
            modifier = Modifier.fillMaxWidth().padding(16.dp).testTag("batch_delete_dialog")
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("Borrado Masivo de Artículos", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Text("Elimina artículos antiguos para optimizar almacenamiento y velocidad.", color = TextSecondary, fontSize = 13.sp)

                Spacer(modifier = Modifier.height(16.dp))

                // Presets
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(7, 15, 30, 60).forEach { days ->
                        Button(
                            onClick = {
                                onDeleteOlderThan(days)
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariant),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("${days}d", fontSize = 12.sp, color = Color.White)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Custom days
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = customDays,
                        onValueChange = { customDays = it },
                        placeholder = { Text("Días personalizados") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = DarkSurfaceVariant,
                            unfocusedContainerColor = DarkSurfaceVariant,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val d = customDays.toIntOrNull()
                            if (d != null && d > 0) {
                                onDeleteOlderThan(d)
                                onDismiss()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                    ) {
                        Text("Borrar", color = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text("Cerrar", color = TextSecondary)
                }
            }
        }
    }
}

// 3. Titular Keywords / Filter Editor Dialog
@Composable
fun TitularKeywordsDialog(
    initialKeywords: List<String>,
    onDismiss: () -> Unit,
    onSaveKeywords: (List<String>) -> Unit
) {
    val keywordsList = remember { mutableStateListOf<String>().apply { addAll(initialKeywords) } }
    var newKeyword by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(DarkCardBorder)),
            modifier = Modifier.fillMaxWidth().padding(16.dp).testTag("titular_keywords_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text("Palabras Clave para Titulares", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Text("Edita las palabras clave y filtros que destacan las noticias en Titulares (filtro.txt).", color = TextSecondary, fontSize = 12.sp)

                Spacer(modifier = Modifier.height(14.dp))

                // List of keywords
                keywordsList.forEachIndexed { index, kw ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = kw,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { keywordsList.removeAt(index) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Eliminar", tint = DangerRed)
                        }
                    }
                }

                HorizontalDivider(color = DarkCardBorder, modifier = Modifier.padding(vertical = 10.dp))

                // Add new keyword input
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newKeyword,
                        onValueChange = { newKeyword = it },
                        placeholder = { Text("Nueva palabra clave") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = DarkSurfaceVariant,
                            unfocusedContainerColor = DarkSurfaceVariant,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (newKeyword.isNotBlank()) {
                                keywordsList.add(newKeyword.trim())
                                newKeyword = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DarkSurfaceVariant)
                    ) {
                        Text("Añadir", color = WdAccentBlue)
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancelar", color = TextSecondary)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Button(
                        onClick = {
                            onSaveKeywords(keywordsList.toList())
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = WdRed)
                    ) {
                        Text("Guardar", color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun WdMsgDialog(
    article: com.example.data.model.Article,
    onDismiss: () -> Unit,
    onSend: (destination: String, messageText: String) -> Unit
) {
    var destination by remember { mutableStateOf("general") }
    var messageText by remember { mutableStateOf("${article.title}\n${article.link}") }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(DarkCardBorder)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Enviar a wdmsg",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(14.dp))

                Text("Destino (Canal o chat):", color = TextSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = destination,
                    onValueChange = { destination = it },
                    placeholder = { Text("general (ej: general, privado_juan)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = DarkSurfaceVariant,
                        unfocusedContainerColor = DarkSurfaceVariant,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))
                Text("Mensaje / Artículo:", color = TextSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = messageText,
                    onValueChange = { messageText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = DarkSurfaceVariant,
                        unfocusedContainerColor = DarkSurfaceVariant,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )

                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancelar", color = TextSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onSend(destination, messageText) },
                        colors = ButtonDefaults.buttonColors(containerColor = WdAccentBlue)
                    ) {
                        Text("Enviar", color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun StatusInfoDialog(
    statusInfo: GroupStatusInfo?,
    isLoading: Boolean,
    onDismiss: () -> Unit
) {
    fun formatDateTime(millis: Long?): String {
        if (millis == null || millis <= 0L) return "No disponible"
        return com.example.util.SafeDateFormat.format("dd/MM/yyyy HH:mm:ss", java.util.Date(millis))
    }

    fun formatSize(bytes: Long?): String {
        if (bytes == null || bytes < 0L) return ""
        return when {
            bytes >= 1024 * 1024 -> String.format(java.util.Locale.getDefault(), " (%.2f MB)", bytes / (1024.0 * 1024.0))
            bytes >= 1024 -> String.format(java.util.Locale.getDefault(), " (%.1f KB)", bytes / 1024.0)
            else -> " ($bytes B)"
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(DarkCardBorder)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
                .testTag("status_info_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Estado de Sincronización",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(12.dp))

                if (isLoading && statusInfo == null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = WdAccentBlue, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Consultando servidor WebDAV...", color = TextSecondary, fontSize = 13.sp)
                    }
                } else if (statusInfo != null) {
                    StatusLine("Grupo", statusInfo.groupName)
                    StatusLine(
                        "Última sincronización (JSON)",
                        formatDateTime(statusInfo.jsonLastModified) + formatSize(statusInfo.jsonSizeBytes)
                    )
                    StatusLine(
                        "Archivo histórico",
                        formatDateTime(statusInfo.archiveLastModified) + formatSize(statusInfo.archiveSizeBytes)
                    )
                    StatusLine(
                        "Artículos en vista",
                        "${statusInfo.loadedCount} cargados / ${statusInfo.unreadCount} sin leer"
                    )
                    StatusLine(
                        "Histórico pendiente de cargar",
                        if (statusInfo.pendingArchive) "Sí (desliza al final para cargar)" else "No (ya cargado)"
                    )
                    StatusLine(
                        "Dropbox articulos.txt",
                        if (statusInfo.dropboxLastModified != null) {
                            formatDateTime(statusInfo.dropboxLastModified) + formatSize(statusInfo.dropboxSizeBytes)
                        } else {
                            "No encontrado o inaccesible"
                        }
                    )
                } else {
                    Text("No se pudo obtener la información del servidor.", color = TextSecondary, fontSize = 13.sp)
                }

                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = WdAccentBlue),
                        modifier = Modifier.testTag("close_status_dialog_btn")
                    ) {
                        Text("Cerrar", color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusLine(label: String, value: String) {
    Column(modifier = Modifier.padding(vertical = 5.dp)) {
        Text(label, color = WdAccentBlue, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Text(value, color = TextPrimary, fontSize = 13.sp)
        HorizontalDivider(color = DarkCardBorder.copy(alpha = 0.5f), modifier = Modifier.padding(top = 6.dp))
    }
}

// «Editar grupo»: gestionar qué grupos se ven en la pantalla principal,
// igual que «Gestionar Grupos» de wdrss web (grupos.txt en el servidor).
@Composable
fun ManageGroupsDialog(
    entries: List<GroupVisibility>,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onSave: (List<GroupVisibility>) -> Unit,
    modifier: Modifier = Modifier
) {
    val checkedKeys = remember(entries) {
        mutableStateListOf<String>().apply {
            addAll(entries.filter { it.isVisible }.map { "${it.group.id}|${it.group.isPrivate}" })
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            border = CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(DarkCardBorder)),
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
                .testTag("manage_groups_dialog")
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Editar grupo",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Selecciona los grupos que deseas ver en la pantalla principal.",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                )

                when {
                    isLoading -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 16.dp)
                        ) {
                            CircularProgressIndicator(color = WdAccentBlue, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Cargando grupos disponibles...", color = TextSecondary, fontSize = 13.sp)
                        }
                    }
                    entries.isEmpty() -> {
                        Text(
                            "No se encontraron grupos.",
                            color = TextSecondary,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(vertical = 16.dp)
                        )
                    }
                    else -> {
                        LazyColumn(modifier = Modifier.height(320.dp)) {
                            itemsIndexed(entries) { _, entry ->
                                val key = "${entry.group.id}|${entry.group.isPrivate}"
                                val checked = key in checkedKeys
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (checked) checkedKeys.remove(key) else checkedKeys.add(key)
                                        }
                                        .padding(vertical = 2.dp)
                                        .testTag("manage_group_row_$key")
                                ) {
                                    Text(
                                        text = (if (entry.group.isPrivate) "\uD83D\uDD12 " else "") + entry.group.name,
                                        color = TextPrimary,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { isChecked ->
                                            if (isChecked) {
                                                if (key !in checkedKeys) checkedKeys.add(key)
                                            } else {
                                                checkedKeys.remove(key)
                                            }
                                        },
                                        colors = CheckboxDefaults.colors(checkedColor = WdAccentBlue)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancelar", color = TextSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSave(entries.filter { "${it.group.id}|${it.group.isPrivate}" in checkedKeys })
                        },
                        enabled = !isLoading && entries.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = WdAccentBlue),
                        modifier = Modifier.testTag("save_manage_groups_btn")
                    ) {
                        Text("Guardar", color = Color.White)
                    }
                }
            }
        }
    }
}
