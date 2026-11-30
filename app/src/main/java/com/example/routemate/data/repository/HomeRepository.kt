package com.example.routemate.data.repository

import com.example.routemate.R
import com.example.routemate.data.local.LocalMockData
import com.example.routemate.data.remote.NetworkStateHolder
import com.example.routemate.data.remote.RetrofitClient
import com.example.routemate.screens.NearbyRiderItem
import com.example.routemate.screens.PopularDestination
import com.example.routemate.screens.RecommendedRide

class HomeRepository {

    suspend fun getHomeFeed(): Result<HomeFeedData> {
        return try {
            val apiService = RetrofitClient.getApiService()
            val response = apiService.getHomeFeed()
            if (response.isSuccess && response.data != null) {
                val feed = response.data

                val destinations = feed.destinations.map { d ->
                    PopularDestination(
                        name = d.safeName,
                        description = d.safeDescription,
                        imageRes = mapDestinationImage(d.safeName),
                        subtitle = d.safeSubtitle,
                        state = d.safeState,
                        region = d.safeRegion,
                        category = d.safeCategory,
                        altitudeMeters = d.safeAltitude,
                        difficulty = d.safeDifficulty,
                        permitRequired = d.safePermit,
                        hasAmsWarning = d.isHighAltitude,
                        isFeatured = d.isFeatured,
                        id = d.id
                    )
                }

                val recommendedRides = feed.recommendedRides.map { r ->
                    val resolvedStart = com.example.routemate.utils.LocationDisplayFormatter.resolvePlaceName(
                        r.startingPoint,
                        fallback = "Starting location unavailable"
                    )
                    val resolvedDest = com.example.routemate.utils.LocationDisplayFormatter.resolvePlaceName(
                        r.destination,
                        fallback = "Scenic Ride"
                    )
                    val formattedRoute = com.example.routemate.utils.LocationDisplayFormatter.formatRoute(
                        resolvedStart,
                        resolvedDest,
                        r.route
                    )
                    val cleanMeeting = com.example.routemate.utils.LocationDisplayFormatter.resolvePlaceName(
                        r.meetingPoint,
                        fallback = resolvedStart
                    )
                    RecommendedRide(
                        route = formattedRoute,
                        date = r.safeDate,
                        distance = r.safeDistance,
                        budget = r.safeBudget,
                        riders = r.safeRiders,
                        tripId = r.id.toString(),
                        destination = resolvedDest,
                        startingPoint = resolvedStart,
                        duration = r.duration ?: "2 hrs",
                        meetingPoint = cleanMeeting,
                        title = if (r.title.isNullOrBlank() || com.example.routemate.utils.LocationDisplayFormatter.isCoordinateOrIdString(r.title)) formattedRoute else r.safeTitle
                    )
                }

                val nearbyRiders = feed.nearbyRiders.map { n ->
                    val resolvedLoc = if (!n.location.isNullOrBlank()) {
                        com.example.routemate.utils.LocationDisplayFormatter.resolvePlaceName(n.location, "Location unavailable")
                    } else null
                    val resolvedStart = com.example.routemate.utils.LocationDisplayFormatter.resolvePlaceName(
                        n.startingPoint,
                        "Starting location unavailable"
                    )
                    val resolvedDest = if (!n.destination.isNullOrBlank()) {
                        com.example.routemate.utils.LocationDisplayFormatter.resolvePlaceName(n.destination, "Scenic Route")
                    } else null
                    val resolvedMeeting = com.example.routemate.utils.LocationDisplayFormatter.resolvePlaceName(
                        n.meetingPoint,
                        resolvedStart
                    )
                    NearbyRiderItem(
                        id = n.id.toString(),
                        name = n.safeName,
                        experience = n.safeExperience,
                        destination = resolvedDest,
                        avatarRes = mapAvatarImage(n.avatarRes),
                        avatarUrl = n.avatarUrl ?: n.avatarRes,
                        motorcycleModel = n.motorcycleModel?.takeIf { it.isNotBlank() },
                        location = resolvedLoc,
                        connectionStatus = n.connectionStatus ?: "none",
                        tripId = (n.tripId ?: 0).toString(),
                        dates = n.safeDates,
                        distance = n.safeDistance,
                        duration = n.duration ?: "2 hrs",
                        budget = n.safeBudget,
                        startingPoint = resolvedStart,
                        meetingPoint = resolvedMeeting,
                        riderCount = n.riderCount ?: "1 rider",
                        title = n.title?.takeIf { !com.example.routemate.utils.LocationDisplayFormatter.isCoordinateOrIdString(it) } ?: "Ride",
                        isVerified = n.isVerified ?: false
                    )
                }

                NetworkStateHolder.markOnline()
                Result.success(HomeFeedData(destinations, recommendedRides, nearbyRiders))
            } else {
                throw Exception(response.message ?: "Failed to load home feed")
            }
        } catch (e: Exception) {
            val errorMsg = e.localizedMessage ?: "Failed to connect to backend server"
            NetworkStateHolder.markOffline(errorMsg)
            Result.failure(Exception(errorMsg, e))
        }
    }

    private fun mapDestinationImage(name: String): Int {
        return com.example.routemate.components.DestinationImageHelper.getDestinationImageRes(name)
    }

    private fun mapAvatarImage(res: String?): Int {
        return when (res) {
            "ic_avatar_1" -> R.drawable.ic_avatar_1
            "ic_avatar_2" -> R.drawable.ic_avatar_2
            "ic_avatar_3" -> R.drawable.ic_avatar_3
            "ic_avatar_4" -> R.drawable.ic_avatar_4
            else -> R.drawable.ic_avatar_1
        }
    }
}

data class HomeFeedData(
    val destinations: List<PopularDestination>,
    val recommendedRides: List<RecommendedRide>,
    val nearbyRiders: List<NearbyRiderItem>
)
