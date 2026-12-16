package com.example.routemate.data.repository

import com.example.routemate.data.remote.CreateTeamRequest
import com.example.routemate.data.remote.JoinResponseDto
import com.example.routemate.data.remote.NetworkStateHolder
import com.example.routemate.data.remote.RetrofitClient
import com.example.routemate.data.remote.TeamDto
import com.example.routemate.data.remote.TeamMembersResponseDto
import com.example.routemate.models.Team

class TeamRepository {

    suspend fun createTeam(request: CreateTeamRequest): Result<TeamDto> {
        return try {
            val apiService = RetrofitClient.getApiService()
            val response = apiService.createTeam(request)
            if (response.isSuccess && response.data != null) {
                Result.success(response.data)
            } else {
                Result.failure(Exception(response.message ?: "Failed to create team"))
            }
        } catch (e: Exception) {
            val parsedMsg = if (e is retrofit2.HttpException) {
                try {
                    val errJson = e.response()?.errorBody()?.string()
                    if (!errJson.isNullOrBlank()) {
                        org.json.JSONObject(errJson).optString("message", "").takeIf { it.isNotBlank() }
                    } else null
                } catch (_: Throwable) { null }
            } else null
            Result.failure(Exception(parsedMsg ?: e.localizedMessage ?: "Could not create team on server", e))
        }
    }

    suspend fun getTeams(): Result<List<Team>> {
        return try {
            val apiService = RetrofitClient.getApiService()
            val response = apiService.getTeams()
            if (response.isSuccess && response.data != null) {
                val teams = response.data.map { dto ->
                    Team(
                        id = dto.safeId,
                        name = dto.safeName,
                        destination = dto.safeDestination,
                        dates = dto.safeDates,
                        route = dto.safeRoute,
                        budget = dto.safeBudget,
                        members = dto.safeMembers,
                        target = dto.safeTarget,
                        availableSeats = dto.availableSeats ?: maxOf(0, dto.safeTarget - dto.safeMembers),
                        level = dto.safeLevel,
                        description = dto.safeDescription,
                        startingPoint = dto.safeStartingPoint,
                        distance = dto.safeDistance,
                        duration = dto.safeDuration,
                        meetingPoint = dto.safeMeetingPoint,
                        leaderName = dto.leaderName.orEmpty(),
                        leaderAvatar = dto.leaderAvatar?.takeIf { it.isNotBlank() && !it.startsWith("ic_avatar_") },
                        leaderIsVerified = dto.leaderIsVerified,
                        leaderId = dto.leaderId ?: 0,
                        isMember = dto.isMember,
                        isRequested = dto.isRequested,
                        membershipStatus = dto.membershipStatus ?: "none",
                        imageUrl = dto.imageUrl,
                        joinedMembers = dto.joinedMembers.map { jm ->
                            com.example.routemate.models.TeamJoinedMember(
                                userId = jm.userId,
                                fullName = jm.fullName,
                                avatarUrl = jm.avatarUrl?.takeIf { it.isNotBlank() && !it.startsWith("ic_avatar_") },
                                isVerified = jm.isVerified
                            )
                        }
                    )
                }
                NetworkStateHolder.markOnline()
                Result.success(teams)
            } else {
                val errorMsg = response.message ?: "Failed to load teams"
                NetworkStateHolder.markOffline(errorMsg)
                Result.failure(Exception(errorMsg))
            }
        } catch (e: Exception) {
            val errorMsg = when (e) {
                is retrofit2.HttpException -> {
                    val code = e.code()
                    val serverMsg = try {
                        val errJson = e.response()?.errorBody()?.string()
                        if (!errJson.isNullOrBlank()) {
                            org.json.JSONObject(errJson).optString("message", "").takeIf { it.isNotBlank() }
                        } else null
                    } catch (_: Throwable) { null }
                    when {
                        code == 401 || code == 403 ->
                            "Authentication error (HTTP $code). Please log in again."
                        code >= 500 ->
                            "Server error (HTTP $code). Unable to load teams right now. Please try again."
                        else -> serverMsg ?: "Failed to load teams (HTTP $code)."
                    }
                }
                else -> "Unable to reach server. Please check your connection and try again."
            }
            NetworkStateHolder.markOffline(errorMsg)
            Result.failure(Exception(errorMsg, e))
        }
    }

    suspend fun joinTeam(teamId: String): Result<JoinResponseDto> {
        return try {
            val apiService = RetrofitClient.getApiService()
            val response = apiService.joinTeam(teamId)
            if (response.isSuccess && response.data != null) {
                Result.success(response.data)
            } else {
                Result.failure(Exception(response.message ?: "Failed to join team"))
            }
        } catch (e: Exception) {
            val parsedMsg = if (e is retrofit2.HttpException) {
                try {
                    val errJson = e.response()?.errorBody()?.string()
                    if (!errJson.isNullOrBlank()) {
                        org.json.JSONObject(errJson).optString("message", "").takeIf { it.isNotBlank() }
                    } else null
                } catch (_: Throwable) { null }
            } else null
            Result.failure(Exception(parsedMsg ?: e.localizedMessage ?: "Server unreachable: Could not join team", e))
        }
    }

    suspend fun getTeamMembers(teamId: String): Result<TeamMembersResponseDto> {
        return try {
            val apiService = RetrofitClient.getApiService()
            val response = apiService.getTeamMembers(teamId)
            if (response.isSuccess && response.data != null) {
                Result.success(response.data)
            } else {
                Result.failure(Exception(response.message ?: "Failed to load team members"))
            }
        } catch (e: Exception) {
            Result.failure(Exception(e.localizedMessage ?: "Failed to load team members", e))
        }
    }
}
