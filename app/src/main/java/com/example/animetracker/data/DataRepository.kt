package com.example.animetracker.data

import android.content.Context
import com.example.animetracker.notification.NotificationScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import java.io.File

interface DataRepository {
  val data: StateFlow<List<Anime>>
  suspend fun addAnime(anime: Anime)
  suspend fun updateAnime(anime: Anime)
  suspend fun removeAnime(id: String)
  suspend fun importData(jsonString: String): Boolean
  fun exportData(): String
}

class DefaultDataRepository(private val context: Context) : DataRepository {
  private val file = File(context.filesDir, "anime_data.json")
  private val _data = MutableStateFlow<List<Anime>>(emptyList())
  override val data: StateFlow<List<Anime>> = _data.asStateFlow()

  private val json = Json {
    ignoreUnknownKeys = true
    prettyPrint = true
  }

  init {
    loadFromFile()
  }

  private fun loadFromFile() {
    try {
      if (file.exists()) {
        val content = file.readText()
        val list = json.decodeFromString<List<Anime>>(content)
        _data.value = list
      } else {
        _data.value = emptyList()
      }
    } catch (e: Exception) {
      e.printStackTrace()
      _data.value = emptyList()
    }
  }

  private fun saveToFile(list: List<Anime>) {
    try {
      val content = json.encodeToString(list)
      file.writeText(content)
      _data.value = list
    } catch (e: Exception) {
      e.printStackTrace()
    }
  }

  override suspend fun addAnime(anime: Anime) {
    val newList = _data.value + anime
    saveToFile(newList)
    if (anime.notificationsEnabled) {
      NotificationScheduler.scheduleAlarm(context, anime)
    }
  }

  override suspend fun updateAnime(anime: Anime) {
    val oldAnime = _data.value.find { it.id == anime.id }
    val newList = _data.value.map { if (it.id == anime.id) anime else it }
    saveToFile(newList)

    if (oldAnime != null) {
      if (anime.notificationsEnabled) {
        NotificationScheduler.scheduleAlarm(context, anime)
      } else if (oldAnime.notificationsEnabled) {
        NotificationScheduler.cancelAlarm(context, anime)
      }
    }
  }

  override suspend fun removeAnime(id: String) {
    val animeToRemove = _data.value.find { it.id == id }
    val newList = _data.value.filterNot { it.id == id }
    saveToFile(newList)
    if (animeToRemove != null) {
      NotificationScheduler.cancelAlarm(context, animeToRemove)
    }
  }

  override suspend fun importData(jsonString: String): Boolean {
    return try {
      val list = json.decodeFromString<List<Anime>>(jsonString)
      saveToFile(list)
      NotificationScheduler.rescheduleAllAlarms(context, list)
      true
    } catch (e: Exception) {
      e.printStackTrace()
      false
    }
  }

  override fun exportData(): String {
    return try {
      json.encodeToString(_data.value)
    } catch (e: Exception) {
      e.printStackTrace()
      ""
    }
  }
}
