package com.example.routemate.models

data class TeamJoinedMember(
    val userId: Int,
    val fullName: String,
    val avatarUrl: String? = null,
    val isVerified: Boolean = false
)

data class Team(
    val id: String,
    val name: String,
    val destination: String,
    val dates: String,
    val route: String,
    val budget: Int,
    val members: Int,
    val target: Int,
    val availableSeats: Int = 0,
    val level: String,
    val description: String,
    val startingPoint: String = "",
    val distance: String = "",
    val duration: String = "",
    val meetingPoint: String = "",
    val leaderName: String = "",
    val leaderAvatar: String? = null,
    val leaderIsVerified: Boolean = false,
    val leaderId: Int = 0,
    val isMember: Boolean = false,
    val isRequested: Boolean = false,
    val membershipStatus: String = "none",
    val imageUrl: String? = null,
    val joinedMembers: List<TeamJoinedMember> = emptyList()
)
