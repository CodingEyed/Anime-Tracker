package com.example.animetracker.notification

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.animetracker.MainActivity
import com.example.animetracker.data.Anime
import com.example.animetracker.data.AiringDay

class AnimeAlarmReceiver : BroadcastReceiver() {

  companion object {
    const val CHANNEL_ID = "anime_airing_reminders"
    const val CHANNEL_NAME = "Anime Airing Reminders"
    const val CHANNEL_DESC = "Notifications when your tracked anime is airing"
  }

  @SuppressLint("MissingPermission")
  override fun onReceive(context: Context, intent: Intent) {
    val id = intent.getStringExtra("ANIME_ID") ?: return
    val title = intent.getStringExtra("ANIME_TITLE") ?: "Unknown Anime"
    val watched = intent.getIntExtra("ANIME_WATCHED", 0)
    val total = intent.getIntExtra("ANIME_TOTAL", 12)
    val dayName = intent.getStringExtra("ANIME_DAY") ?: ""
    val time = intent.getStringExtra("ANIME_TIME") ?: ""

    // Create Notification Channel
    createNotificationChannel(context)

    // Build the Notification
    val openAppIntent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
    }
    
    val pendingIntentFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
    } else {
      android.app.PendingIntent.FLAG_UPDATE_CURRENT
    }
    
    val pendingIntent = android.app.PendingIntent.getActivity(context, 0, openAppIntent, pendingIntentFlags)

    val notification = NotificationCompat.Builder(context, CHANNEL_ID)
      .setSmallIcon(android.R.drawable.ic_popup_reminder) // standard system icon, always available
      .setContentTitle("Anime Airing Now!")
      .setContentText("It's time to watch \"$title\" (Episode ${watched + 1} is next)!")
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setContentIntent(pendingIntent)
      .setAutoCancel(true)
      .build()

    // Post notification
    try {
      val notificationManager = NotificationManagerCompat.from(context)
      notificationManager.notify(id.hashCode(), notification)
    } catch (e: Exception) {
      e.printStackTrace()
    }

    // Reschedule the weekly alarm for the next occurrence
    if (dayName.isNotEmpty() && time.isNotEmpty()) {
      try {
        val day = AiringDay.valueOf(dayName)
        val anime = Anime(
          id = id,
          title = title,
          airingDay = day,
          airingTime = time,
          watchedEpisodes = watched,
          totalEpisodes = total,
          notificationsEnabled = true
        )
        NotificationScheduler.scheduleAlarm(context, anime)
      } catch (e: Exception) {
        e.printStackTrace()
      }
    }
  }

  private fun createNotificationChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel = NotificationChannel(
        CHANNEL_ID,
        CHANNEL_NAME,
        NotificationManager.IMPORTANCE_HIGH
      ).apply {
        description = CHANNEL_DESC
      }
      val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      manager?.createNotificationChannel(channel)
    }
  }
}
