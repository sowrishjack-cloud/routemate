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
        budget: Double? = null,
        experience: String? = null,
        ridingStyle: String? = null,
        ridingPace: String? = null,
        motorcycleCc: Int? = null,
        additionalPreferences: String? = null
    ): Result<LearnedCompatibilityResponseDto> {
        return try {
            val res = RetrofitClient.getApiService().getAiCompatibility(
                destination = destination?.takeIf { it.isNotBlank() },
                travelDate = travelDate?.takeIf { it.isNotBlank() },
                budget = budget,
                experience = experience?.takeIf { it.isNotBlank() },
                ridingStyle = ridingStyle?.takeIf { it.isNotBlank() },
                ridingPace = ridingPace?.takeIf { it.isNotBlank() },
                motorcycleCc = motorcycleCc?.takeIf { it > 0 },
                additionalPreferences = additionalPreferences?.takeIf { it.isNotBlank() }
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

    suspend fun getBestTimeToRide(
        destination: String,
        startingLocation: String? = null,
        travelDate: String? = null,
        departureTime: String? = null
    ): Result<BestTimePredictionDto> {
        return try {
            val res = RetrofitClient.getApiService().getBestTimeToRide(
                destination = destination,
                startingLocation = startingLocation?.takeIf { it.isNotBlank() },
                travelDate = travelDate?.takeIf { it.isNotBlank() },
                departureTime = departureTime?.takeIf { it.isNotBlank() }
            )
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
        fuelPrice: Double = 103.0,
        startingLocation: String? = null,
        destination: String? = null,
        travelDays: Int? = null,
        mileageKmpl: Double? = null,
        accommodationBudget: Double? = null,
        foodBudget: Double? = null,
        otherExpenses: Double? = null
    ): Result<TripCostPredictionDto> {
        return try {
            val body = mutableMapOf<String, Any>(
                "distance_km" to distanceKm,
                "motorcycle_cc" to motorcycleCc,
                "rider_count" to riderCount,
                "fuel_price" to fuelPrice
            )
            teamId?.let { body["team_id"] = it }
            startingLocation?.takeIf { it.isNotBlank() }?.let { body["starting_location"] = it }
            destination?.takeIf { it.isNotBlank() }?.let { body["destination"] = it }
            travelDays?.let { body["travel_days"] = it }
            mileageKmpl?.let { body["mileage_kmpl"] = it }
            accommodationBudget?.let { body["accommodation_budget"] = it }
            foodBudget?.let { body["food_budget"] = it }
            otherExpenses?.let { body["other_expenses"] = it }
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

    suspend fun getRiderPreferences(): Result<RiderPreferencesDto> {
        return try {
            val res = RetrofitClient.getApiService().getRiderPreferences()
            if (res.isSuccess && res.data != null) Result.success(res.data)
            else Result.failure(Exception(res.message ?: "Failed to load preferences"))
        } catch (e: Exception) {
            Result.failure(parseHttpError(e, "Network error loading preferences"))
        }
    }

    suspend fun saveRiderPreferences(prefs: Map<String, Any>): Result<RiderPreferencesDto> {
        return try {
            val res = RetrofitClient.getApiService().saveRiderPreferences(prefs)
            if (res.isSuccess && res.data != null) Result.success(res.data)
            else Result.failure(Exception(res.message ?: "Failed to save preferences"))
        } catch (e: Exception) {
            Result.failure(parseHttpError(e, "Network error saving preferences"))
        }
    }

    suspend fun getSafetyAdvisor(
        startingLocation: String,
        destination: String,
        travelDate: String? = null
    ): Result<SafetyAdvisorResponseDto> {
        return try {
            val body = mutableMapOf<String, Any>("destination" to destination)
            if (startingLocation.isNotBlank()) body["starting_location"] = startingLocation
            travelDate?.takeIf { it.isNotBlank() }?.let { body["travel_date"] = it }
            val res = RetrofitClient.getApiService().getSafetyAdvisor(body)
            if (res.isSuccess && res.data != null) {
                NetworkStateHolder.markOnline()
                Result.success(res.data)
            } else {
                Result.failure(Exception(res.message ?: "Failed to load safety advice"))
            }
        } catch (e: Exception) {
            Result.failure(parseHttpError(e, "Network error loading safety advice"))
        }
    }

    suspend fun getWeatherAwarePlanning(
        startingLocation: String,
        destination: String,
        travelDate: String? = null
    ): Result<WeatherAwarePlanningResponseDto> {
        return try {
            val body = mutableMapOf<String, Any>(
                "starting_location" to startingLocation,
                "destination" to destination
            )
            travelDate?.takeIf { it.isNotBlank() }?.let { body["travel_date"] = it }
            val res = RetrofitClient.getApiService().getWeatherAwarePlanning(body)
            if (res.isSuccess && res.data != null) {
                NetworkStateHolder.markOnline()
                Result.success(res.data)
            } else {
                Result.failure(Exception(res.message ?: "Failed to compute weather-aware plan"))
            }
        } catch (e: Exception) {
            Result.failure(parseHttpError(e, "Network error computing weather-aware plan"))
        }
    }

    suspend fun getSmartRestStops(
        tripId: Int?,
        startingLocation: String,
        destination: String
    ): Result<SmartRestStopsResponseDto> {
        return try {
            val body = mutableMapOf<String, Any>()
            tripId?.let { body["trip_id"] = it }
            if (startingLocation.isNotBlank()) body["starting_location"] = startingLocation
            if (destination.isNotBlank()) body["destination"] = destination
            val res = RetrofitClient.getApiService().getSmartRestStops(body)
            if (res.isSuccess && res.data != null) {
                NetworkStateHolder.markOnline()
                Result.success(res.data)
            } else {
                Result.failure(Exception(res.message ?: "Failed to load smart rest stops"))
            }
        } catch (e: Exception) {
            Result.failure(parseHttpError(e, "Network error loading smart rest stops"))
        }
    }

    suspend fun selectRestStop(tripId: Int, stop: SmartRestStopSuggestionDto): Result<Unit> {
        return try {
            val body = mutableMapOf<String, Any>(
                "trip_id" to tripId,
                "place_name" to stop.placeName,
                "place_type" to stop.placeType,
                "distance_from_route" to stop.distanceFromRoute,
                "estimated_arrival" to stop.estimatedArrival,
                "reason" to stop.reason
            )
            stop.latitude?.let { body["latitude"] = it }
            stop.longitude?.let { body["longitude"] = it }
            stop.detourKm?.let { body["detour_km"] = it }
            val res = RetrofitClient.getApiService().selectRestStop(body)
            if (res.isSuccess) Result.success(Unit)
            else Result.failure(Exception(res.message ?: "Failed to select rest stop"))
        } catch (e: Exception) {
            Result.failure(parseHttpError(e, "Network error selecting rest stop"))
        }
    }

    suspend fun respondRestStop(stopId: Int, decision: String): Result<Unit> {
        return try {
            val res = RetrofitClient.getApiService().respondRestStop(stopId, mapOf("decision" to decision))
            if (res.isSuccess) Result.success(Unit)
            else Result.failure(Exception(res.message ?: "Failed to respond to rest stop"))
        } catch (e: Exception) {
            Result.failure(parseHttpError(e, "Network error responding to rest stop"))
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

    suspend fun calculateFuel(
        startLocation: String,
        destination: String,
        distanceKm: Double?,
        motorcycleModel: String,
        mileageKmPerL: Double,
        petrolPrice: Double,
        riders: Int
    ): Result<FuelCalculatorResponseDto> {
        return try {
            val body = mutableMapOf<String, Any>(
                "start_location" to startLocation,
                "destination" to destination,
                "motorcycle_model" to motorcycleModel,
                "mileage_km_per_l" to mileageKmPerL,
                "petrol_price" to petrolPrice,
                "riders" to riders
            )
            if (distanceKm != null && distanceKm > 0) {
                body["distance_km"] = distanceKm
            }
            val res = RetrofitClient.getApiService().calculateFuel(body)
            if (res.isSuccess && res.data != null) Result.success(res.data)
            else Result.failure(Exception(res.message ?: "Fuel calculation failed"))
        } catch (e: Exception) {
            Result.failure(parseHttpError(e, "Failed to calculate fuel"))
        }
    }

    suspend fun getPreRideChecklist(): Result<PreRideChecklistResponseDto> {
        return try {
            val res = RetrofitClient.getApiService().getPreRideChecklist()
            if (res.isSuccess && res.data != null) Result.success(res.data)
            else Result.failure(Exception(res.message ?: "Failed to load checklist"))
        } catch (e: Exception) {
            Result.failure(parseHttpError(e, "Failed to load pre-ride checklist"))
        }
    }

    suspend fun savePreRideChecklist(checkedIds: List<String>): Result<PreRideChecklistResponseDto> {
        return try {
            val res = RetrofitClient.getApiService().savePreRideChecklist(mapOf("checked_ids" to checkedIds))
            if (res.isSuccess && res.data != null) Result.success(res.data)
            else Result.failure(Exception(res.message ?: "Failed to save checklist"))
        } catch (e: Exception) {
            Result.failure(parseHttpError(e, "Failed to save pre-ride checklist"))
        }
    }

    suspend fun getWeatherAdvisor(
        startLocation: String?,
        destination: String,
        travelDate: String?,
        departureTime: String?
    ): Result<WeatherAdvisorResponseDto> {
        return try {
            val res = RetrofitClient.getApiService().getWeatherAdvisor(startLocation, destination, travelDate, departureTime)
            if (res.isSuccess && res.data != null) Result.success(res.data)
            else Result.failure(Exception(res.message ?: "Weather advisor failed"))
        } catch (e: Exception) {
            Result.failure(parseHttpError(e, "Failed to load weather advisor"))
        }
    }

    suspend fun getBestSeason(
        destination: String,
        preferredMonth: String?,
        durationDays: Int?,
        startLocation: String?
    ): Result<BestSeasonResponseDto> {
        return try {
            val res = RetrofitClient.getApiService().getBestSeason(destination, preferredMonth, durationDays, startLocation)
            if (res.isSuccess && res.data != null) Result.success(res.data)
            else Result.failure(Exception(res.message ?: "Best season analysis failed"))
        } catch (e: Exception) {
            Result.failure(parseHttpError(e, "Failed to analyze best season"))
        }
    }

    suspend fun getGearAdvisor(
        destination: String,
        travelMonth: String,
        durationDays: Int,
        terrain: String,
        expectedWeather: String,
        ridingExperience: String
    ): Result<GearAdvisorResponseDto> {
        return try {
            val body = mapOf<String, Any>(
                "destination" to destination,
                "travel_month" to travelMonth,
                "duration_days" to durationDays,
                "terrain" to terrain,
                "expected_weather" to expectedWeather,
                "riding_experience" to ridingExperience
            )
            val res = RetrofitClient.getApiService().getGearAdvisor(body)
            if (res.isSuccess && res.data != null) Result.success(res.data)
            else Result.failure(Exception(res.message ?: "Gear advisor failed"))
        } catch (e: Exception) {
            Result.failure(parseHttpError(e, "Failed to load gear recommendations"))
        }
    }

}
