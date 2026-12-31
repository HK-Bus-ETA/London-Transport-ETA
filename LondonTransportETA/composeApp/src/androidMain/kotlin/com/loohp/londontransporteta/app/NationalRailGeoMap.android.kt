package com.loohp.londontransporteta.app

import android.graphics.Bitmap
import android.graphics.Canvas as BitmapCanvas
import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import com.loohp.londontransporteta.R
import com.loohp.londontransporteta.appcontext.isDarkMode
import com.loohp.londontransporteta.common.shared.Shared
import kotlin.math.ceil

private const val STATION_LABEL_ZOOM = 11.5F
private val GeoRailStation.position get() = LatLng(lat, lng)

@Composable
internal actual fun RailGeoBasemap(
    data: GeoRailMap,
    visibleOperators: Set<String>,
    stations: List<GeoRailStation>,
    nearest: GeoRailStation?,
    starting: GeoRailStation?,
    pan: RailMapPan?,
    visible: Boolean,
    onStationSelected: (String) -> Unit,
    onStationLongPressed: (String) -> Unit
) {
    val context = LocalContext.current
    val camera = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(LatLng(51.511, -0.124), 10F)
    }
    LaunchedEffect(pan) {
        if (pan != null) {
            val target = pan.station.position
            val zoom = camera.position.zoom.coerceAtLeast(14F)
            if (camera.projection == null) {
                camera.position = CameraPosition.fromLatLngZoom(target, zoom)
            } else {
                camera.animate(CameraUpdateFactory.newLatLngZoom(target, zoom), 500)
            }
        }
    }
    val density = LocalDensity.current
    val darkMode = Shared.theme.isDarkMode
    val mapProperties = remember(context, darkMode) {
        val style = if (darkMode) R.raw.national_rail_map_dark else R.raw.national_rail_map_light
        MapProperties(mapStyleOptions = MapStyleOptions.loadRawResourceStyle(context, style))
    }
    val labelStyle = remember(density, darkMode) {
        with(density) {
            StationLabelStyle(12.sp.toPx(), 10.dp.toPx(), 3.dp.toPx(), darkMode)
        }
    }
    var mapLoaded by remember { mutableStateOf(false) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var labeledStations by remember { mutableStateOf(emptySet<String>()) }
    LaunchedEffect(camera.isMoving, mapLoaded, viewport, stations, labelStyle) {
        if (!mapLoaded || camera.isMoving) return@LaunchedEffect
        val projection = camera.projection
        labeledStations = if (camera.position.zoom < STATION_LABEL_ZOOM || projection == null) {
            emptySet()
        } else {
            val stationPoints = stations.map { it to projection.toScreenLocation(it.position) }
            val stationMarkers = stationPoints.filter { (_, point) ->
                point.x in 0 until viewport.width && point.y in 0 until viewport.height
            }
            val occupied = stationMarkers.mapTo(mutableListOf()) { (_, point) ->
                val radius = labelStyle.gap.toInt() - labelStyle.halo.toInt()
                Rect(point.x - radius, point.y - radius, point.x + radius, point.y + radius)
            }
            buildSet {
                for ((station, point) in stationMarkers) {
                    val bounds = labelStyle.bounds(station.board.name, point.x, point.y)
                    if (bounds.left >= 0 && bounds.top >= 0 && bounds.right <= viewport.width &&
                        bounds.bottom <= viewport.height && occupied.none { Rect.intersects(it, bounds) }) {
                        occupied.add(bounds)
                        add(station.board.crs)
                    }
                }
            }
        }
    }
    val operatorColors = remember(data) { data.operators.mapValues { it.value.mapColor() } }
    val polylines = remember(data) {
        data.segments.map { segment -> segment.operators to segment.points.map { LatLng(it[0], it[1]) } }
    }
    Box(Modifier.fillMaxSize()) {
        GoogleMap(
            modifier = Modifier.fillMaxSize().onSizeChanged { viewport = it },
            cameraPositionState = camera,
            onMapLoaded = { mapLoaded = true },
            onMapLongClick = { position ->
                camera.projection?.let { projection ->
                    val touch = projection.toScreenLocation(position)
                    val range = with(density) { 24.dp.toPx() }
                    var closestDistance = range * range
                    var closest: GeoRailStation? = null
                    for (station in stations) {
                        val point = projection.toScreenLocation(station.position)
                        val dx = (touch.x - point.x).toFloat()
                        val dy = (touch.y - point.y).toFloat()
                        val distance = dx * dx + dy * dy
                        if (distance < closestDistance) {
                            closestDistance = distance
                            closest = station
                        }
                    }
                    closest?.let { onStationLongPressed(it.board.crs) }
                }
            },
            uiSettings = MapUiSettings(zoomControlsEnabled = false, mapToolbarEnabled = false),
            properties = mapProperties
        ) {
            val markerIcon = remember {
                val size = (14 * context.resources.displayMetrics.density).toInt().coerceAtLeast(12)
                val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                val canvas = BitmapCanvas(bitmap)
                val center = size / 2F
                paint.color = android.graphics.Color.rgb(40, 49, 60)
                canvas.drawCircle(center, center, center - 1, paint)
                paint.color = android.graphics.Color.WHITE
                canvas.drawCircle(center, center, center * 0.58F, paint)
                BitmapDescriptorFactory.fromBitmap(bitmap)
            }
            for ((operators, points) in polylines) {
                val visible = operators.filter(visibleOperators::contains)
                visible.forEachIndexed { index, operator ->
                    Polyline(
                        points = points,
                        color = operatorColors.getValue(operator),
                        width = 5F + 4F * (visible.lastIndex - index),
                        zIndex = index.toFloat()
                    )
                }
            }
            for (station in stations) {
                key(station.board.crs) {
                    val selectStation = {
                        onStationSelected(station.board.crs)
                        true
                    }
                    Marker(
                        state = rememberUpdatedMarkerState(station.position),
                        icon = markerIcon,
                        anchor = Offset(0.5F, 0.5F),
                        title = station.board.name,
                        zIndex = 1F,
                        onClick = { selectStation() }
                    )
                    if (station.board.crs in labeledStations) {
                        val icon = remember(labelStyle, station.board.name) { labelStyle.icon(station.board.name) }
                        Marker(
                            state = rememberUpdatedMarkerState(station.position),
                            icon = icon,
                            anchor = Offset(0F, 0.5F),
                            title = station.board.name,
                            onClick = { selectStation() }
                        )
                    }
                }
            }
        }
        if (visible && mapLoaded && (nearest != null || starting != null)) {
            val pulses = listOf(nearest to nearestRailStationColor, starting to startingRailStationColor)
            val radius = rememberRailStationPulseRadius()
            Canvas(Modifier.fillMaxSize().clipToBounds()) {
                val projection = camera.projection ?: return@Canvas
                val radiusPx = radius.value.dp.toPx()
                val stroke = Stroke(RAIL_PULSE_STROKE.dp.toPx())
                for ((station, color) in pulses) {
                    val point = station?.let { projection.toScreenLocation(it.position) } ?: continue
                    val center = Offset(point.x.toFloat(), point.y.toFloat())
                    drawCircle(color.copy(alpha = RAIL_PULSE_FILL_ALPHA), radiusPx, center)
                    drawCircle(color, radiusPx, center, style = stroke)
                }
            }
        }
    }
}

private class StationLabelStyle(textSize: Float, val gap: Float, val halo: Float, darkMode: Boolean) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.textSize = textSize }
    private val foreground = if (darkMode) android.graphics.Color.WHITE else android.graphics.Color.rgb(36, 43, 52)
    private val outline = if (darkMode) android.graphics.Color.rgb(27, 32, 39) else android.graphics.Color.WHITE
    private val height = ceil(paint.descent() - paint.ascent() + halo * 2).toInt()

    fun bounds(text: String, x: Int, y: Int): Rect =
        Rect(x + gap.toInt(), y - height / 2, x + width(text), y + (height + 1) / 2)

    private fun width(text: String): Int = ceil(paint.measureText(text) + gap + halo * 2).toInt()

    fun icon(text: String): BitmapDescriptor {
        val bitmap = Bitmap.createBitmap(width(text), height, Bitmap.Config.ARGB_8888)
        val canvas = BitmapCanvas(bitmap)
        val baseline = halo - paint.ascent()
        paint.color = outline
        paint.strokeWidth = halo
        paint.style = Paint.Style.STROKE
        canvas.drawText(text, gap + halo, baseline, paint)
        paint.color = foreground
        paint.style = Paint.Style.FILL
        canvas.drawText(text, gap + halo, baseline, paint)
        return BitmapDescriptorFactory.fromBitmap(bitmap)
    }
}

