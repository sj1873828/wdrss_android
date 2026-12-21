package com.example.data.remote

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.util.Log
import com.jcraft.jsch.ChannelExec
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader

class SshService {

    companion object {
        private const val TAG = "SshService"
    }

    /**
     * Resolves the id_rsa private key bytes from either:
     * 1. Direct text content (if pasted in settings)
     * 2. SAF content URI (if picked with file picker)
     * 3. Filesystem path (e.g. /storage/emulated/0/.ssh/id_rsa or app internal)
     */
    fun resolvePrivateKeyBytes(
        context: Context,
        keyPath: String,
        keyUri: String,
        keyContent: String
    ): ByteArray? {
        // 1. Direct content
        if (keyContent.isNotBlank()) {
            return keyContent.toByteArray(Charsets.UTF_8)
        }

        // 2. Content URI from OpenDocument picker
        if (keyUri.isNotBlank()) {
            try {
                val uri = Uri.parse(keyUri)
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val bytes = stream.readBytes()
                    if (bytes.isNotEmpty()) return bytes
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to read key from URI $keyUri: ${e.message}")
            }
        }

        // 3. Filesystem path check
        val cleanedPath = keyPath.trim()
        val externalStorage = Environment.getExternalStorageDirectory()
        val candidates = mutableListOf<File>()

        if (cleanedPath.isNotBlank()) {
            candidates.add(File(cleanedPath))
            candidates.add(File(externalStorage, cleanedPath.removePrefix("/")))
            candidates.add(File(context.filesDir, cleanedPath.removePrefix("/")))
        }

        // Default ~/.ssh/id_rsa locations
        candidates.add(File(externalStorage, ".ssh/id_rsa"))
        candidates.add(File(context.filesDir, ".ssh/id_rsa"))

        for (file in candidates) {
            try {
                if (file.exists() && file.isFile && file.canRead()) {
                    val bytes = file.readBytes()
                    if (bytes.isNotEmpty()) return bytes
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed reading candidate file ${file.absolutePath}: ${e.message}")
            }
        }

        return null
    }

    /**
     * Connects to SSH server using id_rsa private key and executes commands sequentially.
     * Streams output and error lines to onLog callback in real time.
     */
    suspend fun executeCommandsSequentially(
        context: Context,
        host: String,
        port: Int,
        user: String,
        keyPath: String,
        keyUri: String,
        keyContent: String,
        commands: List<String>,
        onLog: (String) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanHost = host.trim()
        if (cleanHost.isBlank()) {
            val err = "La dirección del servidor SSH está vacía."
            onLog("[ERROR] $err")
            return@withContext Result.failure(IllegalArgumentException(err))
        }

        val cleanUser = user.trim().ifEmpty { "root" }
        val cleanPort = if (port in 1..65535) port else 22

        onLog("[SSH] Buscando clave privada id_rsa...")
        val keyBytes = resolvePrivateKeyBytes(context, keyPath, keyUri, keyContent)
        if (keyBytes == null) {
            val err = "No se encontró el archivo de clave privada id_rsa. " +
                    "Por favor selecciónalo en Ajustes > Conexión SSH o coloca el archivo en .ssh/id_rsa."
            onLog("[ERROR] $err")
            return@withContext Result.failure(IllegalStateException(err))
        }

        val validCommands = commands.map { it.trim() }.filter { it.isNotEmpty() }
        if (validCommands.isEmpty()) {
            val err = "No hay ningún comando configurado para ejecutar."
            onLog("[ERROR] $err")
            return@withContext Result.failure(IllegalArgumentException(err))
        }

        var session: Session? = null
        try {
            val jsch = JSch()
            // Add RSA/OpenSSH private key without passphrase
            jsch.addIdentity("id_rsa", keyBytes, null, null)

            onLog("[SSH] Conectando a $cleanUser@$cleanHost:$cleanPort...")
            session = jsch.getSession(cleanUser, cleanHost, cleanPort).apply {
                setConfig("StrictHostKeyChecking", "no")
                setConfig("PreferredAuthentications", "publickey,keyboard-interactive,password")
                timeout = 25000
            }

            session.connect(20000)
            onLog("[SSH] Conexión establecida con éxito.")

            for ((index, cmd) in validCommands.withIndex()) {
                val stepNum = index + 1
                onLog("[SSH] [$stepNum/${validCommands.size}] $ $cmd")

                val channel = session.openChannel("exec") as ChannelExec
                channel.setCommand(cmd)

                val stdoutStream = channel.inputStream
                val stderrStream = channel.errStream

                channel.connect(15000)

                val stdoutReader = BufferedReader(InputStreamReader(stdoutStream))
                val stderrReader = BufferedReader(InputStreamReader(stderrStream))

                coroutineScope {
                    val stdoutJob = launch(Dispatchers.IO) {
                        try {
                            var line: String?
                            while (stdoutReader.readLine().also { line = it } != null) {
                                line?.let { onLog(it) }
                            }
                        } catch (_: Exception) {}
                    }

                    val stderrJob = launch(Dispatchers.IO) {
                        try {
                            var line: String?
                            while (stderrReader.readLine().also { line = it } != null) {
                                line?.let { onLog("[ERR] $it") }
                            }
                        } catch (_: Exception) {}
                    }

                    while (!channel.isClosed) {
                        delay(100)
                    }

                    // Drain remaining lines
                    stdoutJob.join()
                    stderrJob.join()
                }

                val exitStatus = channel.exitStatus
                if (exitStatus == 0) {
                    onLog("[SSH] Comando $stepNum completado correctamente (código: 0)")
                } else {
                    onLog("[SSH] Comando $stepNum finalizado con código de salida: $exitStatus")
                }

                try {
                    channel.disconnect()
                } catch (_: Exception) {}
            }

            onLog("[SSH] Sincronización SSH completada exitosamente.")
            Result.success(Unit)
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: e.message ?: e.javaClass.simpleName
            Log.e(TAG, "Error executing SSH sync: $msg", e)
            onLog("[ERROR] Falló la ejecución SSH: $msg")
            Result.failure(e)
        } finally {
            try {
                session?.disconnect()
            } catch (_: Exception) {}
        }
    }

    /**
     * Connects to SSH server (using key or password authentication) and executes a single command.
     * Captures and returns the stdout result.
     */
    suspend fun executeSingleCommand(
        context: Context,
        host: String,
        port: Int,
        user: String,
        pass: String,
        keyPath: String,
        keyUri: String,
        keyContent: String,
        command: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanHost = host.trim()
        if (cleanHost.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Dirección del servidor SSH vacía."))
        }

        val cleanUser = user.trim().ifEmpty { "root" }
        val cleanPort = if (port in 1..65535) port else 22
        val keyBytes = resolvePrivateKeyBytes(context, keyPath, keyUri, keyContent)

        if (keyBytes == null && pass.isBlank()) {
            return@withContext Result.failure(IllegalStateException("No se configuró ni contraseña ni clave privada id_rsa."))
        }

        var session: Session? = null
        val outputBuilder = StringBuilder()

        try {
            val jsch = JSch()
            if (keyBytes != null) {
                try {
                    jsch.addIdentity("id_rsa", keyBytes, null, null)
                } catch (e: Exception) {
                    Log.w(TAG, "Error adding identity: ${e.message}")
                }
            }

            session = jsch.getSession(cleanUser, cleanHost, cleanPort).apply {
                if (pass.isNotBlank()) {
                    setPassword(pass)
                }
                setConfig("StrictHostKeyChecking", "no")
                setConfig("PreferredAuthentications", "publickey,password,keyboard-interactive")
                timeout = 25000
            }

            session.connect(20000)

            val channel = session.openChannel("exec") as ChannelExec
            channel.setCommand(command)

            val stdoutStream = channel.inputStream
            val stderrStream = channel.errStream

            channel.connect(15000)

            val stdoutReader = BufferedReader(InputStreamReader(stdoutStream))
            val stderrReader = BufferedReader(InputStreamReader(stderrStream))

            coroutineScope {
                val stdoutJob = launch(Dispatchers.IO) {
                    var line: String?
                    while (stdoutReader.readLine().also { line = it } != null) {
                        line?.let {
                            if (outputBuilder.isNotEmpty()) outputBuilder.append("\n")
                            outputBuilder.append(it)
                        }
                    }
                }

                val stderrJob = launch(Dispatchers.IO) {
                    var line: String?
                    while (stderrReader.readLine().also { line = it } != null) {
                        Log.d(TAG, "[SSH STDERR] $line")
                    }
                }

                while (!channel.isClosed) {
                    delay(50)
                }

                stdoutJob.join()
                stderrJob.join()
            }

            channel.disconnect()

            val resultText = outputBuilder.toString().trim()
            if (resultText.isNotBlank()) {
                Result.success(resultText)
            } else {
                Result.failure(Exception("Respuesta SSH vacía del servidor."))
            }
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: e.message ?: "Error desconocido en SSH"
            Log.e(TAG, "Error executing single SSH command: $msg", e)
            Result.failure(Exception(msg))
        } finally {
            try {
                session?.disconnect()
            } catch (_: Exception) {}
        }
    }
}
