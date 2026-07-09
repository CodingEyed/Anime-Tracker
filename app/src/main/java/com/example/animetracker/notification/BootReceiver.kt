package com.example.animetracker.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.animetracker.data.DefaultDataRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
      val pendingResult = goAsync()
      CoroutineScope(Dispatchers.IO).launch {
        try {
          val repository = DefaultDataRepository(context)
          val animeList = repository.data.value
          NotificationScheduler.rescheduleAllAlarms(context, animeList)
        } catch (e: Exception) {
          e.printStackTrace()
        } finally {
          pendingResult.finish()
        }
      }
    }
  }
}
