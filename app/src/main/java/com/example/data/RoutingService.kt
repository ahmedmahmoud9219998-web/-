package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

object RoutingService {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    /**
     * Fetches accurate road-aligned polyline coordinates, distance, and ETA from OSRM.
     * Falls back to smooth interpolated waypoints if offline or rate-limited.
     */
    suspend fun fetchRoute(origin: GeoLocation, destination: GeoLocation): RouteResult =
        withContext(Dispatchers.IO) {
            try {
                val url =
                    "https://router.project-osrm.org/route/v1/driving/" +
                        "${origin.lng},${origin.lat};${destination.lng},${destination.lat}" +
                        "?overview=full&geometries=geojson"
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "MasarRideApp/1.0 (Android)")
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext fallbackRoute(origin, destination)
                    }
                    val body = response.body?.string() ?: return@withContext fallbackRoute(origin, destination)
                    val json = JSONObject(body)
                    val routes = json.optJSONArray("routes")
                    if (routes == null || routes.length() == 0) {
                        return@withContext fallbackRoute(origin, destination)
                    }
                    val first = routes.getJSONObject(0)
                    val distanceMeters = first.optDouble("distance", 0.0)
                    val durationSeconds = first.optDouble("duration", 0.0)
                    val coords = first.getJSONObject("geometry").getJSONArray("coordinates")
                    val points = ArrayList<GeoLocation>(coords.length())
                    for (i in 0 until coords.length()) {
                        val pair = coords.getJSONArray(i)
                        points.add(GeoLocation(lat = pair.getDouble(1), lng = pair.getDouble(0)))
                    }
                    if (points.size < 2) {
                        return@withContext fallbackRoute(origin, destination)
                    }
                    RouteResult(
                        points = points,
                        distanceKm = round((distanceMeters / 1000.0) * 10.0) / 10.0,
                        durationMinutes = max(1, (durationSeconds / 60.0).toInt()),
                        roadMatched = true
                    )
                }
            } catch (_: Exception) {
                fallbackRoute(origin, destination)
            }
        }

    /**
     * Searches real street addresses & places via OpenStreetMap Nominatim (Arabic preferred).
     */
    suspend fun searchPlaces(query: String, biasLat: Double, biasLng: Double): List<GeoLocation> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.length < 2) return@withContext emptyList()
            try {
                val encoded = URLEncoder.encode(trimmed, "UTF-8")
                val minLng = biasLng - 0.5
                val maxLng = biasLng + 0.5
                val minLat = biasLat - 0.4
                val maxLat = biasLat + 0.4
                val url =
                    "https://nominatim.openstreetmap.org/search?format=json&limit=6" +
                        "&accept-language=ar&q=$encoded" +
                        "&viewbox=$minLng,$maxLat,$maxLng,$minLat"
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "MasarRideApp/1.0 (Android)")
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext emptyList()
                    val body = response.body?.string() ?: return@withContext emptyList()
                    val arr = JSONArray(body)
                    val results = mutableListOf<GeoLocation>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val lat = obj.optString("lat").toDoubleOrNull() ?: continue
                        val lng = obj.optString("lon").toDoubleOrNull() ?: continue
                        val display = obj.optString("display_name")
                            .split(",")
                            .take(3)
                            .joinToString("، ")
                            .trim()
                        if (display.isNotBlank()) {
                            results.add(GeoLocation(lat, lng, display))
                        }
                    }
                    results
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

    fun fallbackRoute(origin: GeoLocation, destination: GeoLocation): RouteResult {
        val steps = 28
        val midLat = (origin.lat + destination.lat) / 2.0
        val midLng = (origin.lng + destination.lng) / 2.0
        val dLat = destination.lat - origin.lat
        val dLng = destination.lng - origin.lng
        // Subtle road-like curve offset perpendicular to straight vector
        val ctrlLat = midLat + (-dLng * 0.14)
        val ctrlLng = midLng + (dLat * 0.14)
        val pts = (0..steps).map { i ->
            val t = i.toDouble() / steps
            val inv = 1.0 - t
            val lat = inv * inv * origin.lat + 2 * inv * t * ctrlLat + t * t * destination.lat
            val lng = inv * inv * origin.lng + 2 * inv * t * ctrlLng + t * t * destination.lng
            GeoLocation(lat, lng)
        }
        val straightKm = haversineKm(origin.lat, origin.lng, destination.lat, destination.lng)
        val roadEstKm = round((straightKm * 1.28) * 10.0) / 10.0
        val etaMin = max(1, (roadEstKm / 0.48).toInt())
        return RouteResult(
            points = pts,
            distanceKm = roadEstKm,
            durationMinutes = etaMin,
            roadMatched = false
        )
    }

    fun haversineKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6371.0
        val dLat = (lat2 - lat1) * PI / 180.0
        val dLng = (lng2 - lng1) * PI / 180.0
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(lat1 * PI / 180.0) * cos(lat2 * PI / 180.0) *
            sin(dLng / 2) * sin(dLng / 2)
        return 2 * r * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }

    fun calculateBearingDegrees(from: GeoLocation, to: GeoLocation): Double {
        val lat1 = from.lat * PI / 180.0
        val lat2 = to.lat * PI / 180.0
        val dLng = (to.lng - from.lng) * PI / 180.0
        val y = sin(dLng) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLng)
        val deg = atan2(y, x) * 180.0 / PI
        return (deg + 360.0) % 360.0
    }

    fun polylineDistanceKm(points: List<GeoLocation>, startIndex: Int = 0): Double {
        if (points.size < 2 || startIndex >= points.lastIndex) return 0.0
        var total = 0.0
        for (i in startIndex.coerceAtLeast(0) until points.lastIndex) {
            total += haversineKm(points[i].lat, points[i].lng, points[i + 1].lat, points[i + 1].lng)
        }
        return round(total * 10.0) / 10.0
    }

    /**
     * Resamples a polyline to evenly spaced points for buttery-smooth vehicle animation along roads.
     */
    fun resamplePolyline(points: List<GeoLocation>, targetPoints: Int = 45): List<GeoLocation> {
        if (points.size <= 2) return points
        val cumDist = DoubleArray(points.size)
        for (i in 1 until points.size) {
            cumDist[i] = cumDist[i - 1] + haversineKm(
                points[i - 1].lat, points[i - 1].lng,
                points[i].lat, points[i].lng
            )
        }
        val total = cumDist.last()
        if (total <= 0.001) return listOf(points.first(), points.last())
        val step = total / targetPoints.coerceAtLeast(8)
        val result = mutableListOf(points.first())
        var seg = 0
        var d = step
        while (d < total) {
            while (seg < cumDist.lastIndex - 1 && cumDist[seg + 1] < d) seg++
            val segLen = (cumDist[seg + 1] - cumDist[seg]).coerceAtLeast(1e-9)
            val t = ((d - cumDist[seg]) / segLen).coerceIn(0.0, 1.0)
            val a = points[seg]
            val b = points[seg + 1]
            result.add(
                GeoLocation(
                    lat = a.lat + (b.lat - a.lat) * t,
                    lng = a.lng + (b.lng - a.lng) * t
                )
            )
            d += step
        }
        result.add(points.last())
        return result
    }
}
