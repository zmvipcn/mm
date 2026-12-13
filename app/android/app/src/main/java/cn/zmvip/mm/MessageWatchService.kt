package cn.zmvip.mm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import cn.zmvip.mm.data.ApiClient
import cn.zmvip.mm.data.LocalCache
import cn.zmvip.mm.data.MmRepository
import cn.zmvip.mm.data.SessionStore
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MessageWatchService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var store: SessionStore
    private lateinit var repo: MmRepository
    private lateinit var cache: LocalCache
    private val seen = mutableMapOf<Long, Long>()

    override fun onCreate() {
        super.onCreate()
        store = SessionStore(this)
        repo = MmRepository(store)
        cache = LocalCache(this)
        ensureServiceChannel()
        startAsForeground()
        scope.launch { watch() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun watch() {
        val user = store.user()
        if (user == null || store.token.isNullOrBlank()) {
            NotificationManagerCompat.from(this).cancel(SERVICE_NOTIFICATION_ID)
            stopSelf()
            return
        }
        loadSeen(user.uid)
        runCatching { cache.loadConversations(user.uid) }.getOrDefault(emptyList()).forEach { conv ->
            val cachedLast = conv.lastMessage?.id ?: return@forEach
            seen[conv.id] = maxOf(seen[conv.id] ?: 0L, cachedLast)
        }
        var firstPoll = seen.isEmpty()
        while (scope.isActive) {
            val token = store.token
            if (token.isNullOrBlank()) {
                stopSelf()
                return
            }
            ApiClient.token = token
            try {
                val list = repo.conversations()
                val totalUnread = list.sumOf { it.unreadCount }
                list.forEach { conv ->
                    val last = conv.lastMessage ?: return@forEach
                    val previous = seen[conv.id] ?: 0L
                    if (!firstPoll && last.id > previous && last.senderUid != user.uid &&
                        conv.unreadCount > 0
                    ) {
                        MessageNotifier.notifyMessage(this, conv, last, totalUnread)
                    }
                    seen[conv.id] = last.id
                }
                firstPoll = false
                saveSeen(user.uid)
            } catch (_: Exception) {
            }
            delay(8_000L)
        }
    }

    private fun startAsForeground() {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, SERVICE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("MM 正在接收消息")
            .setContentText("后台保持消息连接，点击返回应用")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setContentIntent(pending)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                SERVICE_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(SERVICE_NOTIFICATION_ID, notification)
        }
    }

    private fun ensureServiceChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            SERVICE_CHANNEL_ID,
            "后台消息服务",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "保持后台消息接收"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun loadSeen(uid: Int) {
        val raw = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("seen_$uid", null) ?: return
        runCatching {
            val type = object : TypeToken<Map<Long, Long>>() {}.type
            val map: Map<Long, Long> = ApiClient.gson.fromJson(raw, type) ?: emptyMap()
            seen.putAll(map)
        }
    }

    private fun saveSeen(uid: Int) {
        getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("seen_$uid", ApiClient.gson.toJson(seen))
            .apply()
    }

    companion object {
        private const val SERVICE_CHANNEL_ID = "mm_background"
        private const val SERVICE_NOTIFICATION_ID = 9_001
        private const val PREFS = "mm_watch"
    }
}
