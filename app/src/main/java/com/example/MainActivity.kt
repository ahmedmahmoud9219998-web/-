package com.example

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.MasarAiViewModel
import com.example.ai.configureAppCheck
import com.example.data.GeoLocation
import com.example.data.LocationTracker
import com.example.data.MasarRepository
import com.example.data.RideStatus
import com.example.data.UiState
import com.example.data.UserMode
import com.example.ui.MainTab
import com.example.ui.MasarViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.driver.DriverModeScreen
import com.example.ui.history.RideHistoryScreen
import com.example.ui.history.SavedPlacesScreen
import com.example.ui.home.PassengerHomeScreen
import com.example.ui.profile.ProfileScreen
import com.example.ui.theme.ElectricLimeContainer
import com.example.ui.theme.MasarTheme
import com.example.ui.theme.ObsidianInk
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateMuted
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import org.osmdroid.config.Configuration
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        // Configure osmdroid tile cache & user-agent before inflating any MapView
        val osmConfig = Configuration.getInstance()
        osmConfig.load(applicationContext, getSharedPreferences("osmdroid_prefs", MODE_PRIVATE))
        osmConfig.userAgentValue = packageName
        osmConfig.osmdroidTileCache = File(cacheDir, "osmdroid/tiles")

        setContent {
            MasarTheme {
                AppContent()
            }
        }
    }
}

@Composable
private fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            val viewModel: MasarViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        MasarViewModel(
                            repository = MasarRepository(db),
                            locationTracker = LocationTracker(app),
                            currentUserId = user.uid,
                            initialDisplayName = user.displayName ?: "مستخدم مسار"
                        )
                    }
                }
            )
            val aiViewModel: MasarAiViewModel = viewModel(key = "${user.uid}_ai")
            AuthenticatedMasarShell(
                viewModel = viewModel,
                aiViewModel = aiViewModel,
                userEmail = user.email
            )
        }
    }
}

@Composable
private fun AuthenticatedMasarShell(
    viewModel: MasarViewModel,
    aiViewModel: MasarAiViewModel,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val passengerRidesState by viewModel.passengerRidesState.collectAsStateWithLifecycle()
    val driverRidesState by viewModel.driverActiveRidesState.collectAsStateWithLifecycle()
    val savedPlacesState by viewModel.savedPlacesState.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val passengerRides = (passengerRidesState as? UiState.Success)?.data.orEmpty()
    val driverRides = (driverRidesState as? UiState.Success)?.data.orEmpty()
    val savedPlaces = (savedPlacesState as? UiState.Success)?.data.orEmpty()

    val activePassengerRide = remember(passengerRides) { passengerRides.firstOrNull { it.isActive } }
    val activeDriverRide = remember(driverRides) { driverRides.firstOrNull { it.isActive } }
    val completedCount = remember(passengerRides) { passengerRides.count { it.rideStatus == RideStatus.COMPLETED } }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            viewModel.useCurrentLocationAsPickup()
        } else {
            viewModel.showMessage("يمكنك اختيار موقع الانطلاق من البحث أو بالضغط على الخريطة")
        }
    }

    val requestLocation: () -> Unit = {
        locationPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        )
    }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    if (selectedTab != MainTab.RIDE) {
        BackHandler { viewModel.selectTab(MainTab.RIDE) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = PureWhite
            ) {
                NavigationBarItem(
                    selected = selectedTab == MainTab.RIDE,
                    onClick = { viewModel.selectTab(MainTab.RIDE) },
                    icon = {
                        Icon(
                            imageVector = if (selectedTab == MainTab.RIDE) Icons.Rounded.DirectionsCar else Icons.Outlined.DirectionsCar,
                            contentDescription = "الرحلة"
                        )
                    },
                    label = { Text("الرحلة", style = MaterialTheme.typography.labelSmall) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = ObsidianInk,
                        selectedTextColor = ObsidianInk,
                        indicatorColor = ElectricLimeContainer,
                        unselectedIconColor = SlateMuted,
                        unselectedTextColor = SlateMuted
                    ),
                    modifier = Modifier.testTag("nav_tab_ride")
                )
                NavigationBarItem(
                    selected = selectedTab == MainTab.HISTORY,
                    onClick = { viewModel.selectTab(MainTab.HISTORY) },
                    icon = {
                        Icon(
                            imageVector = if (selectedTab == MainTab.HISTORY) Icons.Rounded.History else Icons.Outlined.History,
                            contentDescription = "الرحلات"
                        )
                    },
                    label = { Text("الرحلات", style = MaterialTheme.typography.labelSmall) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = ObsidianInk,
                        selectedTextColor = ObsidianInk,
                        indicatorColor = ElectricLimeContainer,
                        unselectedIconColor = SlateMuted,
                        unselectedTextColor = SlateMuted
                    ),
                    modifier = Modifier.testTag("nav_tab_history")
                )
                NavigationBarItem(
                    selected = selectedTab == MainTab.PLACES,
                    onClick = { viewModel.selectTab(MainTab.PLACES) },
                    icon = {
                        Icon(
                            imageVector = if (selectedTab == MainTab.PLACES) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = "الأماكن"
                        )
                    },
                    label = { Text("الأماكن", style = MaterialTheme.typography.labelSmall) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = ObsidianInk,
                        selectedTextColor = ObsidianInk,
                        indicatorColor = ElectricLimeContainer,
                        unselectedIconColor = SlateMuted,
                        unselectedTextColor = SlateMuted
                    ),
                    modifier = Modifier.testTag("nav_tab_places")
                )
                NavigationBarItem(
                    selected = selectedTab == MainTab.PROFILE,
                    onClick = { viewModel.selectTab(MainTab.PROFILE) },
                    icon = {
                        Icon(
                            imageVector = if (selectedTab == MainTab.PROFILE) Icons.Rounded.Person else Icons.Outlined.Person,
                            contentDescription = "حسابي"
                        )
                    },
                    label = { Text("حسابي", style = MaterialTheme.typography.labelSmall) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = ObsidianInk,
                        selectedTextColor = ObsidianInk,
                        indicatorColor = ElectricLimeContainer,
                        unselectedIconColor = SlateMuted,
                        unselectedTextColor = SlateMuted
                    ),
                    modifier = Modifier.testTag("nav_tab_profile")
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                MainTab.RIDE -> {
                    if (profile?.mode == UserMode.DRIVER) {
                        DriverModeScreen(
                            viewModel = viewModel,
                            aiViewModel = aiViewModel,
                            profile = profile,
                            activeDriverRide = activeDriverRide,
                            onRequestLocationPermission = requestLocation
                        )
                    } else {
                        PassengerHomeScreen(
                            viewModel = viewModel,
                            aiViewModel = aiViewModel,
                            profile = profile,
                            activeRide = activePassengerRide,
                            savedPlaces = savedPlaces,
                            onRequestLocationPermission = requestLocation
                        )
                    }
                }
                MainTab.HISTORY -> {
                    RideHistoryScreen(
                        ridesState = passengerRidesState,
                        onBookAgain = { ride ->
                            viewModel.setPickup(GeoLocation(ride.pickupLat, ride.pickupLng, ride.pickupName))
                            viewModel.setDropoff(GeoLocation(ride.dropoffLat, ride.dropoffLng, ride.dropoffName))
                            viewModel.selectVehicleTier(ride.tier)
                            viewModel.selectTab(MainTab.RIDE)
                        }
                    )
                }
                MainTab.PLACES -> {
                    SavedPlacesScreen(
                        placesState = savedPlacesState,
                        onUsePlaceAsDropoff = { sp ->
                            viewModel.setDropoff(GeoLocation(sp.lat, sp.lng, sp.address))
                            viewModel.selectTab(MainTab.RIDE)
                        },
                        onAddPlace = { label, loc, cat -> viewModel.addSavedPlace(label, loc, cat) },
                        onDeletePlace = { id -> viewModel.deleteSavedPlace(id) }
                    )
                }
                MainTab.PROFILE -> {
                    ProfileScreen(
                        profile = profile,
                        userEmail = userEmail,
                        completedTripsCount = completedCount,
                        onSaveProfile = { name, phone, mode, model, plate ->
                            viewModel.updateProfile(name, phone, mode, model, plate)
                        },
                        onSignOut = {
                            signOutUser(credentialManager, scope)
                        }
                    )
                }
            }
        }
    }
}
