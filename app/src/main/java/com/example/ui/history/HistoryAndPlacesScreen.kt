package com.example.ui.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CityPlaces
import com.example.data.GeoLocation
import com.example.data.PlaceCategory
import com.example.data.Ride
import com.example.data.RideStatus
import com.example.data.SavedPlace
import com.example.data.UiState
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberStar
import com.example.ui.theme.DropoffCoral
import com.example.ui.theme.DropoffCoralSoft
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.ElectricLimeContainer
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldRoute
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.MistBackground
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.OnElectricLime
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateDivider
import com.example.ui.theme.SlateMuted

@Composable
fun RideHistoryScreen(
    ridesState: UiState<List<Ride>>,
    onBookAgain: (Ride) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MistBackground)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            Text("سجل الرحلات", style = MaterialTheme.typography.headlineLarge, color = ObsidianInk)
            Text("تابع كل مشاويرك وتفاصيل الأجرة والتقييمات", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
        }

        val rides = (ridesState as? UiState.Success)?.data.orEmpty()
        if (rides.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier.size(68.dp).clip(CircleShape).background(ElectricLimeContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = ObsidianInk, modifier = Modifier.size(34.dp))
                    }
                    Text("لا توجد رحلات بعد", style = MaterialTheme.typography.titleMedium, color = ObsidianInk)
                    Text("ابدأ رحلتك الأولى وستظهر جميع التفاصيل هنا", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(rides, key = { it.id }) { ride ->
                    HistoryRideCard(ride = ride, onBookAgain = { onBookAgain(ride) })
                }
            }
        }
    }
}

@Composable
private fun HistoryRideCard(ride: Ride, onBookAgain: () -> Unit) {
    val badgeBg = when (ride.rideStatus) {
        RideStatus.COMPLETED -> EmeraldSoft
        RideStatus.CANCELLED -> DropoffCoralSoft
        else -> AmberSoft
    }
    val badgeColor = when (ride.rideStatus) {
        RideStatus.COMPLETED -> EmeraldDark
        RideStatus.CANCELLED -> DropoffCoral
        else -> ObsidianInk
    }
    val fare = if (ride.agreedFare > 0) ride.agreedFare else ride.offeredFare

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = PureWhite,
        border = BorderStroke(1.dp, SlateDivider),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(color = badgeBg, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = ride.rideStatus.labelAr,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = "${fare.toInt()} ج.م",
                    style = MaterialTheme.typography.titleLarge,
                    color = ObsidianInk,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(EmeraldRoute))
                    Spacer(Modifier.width(8.dp))
                    Text(ride.pickupName, style = MaterialTheme.typography.bodyMedium, color = ObsidianInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(9.dp).clip(RoundedCornerShape(2.dp)).background(DropoffCoral))
                    Spacer(Modifier.width(8.dp))
                    Text(ride.dropoffName, style = MaterialTheme.typography.bodyMedium, color = SlateMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${ride.tier.labelAr} • ${String.format("%.1f", ride.distanceKm)} كم",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted
                    )
                    if (ride.passengerRating > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Star, contentDescription = null, tint = AmberStar, modifier = Modifier.size(14.dp))
                            Text("${ride.passengerRating}", style = MaterialTheme.typography.labelSmall, color = ObsidianInk)
                        }
                    }
                }
                Button(
                    onClick = onBookAgain,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ObsidianInk, contentColor = ElectricLime),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("إعادة الطلب", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
fun SavedPlacesScreen(
    placesState: UiState<List<SavedPlace>>,
    onUsePlaceAsDropoff: (SavedPlace) -> Unit,
    onAddPlace: (String, GeoLocation, PlaceCategory) -> Unit,
    onDeletePlace: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddSheet by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MistBackground)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                Text("الأماكن المحفوظة", style = MaterialTheme.typography.headlineLarge, color = ObsidianInk)
                Text("وصول أسرع إلى المنزل والعمل والأماكن المفضلة", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
            }

            val places = (placesState as? UiState.Success)?.data.orEmpty()
            if (places.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier.size(68.dp).clip(CircleShape).background(ElectricLimeContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = ObsidianInk, modifier = Modifier.size(34.dp))
                        }
                        Text("لا توجد أماكن محفوظة", style = MaterialTheme.typography.titleMedium, color = ObsidianInk)
                        Text("أضف منزلك أو مكان عملك لطلب رحلتك بلمسة واحدة", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(places, key = { it.id }) { place ->
                        val icon = when (place.placeCategory) {
                            PlaceCategory.HOME -> Icons.Rounded.Home
                            PlaceCategory.WORK -> Icons.Rounded.Work
                            PlaceCategory.OTHER -> Icons.Rounded.Bookmark
                        }
                        Surface(
                            onClick = { onUsePlaceAsDropoff(place) },
                            shape = RoundedCornerShape(18.dp),
                            color = PureWhite,
                            border = BorderStroke(1.dp, SlateDivider),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier.size(44.dp).clip(CircleShape).background(ElectricLimeContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(icon, contentDescription = place.label, tint = ObsidianInk)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(place.label, style = MaterialTheme.typography.titleMedium, color = ObsidianInk)
                                    Text(place.address, style = MaterialTheme.typography.bodySmall, color = SlateMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(
                                    onClick = { onDeletePlace(place.id) },
                                    modifier = Modifier.testTag("delete_place_${place.id}")
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف المكان", tint = DropoffCoral)
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddSheet = true },
            containerColor = ElectricLime,
            contentColor = OnElectricLime,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(20.dp)
                .testTag("add_saved_place_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "إضافة مكان محفوظ")
        }
    }

    if (showAddSheet) {
        AddSavedPlaceSheet(
            onAdd = { label, loc, cat ->
                onAddPlace(label, loc, cat)
                showAddSheet = false
            },
            onDismiss = { showAddSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddSavedPlaceSheet(
    onAdd: (String, GeoLocation, PlaceCategory) -> Unit,
    onDismiss: () -> Unit
) {
    var label by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(PlaceCategory.HOME) }
    var selectedLocation by remember { mutableStateOf(CityPlaces.popularPlaces.first()) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = PureWhite) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("إضافة مكان جديد", style = MaterialTheme.typography.titleLarge, color = ObsidianInk)
            OutlinedTextField(
                value = label,
                onValueChange = { label = it.take(50) },
                label = { Text("اسم المكان (مثال: المنزل، الشركة)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PlaceCategory.entries.forEach { cat ->
                    val selected = cat == selectedCategory
                    Surface(
                        onClick = { selectedCategory = cat },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) ObsidianInk else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = cat.labelAr,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) ElectricLime else ObsidianInk,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }
            Text("اختر الموقع", style = MaterialTheme.typography.labelMedium, color = SlateMuted)
            LazyColumn(modifier = Modifier.height(180.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(CityPlaces.popularPlaces) { loc ->
                    val isSel = loc.name == selectedLocation.name
                    Surface(
                        onClick = { selectedLocation = loc },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSel) ElectricLimeContainer else PureWhite,
                        border = BorderStroke(1.dp, if (isSel) ElectricLime else SlateDivider),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(loc.name, style = MaterialTheme.typography.bodyMedium, color = ObsidianInk, modifier = Modifier.padding(12.dp))
                    }
                }
            }
            Button(
                onClick = { onAdd(label.ifBlank { selectedCategory.labelAr }, selectedLocation, selectedCategory) },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = OnElectricLime),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text("حفظ المكان", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
