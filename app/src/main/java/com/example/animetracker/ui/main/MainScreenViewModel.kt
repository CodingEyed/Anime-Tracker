package com.example.animetracker.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.animetracker.data.Anime
import com.example.animetracker.data.AiringDay
import com.example.animetracker.data.DataRepository
import com.example.animetracker.ui.main.MainScreenUiState.Success
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainScreenViewModel(private val dataRepository: DataRepository) : ViewModel() {

  val uiState: StateFlow<MainScreenUiState> =
    dataRepository.data
      .map<List<Anime>, MainScreenUiState> { Success(it) }
      .catch { emit(MainScreenUiState.Error(it)) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MainScreenUiState.Loading)

  fun addAnime(
    title: String,
    description: String,
    day: AiringDay,
    time: String,
    totalEpisodes: Int,
    notificationsEnabled: Boolean,
    startDate: String?
  ) {
    viewModelScope.launch {
      val anime = Anime(
        title = title,
        description = description,
        airingDay = day,
        airingTime = time,
        totalEpisodes = totalEpisodes,
        watchedEpisodes = 0,
        notificationsEnabled = notificationsEnabled,
        startDate = if (startDate.isNullOrEmpty()) null else startDate
      )
      dataRepository.addAnime(anime)
    }
  }

  fun updateAnimeProgress(anime: Anime, newWatched: Int) {
    viewModelScope.launch {
      val updated = anime.copy(watchedEpisodes = newWatched.coerceIn(0, anime.totalEpisodes))
      dataRepository.updateAnime(updated)
    }
  }

  fun toggleNotification(anime: Anime, enabled: Boolean) {
    viewModelScope.launch {
      val updated = anime.copy(notificationsEnabled = enabled)
      dataRepository.updateAnime(updated)
    }
  }

  fun deleteAnime(id: String) {
    viewModelScope.launch {
      dataRepository.removeAnime(id)
    }
  }

  fun exportBackup(): String {
    return dataRepository.exportData()
  }

  fun importBackup(jsonString: String, onComplete: (Boolean) -> Unit) {
    viewModelScope.launch {
      val result = dataRepository.importData(jsonString)
      onComplete(result)
    }
  }
}

sealed interface MainScreenUiState {
  object Loading : MainScreenUiState
  data class Error(val throwable: Throwable) : MainScreenUiState
  data class Success(val data: List<Anime>) : MainScreenUiState
}
