package com.example.util

import android.content.Context
import android.util.Log
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Service for local application diagnostic logging.
 *
 * Key features:
 * - Saves errors, warnings, info events, uncaught exceptions, timestamps and stack traces.
 * - Operates strictly on internal private file storage (diagnostic_logs.txt).
 * - Automatic sanitization of sensitive values (passwords, tokens, API keys).
 * - Non-disruptive UncaughtExceptionHandler that records crashes before normal OS process teardown.
 * - Auto-pruning to cap maximum file size (150 KB) and retain newest entries.
 */
object DiagnosticLogger {

    private const val LOG_FILENAME = "diagnostic_logs.txt"
    private const val MAX_FILE_SIZE_BYTES = 150 * 1024L // 150 KB limit
    private const val PRUNE_TARGET_BYTES = 90 * 1024L   // Prune down to ~90 KB when exceeded
    private const val TAG = "DiagnosticLogger"

    private val isEnabled = AtomicBoolean(false)
    private var applicationContext: Context? = null
    private var defaultUncaughtHandler: Thread.UncaughtExceptionHandler? = null

    // dateFormat replaced by SafeDateFormat to prevent OOM


    fun init(context: Context, enabled: Boolean) {
        applicationContext = context.applicationContext
        setLoggingEnabled(enabled)
        setupUncaughtExceptionHandler()
    }

    fun setLoggingEnabled(enabled: Boolean) {
        val wasEnabled = isEnabled.getAndSet(enabled)
        if (enabled && !wasEnabled) {
            logInfo("DiagnosticLogger", "Registros de diagnóstico HABILITADOS por el usuario.")
        }
    }

    fun isLoggingEnabled(): Boolean = isEnabled.get()

    private fun setupUncaughtExceptionHandler() {
        if (defaultUncaughtHandler == null) {
            defaultUncaughtHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                if (isEnabled.get()) {
                    try {
                        logFatal(
                            "UncaughtException",
                            "Excepción no controlada en hilo '${thread.name}': ${throwable.localizedMessage}",
                            throwable
                        )
                    } catch (e: Exception) {
                        Log.e(TAG, "Error intentando guardar excepción no controlada: ${e.message}")
                    }
                }
                defaultUncaughtHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    fun logInfo(tag: String, message: String) {
        writeEntry("INFO", tag, message, null)
    }

    fun logWarn(tag: String, message: String, throwable: Throwable? = null) {
        writeEntry("WARN", tag, message, throwable)
    }

    fun logError(tag: String, message: String, throwable: Throwable? = null) {
        writeEntry("ERROR", tag, message, throwable)
    }

    fun logFatal(tag: String, message: String, throwable: Throwable? = null) {
        writeEntry("FATAL", tag, message, throwable)
    }

    private val logExecutor = java.util.concurrent.Executors.newSingleThreadExecutor()

    private fun writeEntry(level: String, tag: String, message: String, throwable: Throwable?) {
        if (!isEnabled.get()) return
        val ctx = applicationContext ?: return

        logExecutor.execute {
            try {
                val file = File(ctx.filesDir, LOG_FILENAME)
                val timeStr = SafeDateFormat.format("yyyy-MM-dd HH:mm:ss.SSS", Date(), Locale.US)


                val cleanMessage = sanitize(message)
                val stackTraceStr = if (throwable != null) {
                    val sw = StringWriter()
                    throwable.printStackTrace(PrintWriter(sw))
                    "\n" + sanitize(sw.toString())
                } else ""

                val entryText = "[$timeStr] [$level] [$tag] $cleanMessage$stackTraceStr\n"

                // Check file size limit before writing
                if (file.exists() && (file.length() + entryText.length > MAX_FILE_SIZE_BYTES)) {
                    pruneLogFile(file)
                }

                file.appendText(entryText, Charsets.UTF_8)
                Log.d(TAG, "[$level] $tag: $cleanMessage")
            } catch (e: Exception) {
                Log.e(TAG, "Error escribiendo en archivo de log: ${e.message}")
            }
        }
    }

    @Synchronized
    fun getLogsText(context: Context? = null): String {
        val ctx = context?.applicationContext ?: applicationContext ?: return "No hay contexto disponible."
        val file = File(ctx.filesDir, LOG_FILENAME)
        if (!file.exists() || file.length() == 0L) {
            return ""
        }
        return try {
            file.readText(Charsets.UTF_8)
        } catch (e: Exception) {
            "Error al leer el archivo de registros: ${e.message}"
        }
    }

    @Synchronized
    fun getLogFileSizeFormatted(context: Context? = null): String {
        val ctx = context?.applicationContext ?: applicationContext ?: return "0 B"
        val file = File(ctx.filesDir, LOG_FILENAME)
        if (!file.exists()) return "0 B"
        val bytes = file.length()
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        }
    }

    @Synchronized
    fun clearLogs(context: Context? = null): Boolean {
        val ctx = context?.applicationContext ?: applicationContext ?: return false
        return try {
            val file = File(ctx.filesDir, LOG_FILENAME)
            if (file.exists()) {
                file.delete()
            } else {
                true
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error al borrar registros: ${e.message}")
            false
        }
    }

    /**
     * Truncates older entries in the log file when maximum size limit is reached.
     */
    private fun pruneLogFile(file: File) {
        try {
            val lines = file.readLines(Charsets.UTF_8)
            if (lines.isEmpty()) return

            val sb = StringBuilder()
            sb.append("[REGISTROS ANTERIORES PURGADOS POR LÍMITE DE TAMAÑO (150 KB)]\n")

            var currentLength = 0
            val linesToKeep = mutableListOf<String>()

            for (i in lines.indices.reversed()) {
                val line = lines[i]
                if (currentLength + line.length > PRUNE_TARGET_BYTES) break
                linesToKeep.add(0, line)
                currentLength += line.length
            }

            for (l in linesToKeep) {
                sb.append(l).append("\n")
            }

            file.writeText(sb.toString(), Charsets.UTF_8)
        } catch (e: Exception) {
            Log.e(TAG, "Error purgando registros antiguos: ${e.message}")
        }
    }

    /**
     * Sanitizes strings to prevent recording sensitive tokens, passwords or credentials.
     */
    private fun sanitize(input: String): String {
        if (input.isBlank()) return input
        var text = input

        // Mask password and token parameters
        text = text.replace(
            Regex("(?i)(password|pass|clave|secret|token|apiKey|api_key)\\s*[:=]\\s*[\"']?([^\\s\"']+)[\"']?"),
            "$1=[REDACTADO]"
        )

        // Mask Bearer tokens
        text = text.replace(Regex("(?i)Bearer\\s+[A-Za-z0-9\\-_\\.=]+"), "Bearer [REDACTADO]")

        // Mask HTTP Basic credentials in URLs (http://user:pass@host)
        text = text.replace(Regex("(?i)(https?://[^:]+:)[^@]+(@.+)"), "$1[REDACTADO]$2")

        return text
    }
}
