package com.example.data

import kotlin.math.round

object CityPlaces {
    val defaultCenter = GeoLocation(
        lat = 30.0444,
        lng = 31.2357,
        name = "ميدان التحرير، القاهرة"
    )

    val popularPlaces: List<GeoLocation> = listOf(
        GeoLocation(30.0444, 31.2357, "ميدان التحرير، وسط البلد"),
        GeoLocation(30.0729, 31.3452, "سيتي ستارز، مدينة نصر"),
        GeoLocation(30.0561, 31.2001, "المهندسين، جامعة الدول"),
        GeoLocation(29.9602, 31.2569, "المعادي، شارع 9"),
        GeoLocation(30.0626, 31.2197, "الزمالك، شارع 26 يوليو"),
        GeoLocation(30.1125, 31.3999, "مطار القاهرة الدولي - مبنى 3"),
        GeoLocation(30.0258, 31.4913, "التجمع الخامس، شارع التسعين"),
        GeoLocation(30.0131, 31.2089, "ميدان الجيزة")
    )

    fun calculateSuggestedFare(distanceKm: Double, tier: VehicleTier): Double {
        val raw = tier.baseFare + (distanceKm.coerceAtLeast(1.0) * tier.perKmRate)
        return (round(raw / 5.0) * 5.0).coerceAtLeast(25.0)
    }

    /**
     * Generates clearly labeled preview driver offers relative to the pickup point
     * so a passenger testing on a single device can compare bids and preview live road tracking.
     */
    fun generatePreviewOffers(
        rideId: String,
        passengerId: String,
        pickup: GeoLocation,
        passengerOffer: Double,
        tier: VehicleTier
    ): List<DriverOffer> {
        val carModels = when (tier) {
            VehicleTier.ECONOMY -> listOf(
                Triple("هيونداي إلنترا أبيض", "ق ب ج 4821", 10.0),
                Triple("نيسان صني فضي", "م ن ر 7192", 0.0),
                Triple("كيا سيراتو رمادي", "س ط ع 3054", 15.0)
            )
            VehicleTier.COMFORT -> listOf(
                Triple("تويوتا كورولا 2024", "أ ب د 9240", 10.0),
                Triple("سكودا أوكتافيا أسود", "هـ و ي 5518", 20.0),
                Triple("هيونداي توسان أبيض", "ط ظ ك 1126", 5.0)
            )
            VehicleTier.XL -> listOf(
                Triple("ميتسوبيشي إكسباندر", "ل م ن 6432", 15.0),
                Triple("كيا كارنيفال فضي", "ر ز س 8810", 25.0),
                Triple("سوزوكي إرتيجا أبيض", "د ذ ر 4401", 0.0)
            )
            VehicleTier.MOTO -> listOf(
                Triple("دراجة هوجان 200", "ن ك 482", 0.0),
                Triple("دراجة بينيلي VLR", "س ب 913", 5.0),
                Triple("دراجة دايون 6", "ق د 205", 0.0)
            )
        }

        val names = listOf("كريم محمود", "طارق حسن", "يوسف عبد الله")
        val ratings = listOf(4.9, 4.8, 4.7)
        val trips = listOf(1420L, 980L, 645L)
        val offsets = listOf(
            Pair(0.0115, 0.0108),
            Pair(-0.0095, 0.0135),
            Pair(0.0145, -0.0112)
        )

        return (0..2).map { idx ->
            val (latOff, lngOff) = offsets[idx]
            val driverLat = pickup.lat + latOff
            val driverLng = pickup.lng + lngOff
            val dist = RoutingService.haversineKm(driverLat, driverLng, pickup.lat, pickup.lng)
            val eta = ((dist / 0.42).toLong()).coerceIn(2L, 12L)
            val (vehicle, plate, delta) = carModels[idx]
            val price = (round((passengerOffer + delta) / 5.0) * 5.0).coerceAtLeast(25.0)
            DriverOffer(
                id = "preview_offer_${idx + 1}",
                rideId = rideId,
                passengerId = passengerId,
                driverId = "preview_driver_${idx + 1}",
                driverName = names[idx],
                driverVehicle = vehicle,
                driverPlate = plate,
                driverRating = ratings[idx],
                driverTrips = trips[idx],
                offeredPrice = price,
                etaMinutes = eta,
                distanceToPickupKm = round(dist * 10.0) / 10.0,
                driverLat = driverLat,
                driverLng = driverLng,
                status = OfferStatus.PENDING.name,
                previewLocalOnly = true,
                avatarIndex = idx % 2
            )
        }
    }
}
