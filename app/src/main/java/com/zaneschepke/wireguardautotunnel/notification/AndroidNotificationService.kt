package com.zaneschepke.wireguardautotunnel.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager.IMPORTANCE_LOW
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationCompat.Action
import androidx.core.app.NotificationCompat.Builder
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.NotificationManagerCompat.IMPORTANCE_HIGH
import com.zaneschepke.wireguardautotunnel.MainActivity
import com.zaneschepke.wireguardautotunnel.R
import com.zaneschepke.wireguardautotunnel.core.broadcast.NotificationActionReceiver
import com.zaneschepke.wireguardautotunnel.core.lock.AppLockManager
import com.zaneschepke.wireguardautotunnel.core.lock.PinGateActivity
import com.zaneschepke.wireguardautotunnel.domain.enums.NotificationAction
import com.zaneschepke.wireguardautotunnel.notification.NotificationService.Companion.EXTRA_AUTO_UPDATE
import com.zaneschepke.wireguardautotunnel.notification.NotificationService.Companion.EXTRA_ID
import com.zaneschepke.wireguardautotunnel.notification.NotificationService.Companion.EXTRA_OPEN_SUPPORT
import com.zaneschepke.wireguardautotunnel.notification.NotificationService.Companion.EXTRA_SHOW_UPDATE
import com.zaneschepke.wireguardautotunnel.notification.NotificationService.Companion.UPDATE_AVAILABLE_NOTIFICATION_ID
import com.zaneschepke.wireguardautotunnel.notification.NotificationService.Companion.UPDATE_FAILED_NOTIFICATION_ID
import com.zaneschepke.wireguardautotunnel.notification.NotificationService.Companion.UPDATE_READY_NOTIFICATION_ID
import com.zaneschepke.wireguardautotunnel.util.extensions.apkInstallIntent
import java.io.File

class AndroidNotificationService(
    override val context: Context,
    private val appLockManager: AppLockManager,
) : NotificationService {

    private val notificationManager = NotificationManagerCompat.from(context)

    override fun createNotification(
        channel: NotificationChannels,
        title: CharSequence,
        subText: String?,
        actions: Collection<Action>,
        description: String,
        showTimestamp: Boolean,
        onGoing: Boolean,
        onlyAlertOnce: Boolean,
        groupKey: String?,
        isGroupSummary: Boolean,
        style: NotificationCompat.Style?,
        requestPromotedOngoing: Boolean,
        shortCriticalText: String?,
        chronometerBaseMillis: Long?,
        color: Int?,
        smallIcon: Int?,
    ): Notification {
        notificationManager.createNotificationChannel(channel.asChannel())
        return channel
            .asBuilder()
            .apply {
                actions.forEach { addAction(it) }
                setContentTitle(title)
                if (subText != null) setSubText(subText)
                setContentIntent(
                    PendingIntent.getActivity(
                        context,
                        0,
                        Intent(context, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                        PendingIntent.FLAG_IMMUTABLE,
                    ),
                )
                setContentText(description)
                setOnlyAlertOnce(onlyAlertOnce)
                setOngoing(onGoing)
                setShowWhen(showTimestamp)
                setSmallIcon(smallIcon ?: channel.defaultSmallIcon)
                if (color != null) {
                    setColor(color)
                }
                extras.putBoolean("android.app.preferSmallIcon", true)
                if (groupKey != null) {
                    setGroup(groupKey)
                    if (isGroupSummary) {
                        setGroupSummary(true)
                    }
                }
                style?.let { setStyle(it) }
                if (requestPromotedOngoing) {
                    setRequestPromotedOngoing(true)
                }
                shortCriticalText?.let { setShortCriticalText(it) }
                chronometerBaseMillis?.let {
                    setWhen(it)
                    setUsesChronometer(true)
                }
            }
            .build()
    }

    override fun createNotificationAction(
        notificationAction: NotificationAction,
        extraId: Int?,
        authenticationRequired: Boolean,
    ): Action {
        val actionIntent =
            Intent(context, NotificationActionReceiver::class.java).apply {
                action = notificationAction.name
                if (extraId != null) putExtra(EXTRA_ID, extraId)
            }
        val pendingIntent =
            if (appLockManager.state.value.quickControlsLocked) {
                PinGateActivity.pendingIntent(
                    context,
                    extraId ?: 0,
                    PinGateActivity.Action.NOTIFICATION,
                    forwarded = actionIntent,
                )
            } else {
                PendingIntent.getBroadcast(
                    context,
                    extraId ?: 0,
                    actionIntent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
            }
        return Action.Builder(
                R.drawable.qs_logo,
                notificationAction.title(context),
                pendingIntent,
            )
            .setAuthenticationRequired(authenticationRequired)
            .build()
    }

    override fun remove(notificationId: Int) {
        notificationManager.cancel(notificationId)
    }

    override fun show(notificationId: Int, notification: Notification) {
        with(notificationManager) {
            if (
                ActivityCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
            notify(notificationId, notification)
        }
    }

    override fun showUpdateAvailable(version: String) {
        val openIntent =
            PendingIntent.getActivity(
                context,
                UPDATE_AVAILABLE_NOTIFICATION_ID,
                Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    putExtra(EXTRA_OPEN_SUPPORT, true)
                    putExtra(EXTRA_AUTO_UPDATE, true)
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        val updateAction =
            Action.Builder(
                    R.drawable.qs_logo,
                    context.getString(R.string.update),
                    openIntent,
                )
                .build()
        val notification =
            NotificationChannels.App.asBuilder()
                .setContentTitle(context.getString(R.string.update_available))
                .setContentText(context.getString(R.string.update_notification_message, version))
                .setContentIntent(openIntent)
                .setSmallIcon(R.drawable.qs_logo)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .addAction(updateAction)
                .build()
        show(UPDATE_AVAILABLE_NOTIFICATION_ID, notification)
    }

    override fun showUpdateReadyToInstall(apk: File) {
        val installIntent =
            PendingIntent.getActivity(
                context,
                UPDATE_READY_NOTIFICATION_ID,
                context.apkInstallIntent(apk),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        val notification =
            NotificationChannels.App.asBuilder()
                .setContentTitle(context.getString(R.string.update_ready_to_install))
                .setContentText(context.getString(R.string.update_ready_message))
                .setContentIntent(installIntent)
                .setSmallIcon(R.drawable.qs_logo)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .build()
        remove(UPDATE_AVAILABLE_NOTIFICATION_ID)
        show(UPDATE_READY_NOTIFICATION_ID, notification)
    }

    override fun showUpdateDownloadFailed() {
        // Opens Support at the update row, the user decides whether to try again
        val openIntent =
            PendingIntent.getActivity(
                context,
                UPDATE_FAILED_NOTIFICATION_ID,
                Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    putExtra(EXTRA_SHOW_UPDATE, true)
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        val notification =
            NotificationChannels.App.asBuilder()
                .setContentTitle(context.getString(R.string.update_download_failed))
                .setContentIntent(openIntent)
                .setSmallIcon(R.drawable.qs_logo)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .build()
        show(UPDATE_FAILED_NOTIFICATION_ID, notification)
    }

    private fun NotificationChannels.asBuilder(): Builder {
        return when (this) {
            is NotificationChannels.Tunnel.VPN ->
                Builder(context, context.getString(R.string.vpn_channel_id))
            is NotificationChannels.Tunnel.Proxy ->
                Builder(context, context.getString(R.string.proxy_channel_id))
            NotificationChannels.AutoTunnel ->
                Builder(context, context.getString(R.string.auto_tunnel_channel_id))

            NotificationChannels.App -> Builder(context, context.getString(R.string.app_channel_id))
            NotificationChannels.Errors ->
                Builder(context, context.getString(R.string.errors_channel_id))
            NotificationChannels.Events ->
                Builder(context, context.getString(R.string.events_channel_id))
        }
    }

    sealed class NotificationChannels(val channelId: Int, val importance: Int) {
        sealed class Tunnel(channelId: Int, importance: Int) :
            NotificationChannels(channelId, importance) {

            data object VPN :
                Tunnel(channelId = R.string.vpn_channel_id, importance = IMPORTANCE_LOW)

            data object Proxy :
                Tunnel(channelId = R.string.proxy_channel_id, importance = IMPORTANCE_LOW)
        }

        data object AutoTunnel :
            NotificationChannels(
                channelId = R.string.auto_tunnel_channel_id,
                importance = IMPORTANCE_LOW,
            )

        data object Events :
            NotificationChannels(
                channelId = R.string.events_channel_id,
                importance = IMPORTANCE_LOW,
            )

        data object Errors :
            NotificationChannels(
                channelId = R.string.errors_channel_id,
                importance = IMPORTANCE_HIGH,
            )

        data object App :
            NotificationChannels(channelId = R.string.app_channel_id, importance = IMPORTANCE_LOW)

        companion object {
            val all: List<NotificationChannels> =
                listOf(Errors, Events, App, Tunnel.VPN, Tunnel.Proxy, AutoTunnel)
        }
    }

    private val NotificationChannels.defaultSmallIcon: Int
        get() =
            when (this) {
                NotificationChannels.AutoTunnel -> R.drawable.qs_logo_auto
                else -> R.drawable.qs_logo
            }

    fun NotificationChannels.asChannel(): NotificationChannel {
        val [nameResId, descriptionResId] =
            when (this) {
                is NotificationChannels.Tunnel.VPN ->
                    R.string.vpn_channel_name to R.string.vpn_channel_desc
                is NotificationChannels.Tunnel.Proxy ->
                    R.string.proxy_channel_name to R.string.proxy_channel_desc
                NotificationChannels.AutoTunnel ->
                    R.string.auto_tunnel_channel_name to R.string.auto_tunnel_channel_desc
                NotificationChannels.Errors ->
                    R.string.errors_channel_name to R.string.errors_channel_desc
                NotificationChannels.Events ->
                    R.string.events_channel_name to R.string.events_channel_desc
                NotificationChannels.App -> R.string.app_channel_name to R.string.app_channel_desc
            }

        return NotificationChannel(
                context.getString(channelId),
                context.getString(nameResId),
                importance,
            )
            .apply { description = context.getString(descriptionResId) }
    }

    override fun createAllChannels() {
        // Clean old channels, and  a missing id is a no-op. The system refuses a channel with a
        // running
        // foreground service, which no legacy id can have.
        LEGACY_CHANNEL_IDS.forEach {
            val _ = runCatching { notificationManager.deleteNotificationChannel(it) }
        }
        NotificationChannels.all.forEach { channel ->
            notificationManager.createNotificationChannel(channel.asChannel())
        }
    }

    private companion object {
        // Legacy channels that were improperly localized
        val LEGACY_CHANNEL_IDS =
            listOf(
                "Watcher Channel",
                "Beobachter Kanal",
                "Wächterkanal",
                "Watcher Kanaal",
                "Canal del obvervador",
                "Canal de surveillance",
                "Canal de vigia",
                "Canale d'osservazione",
                "İzleyici Kanalı",
                "Kanał strażnika",
                "Saluran Pengamat",
                "Канал наблюдателя",
                "守护者频道",
                "Canal de VPN",
                "Canale VPN",
                "Canal VPN",
                "Kanał VPN",
                "Saluran VPN",
                "VPN Kanaal",
                "VPN Kanal",
                "VPN Kanál",
                "VPN Kanalı",
                "VPN-канал",
                "VPNチャンネル",
                "VPN频道",
                "VPN 频道",
                "Канал VPN",
            )
    }
}
