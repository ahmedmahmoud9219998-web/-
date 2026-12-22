package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CityPlaces
import com.example.data.DriverOffer
import com.example.data.GeoLocation
import com.example.data.LocationTracker
import com.example.data.MasarRepository
import com.example.data.PaymentMethod
import com.example.data.PlaceCategory
import com.example.data.Ride
import com.example.data.RideStatus
import com.example.data.RouteResult
import com.example.data.RoutingService
import com.example.data.SavedPlace
import com.example.data.UiState
import com.example.data.UserMode
import com.example.data.UserProfile
import com.example.data.VehicleTier
import com.example.data.unwrapFirestoreError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.round

enum class MainTab {
    RIDE, HISTORY, PLACES, PROFILE
}

enum class MapPinSelectionTarget {
    NONE, PICKUP, DROPOFF
}

data class TrackingVisualState(
    val tripRoute: List<GeoLocation> = emptyList(),
    val driverToPickupRoute: List<GeoLocation> = emptyList(),
    val activeRemainingRoute: List<GeoLocation> = emptyList(),
    val completedTrailRoute: List<GeoLocation> = emptyList(),
    val liveDriverLocation: GeoLocation? = null,
    val liveBearing: Float = 0f,
    val liveSpeedKmh: Double = 0.0,
    val remainingDistanceKm: Double = 0.0,
    val remainingEtaMin: Int = 0,
    val routePreviewPlaying: Boolean = false,
    val fitBoundsTrigger: Int = 0,
    val focusPoint: GeoLocation? = null,
    val focusTrigger: Int = 0,
    val routeMatched: Boolean = true
)

data class BookingFormState(
    val pickup: GeoLocation = CityPlaces.popularPlaces.first(),
    val dropoff: GeoLocation? = CityPlaces.popularPlaces[1],
    val selectedTier: VehicleTier = VehicleTier.ECONOMY,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val offeredFare: Double = 95.0,
    val suggestedFare: Double = 95.0,
    val estimatedDistanceKm: Double = 11.4,
    val estimatedMinutes: Int = 24,
    val notes: String = "",
    val mapPinTarget: MapPinSelectionTarget = MapPinSelectionTarget.NONE,
    val searchResults: List<GeoLocation> = emptyList(),
    val searching: Boolean = false,
    val submitting: Boolean = false
)

class MasarViewModel(
    private val repository: MasarRepository,
    private val locationTracker: LocationTracker,
    val currentUserId: String,
    private val initialDisplayName: String
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(MainTab.RIDE)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _booking = MutableStateFlow(BookingFormState())
    val booking: StateFlow<BookingFormState> = _booking.asStateFlow()

    private val _tracking = MutableStateFlow(TrackingVisualState())
    val tracking: StateFlow<TrackingVisualState> = _tracking.asStateFlow()

    private val _previewOffers = MutableStateFlow<List<DriverOffer>>(emptyList())
    private val _realtimeOffers = MutableStateFlow<List<DriverOffer>>(emptyList())

    private val _driverOnline = MutableStateFlow(false)
    val driverOnline: StateFlow<Boolean> = _driverOnline.asStateFlow()

    private val _driverGpsLocation = MutableStateFlow(CityPlaces.defaultCenter)
    val driverGpsLocation: StateFlow<GeoLocation> = _driverGpsLocation.asStateFlow()

    private val _activeRatingRideId = MutableStateFlow<String?>(null)
    val activeRatingRideId: StateFlow<String?> = _activeRatingRideId.asStateFlow()

    private val _lastActiveRideId = MutableStateFlow<String?>(null)

    private var offersJob: Job? = null
    private var routePreviewJob: Job? = null
    private var driverGpsJob: Job? = null
    private var searchJob: Job? = null
    private var trackedRideId: String? = null
    private var trackedPhase: RideStatus? = null

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val fe = error.unwrapFirestoreError()
            if (fe == null && error is CancellationException) throw error
            emit(UiState.Error((fe ?: error).localizedMessage ?: "تعذر تحميل الملف الشخصي"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val savedPlacesState: StateFlow<UiState<List<SavedPlace>>> = repository.observeSavedPlaces(currentUserId)
        .map<List<SavedPlace>, UiState<List<SavedPlace>>> { UiState.Success(it) }
        .catch { error ->
            val fe = error.unwrapFirestoreError()
            if (fe == null && error is CancellationException) throw error
            emit(UiState.Error((fe ?: error).localizedMessage ?: "تعذر تحميل الأماكن المحفوظة"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val passengerRidesState: StateFlow<UiState<List<Ride>>> = repository.observePassengerRides(currentUserId)
        .map<List<Ride>, UiState<List<Ride>>> { UiState.Success(it) }
        .catch { error ->
            val fe = error.unwrapFirestoreError()
            if (fe == null && error is CancellationException) throw error
            emit(UiState.Error((fe ?: error).localizedMessage ?: "تعذر تحميل سجل الرحلات"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val driverActiveRidesState: StateFlow<UiState<List<Ride>>> = repository.observeDriverActiveRides(currentUserId)
        .map<List<Ride>, UiState<List<Ride>>> { UiState.Success(it) }
        .catch { error ->
            val fe = error.unwrapFirestoreError()
            if (fe == null && error is CancellationException) throw error
            emit(UiState.Error((fe ?: error).localizedMessage ?: "تعذر تحميل رحلات السائق"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val openRidesState: StateFlow<UiState<List<Ride>>> = repository.observeOpenRides()
        .map<List<Ride>, UiState<List<Ride>>> { list ->
            UiState.Success(list.filter { it.passengerId != currentUserId })
        }
        .catch { error ->
            val fe = error.unwrapFirestoreError()
            if (fe == null && error is CancellationException) throw error
            emit(UiState.Error((fe ?: error).localizedMessage ?: "تعذر تحميل الطلبات القريبة"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val combinedOffers: StateFlow<List<DriverOffer>> =
        kotlinx.coroutines.flow.combine(_realtimeOffers, _previewOffers) { real, preview ->
            (real + preview).sortedBy { it.offeredPrice }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId, initialDisplayName)
        }
        refreshBookingRoute()
    }

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    // --- Location & Booking Form ---

    fun useCurrentLocationAsPickup() {
        viewModelScope.launch {
            val loc = locationTracker.getLastKnownLocation()
            if (loc != null) {
                _booking.update { it.copy(pickup = loc) }
                _tracking.update { it.copy(focusPoint = loc, focusTrigger = it.focusTrigger + 1) }
                refreshBookingRoute()
                _snackbarMessage.value = "تم تحديث موقع الانطلاق إلى موقعك الحالي"
            } else {
                _snackbarMessage.value = "تعذر الحصول على موقع GPS، تأكد من تفعيل الموقع"
            }
        }
    }

    fun setPickup(location: GeoLocation) {
        _booking.update { it.copy(pickup = location, mapPinTarget = MapPinSelectionTarget.NONE) }
        refreshBookingRoute()
    }

    fun setDropoff(location: GeoLocation) {
        _booking.update { it.copy(dropoff = location, mapPinTarget = MapPinSelectionTarget.NONE) }
        refreshBookingRoute()
    }

    fun startMapPinSelection(target: MapPinSelectionTarget) {
        _booking.update { it.copy(mapPinTarget = target) }
        val hint = if (target == MapPinSelectionTarget.PICKUP) {
            "اضغط على الخريطة لتحديد نقطة الانطلاق"
        } else {
            "اضغط على الخريطة لتحديد الوجهة"
        }
        _snackbarMessage.value = hint
    }

    fun handleMapTap(location: GeoLocation) {
        when (_booking.value.mapPinTarget) {
            MapPinSelectionTarget.PICKUP -> setPickup(location.copy(name = "نقطة انطلاق محددة"))
            MapPinSelectionTarget.DROPOFF -> setDropoff(location.copy(name = "وجهة محددة على الخريطة"))
            MapPinSelectionTarget.NONE -> Unit
        }
    }

    fun selectVehicleTier(tier: VehicleTier) {
        _booking.update { state ->
            val suggested = CityPlaces.calculateSuggestedFare(state.estimatedDistanceKm, tier)
            state.copy(selectedTier = tier, suggestedFare = suggested, offeredFare = suggested)
        }
    }

    fun selectPaymentMethod(method: PaymentMethod) {
        _booking.update { it.copy(paymentMethod = method) }
    }

    fun adjustOfferedFare(delta: Double) {
        _booking.update { state ->
            val next = (state.offeredFare + delta).coerceIn(20.0, 5000.0)
            state.copy(offeredFare = next)
        }
    }

    fun setOfferedFare(fare: Double) {
        _booking.update { it.copy(offeredFare = fare.coerceIn(20.0, 5000.0)) }
    }

    fun setNotes(notes: String) {
        _booking.update { it.copy(notes = notes.take(200)) }
    }

    fun searchPlaces(query: String) {
        searchJob?.cancel()
        if (query.trim().length < 2) {
            _booking.update { it.copy(searchResults = emptyList(), searching = false) }
            return
        }
        searchJob = viewModelScope.launch {
            _booking.update { it.copy(searching = true) }
            delay(320)
            val center = _booking.value.pickup
            val results = RoutingService.searchPlaces(query, center.lat, center.lng)
            _booking.update { it.copy(searchResults = results, searching = false) }
        }
    }

    fun refreshBookingRoute() {
        val state = _booking.value
        val drop = state.dropoff ?: return
        viewModelScope.launch {
            val result: RouteResult = RoutingService.fetchRoute(state.pickup, drop)
            val suggested = CityPlaces.calculateSuggestedFare(result.distanceKm, state.selectedTier)
            _booking.update { current ->
                current.copy(
                    estimatedDistanceKm = result.distanceKm,
                    estimatedMinutes = result.durationMinutes,
                    suggestedFare = suggested,
                    offeredFare = suggested
                )
            }
            _tracking.update { current ->
                current.copy(
                    tripRoute = result.points,
                    routeMatched = result.roadMatched,
                    fitBoundsTrigger = current.fitBoundsTrigger + 1
                )
            }
        }
    }

    fun requestCenterOnRoute() {
        _tracking.update { it.copy(fitBoundsTrigger = it.fitBoundsTrigger + 1) }
    }

    fun requestFocusOnDriver(ride: Ride?) {
        val driverLoc = _tracking.value.liveDriverLocation
            ?: ride?.takeIf { it.hasDriverLocation }?.let { GeoLocation(it.driverLat, it.driverLng) }
            ?: _booking.value.pickup
        _tracking.update { it.copy(focusPoint = driverLoc, focusTrigger = it.focusTrigger + 1) }
    }

    // --- Passenger Ride Lifecycle & Bidding ---

    fun requestRide(displayName: String) {
        val form = _booking.value
        val drop = form.dropoff ?: run {
            _snackbarMessage.value = "يرجى تحديد الوجهة أولاً"
            return
        }
        if (form.submitting) return
        _booking.update { it.copy(submitting = true) }
        viewModelScope.launch {
            val result = repository.createRide(
                passengerId = currentUserId,
                passengerName = displayName.ifBlank { initialDisplayName },
                pickup = form.pickup,
                dropoff = drop,
                tier = form.selectedTier,
                paymentMethod = form.paymentMethod,
                offeredFare = form.offeredFare,
                distanceKm = form.estimatedDistanceKm,
                estimatedMinutes = form.estimatedMinutes,
                notes = form.notes
            )
            _booking.update { it.copy(submitting = false) }
            result.onSuccess { rideId ->
                _lastActiveRideId.value = rideId
                loadPreviewOffersForRide(rideId, form.pickup, form.offeredFare, form.selectedTier)
                attachOffersListener(rideId)
                _snackbarMessage.value = "تم إرسال طلبك! جاري استقبال عروض السائقين"
            }.onFailure { err ->
                _snackbarMessage.value = "تعذر إرسال الطلب: ${err.localizedMessage ?: "حاول مجدداً"}"
            }
        }
    }

    fun loadPreviewOffersForRide(
        rideId: String,
        pickup: GeoLocation,
        offeredFare: Double,
        tier: VehicleTier
    ) {
        val previews = CityPlaces.generatePreviewOffers(
            rideId = rideId,
            passengerId = currentUserId,
            pickup = pickup,
            passengerOffer = offeredFare,
            tier = tier
        )
        _previewOffers.value = previews
        _tracking.update { it.copy(fitBoundsTrigger = it.fitBoundsTrigger + 1) }
    }

    fun syncActivePassengerRide(ride: Ride?) {
        if (ride == null) {
            offersJob?.cancel()
            offersJob = null
            _realtimeOffers.value = emptyList()
            if (trackedRideId != null && _lastActiveRideId.value != null) {
                trackedRideId = null
                trackedPhase = null
                routePreviewJob?.cancel()
            }
            return
        }

        _lastActiveRideId.value = ride.id

        if (ride.rideStatus == RideStatus.NEGOTIATING) {
            if (offersJob == null || trackedRideId != ride.id) {
                trackedRideId = ride.id
                attachOffersListener(ride.id)
                if (_previewOffers.value.none { it.rideId == ride.id }) {
                    loadPreviewOffersForRide(
                        ride.id,
                        GeoLocation(ride.pickupLat, ride.pickupLng, ride.pickupName),
                        ride.offeredFare,
                        ride.tier
                    )
                }
            }
            if (_tracking.value.tripRoute.isEmpty()) {
                viewModelScope.launch {
                    val tripRes = RoutingService.fetchRoute(
                        GeoLocation(ride.pickupLat, ride.pickupLng),
                        GeoLocation(ride.dropoffLat, ride.dropoffLng)
                    )
                    _tracking.update {
                        it.copy(
                            tripRoute = tripRes.points,
                            routeMatched = tripRes.roadMatched,
                            fitBoundsTrigger = it.fitBoundsTrigger + 1
                        )
                    }
                }
            }
            return
        }

        // Active live tracking phases: EN_ROUTE_PICKUP / ARRIVED_PICKUP / IN_TRIP
        if (ride.rideStatus in setOf(RideStatus.EN_ROUTE_PICKUP, RideStatus.ARRIVED_PICKUP, RideStatus.IN_TRIP)) {
            val driverPos = if (ride.hasDriverLocation) {
                GeoLocation(ride.driverLat, ride.driverLng)
            } else null

            if (trackedRideId != ride.id || trackedPhase != ride.rideStatus) {
                trackedRideId = ride.id
                trackedPhase = ride.rideStatus
                prepareLiveRoutesForRide(ride)
            } else if (!ride.previewMode && driverPos != null) {
                // Real driver GPS update received from Firestore
                _tracking.update { current ->
                    val newTrail = (current.completedTrailRoute + driverPos).takeLast(120)
                    current.copy(
                        liveDriverLocation = driverPos,
                        liveBearing = ride.driverBearing.toFloat(),
                        liveSpeedKmh = ride.driverSpeedKmh,
                        remainingDistanceKm = ride.remainingDistanceKm,
                        remainingEtaMin = ride.remainingEtaMin.toInt(),
                        completedTrailRoute = newTrail
                    )
                }
            }
        }
    }

    private fun attachOffersListener(rideId: String) {
        offersJob?.cancel()
        offersJob = viewModelScope.launch {
            repository.observeOffersForRide(rideId, currentUserId)
                .catch { error ->
                    val fe = error.unwrapFirestoreError()
                    if (fe == null && error is CancellationException) throw error
                }
                .collect { list ->
                    _realtimeOffers.value = list
                }
        }
    }

    fun raiseNegotiatingFare(ride: Ride, delta: Double) {
        val next = (ride.offeredFare + delta).coerceIn(20.0, 5000.0)
        viewModelScope.launch {
            repository.updateOfferedFare(ride.id, next).onSuccess {
                if (_previewOffers.value.any { it.rideId == ride.id }) {
                    loadPreviewOffersForRide(
                        ride.id,
                        GeoLocation(ride.pickupLat, ride.pickupLng, ride.pickupName),
                        next,
                        ride.tier
                    )
                }
                _snackbarMessage.value = "تم تحديث عرضك إلى ${next.toInt()} ج.م"
            }.onFailure { err ->
                _snackbarMessage.value = "تعذر تعديل السعر: ${err.localizedMessage}"
            }
        }
    }

    fun acceptDriverOffer(ride: Ride, offer: DriverOffer) {
        viewModelScope.launch {
            repository.acceptOffer(ride.id, offer).onSuccess {
                _previewOffers.value = emptyList()
                _realtimeOffers.value = emptyList()
                offersJob?.cancel()
                val updated = ride.copy(
                    status = RideStatus.EN_ROUTE_PICKUP.name,
                    agreedFare = offer.offeredPrice,
                    previewMode = offer.previewLocalOnly,
                    driverId = offer.driverId,
                    driverName = offer.driverName,
                    driverVehicle = offer.driverVehicle,
                    driverPlate = offer.driverPlate,
                    driverRating = offer.driverRating,
                    driverLat = offer.driverLat,
                    driverLng = offer.driverLng,
                    remainingDistanceKm = offer.distanceToPickupKm,
                    remainingEtaMin = offer.etaMinutes
                )
                trackedRideId = updated.id
                trackedPhase = RideStatus.EN_ROUTE_PICKUP
                prepareLiveRoutesForRide(updated)
                _snackbarMessage.value = if (offer.previewLocalOnly) {
                    "تم قبول العرض — بدء تتبع المسار الحي (معاينة)"
                } else {
                    "تم قبول العرض! السائق في الطريق إليك"
                }
            }.onFailure { err ->
                _snackbarMessage.value = "تعذر قبول العرض: ${err.localizedMessage}"
            }
        }
    }

    fun ignoreOffer(offerId: String) {
        _previewOffers.update { list -> list.filterNot { it.id == offerId } }
    }

    private fun prepareLiveRoutesForRide(ride: Ride) {
        val pickup = GeoLocation(ride.pickupLat, ride.pickupLng, ride.pickupName)
        val dropoff = GeoLocation(ride.dropoffLat, ride.dropoffLng, ride.dropoffName)
        val driverStart = if (ride.hasDriverLocation) {
            GeoLocation(ride.driverLat, ride.driverLng)
        } else {
            GeoLocation(pickup.lat + 0.011, pickup.lng + 0.010)
        }

        viewModelScope.launch {
            val tripRouteRes = RoutingService.fetchRoute(pickup, dropoff)
            val approachRes = RoutingService.fetchRoute(driverStart, pickup)

            val initialActive = when (ride.rideStatus) {
                RideStatus.EN_ROUTE_PICKUP -> approachRes.points
                RideStatus.ARRIVED_PICKUP -> tripRouteRes.points
                RideStatus.IN_TRIP -> RoutingService.fetchRoute(driverStart, dropoff).points
                else -> tripRouteRes.points
            }

            _tracking.update {
                it.copy(
                    tripRoute = tripRouteRes.points,
                    driverToPickupRoute = approachRes.points,
                    activeRemainingRoute = initialActive,
                    completedTrailRoute = emptyList(),
                    liveDriverLocation = driverStart,
                    remainingDistanceKm = if (ride.rideStatus == RideStatus.EN_ROUTE_PICKUP) {
                        approachRes.distanceKm
                    } else {
                        tripRouteRes.distanceKm
                    },
                    remainingEtaMin = if (ride.rideStatus == RideStatus.EN_ROUTE_PICKUP) {
                        approachRes.durationMinutes
                    } else {
                        tripRouteRes.durationMinutes
                    },
                    routeMatched = tripRouteRes.roadMatched || approachRes.roadMatched,
                    fitBoundsTrigger = it.fitBoundsTrigger + 1
                )
            }

            // Auto-play smooth road-aligned vehicle tracking in preview mode
            if (ride.previewMode && ride.rideStatus in setOf(RideStatus.EN_ROUTE_PICKUP, RideStatus.IN_TRIP)) {
                startRoutePreviewMovement(ride, initialActive)
            }
        }
    }

    fun toggleRoutePreviewPlayback(ride: Ride) {
        if (routePreviewJob?.isActive == true) {
            routePreviewJob?.cancel()
            _tracking.update { it.copy(routePreviewPlaying = false, liveSpeedKmh = 0.0) }
        } else {
            val remaining = _tracking.value.activeRemainingRoute.ifEmpty {
                if (ride.rideStatus == RideStatus.EN_ROUTE_PICKUP) _tracking.value.driverToPickupRoute
                else _tracking.value.tripRoute
            }
            if (remaining.size >= 2) {
                startRoutePreviewMovement(ride, remaining)
            } else {
                prepareLiveRoutesForRide(ride)
            }
        }
    }

    private fun startRoutePreviewMovement(ride: Ride, rawPoints: List<GeoLocation>) {
        routePreviewJob?.cancel()
        val smoothPath = RoutingService.resamplePolyline(rawPoints, targetPoints = 36)
        if (smoothPath.size < 2) return

        routePreviewJob = viewModelScope.launch {
            _tracking.update { it.copy(routePreviewPlaying = true) }
            val phase = ride.rideStatus
            val trail = mutableListOf(smoothPath.first())

            for (i in 0 until smoothPath.lastIndex) {
                val curr = smoothPath[i]
                val next = smoothPath[i + 1]
                val bearing = RoutingService.calculateBearingDegrees(curr, next)
                val remainingPts = smoothPath.subList(i, smoothPath.size)
                val remDist = RoutingService.polylineDistanceKm(remainingPts)
                val speed = if (phase == RideStatus.EN_ROUTE_PICKUP) 36.0 else 48.0
                val eta = max(1, (remDist / (speed / 60.0)).toInt())
                trail.add(curr)

                _tracking.update {
                    it.copy(
                        liveDriverLocation = curr,
                        liveBearing = bearing.toFloat(),
                        liveSpeedKmh = speed,
                        activeRemainingRoute = remainingPts,
                        completedTrailRoute = trail.toList(),
                        remainingDistanceKm = remDist,
                        remainingEtaMin = eta
                    )
                }

                // Sync telemetry to Firestore periodically so cloud state stays accurate
                if (i % 4 == 0 || i == smoothPath.lastIndex - 1) {
                    repository.updateLiveTelemetry(
                        rideId = ride.id,
                        status = phase,
                        lat = curr.lat,
                        lng = curr.lng,
                        bearing = bearing,
                        speedKmh = speed,
                        remainingDistanceKm = remDist,
                        remainingEtaMin = eta
                    )
                }

                delay(850L)
            }

            // Reached destination for this phase
            val endPt = smoothPath.last()
            val nextStatus = when (phase) {
                RideStatus.EN_ROUTE_PICKUP -> RideStatus.ARRIVED_PICKUP
                RideStatus.IN_TRIP -> RideStatus.COMPLETED
                else -> phase
            }
            _tracking.update {
                it.copy(
                    liveDriverLocation = endPt,
                    liveSpeedKmh = 0.0,
                    remainingDistanceKm = 0.0,
                    remainingEtaMin = 0,
                    routePreviewPlaying = false,
                    activeRemainingRoute = emptyList()
                )
            }
            repository.updateLiveTelemetry(
                rideId = ride.id,
                status = nextStatus,
                lat = endPt.lat,
                lng = endPt.lng,
                bearing = _tracking.value.liveBearing.toDouble(),
                speedKmh = 0.0,
                remainingDistanceKm = 0.0,
                remainingEtaMin = 0
            )
            if (nextStatus == RideStatus.ARRIVED_PICKUP) {
                _snackbarMessage.value = "وصل السائق إلى نقطة الانطلاق!"
            } else if (nextStatus == RideStatus.COMPLETED) {
                _activeRatingRideId.value = ride.id
                _snackbarMessage.value = "وصلت إلى وجهتك! نتمنى لك يوماً سعيداً"
            }
        }
    }

    fun advanceRidePhase(ride: Ride, nextStatus: RideStatus) {
        routePreviewJob?.cancel()
        val loc = _tracking.value.liveDriverLocation
            ?: when (nextStatus) {
                RideStatus.ARRIVED_PICKUP -> GeoLocation(ride.pickupLat, ride.pickupLng)
                RideStatus.COMPLETED -> GeoLocation(ride.dropoffLat, ride.dropoffLng)
                else -> GeoLocation(ride.pickupLat, ride.pickupLng)
            }
        viewModelScope.launch {
            val remDist = if (nextStatus == RideStatus.COMPLETED) 0.0 else ride.distanceKm
            val remEta = if (nextStatus == RideStatus.COMPLETED) 0 else ride.estimatedMinutes.toInt()
            repository.updateLiveTelemetry(
                rideId = ride.id,
                status = nextStatus,
                lat = loc.lat,
                lng = loc.lng,
                bearing = _tracking.value.liveBearing.toDouble(),
                speedKmh = 0.0,
                remainingDistanceKm = remDist,
                remainingEtaMin = remEta
            ).onSuccess {
                trackedPhase = nextStatus
                when (nextStatus) {
                    RideStatus.IN_TRIP -> {
                        val updated = ride.copy(status = RideStatus.IN_TRIP.name, driverLat = loc.lat, driverLng = loc.lng)
                        prepareLiveRoutesForRide(updated)
                        _snackbarMessage.value = "بدأت الرحلة! المسار الآن نحو نقطة الوصول"
                    }
                    RideStatus.COMPLETED -> {
                        _activeRatingRideId.value = ride.id
                        _tracking.update { it.copy(routePreviewPlaying = false, liveSpeedKmh = 0.0) }
                        _snackbarMessage.value = "تم إنهاء الرحلة بنجاح"
                    }
                    RideStatus.ARRIVED_PICKUP -> {
                        _snackbarMessage.value = "وصل السائق إلى نقطة الانطلاق"
                    }
                    else -> Unit
                }
            }.onFailure { err ->
                _snackbarMessage.value = "تعذر تحديث حالة الرحلة: ${err.localizedMessage}"
            }
        }
    }

    fun cancelActiveRide(ride: Ride) {
        routePreviewJob?.cancel()
        viewModelScope.launch {
            repository.cancelRide(ride.id).onSuccess {
                _previewOffers.value = emptyList()
                _realtimeOffers.value = emptyList()
                trackedRideId = null
                trackedPhase = null
                _tracking.update {
                    it.copy(
                        driverToPickupRoute = emptyList(),
                        activeRemainingRoute = emptyList(),
                        completedTrailRoute = emptyList(),
                        liveDriverLocation = null,
                        routePreviewPlaying = false
                    )
                }
                refreshBookingRoute()
                _snackbarMessage.value = "تم إلغاء الرحلة"
            }.onFailure { err ->
                _snackbarMessage.value = "تعذر إلغاء الرحلة: ${err.localizedMessage}"
            }
        }
    }

    fun submitRating(rideId: String, rating: Int, note: String) {
        viewModelScope.launch {
            repository.rateCompletedRide(rideId, rating, note).onSuccess {
                _activeRatingRideId.value = null
                _snackbarMessage.value = "شكراً لتقييمك! يساعدنا على تحسين الخدمة"
            }.onFailure { err ->
                _snackbarMessage.value = "تعذر حفظ التقييم: ${err.localizedMessage}"
            }
        }
    }

    fun dismissRating() {
        _activeRatingRideId.value = null
    }

    // --- Driver Mode Actions ---

    fun setDriverOnline(online: Boolean, activeDriverRide: Ride?) {
        _driverOnline.value = online
        driverGpsJob?.cancel()
        if (online) {
            driverGpsJob = viewModelScope.launch {
                val last = locationTracker.getLastKnownLocation()
                if (last != null) _driverGpsLocation.value = last
                locationTracker.observeLocationUpdates(2500L).collect { reading ->
                    _driverGpsLocation.value = reading.location
                    // Stream live GPS straight to Firestore if actively transporting a passenger
                    val ride = activeDriverRide
                    if (ride != null && !ride.previewMode && ride.driverId == currentUserId &&
                        ride.rideStatus in setOf(RideStatus.EN_ROUTE_PICKUP, RideStatus.IN_TRIP)
                    ) {
                        val target = if (ride.rideStatus == RideStatus.EN_ROUTE_PICKUP) {
                            GeoLocation(ride.pickupLat, ride.pickupLng)
                        } else {
                            GeoLocation(ride.dropoffLat, ride.dropoffLng)
                        }
                        val remDist = round(
                            RoutingService.haversineKm(
                                reading.location.lat, reading.location.lng,
                                target.lat, target.lng
                            ) * 10.0
                        ) / 10.0
                        val remEta = max(1, (remDist / 0.45).toInt())
                        repository.updateLiveTelemetry(
                            rideId = ride.id,
                            status = ride.rideStatus,
                            lat = reading.location.lat,
                            lng = reading.location.lng,
                            bearing = reading.bearing,
                            speedKmh = reading.speedKmh,
                            remainingDistanceKm = remDist,
                            remainingEtaMin = remEta
                        )
                    }
                }
            }
            _snackbarMessage.value = "أنت الآن متصل وتستقبل طلبات الرحلات"
        } else {
            _snackbarMessage.value = "تم إيقاف استقبال الطلبات"
        }
    }

    fun driverAcceptRide(ride: Ride, profile: UserProfile) {
        viewModelScope.launch {
            repository.driverAcceptRideDirectly(ride, profile, _driverGpsLocation.value)
                .onSuccess {
                    _snackbarMessage.value = "تم قبول الرحلة! توجه نحو نقطة الانطلاق"
                }
                .onFailure { err ->
                    _snackbarMessage.value = "تعذر قبول الرحلة: ${err.localizedMessage}"
                }
        }
    }

    fun driverSendCounterOffer(ride: Ride, profile: UserProfile, price: Double) {
        viewModelScope.launch {
            repository.submitDriverOffer(ride, profile, price, _driverGpsLocation.value)
                .onSuccess {
                    _snackbarMessage.value = "تم إرسال عرضك (${price.toInt()} ج.م) للراكب"
                }
                .onFailure { err ->
                    _snackbarMessage.value = "تعذر إرسال العرض: ${err.localizedMessage}"
                }
        }
    }

    // --- Saved Places & Profile ---

    fun addSavedPlace(label: String, location: GeoLocation, category: PlaceCategory) {
        viewModelScope.launch {
            repository.addSavedPlace(currentUserId, label, location.name, location, category)
                .onSuccess { _snackbarMessage.value = "تم حفظ المكان بنجاح" }
                .onFailure { err -> _snackbarMessage.value = "تعذر حفظ المكان: ${err.localizedMessage}" }
        }
    }

    fun deleteSavedPlace(placeId: String) {
        viewModelScope.launch {
            repository.deleteSavedPlace(currentUserId, placeId)
                .onSuccess { _snackbarMessage.value = "تم حذف المكان" }
                .onFailure { err -> _snackbarMessage.value = "تعذر الحذف: ${err.localizedMessage}" }
        }
    }

    fun updateProfile(
        displayName: String,
        phone: String?,
        mode: UserMode,
        vehicleModel: String?,
        vehiclePlate: String?
    ) {
        viewModelScope.launch {
            repository.updateUserProfile(currentUserId, displayName, phone, mode, vehicleModel, vehiclePlate)
                .onSuccess { _snackbarMessage.value = "تم تحديث الملف الشخصي" }
                .onFailure { err -> _snackbarMessage.value = "تعذر التحديث: ${err.localizedMessage}" }
        }
    }

    fun switchMode(currentProfile: UserProfile?, mode: UserMode) {
        val name = currentProfile?.displayName?.ifBlank { initialDisplayName } ?: initialDisplayName
        updateProfile(
            displayName = name,
            phone = currentProfile?.phone,
            mode = mode,
            vehicleModel = currentProfile?.vehicleModel,
            vehiclePlate = currentProfile?.vehiclePlate
        )
        _selectedTab.value = MainTab.RIDE
    }

    override fun onCleared() {
        super.onCleared()
        offersJob?.cancel()
        routePreviewJob?.cancel()
        driverGpsJob?.cancel()
        searchJob?.cancel()
    }
}
