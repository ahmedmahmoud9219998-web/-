package com.example.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.rounded.AirportShuttle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CityPlaces
import com.example.data.DriverOffer
import com.example.data.GeoLocation
import com.example.data.PaymentMethod
import com.example.data.Ride
import com.example.data.RideStatus
import com.example.data.SavedPlace
import com.example.data.VehicleTier
import com.example.ui.TrackingVisualState
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberStar
import com.example.ui.theme.DropoffCoral
import com.example.ui.theme.DropoffCoralSoft
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.ElectricLimeContainer
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldRoute
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.OnElectricLime
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateDivider
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.TripBlue
import com.example.ui.theme.TripBlueSoft

@Composable
fun VehicleTierSelector(
    selectedTier: VehicleTier,
    distanceKm: Double,
    onSelect: (VehicleTier) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(VehicleTier.entries) { tier ->
            val selected = tier == selectedTier
            val estPrice = CityPlaces.calculateSuggestedFare(distanceKm, tier).toInt()
            val icon = when (tier) {
                VehicleTier.ECONOMY -> Icons.Rounded.DirectionsCar
                VehicleTier.COMFORT -> Icons.Rounded.DirectionsCar
                VehicleTier.XL -> Icons.Rounded.AirportShuttle
                VehicleTier.MOTO -> Icons.Rounded.TwoWheeler
            }
            Surface(
                onClick = { onSelect(tier) },
                shape = RoundedCornerShape(16.dp),
                color = if (selected) ObsidianInk else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                border = if (selected) BorderStroke(2.dp, ElectricLime) else BorderStroke(1.dp, SlateDivider),
                modifier = Modifier
                    .width(114.dp)
                    .testTag("tier_${tier.name.lowercase()}")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = tier.labelAr,
                            tint = if (selected) ElectricLime else ObsidianInk,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "${tier.seats} ركاب",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) PureWhite.copy(alpha = 0.72f) else SlateMuted
                        )
                    }
                    Text(
                        text = tier.labelAr,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (selected) PureWhite else ObsidianInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "~$estPrice ج.م",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) ElectricLime else EmeraldDark
                    )
                }
            }
        }
    }
}

@Composable
fun FareNegotiatorRow(
    offeredFare: Double,
    suggestedFare: Double,
    paymentMethod: PaymentMethod,
    onAdjust: (Double) -> Unit,
    onPaymentChange: (PaymentMethod) -> Unit,
    onRequestAiFareAdvice: (() -> Unit)? = null
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "اقترح الأجرة المناسبة",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateMuted
                    )
                    Text(
                        text = "السعر العادل ~${suggestedFare.toInt()} ج.م",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldDark
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PaymentChip(
                        label = "نقداً",
                        icon = Icons.Rounded.Payments,
                        selected = paymentMethod == PaymentMethod.CASH,
                        onClick = { onPaymentChange(PaymentMethod.CASH) }
                    )
                    PaymentChip(
                        label = "بطاقة",
                        icon = Icons.Rounded.CreditCard,
                        selected = paymentMethod == PaymentMethod.CARD,
                        onClick = { onPaymentChange(PaymentMethod.CARD) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = { onAdjust(-5.0) },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(PureWhite)
                        .border(1.dp, SlateDivider, CircleShape)
                        .testTag("fare_decrease_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "تخفيض الأجرة",
                        tint = ObsidianInk
                    )
                }

                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "${offeredFare.toInt()}",
                        style = MaterialTheme.typography.headlineLarge,
                        color = ObsidianInk,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "ج.م",
                        style = MaterialTheme.typography.titleMedium,
                        color = SlateMuted,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }

                IconButton(
                    onClick = { onAdjust(5.0) },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(ElectricLime)
                        .testTag("fare_increase_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "رفع الأجرة",
                        tint = ObsidianInk
                    )
                }
            }

            if (onRequestAiFareAdvice != null) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    onClick = onRequestAiFareAdvice,
                    shape = RoundedCornerShape(12.dp),
                    color = ElectricLimeContainer,
                    border = BorderStroke(1.dp, ElectricLime),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_fare_advice_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "تحليل السعر الذكي",
                            tint = ObsidianInk,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "تحليل السعر الذكي بـ Gemini AI",
                            style = MaterialTheme.typography.labelMedium,
                            color = ObsidianInk
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) ObsidianInk else PureWhite,
        border = BorderStroke(1.dp, if (selected) ObsidianInk else SlateDivider)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) ElectricLime else SlateMuted,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) PureWhite else ObsidianInk
            )
        }
    }
}

@Composable
fun DriverOfferCard(
    offer: DriverOffer,
    onAccept: () -> Unit,
    onIgnore: () -> Unit
) {
    val avatarRes = if (offer.avatarIndex % 2 == 0) {
        R.drawable.img_driver_avatar_1_1797971479872
    } else {
        R.drawable.img_driver_avatar_2_1797971480954
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = PureWhite,
        tonalElevation = 2.dp,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, SlateDivider),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("driver_offer_card_${offer.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = avatarRes),
                    contentDescription = "صورة السائق ${offer.driverName}",
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .border(2.dp, ElectricLime, CircleShape),
                    contentScale = ContentScale.Crop
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = offer.driverName,
                            style = MaterialTheme.typography.titleMedium,
                            color = ObsidianInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (offer.previewLocalOnly) {
                            Surface(
                                color = AmberSoft,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "معاينة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ObsidianInk,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        } else {
                            Surface(
                                color = EmeraldSoft,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "مباشر",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldDark,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "${offer.driverVehicle} • ${offer.driverPlate}",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = "تقييم",
                                tint = AmberStar,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(2.dp))
                            Text(
                                text = "${offer.driverRating} (${offer.driverTrips})",
                                style = MaterialTheme.typography.labelSmall,
                                color = ObsidianInk
                            )
                        }
                        Text(
                            text = "• ${offer.etaMinutes} د • ${offer.distanceToPickupKm} كم",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldDark
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${offer.offeredPrice.toInt()} ج.م",
                        style = MaterialTheme.typography.titleLarge,
                        color = ObsidianInk,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "عرض السائق",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onIgnore,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.38f)
                        .height(48.dp)
                        .testTag("ignore_offer_${offer.id}")
                ) {
                    Text("تجاهل", color = SlateMuted, style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = onAccept,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricLime,
                        contentColor = OnElectricLime
                    ),
                    modifier = Modifier
                        .weight(0.62f)
                        .height(48.dp)
                        .testTag("accept_offer_${offer.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "قبول",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("قبول العرض", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun ActiveTripCommandPanel(
    ride: Ride,
    tracking: TrackingVisualState,
    isDriverView: Boolean,
    onTogglePreviewPlayback: () -> Unit,
    onAdvancePhase: (RideStatus) -> Unit,
    onShareTrip: () -> Unit,
    onCancelRide: () -> Unit
) {
    val phase = ride.rideStatus
    val statusColor = when (phase) {
        RideStatus.EN_ROUTE_PICKUP -> EmeraldRoute
        RideStatus.ARRIVED_PICKUP -> AmberStar
        RideStatus.IN_TRIP -> TripBlue
        RideStatus.COMPLETED -> EmeraldDark
        else -> SlateMuted
    }
    val statusBg = when (phase) {
        RideStatus.EN_ROUTE_PICKUP -> EmeraldSoft
        RideStatus.ARRIVED_PICKUP -> AmberSoft
        RideStatus.IN_TRIP -> TripBlueSoft
        else -> ElectricLimeContainer
    }
    val etaDisplay = if (tracking.remainingEtaMin > 0) tracking.remainingEtaMin else ride.remainingEtaMin.toInt()
    val distDisplay = if (tracking.remainingDistanceKm > 0) tracking.remainingDistanceKm else ride.remainingDistanceKm

    Surface(
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = PureWhite,
        shadowElevation = 14.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Handle bar
            Box(
                modifier = Modifier
                    .width(44.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(SlateDivider)
                    .align(Alignment.CenterHorizontally)
            )

            // Status Header + Live Mode Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = statusBg,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Text(
                            text = phase.labelAr,
                            style = MaterialTheme.typography.titleSmall,
                            color = ObsidianInk
                        )
                    }
                }

                Surface(
                    color = if (ride.previewMode) AmberSoft else EmeraldSoft,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (ride.previewMode) "معاينة حية للمسار" else "تتبع GPS مباشر",
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianInk,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Live Telemetry Metrics Row (ETA, Remaining Distance, Speed, Fare)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TelemetryMetricTile(
                    label = "الوصول المتوقع",
                    value = if (etaDisplay > 0) "$etaDisplay د" else "الآن",
                    icon = Icons.Rounded.Navigation,
                    accent = statusColor,
                    modifier = Modifier.weight(1f)
                )
                TelemetryMetricTile(
                    label = "المسافة المتبقية",
                    value = "${String.format("%.1f", distDisplay)} كم",
                    icon = Icons.Rounded.LocationOn,
                    accent = ObsidianInk,
                    modifier = Modifier.weight(1f)
                )
                TelemetryMetricTile(
                    label = "السرعة",
                    value = "${tracking.liveSpeedKmh.toInt()} كم/س",
                    icon = Icons.Rounded.Speed,
                    accent = TripBlue,
                    modifier = Modifier.weight(1f)
                )
            }

            // Driver & Vehicle Info Card
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_driver_avatar_1_1797971479872),
                        contentDescription = "صورة السائق",
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .border(2.dp, ElectricLime, CircleShape),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isDriverView) "الراكب: ${ride.passengerName}" else ride.driverName.ifBlank { "كابتن مسار" },
                            style = MaterialTheme.typography.titleMedium,
                            color = ObsidianInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${ride.driverVehicle} • ${ride.driverPlate}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = "تقييم",
                                tint = AmberStar,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = "${ride.driverRating} • ${ride.agreedFare.toInt()} ج.م (${ride.payment.labelAr})",
                                style = MaterialTheme.typography.labelSmall,
                                color = ObsidianInk
                            )
                        }
                    }
                    IconButton(
                        onClick = onShareTrip,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(PureWhite)
                            .testTag("share_trip_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "مشاركة الرحلة",
                            tint = ObsidianInk
                        )
                    }
                }
            }

            // Route endpoints summary
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(EmeraldRoute))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = ride.pickupName,
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(DropoffCoral))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = ride.dropoffName,
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Controls (Preview Playback + Phase Progression)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (ride.previewMode && phase in setOf(RideStatus.EN_ROUTE_PICKUP, RideStatus.IN_TRIP)) {
                    OutlinedButton(
                        onClick = onTogglePreviewPlayback,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(0.45f)
                            .height(50.dp)
                            .testTag("toggle_preview_playback_button")
                    ) {
                        Icon(
                            imageVector = if (tracking.routePreviewPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "تشغيل أو إيقاف المعاينة",
                            tint = ObsidianInk,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (tracking.routePreviewPlaying) "إيقاف" else "تشغيل",
                            color = ObsidianInk,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }

                when (phase) {
                    RideStatus.EN_ROUTE_PICKUP -> {
                        if (isDriverView || ride.previewMode) {
                            Button(
                                onClick = { onAdvancePhase(RideStatus.ARRIVED_PICKUP) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ObsidianInk, contentColor = ElectricLime),
                                modifier = Modifier
                                    .weight(0.55f)
                                    .height(50.dp)
                                    .testTag("mark_arrived_button")
                            ) {
                                Text("وصلت للانطلاق", style = MaterialTheme.typography.labelLarge)
                            }
                        } else {
                            OutlinedButton(
                                onClick = onCancelRide,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, DropoffCoral),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("cancel_active_ride_button")
                            ) {
                                Text("إلغاء الرحلة", color = DropoffCoral, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                    RideStatus.ARRIVED_PICKUP -> {
                        Button(
                            onClick = { onAdvancePhase(RideStatus.IN_TRIP) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = OnElectricLime),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("start_trip_button")
                        ) {
                            Text("ابدأ الرحلة نحو الوجهة", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    RideStatus.IN_TRIP -> {
                        if (isDriverView || ride.previewMode) {
                            Button(
                                onClick = { onAdvancePhase(RideStatus.COMPLETED) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldRoute, contentColor = PureWhite),
                                modifier = Modifier
                                    .weight(0.55f)
                                    .height(50.dp)
                                    .testTag("complete_trip_button")
                            ) {
                                Text("إنهاء الرحلة", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                    else -> Unit
                }
            }

            if (phase == RideStatus.EN_ROUTE_PICKUP && (isDriverView || ride.previewMode)) {
                TextButton(
                    onClick = onCancelRide,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("cancel_trip_text_button")
                ) {
                    Text("إلغاء الرحلة", color = DropoffCoral, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun TelemetryMetricTile(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = PureWhite,
        border = BorderStroke(1.dp, SlateDivider),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = ObsidianInk,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = SlateMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaceSearchSheet(
    title: String,
    searchResults: List<GeoLocation>,
    savedPlaces: List<SavedPlace>,
    searching: Boolean,
    onQueryChanged: (String) -> Unit,
    onSelectLocation: (GeoLocation) -> Unit,
    onUseCurrentGps: () -> Unit,
    onPickOnMap: () -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = ObsidianInk)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = SlateMuted)
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    onQueryChanged(it)
                },
                placeholder = { Text("ابحث باسم الشارع أو المعلم...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searching) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else if (query.isNotEmpty()) {
                        IconButton(onClick = {
                            query = ""
                            onQueryChanged("")
                        }) {
                            Icon(Icons.Rounded.Close, contentDescription = "مسح")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("place_search_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onUseCurrentGps()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("موقعي الحالي", style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = {
                        onPickOnMap()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ObsidianInk, contentColor = ElectricLime),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("اختر من الخريطة", style = MaterialTheme.typography.labelMedium)
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (searchResults.isNotEmpty()) {
                    item {
                        Text(
                            "نتائج البحث",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldDark,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                    items(searchResults) { loc ->
                        PlaceRow(loc.name, "موقع على الخريطة") {
                            onSelectLocation(loc)
                            onDismiss()
                        }
                    }
                } else {
                    if (savedPlaces.isNotEmpty()) {
                        item {
                            Text(
                                "أماكنك المحفوظة",
                                style = MaterialTheme.typography.labelMedium,
                                color = ObsidianInk,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                        items(savedPlaces) { sp ->
                            PlaceRow(sp.label, sp.address) {
                                onSelectLocation(GeoLocation(sp.lat, sp.lng, sp.address))
                                onDismiss()
                            }
                        }
                        item { HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = SlateDivider) }
                    }
                    item {
                        Text(
                            "معالم شائعة",
                            style = MaterialTheme.typography.labelMedium,
                            color = SlateMuted,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                    items(CityPlaces.popularPlaces) { loc ->
                        PlaceRow(loc.name, "القاهرة الكبرى") {
                            onSelectLocation(loc)
                            onDismiss()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaceRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(ElectricLimeContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.LocationOn,
                contentDescription = null,
                tint = ObsidianInk,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall, color = ObsidianInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SlateMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RideRatingSheet(
    onSubmit: (Int, String) -> Unit,
    onDismiss: () -> Unit
) {
    var stars by remember { mutableIntStateOf(5) }
    var note by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(EmeraldSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldDark, modifier = Modifier.size(36.dp))
            }
            Text("حمداً لله على سلامتك!", style = MaterialTheme.typography.headlineMedium, color = ObsidianInk)
            Text("كيف كانت تجربتك مع السائق في هذه الرحلة؟", style = MaterialTheme.typography.bodyMedium, color = SlateMuted)

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (1..5).forEach { idx ->
                    IconButton(onClick = { stars = idx }) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = "$idx نجوم",
                            tint = if (idx <= stars) AmberStar else SlateDivider,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(180) },
                placeholder = { Text("أضف ملاحظة اختيارية...") },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
                maxLines = 2
            )

            Button(
                onClick = { onSubmit(stars, note) },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = OnElectricLime),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("submit_rating_button")
            ) {
                Text("إرسال التقييم", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
