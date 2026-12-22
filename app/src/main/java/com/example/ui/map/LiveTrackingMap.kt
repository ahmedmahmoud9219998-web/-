package com.example.ui.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.DriverOffer
import com.example.data.GeoLocation
import com.example.data.RideStatus
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import kotlin.math.max
import kotlin.math.min

private val CartoVoyagerTiles = XYTileSource(
    "CartoVoyager",
    0, 19, 256, ".png",
    arrayOf(
        "https://a.basemaps.cartocdn.com/rastertiles/voyager/",
        "https://b.basemaps.cartocdn.com/rastertiles/voyager/",
        "https://c.basemaps.cartocdn.com/rastertiles/voyager/"
    ),
    "© OpenStreetMap contributors © CARTO"
)

data class MapTrackingState(
    val pickup: GeoLocation,
    val dropoff: GeoLocation?,
    val tripRoute: List<GeoLocation> = emptyList(),
    val driverToPickupRoute: List<GeoLocation> = emptyList(),
    val activeRemainingRoute: List<GeoLocation> = emptyList(),
    val completedTrailRoute: List<GeoLocation> = emptyList(),
    val driverLocation: GeoLocation? = null,
    val driverBearing: Float = 0f,
    val nearbyOffers: List<DriverOffer> = emptyList(),
    val rideStatus: RideStatus? = null,
    val fitBoundsTrigger: Int = 0,
    val focusPoint: GeoLocation? = null,
    val focusTrigger: Int = 0,
    val tapToSelectEnabled: Boolean = false
)

@Composable
fun LiveTrackingMap(
    state: MapTrackingState,
    onMapTapped: ((GeoLocation) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val pickupIcon = remember(context) { createPinDrawable(context, AndroidColor.parseColor("#A8F036"), AndroidColor.parseColor("#0B1220"), isPickup = true) }
    val dropoffIcon = remember(context) { createPinDrawable(context, AndroidColor.parseColor("#E11D48"), AndroidColor.WHITE, isPickup = false) }
    val driverCarIcon = remember(context) { createDriverCarDrawable(context) }
    val nearbyCarIcon = remember(context) { createMiniCarDrawable(context) }

    val mapView = remember(context) {
        MapView(context).apply {
            setTileSource(CartoVoyagerTiles)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = 5.0
            maxZoomLevel = 19.5
            isTilesScaledToDpi = true
            controller.setZoom(14.5)
            controller.setCenter(GeoPoint(state.pickup.lat, state.pickup.lng))
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    // Re-center / fit bounding box when route or trigger changes
    LaunchedEffect(state.fitBoundsTrigger) {
        if (state.fitBoundsTrigger > 0) {
            val allPts = buildList {
                add(state.pickup)
                state.dropoff?.let { add(it) }
                state.driverLocation?.let { add(it) }
                addAll(state.activeRemainingRoute)
                if (state.rideStatus == null || state.rideStatus == RideStatus.NEGOTIATING) {
                    addAll(state.tripRoute)
                }
            }
            if (allPts.size >= 2) {
                fitBoundingBox(mapView, allPts)
            } else {
                mapView.controller.animateTo(GeoPoint(state.pickup.lat, state.pickup.lng), 15.0, 450L)
            }
        }
    }

    LaunchedEffect(state.focusTrigger) {
        val target = state.focusPoint
        if (state.focusTrigger > 0 && target != null) {
            mapView.controller.animateTo(GeoPoint(target.lat, target.lng), 16.0, 420L)
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier,
        update = { mv ->
            mv.overlays.clear()

            // Optional tap-to-pick location overlay
            if (state.tapToSelectEnabled && onMapTapped != null) {
                val receiver = object : MapEventsReceiver {
                    override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                        p ?: return false
                        onMapTapped(
                            GeoLocation(
                                lat = p.latitude,
                                lng = p.longitude,
                                name = "موقع محدد على الخريطة"
                            )
                        )
                        return true
                    }

                    override fun longPressHelper(p: GeoPoint?): Boolean = singleTapConfirmedHelper(p)
                }
                mv.overlays.add(MapEventsOverlay(receiver))
            }

            // 1. Completed path trail (muted gray)
            if (state.completedTrailRoute.size >= 2) {
                val trail = Polyline(mv).apply {
                    setPoints(state.completedTrailRoute.map { GeoPoint(it.lat, it.lng) })
                    outlinePaint.color = AndroidColor.parseColor("#94A3B8")
                    outlinePaint.strokeWidth = 10f
                    outlinePaint.strokeCap = Paint.Cap.ROUND
                    outlinePaint.strokeJoin = Paint.Join.ROUND
                    outlinePaint.isAntiAlias = true
                }
                mv.overlays.add(trail)
            }

            // 2. Preview trip route (booking / negotiating / heading to pickup dashed preview)
            when (state.rideStatus) {
                null, RideStatus.NEGOTIATING -> {
                    if (state.tripRoute.size >= 2) {
                        val casing = Polyline(mv).apply {
                            setPoints(state.tripRoute.map { GeoPoint(it.lat, it.lng) })
                            outlinePaint.color = AndroidColor.parseColor("#A8F036")
                            outlinePaint.strokeWidth = 18f
                            outlinePaint.strokeCap = Paint.Cap.ROUND
                            outlinePaint.strokeJoin = Paint.Join.ROUND
                            outlinePaint.alpha = 115
                            outlinePaint.isAntiAlias = true
                        }
                        val line = Polyline(mv).apply {
                            setPoints(state.tripRoute.map { GeoPoint(it.lat, it.lng) })
                            outlinePaint.color = AndroidColor.parseColor("#0B1220")
                            outlinePaint.strokeWidth = 10f
                            outlinePaint.strokeCap = Paint.Cap.ROUND
                            outlinePaint.strokeJoin = Paint.Join.ROUND
                            outlinePaint.isAntiAlias = true
                        }
                        mv.overlays.add(casing)
                        mv.overlays.add(line)
                    }
                }
                RideStatus.EN_ROUTE_PICKUP, RideStatus.ARRIVED_PICKUP -> {
                    // Show upcoming trip route dashed from pickup -> dropoff
                    if (state.tripRoute.size >= 2) {
                        val preview = Polyline(mv).apply {
                            setPoints(state.tripRoute.map { GeoPoint(it.lat, it.lng) })
                            outlinePaint.color = AndroidColor.parseColor("#64748B")
                            outlinePaint.strokeWidth = 8f
                            outlinePaint.pathEffect = DashPathEffect(floatArrayOf(22f, 16f), 0f)
                            outlinePaint.strokeCap = Paint.Cap.ROUND
                            outlinePaint.isAntiAlias = true
                        }
                        mv.overlays.add(preview)
                    }
                    // Highlight live route: Driver -> Pickup (electric emerald)
                    val approachPts = if (state.activeRemainingRoute.size >= 2) {
                        state.activeRemainingRoute
                    } else {
                        state.driverToPickupRoute
                    }
                    if (approachPts.size >= 2) {
                        val glow = Polyline(mv).apply {
                            setPoints(approachPts.map { GeoPoint(it.lat, it.lng) })
                            outlinePaint.color = AndroidColor.parseColor("#10B981")
                            outlinePaint.strokeWidth = 22f
                            outlinePaint.alpha = 70
                            outlinePaint.strokeCap = Paint.Cap.ROUND
                            outlinePaint.strokeJoin = Paint.Join.ROUND
                            outlinePaint.isAntiAlias = true
                        }
                        val approach = Polyline(mv).apply {
                            setPoints(approachPts.map { GeoPoint(it.lat, it.lng) })
                            outlinePaint.color = AndroidColor.parseColor("#059669")
                            outlinePaint.strokeWidth = 12f
                            outlinePaint.strokeCap = Paint.Cap.ROUND
                            outlinePaint.strokeJoin = Paint.Join.ROUND
                            outlinePaint.isAntiAlias = true
                        }
                        mv.overlays.add(glow)
                        mv.overlays.add(approach)
                    }
                }
                RideStatus.IN_TRIP -> {
                    val activePts = if (state.activeRemainingRoute.size >= 2) {
                        state.activeRemainingRoute
                    } else {
                        state.tripRoute
                    }
                    if (activePts.size >= 2) {
                        val glow = Polyline(mv).apply {
                            setPoints(activePts.map { GeoPoint(it.lat, it.lng) })
                            outlinePaint.color = AndroidColor.parseColor("#2563EB")
                            outlinePaint.strokeWidth = 22f
                            outlinePaint.alpha = 65
                            outlinePaint.strokeCap = Paint.Cap.ROUND
                            outlinePaint.strokeJoin = Paint.Join.ROUND
                            outlinePaint.isAntiAlias = true
                        }
                        val main = Polyline(mv).apply {
                            setPoints(activePts.map { GeoPoint(it.lat, it.lng) })
                            outlinePaint.color = AndroidColor.parseColor("#1D4ED8")
                            outlinePaint.strokeWidth = 12f
                            outlinePaint.strokeCap = Paint.Cap.ROUND
                            outlinePaint.strokeJoin = Paint.Join.ROUND
                            outlinePaint.isAntiAlias = true
                        }
                        mv.overlays.add(glow)
                        mv.overlays.add(main)
                    }
                }
                RideStatus.COMPLETED, RideStatus.CANCELLED -> {
                    if (state.tripRoute.size >= 2) {
                        val done = Polyline(mv).apply {
                            setPoints(state.tripRoute.map { GeoPoint(it.lat, it.lng) })
                            outlinePaint.color = AndroidColor.parseColor("#10B981")
                            outlinePaint.strokeWidth = 10f
                            outlinePaint.strokeCap = Paint.Cap.ROUND
                            outlinePaint.isAntiAlias = true
                        }
                        mv.overlays.add(done)
                    }
                }
            }

            // 3. Nearby bidding drivers markers (during negotiation)
            if (state.rideStatus == RideStatus.NEGOTIATING) {
                state.nearbyOffers.forEach { offer ->
                    val m = Marker(mv).apply {
                        position = GeoPoint(offer.driverLat, offer.driverLng)
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        icon = nearbyCarIcon
                        title = "${offer.driverName} • ${offer.offeredPrice.toInt()} ج.م"
                    }
                    mv.overlays.add(m)
                }
            }

            // 4. Pickup pin marker
            val pickupMarker = Marker(mv).apply {
                position = GeoPoint(state.pickup.lat, state.pickup.lng)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                icon = pickupIcon
                title = "الانطلاق: ${state.pickup.name}"
            }
            mv.overlays.add(pickupMarker)

            // 5. Drop-off pin marker
            state.dropoff?.let { dest ->
                val dropMarker = Marker(mv).apply {
                    position = GeoPoint(dest.lat, dest.lng)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    icon = dropoffIcon
                    title = "الوصول: ${dest.name}"
                }
                mv.overlays.add(dropMarker)
            }

            // 6. Live rotating driver car marker
            state.driverLocation?.let { driverPos ->
                val carMarker = Marker(mv).apply {
                    position = GeoPoint(driverPos.lat, driverPos.lng)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    rotation = -state.driverBearing
                    icon = driverCarIcon
                    title = "موقع السائق المباشر"
                }
                mv.overlays.add(carMarker)
            }

            mv.invalidate()
        }
    )
}

private fun fitBoundingBox(mapView: MapView, points: List<GeoLocation>) {
    var minLat = Double.MAX_VALUE
    var maxLat = -Double.MAX_VALUE
    var minLng = Double.MAX_VALUE
    var maxLng = -Double.MAX_VALUE
    points.forEach {
        minLat = min(minLat, it.lat)
        maxLat = max(maxLat, it.lat)
        minLng = min(minLng, it.lng)
        maxLng = max(maxLng, it.lng)
    }
    val latPad = ((maxLat - minLat) * 0.25).coerceAtLeast(0.006)
    val lngPad = ((maxLng - minLng) * 0.25).coerceAtLeast(0.006)
    // Add extra bottom padding for floating bottom sheets
    val box = BoundingBox(
        maxLat + latPad,
        maxLng + lngPad,
        minLat - latPad * 2.1,
        minLng - lngPad
    )
    runCatching {
        mapView.zoomToBoundingBox(box, true, 90)
    }
}

private fun createPinDrawable(
    context: Context,
    fillHex: Int,
    centerHex: Int,
    isPickup: Boolean
): Drawable {
    val size = (if (isPickup) 52 else 48)
    val density = context.resources.displayMetrics.density
    val px = (size * density * 0.72f).toInt().coerceAtLeast(48)
    val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = px / 2f
    val cy = px / 2f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    // Outer translucent halo
    paint.color = fillHex
    paint.alpha = 70
    canvas.drawCircle(cx, cy, cx * 0.92f, paint)

    // Main border ring
    paint.alpha = 255
    paint.color = AndroidColor.WHITE
    canvas.drawCircle(cx, cy, cx * 0.60f, paint)

    // Colored core
    paint.color = fillHex
    canvas.drawCircle(cx, cy, cx * 0.48f, paint)

    // Inner dot / square
    paint.color = centerHex
    if (isPickup) {
        canvas.drawCircle(cx, cy, cx * 0.19f, paint)
    } else {
        val r = cx * 0.17f
        canvas.drawRoundRect(RectF(cx - r, cy - r, cx + r, cy + r), 4f, 4f, paint)
    }
    return BitmapDrawable(context.resources, bmp)
}

private fun createDriverCarDrawable(context: Context): Drawable {
    val density = context.resources.displayMetrics.density
    val px = (58 * density * 0.85f).toInt().coerceAtLeast(72)
    val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = px / 2f
    val cy = px / 2f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    // Subtle radar pulse halo
    paint.color = AndroidColor.parseColor("#A8F036")
    paint.alpha = 75
    canvas.drawCircle(cx, cy, cx * 0.90f, paint)

    // White elevated disk
    paint.alpha = 255
    paint.color = AndroidColor.WHITE
    canvas.drawCircle(cx, cy, cx * 0.66f, paint)

    // Direction arrow nose on top (bearing 0 = north)
    val arrow = Path().apply {
        moveTo(cx, cy - cx * 0.56f)
        lineTo(cx - cx * 0.18f, cy - cx * 0.34f)
        lineTo(cx + cx * 0.18f, cy - cx * 0.34f)
        close()
    }
    paint.color = AndroidColor.parseColor("#0B1220")
    canvas.drawPath(arrow, paint)

    // Top-down car body silhouette
    val bodyW = cx * 0.34f
    val bodyH = cx * 0.48f
    paint.color = AndroidColor.parseColor("#0B1220")
    canvas.drawRoundRect(
        RectF(cx - bodyW, cy - bodyH * 0.72f, cx + bodyW, cy + bodyH * 0.88f),
        bodyW * 0.48f,
        bodyW * 0.48f,
        paint
    )

    // Lime windshield highlight
    paint.color = AndroidColor.parseColor("#A8F036")
    canvas.drawRoundRect(
        RectF(cx - bodyW * 0.72f, cy - bodyH * 0.38f, cx + bodyW * 0.72f, cy - bodyH * 0.02f),
        6f, 6f, paint
    )

    // Roof panel
    paint.color = AndroidColor.parseColor("#1E293B")
    canvas.drawRoundRect(
        RectF(cx - bodyW * 0.68f, cy - bodyH * 0.02f, cx + bodyW * 0.68f, cy + bodyH * 0.46f),
        6f, 6f, paint
    )

    return BitmapDrawable(context.resources, bmp)
}

private fun createMiniCarDrawable(context: Context): Drawable {
    val density = context.resources.displayMetrics.density
    val px = (34 * density * 0.85f).toInt().coerceAtLeast(44)
    val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = px / 2f
    val cy = px / 2f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = AndroidColor.WHITE
    canvas.drawCircle(cx, cy, cx * 0.85f, paint)
    paint.color = AndroidColor.parseColor("#0B1220")
    canvas.drawCircle(cx, cy, cx * 0.68f, paint)
    paint.color = AndroidColor.parseColor("#A8F036")
    canvas.drawCircle(cx, cy, cx * 0.34f, paint)
    return BitmapDrawable(context.resources, bmp)
}
