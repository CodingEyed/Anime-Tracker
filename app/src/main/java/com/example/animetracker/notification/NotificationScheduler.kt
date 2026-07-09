package com.example.animetracker.notification

import android.content.Context
import com.example.animetracker.data.Anime
import com.example.animetracker.data.AiringDay

object NotificationScheduler {

  fun calculateNextTriggerTime(airingDay: AiringDay, airingTime: String, startDateString: String? = null): Long {
    val calendar = java.util.Calendar.getInstance()
    val now = System.currentTimeMillis()

    val dayOfWeek = when (airingDay) {
      AiringDay.SUNDAY -> java.util.Calendar.SUNDAY
      AiringDay.MONDAY -> java.util.Calendar.MONDAY
      AiringDay.TUESDAY -> java.util.Calendar.TUESDAY
      AiringDay.WEDNESDAY -> java.util.Calendar.WEDNESDAY
      AiringDay.THURSDAY -> java.util.Calendar.THURSDAY
      AiringDay.FRIDAY -> java.util.Calendar.FRIDAY
      AiringDay.SATURDAY -> java.util.Calendar.SATURDAY
    }

    val timeParts = airingTime.split(":")
    val hour = timeParts.getOrNull(0)?.toIntOrNull() ?: 0
    val minute = timeParts.getOrNull(1)?.toIntOrNull() ?: 0

    calendar.set(java.util.Calendar.HOUR_OF_DAY, hour)
    calendar.set(java.util.Calendar.MINUTE, minute)
    calendar.set(java.util.Calendar.SECOND, 0)
    calendar.set(java.util.Calendar.MILLISECOND, 0)

    if (!startDateString.isNullOrEmpty()) {
      try {
        val dateParts = startDateString.split("-")
        val year = dateParts.getOrNull(0)?.toIntOrNull()
        val month = dateParts.getOrNull(1)?.toIntOrNull()?.minus(1) // Calendar months are 0-indexed
        val day = dateParts.getOrNull(2)?.toIntOrNull()

        if (year != null && month != null && day != null) {
          val startCal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.YEAR, year)
            set(java.util.Calendar.MONTH, month)
            set(java.util.Calendar.DAY_OF_MONTH, day)
            set(java.util.Calendar.HOUR_OF_DAY, hour)
            set(java.util.Calendar.MINUTE, minute)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
          }

          if (startCal.timeInMillis > calendar.timeInMillis) {
            calendar.timeInMillis = startCal.timeInMillis
          }
        }
      } catch (e: Exception) {
        e.printStackTrace()
      }
    }

    val currentDayOfWeek = calendar.get(java.util.Calendar.DAY_OF_WEEK)
    var daysUntilTarget = dayOfWeek - currentDayOfWeek
    if (daysUntilTarget < 0) {
      daysUntilTarget += 7
    } else if (daysUntilTarget == 0) {
      if (calendar.timeInMillis <= now) {
        daysUntilTarget = 7
      }
    }
    calendar.add(java.util.Calendar.DAY_OF_YEAR, daysUntilTarget)

    while (calendar.timeInMillis <= now) {
      calendar.add(java.util.Calendar.WEEK_OF_YEAR, 1)
    }

    return calendar.timeInMillis
  }

  fun scheduleAlarm(context: Context, anime: Anime) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? android.app.AlarmManager ?: return

    val intent = android.content.Intent(context, AnimeAlarmReceiver::class.java).apply {
      putExtra("ANIME_ID", anime.id)
      putExtra("ANIME_TITLE", anime.title)
      putExtra("ANIME_WATCHED", anime.watchedEpisodes)
      putExtra("ANIME_TOTAL", anime.totalEpisodes)
      putExtra("ANIME_DAY", anime.airingDay.name)
      putExtra("ANIME_TIME", anime.airingTime)
    }

    val flags = android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
    val requestCode = anime.id.hashCode()
    val pendingIntent = android.app.PendingIntent.getBroadcast(context, requestCode, intent, flags)

    val triggerTime = calculateNextTriggerTime(anime.airingDay, anime.airingTime, anime.startDate)

    try {
      if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
        if (alarmManager.canScheduleExactAlarms()) {
          alarmManager.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
        } else {
          alarmManager.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
        }
      } else {
        alarmManager.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
      }
    } catch (e: Exception) {
      alarmManager.set(android.app.AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
    }
  }

  fun cancelAlarm(context: Context, anime: Anime) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? android.app.AlarmManager ?: return
    val intent = android.content.Intent(context, AnimeAlarmReceiver::class.java)
    val flags = android.app.PendingIntent.FLAG_NO_CREATE or android.app.PendingIntent.FLAG_IMMUTABLE
    val requestCode = anime.id.hashCode()
    val pendingIntent = android.app.PendingIntent.getBroadcast(context, requestCode, intent, flags)
    if (pendingIntent != null) {
      alarmManager.cancel(pendingIntent)
      pendingIntent.cancel()
    }
  }

  fun rescheduleAllAlarms(context: Context, animeList: List<Anime>) {
    for (anime in animeList) {
      if (anime.notificationsEnabled) {
        scheduleAlarm(context, anime)
      } else {
        cancelAlarm(context, anime)
      }
    }
  }
}
