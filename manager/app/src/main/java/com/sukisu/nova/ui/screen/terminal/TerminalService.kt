package com.sukisu.nova.ui.screen.terminal

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.net.wifi.WifiManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.sukisu.nova.R
import com.sukisu.nova.ksuApp

// Only sessions explicitly pinned from the terminal menu are kept in the foreground.
class TerminalService : Service() {
    private var cpu: PowerManager.WakeLock? = null
    private var wifi: WifiManager.WifiLock? = null

    override fun onBind(intent: Intent) = null

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                NotificationChannel(CHANNEL, getString(R.string.terminal_title), NotificationManager.IMPORTANCE_LOW),
            )
        }
    }

    private fun action(name: String) = PendingIntent.getService(
        this, 0, Intent(this, TerminalService::class.java).setAction(name),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun releaseLocks() {
        cpu?.let { if (it.isHeld) it.release() }
        wifi?.let { if (it.isHeld) it.release() }
        cpu = null
        wifi = null
    }

    @Suppress("DEPRECATION")
    private fun toggleLocks() {
        if (cpu?.isHeld == true) {
            releaseLocks()
            return
        }
        runCatching {
            cpu = getSystemService(PowerManager::class.java)?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "WaguriSU:Terminal")
            cpu?.acquire()
            wifi = applicationContext.getSystemService(WifiManager::class.java)
                ?.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "WaguriSU:Terminal")
            wifi?.acquire()
        }.onFailure { releaseLocks() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) {
            sessions.values.toList().forEach { it() }
        }
        if (sessions.isEmpty()) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == LOCK) toggleLocks()
        val lockLabel = if (cpu?.isHeld == true) R.string.terminal_release_lock else R.string.terminal_acquire_lock
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(getString(R.string.terminal_title))
            .setContentText(getString(R.string.terminal_keep_running))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(0, getString(lockLabel), action(LOCK))
            .addAction(0, getString(R.string.terminal_stop_pinned), action(STOP))
            .build()
        startForeground(7306, notification)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        releaseLocks()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "terminal_sessions"
        private const val LOCK = "terminal.toggleLock"
        private const val STOP = "terminal.stopPinned"
        private val sessions = mutableMapOf<Any, () -> Unit>()

        // Both the service and the session lifecycle callbacks run on the main thread.
        fun pin(token: Any, stop: () -> Unit): Boolean {
            sessions[token] = stop
            return runCatching {
                ContextCompat.startForegroundService(ksuApp, Intent(ksuApp, TerminalService::class.java))
                true
            }.getOrElse {
                sessions.remove(token)
                false
            }
        }

        fun unpin(token: Any) {
            if (sessions.remove(token) != null && sessions.isEmpty()) {
                ksuApp.stopService(Intent(ksuApp, TerminalService::class.java))
            }
        }
    }
}
