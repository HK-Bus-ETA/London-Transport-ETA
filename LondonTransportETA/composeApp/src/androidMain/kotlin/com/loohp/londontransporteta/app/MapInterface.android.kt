/*
 * This file is part of LondonTransportETA.
 *
 * Copyright (C) 2026. LoohpJames <jamesloohp@gmail.com>
 * Copyright (C) 2026. Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */

package com.loohp.londontransporteta.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Point
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StrikethroughSpan
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import androidx.core.graphics.scale
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMapOptions
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.ComposeMapColorScheme
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.GoogleMapComposable
import com.google.maps.android.compose.MapEffect
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.MapsComposeExperimentalApi
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polygon
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import com.loohp.londontransporteta.R
import com.loohp.londontransporteta.appcontext.common
import com.loohp.londontransporteta.appcontext.context
import com.loohp.londontransporteta.appcontext.isDarkMode
import com.loohp.londontransporteta.common.appcontext.AppActiveContext
import com.loohp.londontransporteta.common.appcontext.AppBundle
import com.loohp.londontransporteta.common.objects.Coordinates
import com.loohp.londontransporteta.common.objects.RouteWaypoints
import com.loohp.londontransporteta.common.objects.Stop
import com.loohp.londontransporteta.common.objects.isTrain
import com.loohp.londontransporteta.common.shared.LondonBusStopClosure
import com.loohp.londontransporteta.common.shared.Registry
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.common.utils.DebugPurpose
import com.loohp.londontransporteta.common.utils.asImmutableList
import com.loohp.londontransporteta.common.utils.currentTimeMillis
import com.loohp.londontransporteta.compose.ChangedEffect
import com.loohp.londontransporteta.compose.collectAsStateMultiplatform
import com.loohp.londontransporteta.compose.ImmediateEffect
import com.loohp.londontransporteta.compose.LanguageDarkModeChangeEffect
import com.loohp.londontransporteta.compose.LocationOff
import com.loohp.londontransporteta.compose.PlatformFilledTonalIconToggleButton
import com.loohp.londontransporteta.compose.PlatformIcons
import com.loohp.londontransporteta.compose.plainTooltip
import com.loohp.londontransporteta.compose.platformBackgroundColor
import com.loohp.londontransporteta.utils.ProjectedRoutePoint
import com.loohp.londontransporteta.utils.ProjectedScreenBounds
import com.loohp.londontransporteta.utils.ProjectedScreenPoint
import com.loohp.londontransporteta.utils.ROUTE_ARROW_COLLISION_DISTANCE
import com.loohp.londontransporteta.utils.ROUTE_ARROW_SPACING
import com.loohp.londontransporteta.utils.ROUTE_ARROW_STOP_CLEARANCE
import com.loohp.londontransporteta.utils.RouteDirectionArrow
import com.loohp.londontransporteta.utils.calculateRouteDirectionArrows
import com.loohp.londontransporteta.utils.checkLocationPermission
import com.loohp.londontransporteta.utils.closenessTo
import com.loohp.londontransporteta.utils.mapRouteColor
import com.loohp.londontransporteta.utils.getOperatorColor
import com.loohp.londontransporteta.utils.hasGooglePlayService
import com.loohp.londontransporteta.utils.isHuaweiDevice
import com.loohp.londontransporteta.utils.pathsInRouteDirection
import com.loohp.londontransporteta.utils.toHexString
import com.loohp.londontransporteta.utils.withAlpha
import com.multiplatform.webview.jsbridge.IJsMessageHandler
import com.multiplatform.webview.jsbridge.JsMessage
import com.multiplatform.webview.jsbridge.rememberWebViewJsBridge
import com.multiplatform.webview.web.LoadingState
import com.multiplatform.webview.web.WebView
import com.multiplatform.webview.web.WebViewNavigator
import com.multiplatform.webview.web.rememberWebViewNavigator
import com.multiplatform.webview.web.rememberWebViewStateWithHTMLData
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import com.google.android.gms.maps.GoogleMap as NativeGoogleMap
import com.google.android.gms.maps.model.Marker as NativeMarker


@Suppress("NOTHING_TO_INLINE")
@Composable
inline fun rememberGooglePlayServicesAvailable(context: AppActiveContext): Boolean {
    return rememberSaveable { !isHuaweiDevice() && hasGooglePlayService(context.context) }
}

@Composable
actual fun MapRouteInterface(
    instance: AppActiveContext,
    sections: ImmutableList<MapRouteSection>,
    selectedStopState: MutableIntState,
    selectedSectionState: MutableIntState,
    useSizeToggle: Boolean,
    sizeToggleState: MutableState<Boolean>,
    busMarkers: List<BusMapMarker>
) {
    val hasGooglePlayServices = rememberGooglePlayServicesAvailable(instance)
    if (hasGooglePlayServices) {
        GoogleMapRouteInterface(instance, sections, selectedStopState, selectedSectionState, busMarkers)
    } else {
        DefaultMapRouteInterface(instance, sections, selectedStopState, selectedSectionState, busMarkers)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoogleMapRouteInterface(
    instance: AppActiveContext,
    sections: ImmutableList<MapRouteSection>,
    selectedStopState: MutableIntState,
    selectedSectionState: MutableIntState,
    busMarkers: List<BusMapMarker>
) {
    val selectedStop by selectedStopState
    val selectedSection by selectedSectionState
    val section = sections[selectedSection]
    val stopIndex = selectedStop - 1
    val selectedLocation = if (section.waypoints.stopIds.getOrNull(stopIndex) == section.stops[stopIndex].stopId) {
        section.waypoints.mapStopLocation(stopIndex)
    } else {
        section.stops[stopIndex].stop.location
    }
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(selectedLocation.toGoogleLatLng(), 15F)
    }
    val closures = rememberMapBusStopClosures(sections)
    val useMetropolitanFont by Shared.useMetropolitanFont.collectAsStateMultiplatform()
    val context = instance.context
    val mapTypeface = remember(context, useMetropolitanFont) {
        if (useMetropolitanFont) {
            runCatching { Typeface.createFromAsset(context.assets, "composeResources/londontransporteta.composeapp.generated.resources/font/metropolitan_line_regular.ttf") }.getOrNull()
        } else null
    }
    val closedIcon = remember {
        BitmapFactory.decodeResource(instance.context.resources, R.mipmap.bus_tfl_closed).scale(96, 96, false)
    }
    val icons = remember(sections) { sections.map {
        BitmapFactory.decodeResource(
            instance.context.resources,
            if (it.waypoints.co.isTrain) R.mipmap.rail_stop else R.mipmap.bus_tfl
        ).scale(96, 96, false) } }
    val shouldShowStopIndex = remember { sections.map { !it.waypoints.co.isTrain } }
    val anchors = remember { sections.map { if (it.waypoints.co.isTrain) Offset(0.5F, 0.5F) else Offset(0.5F, 1.0F) } }
    var init by remember { mutableLongStateOf(-1) }
    var hasLocation by remember { mutableStateOf(false) }
    var gpsEnabled by remember { mutableStateOf(false) }
    var nativeMap by remember { mutableStateOf<NativeGoogleMap?>(null) }
    var mapSize by remember { mutableStateOf(IntSize.Zero) }
    var directionArrows by remember { mutableStateOf<List<List<GoogleMapRouteDirectionArrow>>>(emptyList()) }
    val density = LocalDensity.current.density
    val darkMode = Shared.theme.isDarkMode
    val pathColors = remember(sections, darkMode) { sections.map { it.waypoints.mapRouteColor(darkMode) } }
    val backgroundColor = if (darkMode) 0xFF0F0F0F.toInt() else null

    LaunchedEffect (selectedSection, selectedStop, selectedLocation, init) {
        if (init >= 0) {
            val location = selectedLocation
            if (currentTimeMillis() - init > 500) {
                cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(location.toGoogleLatLng(), 15F), 500)
            } else {
                cameraPositionState.move(CameraUpdateFactory.newLatLngZoom(location.toGoogleLatLng(), 15F))
            }
        }
    }
    LaunchedEffect (Unit) {
        checkLocationPermission(instance, true) { hasLocation = it }
    }
    LaunchedEffect(cameraPositionState.isMoving, sections, nativeMap, mapSize, density) {
        if (!cameraPositionState.isMoving && mapSize != IntSize.Zero) {
            directionArrows = nativeMap?.let { map ->
                runCatching { calculateGoogleMapDirectionArrows(sections, map, mapSize, density) }.getOrDefault(emptyList())
            } ?: emptyList()
        }
    }

    Box(modifier = Modifier.onGloballyPositioned { mapSize = it.size }) {
        if (hasLocation && !gpsEnabled) {
            PlatformFilledTonalIconToggleButton(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .zIndex(100F)
                    .padding(1.dp)
                    .plainTooltip("Enable GPS"),
                checked = gpsEnabled,
                onCheckedChange = { gpsEnabled = !gpsEnabled }
            ) {
                Icon(
                    modifier = Modifier
                        .size(30.dp)
                        .align(Alignment.Center),
                    painter = PlatformIcons.Outlined.LocationOff,
                    contentDescription = "Enable GPS"
                )
            }
        }
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            uiSettings = MapUiSettings(
                zoomControlsEnabled = false,
                mapToolbarEnabled = false,
            ),
            googleMapOptionsFactory = { GoogleMapOptions().backgroundColor(backgroundColor) },
            properties = MapProperties(
                isMyLocationEnabled = gpsEnabled,
                isBuildingEnabled = true,
                isIndoorEnabled = true
            ),
            cameraPositionState = cameraPositionState,
            mapColorScheme = if (Shared.theme.isDarkMode) ComposeMapColorScheme.DARK else ComposeMapColorScheme.LIGHT,
            onMapLoaded = { init = currentTimeMillis() }
        ) {
            @OptIn(MapsComposeExperimentalApi::class)
            MapEffect(mapTypeface) { map ->
                map.setInfoWindowAdapter(RouteMapInfoWindowAdapter(context, mapTypeface))
                nativeMap = map
            }
            for ((index, section) in sections.withIndex()) {
                WaypointPaths(
                    waypoints = section.waypoints,
                    pathColor = pathColors[index]
                )
                RouteDirectionArrowOverlays(
                    arrows = directionArrows.getOrNull(index).orEmpty(),
                    color = pathColors[index]
                )
                StopMarkers(
                    instance = instance,
                    waypoints = section.waypoints,
                    stops = section.stops.asImmutableList(),
                    icon = icons[index],
                    closedIcon = closedIcon,
                    closures = closures[index],
                    anchor = anchors[index],
                    selectedStopState = selectedStopState,
                    selectedSectionState = selectedSectionState,
                    sectionIndex = index,
                    shouldShowStopIndex = shouldShowStopIndex[index]
                )
            }
            val cameraBearing by remember(cameraPositionState) {
                derivedStateOf { cameraPositionState.position.bearing }
            }
            GoogleBusPositionMarkers(busMarkers, density, cameraBearing, mapTypeface)
        }
    }
}

@Composable
@GoogleMapComposable
private fun GoogleBusPositionMarkers(buses: List<BusMapMarker>, density: Float, cameraBearing: Float, mapTypeface: Typeface?) {
    val routeNumber = buses.firstOrNull()?.routeNumber ?: return
    val icons = remember(routeNumber, density, mapTypeface) { mutableMapOf<Pair<Boolean, Int?>, BitmapDescriptor>() }
    fun icon(stale: Boolean, bearing: Double?): BitmapDescriptor {
        // Reuse bitmaps as the map turns. The arrow rotates, while the badge stays upright.
        val heading = bearing?.let { (((it - cameraBearing) / 5).roundToInt() + 72) % 72 * 5 }
        return icons.getOrPut(stale to heading) {
            val size = (48 * density).roundToInt().coerceAtLeast(24)
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.scale(size / 48F, size / 48F)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val color = (if (stale) STALE_BUS_MARKER_COLOR else LIVE_BUS_MARKER_COLOR).toInt()
            if (heading != null) {
                val tip = Path().apply {
                    moveTo(24F, 1.5F)
                    lineTo(29F, 8.5F)
                    lineTo(19F, 8.5F)
                    close()
                }
                canvas.save()
                canvas.rotate(heading.toFloat(), 24F, 24F)
                paint.color = color
                canvas.drawPath(tip, paint)
                paint.color = android.graphics.Color.WHITE
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.4F
                paint.strokeJoin = Paint.Join.ROUND
                canvas.drawPath(tip, paint)
                paint.style = Paint.Style.FILL
                canvas.restore()
            }
            paint.color = android.graphics.Color.WHITE
            canvas.drawCircle(24F, 24F, 16F, paint)
            paint.color = color
            canvas.drawCircle(24F, 24F, 14F, paint)
            paint.color = android.graphics.Color.WHITE
            paint.typeface = mapTypeface?.let { Typeface.create(it, Typeface.BOLD) } ?: Typeface.DEFAULT_BOLD
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = 32F * minOf(0.40F, 1.1F / routeNumber.length.coerceAtLeast(1))
            canvas.drawText(routeNumber, 24F, 24F - (paint.ascent() + paint.descent()) / 2F, paint)
            BitmapDescriptorFactory.fromBitmap(bitmap)
        }
    }
    for (bus in buses) {
        key(bus.id) {
            val state = remember { MarkerState(bus.location.toGoogleLatLng()) }
            var selectedMarker by remember { mutableStateOf<NativeMarker?>(null) }
            var displayedBearing by remember { mutableStateOf(bus.bearing) }
            LaunchedEffect(bus.bearing) {
                animateBusBearing(displayedBearing, bus.bearing) { displayedBearing = it }
            }
            LaunchedEffect(bus.location) {
                val current = state.position
                animateBusMarker(Coordinates(current.latitude, current.longitude), bus.location) {
                    state.position = it.toGoogleLatLng()
                }
            }
            LaunchedEffect(bus.popupText, bus.registration) {
                selectedMarker?.takeIf { it.isInfoWindowShown }?.showInfoWindow()
            }
            Marker(
                state = state,
                icon = icon(bus.stale, displayedBearing),
                anchor = Offset(0.5F, 0.5F),
                title = bus.registration,
                snippet = bus.popupText,
                tag = BusPositionCallout,
                zIndex = 4F,
                onClick = { marker ->
                    selectedMarker = marker
                    false
                }
            )
        }
    }
}

@Composable
@GoogleMapComposable
fun StopMarkers(
    instance: AppActiveContext,
    waypoints: RouteWaypoints,
    stops: ImmutableList<Registry.StopData>,
    icon: Bitmap,
    closedIcon: Bitmap,
    closures: List<LondonBusStopClosure?>,
    anchor: Offset,
    selectedStopState: MutableIntState,
    selectedSectionState: MutableIntState,
    sectionIndex: Int,
    shouldShowStopIndex: Boolean
) {
    key(waypoints, stops) {
        val indexMap = remember { waypoints.buildStopListMapping(instance, stops) }
        var selectedStop by selectedStopState
        var selectedSection by selectedSectionState
        for ((i, stop) in waypoints.stops.withIndex()) {
            val stopIndex = { indexMap[i] + 1 }.logPossibleStopMarkerIndexMapException(instance, waypoints)?: continue
            val closure = closures.getOrNull(i)
            val name = stop.name[Shared.language]
            val prefix = if (shouldShowStopIndex) "$stopIndex. " else ""
            val remark = stop.remark?.get(Shared.language)
            val mapLocation = waypoints.mapStopLocation(i)
            val markerState = rememberStopMarkerState(
                if (mapLocation == stop.location) stop else stop.copy(location = mapLocation)
            )
            ChangedEffect (selectedSection, selectedStop, closure) {
                if (selectedSection == sectionIndex && selectedStop == stopIndex) {
                    markerState.showInfoWindow()
                }
            }
            Marker(
                state = markerState,
                title = prefix + name.withClosureLabel(closure),
                snippet = remark,
                tag = closure?.let { ClosedStopCallout(nameStart = prefix.length, nameEnd = prefix.length + name.length) } ?: StopCallout,
                icon = BitmapDescriptorFactory.fromBitmap(if (closure == null) icon else closedIcon),
                anchor = anchor,
                onClick = {
                    selectedSection = sectionIndex
                    selectedStop = stopIndex
                    false
                },
                zIndex = 3F
            )
        }
    }
}


private object BusPositionCallout

private data object StopCallout
private data class ClosedStopCallout(val nameStart: Int, val nameEnd: Int)

// Google Maps draws info windows to a bitmap. Android views can be measured and drawn
// synchronously here, including on Compose versions affected by Maps Compose issue #913.
private class RouteMapInfoWindowAdapter(private val context: Context, private val mapTypeface: Typeface?) : NativeGoogleMap.InfoWindowAdapter {
    override fun getInfoWindow(marker: NativeMarker): View? = null

    override fun getInfoContents(marker: NativeMarker): View? {
        val callout = marker.tag as? ClosedStopCallout
        if (callout == null && marker.tag != BusPositionCallout && (marker.tag != StopCallout || mapTypeface == null)) return null
        val title = marker.title ?: return null
        val maxWidthPx = (250 * context.resources.displayMetrics.density).roundToInt()
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.START
            addView(TextView(context).apply {
                text = callout?.let { strike(title, it.nameStart, it.nameEnd) } ?: title
                textSize = 14F
                setTypeface(mapTypeface ?: typeface, Typeface.BOLD)
                setTextColor(0xFF202124.toInt())
                gravity = Gravity.START
                maxWidth = maxWidthPx
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            marker.snippet?.takeIf { it.isNotEmpty() }?.let { remark ->
                addView(TextView(context).apply {
                    text = if (callout == null) remark else strike(remark, 0, remark.length)
                    textSize = 12F
                    if (mapTypeface != null) typeface = mapTypeface
                    setTextColor(0xFF5F6368.toInt())
                    gravity = Gravity.START
                    maxWidth = maxWidthPx
                }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            }
        }
    }

    private fun strike(text: String, start: Int, end: Int): CharSequence = SpannableString(text).apply {
        if (start < end && end <= length) setSpan(StrikethroughSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
}

@Suppress("NOTHING_TO_INLINE")
@DebugPurpose
inline fun (() -> Int).logPossibleStopMarkerIndexMapException(
    instance: AppActiveContext,
    waypoints: RouteWaypoints
): Int? {
    return try {
        invoke()
    } catch (_: Throwable) {
        instance.logFirebaseEvent("stop_marker_crash_v2_${waypoints.co.name}_${waypoints.routeNumber}", AppBundle())
        null
    }
}

@Composable
@GoogleMapComposable
fun WaypointPaths(waypoints: RouteWaypoints, pathColor: Color) {
    val outlineColor = routeContrastOutlineColor(pathColor)
    for (lines in waypoints.paths) {
        if (outlineColor != null) {
            Polyline(
                points = lines.toGoogleLatLng(),
                color = outlineColor,
                width = 14F,
                zIndex = 1F,
            )
        }
        Polyline(
            points = lines.toGoogleLatLng(),
            color = pathColor,
            width = 10F,
            zIndex = 2F
        )
    }
}

@Composable
@GoogleMapComposable
private fun RouteDirectionArrowOverlays(arrows: List<GoogleMapRouteDirectionArrow>, color: Color) {
    val outlineColor = routeContrastOutlineColor(color)
    for (arrow in arrows) {
        key(arrow.location.lat, arrow.location.lng, arrow.rotation) {
            Polygon(
                points = arrow.points,
                fillColor = color,
                strokeColor = outlineColor ?: color,
                strokeWidth = if (outlineColor == null) 1F else 2F,
                zIndex = 2.5F,
                clickable = false
            )
        }
    }
}

@Composable
private fun routeContrastOutlineColor(pathColor: Color): Color? {
    if (Shared.theme.isDarkMode) return null
    val closeness = max(
        pathColor.closenessTo(Color(0xFFFDE293)),
        pathColor.closenessTo(Color(0xFFAAD4FF))
    )
    if (closeness <= 0.8F) return null
    return Color.Blue.withAlpha(
        (((closeness - 0.8) / 0.05) * 255).roundToInt().coerceIn(0, 255)
    )
}

private data class GoogleMapRouteDirectionArrow(
    val location: Coordinates,
    val rotation: Float,
    val points: List<LatLng>
)

private fun calculateGoogleMapDirectionArrows(
    sections: ImmutableList<MapRouteSection>,
    map: NativeGoogleMap,
    mapSize: IntSize,
    density: Float
): List<List<GoogleMapRouteDirectionArrow>> {
    val projection = map.projection
    val occupied = mutableListOf<ProjectedScreenPoint>()
    val bounds =
        ProjectedScreenBounds(0.0, 0.0, mapSize.width.toDouble(), mapSize.height.toDouble())
    val allStops = sections.flatMap { section ->
        section.waypoints.stops.indices.map { index ->
            val point = projection.toScreenLocation(section.waypoints.mapStopLocation(index).toGoogleLatLng())
            ProjectedScreenPoint(point.x.toDouble(), point.y.toDouble())
        }
    }
    return sections.map { section ->
        val paths = section.waypoints.pathsInRouteDirection().map { path ->
            path.map { location ->
                val point = projection.toScreenLocation(location.toGoogleLatLng())
                ProjectedRoutePoint(location, point.x.toDouble(), point.y.toDouble())
            }
        }
        val arrows = calculateRouteDirectionArrows(
            paths = paths,
            stops = allStops,
            bounds = bounds,
            occupiedArrowPoints = occupied,
            spacing = ROUTE_ARROW_SPACING * density,
            collisionDistance = ROUTE_ARROW_COLLISION_DISTANCE * density,
            stopClearance = ROUTE_ARROW_STOP_CLEARANCE * density
        )
        occupied += arrows.map { ProjectedScreenPoint(it.x, it.y) }
        arrows.map { arrow ->
            GoogleMapRouteDirectionArrow(
                location = arrow.location,
                rotation = arrow.rotation,
                points = createGoogleMapDirectionArrowPoints(arrow, projection, 14F * density)
            )
        }
    }
}

private fun createGoogleMapDirectionArrowPoints(
    arrow: RouteDirectionArrow,
    projection: com.google.android.gms.maps.Projection,
    size: Float
): List<LatLng> {
    val radians = arrow.rotation * PI / 180.0
    val cosine = cos(radians)
    val sine = sin(radians)
    return listOf(
        0.0 to -0.4333,
        0.4 to 0.4333,
        0.0 to 0.2417,
        -0.4 to 0.4333
    ).map { (relativeX, relativeY) ->
        val x = relativeX * size
        val y = relativeY * size
        projection.fromScreenLocation(
            Point(
                (arrow.x + x * cosine - y * sine).roundToInt(),
                (arrow.y + x * sine + y * cosine).roundToInt()
            )
        )
    }
}

@Composable
fun rememberStopMarkerState(stop: Stop): MarkerState {
    return remember(stop) { MarkerState(stop.location.toGoogleLatLng()) }
}

const val baseHtml: String = """
<!DOCTYPE html>
<html>
<head>
    <meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1, user-scalable=no">
    <title>Route Map</title>
    <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css"
          integrity="sha256-p4NxAoJBhIIN+hmNHrzRCf9tD/miZyoHS5obTRR9BMY="
          crossorigin=""/>
    <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"
            integrity="sha256-20nQCchB9co0qIjJZRGuk2/Z9VM+kNiyxNV1lvTlZBo="
            crossorigin=""></script>
    <style>
        #map { 
            position: absolute; top: 0; bottom: 0; left: 0; right: 0; 
        }
        
        .leaflet-dark-theme.leaflet-control-attribution {
            background: #111111 !important;
            color: #AAAAAA;
            filter: brightness(1.4);
        }
        
        .leaflet-dark-theme.leaflet-control-zoom {
            filter: brightness(0.6) invert(1) contrast(3);
        }

        .route-direction-arrow {
            background: transparent;
            border: 0;
            pointer-events: none;
        }
    </style>
</head>
<body>
    <div id="map"></div>
    <script>
        var map = L.map('map').setView([51.5074, -0.1278], 13);
        var mapElement = document.getElementById("map");

        var tileLayers = L.layerGroup();
        map.addLayer(tileLayers);

        var layer = L.layerGroup();
        map.addLayer(layer);

        map.createPane('routeDirections');
        map.getPane('routeDirections').style.zIndex = 450;
        map.getPane('routeDirections').style.pointerEvents = 'none';
        
        var stopMarkers = [];
        
        var polylines = [];
        var polylinesOutline = [];
        var routeArrowSections = [];
        var routeArrowMarkers = [];
        var routeArrowUpdateTimer = null;

        function updateRouteDirectionArrows() {
            routeArrowMarkers.forEach(function(marker) { layer.removeLayer(marker); });
            routeArrowMarkers = [];
            var occupied = [];
            var allStops = [];
            routeArrowSections.forEach(function(section) {
                section.stops.forEach(function(stop) { allStops.push(map.latLngToContainerPoint(stop)); });
            });
            var size = map.getSize();

            routeArrowSections.forEach(function(section) {
                var segments = [];
                var totalLength = 0;
                section.paths.forEach(function(path) {
                    for (var i = 1; i < path.length; i++) {
                        var startPoint = map.latLngToContainerPoint(path[i - 1]);
                        var endPoint = map.latLngToContainerPoint(path[i]);
                        var length = startPoint.distanceTo(endPoint);
                        if (Number.isFinite(length) && length > 0) {
                            segments.push({ start: path[i - 1], end: path[i], startPoint: startPoint, endPoint: endPoint, length: length });
                            totalLength += length;
                        }
                    }
                });
                if (totalLength < 40) return;

                var traversed = 0;
                var nextDistance = totalLength < 96 ? totalLength / 2 : 48;
                var lastDistance = totalLength < 96 ? nextDistance : totalLength - 48;
                var visibleCount = 0;
                var opposingPhaseShifted = false;
                for (var s = 0; s < segments.length && visibleCount < 24; s++) {
                    var segment = segments[s];
                    var segmentEnd = traversed + segment.length;
                    while (nextDistance <= segmentEnd && nextDistance <= lastDistance && visibleCount < 24) {
                        var fraction = Math.max(0, Math.min(1, (nextDistance - traversed) / segment.length));
                        var x = segment.startPoint.x + (segment.endPoint.x - segment.startPoint.x) * fraction;
                        var y = segment.startPoint.y + (segment.endPoint.y - segment.startPoint.y) * fraction;
                        var rotation = (Math.atan2(segment.endPoint.y - segment.startPoint.y, segment.endPoint.x - segment.startPoint.x) * 180 / Math.PI + 450) % 360;
                        var conflicts = occupied.map(function(arrow) { return { arrow: arrow, distance: arrow.point.distanceTo([x, y]) }; }).filter(function(conflict) { return conflict.distance < 48; });
                        var hardOpposingOverlap = conflicts.some(function(conflict) { return angleDifference(conflict.arrow.rotation, rotation) >= 120 && conflict.distance < 14; });
                        if (hardOpposingOverlap && !opposingPhaseShifted && nextDistance + 48 <= lastDistance) {
                            nextDistance += 48;
                            opposingPhaseShifted = true;
                            continue;
                        }
                        var clearOfStops = allStops.every(function(point) { return point.distanceTo([x, y]) >= 24; });
                        var clearOfArrows = conflicts.every(function(conflict) { return angleDifference(conflict.arrow.rotation, rotation) >= 120 && conflict.distance >= 14; });
                        if (x >= 0 && y >= 0 && x <= size.x && y <= size.y && clearOfStops && clearOfArrows) {
                            var location = [
                                segment.start[0] + (segment.end[0] - segment.start[0]) * fraction,
                                segment.start[1] + (segment.end[1] - segment.start[1]) * fraction
                            ];
                            var icon = L.divIcon({
                                className: 'route-direction-arrow',
                                iconSize: [14, 14],
                                iconAnchor: [7, 7],
                                html: '<svg width="14" height="14" viewBox="0 0 12 12" style="transform:rotate(' + rotation + 'deg)"><path d="M6 0.8 L10.8 11.2 L6 8.9 L1.2 11.2 Z" fill="' + section.color + '" stroke="' + (section.outlineColor || section.color) + '" stroke-opacity="' + (section.outlineColor ? section.outlineOpacity : 1) + '" stroke-width="0.8" stroke-linejoin="round" paint-order="stroke fill"/></svg>'
                            });
                            routeArrowMarkers.push(L.marker(location, { icon: icon, pane: 'routeDirections', interactive: false, keyboard: false }).addTo(layer));
                            occupied.push({ point: L.point(x, y), rotation: rotation });
                            visibleCount++;
                        }
                        nextDistance += 96;
                    }
                    traversed = segmentEnd;
                }
            });
        }

        function scheduleRouteDirectionArrowUpdate() {
            clearTimeout(routeArrowUpdateTimer);
            routeArrowUpdateTimer = setTimeout(updateRouteDirectionArrows, 50);
        }

        function angleDifference(first, second) {
            var difference = Math.abs(first - second) % 360;
            return Math.min(difference, 360 - difference);
        }

        map.on('moveend zoomend', scheduleRouteDirectionArrowUpdate);
    </script>
</body>
</html>
"""

@Composable
fun rememberLeafletScript(
    sections: ImmutableList<MapRouteSection>,
    indexMap: ImmutableList<ImmutableList<Int>>
): State<String> {
    val closures = rememberMapBusStopClosures(sections)
    val stopNames = remember(sections, closures) {
        sections.indices.joinToString(prefix = "[", postfix = "]") { sectionIndex ->
            sections[sectionIndex].waypoints.stops.mapIndexed { index, stop ->
                kotlinx.serialization.json.JsonPrimitive(mapStopCalloutHtml(
                    stop.name[Shared.language], stop.remark?.get(Shared.language), closures[sectionIndex][index]
                ))
            }.joinToString(prefix = "[", postfix = "]")
        }
    }
    val closedStops = remember(closures) {
        closures.joinToString(prefix = "[", postfix = "]") { row ->
            row.joinToString(prefix = "[", postfix = "]") { (it != null).toString() }
        }
    }
    val stopsJsArray by remember(sections) { derivedStateOf {
        sections.joinToString(prefix = "[", separator = "],[", postfix = "]") {
            s -> s.waypoints.stops.indices.joinToString(",") { i ->
                val location = s.waypoints.mapStopLocation(i)
                "[${location.lat}, ${location.lng}]"
            }
        }
    } }
    val pathsJsArray by remember(sections) { derivedStateOf {
        sections.joinToString(prefix = "[", separator = "],[", postfix = "]") { s ->
            s.waypoints.pathsInRouteDirection().joinToString(",") { path -> "[" + path.joinToString(separator = ",") { "[${it.lat},${it.lng}]" } + "]" }
        }
    } }
    val darkMode = Shared.theme.isDarkMode
    val pathColors = remember(sections) { sections.map { it.waypoints.mapRouteColor(darkMode) } }
    val colorHexes = remember(pathColors) {
        pathColors.joinToString(prefix = "[\"", separator = "\"],[\"", postfix = "\"]") { it.toHexString() }
    }
    val iconFiles = remember {
        sections.joinToString(prefix = "[\"", separator = "\"],[\"", postfix = "\"]") { s ->
            if (s.waypoints.co.isTrain) "rail_stop.svg" else "bus_tfl.svg"
        }
    }
    val anchors = remember(sections) {
        sections.joinToString(prefix = "[", postfix = "]") {
            if (it.waypoints.co.isTrain) "[15, 15]" else "[15, 30]"
        }
    }
    val clearnesses = remember(pathColors) { pathColors.map { it.closenessTo(Color(0xFFFDE293)) } }
    val outlineHexOpacity = remember(clearnesses) { clearnesses.asSequence()
        .map { if (it > 0.8F) { "[\"${Color.Blue.toHexString()}\", ${((it - 0.8) / 0.05).toFloat()}]" } else "[null, 0]" }
        .joinToString(prefix = "[", separator = "],[", postfix = "]")
    }
    val shouldShowStopIndex = remember(sections) {
        sections.joinToString(prefix = "[", separator = "],[", postfix = "]") {
            (!it.waypoints.co.isTrain).toString()
        }
    }
    val indexMapStr = remember(indexMap) { indexMap.joinToString(prefix = "[", separator = "],[", postfix = "]") { it.joinToString(prefix = "[", separator = ",", postfix = "]") } }

    return remember(sections, stopNames, closedStops, stopsJsArray, pathsJsArray) { derivedStateOf { """
        layer.clearLayers();
        
        polylinesList = [];
        polylinesOutlineList = [];
        stopMarkersList = [];

        var stops = $stopsJsArray;
        var stopNames = $stopNames;
        var closedStops = $closedStops;
        var indexMap = $indexMapStr;
        var colorHexes = $colorHexes;
        var iconFiles = $iconFiles;
        var anchors = $anchors;
        var outlineHexOpacity = $outlineHexOpacity;
        var shouldShowStopIndex = $shouldShowStopIndex;
        var paths = [$pathsJsArray];
        routeArrowSections = paths.map(function(sectionPaths, sectionIndex) { return { paths: sectionPaths, stops: stops, color: colorHexes[sectionIndex], outlineColor: outlineHexOpacity[sectionIndex][0], outlineOpacity: outlineHexOpacity[sectionIndex][1] }; });
        
        for (var i = 0; i < ${sections.size}; i++) {
            var sectionIndex = i;
            var stopIcon = L.icon({
                iconUrl: 'file:///android_asset/' + iconFiles[sectionIndex],
                iconSize: [30, 30],
                iconAnchor: anchors[sectionIndex]
            });
    
            var closedIcon = L.icon({
                iconUrl: 'file:///android_asset/bus_tfl_closed.svg',
                iconSize: [30, 30],
                iconAnchor: anchors[sectionIndex]
            });
            var stopMarkers = stops.map(function(point, index) {
                var title;
                if (shouldShowStopIndex[sectionIndex]) {
                    title = "<div style='text-align: center;'><b>" + (indexMap[sectionIndex][index] + 1) + ". </b>" + stopNames[sectionIndex][index] + "<div>";
                } else {
                    title = "<div style='text-align: center;'>" + stopNames[sectionIndex][index] + "<div>";
                }
                return L.marker(point, {icon: closedStops[sectionIndex][index] ? closedIcon : stopIcon})
                    .addTo(layer)
                    .bindPopup(title, { offset: L.point(0, -22), closeButton: false })
                    .on('click', () => window.kmpJsBridge.callNative("SelectStop", sectionIndex + "," + index, null));
            });
            
            var polylines = [];
            var polylinesOutline = [];
            paths[sectionIndex].forEach(function(path) {
                polylinesOutline.push(L.polyline(path, { color: outlineHexOpacity[sectionIndex][0], opacity: outlineHexOpacity[sectionIndex][1], weight: 5 }).addTo(layer));
            });
            paths[sectionIndex].forEach(function(path) {
                polylines.push(L.polyline(path, { color: colorHexes[sectionIndex], opacity: 1.0, weight: 4 }).addTo(layer));
            });
            
            stopMarkersList.push(stopMarkers);
            polylinesList.push(polylines);
            polylinesOutlineList.push(polylinesOutline);
        }
        scheduleRouteDirectionArrowUpdate();
    """.trimIndent() } }
}

@Composable
fun DefaultMapRouteInterface(
    instance: AppActiveContext,
    sections: ImmutableList<MapRouteSection>,
    selectedStopState: MutableIntState,
    selectedSectionState: MutableIntState,
    busMarkers: List<BusMapMarker>
) {
    val windowSize = LocalWindowInfo.current.containerSize
    var isInWindow by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier.onGloballyPositioned { isInWindow = it.isVisible(windowSize) }
    ) {
        key(isInWindow) {
            val scope = rememberCoroutineScope()
            val webViewState = rememberWebViewStateWithHTMLData(baseHtml)
            val webViewNavigator = rememberWebViewNavigator()
            val webViewJsBridge = rememberWebViewJsBridge()
            var selectedStop by selectedStopState
            var selectedSection by selectedSectionState
            val indexMap by remember(sections) { derivedStateOf { sections.map { it.waypoints.buildStopListMapping(instance, it.stops) }.asImmutableList() } }
            val script by rememberLeafletScript(sections, indexMap)
            val appFontScript = rememberLeafletAppFontScript()
            val darkMode = Shared.theme.isDarkMode
            val pathColors = remember(sections, darkMode) { sections.map { it.waypoints.mapRouteColor(darkMode) } }
            val background = platformBackgroundColor
            val haptics = LocalHapticFeedback.current.common

            ImmediateEffect (Unit) {
                webViewState.webSettings.backgroundColor = background
            }
            LaunchedEffect (script, webViewState.loadingState) {
                if (webViewState.loadingState == LoadingState.Finished) {
                    webViewNavigator.evaluateJavaScript(script)
                }
            }
            LaunchedEffect(appFontScript, webViewState.loadingState) {
                if (webViewState.loadingState == LoadingState.Finished) {
                    webViewNavigator.evaluateJavaScript(appFontScript)
                }
            }
            LaunchedEffect(busMarkers, webViewState.loadingState) {
                if (webViewState.loadingState == LoadingState.Finished) {
                    val payload = kotlinx.serialization.json.Json.encodeToString(busMarkersJson(busMarkers))
                    webViewNavigator.evaluateJavaScript("($UPDATE_LEAFLET_BUS_MARKERS)(map, $payload);")
                }
            }
            LaunchedEffect (pathColors, webViewState.loadingState) {
                if (webViewState.loadingState == LoadingState.Finished) {
                    for ((index, pathColor) in pathColors.withIndex()) {
                        val colorHex = pathColor.toHexString()
                        val clearness = pathColor.closenessTo(Color(0xFFFDE293))
                        val (outlineHex, outlineOpacity) = if (clearness > 0.8F) { Color.Blue.toHexString() to ((clearness - 0.8) / 0.05).toFloat() } else null to 0F
                        webViewNavigator.evaluateJavaScript("""
                            if (polylinesList[$index] || polylinesOutlineList[$index]) {
                                polylinesOutlineList[$index].forEach(function(polyline) {
                                    polyline.setStyle({ color: '$outlineHex', opacity: $outlineOpacity });
                                });
                                polylinesList[$index].forEach(function(polyline) {
                                    polyline.setStyle({ color: '$colorHex', opacity: 1.0 });
                                });
                            }
                            if (routeArrowSections[$index]) {
                                routeArrowSections[$index].color = '$colorHex';
                                routeArrowSections[$index].outlineColor = ${if (outlineHex == null) "null" else "'$outlineHex'"};
                                routeArrowSections[$index].outlineOpacity = $outlineOpacity;
                                scheduleRouteDirectionArrowUpdate();
                            }
                        """.trimIndent())
                    }
                }
            }
            LaunchedEffect (selectedSection, selectedStop, webViewState.loadingState) {
                if (webViewState.loadingState == LoadingState.Finished) {
                    val location = sections[selectedSection].stops[selectedStop - 1].stop.location
                    webViewNavigator.evaluateJavaScript("""
                        map.flyTo([${location.lat},${location.lng}], 15, {animate: true, duration: 0.5});
                    """.trimIndent())
                }
            }
            DisposableEffect (indexMap) {
                val handler = object : IJsMessageHandler {
                    override fun methodName(): String = "SelectStop"
                    override fun handle(message: JsMessage, navigator: WebViewNavigator?, callback: (String) -> Unit) {
                        val (sectionIndex, stopIndex) = message.params.split(",").map { it.toIntOrNull() }
                        if (sectionIndex != null && stopIndex != null) {
                            scope.launch {
                                selectedSection = sectionIndex
                                selectedStop = indexMap[sectionIndex][stopIndex] + 1
                            }
                        }
                    }
                }
                webViewJsBridge.register(handler)
                onDispose { webViewJsBridge.unregister(handler) }
            }
            LanguageDarkModeChangeEffect (webViewState.loadingState) { _, darkMode ->
                if (webViewState.loadingState == LoadingState.Finished) {
                    webViewNavigator.evaluateJavaScript("""
                        tileLayers.clearLayers();
                            
                        const argb = Number(${background.toArgb()});
                        const alpha = (argb >> 24) & 0xFF;
                        const red = (argb >> 16) & 0xFF;
                        const green = (argb >> 8) & 0xFF;
                        const blue = argb & 0xFF;
                        const alphaCss = alpha / 255;
                        mapElement.style.backgroundColor = "rgba(" + red + ", " + green + ", " + blue + ", " + alphaCss + ")";
                        
                        L.tileLayer('$darkMode' === 'true' ? 'https://cartodb-basemaps-{s}.global.ssl.fastly.net/dark_all/{z}/{x}/{y}.png?key=cb1_2hza_1_5548584f4b723493af41eb95' : 'https://cartodb-basemaps-{s}.global.ssl.fastly.net/rastertiles/voyager/{z}/{x}/{y}.png?key=cb1_2hza_1_5548584f4b723493af41eb95', {
                            maxZoom: 19,
                            attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OSM</a> contributors &copy; <a href="https://carto.com/attributions">CARTO</a>'
                        }).addTo(tileLayers);
                        
                        mapElement.querySelectorAll('.leaflet-control-zoom, .leaflet-control-attribution').forEach(element =>
                            element.classList.toggle('leaflet-dark-theme', '$darkMode' === 'true')
                        );
                    """.trimIndent())
                }
            }
            ChangedEffect (selectedSection, selectedStop) {
                val index = indexMap[selectedSection].indexOf(selectedStop - 1)
                if (index >= 0) {
                    webViewNavigator.evaluateJavaScript("""
                    stopMarkersList[$selectedSection][$index].openPopup();
                """.trimIndent())
                }
            }
            LaunchedEffect (webViewState.lastLoadedUrl) {
                val url = webViewState.lastLoadedUrl
                if (url != null && url != "about:blank") {
                    instance.handleWebpages(url, false, haptics).invoke()
                    isInWindow = !isInWindow
                }
            }

            WebView(
                modifier = Modifier.fillMaxSize(),
                state = webViewState,
                navigator = webViewNavigator,
                webViewJsBridge = webViewJsBridge,
                captureBackPresses = false
            )
        }
    }
}

@Composable
actual fun MapSelectInterface(
    instance: AppActiveContext,
    initialPosition: Coordinates,
    currentRadius: Float,
    busStops: List<NearbyBusStopMarker>,
    onMove: (Coordinates, Float) -> Unit
) {
    val hasGooglePlayServices = rememberGooglePlayServicesAvailable(instance)
    if (hasGooglePlayServices) {
        GoogleMapSelectInterface(instance, initialPosition, busStops, onMove)
    } else {
        DefaultMapSelectInterface(instance, initialPosition, currentRadius, busStops, onMove)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoogleMapSelectInterface(
    instance: AppActiveContext,
    initialPosition: Coordinates,
    busStops: List<NearbyBusStopMarker>,
    onMove: (Coordinates, Float) -> Unit
) {
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(initialPosition.toGoogleLatLng(), 15F)
    }
    var hasLocation by remember { mutableStateOf(false) }
    var gpsEnabled by remember { mutableStateOf(false) }
    val backgroundColor = if (Shared.theme.isDarkMode) 0xFF0F0F0F.toInt() else null
    val density = LocalDensity.current.density
    val stopIcons = remember(density) { mutableMapOf<String, BitmapDescriptor>() }
    var init by remember { mutableLongStateOf(-1) }

    LaunchedEffect (Unit) {
        checkLocationPermission(instance, true) { hasLocation = it }
    }
    LaunchedEffect (initialPosition) {
        if (init >= 0) {
            if (currentTimeMillis() - init > 500) {
                cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(initialPosition.toGoogleLatLng(), 15F), 500)
            } else {
                cameraPositionState.move(CameraUpdateFactory.newLatLngZoom(initialPosition.toGoogleLatLng(), 15F))
            }
        }
    }
    LaunchedEffect (cameraPositionState.position.target) {
        onMove.invoke(cameraPositionState.position.target.let { Coordinates(it.latitude, it.longitude) }, cameraPositionState.position.zoom)
    }

    Box {
        if (hasLocation && !gpsEnabled) {
            PlatformFilledTonalIconToggleButton(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .zIndex(100F)
                    .padding(1.dp)
                    .plainTooltip("Enable GPS"),
                checked = gpsEnabled,
                onCheckedChange = { gpsEnabled = !gpsEnabled }
            ) {
                Icon(
                    modifier = Modifier
                        .size(30.dp)
                        .align(Alignment.Center),
                    painter = PlatformIcons.Outlined.LocationOff,
                    contentDescription = "Enable GPS"
                )
            }
        }
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            uiSettings = MapUiSettings(
                zoomControlsEnabled = false,
                mapToolbarEnabled = false
            ),
            googleMapOptionsFactory = { GoogleMapOptions().backgroundColor(backgroundColor) },
            properties = MapProperties(
                isMyLocationEnabled = gpsEnabled,
                isBuildingEnabled = true,
                isIndoorEnabled = true
            ),
            cameraPositionState = cameraPositionState,
            mapColorScheme = if (Shared.theme.isDarkMode) ComposeMapColorScheme.DARK else ComposeMapColorScheme.LIGHT,
            onMapLoaded = { init = currentTimeMillis() }
        ) {
            for (stop in busStops) {
                key(stop.id) {
                    val state = remember(stop.location) { MarkerState(stop.location.toGoogleLatLng()) }
                    val icon = stopIcons.getOrPut(stop.letter) {
                        val size = (20 * density).roundToInt().coerceAtLeast(20)
                        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bitmap)
                        val center = size / 2F
                        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                        paint.color = android.graphics.Color.WHITE
                        canvas.drawCircle(center, center, center, paint)
                        paint.color = NEARBY_BUS_STOP_RED.toInt()
                        canvas.drawCircle(center, center, center - density, paint)
                        paint.color = android.graphics.Color.WHITE
                        if (stop.letter.isEmpty()) {
                            val unit = size / 20F
                            paint.style = Paint.Style.STROKE
                            paint.strokeWidth = 1.5F * unit
                            canvas.drawCircle(center, center, 4.25F * unit, paint)
                            paint.style = Paint.Style.FILL
                            canvas.drawRect(center - 6F * unit, center - unit, center + 6F * unit, center + unit, paint)
                        } else {
                            paint.typeface = Typeface.DEFAULT_BOLD
                            paint.textSize = 10 * density
                            val maxWidth = size - 4 * density
                            val textWidth = paint.measureText(stop.letter)
                            if (textWidth > maxWidth) paint.textSize *= maxWidth / textWidth
                            paint.textAlign = Paint.Align.CENTER
                            canvas.drawText(stop.letter, center, center - (paint.ascent() + paint.descent()) / 2F, paint)
                        }
                        BitmapDescriptorFactory.fromBitmap(bitmap)
                    }
                    Marker(state = state, icon = icon, anchor = Offset(0.5F, 0.5F), onClick = { true })
                }
            }
        }
    }
}

@Composable
fun DefaultMapSelectInterface(
    instance: AppActiveContext,
    initialPosition: Coordinates,
    currentRadius: Float,
    busStops: List<NearbyBusStopMarker>,
    onMove: (Coordinates, Float) -> Unit
) {
    val windowSize = LocalWindowInfo.current.containerSize
    var isInWindow by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier.onGloballyPositioned { isInWindow = it.isVisible(windowSize) }
    ) {
        key(isInWindow) {
            val webViewState = rememberWebViewStateWithHTMLData(baseHtml)
            val webViewNavigator = rememberWebViewNavigator()
            val webViewJsBridge = rememberWebViewJsBridge()
            var position by remember { mutableStateOf(initialPosition) }
            var init by remember { mutableStateOf(false) }
            val background = platformBackgroundColor
            val haptics = LocalHapticFeedback.current.common

            ImmediateEffect (Unit) {
                webViewState.webSettings.backgroundColor = background
            }
            LaunchedEffect (Unit) {
                webViewJsBridge.register(object : IJsMessageHandler {
                    override fun methodName(): String = "MoveCenter"
                    override fun handle(message: JsMessage, navigator: WebViewNavigator?, callback: (String) -> Unit) {
                        val parts = message.params.split(",")
                        val pos = Coordinates(parts[0].toDouble(), parts[1].toDouble())
                        position = pos
                        onMove.invoke(pos, parts[2].toFloat())
                    }
                })
            }
            LaunchedEffect (initialPosition, webViewState.loadingState) {
                if (webViewState.loadingState == LoadingState.Finished) {
                    if (init) {
                        webViewNavigator.evaluateJavaScript("""
                            map.flyTo([${initialPosition.lat},${initialPosition.lng}], 15, {animate: true, duration: 0.5});
                        """.trimIndent())
                            } else {
                                webViewNavigator.evaluateJavaScript("""
                            map.flyTo([${initialPosition.lat},${initialPosition.lng}], 15, {animate: false});
                            
                            function onMapMove() {
                                var center = map.getCenter();
                                var zoom = map.getZoom();
                                window.kmpJsBridge.callNative("MoveCenter", center.lat + "," + center.lng + "," + zoom, null);
                            }
                            
                            map.on('moveend', onMapMove);
                        """.trimIndent())
                        init = true
                    }
                }
            }
            LaunchedEffect (position, currentRadius, webViewState.loadingState) {
                if (webViewState.loadingState == LoadingState.Finished) {
                    webViewNavigator.evaluateJavaScript("""
                        layer.clearLayers();
                        L.marker([${position.lat}, ${position.lng}]).addTo(layer);
                        L.circle([${position.lat}, ${position.lng}], {
                            color: '#199fff',
                            fillColor: '#199fff',
                            fillOpacity: 0.3,
                            radius: ${currentRadius * 1000F}
                        }).addTo(layer);
                    """.trimIndent())
                }
            }
            LaunchedEffect(busStops, webViewState.loadingState) {
                if (webViewState.loadingState == LoadingState.Finished) {
                    webViewNavigator.evaluateJavaScript(busStops.nearbyBusStopsLeafletScript())
                }
            }
            LanguageDarkModeChangeEffect (webViewState.loadingState) { _, darkMode ->
                if (webViewState.loadingState == LoadingState.Finished) {
                    webViewNavigator.evaluateJavaScript("""
                        tileLayers.clearLayers();
                            
                        const argb = Number(${background.toArgb()});
                        const alpha = (argb >> 24) & 0xFF;
                        const red = (argb >> 16) & 0xFF;
                        const green = (argb >> 8) & 0xFF;
                        const blue = argb & 0xFF;
                        const alphaCss = alpha / 255;
                        mapElement.style.backgroundColor = "rgba(" + red + ", " + green + ", " + blue + ", " + alphaCss + ")";
                        
                        L.tileLayer('$darkMode' === 'true' ? 'https://cartodb-basemaps-{s}.global.ssl.fastly.net/dark_all/{z}/{x}/{y}.png?key=cb1_2hza_1_5548584f4b723493af41eb95' : 'https://cartodb-basemaps-{s}.global.ssl.fastly.net/rastertiles/voyager/{z}/{x}/{y}.png?key=cb1_2hza_1_5548584f4b723493af41eb95', {
                            maxZoom: 19,
                            attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OSM</a> contributors &copy; <a href="https://carto.com/attributions">CARTO</a>'
                        }).addTo(tileLayers);
                        
                        mapElement.querySelectorAll('.leaflet-control-zoom, .leaflet-control-attribution').forEach(element =>
                            element.classList.toggle('leaflet-dark-theme', '$darkMode' === 'true')
                        );
                    """.trimIndent())
                }
            }
            LaunchedEffect (webViewState.lastLoadedUrl) {
                val url = webViewState.lastLoadedUrl
                if (url != null && url != "about:blank") {
                    instance.handleWebpages(url, false, haptics).invoke()
                    isInWindow = !isInWindow
                }
            }

            WebView(
                modifier = Modifier.fillMaxSize(),
                state = webViewState,
                navigator = webViewNavigator,
                webViewJsBridge = webViewJsBridge,
                captureBackPresses = false
            )
        }
    }
}

@Suppress("NOTHING_TO_INLINE")
inline fun Coordinates.toGoogleLatLng(): LatLng {
    return LatLng(lat, lng)
}

@Suppress("NOTHING_TO_INLINE")
inline fun Collection<Coordinates>.toGoogleLatLng(): List<LatLng> {
    return map { it.toGoogleLatLng() }
}

@Suppress("NOTHING_TO_INLINE")
inline fun LayoutCoordinates.isVisible(windowSize: IntSize): Boolean {
    val windowBound = Rect(Offset.Zero, windowSize.toSize())
    val bound = boundsInWindow()
    return windowBound.overlaps(bound)
}

actual val isMapOverlayAlwaysOnTop: Boolean = false
