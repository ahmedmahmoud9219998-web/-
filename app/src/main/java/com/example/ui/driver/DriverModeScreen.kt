package com.example.ui.driver

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.GeoLocation
import com.example.data.Ride
import com.example.data.RideStatus
import com.example.data.UiState
import com.example.data.UserMode
import com.example.data.UserProfile
import com.example.ai.MasarAiViewModel
import com.example.ui.MasarViewModel
import com.example.ui.ai.MasarAssistantSheet
import com.example.ui.home.ActiveTripCommandPanel
import com.example.ui.map.LiveTrackingMap
import com.example.ui.map.MapTrackingState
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

@Composable
fun DriverModeScreen(
    viewModel: MasarViewModel,
    aiViewModel: MasarAiViewModel,
    profile: UserProfile?,
    activeDriverRide: Ride?,
    onRequestLocationPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val online by viewModel.driverOnline.collectAsStateWithLifecycle()
    val gpsLoc by viewModel.driverGpsLocation.collectAsStateWithLifecycle()
    val openRidesState by viewModel.openRidesState.collectAsStateWithLifecycle()
    val tracking by viewModel.tracking.collectAsStateWithLifecycle()
    val assistantMessages by aiViewModel.messages.collectAsStateWithLifecycle()
    val assistantUiState by aiViewModel.assistantState.collectAsStateWithLifecycle()
    var showAssistantSheet by remember { mutableStateOf(false) }

    LaunchedEffect(activeDriverRide?.id, activeDriverRide?.status) {
        if (activeDriverRide != null) {
            viewModel.syncActivePassengerRide(activeDriverRide)
        }
    }

    val pickup = activeDriverRide?.let { GeoLocation(it.pickupLat, it.pickupLng, it.pickupName) } ?: gpsLoc
    val dropoff = activeDriverRide?.let { GeoLocation(it.dropoffLat, it.dropoffLng, it.dropoffName) }

    Box(modifier = modifier.fillMaxSize()) {
        LiveTrackingMap(
            state = MapTrackingState(
                pickup = pickup,
                dropoff = dropoff,
                tripRoute = tracking.tripRoute,
                driverToPickupRoute = tracking.driverToPickupRoute,
                activeRemainingRoute = tracking.activeRemainingRoute,
                completedTrailRoute = tracking.completedTrailRoute,
                driverLocation = tracking.liveDriverLocation ?: gpsLoc,
                driverBearing = tracking.liveBearing,
                rideStatus = activeDriverRide?.rideStatus,
                fitBoundsTrigger = tracking.fitBoundsTrigger,
                focusPoint = tracking.focusPoint,
                focusTrigger = tracking.focusTrigger
            ),
            modifier = Modifier.fillMaxSize()
        )

        // Floating Header Bar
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
                color = ObsidianInk,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Switch(
                        checked = online,
                        onCheckedChange = { checked ->
                            if (checked) onRequestLocationPermission()
                            viewModel.setDriverOnline(checked, activeDriverRide)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianInk,
                            checkedTrackColor = ElectricLime
                        ),
                        modifier = Modifier.testTag("driver_online_switch")
                    )
                    Column {
                        Text(
                            text = if (online) "متصل بالخريطة" else "غير متصل",
                            style = MaterialTheme.typography.titleSmall,
                            color = PureWhite
                        )
                        Text(
                            text = if (online) "GPS نشط" else "فعّل لاستقبال الطلبات",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (online) ElectricLime else SlateMuted
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = ObsidianInk,
                    shadowElevation = 6.dp
                ) {
                    IconButton(
                        onClick = { showAssistantSheet = true },
                        modifier = Modifier.testTag("driver_ai_assistant_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "مساعد مسار الذكي",
                            tint = ElectricLime
                        )
                    }
                }
                Surface(
                    onClick = { viewModel.switchMode(profile, UserMode.PASSENGER) },
                    shape = RoundedCornerShape(18.dp),
                    color = PureWhite,
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, SlateDivider),
                    modifier = Modifier.testTag("switch_to_passenger_mode_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = ObsidianInk, modifier = Modifier.size(18.dp))
                        Text("وضع الراكب", style = MaterialTheme.typography.labelMedium, color = ObsidianInk)
                    }
                }
            }
        }

        // Bottom Sheet: Active Driver Trip OR Incoming Requests Feed
        Box(modifier = Modifier.align(Alignment.BottomCenter)) {
            if (activeDriverRide != null) {
                ActiveTripCommandPanel(
                    ride = activeDriverRide,
                    tracking = tracking,
                    isDriverView = true,
                    onTogglePreviewPlayback = { viewModel.toggleRoutePreviewPlayback(activeDriverRide) },
                    onAdvancePhase = { next -> viewModel.advanceRidePhase(activeDriverRide, next) },
                    onShareTrip = {
                        val txt = "رحلة مسار - الكابتن ${profile?.displayName ?: ""}\nمن: ${activeDriverRide.pickupName}\nإلى: ${activeDriverRide.dropoffName}"
                        val i = Intent(Intent.ACTION_SEND).apply {
                            putExtra(Intent.EXTRA_TEXT, txt)
                            type = "text/plain"
                        }
                        context.startActivity(Intent.createChooser(i, "مشاركة الرحلة"))
                    },
                    onCancelRide = { viewModel.cancelActiveRide(activeDriverRide) }
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = PureWhite,
                    shadowElevation = 14.dp,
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
                            Text("الطلبات القريبة", style = MaterialTheme.typography.titleLarge, color = ObsidianInk)
                            if (online) {
                                Surface(color = EmeraldSoft, shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        "بث مباشر",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldDark,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        val openRides = (openRidesState as? UiState.Success)?.data.orEmpty()
                        if (!online) {
                            EmptyDriverCard(
                                title = "أنت غير متصل حالياً",
                                subtitle = "فعّل زر الاتصال في الأعلى لمشاركة موقعك واستقبال طلبات الركاب."
                            )
                        } else if (openRides.isEmpty()) {
                            EmptyDriverCard(
                                title = "لا توجد طلبات مفتوحة الآن",
                                subtitle = "سيظهر أي طلب رحلة جديد تلقائياً هنا مع إمكانية التفاوض على السعر."
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 280.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(openRides, key = { it.id }) { req ->
                                    DriverRideRequestCard(
                                        ride = req,
                                        onAccept = {
                                            profile?.let { viewModel.driverAcceptRide(req, it) }
                                        },
                                        onCounterOffer = { price ->
                                            profile?.let { viewModel.driverSendCounterOffer(req, it, price) }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAssistantSheet) {
        val ctx = if (activeDriverRide != null) {
            "المستخدم في وضع السائق برحلة نشطة من ${activeDriverRide.pickupName} إلى ${activeDriverRide.dropoffName} مقابل ${activeDriverRide.agreedFare.toInt()} ج.م"
        } else {
            "المستخدم في وضع السائق ينتظر طلبات جديدة"
        }
        MasarAssistantSheet(
            messages = assistantMessages,
            uiState = assistantUiState,
            onSendMessage = { text -> aiViewModel.sendAssistantMessage(text, ctx) },
            onDismiss = { showAssistantSheet = false }
        )
    }
}

@Composable
private fun EmptyDriverCard(title: String, subtitle: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Rounded.DirectionsCar, contentDescription = null, tint = SlateMuted, modifier = Modifier.size(32.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, color = ObsidianInk)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
        }
    }
}

@Composable
private fun DriverRideRequestCard(
    ride: Ride,
    onAccept: () -> Unit,
    onCounterOffer: (Double) -> Unit
) {
    var counterPrice by remember(ride.id) { mutableDoubleStateOf(ride.offeredFare + 10.0) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = PureWhite,
        border = BorderStroke(1.dp, SlateDivider),
        shadowElevation = 3.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(ride.passengerName, style = MaterialTheme.typography.titleMedium, color = ObsidianInk)
                Text(
                    text = "${ride.offeredFare.toInt()} ج.م",
                    style = MaterialTheme.typography.titleLarge,
                    color = EmeraldDark,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(EmeraldRoute))
                Spacer(Modifier.width(8.dp))
                Text(ride.pickupName, style = MaterialTheme.typography.bodySmall, color = ObsidianInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(9.dp).clip(RoundedCornerShape(2.dp)).background(DropoffCoral))
                Spacer(Modifier.width(8.dp))
                Text(ride.dropoffName, style = MaterialTheme.typography.bodySmall, color = SlateMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = { counterPrice = (counterPrice - 5.0).coerceAtLeast(20.0) },
                    modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "إنقاص السعر")
                }
                OutlinedButton(
                    onClick = { onCounterOffer(counterPrice) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text("عرض ${counterPrice.toInt()} ج.م", style = MaterialTheme.typography.labelMedium)
                }
                IconButton(
                    onClick = { counterPrice = (counterPrice + 5.0).coerceAtMost(5000.0) },
                    modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "زيادة السعر")
                }
            }

            Button(
                onClick = onAccept,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = OnElectricLime),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("قبول بسعر الراكب (${ride.offeredFare.toInt()} ج.م)", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
