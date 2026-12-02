package com.example.routemate.models

data class Team(
    val id: String,
    val name: String,
    val destination: String,
    val dates: String,
    val route: String,
    val budget: Int,
    val members: Int,
    val target: Int,
    val level: String,
    val description: String,
    val startingPoint: String = "",
    val distance: String = "",
    val duration: String = "",
    val meetingPoint: String = "",
    val leaderIsVerified: Boolean = false,
    val leaderId: Int = 0,
    val isMember: Boolean = false,
    val isRequested: Boolean = false,
    val membershipStatus: String = "none",
    val imageUrl: String? = null
)
