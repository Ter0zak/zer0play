package app.winters.octo.offline

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import androidx.annotation.VisibleForTesting
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.winters.octo.design.OctoIcons
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// Live status of the active offline download queue shown in DownloadService's notification.
data class DownloadServiceState(
    val active: Boolean = false,
    val remaining: Int = 0,
    val currentTitle: String? = null,
    val currentArtist: String? = null,
    val progress: Float = 0f,
)

// What DownloadService observes.
interface DownloadSource {
    val serviceState: StateFlow<DownloadServiceState>
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface DownloadServiceEntry {
    fun offlineDownloads(): OfflineDownloads
}

internal fun downloadNoticeTitle(remaining: Int): String = when {
    remaining == 1 -> "Downloading 1 song"
    remaining > 1 -> "Downloading · $remaining left"
    else -> "Downloading"
}

internal fun downloadNoticeText(title: String?, artist: String?): String? {
    val cleanTitle = title?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val cleanArtist = artist?.trim()?.takeIf { it.isNotEmpty() }
    return if (cleanArtist != null) "$cleanTitle · $cleanArtist" else cleanTitle
}

internal fun downloadProgressPercent(progress: Float): Int =
    (progress * DownloadNotices.PROGRESS_MAX).roundToInt().coerceIn(0, DownloadNotices.PROGRESS_MAX)

private data class DownloadNoticeKey(val remaining: Int, val text: String?, val percent: Int)

private fun noticeKey(state: DownloadServiceState): DownloadNoticeKey = DownloadNoticeKey(
    remaining = state.remaining,
    text = downloadNoticeText(state.currentTitle, state.currentArtist),
    percent = downloadProgressPercent(state.progress),
)

internal object DownloadNotices {
    const val CHANNEL = "offline_downloads"
    const val NOTICE_ID = 4_211
    const val PROGRESS_MAX = 100

    fun canPost(context: Context): Boolean =
        (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    // Quiet channel: no sound or vibration.
    fun channel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL) != null) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Offline downloads", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Progress while songs download for offline listening"
                setSound(null, null)
                enableVibration(false)
            },
        )
    }

    fun progress(context: Context, state: DownloadServiceState): Notification {
        val text = downloadNoticeText(state.currentTitle, state.currentArtist)
        val percent = downloadProgressPercent(state.progress)
        return base(context)
            .setContentTitle(downloadNoticeTitle(state.remaining))
            .apply { if (text != null) setContentText(text) }
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setProgress(PROGRESS_MAX, percent, false)
            .build()
    }

    fun starting(context: Context): Notification =
        base(context)
            .setContentTitle(downloadNoticeTitle(0))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setProgress(PROGRESS_MAX, 0, true)
            .build()

    fun post(context: Context, id: Int, notification: Notification) {
        if (!canPost(context)) return
        channel(context)
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (e: SecurityException) {
            // Permission revoked between check and post.
        }
    }

    private fun base(context: Context): NotificationCompat.Builder =
        NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(OctoIcons.Download)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(open(context))

    private fun open(context: Context): PendingIntent? {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
        return PendingIntent.getActivity(context, 0, launch, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
}

// Minimum gap between progress-only notification updates on the same track.
private const val NOTICE_UPDATE_MIN_MS = 500L

// Keeps offline downloads running reliably in the background with a live
// progress notification. Follows OfflineDownloads.serviceState and stops itself
// as soon as no active download remains (or Android's dataSync timeout fires).
class DownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var downloads: DownloadSource
    private var lastStartId = 0
    private var shown: DownloadNoticeKey? = null
    private var lastPostedAtMs = 0L
    private var timedOut = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        up = true
        downloads = source(applicationContext)
        DownloadNotices.channel(this)
        enterForeground()
        scope.launch {
            downloads.serviceState.collect { state ->
                if (!state.active) {
                    stop(lastStartId)
                } else {
                    show(state)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        stopping = false
        enterForeground()
        if (timedOut || !downloads.serviceState.value.active) stop(startId)
        return START_NOT_STICKY
    }

    // Android 15+ dataSync time limit reached: stop cleanly so the system
    // never throws a timeout crash.
    override fun onTimeout(startId: Int, fgsType: Int) {
        timedOut = true
        stop(lastStartId)
    }

    override fun onDestroy() {
        up = false
        stopping = false
        scope.cancel()
        super.onDestroy()
    }

    private fun stop(startId: Int) {
        stopping = true
        stopSelf(startId)
    }

    private fun enterForeground() {
        val state = downloads.serviceState.value
        val notice = if (state.active) DownloadNotices.progress(this, state) else DownloadNotices.starting(this)
        try {
            ServiceCompat.startForeground(this, DownloadNotices.NOTICE_ID, notice, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            if (state.active) {
                shown = noticeKey(state)
                lastPostedAtMs = SystemClock.elapsedRealtime()
            }
        } catch (e: IllegalStateException) {
            // Includes ForegroundServiceStartNotAllowedException on Android 12+.
            Log.w("Octo", "download notice not shown: ${e.javaClass.simpleName}")
            stop(lastStartId)
        } catch (e: SecurityException) {
            Log.w("Octo", "download notice not shown: ${e.javaClass.simpleName}")
            stop(lastStartId)
        }
    }

    private fun show(state: DownloadServiceState) {
        if (timedOut) return
        val key = noticeKey(state)
        val previous = shown
        if (key == previous) return
        val now = SystemClock.elapsedRealtime()
        val sameTrack = previous != null && previous.remaining == key.remaining && previous.text == key.text
        if (sameTrack && now - lastPostedAtMs < NOTICE_UPDATE_MIN_MS) return
        shown = key
        lastPostedAtMs = now
        DownloadNotices.post(this, DownloadNotices.NOTICE_ID, DownloadNotices.progress(this, state))
    }

    companion object {
        @Volatile var up = false
            private set

        @Volatile private var stopping = false

        val keeping: Boolean get() = up && !stopping

        @VisibleForTesting
        internal var source: (Context) -> DownloadSource = {
            EntryPointAccessors.fromApplication(it, DownloadServiceEntry::class.java).offlineDownloads()
        }
    }
}
