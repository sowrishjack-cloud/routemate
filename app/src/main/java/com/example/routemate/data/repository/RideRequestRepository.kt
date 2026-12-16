package com.example.routemate.data.repository

import com.example.routemate.data.remote.*
import com.google.gson.JsonParser
import retrofit2.HttpException

class RideRequestRepository {

    private fun parseHttpErrorMessage(e: Exception): String {
        if (e is HttpException) {
            try {
                val errorBody = e.response()?.errorBody()?.string()
                if (!errorBody.isNullOrBlank()) {
                    val jsonObj = JsonParser.parseString(errorBody).asJsonObject
                    if (jsonObj.has("message")) {
                        return jsonObj.get("message").asString
                    }
                }
            } catch (_: Exception) {}
        }
        return e.localizedMessage ?: "Failed to communicate with RouteMate server."
    }

    suspend fun createRideRequest(
        receiverId: Int,
        startLocation: String,
        startLat: Double? = null,
        startLng: Double? = null,
        destination: String,
        destLat: Double? = null,
        destLng: Double? = null,
        travelDate: String,
        proposedBudget: Int,
        message: String,
        tripId: Int? = null,
        teamId: Int? = null
    ): Result<RideRequestItemDto> {
        return try {
            val apiService = RetrofitClient.getApiService()
            val request = CreateRideRequestRequest(
                receiverId = receiverId,
                startLocation = startLocation,
                startLat = startLat,
                startLng = startLng,
                destination = destination,
                destLat = destLat,
                destLng = destLng,
                travelDate = travelDate,
                proposedBudget = proposedBudget,
                message = message,
                tripId = tripId,
                teamId = teamId
            )
            val response = apiService.createRideRequest(request)
            if (response.isSuccess && response.data != null) {
                Result.success(response.data)
            } else {
                Result.failure(Exception(response.message ?: "Failed to send ride request"))
            }
        } catch (e: Exception) {
            Result.failure(Exception(parseHttpErrorMessage(e), e))
        }
    }

    suspend fun getReceivedRequests(status: String? = null): Result<List<RideRequestItemDto>> {
        return try {
            val apiService = RetrofitClient.getApiService()
            val response = apiService.getReceivedRideRequests(status)
            if (response.isSuccess && response.data != null) {
                Result.success(response.data)
            } else {
                Result.failure(Exception(response.message ?: "Failed to load received ride requests"))
            }
        } catch (e: Exception) {
            Result.failure(Exception(parseHttpErrorMessage(e), e))
        }
    }

    suspend fun getSentRequests(): Result<List<RideRequestItemDto>> {
        return try {
            val apiService = RetrofitClient.getApiService()
            val response = apiService.getSentRideRequests()
            if (response.isSuccess && response.data != null) {
                Result.success(response.data)
            } else {
                Result.failure(Exception(response.message ?: "Failed to load sent ride requests"))
            }
        } catch (e: Exception) {
            Result.failure(Exception(parseHttpErrorMessage(e), e))
        }
    }

    suspend fun getPendingCount(): Result<Int> {
        return try {
            val apiService = RetrofitClient.getApiService()
            val response = apiService.getPendingRideRequestsCount()
            if (response.isSuccess && response.data != null) {
                Result.success(response.data.pendingCount)
            } else {
                Result.failure(Exception(response.message ?: "Failed to get pending count"))
            }
        } catch (e: Exception) {
            Result.failure(Exception(parseHttpErrorMessage(e), e))
        }
    }

    suspend fun getRequestDetails(requestId: Int): Result<RideRequestDetailsDto> {
        return try {
            val apiService = RetrofitClient.getApiService()
            val response = apiService.getRideRequestDetails(requestId)
            if (response.isSuccess && response.data != null) {
                Result.success(response.data)
            } else {
                Result.failure(Exception(response.message ?: "Failed to load request details"))
            }
        } catch (e: Exception) {
            Result.failure(Exception(parseHttpErrorMessage(e), e))
        }
    }

    suspend fun acceptRequest(requestId: Int): Result<String> {
        return try {
            val apiService = RetrofitClient.getApiService()
            val response = apiService.acceptRideRequest(requestId)
            if (response.isSuccess) {
                Result.success(response.message ?: "Ride request accepted!")
            } else {
                Result.failure(Exception(response.message ?: "Failed to accept ride request"))
            }
        } catch (e: Exception) {
            Result.failure(Exception(parseHttpErrorMessage(e), e))
        }
    }

    suspend fun rejectRequest(requestId: Int): Result<String> {
        return try {
            val apiService = RetrofitClient.getApiService()
            val response = apiService.rejectRideRequest(requestId)
            if (response.isSuccess) {
                Result.success(response.message ?: "Ride request declined.")
            } else {
                Result.failure(Exception(response.message ?: "Failed to decline ride request"))
            }
        } catch (e: Exception) {
            Result.failure(Exception(parseHttpErrorMessage(e), e))
        }
    }

    suspend fun cancelRequest(requestId: Int): Result<String> {
        return try {
            val apiService = RetrofitClient.getApiService()
            val response = apiService.cancelRideRequest(requestId)
            if (response.isSuccess) {
                Result.success(response.message ?: "Ride request cancelled.")
            } else {
                Result.failure(Exception(response.message ?: "Failed to cancel ride request"))
            }
        } catch (e: Exception) {
            Result.failure(Exception(parseHttpErrorMessage(e), e))
        }
    }

    suspend fun getConnections(): Result<List<RideConnectionDto>> {
        return try {
            val apiService = RetrofitClient.getApiService()
            val response = apiService.getAcceptedConnections()
            if (response.isSuccess && response.data != null) {
                Result.success(response.data)
            } else {
                Result.failure(Exception(response.message ?: "Failed to load connected riding partners"))
            }
        } catch (e: Exception) {
            Result.failure(Exception(parseHttpErrorMessage(e), e))
        }
    }

    suspend fun disconnectConnection(connectionId: Int): Result<String> {
        return try {
            val apiService = RetrofitClient.getApiService()
            val response = apiService.disconnectConnection(connectionId)
            if (response.isSuccess) {
                Result.success(response.message ?: "Rider disconnected successfully.")
            } else {
                Result.failure(Exception(response.message ?: "Failed to disconnect rider"))
            }
        } catch (e: Exception) {
            Result.failure(Exception(parseHttpErrorMessage(e), e))
        }
    }

    suspend fun updateMeetingPoint(
        connectionId: Int,
        teamId: Int?,
        meetingPoint: String,
        lat: Double?,
        lng: Double?
    ): Result<MeetingPointResponseDto> {
        return try {
            val apiService = RetrofitClient.getApiService()
            val req = UpdateMeetingPointRequest(meetingPoint, lat, lng)
            val response = if (teamId != null && teamId > 0) {
                apiService.updateTeamMeetingPoint(teamId, req)
            } else {
                apiService.updateConnectionMeetingPoint(connectionId, req)
            }
            if (response.isSuccess && response.data != null) {
                Result.success(response.data)
            } else {
                Result.failure(Exception(response.message ?: "Failed to update meeting point"))
            }
        } catch (e: Exception) {
            Result.failure(Exception(parseHttpErrorMessage(e), e))
        }
    }

    suspend fun getLiveLocations(teamId: Int): Result<LiveTripLocationsResponseDto> {
        return try {
            val apiService = RetrofitClient.getApiService()
            val response = apiService.getTeamLocations(teamId)
            if (response.isSuccess && response.data != null) {
                Result.success(response.data)
            } else {
                Result.failure(Exception(response.message ?: "Failed to load locations"))
            }
        } catch (e: Exception) {
            Result.failure(Exception(parseHttpErrorMessage(e), e))
        }
    }
}
