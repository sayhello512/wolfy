package com.example.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.WolfyAppContainer
import com.example.data.FormatUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class DownloadService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var monitorStarted = false

    companion object {
        fun notifyCompleted(context: Context, fileName: String, sizeBytes: Long, idKey: String) {
            val engine = WolfyAppContainer.get(context).downloadEngine
            if (!engine.settings.value.showDownloadPopups) return
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    COMPLETED_CHANNEL_ID,
                    "Completed Downloads",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Alerts when downloads finish"
                    setShowBadge(true)
                }
                nm.createNotificationChannel(channel)
            }
            val openIntent = PendingIntent.getActivity(
                context,
                (idKey.hashCode() and 0x7FFFFFFF) + 1000,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(MainActivity.EXTRA_OPEN_TAB, "downloads")
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val sizeText = if (sizeBytes > 0L) FormatUtils.formatBytes(sizeBytes) else ""
            val body = if (sizeText.isNotBlank()) "$fileName • $sizeText" else fileName
            val notif = NotificationCompat.Builder(context, COMPLETED_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("Download complete")
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .setContentIntent(openIntent)
                .build()
            val notifId = (idKey.hashCode() and 0x00FFFFFF) + 5000
            runCatching { nm.notify(notifId, notif) }
        }

        const val COMPLETED_CHANNEL_ID = "wolfy_downloads_completed_channel"
        const val CHANNEL_ID = "wolfy_downloads_channel"
        private const val NOTIFICATION_ID = 4102
        const val ACTION_UPDATE = "com.example.wolfy.ACTION_UPDATE"
        const val ACTION_PAUSE_ALL = "com.example.wolfy.ACTION_PAUSE_ALL"

        fun startOrUpdate(context: Context) {
            val activeCount = WolfyAppContainer.get(context).downloadEngine.activeDownloadCount()
            if (activeCount <= 0) return
            val intent = Intent(context, DownloadService::class.java).setAction(ACTION_UPDATE)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val engine = WolfyAppContainer.get(this).downloadEngine
        if (intent?.action == ACTION_PAUSE_ALL) {
            engine.pauseAll()
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification(engine)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }

        if (!monitorStarted) {
            monitorStarted = true
            scope.launch {
                val nm = getSystemService(NotificationManager::class.java)
                while (true) {
                    val active = engine.downloads.value.filter { it.isActive }
                    if (active.isEmpty()) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                        break
                    }
                    nm?.notify(NOTIFICATION_ID, buildNotification(engine))
                    delay(1000L)
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun buildNotification(engine: DownloadEngine): Notification {
        val active = engine.downloads.value.filter { it.isActive }
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(MainActivity.EXTRA_OPEN_TAB, "downloads")
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val pauseIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, DownloadService::class.java).setAction(ACTION_PAUSE_ALL),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val showPopups = engine.settings.value.showDownloadPopups
        val totalSpeed = active.sumOf { it.speedBytesPerSec }
        val lead = active.firstOrNull()
        val pct = if (lead != null && lead.totalBytes > 0L) (lead.progress * 100).toInt().coerceIn(0, 100) else 0
        val eta = lead?.let { FormatUtils.formatEta(it.etaSeconds) } ?: "—"
        val headerTitle = when {
            active.isEmpty() -> "↓ Wolfy • Idle"
            active.size == 1 -> "↓ Wolfy • Downloading"
            else -> "↓ Wolfy • ${active.size} Downloading"
        }
        val fileLabel = lead?.fileName ?: "Downloading…"
        val sizeLeft = when {
            lead != null && lead.totalBytes > 0L ->
                "$pct% • ${FormatUtils.formatBytes(lead.downloadedBytes)} / ${FormatUtils.formatBytes(lead.totalBytes)}"
            lead != null -> FormatUtils.formatBytes(lead.downloadedBytes)
            else -> "Preparing…"
        }
        val speedLabel = FormatUtils.formatSpeed(totalSpeed)
        val metricsLine = "$sizeLeft • $speedLabel"

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(if (showPopups) fileLabel else "Wolfy")
            .setContentText(if (showPopups) "$speedLabel • $pct% • ETA $eta" else "Downloading in background")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(!showPopups)
            .setPriority(if (showPopups) NotificationCompat.PRIORITY_DEFAULT else NotificationCompat.PRIORITY_MIN)
            .setContentIntent(openIntent)

        if (showPopups) {
            val rv = RemoteViews(packageName, R.layout.notification_wolfy_design5).apply {
                setTextViewText(R.id.notif_file_name, fileLabel)
                setTextViewText(R.id.notif_metrics_left, metricsLine)
                setTextViewText(R.id.notif_eta_right, if (eta != "—") "ETA $eta" else "ETA —")
                val segIds = intArrayOf(
                    R.id.notif_seg_1,
                    R.id.notif_seg_2,
                    R.id.notif_seg_3,
                    R.id.notif_seg_4,
                    R.id.notif_seg_5
                )
                val filledCount = ((pct + 10) / 20).coerceIn(0, 5)
                for (i in segIds.indices) {
                    setImageViewResource(
                        segIds[i],
                        if (i < filledCount) R.drawable.notif_seg_filled else R.drawable.notif_seg_empty
                    )
                }
                setOnClickPendingIntent(R.id.notif_btn_pause, pauseIntent)
                setOnClickPendingIntent(R.id.notif_btn_open, openIntent)
            }
            // No DecoratedCustomViewStyle -> full-width clean layout with no side blue icon box
            builder
                .setCustomContentView(rv)
                .setCustomBigContentView(rv)
        }
        return builder.build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_downloads),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_downloads_desc)
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
