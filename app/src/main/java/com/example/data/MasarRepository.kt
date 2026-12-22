package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class MasarRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    // --- User Profile ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        if (uid != userId) return@flow
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val fe = error.unwrapFirestoreError()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(userId: String, displayName: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val ref = db.collection("users").document(uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val cleanName = displayName.trim().ifBlank { "مستخدم مسار" }.take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "preferredMode" to UserMode.PASSENGER.name,
                    "rating" to 4.9,
                    "totalTrips" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        userId: String,
        displayName: String,
        phone: String?,
        mode: UserMode,
        vehicleModel: String?,
        vehiclePlate: String?
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val updates = mutableMapOf<String, Any>(
                "displayName" to displayName.trim().ifBlank { "مستخدم مسار" }.take(80),
                "preferredMode" to mode.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!phone.isNullOrBlank()) updates["phone"] = phone.trim().take(32)
            if (!vehicleModel.isNullOrBlank()) updates["vehicleModel"] = vehicleModel.trim().take(80)
            if (!vehiclePlate.isNullOrBlank()) updates["vehiclePlate"] = vehiclePlate.trim().take(30)
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Saved Places ---

    fun observeSavedPlaces(userId: String): Flow<List<SavedPlace>> = flow {
        val uid = requireUserId()
        if (uid != userId) return@flow
        val path = "users/$uid/saved_places"
        emitAll(
            db.collection("users").document(uid).collection("saved_places")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SavedPlace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fe = error.unwrapFirestoreError()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addSavedPlace(
        userId: String,
        label: String,
        address: String,
        location: GeoLocation,
        category: PlaceCategory
    ): Result<Unit> {
        val path = "users/$userId/saved_places"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val ref = db.collection("users").document(uid).collection("saved_places").document()
            val payload = mapOf(
                "label" to label.trim().ifBlank { category.labelAr }.take(60),
                "address" to address.trim().ifBlank { location.name }.take(200),
                "lat" to location.lat.coerceIn(-90.0, 90.0),
                "lng" to location.lng.coerceIn(-180.0, 180.0),
                "category" to category.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSavedPlace(userId: String, placeId: String): Result<Unit> {
        val path = "users/$userId/saved_places/$placeId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            require(placeId.isNotBlank())
            db.collection("users").document(uid).collection("saved_places").document(placeId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Rides ---

    fun observePassengerRides(userId: String): Flow<List<Ride>> = flow {
        val uid = requireUserId()
        if (uid != userId) return@flow
        val path = "rides"
        emitAll(
            db.collection("rides")
                .whereEqualTo("passengerId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Ride::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fe = error.unwrapFirestoreError()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeDriverActiveRides(userId: String): Flow<List<Ride>> = flow {
        val uid = requireUserId()
        if (uid != userId) return@flow
        val path = "rides"
        emitAll(
            db.collection("rides")
                .whereEqualTo("driverId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Ride::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fe = error.unwrapFirestoreError()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeOpenRides(): Flow<List<Ride>> = flow {
        val uid = requireUserId()
        val path = "rides"
        emitAll(
            db.collection("rides")
                .whereEqualTo("status", RideStatus.NEGOTIATING.name)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Ride::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fe = error.unwrapFirestoreError()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeOffersForRide(rideId: String, passengerId: String): Flow<List<DriverOffer>> = flow {
        val uid = requireUserId()
        val path = "rides/$rideId/offers"
        emitAll(
            db.collection("rides").document(rideId).collection("offers")
                .whereEqualTo("passengerId", passengerId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(DriverOffer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.offerStatus == OfferStatus.PENDING }
                        .sortedBy { it.offeredPrice }
                }
                .catch { error ->
                    val fe = error.unwrapFirestoreError()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createRide(
        passengerId: String,
        passengerName: String,
        pickup: GeoLocation,
        dropoff: GeoLocation,
        tier: VehicleTier,
        paymentMethod: PaymentMethod,
        offeredFare: Double,
        distanceKm: Double,
        estimatedMinutes: Int,
        notes: String
    ): Result<String> {
        var docPath = "rides"
        return try {
            val uid = requireUserId()
            check(uid == passengerId) { "Signed-in user mismatch" }
            val ref = db.collection("rides").document()
            docPath = ref.path
            val payload = mutableMapOf<String, Any>(
                "passengerId" to uid,
                "passengerName" to passengerName.trim().ifBlank { "راكب مسار" }.take(80),
                "pickupName" to pickup.name.trim().ifBlank { "نقطة الانطلاق" }.take(160),
                "pickupLat" to pickup.lat.coerceIn(-90.0, 90.0),
                "pickupLng" to pickup.lng.coerceIn(-180.0, 180.0),
                "dropoffName" to dropoff.name.trim().ifBlank { "الوجهة" }.take(160),
                "dropoffLat" to dropoff.lat.coerceIn(-90.0, 90.0),
                "dropoffLng" to dropoff.lng.coerceIn(-180.0, 180.0),
                "vehicleTier" to tier.name,
                "paymentMethod" to paymentMethod.name,
                "offeredFare" to offeredFare.coerceIn(5.0, 10000.0),
                "agreedFare" to 0.0,
                "distanceKm" to distanceKm.coerceIn(0.0, 500.0),
                "estimatedMinutes" to estimatedMinutes.coerceIn(1, 600),
                "status" to RideStatus.NEGOTIATING.name,
                "previewMode" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (notes.isNotBlank()) {
                payload["notes"] = notes.trim().take(200)
            }
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateOfferedFare(rideId: String, newFare: Double): Result<Unit> {
        val path = "rides/$rideId"
        return try {
            requireUserId()
            require(rideId.isNotBlank())
            db.collection("rides").document(rideId).update(
                mapOf(
                    "offeredFare" to newFare.coerceIn(5.0, 10000.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun acceptOffer(rideId: String, offer: DriverOffer): Result<Unit> {
        val path = "rides/$rideId"
        return try {
            requireUserId()
            require(rideId.isNotBlank())
            val rideRef = db.collection("rides").document(rideId)
            rideRef.update(
                mapOf(
                    "status" to RideStatus.EN_ROUTE_PICKUP.name,
                    "agreedFare" to offer.offeredPrice.coerceIn(5.0, 10000.0),
                    "previewMode" to offer.previewLocalOnly,
                    "driverId" to offer.driverId,
                    "driverName" to offer.driverName.take(80),
                    "driverVehicle" to offer.driverVehicle.take(100),
                    "driverPlate" to offer.driverPlate.take(30),
                    "driverRating" to offer.driverRating.coerceIn(0.0, 5.0),
                    "driverLat" to offer.driverLat.coerceIn(-90.0, 90.0),
                    "driverLng" to offer.driverLng.coerceIn(-180.0, 180.0),
                    "driverBearing" to 0.0,
                    "driverSpeedKmh" to 0.0,
                    "remainingDistanceKm" to offer.distanceToPickupKm.coerceIn(0.0, 500.0),
                    "remainingEtaMin" to offer.etaMinutes.toInt().coerceIn(0, 600),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (!offer.previewLocalOnly && offer.id.isNotBlank()) {
                runCatching {
                    rideRef.collection("offers").document(offer.id).update(
                        mapOf(
                            "status" to OfferStatus.ACCEPTED.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun driverAcceptRideDirectly(
        ride: Ride,
        driverProfile: UserProfile,
        driverLocation: GeoLocation
    ): Result<Unit> {
        val path = "rides/${ride.id}"
        return try {
            val uid = requireUserId()
            val dist = RoutingService.haversineKm(
                driverLocation.lat, driverLocation.lng,
                ride.pickupLat, ride.pickupLng
            )
            val eta = (dist / 0.45).toInt().coerceIn(1, 120)
            db.collection("rides").document(ride.id).update(
                mapOf(
                    "status" to RideStatus.EN_ROUTE_PICKUP.name,
                    "agreedFare" to ride.offeredFare,
                    "previewMode" to false,
                    "driverId" to uid,
                    "driverName" to driverProfile.displayName.ifBlank { "كابتن مسار" }.take(80),
                    "driverVehicle" to driverProfile.vehicleModel.ifBlank { "سيدان حديثة" }.take(100),
                    "driverPlate" to driverProfile.vehiclePlate.ifBlank { "م س ر 1024" }.take(30),
                    "driverRating" to driverProfile.rating.coerceIn(0.0, 5.0),
                    "driverLat" to driverLocation.lat.coerceIn(-90.0, 90.0),
                    "driverLng" to driverLocation.lng.coerceIn(-180.0, 180.0),
                    "driverBearing" to RoutingService.calculateBearingDegrees(
                        driverLocation,
                        GeoLocation(ride.pickupLat, ride.pickupLng)
                    ),
                    "driverSpeedKmh" to 0.0,
                    "remainingDistanceKm" to ((dist * 10.0).toInt() / 10.0).coerceIn(0.0, 500.0),
                    "remainingEtaMin" to eta,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitDriverOffer(
        ride: Ride,
        driverProfile: UserProfile,
        offeredPrice: Double,
        driverLocation: GeoLocation
    ): Result<Unit> {
        var path = "rides/${ride.id}/offers"
        return try {
            val uid = requireUserId()
            require(ride.passengerId != uid) { "لا يمكنك تقديم عرض على رحلتك الخاصة" }
            val ref = db.collection("rides").document(ride.id).collection("offers").document()
            path = ref.path
            val dist = RoutingService.haversineKm(
                driverLocation.lat, driverLocation.lng,
                ride.pickupLat, ride.pickupLng
            )
            val eta = (dist / 0.45).toInt().coerceIn(1, 120)
            val payload = mapOf(
                "rideId" to ride.id,
                "passengerId" to ride.passengerId,
                "driverId" to uid,
                "driverName" to driverProfile.displayName.ifBlank { "كابتن مسار" }.take(80),
                "driverVehicle" to driverProfile.vehicleModel.ifBlank { "سيدان حديثة" }.take(100),
                "driverPlate" to driverProfile.vehiclePlate.ifBlank { "م س ر 1024" }.take(30),
                "driverRating" to driverProfile.rating.coerceIn(0.0, 5.0),
                "driverTrips" to driverProfile.totalTrips.coerceAtLeast(0L),
                "offeredPrice" to offeredPrice.coerceIn(5.0, 10000.0),
                "etaMinutes" to eta,
                "distanceToPickupKm" to ((dist * 10.0).toInt() / 10.0).coerceIn(0.0, 100.0),
                "driverLat" to driverLocation.lat.coerceIn(-90.0, 90.0),
                "driverLng" to driverLocation.lng.coerceIn(-180.0, 180.0),
                "status" to OfferStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateLiveTelemetry(
        rideId: String,
        status: RideStatus,
        lat: Double,
        lng: Double,
        bearing: Double,
        speedKmh: Double,
        remainingDistanceKm: Double,
        remainingEtaMin: Int
    ): Result<Unit> {
        val path = "rides/$rideId"
        return try {
            requireUserId()
            require(rideId.isNotBlank())
            db.collection("rides").document(rideId).update(
                mapOf(
                    "status" to status.name,
                    "driverLat" to lat.coerceIn(-90.0, 90.0),
                    "driverLng" to lng.coerceIn(-180.0, 180.0),
                    "driverBearing" to ((bearing % 360.0) + 360.0) % 360.0,
                    "driverSpeedKmh" to speedKmh.coerceIn(0.0, 250.0),
                    "remainingDistanceKm" to remainingDistanceKm.coerceIn(0.0, 500.0),
                    "remainingEtaMin" to remainingEtaMin.coerceIn(0, 600),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelRide(rideId: String): Result<Unit> {
        val path = "rides/$rideId"
        return try {
            requireUserId()
            require(rideId.isNotBlank())
            db.collection("rides").document(rideId).update(
                mapOf(
                    "status" to RideStatus.CANCELLED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun rateCompletedRide(rideId: String, rating: Int, note: String): Result<Unit> {
        val path = "rides/$rideId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "passengerRating" to rating.coerceIn(1, 5),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (note.isNotBlank()) {
                updates["passengerNote"] = note.trim().take(200)
            }
            db.collection("rides").document(rideId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}

fun Throwable.unwrapFirestoreError(): FirebaseFirestoreException? =
    generateSequence(this) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
