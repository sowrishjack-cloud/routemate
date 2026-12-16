package com.example.routemate.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.routemate.data.remote.*
import com.example.routemate.data.repository.LiveNavigationRepository
import com.example.routemate.data.repository.toDomain
import com.example.routemate.models.*
import com.example.routemate.services.RiderGpsData
import com.example.routemate.utils.RiderStartInput
import com.example.routemate.utils.RouteConvergenceEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class LiveNavigationViewModel(
    private val repository: LiveNavigationRepository = LiveNavigationRepository()
) : ViewModel() {

    companion object {
        const val POLL_INTERVAL_MS = 2500L
        const val DEFAULT_ARRIVAL_RADIUS_METERS = 100f
        const val OFFLINE_THRESHOLD_SECONDS = 30
        const val STALE_REMOVE_SECONDS = 300
        private val RIDER_ROUTE_COLORS = listOf(
            "#2563EB", "#EA580C", "#16A34A", "#9333EA",
            "#0891B2", "#DB2777", "#D97706", "#4F46E5"
        )
    }

    private val _uiState = MutableStateFlow(LiveNavigationUiState())
    val uiState: StateFlow<LiveNavigationUiState> = _uiState.asStateFlow()

    private var pollingJob: Job? = null
    private var searchJob: Job? = null
    private var latestGpsData: RiderGpsData = RiderGpsData()
    private var latestRemoteRiders: List<LiveRiderLocationDto> = emptyList()
    private var lastLocalGpsTimestamp: Long = 0L
    private var lastPushTimeMs: Long = 0L
    private var lastPushedLat: Double = 0.0
    private var lastPushedLng: Double = 0.0
    private var isSharingEnabled: Boolean = true
    private var hasAutoTriggeredPhase2 = false
    private var hasComputedInitialConvergence = false
    private var initializedKey: String = ""

    fun initTrip(
        tripId: Int,
        entryMode: NavigationEntryMode,
        startCity: String,
        destCity: String,
        meetingPointName: String,
        initialStartCoords: CoordinatesDto?,
        initialDestCoords: CoordinatesDto?,
        initialRouteResult: OsrmRouteResultDto?,
        currentUserId: Int
    ) {
        val key = "${tripId}_${entryMode.name}"
        if (initializedKey == key && _uiState.value.tripId == tripId) return
        initializedKey = key
        hasAutoTriggeredPhase2 = false
        hasComputedInitialConvergence = false

        _uiState.update {
            LiveNavigationUiState(
                tripId = tripId,
                entryMode = entryMode,
                currentUserId = currentUserId,
                startCity = startCity,
                destCity = destCity,
                startCoords = initialStartCoords,
                destCoords = initialDestCoords,
                tripPhase = if (entryMode == NavigationEntryMode.DIRECT_TRIP) TripPhase.TO_DESTINATION else TripPhase.PLANNING,
                activeRoute = initialRouteResult,
                isLoadingRoute = initialRouteResult == null
            )
        }

        viewModelScope.launch {
            val sCoords = initialStartCoords ?: if (_uiState.value.startCity.isNotBlank()) DynamicRoutingEngine.geocodeLocationOrNull(_uiState.value.startCity) else null
            val dCoords = initialDestCoords ?: if (_uiState.value.destCity.isNotBlank()) DynamicRoutingEngine.geocodeLocationOrNull(_uiState.value.destCity) else null
            _uiState.update { state ->
                state.copy(
                    startCoords = sCoords ?: state.startCoords,
                    destCoords = dCoords ?: state.destCoords,
                    routeError = if (dCoords == null && _uiState.value.destCity.isNotBlank()) "Unable to resolve coordinates for '${_uiState.value.destCity}'." else state.routeError
                )
            }

            if (entryMode == NavigationEntryMode.MEETING_POINT) {
                repository.getTripMeetingPoint(tripId).onSuccess { mpRes ->
                    val remoteMp = mpRes.meetingPoint?.toDomain()
                    val rawPhase = TripPhase.fromString(mpRes.tripPhase)
                    // Never enter Phase 2 automatically if meeting point is still PENDING
                    val safePhase = if (rawPhase == TripPhase.TO_DESTINATION && remoteMp?.status == MeetingPointStatus.PENDING) {
                        TripPhase.TO_MEETING_POINT
                    } else if (remoteMp != null && rawPhase == TripPhase.PLANNING) {
                        TripPhase.TO_MEETING_POINT
                    } else {
                        rawPhase
                    }
                    _uiState.update { state ->
                        state.copy(
                            creatorId = mpRes.creatorId,
                            tripPhase = safePhase,
                            meetingPointState = state.meetingPointState.copy(meetingPoint = remoteMp)
                        )
                    }
                }
            }

            refreshActiveRoute()
            startPolling(tripId)
        }
    }

    fun setSharingActive(enabled: Boolean) {
        isSharingEnabled = enabled
        val tripId = _uiState.value.tripId
        if (!enabled && tripId > 0) {
            viewModelScope.launch { repository.stopSharing(tripId) }
        } else if (enabled && tripId > 0 && latestGpsData.isGpsActive && latestGpsData.latitude != 0.0) {
            pushLocationIfNeeded(tripId, latestGpsData, force = true)
        }
    }

    private fun pushLocationIfNeeded(tripId: Int, gps: RiderGpsData, force: Boolean = false) {
        if (!isSharingEnabled || tripId <= 0) return
        if (!gps.isGpsActive || gps.latitude == 0.0 && gps.longitude == 0.0) return
        if (gps.latitude.isNaN() || gps.longitude.isNaN()) return
        val now = System.currentTimeMillis()
        val movedMeters = if (lastPushedLat != 0.0) {
            RouteConvergenceEngine.haversineMeters(lastPushedLat, lastPushedLng, gps.latitude, gps.longitude)
        } else 999.0
        if (!force && movedMeters < 6.0 && (now - lastPushTimeMs) < 1500L) return

        lastPushTimeMs = now
        lastPushedLat = gps.latitude
        lastPushedLng = gps.longitude
        viewModelScope.launch {
            repository.updateLocation(
                tripId = tripId,
                latitude = gps.latitude,
                longitude = gps.longitude,
                speed = gps.speedKmh,
                bearing = gps.bearing,
                accuracy = gps.accuracy,
                isSharing = true,
                timestamp = gps.timestamp
            )
        }
    }

    private fun startPolling(tripId: Int) {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            while (isActive) {
                // Push our latest GPS using authenticated user token when sharing is enabled
                if (isSharingEnabled && latestGpsData.isGpsActive && latestGpsData.latitude != 0.0) {
                    val pushRes = repository.updateLocation(
                        tripId = tripId,
                        latitude = latestGpsData.latitude,
                        longitude = latestGpsData.longitude,
                        speed = latestGpsData.speedKmh,
                        bearing = latestGpsData.bearing,
                        accuracy = latestGpsData.accuracy,
                        isSharing = true,
                        timestamp = latestGpsData.timestamp
                    )
                    pushRes.onFailure { err ->
                        if (err is com.example.routemate.data.repository.AuthExpiredException) {
                            _uiState.update {
                                it.copy(
                                    isAuthError = true,
                                    syncErrorMessage = err.message
                                )
                            }
                        }
                    }
                }

                repository.getLiveRiderLocations(tripId).onSuccess { data ->
                    val prevMp = _uiState.value.meetingPointState.meetingPoint
                    val remoteMp = if (_uiState.value.entryMode == NavigationEntryMode.MEETING_POINT) {
                        data.meetingPointData?.toDomain()
                    } else null
                    val rawRemotePhase = TripPhase.fromString(data.tripPhase)
                    val prevPhase = _uiState.value.tripPhase

                    latestRemoteRiders = data.riders.filter {
                        it.updatedSecondsAgo <= STALE_REMOVE_SECONDS &&
                            !(it.latitude == 0.0 && it.longitude == 0.0) &&
                            !it.latitude.isNaN() && !it.longitude.isNaN()
                    }
                    Log.d("LiveNavVM", "Polled trip=$tripId riders=${latestRemoteRiders.size} connected=${data.connectedRiderCount} phase=$rawRemotePhase")

                    val effectivePhase = if (_uiState.value.entryMode == NavigationEntryMode.DIRECT_TRIP) {
                        TripPhase.TO_DESTINATION
                    } else if (rawRemotePhase == TripPhase.TO_DESTINATION && remoteMp?.status == MeetingPointStatus.PENDING) {
                        TripPhase.TO_MEETING_POINT
                    } else if (remoteMp != null && rawRemotePhase == TripPhase.PLANNING) {
                        TripPhase.TO_MEETING_POINT
                    } else {
                        rawRemotePhase
                    }

                    val mpChanged = (prevMp?.lat != remoteMp?.lat || prevMp?.lng != remoteMp?.lng ||
                        prevMp?.label != remoteMp?.label || prevMp?.status != remoteMp?.status ||
                        prevMp?.acceptedBy != remoteMp?.acceptedBy)
                    val phaseChangedToDest = (prevPhase != TripPhase.TO_DESTINATION && effectivePhase == TripPhase.TO_DESTINATION)

                    val remoteStartCoords = if (data.startLat != null && data.startLng != null && data.startLat != 0.0) {
                        CoordinatesDto(data.startLat, data.startLng)
                    } else null

                    val remoteDestCoords = if (data.destLat != null && data.destLng != null && data.destLat != 0.0) {
                        CoordinatesDto(data.destLat, data.destLng)
                    } else null

                    _uiState.update { state ->
                        state.copy(
                            creatorId = if (data.creatorId > 0) data.creatorId else state.creatorId,
                            connectedRiderCount = maxOf(data.connectedRiderCount, latestRemoteRiders.size),
                            startCoords = remoteStartCoords ?: state.startCoords,
                            destCoords = remoteDestCoords ?: state.destCoords,
                            tripPhase = effectivePhase,
                            isSyncOffline = false,
                            isAuthError = false,
                            syncErrorMessage = null,
                            lastPollTimestamp = System.currentTimeMillis(),
                            meetingPointState = state.meetingPointState.copy(
                                meetingPoint = remoteMp ?: state.meetingPointState.meetingPoint
                            )
                        )
                    }

                    recalculateRiderProgress()

                    // Auto-compute route-convergence meeting point if in MEETING_POINT mode & none is set yet
                    if (_uiState.value.entryMode == NavigationEntryMode.MEETING_POINT &&
                        _uiState.value.meetingPointState.meetingPoint == null &&
                        !hasComputedInitialConvergence &&
                        !_uiState.value.meetingPointState.isComputingConvergence &&
                        _uiState.value.riderProgressList.size >= 2
                    ) {
                        hasComputedInitialConvergence = true
                        computeConvergenceMeetingPoint()
                    } else if (mpChanged && remoteMp != null && effectivePhase == TripPhase.TO_MEETING_POINT) {
                        hasAutoTriggeredPhase2 = false
                        refreshActiveRoute()
                    }

                    if (phaseChangedToDest) {
                        hasAutoTriggeredPhase2 = true
                        refreshActiveRoute()
                    }
                }.onFailure { err ->
                    Log.e("LiveNavVM", "Poll error for trip=$tripId: ${err.message}")
                    if (err is com.example.routemate.data.repository.AuthExpiredException) {
                        _uiState.update {
                            it.copy(
                                isAuthError = true,
                                isSyncOffline = false,
                                syncErrorMessage = err.message
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                isSyncOffline = true,
                                syncErrorMessage = "Network disconnected — retrying live GPS sync..."
                            )
                        }
                    }
                }
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    fun computeConvergenceMeetingPoint() {
        val state = _uiState.value
        val dest = state.destCoords ?: return
        if (state.riderProgressList.size < 2) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    meetingPointState = it.meetingPointState.copy(
                        isComputingConvergence = true,
                        noNaturalMergeMessage = null,
                        error = null
                    )
                )
            }

            val inputs = state.riderProgressList
                .filter { it.lat != 0.0 && it.lng != 0.0 }
                .map {
                    RiderStartInput(
                        riderId = it.riderId,
                        name = it.name,
                        coords = CoordinatesDto(it.lat, it.lng),
                        speedKmh = it.speed
                    )
                }

            val conv = RouteConvergenceEngine.computeConvergenceMeetingPoint(
                riders = inputs,
                destinationCoords = dest,
                destinationName = state.destCity
            )

            if (conv != null) {
                _uiState.update {
                    it.copy(
                        meetingPointState = it.meetingPointState.copy(
                            isComputingConvergence = false,
                            noNaturalMergeMessage = conv.message
                        )
                    )
                }
                saveMeetingPointInternal(
                    lat = conv.lat,
                    lng = conv.lng,
                    label = conv.label,
                    status = MeetingPointStatus.PENDING
                )
            } else {
                _uiState.update {
                    it.copy(
                        meetingPointState = it.meetingPointState.copy(
                            isComputingConvergence = false,
                            noNaturalMergeMessage = "No natural meeting point; use Start Trip or tap the map."
                        )
                    )
                }
            }
        }
    }

    fun onGpsUpdated(gpsData: RiderGpsData) {
        if (gpsData.isGpsActive && gpsData.timestamp < lastLocalGpsTimestamp) return
        if (gpsData.isGpsActive && !gpsData.latitude.isNaN() && !gpsData.longitude.isNaN()) {
            lastLocalGpsTimestamp = gpsData.timestamp
        }
        latestGpsData = gpsData
        recalculateRiderProgress()
        pushLocationIfNeeded(_uiState.value.tripId, gpsData, force = false)
    }

    fun onMapLongPressed(lat: Double, lng: Double) {
        val state = _uiState.value
        if (!state.canModifyMeetingPoint) {
            _uiState.update {
                it.copy(statusBannerMessage = "Meeting point is locked after Phase 2 starts.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    meetingPointState = it.meetingPointState.copy(
                        isReverseGeocoding = true,
                        isMoveModeActive = false,
                        error = null
                    )
                )
            }
            val label = DynamicRoutingEngine.reverseGeocodeForMeetingPoint(lat, lng)
            saveMeetingPointInternal(lat = lat, lng = lng, label = label, status = MeetingPointStatus.PENDING)
        }
    }

    fun respondToMeetingPoint(accept: Boolean) {
        val state = _uiState.value
        if (state.meetingPointState.meetingPoint == null) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(meetingPointState = it.meetingPointState.copy(isSaving = true, error = null))
            }
            repository.respondToMeetingPoint(state.tripId, accept).onSuccess { updated ->
                _uiState.update {
                    it.copy(
                        meetingPointState = it.meetingPointState.copy(
                            meetingPoint = updated,
                            isSaving = false
                        ),
                        statusBannerMessage = if (updated.status == MeetingPointStatus.CONFIRMED) {
                            "Meeting point confirmed by all riders!"
                        } else if (accept) {
                            "Accepted! Waiting for other riders to confirm."
                        } else {
                            "Meeting point rejected. Long-press map to pick another."
                        }
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        meetingPointState = it.meetingPointState.copy(
                            isSaving = false,
                            error = err.message ?: "Failed to respond"
                        )
                    )
                }
            }
        }
    }

    fun selectSearchResult(result: GeocodingResultDto) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(meetingPointState = it.meetingPointState.copy(showPickerSheet = false, isMoveModeActive = false))
            }
            saveMeetingPointInternal(
                lat = result.latitude,
                lng = result.longitude,
                label = result.displayName.substringBefore(",").trim().ifBlank { result.displayName },
                status = MeetingPointStatus.PENDING
            )
        }
    }

    fun selectSuggestedSpot(spot: SuggestedSpot) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(meetingPointState = it.meetingPointState.copy(showPickerSheet = false, isMoveModeActive = false))
            }
            saveMeetingPointInternal(
                lat = spot.lat,
                lng = spot.lng,
                label = spot.label,
                status = MeetingPointStatus.PENDING
            )
        }
    }

    fun renameMeetingPoint(newLabel: String) {
        val clean = newLabel.trim()
        val mp = _uiState.value.meetingPointState.meetingPoint ?: return
        if (clean.isBlank() || !_uiState.value.canModifyMeetingPoint) return

        viewModelScope.launch {
            _uiState.update { it.copy(meetingPointState = it.meetingPointState.copy(showEditLabelDialog = false)) }
            saveMeetingPointInternal(lat = mp.lat, lng = mp.lng, label = clean, status = mp.status)
        }
    }

    fun requestClearMeetingPoint() {
        if (!_uiState.value.canModifyMeetingPoint) return
        _uiState.update {
            it.copy(meetingPointState = it.meetingPointState.copy(showClearConfirmDialog = true))
        }
    }

    fun dismissClearConfirmDialog() {
        _uiState.update {
            it.copy(meetingPointState = it.meetingPointState.copy(showClearConfirmDialog = false))
        }
    }

    fun confirmClearMeetingPoint() {
        val state = _uiState.value
        if (!state.canModifyMeetingPoint) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    meetingPointState = it.meetingPointState.copy(
                        isSaving = true,
                        showClearConfirmDialog = false,
                        error = null
                    )
                )
            }
            repository.clearMeetingPoint(state.tripId).onSuccess {
                hasAutoTriggeredPhase2 = false
                _uiState.update {
                    it.copy(
                        tripPhase = TripPhase.PLANNING,
                        phase1RiderRoutes = emptyList(),
                        phase1Route = null,
                        meetingPointState = it.meetingPointState.copy(meetingPoint = null, isSaving = false)
                    )
                }
                refreshActiveRoute()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(meetingPointState = it.meetingPointState.copy(isSaving = false, error = err.message))
                }
            }
        }
    }

    private suspend fun saveMeetingPointInternal(
        lat: Double,
        lng: Double,
        label: String,
        status: MeetingPointStatus
    ) {
        val state = _uiState.value
        _uiState.update {
            it.copy(
                meetingPointState = it.meetingPointState.copy(
                    isSaving = true,
                    isReverseGeocoding = false,
                    error = null
                )
            )
        }

        repository.saveMeetingPoint(
            tripId = state.tripId,
            lat = lat,
            lng = lng,
            label = label.ifBlank { "Dropped pin" },
            status = status
        ).onSuccess { savedMp ->
            hasAutoTriggeredPhase2 = false
            _uiState.update {
                val nextPhase = if (it.tripPhase == TripPhase.PLANNING) TripPhase.TO_MEETING_POINT else it.tripPhase
                it.copy(
                    tripPhase = nextPhase,
                    meetingPointState = it.meetingPointState.copy(meetingPoint = savedMp, isSaving = false, error = null)
                )
            }
            recalculateRiderProgress()
            refreshActiveRoute()
        }.onFailure { err ->
            _uiState.update {
                it.copy(meetingPointState = it.meetingPointState.copy(isSaving = false, error = err.message))
            }
        }
    }

    fun requestStartTripToDestination() {
        val state = _uiState.value
        if (!state.canStartTripToDestination) return
        if (!state.allRidersArrived) {
            _uiState.update {
                it.copy(meetingPointState = it.meetingPointState.copy(showStartPhase2ConfirmDialog = true))
            }
        } else {
            startTripToDestination(isAuto = false, force = true)
        }
    }

    fun dismissStartPhase2ConfirmDialog() {
        _uiState.update {
            it.copy(meetingPointState = it.meetingPointState.copy(showStartPhase2ConfirmDialog = false))
        }
    }

    fun confirmStartPhase2Anyway() {
        dismissStartPhase2ConfirmDialog()
        startTripToDestination(isAuto = false, force = true)
    }

    fun startTripToDestination(isAuto: Boolean = false, force: Boolean = false) {
        val state = _uiState.value
        if (state.isTransitioningPhase || state.tripPhase == TripPhase.TO_DESTINATION || state.tripPhase == TripPhase.COMPLETED) {
            return
        }
        val mp = state.meetingPointState.meetingPoint ?: return
        // Do not auto-start Phase 2 while status is PENDING
        if (isAuto && mp.status != MeetingPointStatus.CONFIRMED) return

        viewModelScope.launch {
            _uiState.update { it.copy(isTransitioningPhase = true, isLoadingRoute = true, routeError = null) }

            val phaseRes = repository.updateTripPhase(state.tripId, TripPhase.TO_DESTINATION, force = force)
            if (phaseRes.isFailure) {
                _uiState.update {
                    it.copy(
                        isTransitioningPhase = false,
                        isLoadingRoute = false,
                        routeError = phaseRes.exceptionOrNull()?.message ?: "Failed to start Phase 2"
                    )
                }
                return@launch
            }

            val dest = state.destCoords ?: DynamicRoutingEngine.geocodeLocation(state.destCity)
            val routeRes = DynamicRoutingEngine.fetchOsrmRoadRoute(listOf(CoordinatesDto(mp.lat, mp.lng), dest))

            routeRes.onSuccess { route ->
                hasAutoTriggeredPhase2 = true
                _uiState.update {
                    it.copy(
                        tripPhase = TripPhase.TO_DESTINATION,
                        phase1RiderRoutes = emptyList(),
                        phase1Route = null,
                        phase2Route = route,
                        activeRoute = route,
                        isTransitioningPhase = false,
                        isLoadingRoute = false,
                        routeError = null,
                        statusBannerMessage = if (isAuto) {
                            "All riders arrived! Starting Phase 2 to ${state.destCity}"
                        } else {
                            "Phase 2 started: ${mp.label} → ${state.destCity}"
                        }
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        tripPhase = TripPhase.TO_DESTINATION,
                        phase1RiderRoutes = emptyList(),
                        phase1Route = null,
                        isTransitioningPhase = false,
                        isLoadingRoute = false,
                        routeError = err.message ?: "Unable to fetch route to ${state.destCity}. Tap Retry."
                    )
                }
            }
        }
    }

    fun refreshActiveRoute() {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingRoute = true, routeError = null) }

            val mp = state.meetingPointState.meetingPoint
            val start = if (latestGpsData.isGpsActive && latestGpsData.latitude != 0.0) {
                CoordinatesDto(latestGpsData.latitude, latestGpsData.longitude)
            } else {
                state.startCoords ?: DynamicRoutingEngine.geocodeLocation(state.startCity)
            }
            val dest = state.destCoords ?: DynamicRoutingEngine.geocodeLocation(state.destCity)

            if (state.entryMode == NavigationEntryMode.DIRECT_TRIP || state.tripPhase == TripPhase.TO_DESTINATION) {
                val origin = if (state.entryMode == NavigationEntryMode.MEETING_POINT && mp != null) {
                    CoordinatesDto(mp.lat, mp.lng)
                } else start

                DynamicRoutingEngine.fetchOsrmRoadRoute(listOf(origin, dest)).onSuccess { r ->
                    _uiState.update {
                        it.copy(
                            phase1RiderRoutes = emptyList(),
                            phase1Route = null,
                            phase2Route = r,
                            activeRoute = r,
                            isLoadingRoute = false,
                            routeError = null
                        )
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(isLoadingRoute = false, routeError = err.message ?: "Unable to calculate route.")
                    }
                }
            } else if (mp != null) {
                val mpCoord = CoordinatesDto(mp.lat, mp.lng)
                val p2Deferred = async { DynamicRoutingEngine.fetchOsrmRoadRoute(listOf(mpCoord, dest)) }

                // Fetch each rider's Phase 1 route to the meeting point
                val ridersToRoute = state.riderProgressList.ifEmpty {
                    listOf(
                        RiderProgress(
                            riderId = state.currentUserId,
                            name = "You",
                            lat = start.lat,
                            lng = start.lon,
                            distanceToMeetingPoint = 0.0,
                            etaToMeetingPoint = 0.0,
                            state = RiderMeetingState.HEADING,
                            isCurrentUser = true
                        )
                    )
                }

                val p1Routes = ridersToRoute.mapIndexed { idx, r ->
                    async {
                        val riderStartLat = if (r.lat != 0.0 && !r.lat.isNaN()) r.lat else start.lat
                        val riderStartLng = if (r.lng != 0.0 && !r.lng.isNaN()) r.lng else start.lon
                        val res = DynamicRoutingEngine.fetchOsrmRoadRoute(listOf(CoordinatesDto(riderStartLat, riderStartLng), mpCoord))
                        res.getOrNull()?.let { route ->
                            r.isCurrentUser to RiderPhase1Route(
                                riderId = r.riderId,
                                riderName = r.name,
                                colorHex = RIDER_ROUTE_COLORS[idx % RIDER_ROUTE_COLORS.size],
                                coordinates = route.coordinates,
                                distanceKm = route.distanceKm,
                                durationMinutes = route.durationMinutes
                            ) to route
                        }
                    }
                }.awaitAll().filterNotNull()

                val myRoute = p1Routes.firstOrNull { it.first.first }?.second ?: p1Routes.firstOrNull()?.second
                val p2Res = p2Deferred.await()

                if (myRoute != null) {
                    _uiState.update {
                        it.copy(
                            phase1RiderRoutes = p1Routes.map { item -> item.first.second },
                            phase1Route = myRoute,
                            phase2Route = p2Res.getOrNull(),
                            activeRoute = myRoute,
                            isLoadingRoute = false,
                            routeError = null
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(isLoadingRoute = false, routeError = "Unable to calculate Phase 1 route to ${mp.label}.")
                    }
                }
            } else {
                DynamicRoutingEngine.fetchOsrmRoadRoute(listOf(start, dest)).onSuccess { r ->
                    _uiState.update { it.copy(activeRoute = r, isLoadingRoute = false, routeError = null) }
                }.onFailure { err ->
                    _uiState.update { it.copy(isLoadingRoute = false, routeError = err.message) }
                }
            }
        }
    }

    fun recalculateRiderProgress() {
        val state = _uiState.value
        val mp = state.meetingPointState.meetingPoint
        val radius = state.arrivalRadiusMeters
        val list = mutableListOf<RiderProgress>()

        // 1. Current user
        val selfRemote = latestRemoteRiders.firstOrNull { it.userId == state.currentUserId }
        val curLat = if (latestGpsData.latitude != 0.0) latestGpsData.latitude else (state.startCoords?.lat ?: 0.0)
        val curLon = if (latestGpsData.longitude != 0.0) latestGpsData.longitude else (state.startCoords?.lon ?: 0.0)
        if (curLat != 0.0 && curLon != 0.0) {
            val distMeters = if (mp != null) RouteConvergenceEngine.haversineMeters(curLat, curLon, mp.lat, mp.lng) else 0.0
            val effSpeed = maxOf(latestGpsData.speedKmh, 35f)
            val etaMins = (distMeters / 1000.0 / effSpeed) * 60.0
            val riderState = when {
                !latestGpsData.isGpsActive -> RiderMeetingState.OFFLINE
                mp != null && distMeters <= radius -> RiderMeetingState.ARRIVED
                else -> RiderMeetingState.HEADING
            }
            val selfName = selfRemote?.userName?.takeIf { it.isNotBlank() }
                ?: SessionManager.getInstanceOrNull()?.getUserName()?.takeIf { !it.isNullOrBlank() }
                ?: "You"
            list.add(
                RiderProgress(
                    riderId = state.currentUserId,
                    name = selfName,
                    avatarUrl = selfRemote?.userAvatar,
                    motorcycle = selfRemote?.motorcycle,
                    motorcycleCc = selfRemote?.motorcycleCc,
                    cityState = selfRemote?.cityState,
                    isVerified = selfRemote?.isVerified ?: false,
                    membershipStatus = selfRemote?.membershipStatus ?: "You",
                    lat = curLat,
                    lng = curLon,
                    speed = latestGpsData.speedKmh,
                    heading = latestGpsData.bearing,
                    lastUpdate = "Just now",
                    distanceToMeetingPoint = distMeters,
                    etaToMeetingPoint = etaMins,
                    state = riderState,
                    isCurrentUser = true,
                    updatedSecondsAgo = 0
                )
            )
        }

        // 2. Remote connected riders (> 30s without update = OFFLINE; > 300s pruned)
        latestRemoteRiders
            .filter { it.userId != state.currentUserId && it.updatedSecondsAgo <= STALE_REMOVE_SECONDS }
            .forEach { r ->
                val distMeters = if (mp != null) RouteConvergenceEngine.haversineMeters(r.latitude, r.longitude, mp.lat, mp.lng) else 0.0
                val effSpeed = maxOf(r.speed, 35f)
                val etaMins = (distMeters / 1000.0 / effSpeed) * 60.0
                val isStale = r.updatedSecondsAgo > OFFLINE_THRESHOLD_SECONDS || !r.isOnline
                val riderState = when {
                    isStale -> RiderMeetingState.OFFLINE
                    mp != null && distMeters <= radius -> RiderMeetingState.ARRIVED
                    else -> RiderMeetingState.HEADING
                }
                val formattedAge = when {
                    r.updatedSecondsAgo <= 15 && r.isOnline -> "Live"
                    r.updatedSecondsAgo < 60 -> "${r.updatedSecondsAgo}s ago"
                    else -> "${r.updatedSecondsAgo / 60}m ago"
                }
                list.add(
                    RiderProgress(
                        riderId = r.userId,
                        name = r.userName,
                        avatarUrl = r.userAvatar,
                        motorcycle = r.motorcycle,
                        motorcycleCc = r.motorcycleCc,
                        cityState = r.cityState,
                        isVerified = r.isVerified,
                        membershipStatus = r.membershipStatus ?: "Team Member",
                        lat = r.latitude,
                        lng = r.longitude,
                        speed = r.speed,
                        heading = r.bearing,
                        lastUpdate = formattedAge,
                        distanceToMeetingPoint = distMeters,
                        etaToMeetingPoint = etaMins,
                        state = riderState,
                        isCurrentUser = false,
                        updatedSecondsAgo = r.updatedSecondsAgo
                    )
                )
            }

        _uiState.update { it.copy(riderProgressList = list) }

        // Auto-transition to Phase 2 ONLY when:
        // 1) Mode is MEETING_POINT and current phase is TO_MEETING_POINT
        // 2) Meeting Point status is CONFIRMED (never while PENDING)
        // 3) At least 2 riders are present (or all connected riders) and ALL have ARRIVED
        val hasMinimumRiders = list.size >= maxOf(2, state.connectedRiderCount)
        if (state.entryMode == NavigationEntryMode.MEETING_POINT &&
            state.tripPhase == TripPhase.TO_MEETING_POINT &&
            mp?.status == MeetingPointStatus.CONFIRMED &&
            hasMinimumRiders &&
            list.all { it.state == RiderMeetingState.ARRIVED } &&
            !hasAutoTriggeredPhase2 &&
            !state.isTransitioningPhase
        ) {
            startTripToDestination(isAuto = true, force = false)
        }
    }

    fun openPickerSheet() {
        _uiState.update { it.copy(meetingPointState = it.meetingPointState.copy(showPickerSheet = true, error = null)) }
        generateSuggestedSpots()
    }

    fun closePickerSheet() {
        _uiState.update { it.copy(meetingPointState = it.meetingPointState.copy(showPickerSheet = false)) }
    }

    fun openEditLabelDialog() {
        _uiState.update { it.copy(meetingPointState = it.meetingPointState.copy(showEditLabelDialog = true)) }
    }

    fun closeEditLabelDialog() {
        _uiState.update { it.copy(meetingPointState = it.meetingPointState.copy(showEditLabelDialog = false)) }
    }

    fun toggleMoveMode() {
        _uiState.update {
            val nextMove = !it.meetingPointState.isMoveModeActive
            it.copy(
                meetingPointState = it.meetingPointState.copy(isMoveModeActive = nextMove),
                statusBannerMessage = if (nextMove) "Long-press anywhere on the map to move the Meeting Point" else null
            )
        }
    }

    fun toggleDebugOverlay() {
        _uiState.update { it.copy(showDebugOverlay = !it.showDebugOverlay) }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(statusBannerMessage = null) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(meetingPointState = it.meetingPointState.copy(searchQuery = query)) }
        searchJob?.cancel()
        if (query.trim().length < 2) {
            _uiState.update { it.copy(meetingPointState = it.meetingPointState.copy(searchResults = emptyList(), isSearching = false)) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(350L)
            _uiState.update { it.copy(meetingPointState = it.meetingPointState.copy(isSearching = true)) }
            val results = DynamicRoutingEngine.searchSuggestions(query.trim())
            _uiState.update { it.copy(meetingPointState = it.meetingPointState.copy(searchResults = results, isSearching = false)) }
        }
    }

    private fun generateSuggestedSpots() {
        viewModelScope.launch {
            val state = _uiState.value
            val coords = state.phase2Route?.coordinates ?: state.activeRoute?.coordinates ?: emptyList()
            val spots = mutableListOf<SuggestedSpot>()
            if (coords.size >= 10) {
                for (f in listOf(0.15, 0.30, 0.45)) {
                    val idx = ((coords.size - 1) * f).toInt().coerceIn(0, coords.size - 1)
                    val pt = coords[idx]
                    if (pt.size >= 2) {
                        val label = DynamicRoutingEngine.reverseGeocodeForMeetingPoint(pt[1], pt[0])
                        spots.add(SuggestedSpot(label, pt[1], pt[0], "${(f * 100).toInt()}% along route"))
                    }
                }
            }
            _uiState.update {
                it.copy(meetingPointState = it.meetingPointState.copy(suggestedSpots = spots.distinctBy { s -> s.label }))
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        pollingJob?.cancel()
        searchJob?.cancel()
    }
}
