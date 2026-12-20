package com.aistudio.birthdayautopilot.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object DashboardRoute

@Serializable
data object PeopleRoute

@Serializable
data object CalendarRoute

@Serializable
data object HistoryRoute

@Serializable
data object SettingsRoute

@Serializable
data class MessageStudioRoute(
    val birthdayId: String = "",
    val personId: String = "",
)

@Serializable
data class PersonFormRoute(
    val personId: String = "",
)

@Serializable
data class OnboardingRoute(
    val isReplay: Boolean = false,
)

@Serializable
data object ChatRoute

@Serializable
data class MusicStudioRoute(
    val personId: String = "",
)
