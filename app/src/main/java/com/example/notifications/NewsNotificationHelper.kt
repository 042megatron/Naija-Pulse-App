package com.example.notifications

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
import com.example.MainActivity
import com.example.R
import com.example.data.local.ArticleEntity
import com.example.data.model.NewsRegion

object NewsNotificationHelper {
    const val CHANNEL_NIGERIA = "channel_nigeria_breaking"
    const val CHANNEL_GLOBAL = "channel_global_flash"
    const val CHANNEL_TRENDS = "channel_trending_alerts"
    const val EXTRA_ARTICLE_ID = "extra_article_id"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val nigeriaChannel = NotificationChannel(
                CHANNEL_NIGERIA,
                context.getString(R.string.notif_channel_nigeria_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notif_channel_nigeria_desc)
                enableVibration(true)
            }

            val globalChannel = NotificationChannel(
                CHANNEL_GLOBAL,
                context.getString(R.string.notif_channel_global_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notif_channel_global_desc)
            }

            val trendsChannel = NotificationChannel(
                CHANNEL_TRENDS,
                context.getString(R.string.notif_channel_trends_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notif_channel_trends_desc)
            }

            manager.createNotificationChannels(listOf(nigeriaChannel, globalChannel, trendsChannel))
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showArticleNotification(
        context: Context,
        article: ArticleEntity,
        reasonBadge: String
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        createChannels(context)

        val channelId = when {
            reasonBadge.startsWith("Watch:") -> CHANNEL_TRENDS
            article.region == NewsRegion.NIGERIA.name -> CHANNEL_NIGERIA
            else -> CHANNEL_GLOBAL
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_ARTICLE_ID, article.id)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            article.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notif_pulse)
            .setContentTitle("$reasonBadge · ${article.sourceName}")
            .setContentText(article.title)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("${article.title}\n\n${article.summary.take(180)}")
            )
            .setPriority(
                if (channelId == CHANNEL_NIGERIA) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_DEFAULT
            )
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setColor(ContextCompat.getColor(context, R.color.emerald_primary))
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(article.id.hashCode(), notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun showTestNotification(context: Context, latestArticle: ArticleEntity?): Boolean {
        if (!hasNotificationPermission(context)) return false
        createChannels(context)

        val title = latestArticle?.title
            ?: "Real-time Nigerian & global news alerts are active on NaijaPulse."
        val source = latestArticle?.sourceName ?: "NaijaPulse Alert Engine"
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (latestArticle != null) {
                putExtra(EXTRA_ARTICLE_ID, latestArticle.id)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            4040,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_NIGERIA)
            .setSmallIcon(R.drawable.ic_notif_pulse)
            .setContentTitle("NaijaPulse Alert Ready · $source")
            .setContentText(title)
            .setStyle(NotificationCompat.BigTextStyle().bigText(title))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setColor(ContextCompat.getColor(context, R.color.emerald_primary))
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(4040, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
