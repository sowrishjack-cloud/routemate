package com.example.routemate.models

data class Rider(
    val id: String,
    val name: String,
    val destination: String,
    val dates: String,
    val level: String,
    val budget: Int,
    val description: String,
    val startingPoint: String = "",
    val cityState: String = "",
    val distance: String = "",
    val duration: String = "",
    val meetingPoint: String = "",
    val avatarUrl: String? = null,
    val motorcycleBrandModel: String? = null,
    val motorcycleCc: Int? = null,
    val ridingStyles: List<String> = emptyList(),
    val yearsExperience: Int? = null,
    val compatibilityScore: Int? = null,
    val compatibilityLabel: String? = null,
    val isVerified: Boolean = false,
    val trustScore: Int? = null,
    val trustTags: List<String> = emptyList(),
    val teamId: Int? = null
)
