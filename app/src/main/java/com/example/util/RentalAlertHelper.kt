package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R

object RentalAlertHelper {
    private const val CHANNEL_ID = "alifia_rental_timers"
    private const val CHANNEL_NAME = "Alarm Waktu Rental"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Notifikasi saat waktu monitor tinggal 5 menit atau sudah habis"
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 300, 150, 300)
                }
                manager.createNotificationChannel(channel)
            }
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

    fun notifyTimerWarning(context: Context, monitorId: Int, monitorName: String, customerName: String) {
        ensureChannel(context)
        playAlertFeedback(context, urgent = false)
        if (!hasNotificationPermission(context)) return

        val customerText = if (customerName.isNotBlank()) " ($customerName)" else ""
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("$monitorName tinggal 5 menit")
            .setContentText("Sesi rental$customerText hampir selesai. Siapkan perpanjangan atau checkout.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(1000 + monitorId, notification)
        }
    }

    fun notifyTimerFinished(context: Context, monitorId: Int, monitorName: String, customerName: String) {
        ensureChannel(context)
        playAlertFeedback(context, urgent = true)
        if (!hasNotificationPermission(context)) return

        val customerText = if (customerName.isNotBlank()) " ($customerName)" else ""
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("WAKTU HABIS: $monitorName")
            .setContentText("Sesi rental$customerText sudah selesai. Ketuk untuk tambah waktu atau bayar.")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(2000 + monitorId, notification)
        }
    }

    private fun playAlertFeedback(context: Context, urgent: Boolean) {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator != null && vibrator.hasVibrator()) {
                val pattern = if (urgent) longArrayOf(0, 400, 150, 400, 150, 400) else longArrayOf(0, 220, 120, 220)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(pattern, -1)
                }
            }
        }
        runCatching {
            val uri = RingtoneManager.getDefaultUri(
                if (urgent) RingtoneManager.TYPE_ALARM else RingtoneManager.TYPE_NOTIFICATION
            ) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            RingtoneManager.getRingtone(context, uri)?.play()
        }
    }
}
