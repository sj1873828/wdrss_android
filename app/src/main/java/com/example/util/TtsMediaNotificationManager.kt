package com.example.util

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import coil.ImageLoader
import coil.request.ImageRequest
import com.example.MainActivity
import com.example.R
import com.example.data.model.Article
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TtsMediaNotificationManager(
    private val context: Context,
    private val onPlay: () -> Unit,
    private val onPause: () -> Unit,
    private val onNext: () -> Unit,
    private val onPrev: () -> Unit,
    private val onStop: () -> Unit
) {
    companion object {
        const val ACTION_PLAY_PAUSE = "com.example.wdrss.ACTION_PLAY_PAUSE"
        const val ACTION_NEXT = "com.example.wdrss.ACTION_NEXT"
        const val ACTION_PREV = "com.example.wdrss.ACTION_PREV"
        const val ACTION_STOP = "com.example.wdrss.ACTION_STOP"
        private const val CHANNEL_ID = "wdrss_tts_channel"
        private const val NOTIFICATION_ID = 4004
    }

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private var mediaSession: MediaSession? = null
    private val scope = CoroutineScope(Dispatchers.IO)
    private var isReceiverRegistered = false

    private val actionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_PLAY_PAUSE -> {
                    val isSpeaking = intent.getBooleanExtra("isSpeaking", false)
                    if (isSpeaking) onPause.invoke() else onPlay.invoke()
                }
                ACTION_NEXT -> onNext.invoke()
                ACTION_PREV -> onPrev.invoke()
                ACTION_STOP -> onStop.invoke()
            }
        }
    }

    init {
        createNotificationChannel()
        initMediaSession()
        registerReceiver()
    }

    private fun registerReceiver() {
        if (!isReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(ACTION_PLAY_PAUSE)
                addAction(ACTION_NEXT)
                addAction(ACTION_PREV)
                addAction(ACTION_STOP)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(actionReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(actionReceiver, filter)
            }
            isReceiverRegistered = true
        }
    }

    private fun unregisterReceiver() {
        if (isReceiverRegistered) {
            try {
                context.unregisterReceiver(actionReceiver)
            } catch (_: Exception) {}
            isReceiverRegistered = false
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Reproductor TTS wdrss",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Controles de lectura de voz para artículos"
                setShowBadge(true)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun initMediaSession() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                mediaSession = MediaSession(context, "WdRssTtsSession").apply {
                    setCallback(object : MediaSession.Callback() {
                        override fun onPlay() { onPlay.invoke() }
                        override fun onPause() { onPause.invoke() }
                        override fun onSkipToNext() { onNext.invoke() }
                        override fun onSkipToPrevious() { onPrev.invoke() }
                        override fun onStop() { onStop.invoke() }
                    })
                    isActive = true
                }
            }
        } catch (e: Exception) {
            Log.e("TtsNotification", "MediaSession init error: ${e.message}")
        }
    }

    fun updateNotification(
        article: Article,
        isSpeaking: Boolean,
        currentChunkIndex: Int,
        totalChunks: Int
    ) {
        val title = article.title.ifBlank { "Lectura en voz alta" }
        val artist = article.sourceTitle.ifBlank { "wdrss" }

        val playbackState = if (isSpeaking) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
        val position = currentChunkIndex.toLong() * 1000L
        val duration = (totalChunks.coerceAtLeast(1)).toLong() * 1000L

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                mediaSession?.setPlaybackState(
                    PlaybackState.Builder()
                        .setActions(
                            PlaybackState.ACTION_PLAY or
                                    PlaybackState.ACTION_PAUSE or
                                    PlaybackState.ACTION_PLAY_PAUSE or
                                    PlaybackState.ACTION_SKIP_TO_NEXT or
                                    PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                                    PlaybackState.ACTION_STOP
                        )
                        .setState(playbackState, position, 1.0f)
                        .build()
                )

                val metaBuilder = MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, artist)
                    .putString(MediaMetadata.METADATA_KEY_ALBUM, "wdrss Reader")
                    .putLong(MediaMetadata.METADATA_KEY_DURATION, duration)

                mediaSession?.setMetadata(metaBuilder.build())
            }
        } catch (e: Exception) {
            Log.e("TtsNotification", "PlaybackState error: ${e.message}")
        }

        scope.launch {
            var artBitmap: Bitmap? = null
            if (article.image.isNotBlank()) {
                try {
                    val loader = ImageLoader(context)
                    val req = ImageRequest.Builder(context)
                        .data(article.image)
                        .allowHardware(false)
                        .build()
                    val result = loader.execute(req)
                    artBitmap = (result.drawable as? BitmapDrawable)?.bitmap
                } catch (_: Exception) {}
            }

            if (artBitmap != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                try {
                    val updatedMeta = MediaMetadata.Builder()
                        .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                        .putString(MediaMetadata.METADATA_KEY_ARTIST, artist)
                        .putString(MediaMetadata.METADATA_KEY_ALBUM, "wdrss Reader")
                        .putLong(MediaMetadata.METADATA_KEY_DURATION, duration)
                        .putBitmap(MediaMetadata.METADATA_KEY_ART, artBitmap)
                        .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artBitmap)
                        .build()
                    mediaSession?.setMetadata(updatedMeta)
                } catch (_: Exception) {}
            }

            val contentIntent = PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            // Pending intents for Notification Action buttons
            val prevPending = PendingIntent.getBroadcast(
                context, 1,
                Intent(ACTION_PREV).setPackage(context.packageName),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val playPausePending = PendingIntent.getBroadcast(
                context, 2,
                Intent(ACTION_PLAY_PAUSE).apply {
                    setPackage(context.packageName)
                    putExtra("isSpeaking", isSpeaking)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val nextPending = PendingIntent.getBroadcast(
                context, 3,
                Intent(ACTION_NEXT).setPackage(context.packageName),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val stopPending = PendingIntent.getBroadcast(
                context, 4,
                Intent(ACTION_STOP).setPackage(context.packageName),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val playPauseIcon = if (isSpeaking) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
            val playPauseTitle = if (isSpeaking) "Pausa" else "Reproducir"

            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setContentTitle(title)
                .setContentText("$artist • Párrafo ${currentChunkIndex + 1} de $totalChunks")
                .setSubText(artist)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setLargeIcon(artBitmap)
                .setContentIntent(contentIntent)
                .setOngoing(isSpeaking)
                .setOnlyAlertOnce(true)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .addAction(android.R.drawable.ic_media_previous, "Atrás", prevPending)
                .addAction(playPauseIcon, playPauseTitle, playPausePending)
                .addAction(android.R.drawable.ic_media_next, "Adelante", nextPending)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Detener", stopPending)

            val baseNotification = builder.build()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && mediaSession != null) {
                try {
                    val nativeBuilder = Notification.Builder.recoverBuilder(context, baseNotification)
                    val style = Notification.MediaStyle()
                        .setMediaSession(mediaSession?.sessionToken)
                        .setShowActionsInCompactView(0, 1, 2)
                    nativeBuilder.setStyle(style)
                    notificationManager.notify(NOTIFICATION_ID, nativeBuilder.build())
                } catch (_: Exception) {
                    notificationManager.notify(NOTIFICATION_ID, baseNotification)
                }
            } else {
                notificationManager.notify(NOTIFICATION_ID, baseNotification)
            }
        }
    }

    fun dismissNotification() {
        try {
            notificationManager.cancel(NOTIFICATION_ID)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                mediaSession?.setPlaybackState(
                    PlaybackState.Builder()
                        .setState(PlaybackState.STATE_STOPPED, 0L, 0f)
                        .build()
                )
            }
        } catch (_: Exception) {}
    }

    fun release() {
        dismissNotification()
        unregisterReceiver()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            mediaSession?.release()
            mediaSession = null
        }
    }
}
