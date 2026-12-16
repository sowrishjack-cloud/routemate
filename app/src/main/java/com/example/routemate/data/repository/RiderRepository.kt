package com.example.routemate.data.repository

import com.example.routemate.data.remote.NetworkStateHolder
import com.example.routemate.data.remote.RetrofitClient
import com.example.routemate.models.Rider

object RiderCache {
    var cachedRiders: List<Rider> = emptyList()
}

class RiderRepository {

    suspend fun getRiders(
        destination: String? = null,
        maxBudget: Int? = null,
        level: String? = null
    ): Result<List<Rider>> {
        return try {
            val apiService = RetrofitClient.getApiService()
            val response = apiService.getRiders(
                destination = if (destination.isNullOrBlank() || destination.equals("All", ignoreCase = true)) null else destination,
                maxBudget = if (maxBudget != null && maxBudget > 0) maxBudget else null,
                level = if (level.isNullOrBlank() || level.equals("Any", ignoreCase = true)) null else level
            )

            if (response.isSuccess && response.data != null) {
                val riders = response.data.map { dto ->
                    val cleanAvatar = (dto.avatarUrlSnake ?: dto.avatarUrl)
                        ?.takeIf { it.isNotBlank() && !it.startsWith("ic_avatar_") }
                    val bikeSummary = dto.motorcycleBrandModel?.takeIf { it.isNotBlank() }
                        ?: listOfNotNull(dto.motorcycleBrand, dto.motorcycleModel)
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .joinToString(" ")
                            .takeIf { it.isNotBlank() }
                    Rider(
                        id = dto.safeId,
                        name = dto.safeName,
                        destination = dto.safeDestination,
                        dates = dto.safeDates,
                        level = dto.safeLevel,
                        budget = dto.safeBudget,
                        description = dto.safeDescription,
                        startingPoint = dto.safeStartingPoint,
                        cityState = dto.cityState ?: dto.safeStartingPoint,
                        distance = dto.safeDistance,
                        duration = dto.safeDuration,
                        meetingPoint = dto.safeMeetingPoint,
                        avatarUrl = cleanAvatar,
                        motorcycleBrandModel = bikeSummary,
                        motorcycleCc = dto.motorcycleCc,
                        ridingStyles = dto.ridingStyles ?: emptyList(),
                        yearsExperience = dto.yearsExperience,
                        compatibilityScore = dto.compatibilityScore,
                        compatibilityLabel = dto.compatibilityLabel,
                        isVerified = dto.isVerified,
                        trustScore = dto.trustScore,
                        trustTags = dto.trustTags ?: emptyList(),
                        teamId = dto.teamId
                    )
                }
                RiderCache.cachedRiders = riders
                NetworkStateHolder.markOnline()
                Result.success(riders)
            } else {
                val errorMsg = response.message ?: "Failed to retrieve riders from backend"
                NetworkStateHolder.markOffline(errorMsg)
                if (RiderCache.cachedRiders.isNotEmpty()) {
                    Result.success(RiderCache.cachedRiders)
                } else {
                    Result.failure(Exception(errorMsg))
                }
            }
        } catch (e: Exception) {
            val errorMsg = e.localizedMessage ?: "Failed to connect to backend server"
            NetworkStateHolder.markOffline(errorMsg)
            if (RiderCache.cachedRiders.isNotEmpty()) {
                Result.success(RiderCache.cachedRiders)
            } else {
                Result.failure(Exception(errorMsg, e))
            }
        }
    }
}
