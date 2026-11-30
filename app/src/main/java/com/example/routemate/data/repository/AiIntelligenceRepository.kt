package com.example.routemate.data.repository

import com.example.routemate.data.remote.*
import retrofit2.HttpException

class AiIntelligenceRepository {

    private fun parseHttpError(e: Exception, fallback: String): Exception {
        if (e is HttpException) {
            try {
                val errBody = e.response()?.errorBody()?.string()
                if (!errBody.isNullOrBlank()) {
                    val json = com.google.gson.JsonParser.parseString(errBody).asJsonObject
                    if (json.has("message") && !json.get("message").isJsonNull) {
                        return Exception(json.get("message").asString, e)
                    }
                }
            } catch (_: Exception) {}
            if (e.code() == 403) return Exception("Unauthorized: Access restricted for your account or team.", e)
            if (e.code() == 401) return Exception("Session expired. Please sign in again.", e)
        }
        return Exception(e.localizedMessage ?: fallback, e)
    }

    suspend fun getLearnedCompatibility(
        destination: String? = null,
        travelDate: String? = null,
        budget: Double? = null
    ): Result<LearnedCompatibilityResponseDto> {
        return try {
            val res = RetrofitClient.getApiService().getAiCompatibility(
                destination = destination?.takeIf { it.isNotBlank() },
                travelDate = travelDate?.takeIf { it.isNotBlank() },
                budget = budget
            )
            if (res.isSuccess && res.data != null) {
                NetworkStateHolder.markOnline()
                Result.success(res.data)
            } else {
                Result.failure(Exception(res.message ?: "Failed to load compatibility predictions"))
            }
        } catch (e: Exception) {
            Result.failure(parseHttpError(e, "Network error loading AI compatibility"))
        }
    }

    suspend fun getBestTimeToRide(destination: String): Result<BestTimePredictionDto> {
        return try {
            val res = RetrofitClient.getApiService().getBestTimeToRide(destination)
            if (res.isSuccess && res.data != null) {
                NetworkStateHolder.markOnline()
                Result.success(res.data)
            } else {
                Result.failure(Exception(res.message ?: "Failed to compute best-time forecast"))
            }
        } catch (e: Exception) {
            Result.failure(parseHttpError(e, "Network error computing best-time forecast"))
        }
    }

    suspend fun predictTripCost(
        distanceKm: Double,
        motorcycleCc: Int,
        riderCount: Int,
        teamId: Int? = null,
        fuelPrice: Double = 103.0
    ): Result<TripCostPredictionDto> {
        return try {
            val body = mutableMapOf<String, Any>(
                "distance_km" to distanceKm,
                "motorcycle_cc" to motorcycleCc,
                "rider_count" to riderCount,
                "fuel_price" to fuelPrice
            )
            teamId?.let { body["team_id"] = it }
            val res = RetrofitClient.getApiService().predictTripCost(body)
            if (res.isSuccess && res.data != null) {
                NetworkStateHolder.markOnline()
                Result.success(res.data)
            } else {
                Result.failure(Exception(res.message ?: "Failed to predict trip cost"))
            }
        } catch (e: Exception) {
            Result.failure(parseHttpError(e, "Network error predicting trip cost"))
        }
    }

    suspend fun getRidingBehaviourScore(tripId: Int? = null): Result<RidingBehaviourScoreDto> {
        return try {
            val res = RetrofitClient.getApiService().getRidingBehaviourScore(tripId)
            if (res.isSuccess && res.data != null) {
                NetworkStateHolder.markOnline()
                Result.success(res.data)
            } else {
                Result.failure(Exception(res.message ?: "Failed to analyze riding behaviour"))
            }
        } catch (e: Exception) {
            Result.failure(parseHttpError(e, "Network error analyzing riding behaviour"))
        }
    }

    suspend fun getAutoTeamRecommendations(
        destination: String,
        startingCity: String,
        dates: String,
        budget: Int,
        ridingStyle: String = "",
        experienceLevel: String = "Intermediate",
        maxRiders: Int = 5
    ): Result<AutoTeamBuilderResponseDto> {
        return try {
            val body = mapOf<String, Any>(
                "destination" to destination,
                "starting_city" to startingCity,
                "dates" to dates,
                "budget" to budget,
                "riding_style" to ridingStyle,
                "experience_level" to experienceLevel,
                "max_riders" to maxRiders
            )
            val res = RetrofitClient.getApiService().getAutoTeamRecommendations(body)
            if (res.isSuccess && res.data != null) {
                NetworkStateHolder.markOnline()
                Result.success(res.data)
            } else {
                Result.failure(Exception(res.message ?: "Failed to build team recommendations"))
            }
        } catch (e: Exception) {
            Result.failure(parseHttpError(e, "Network error building team recommendations"))
        }
    }

    suspend fun getRiderTrustProfile(userId: Int): Result<RiderTrustProfileDto> {
        return try {
            val res = RetrofitClient.getApiService().getRiderTrustScore(userId)
            if (res.isSuccess && res.data != null) {
                Result.success(res.data)
            } else {
                Result.failure(Exception(res.message ?: "Failed to load rider trust profile"))
            }
        } catch (e: Exception) {
            Result.failure(parseHttpError(e, "Network error loading trust profile"))
        }
    }

    suspend fun getModerationDashboard(): Result<ModerationDashboardDto> {
        return try {
            val res = RetrofitClient.getApiService().getModerationDashboard()
            if (res.isSuccess && res.data != null) {
                Result.success(res.data)
            } else {
                Result.failure(Exception(res.message ?: "Failed to load moderation dashboard"))
            }
        } catch (e: Exception) {
            Result.failure(parseHttpError(e, "Network error loading moderation dashboard"))
        }
    }

    suspend fun decideFlaggedReview(reviewId: Int, decision: String): Result<Unit> {
        return try {
            val res = RetrofitClient.getApiService().submitModerationReviewDecision(
                mapOf("review_id" to reviewId, "decision" to decision)
            )
            if (res.isSuccess) Result.success(Unit)
            else Result.failure(Exception(res.message ?: "Action failed"))
        } catch (e: Exception) {
            Result.failure(parseHttpError(e, "Failed to update review status"))
        }
    }

    suspend fun decideFlaggedProfile(flagId: Int, decision: String): Result<Unit> {
        return try {
            val res = RetrofitClient.getApiService().submitModerationProfileDecision(
                mapOf("flag_id" to flagId, "decision" to decision)
            )
            if (res.isSuccess) Result.success(Unit)
            else Result.failure(Exception(res.message ?: "Action failed"))
        } catch (e: Exception) {
            Result.failure(parseHttpError(e, "Failed to update profile flag"))
        }
    }

    suspend fun getMeetingPointPrediction(tripId: Int): Result<MeetingPointPredictionResponseDto> {
        return try {
            val res = RetrofitClient.getApiService().getMeetingPointPrediction(tripId)
            if (res.isSuccess && res.data != null) {
                Result.success(res.data)
            } else {
                Result.failure(Exception(res.message ?: "Failed to load meeting point predictions"))
            }
        } catch (e: Exception) {
            Result.failure(parseHttpError(e, "Failed to load meeting point predictions"))
        }
    }
}
