package com.example.routemate.data.remote

import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.http.*

interface ApiService {

    // --- HEALTH CHECK ---
    @GET("health")
    suspend fun getHealth(): ApiResponse<Map<String, Any>>

    // --- AUTHENTICATION ---
    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): ApiResponse<AuthData>

    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): ApiResponse<AuthData>

    @POST("auth/check-email")
    suspend fun checkEmail(@Body request: CheckEmailRequest): ApiResponse<CheckEmailResponseDto>

    @POST("auth/send-otp")
    suspend fun sendOtp(@Body request: SendOtpRequest): ApiResponse<SendOtpResponseDto>

    @POST("auth/verify-otp")
    suspend fun verifyOtp(@Body request: VerifyOtpRequest): ApiResponse<AuthData>

    @GET("auth/me")
    suspend fun getCurrentUser(): ApiResponse<UserDto>

    @POST("auth/logout")
    suspend fun logout(): ApiResponse<Unit>

    // --- PROFILE ---
    @GET("profile")
    suspend fun getProfile(): ApiResponse<ProfileDto>

    @PUT("profile")
    suspend fun updateProfile(@Body profile: ProfileDto): ApiResponse<ProfileDto>

    @POST("profile/photo")
    suspend fun uploadProfilePhoto(@Body request: UploadPhotoRequest): ApiResponse<UploadPhotoResponseDto>

    // --- HOME FEED ---
    @GET("home")
    suspend fun getHomeFeed(): ApiResponse<HomeFeedDto>

    // --- RIDERS (MATCH SCREEN) ---
    @GET("riders")
    suspend fun getRiders(
        @Query("destination") destination: String? = null,
        @Query("max_budget") maxBudget: Int? = null,
        @Query("level") level: String? = null
    ): ApiResponse<List<RiderDto>>

    @GET("riders/{id}")
    suspend fun getRiderDetails(@Path("id") id: String): ApiResponse<RiderDto>

    // --- TEAMS ---
    @GET("teams")
    suspend fun getTeams(): ApiResponse<List<TeamDto>>

    @GET("teams/{id}")
    suspend fun getTeamDetails(@Path("id") id: String): ApiResponse<TeamDto>

    @GET("teams/{id}/members")
    suspend fun getTeamMembers(@Path("id") id: String): ApiResponse<TeamMembersResponseDto>

    @POST("teams")
    suspend fun createTeam(@Body request: CreateTeamRequest): ApiResponse<TeamDto>

    @POST("teams/{id}/join")
    suspend fun joinTeam(@Path("id") id: String): ApiResponse<JoinResponseDto>

    // --- TRIPS & REQUESTS ---
    @POST("trips")
    suspend fun createTrip(@Body request: CreateTripRequest): ApiResponse<TripCreatedResponseDto>

    @POST("trips/{id}/join")
    suspend fun requestJoinTrip(@Path("id") id: String): ApiResponse<JoinResponseDto>

    @GET("trips/{id}/status")
    suspend fun getTripStatus(@Path("id") id: String): ApiResponse<TripStatusDto>

    // --- LIVE GPS NAVIGATION & LOCATION SHARING ---
    @POST("trips/{id}/locations")
    suspend fun updateLiveLocation(
        @Path("id") tripId: Int,
        @Body request: UpdateRiderLocationRequest
    ): ApiResponse<Unit>

    @GET("trips/{id}/locations")
    suspend fun getLiveLocations(
        @Path("id") tripId: Int
    ): ApiResponse<LiveTripLocationsResponseDto>

    @POST("trips/{id}/stop-sharing")
    suspend fun stopLocationSharing(
        @Path("id") tripId: Int
    ): ApiResponse<Unit>

    @GET("trips/{id}/meeting-point")
    suspend fun getTripMeetingPoint(
        @Path("id") tripId: Int
    ): ApiResponse<TripMeetingPointResponseDto>

    @PUT("trips/{id}/meeting-point")
    suspend fun updateMeetingPoint(
        @Path("id") tripId: Int,
        @Body request: UpdateMeetingPointRequest
    ): ApiResponse<MeetingPointDto>

    @PUT("trips/{id}/meeting-point/respond")
    suspend fun respondToMeetingPoint(
        @Path("id") tripId: Int,
        @Body request: RespondMeetingPointRequest
    ): ApiResponse<MeetingPointDto>

    @DELETE("trips/{id}/meeting-point")
    suspend fun deleteTripMeetingPoint(
        @Path("id") tripId: Int
    ): ApiResponse<Map<String, Any>>

    @PUT("trips/{id}/phase")
    suspend fun updateTripPhase(
        @Path("id") tripId: Int,
        @Body request: UpdateTripPhaseRequest
    ): ApiResponse<UpdateTripPhaseResponseDto>

    // --- LEARNING HUB ---
    @GET("learning")
    suspend fun getLearningResources(): ApiResponse<List<LearningResourceDto>>

    @POST("learning/{id}/progress")
    suspend fun saveLearningProgress(@Path("id") id: Int): ApiResponse<LearningProgressDto>

    // --- NOTIFICATIONS ---
    @GET("notifications")
    suspend fun getNotifications(): ApiResponse<List<NotificationDto>>

    @GET("notifications/unread-count")
    suspend fun getUnreadNotificationCount(): ApiResponse<UnreadCountDto>

    @PUT("notifications/{id}/read")
    suspend fun markNotificationRead(@Path("id") id: Int): ApiResponse<Unit>

    @PUT("notifications/read-all")
    suspend fun markAllNotificationsRead(): ApiResponse<Unit>

    @DELETE("notifications/clear")
    suspend fun clearAllNotifications(): ApiResponse<Unit>

    @POST("notifications/fcm-token")
    suspend fun registerFcmToken(@Body request: RegisterFcmTokenRequest): ApiResponse<Unit>

    @HTTP(method = "DELETE", path = "notifications/fcm-token", hasBody = true)
    suspend fun removeFcmToken(@Body request: RegisterFcmTokenRequest): ApiResponse<Unit>

    @GET("notifications/preferences")
    suspend fun getNotificationPreferences(): ApiResponse<NotificationPreferencesDto>

    @PUT("notifications/preferences")
    suspend fun updateNotificationPreferences(@Body request: NotificationPreferencesDto): ApiResponse<NotificationPreferencesDto>

    // --- TEAM GROUP CHAT ---
    @GET("teams/{id}/messages")
    suspend fun getTeamMessages(@Path("id") teamId: Int): ApiResponse<TeamMessagesResponseDto>

    @POST("teams/{id}/messages")
    suspend fun sendTeamMessage(
        @Path("id") teamId: Int,
        @Body request: SendMessageRequestDto
    ): ApiResponse<TeamMessageDto>

    // --- TEAM BUDGET & EXPENSES ---
    @GET("teams/{id}/expenses")
    suspend fun getTeamExpenses(@Path("id") teamId: Int): ApiResponse<TeamExpensesResponseDto>

    @POST("teams/{id}/expenses")
    suspend fun createTeamExpense(
        @Path("id") teamId: Int,
        @Body request: CreateExpenseRequestDto
    ): ApiResponse<TeamExpenseDto>

    @DELETE("expenses/{id}")
    suspend fun deleteTeamExpense(@Path("id") expenseId: Int): ApiResponse<Unit>

    @GET("teams/{id}/budget-summary")
    suspend fun getBudgetSummary(@Path("id") teamId: Int): ApiResponse<BudgetSummaryDto>

    // --- RIDER VERIFICATION ---
    @Multipart
    @POST("verification/upload-document")
    suspend fun uploadVerificationDocument(
        @Part("doc_slot") docSlot: RequestBody,
        @Part("document_type") documentType: RequestBody,
        @Part file: MultipartBody.Part
    ): ApiResponse<VerificationDocumentDto>

    @DELETE("verification/documents/{id}")
    suspend fun deleteVerificationDocument(
        @Path("id") documentId: Int
    ): ApiResponse<Map<String, Any>>

    @POST("verification/submit")
    suspend fun submitVerification(@Body request: SubmitVerificationRequest): ApiResponse<VerificationStatusDto>

    @Multipart
    @POST("verification/submit")
    suspend fun submitVerificationMultipart(
        @PartMap fields: Map<String, @JvmSuppressWildcards RequestBody>,
        @Part files: List<MultipartBody.Part>
    ): ApiResponse<VerificationStatusDto>

    @GET("verification/status")
    suspend fun getVerificationStatus(): ApiResponse<VerificationStatusDto>

    @POST("verification/check-vehicle-number")
    suspend fun checkVehicleNumber(@Body request: CheckVehicleNumberRequest): ApiResponse<CheckVehicleNumberResponseDto>

    @POST("verification/verify-number-plate")
    suspend fun verifyNumberPlate(@Body request: VerifyNumberPlateRequest): ApiResponse<VerifyNumberPlateResponseDto>

    @GET("admin/verifications")
    suspend fun getAdminVerifications(
        @Query("status") status: String = "pending"
    ): ApiResponse<AdminVerificationsResponseDto>

    @POST("admin/verifications/{id}/approve")
    suspend fun approveAdminVerification(
        @Path("id") id: Int
    ): ApiResponse<Map<String, Any>>

    @POST("admin/verifications/{id}/reject")
    suspend fun rejectAdminVerification(
        @Path("id") id: Int,
        @Body request: AdminRejectRequest
    ): ApiResponse<Map<String, Any>>

    @GET("feedback/eligible-partners")
    suspend fun getEligibleFeedbackPartners(): ApiResponse<EligibleFeedbackPartnersResponseDto>

    @GET("teams/{id}/feedback-targets")
    suspend fun getTeamFeedbackTargets(@Path("id") teamId: Int): ApiResponse<TeamFeedbackTargetsResponseDto>

    @POST("reviews")
    suspend fun submitPartnerFeedback(@Body request: CreateFeedbackRequest): ApiResponse<FeedbackSubmitResponseDto>

    @GET("users/{id}/trust-rating")
    suspend fun getRiderTrustRating(@Path("id") userId: Int): ApiResponse<RiderTrustSummaryDto>

    // --- RATINGS & REVIEWS ---
    @POST("reviews")
    suspend fun submitReview(@Body request: CreateReviewRequest): ApiResponse<RiderReviewDto>

    @GET("users/{id}/reviews")
    suspend fun getRiderReviews(
        @Path("id") userId: Int,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20
    ): ApiResponse<ReviewsListResponseDto>

    @GET("users/{id}/rating-summary")
    suspend fun getRatingSummary(@Path("id") userId: Int): ApiResponse<RatingSummaryDto>

    @POST("reviews/{id}/report")
    suspend fun reportReview(
        @Path("id") reviewId: Int,
        @Body request: ReportReviewRequest
    ): ApiResponse<Unit>

    // --- EMERGENCY CONTACTS ---
    @GET("emergency/contacts")
    suspend fun getEmergencyContacts(): ApiResponse<EmergencyContactsResponseDto>

    @POST("emergency/contacts")
    suspend fun addEmergencyContact(@Body request: SaveEmergencyContactRequest): ApiResponse<EmergencyContactDto>

    @PUT("emergency/contacts/{id}")
    suspend fun updateEmergencyContact(
        @Path("id") contactId: Int,
        @Body request: SaveEmergencyContactRequest
    ): ApiResponse<Unit>

    @DELETE("emergency/contacts/{id}")
    suspend fun deleteEmergencyContact(@Path("id") contactId: Int): ApiResponse<Unit>

    // --- EMERGENCY SOS ALERTS ---
    @POST("emergency/alerts")
    suspend fun triggerEmergencyAlert(@Body request: CreateEmergencyAlertRequest): ApiResponse<EmergencyAlertDto>

    @GET("emergency/history")
    suspend fun getEmergencyHistory(): ApiResponse<EmergencyHistoryResponseDto>

    @GET("emergency/alerts/{id}")
    suspend fun getEmergencyAlertDetails(@Path("id") alertId: Int): ApiResponse<EmergencyAlertDto>

    @POST("emergency/alerts/{id}/cancel")
    suspend fun cancelEmergencyAlert(@Path("id") alertId: Int): ApiResponse<Unit>

    // --- RIDER CONNECTION REQUESTS & ACCEPTANCE ---
    @POST("rider-requests")
    suspend fun createRideRequest(@Body request: CreateRideRequestRequest): ApiResponse<RideRequestItemDto>

    @GET("rider-requests/received")
    suspend fun getReceivedRideRequests(@Query("status") status: String? = null): ApiResponse<List<RideRequestItemDto>>

    @GET("rider-requests/sent")
    suspend fun getSentRideRequests(): ApiResponse<List<RideRequestItemDto>>

    @GET("rider-requests/pending-count")
    suspend fun getPendingRideRequestsCount(): ApiResponse<PendingCountDto>

    @GET("rider-requests/{id}")
    suspend fun getRideRequestDetails(@Path("id") requestId: Int): ApiResponse<RideRequestDetailsDto>

    @PUT("rider-requests/{id}/accept")
    suspend fun acceptRideRequest(@Path("id") requestId: Int): ApiResponse<Map<String, Any>>

    @PUT("rider-requests/{id}/reject")
    suspend fun rejectRideRequest(@Path("id") requestId: Int): ApiResponse<Map<String, Any>>

    @PUT("rider-requests/{id}/cancel")
    suspend fun cancelRideRequest(@Path("id") requestId: Int): ApiResponse<Map<String, Any>>

    @GET("rider-requests/connections")
    suspend fun getAcceptedConnections(): ApiResponse<List<RideConnectionDto>>

    @DELETE("rider-requests/connections/{id}")
    suspend fun disconnectConnection(@Path("id") connectionId: Int): ApiResponse<Map<String, Any>>

    @GET("teams/{id}/meeting-point")
    suspend fun getTeamMeetingPoint(@Path("id") teamId: Int): ApiResponse<MeetingPointResponseDto>

    @POST("teams/{id}/meeting-point")
    suspend fun updateTeamMeetingPoint(
        @Path("id") teamId: Int,
        @Body body: UpdateMeetingPointRequest
    ): ApiResponse<MeetingPointResponseDto>

    @GET("rider-requests/connections/{id}/meeting-point")
    suspend fun getConnectionMeetingPoint(@Path("id") connectionId: Int): ApiResponse<MeetingPointResponseDto>

    @POST("rider-requests/connections/{id}/meeting-point")
    suspend fun updateConnectionMeetingPoint(
        @Path("id") connectionId: Int,
        @Body body: UpdateMeetingPointRequest
    ): ApiResponse<MeetingPointResponseDto>

    @POST("teams/{id}/locations")
    suspend fun updateTeamLocation(
        @Path("id") teamId: Int,
        @Body request: UpdateRiderLocationRequest
    ): ApiResponse<Unit>

    @GET("teams/{id}/locations")
    suspend fun getTeamLocations(
        @Path("id") teamId: Int
    ): ApiResponse<LiveTripLocationsResponseDto>

    // --- AI TRIP PLANNER & ROUTE INTELLIGENCE ---
    @GET("ai/intelligence/compatibility")
    suspend fun getAiCompatibility(
        @Query("destination") destination: String? = null,
        @Query("travel_date") travelDate: String? = null,
        @Query("budget") budget: Double? = null,
        @Query("experience") experience: String? = null,
        @Query("riding_style") ridingStyle: String? = null,
        @Query("riding_pace") ridingPace: String? = null,
        @Query("motorcycle_cc") motorcycleCc: Int? = null,
        @Query("additional_preferences") additionalPreferences: String? = null
    ): ApiResponse<LearnedCompatibilityResponseDto>

    @GET("ai/intelligence/best-time")
    suspend fun getBestTimeToRide(
        @Query("destination") destination: String,
        @Query("starting_location") startingLocation: String? = null,
        @Query("travel_date") travelDate: String? = null,
        @Query("departure_time") departureTime: String? = null
    ): ApiResponse<BestTimePredictionDto>

    @GET("ai/intelligence/preferences")
    suspend fun getRiderPreferences(): ApiResponse<RiderPreferencesDto>

    @POST("ai/intelligence/preferences")
    suspend fun saveRiderPreferences(
        @Body request: Map<String, @JvmSuppressWildcards Any>
    ): ApiResponse<RiderPreferencesDto>

    @POST("ai/intelligence/safety-advisor")
    suspend fun getSafetyAdvisor(
        @Body request: Map<String, @JvmSuppressWildcards Any>
    ): ApiResponse<SafetyAdvisorResponseDto>

    @POST("ai/intelligence/weather-planning")
    suspend fun getWeatherAwarePlanning(
        @Body request: Map<String, @JvmSuppressWildcards Any>
    ): ApiResponse<WeatherAwarePlanningResponseDto>

    @POST("ai/intelligence/rest-stops")
    suspend fun getSmartRestStops(
        @Body request: Map<String, @JvmSuppressWildcards Any>
    ): ApiResponse<SmartRestStopsResponseDto>

    @POST("ai/intelligence/rest-stops/select")
    suspend fun selectRestStop(
        @Body request: Map<String, @JvmSuppressWildcards Any>
    ): ApiResponse<Map<String, Any>>

    @POST("ai/intelligence/rest-stops/{stopId}/respond")
    suspend fun respondRestStop(
        @Path("stopId") stopId: Int,
        @Body request: Map<String, @JvmSuppressWildcards Any>
    ): ApiResponse<Map<String, Any>>

    @POST("ai/intelligence/cost-prediction")
    suspend fun predictTripCost(
        @Body request: Map<String, @JvmSuppressWildcards Any>
    ): ApiResponse<TripCostPredictionDto>

    @POST("ai/intelligence/fuel-calculator")
    suspend fun calculateFuel(
        @Body request: Map<String, @JvmSuppressWildcards Any>
    ): ApiResponse<FuelCalculatorResponseDto>

    @GET("ai/intelligence/pre-ride-checklist")
    suspend fun getPreRideChecklist(): ApiResponse<PreRideChecklistResponseDto>

    @POST("ai/intelligence/pre-ride-checklist")
    suspend fun savePreRideChecklist(
        @Body request: Map<String, @JvmSuppressWildcards Any>
    ): ApiResponse<PreRideChecklistResponseDto>

    @GET("ai/intelligence/weather-advisor")
    suspend fun getWeatherAdvisor(
        @Query("start_location") startLocation: String? = null,
        @Query("destination") destination: String,
        @Query("travel_date") travelDate: String? = null,
        @Query("departure_time") departureTime: String? = null
    ): ApiResponse<WeatherAdvisorResponseDto>

    @GET("ai/intelligence/best-season")
    suspend fun getBestSeason(
        @Query("destination") destination: String,
        @Query("preferred_month") preferredMonth: String? = null,
        @Query("duration_days") durationDays: Int? = null,
        @Query("start_location") startLocation: String? = null
    ): ApiResponse<BestSeasonResponseDto>

    @POST("ai/intelligence/gear-advisor")
    suspend fun getGearAdvisor(
        @Body request: Map<String, @JvmSuppressWildcards Any>
    ): ApiResponse<GearAdvisorResponseDto>

    @GET("ai/intelligence/behaviour-score")
    suspend fun getRidingBehaviourScore(
        @Query("trip_id") tripId: Int? = null
    ): ApiResponse<RidingBehaviourScoreDto>

    @GET("ai/intelligence/trust-score/{userId}")
    suspend fun getRiderTrustScore(
        @Path("userId") userId: Int
    ): ApiResponse<RiderTrustProfileDto>

    @GET("ai/intelligence/moderation")
    suspend fun getModerationDashboard(): ApiResponse<ModerationDashboardDto>

    @POST("ai/intelligence/moderation/review")
    suspend fun submitModerationReviewDecision(
        @Body request: Map<String, @JvmSuppressWildcards Any>
    ): ApiResponse<Map<String, Any>>

    @POST("ai/intelligence/moderation/profile")
    suspend fun submitModerationProfileDecision(
        @Body request: Map<String, @JvmSuppressWildcards Any>
    ): ApiResponse<Map<String, Any>>

    @POST("ai/plan-trip")
    suspend fun planAiTrip(@Body request: TripPlanRequest): ApiResponse<GeneratedTripPlanDto>

    @GET("ai/suggestions")
    suspend fun getAiSuggestions(): ApiResponse<List<AiSuggestionDto>>

    @POST("ai/calculate-budget")
    suspend fun calculateAiBudget(@Body request: Map<String, Any>): ApiResponse<BudgetBreakdownDto>

    @POST("ai/save-plan")
    suspend fun saveAiTripPlan(@Body planData: Map<String, Any?>): ApiResponse<Map<String, Any>>

    @GET("ai/saved-plans")
    suspend fun getSavedAiPlans(): ApiResponse<List<SavedPlanSummaryDto>>

    @GET("ai/saved-plans/{id}")
    suspend fun getSavedAiPlanDetails(@Path("id") id: Int): ApiResponse<Map<String, Any?>>

    @DELETE("ai/saved-plans/{id}")
    suspend fun deleteSavedAiPlan(@Path("id") id: Int): ApiResponse<Unit>

    @GET("ai/history")
    suspend fun getAiHistory(): ApiResponse<List<ConversationHistoryDto>>

    @DELETE("ai/history/{id}")
    suspend fun deleteAiHistory(@Path("id") id: Int): ApiResponse<Unit>

    @POST("ai/feedback")
    suspend fun submitAiFeedback(@Body request: Map<String, Any?>): ApiResponse<Map<String, Any>>

    // --- DESTINATION DISCOVERY & HIMALAYAN EXPEDITIONS ---
    @GET("destinations")
    suspend fun getDestinations(
        @Query("search") search: String? = null,
        @Query("region") region: String? = null,
        @Query("state") state: String? = null,
        @Query("category") category: String? = null,
        @Query("difficulty") difficulty: String? = null,
        @Query("season") season: String? = null,
        @Query("month") month: String? = null,
        @Query("high_altitude") highAltitude: Boolean? = null,
        @Query("permit_required") permitRequired: Boolean? = null,
        @Query("featured") featured: Boolean? = null,
        @Query("sort") sort: String? = null,
        @Query("limit") limit: Int = 100,
        @Query("offset") offset: Int = 0
    ): ApiResponse<DestinationListData>

    @GET("destinations/{id}")
    suspend fun getDestinationDetails(
        @Path("id") id: Int
    ): ApiResponse<DestinationDetailData>

    @GET("destinations/seasonal")
    suspend fun getSeasonalDestinations(
        @Query("month") month: String? = null
    ): ApiResponse<SeasonalDestinationsData>

    @GET("destinations/categories")
    suspend fun getDestinationCategories(): ApiResponse<DestinationCategoriesData>

    @GET("destinations/favorites")
    suspend fun getFavoriteDestinations(): ApiResponse<DestinationListData>

    @POST("destinations/{id}/favorite")
    suspend fun toggleFavoriteDestination(
        @Path("id") id: Int
    ): ApiResponse<ToggleFavoriteData>

    @GET("destinations/search-online")
    suspend fun searchDestinationsOnline(
        @Query("q") query: String
    ): ApiResponse<OnlineSearchResultsData>
}

