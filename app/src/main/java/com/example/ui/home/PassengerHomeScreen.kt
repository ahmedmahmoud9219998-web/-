package com.example.ui.home

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.DriverOffer
import com.example.data.GeoLocation
import com.example.data.Ride
import com.example.data.RideStatus
import com.example.data.SavedPlace
import com.example.data.UiState
import com.example.data.UserMode
import com.example.data.UserProfile
import com.example.ui.MapPinSelectionTarget
import com.example.ai.MasarAiViewModel
import com.example.ui.MasarViewModel
import com.example.ui.ai.FareAdviceSheet
import com.example.ui.ai.MasarAssistantSheet
import com.example.ui.theme.DropoffCoral
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldRoute
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.OnElectricLime
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateDivider
import com.example.ui.theme.SlateMuted
import com.example.ui.map.LiveTrackingMap
import com.example.ui.map.MapTrackingState

private enum class SearchTarget { NONE, PICKUP, DROPOFF }

@Composable
fun PassengerHomeScreen(
    viewModel: MasarViewModel,
    aiViewModel: MasarAiViewModel,
    profile: UserProfile?,
    activeRide: Ride?,
    savedPlaces: List<SavedPlace>,
    onRequestLocationPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val booking by viewModel.booking.collectAsStateWithLifecycle()
    val tracking by viewModel.tracking.collectAsStateWithLifecycle()
    val offers by viewModel.combinedOffers.collectAsStateWithLifecycle()
    val ratingRideId by viewModel.activeRatingRideId.collectAsStateWithLifecycle()
    val fareAdviceState by aiViewModel.fareAdviceState.collectAsStateWithLifecycle()
    val assistantMessages by aiViewModel.messages.collectAsStateWithLifecycle()
    val assistantUiState by aiViewModel.assistantState.collectAsStateWithLifecycle()

    var searchTarget by remember { mutableStateOf(SearchTarget.NONE) }
    var showFareAdviceSheet by remember { mutableStateOf(false) }
    var showAssistantSheet by remember { mutableStateOf(false) }

    LaunchedEffect(activeRide?.id, activeRide?.status, activeRide?.driverLat, activeRide?.driverLng) {
        viewModel.syncActivePassengerRide(activeRide)
    }

    val pickupLoc = if (activeRide != null) {
        GeoLocation(activeRide.pickupLat, activeRide.pickupLng, activeRide.pickupName)
    } else booking.pickup

    val dropoffLoc = if (activeRide != null) {
        GeoLocation(activeRide.dropoffLat, activeRide.dropoffLng, activeRide.dropoffName)
    } else booking.dropoff

    val mapState = MapTrackingState(
        pickup = pickupLoc,
        dropoff = dropoffLoc,
        tripRoute = tracking.tripRoute,
        driverToPickupRoute = tracking.driverToPickupRoute,
        activeRemainingRoute = tracking.activeRemainingRoute,
        completedTrailRoute = tracking.completedTrailRoute,
        driverLocation = tracking.liveDriverLocation,
        driverBearing = tracking.liveBearing,
        nearbyOffers = if (activeRide?.rideStatus == RideStatus.NEGOTIATING) offers else emptyList(),
        rideStatus = activeRide?.rideStatus,
        fitBoundsTrigger = tracking.fitBoundsTrigger,
        focusPoint = tracking.focusPoint,
        focusTrigger = tracking.focusTrigger,
        tapToSelectEnabled = booking.mapPinTarget != MapPinSelectionTarget.NONE
    )

    Box(modifier = modifier.fillMaxSize()) {
        // Full-bleed live OpenStreetMap view
        LiveTrackingMap(
            state = mapState,
            onMapTapped = { tapped -> viewModel.handleMapTap(tapped) },
            modifier = Modifier.fillMaxSize()
        )

        // Floating Top Bar (Brand + Mode Switch + Route Indicator)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianInk.copy(alpha = 0.94f),
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(ElectricLime)
                    )
                    Column {
                        Text(
                            text = "مسار • وضع الراكب",
                            style = MaterialTheme.typography.titleSmall,
                            color = PureWhite
                        )
                        val routeBadge = when {
                            booking.mapPinTarget == MapPinSelectionTarget.PICKUP -> "اضغط على الخريطة لتحديد الانطلاق"
                            booking.mapPinTarget == MapPinSelectionTarget.DROPOFF -> "اضغط على الخريطة لتحديد الوجهة"
                            tracking.routeMatched -> "مسار طرق دقيق (OSRM)"
                            else -> "مسار تقديري"
                        }
                        Text(
                            text = routeBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricLime
                        )
                    }
                }
            }

            Surface(
                onClick = { viewModel.switchMode(profile, UserMode.DRIVER) },
                shape = RoundedCornerShape(18.dp),
                color = PureWhite,
                shadowElevation = 6.dp,
                border = BorderStroke(1.dp, SlateDivider),
                modifier = Modifier.testTag("switch_to_driver_mode_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = "التبديل لوضع السائق",
                        tint = ObsidianInk,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "وضع السائق",
                        style = MaterialTheme.typography.labelMedium,
                        color = ObsidianInk
                    )
                }
            }
        }

        // Map Quick Controls (GPS & Center Route)
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 14.dp, bottom = 220.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = PureWhite,
                shadowElevation = 6.dp
            ) {
                IconButton(
                    onClick = {
                        onRequestLocationPermission()
                        if (activeRide != null && activeRide.hasDriverLocation) {
                            viewModel.requestFocusOnDriver(activeRide)
                        } else {
                            viewModel.useCurrentLocationAsPickup()
                        }
                    },
                    modifier = Modifier.testTag("gps_locate_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = "موقعي الحالي",
                        tint = ObsidianInk
                    )
                }
            }
            Surface(
                shape = CircleShape,
                color = PureWhite,
                shadowElevation = 6.dp
            ) {
                IconButton(
                    onClick = { viewModel.requestCenterOnRoute() },
                    modifier = Modifier.testTag("center_route_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CenterFocusStrong,
                        contentDescription = "توسيط المسار",
                        tint = ObsidianInk
                    )
                }
            }
            Surface(
                shape = CircleShape,
                color = ObsidianInk,
                shadowElevation = 6.dp
            ) {
                IconButton(
                    onClick = { showAssistantSheet = true },
                    modifier = Modifier.testTag("open_ai_assistant_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "مساعد مسار الذكي",
                        tint = ElectricLime
                    )
                }
            }
        }

        // Bottom Interactive Sheet depending on Ride Phase
        Box(modifier = Modifier.align(Alignment.BottomCenter)) {
            when {
                activeRide == null -> {
                    BookingSheet(
                        booking = booking,
                        onOpenPickupSearch = { searchTarget = SearchTarget.PICKUP },
                        onOpenDropoffSearch = { searchTarget = SearchTarget.DROPOFF },
                        onSelectTier = { viewModel.selectVehicleTier(it) },
                        onSelectPayment = { viewModel.selectPaymentMethod(it) },
                        onAdjustFare = { viewModel.adjustOfferedFare(it) },
                        onNotesChanged = { viewModel.setNotes(it) },
                        onRequestAiFareAdvice = {
                            val drop = booking.dropoff
                            if (drop != null) {
                                showFareAdviceSheet = true
                                aiViewModel.analyzeFare(
                                    pickupName = booking.pickup.name,
                                    dropoffName = drop.name,
                                    distanceKm = booking.estimatedDistanceKm,
                                    estimatedMinutes = booking.estimatedMinutes,
                                    tier = booking.selectedTier,
                                    offeredFare = booking.offeredFare
                                )
                            }
                        },
                        onSubmit = {
                            viewModel.requestRide(profile?.displayName ?: "")
                        }
                    )
                }
                activeRide.rideStatus == RideStatus.NEGOTIATING -> {
                    NegotiationPanel(
                        ride = activeRide,
                        offers = offers,
                        onRaiseFare = { viewModel.raiseNegotiatingFare(activeRide, it) },
                        onAcceptOffer = { viewModel.acceptDriverOffer(activeRide, it) },
                        onIgnoreOffer = { viewModel.ignoreOffer(it.id) },
                        onCancelRide = { viewModel.cancelActiveRide(activeRide) },
                        onReloadPreviews = {
                            viewModel.loadPreviewOffersForRide(
                                activeRide.id,
                                GeoLocation(activeRide.pickupLat, activeRide.pickupLng, activeRide.pickupName),
                                activeRide.offeredFare,
                                activeRide.tier
                            )
                        }
                    )
                }
                else -> {
                    ActiveTripCommandPanel(
                        ride = activeRide,
                        tracking = tracking,
                        isDriverView = false,
                        onTogglePreviewPlayback = { viewModel.toggleRoutePreviewPlayback(activeRide) },
                        onAdvancePhase = { next -> viewModel.advanceRidePhase(activeRide, next) },
                        onShareTrip = {
                            val shareText = "أتابع رحلتي الآن عبر تطبيق مسار:\n" +
                                "السائق: ${activeRide.driverName} (${activeRide.driverVehicle} - ${activeRide.driverPlate})\n" +
                                "من: ${activeRide.pickupName}\n" +
                                "إلى: ${activeRide.dropoffName}\n" +
                                "الحالة: ${activeRide.rideStatus.labelAr}"
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TEXT, shareText)
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "مشاركة تفاصيل الرحلة"))
                        },
                        onCancelRide = { viewModel.cancelActiveRide(activeRide) }
                    )
                }
            }
        }
    }

    if (searchTarget != SearchTarget.NONE) {
        PlaceSearchSheet(
            title = if (searchTarget == SearchTarget.PICKUP) "تحديد نقطة الانطلاق" else "إلى أين تريد الذهاب؟",
            searchResults = booking.searchResults,
            savedPlaces = savedPlaces,
            searching = booking.searching,
            onQueryChanged = { viewModel.searchPlaces(it) },
            onSelectLocation = { loc ->
                if (searchTarget == SearchTarget.PICKUP) viewModel.setPickup(loc)
                else viewModel.setDropoff(loc)
            },
            onUseCurrentGps = {
                onRequestLocationPermission()
                viewModel.useCurrentLocationAsPickup()
            },
            onPickOnMap = {
                viewModel.startMapPinSelection(
                    if (searchTarget == SearchTarget.PICKUP) MapPinSelectionTarget.PICKUP
                    else MapPinSelectionTarget.DROPOFF
                )
            },
            onDismiss = { searchTarget = SearchTarget.NONE }
        )
    }

    ratingRideId?.let { rId ->
        RideRatingSheet(
            onSubmit = { stars, note -> viewModel.submitRating(rId, stars, note) },
            onDismiss = { viewModel.dismissRating() }
        )
    }

    if (showFareAdviceSheet) {
        val drop = booking.dropoff
        FareAdviceSheet(
            state = fareAdviceState,
            currentOffer = booking.offeredFare.toInt(),
            onApplyRecommendedFare = { recommended -> viewModel.setOfferedFare(recommended.toDouble()) },
            onRetry = {
                if (drop != null) {
                    aiViewModel.analyzeFare(
                        pickupName = booking.pickup.name,
                        dropoffName = drop.name,
                        distanceKm = booking.estimatedDistanceKm,
                        estimatedMinutes = booking.estimatedMinutes,
                        tier = booking.selectedTier,
                        offeredFare = booking.offeredFare
                    )
                }
            },
            onDismiss = { showFareAdviceSheet = false }
        )
    }

    if (showAssistantSheet) {
        val tripContext = if (activeRide != null) {
            "رحلة نشطة من ${activeRide.pickupName} إلى ${activeRide.dropoffName}، الحالة: ${activeRide.rideStatus.labelAr}، السعر: ${if (activeRide.agreedFare > 0) activeRide.agreedFare.toInt() else activeRide.offeredFare.toInt()} ج.م"
        } else {
            "الراكب يخطط لرحلة من ${booking.pickup.name} إلى ${booking.dropoff?.name ?: "غير محددة"}، المسافة: ${String.format("%.1f", booking.estimatedDistanceKm)} كم، العرض المقترح: ${booking.offeredFare.toInt()} ج.م"
        }
        MasarAssistantSheet(
            messages = assistantMessages,
            uiState = assistantUiState,
            onSendMessage = { text -> aiViewModel.sendAssistantMessage(text, tripContext) },
            onDismiss = { showAssistantSheet = false }
        )
    }
}

@Composable
private fun BookingSheet(
    booking: com.example.ui.BookingFormState,
    onOpenPickupSearch: () -> Unit,
    onOpenDropoffSearch: () -> Unit,
    onSelectTier: (com.example.data.VehicleTier) -> Unit,
    onSelectPayment: (com.example.data.PaymentMethod) -> Unit,
    onAdjustFare: (Double) -> Unit,
    onNotesChanged: (String) -> Unit,
    onRequestAiFareAdvice: () -> Unit,
    onSubmit: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = PureWhite,
        shadowElevation = 16.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(44.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(SlateDivider)
                    .align(Alignment.CenterHorizontally)
            )

            // Header with car illustration & route stats
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "احجز رحلتك بسعرك",
                        style = MaterialTheme.typography.titleLarge,
                        color = ObsidianInk
                    )
                    Text(
                        text = "${String.format("%.1f", booking.estimatedDistanceKm)} كم • حوالي ${booking.estimatedMinutes} دقيقة",
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldDark
                    )
                }
                Image(
                    painter = painterResource(id = R.drawable.img_car_sedan_1797971481646),
                    contentDescription = "سيارة مسار",
                    modifier = Modifier
                        .width(90.dp)
                        .height(52.dp)
                        .clip(RoundedCornerShape(10.dp)),
                    contentScale = ContentScale.Fit
                )
            }

            // Pickup & Drop-off selectors
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, SlateDivider),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenPickupSearch)
                            .padding(vertical = 10.dp)
                            .testTag("pickup_selector"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(EmeraldRoute))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("نقطة الانطلاق", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                            Text(
                                text = booking.pickup.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = ObsidianInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(SlateDivider)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenDropoffSearch)
                            .padding(vertical = 10.dp)
                            .testTag("dropoff_selector"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(DropoffCoral))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("الوجهة", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                            Text(
                                text = booking.dropoff?.name ?: "اختر الوجهة",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (booking.dropoff != null) ObsidianInk else SlateMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            VehicleTierSelector(
                selectedTier = booking.selectedTier,
                distanceKm = booking.estimatedDistanceKm,
                onSelect = onSelectTier
            )

            FareNegotiatorRow(
                offeredFare = booking.offeredFare,
                suggestedFare = booking.suggestedFare,
                paymentMethod = booking.paymentMethod,
                onAdjust = onAdjustFare,
                onPaymentChange = onSelectPayment,
                onRequestAiFareAdvice = if (booking.dropoff != null) onRequestAiFareAdvice else null
            )

            OutlinedTextField(
                value = booking.notes,
                onValueChange = onNotesChanged,
                placeholder = { Text("ملاحظات للسائق (اختياري)...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ride_notes_input")
            )

            Button(
                onClick = onSubmit,
                enabled = !booking.submitting && booking.dropoff != null,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricLime,
                    contentColor = OnElectricLime
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("request_ride_button")
            ) {
                if (booking.submitting) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = OnElectricLime, strokeWidth = 2.5.dp)
                } else {
                    Icon(Icons.Rounded.DirectionsCar, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "اطلب رحلة الآن • ${booking.offeredFare.toInt()} ج.م",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun NegotiationPanel(
    ride: Ride,
    offers: List<DriverOffer>,
    onRaiseFare: (Double) -> Unit,
    onAcceptOffer: (DriverOffer) -> Unit,
    onIgnoreOffer: (DriverOffer) -> Unit,
    onCancelRide: () -> Unit,
    onReloadPreviews: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = PureWhite,
        shadowElevation = 16.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(44.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(SlateDivider)
                    .align(Alignment.CenterHorizontally)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("جاري التفاوض على السعر", style = MaterialTheme.typography.titleLarge, color = ObsidianInk)
                    Text(
                        text = "عرضك الحالي: ${ride.offeredFare.toInt()} ج.م • اختر السائق الأنسب",
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldDark
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = { onRaiseFare(-5.0) },
                        modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "تخفيض العرض", tint = ObsidianInk)
                    }
                    IconButton(
                        onClick = { onRaiseFare(5.0) },
                        modifier = Modifier.clip(CircleShape).background(ElectricLime)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "رفع العرض", tint = ObsidianInk)
                    }
                }
            }

            LinearProgressIndicator(
                color = EmeraldRoute,
                trackColor = EmeraldSoft,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
            )

            if (offers.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("في انتظار عروض السائقين القريبين...", style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
                    OutlinedButton(onClick = onReloadPreviews, shape = RoundedCornerShape(12.dp)) {
                        Text("عرض سائقين قريبين (معاينة)")
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(offers, key = { it.id }) { offer ->
                        DriverOfferCard(
                            offer = offer,
                            onAccept = { onAcceptOffer(offer) },
                            onIgnore = { onIgnoreOffer(offer) }
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onCancelRide,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, DropoffCoral),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("cancel_negotiation_button")
            ) {
                Text("إلغاء الطلب", color = DropoffCoral, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
