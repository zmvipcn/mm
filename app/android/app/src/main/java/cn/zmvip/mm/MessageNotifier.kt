package cn.zmvip.mm

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import cn.zmvip.mm.call.IncomingCall
import cn.zmvip.mm.data.Conversation
import cn.zmvip.mm.data.Message

object MessageNotifier {
    private const val CHANNEL_ID = "mm_messages"
    private const val CHANNEL_NAME = "聊天消息"
    private const val GROUP_KEY = "mm_messages"
    private const val CALL_CHANNEL_ID = "mm_calls"
    private const val CALL_CHANNEL_NAME = "语音视频来电"
    private const val CALL_PUSH_CHANNEL_ID = "mm_calls_push_v2"
    private const val CALL_PUSH_CHANNEL_NAME = "语音视频来电推送"
    private const val CALL_PUSH_PREFS = "mm_call_push_channel"
    private const val CALL_PUSH_VERSION_KEY = "version"
    private const val CALL_PUSH_CHANNEL_VERSION = 6
    private const val CALL_NOTIFY_ID = 2000001
    private const val CALL_FALLBACK_NOTIFY_ID = 2000002
    private const val CALL_RING_NOTIFY_ID = 2000003

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "接收好友和订阅号的新消息"
            enableLights(true)
            enableVibration(true)
            setShowBadge(true)
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        }
        manager.createNotificationChannel(channel)
        ensureCallChannel(context)
        ensureCallPushChannel(context)
    }

    @SuppressLint("MissingPermission")
    fun notifyMessage(
        context: Context,
        conversation: Conversation?,
        message: Message,
        totalUnread: Int
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        ensureChannel(context)
        val conversationId = message.conversationId
        val title = conversation?.title?.takeIf { it.isNotBlank() }
            ?: message.senderName?.takeIf { it.isNotBlank() }
            ?: "MM 消息"
        val body = preview(message)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("conversation_id", conversationId)
        }
        val pending = PendingIntent.getActivity(
            context,
            conversationId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val publicVersion = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("MM 消息")
            .setContentText("你收到一条新消息")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setGroup(GROUP_KEY)
            .setNumber(totalUnread.coerceAtLeast(1))
            .setSubText(if (totalUnread > 1) "$totalUnread 条未读" else null)
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setContentIntent(pending)
            .build()
        NotificationManagerCompat.from(context).notify(conversationId.toInt(), notification)
    }

    fun cancel(context: Context, conversationId: Long) {
        NotificationManagerCompat.from(context).cancel(conversationId.toInt())
    }

    fun cancelForRead(context: Context, conversations: List<Conversation>) {
        conversations.filter { it.unreadCount <= 0 }.forEach { cancel(context, it.id) }
    }

    fun clearAll(context: Context) {
        NotificationManagerCompat.from(context).cancelAll()
    }

    private fun ensureCallChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CALL_CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CALL_CHANNEL_ID,
            CALL_CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "语音或视频通话来电提醒"
            enableVibration(true)
            setShowBadge(false)
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    private fun ensureCallPushChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val prefs = context.getSharedPreferences(CALL_PUSH_PREFS, Context.MODE_PRIVATE)
        val channelVersion = prefs.getInt(CALL_PUSH_VERSION_KEY, 0)
        val existing = manager.getNotificationChannel(CALL_PUSH_CHANNEL_ID)
        val policyGranted = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            manager.isNotificationPolicyAccessGranted
        val canBypassDnd = existing?.canBypassDnd() == true
        val upToDate = channelVersion >= CALL_PUSH_CHANNEL_VERSION &&
            existing != null && (!policyGranted || canBypassDnd)
        if (upToDate) return
        if (existing != null) {
            manager.deleteNotificationChannel(CALL_PUSH_CHANNEL_ID)
        }
        val soundUri = resolveCallRingtoneUri(context)
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val channel = NotificationChannel(
            CALL_PUSH_CHANNEL_ID,
            CALL_PUSH_CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "后台收到语音或视频来电时的铃声提醒"
            setSound(soundUri, attrs)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 1000, 800, 1000)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            if (policyGranted) {
                runCatching { setBypassDnd(true) }
            }
        }
        manager.createNotificationChannel(channel)
        prefs.edit().putInt(CALL_PUSH_VERSION_KEY, CALL_PUSH_CHANNEL_VERSION).apply()
    }

    private fun resolveCallRingtoneUri(context: Context): android.net.Uri {
        runCatching {
            RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE)
        }.getOrNull()?.let { return it }
        runCatching {
            android.provider.Settings.System.DEFAULT_RINGTONE_URI
        }.getOrNull()?.let { return it }
        return android.provider.Settings.System.DEFAULT_NOTIFICATION_URI
    }

    @SuppressLint("MissingPermission")
    fun notifyIncomingCall(context: Context, call: IncomingCall) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        ensureCallChannel(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("conversation_id", call.conversationId)
        }
        val pending = PendingIntent.getActivity(
            context,
            CALL_NOTIFY_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = if (call.video) "视频通话邀请" else "语音通话邀请"
        val notification = NotificationCompat.Builder(context, CALL_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText("${call.peerName} 正在呼叫…")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(pending, true)
            .setContentIntent(pending)
            .build()
        NotificationManagerCompat.from(context).notify(CALL_NOTIFY_ID, notification)
    }

    @SuppressLint("MissingPermission")
    fun notifyIncomingCallPush(
        context: Context,
        callId: String,
        conversationId: Long,
        video: Boolean,
        peerName: String,
        fromUid: Int
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        ensureChannel(context)
        val uri = android.net.Uri.parse(
            "mm://open?conversation_id=$conversationId&call_id=$callId&action=incoming"
        )
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            data = uri
            putExtra("conversation_id", conversationId)
            putExtra("call_id", callId)
            putExtra("call_incoming", true)
            putExtra("from_uid", fromUid)
        }
        val pending = PendingIntent.getActivity(
            context,
            CALL_NOTIFY_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = if (video) "视频通话邀请" else "语音通话邀请"
        val notification = NotificationCompat.Builder(context, CALL_PUSH_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText("$peerName 正在呼叫…")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(pending)
            .setFullScreenIntent(pending, true)
            .build()
        val manager = NotificationManagerCompat.from(context)
        manager.cancel(CALL_FALLBACK_NOTIFY_ID)
        manager.notify(CALL_RING_NOTIFY_ID, notification)
        val appContext = context.applicationContext
        val handler = Handler(Looper.getMainLooper())
        for (delay in longArrayOf(0L, 800L, 2_000L, 4_000L, 8_000L)) {
            handler.postDelayed({
                runCatching {
                    NotificationManagerCompat.from(appContext).cancel(CALL_FALLBACK_NOTIFY_ID)
                }
            }, delay)
        }
    }

    @SuppressLint("MissingPermission")
    fun deviceState(context: Context): String {
        val manager = context.getSystemService(android.app.NotificationManager::class.java)
        val nm = NotificationManagerCompat.from(context)
        val channel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager?.getNotificationChannel(CALL_PUSH_CHANNEL_ID)
        } else null
        val channelInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            "chImp=${channel?.importance},chSound=${channel?.sound},chVib=${channel?.shouldVibrate()},canBypass=${channel?.canBypassDnd()}"
        } else "chImp=-,chSound=-,chVib=-,canBypass=-"
        val policyAccess = runCatching {
            manager?.isNotificationPolicyAccessGranted
        }.getOrNull()
        val dnd = runCatching { manager?.currentInterruptionFilter }.getOrNull()
        val audio = context.getSystemService(android.media.AudioManager::class.java)
        val ringer = runCatching { audio?.ringerMode }.getOrNull()
        val power = context.getSystemService(android.os.PowerManager::class.java)
        val batt = runCatching {
            power?.isIgnoringBatteryOptimizations(context.packageName)
        }.getOrNull()
        return "dev notif=${nm.areNotificationsEnabled()} $channelInfo policy=$policyAccess ringer=$ringer dnd=$dnd batt=$batt"
    }

    fun cancelIncomingCall(context: Context) {
        val manager = NotificationManagerCompat.from(context)
        manager.cancel(CALL_NOTIFY_ID)
        manager.cancel(CALL_FALLBACK_NOTIFY_ID)
        manager.cancel(CALL_RING_NOTIFY_ID)
    }

    private fun preview(message: Message): String = when (message.type) {
        "image" -> "[图片]"
        "video" -> "[视频]"
        "file" -> "[文件]"
        "sticker" -> "[表情]"
        "audio" -> "[语音]"
        else -> message.content.ifBlank { "你收到一条新消息" }
    }
}
