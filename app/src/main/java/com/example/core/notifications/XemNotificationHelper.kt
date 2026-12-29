package com.example.core.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.core.security.NemAddressValidator

/**
 * Posts high-priority system notifications for incoming and outgoing NEM (XEM) transactions
 * with the custom NEM watercolor logo (large icon), crisp white silhouette small icon,
 * vibration, and default notification sound.
 *
 * Uses separate sound and silent notification channels so toggling sound works reliably
 * on Android 8.0+ (where channel sound settings are immutable after creation).
 */
class XemNotificationHelper(private val context: Context) {

    companion object {
        const val CHANNEL_SOUND_ID = "xemvault_tx_sound"
        const val CHANNEL_SILENT_ID = "xemvault_tx_silent"
        private const val TEST_NOTIFICATION_ID = 900_001
        private val VIBRATION_PATTERN = longArrayOf(0L, 180L, 90L, 180L)
        private const val ACCENT_COLOR_TEAL = 0xFF00B8A9.toInt()
    }

    private val appContext = context.applicationContext
    private val largeLogoBitmap: Bitmap? by lazy {
        runCatching {
            BitmapFactory.decodeResource(appContext.resources, R.drawable.ic_nem_notif_logo)
        }.getOrNull()
    }

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = appContext.getSystemService(NotificationManager::class.java) ?: return

        if (manager.getNotificationChannel(CHANNEL_SOUND_ID) == null) {
            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val soundChannel = NotificationChannel(
                CHANNEL_SOUND_ID,
                "Transaksi Koin XEM (Suara)",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Notifikasi dengan suara saat ada koin XEM masuk atau terkirim."
                enableLights(true)
                lightColor = ACCENT_COLOR_TEAL
                enableVibration(true)
                vibrationPattern = VIBRATION_PATTERN
                setSound(soundUri, audioAttrs)
                setShowBadge(true)
            }
            manager.createNotificationChannel(soundChannel)
        }

        if (manager.getNotificationChannel(CHANNEL_SILENT_ID) == null) {
            val silentChannel = NotificationChannel(
                CHANNEL_SILENT_ID,
                "Transaksi Koin XEM (Senyap)",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Notifikasi tanpa suara saat ada koin XEM masuk atau terkirim."
                enableLights(true)
                lightColor = ACCENT_COLOR_TEAL
                enableVibration(false)
                setSound(null, null)
                setShowBadge(true)
            }
            manager.createNotificationChannel(silentChannel)
        }
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(appContext).areNotificationsEnabled()
        }
    }

    fun notifyIncomingXem(
        amountMicro: Long,
        senderAddress: String,
        txHash: String,
        message: String = "",
        soundEnabled: Boolean = true,
    ): Boolean {
        val formattedAmt = NemAddressValidator.formatMicroXem(amountMicro, 6, showUnit = true)
        val shortSender = NemAddressValidator.shortenAddress(senderAddress).ifBlank { "Jaringan NEM" }
        val cleanMsg = message.trim()
        val body = if (cleanMsg.isNotEmpty()) {
            "Dari $shortSender • \"$cleanMsg\""
        } else {
            "Dari $shortSender • Masuk ke wallet Anda"
        }
        return postTransactionNotification(
            notificationId = stableNotificationId("IN_$txHash"),
            title = "Koin Masuk: +$formattedAmt",
            body = body,
            soundEnabled = soundEnabled,
        )
    }

    fun notifyOutgoingXem(
        amountMicro: Long,
        recipientAddress: String,
        txHash: String,
        message: String = "",
        soundEnabled: Boolean = true,
    ): Boolean {
        val formattedAmt = NemAddressValidator.formatMicroXem(amountMicro, 6, showUnit = true)
        val shortRecipient = NemAddressValidator.shortenAddress(recipientAddress).ifBlank { "Alamat tujuan" }
        val cleanMsg = message.trim()
        val body = if (cleanMsg.isNotEmpty()) {
            "Ke $shortRecipient • \"$cleanMsg\""
        } else {
            "Ke $shortRecipient • Berhasil disiarkan"
        }
        return postTransactionNotification(
            notificationId = stableNotificationId("OUT_$txHash"),
            title = "Koin Terkirim: -$formattedAmt",
            body = body,
            soundEnabled = soundEnabled,
        )
    }

    fun notifyTest(soundEnabled: Boolean = true): Boolean {
        return postTransactionNotification(
            notificationId = TEST_NOTIFICATION_ID,
            title = "Notifikasi XemVault Aktif",
            body = if (soundEnabled) {
                "Contoh notifikasi koin masuk & kirim dengan suara serta logo NEM."
            } else {
                "Contoh notifikasi koin masuk & kirim (mode senyap) dengan logo NEM."
            },
            soundEnabled = soundEnabled,
        )
    }

    private fun postTransactionNotification(
        notificationId: Int,
        title: String,
        body: String,
        soundEnabled: Boolean,
    ): Boolean {
        ensureChannels()
        if (!hasNotificationPermission()) return false

        val openIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val channelId = if (soundEnabled) CHANNEL_SOUND_ID else CHANNEL_SILENT_ID
        val builder = NotificationCompat.Builder(appContext, channelId)
            .setSmallIcon(R.drawable.ic_stat_nem)
            .setColor(ACCENT_COLOR_TEAL)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        largeLogoBitmap?.let { builder.setLargeIcon(it) }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            if (soundEnabled) {
                builder.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
                builder.setVibrate(VIBRATION_PATTERN)
            } else {
                builder.setSilent(true)
            }
        } else if (!soundEnabled) {
            builder.setSilent(true)
        }

        return runCatching {
            NotificationManagerCompat.from(appContext).notify(notificationId, builder.build())
            true
        }.getOrDefault(false)
    }

    private fun stableNotificationId(key: String): Int {
        val raw = key.hashCode() and 0x7FFFFFFF
        return if (raw == TEST_NOTIFICATION_ID || raw == 0) raw + 1 else raw
    }
}
