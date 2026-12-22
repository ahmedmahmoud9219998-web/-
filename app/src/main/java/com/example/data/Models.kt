package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class UserMode(val labelAr: String) {
    PASSENGER("راكب"),
    DRIVER("سائق")
}

enum class VehicleTier(
    val labelAr: String,
    val subtitleAr: String,
    val baseFare: Double,
    val perKmRate: Double,
    val seats: Int
) {
    ECONOMY("اقتصادية", "سريعة وموفرة", 20.0, 6.5, 4),
    COMFORT("كومفورت", "مكيفة وأحدث", 30.0, 8.5, 4),
    XL("عائلية XL", "تتسع لـ 6 ركاب", 45.0, 11.0, 6),
    MOTO("دراجة", "تجنّب الزحام", 12.0, 4.0, 1)
}

enum class PaymentMethod(val labelAr: String) {
    CASH("نقداً"),
    CARD("بطاقة")
}

enum class RideStatus(val labelAr: String) {
    NEGOTIATING("جاري استقبال عروض السائقين"),
    EN_ROUTE_PICKUP("السائق في الطريق إليك"),
    ARRIVED_PICKUP("وصل السائق لنقطة الانطلاق"),
    IN_TRIP("الرحلة جارية نحو الوجهة"),
    COMPLETED("تم إتمام الرحلة"),
    CANCELLED("تم إلغاء الرحلة")
}

enum class PlaceCategory(val labelAr: String) {
    HOME("المنزل"),
    WORK("العمل"),
    OTHER("مفضل")
}

enum class OfferStatus {
    PENDING,
    ACCEPTED,
    REJECTED
}

inline fun <reified T : Enum<T>> safeEnum(raw: String?, default: T): T =
    enumValues<T>().firstOrNull { it.name == raw } ?: default

data class GeoLocation(
    val lat: Double,
    val lng: Double,
    val name: String = ""
)

data class RouteResult(
    val points: List<GeoLocation>,
    val distanceKm: Double,
    val durationMinutes: Int,
    val roadMatched: Boolean
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val phone: String = "",
    val preferredMode: String = UserMode.PASSENGER.name,
    val vehicleModel: String = "",
    val vehiclePlate: String = "",
    val rating: Double = 4.9,
    val totalTrips: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val mode: UserMode get() = safeEnum(preferredMode, UserMode.PASSENGER)
}

@Keep
@IgnoreExtraProperties
data class SavedPlace(
    @DocumentId val id: String = "",
    val label: String = "",
    val address: String = "",
    val lat: Double = 30.0444,
    val lng: Double = 31.2357,
    val category: String = PlaceCategory.OTHER.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val placeCategory: PlaceCategory get() = safeEnum(category, PlaceCategory.OTHER)
}

@Keep
@IgnoreExtraProperties
data class Ride(
    @DocumentId val id: String = "",
    val passengerId: String = "",
    val passengerName: String = "",
    val pickupName: String = "",
    val pickupLat: Double = 30.0444,
    val pickupLng: Double = 31.2357,
    val dropoffName: String = "",
    val dropoffLat: Double = 30.0729,
    val dropoffLng: Double = 31.3452,
    val vehicleTier: String = VehicleTier.ECONOMY.name,
    val paymentMethod: String = PaymentMethod.CASH.name,
    val offeredFare: Double = 0.0,
    val agreedFare: Double = 0.0,
    val distanceKm: Double = 0.0,
    val estimatedMinutes: Long = 0L,
    val status: String = RideStatus.NEGOTIATING.name,
    val previewMode: Boolean = false,
    val driverId: String = "",
    val driverName: String = "",
    val driverVehicle: String = "",
    val driverPlate: String = "",
    val driverRating: Double = 0.0,
    val driverLat: Double = 0.0,
    val driverLng: Double = 0.0,
    val driverBearing: Double = 0.0,
    val driverSpeedKmh: Double = 0.0,
    val remainingDistanceKm: Double = 0.0,
    val remainingEtaMin: Long = 0L,
    val passengerRating: Long = 0L,
    val passengerNote: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val rideStatus: RideStatus get() = safeEnum(status, RideStatus.NEGOTIATING)
    val tier: VehicleTier get() = safeEnum(vehicleTier, VehicleTier.ECONOMY)
    val payment: PaymentMethod get() = safeEnum(paymentMethod, PaymentMethod.CASH)
    val hasDriverLocation: Boolean get() = driverLat != 0.0 || driverLng != 0.0
    val isActive: Boolean
        get() = rideStatus in setOf(
            RideStatus.NEGOTIATING,
            RideStatus.EN_ROUTE_PICKUP,
            RideStatus.ARRIVED_PICKUP,
            RideStatus.IN_TRIP
        )
}

@Keep
@IgnoreExtraProperties
data class DriverOffer(
    @DocumentId val id: String = "",
    val rideId: String = "",
    val passengerId: String = "",
    val driverId: String = "",
    val driverName: String = "",
    val driverVehicle: String = "",
    val driverPlate: String = "",
    val driverRating: Double = 4.8,
    val driverTrips: Long = 0L,
    val offeredPrice: Double = 0.0,
    val etaMinutes: Long = 4L,
    val distanceToPickupKm: Double = 1.0,
    val driverLat: Double = 30.049,
    val driverLng: Double = 31.241,
    val status: String = OfferStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val previewLocalOnly: Boolean = false,
    val avatarIndex: Int = 0
) {
    val offerStatus: OfferStatus get() = safeEnum(status, OfferStatus.PENDING)
}
