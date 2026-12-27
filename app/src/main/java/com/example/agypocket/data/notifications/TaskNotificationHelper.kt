package com.example.agypocket.data.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.agypocket.MainActivity

/**
 * Posts high-priority Android Heads-Up notifications when a desktop Antigravity task completes.
 */
object TaskNotificationHelper {
    const val CHANNEL_ID = "agypocket_task_done"
    const val EXTRA_CONVERSATION_ID = "agypocket_open_conversation_id"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "任务完成提醒",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "当电脑端 Antigravity 任务执行完成后弹出通知提醒"
            enableVibration(true)
            enableLights(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun showTaskCompletedNotification(
        context: Context,
        conversationId: String,
        title: String,
        projectName: String,
        preview: String,
    ) {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (conversationId.isNotBlank()) {
                putExtra(EXTRA_CONVERSATION_ID, conversationId)
            }
        }
        val reqCode = (conversationId.hashCode() and 0x7fffffff).coerceAtLeast(1)
        val pendingIntent = PendingIntent.getActivity(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val displayTitle = buildString {
            append("任务已完成")
            if (projectName.isNotBlank()) {
                append(" · ")
                append(projectName)
            }
        }
        val contentBody = buildString {
            if (title.isNotBlank()) {
                append(title)
                if (preview.isNotBlank()) append("：")
            }
            append(preview.ifBlank { "点击查看最新回复" })
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(displayTitle)
            .setContentText(contentBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentBody))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(reqCode, notification)
        }
    }
}
