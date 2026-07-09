package com.example.animetracker.data

import kotlinx.serialization.Serializable

@Serializable
enum class AiringDay {
    MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY, SATURDAY, SUNDAY
}

@Serializable
data class Anime(
    val id: String = java.util.UUID.randomUUID().toString(),
    val title: String,
    val description: String = "",
    val airingDay: AiringDay,
    val airingTime: String, // HH:mm format, e.g. "18:30"
    val totalEpisodes: Int = 12,
    val watchedEpisodes: Int = 0,
    val notificationsEnabled: Boolean = true,
    val startDate: String? = null // YYYY-MM-DD format
)
