package com.example.routemate.data.repository

import com.example.routemate.data.remote.*
import com.example.routemate.models.MeetingPoint
import com.example.routemate.models.MeetingPointStatus
import com.example.routemate.models.TripPhase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AuthExpiredException(message: String) : Exception(message)

class LiveNavigationRepository {

    suspend fun updateLocation(
        tripId: Int,
        latitude: Double,
        longitude: Double,
        speed: Float,
        bearing: Float,
        accuracy: Float,
        isSharing: Boolean = true,
        timestamp: Long = System.currentTimeMillis()
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val api = RetrofitClient.getApiService()
            val req = UpdateRiderLocationRequest(
                latitude = latitude,
                longitude = longitude,
                speed = speed,
                bearing = bearing,
                accuracy = accuracy,
                isSharing = isSharing,
                timestamp = timestamp
            )
            val res = api.updateLiveLocation(tripId, req)
            if (res.isSuccess) {
                NetworkStateHolder.markOnline()
                Result.success(Unit)
            } else {
                Result.failure(Exception(res.message ?: "Failed to update live location"))
            }
        } catch (e: retrofit2.HttpException) {
            if (e.code() == 401) {
                Result.failure(AuthExpiredException("Session expired. Please log in again to resume live sharing."))
            } else {
                Result.failure(e)
            }
        } catch (e: java.io.IOException) {
            NetworkStateHolder.markOffline("Reconnecting live GPS sync...")
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getLiveRiderLocations(tripId: Int): Result<LiveTripLocationsResponseDto> = withContext(Dispatchers.IO) {
        try {
            val api = RetrofitClient.getApiService()
            val res = api.getLiveLocations(tripId)
            if (res.isSuccess && res.data != null) {
                NetworkStateHolder.markOnline()
                Result.success(res.data)
            } else {
                Result.failure(Exception(res.message ?: "Failed to retrieve live rider locations"))
            }
        } catch (e: retrofit2.HttpException) {
            if (e.code() == 401) {
                Result.failure(AuthExpiredException("Session expired. Please log in again."))
            } else {
                Result.failure(e)
            }
        } catch (e: java.io.IOException) {
            NetworkStateHolder.markOffline("Reconnecting live GPS sync...")
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun stopSharing(tripId: Int): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val api = RetrofitClient.getApiService()
            val res = api.stopLocationSharing(tripId)
            if (res.isSuccess) {
                Result.success(Unit)
            } else {
                Result.failure(Exception(res.message ?: "Failed to stop location sharing"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateMeetingPoint(tripId: Int, meetingPoint: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val api = RetrofitClient.getApiService()
            val res = api.updateMeetingPoint(tripId, UpdateMeetingPointRequest(meetingPoint = meetingPoint))
            if (res.isSuccess) {
                Result.success(Unit)
            } else {
                Result.failure(Exception(res.message ?: "Failed to update meeting point"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getTripMeetingPoint(tripId: Int): Result<TripMeetingPointResponseDto> = withContext(Dispatchers.IO) {
        try {
            val api = RetrofitClient.getApiService()
            val res = api.getTripMeetingPoint(tripId)
            if (res.isSuccess && res.data != null) {
                Result.success(res.data)
            } else {
                Result.failure(Exception(res.message ?: "Failed to load meeting point"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveMeetingPoint(
        tripId: Int,
        lat: Double,
        lng: Double,
        label: String,
        status: MeetingPointStatus
    ): Result<MeetingPoint> = withContext(Dispatchers.IO) {
        try {
            val api = RetrofitClient.getApiService()
            val req = UpdateMeetingPointRequest(
                meetingPoint = label,
                latitude = lat,
                longitude = lng,
                lat = lat,
                lng = lng,
                label = label,
                status = status.name
            )
            val res = api.updateMeetingPoint(tripId, req)
            val data = res.data
            if (res.isSuccess && data != null) {
                Result.success(data.toDomain())
            } else {
                Result.failure(Exception(res.message ?: "Failed to save meeting point"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun respondToMeetingPoint(tripId: Int, accept: Boolean): Result<MeetingPoint> = withContext(Dispatchers.IO) {
        try {
            val api = RetrofitClient.getApiService()
            val res = api.respondToMeetingPoint(
                tripId,
                RespondMeetingPointRequest(if (accept) "accept" else "reject")
            )
            val data = res.data
            if (res.isSuccess && data != null) {
                Result.success(data.toDomain())
            } else {
                Result.failure(Exception(res.message ?: "Failed to respond to meeting point"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun clearMeetingPoint(tripId: Int): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val api = RetrofitClient.getApiService()
            val res = api.deleteTripMeetingPoint(tripId)
            if (res.isSuccess) {
                Result.success(Unit)
            } else {
                Result.failure(Exception(res.message ?: "Failed to clear meeting point"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateTripPhase(tripId: Int, phase: TripPhase, force: Boolean = false): Result<UpdateTripPhaseResponseDto> = withContext(Dispatchers.IO) {
        try {
            val api = RetrofitClient.getApiService()
            val res = api.updateTripPhase(tripId, UpdateTripPhaseRequest(phase.name, force))
            if (res.isSuccess && res.data != null) {
                Result.success(res.data)
            } else {
                Result.failure(Exception(res.message ?: "Failed to update trip phase"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

fun MeetingPointDto.toDomain(): MeetingPoint = MeetingPoint(
    id = id,
    tripId = tripId,
    lat = lat,
    lng = lng,
    label = label.ifBlank { "Dropped pin" },
    status = MeetingPointStatus.fromString(status),
    suggestedBy = if (suggestedBy > 0) suggestedBy else createdBy,
    acceptedBy = acceptedBy,
    updatedAt = updatedAt
)
