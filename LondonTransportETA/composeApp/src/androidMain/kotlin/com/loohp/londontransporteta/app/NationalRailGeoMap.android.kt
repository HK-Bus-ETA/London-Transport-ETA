package com.loohp.londontransporteta.app

import android.graphics.Bitmap
import android.graphics.Canvas as BitmapCanvas
import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource as androidPainterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.ComposeMapColorScheme
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import com.loohp.londontransporteta.appcontext.isDarkMode
import com.loohp.londontransporteta.common.appcontext.AppActiveContext
import com.loohp.londontransporteta.common.objects.Coordinates
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.common.utils.JsonIgnoreUnknownKeys
import com.loohp.londontransporteta.common.utils.getJSONResponse
import com.loohp.londontransporteta.R
import com.loohp.londontransporteta.compose.PauseEffect
import com.loohp.londontransporteta.compose.RestartEffect
import com.loohp.londontransporteta.compose.PlatformFloatingActionButton
import com.loohp.londontransporteta.compose.PlatformModalBottomSheet
import com.loohp.londontransporteta.compose.PlatformTab
import com.loohp.londontransporteta.compose.PlatformTabRow
import com.loohp.londontransporteta.compose.rememberPlatformModalBottomSheetState
import com.loohp.londontransporteta.utils.dp
import kotlinx.coroutines.Dispatchers
import kotlin.math.ceil
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import londontransporteta.composeapp.generated.resources.Res
import londontransporteta.composeapp.generated.resources.london_rail_roundel
import org.jetbrains.compose.resources.painterResource

private const val STATION_LABEL_ZOOM = 11.5F
private const val RAIL_MAP_FILE = "national-rail-geo-map.json"
private var hiddenRailOperators by mutableStateOf(emptySet<String>())

@Serializable
private data class GeoRailMap(
    val operators: Map<String, GeoRailOperator>,
    val segments: List<GeoRailSegment>,
    val stations: List<GeoRailStation>,
    val trackSource: String? = null,
    val trackGeometryVersion: Int = 1
)

@Serializable
private data class GeoRailOperator(val name: String, val color: String) {
    fun mapColor(): Color = Color(0xFF000000L or (color.toLongOrNull(16) ?: 0x42566BL))
}

@Serializable
private data class GeoRailSegment(
    val operators: List<String>,
    val points: List<List<Double>>,
    val endpoints: List<List<Double>>? = null
)

@Serializable
private data class GeoRailStation(
    val lat: Double,
    val lng: Double,
    val board: NationalRailMapStation,
    val operators: List<String> = emptyList()
) {
    val position: LatLng get() = LatLng(lat, lng)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal actual fun LondonRailMapInterface(instance: AppActiveContext, isOnPage: Boolean) {
    val testMode by Shared.useExperimentalData.collectAsState()
    if (!testMode) {
        TubeMapInterface(instance, isOnPage)
        return
    }

    var selected by rememberSaveable { mutableStateOf(0) }
    val stateHolder = rememberSaveableStateHolder()
    Column(Modifier.fillMaxSize()) {
        PlatformTabRow(selectedTabIndex = selected) {
            PlatformTab(
                selected = selected == 0,
                onClick = { selected = 0 },
                text = { Text("TfL Services", fontSize = 16.sp, lineHeight = 1.1.em, maxLines = 1) },
                icon = {
                    Icon(painterResource(Res.drawable.london_rail_roundel), null, Modifier.size(18.sp.dp),
                        tint = Color(0xFF000F9F))
                }
            )
            PlatformTab(
                selected = selected == 1,
                onClick = { selected = 1 },
                text = { Text("National Rail", fontSize = 16.sp, lineHeight = 1.1.em, maxLines = 1) },
                icon = {
                    Icon(androidPainterResource(R.drawable.national_rail_double_arrow), null,
                        Modifier.size(18.sp.dp), tint = Color.Unspecified)
                }
            )
        }
        Box(Modifier.weight(1F).fillMaxWidth()) {
            stateHolder.SaveableStateProvider(selected) {
                if (selected == 0) TubeMapInterface(instance, isOnPage)
                else NationalRailGeoMap(instance, isOnPage)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NationalRailGeoMap(instance: AppActiveContext, isOnPage: Boolean) {
    val context = LocalContext.current
    val baseUrl = instance.londonCatalogueBaseUrl
    var data by remember { mutableStateOf<GeoRailMap?>(null) }
    var unavailable by remember { mutableStateOf(false) }
    var selectedStation by rememberSaveable { mutableStateOf<String?>(null) }
    var showOperators by rememberSaveable { mutableStateOf(false) }
    var appActive by remember { mutableStateOf(true) }
    RestartEffect { appActive = true }
    PauseEffect { appActive = false }
    val camera = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(LatLng(51.511, -0.124), 10F)
    }
    LaunchedEffect(baseUrl) {
        val bundled = withContext(Dispatchers.IO) {
            runCatching {
                val json = context.assets.open(RAIL_MAP_FILE).bufferedReader().use { it.readText() }
                JsonIgnoreUnknownKeys.decodeFromString<GeoRailMap>(json)
            }.getOrNull()
        }
        data = bundled
        baseUrl?.let { url ->
            getJSONResponse<GeoRailMap>("${url.trimEnd('/')}/$RAIL_MAP_FILE")
                ?.takeIf { it.segments.isNotEmpty() && it.stations.isNotEmpty() &&
                    it.stations.all { station -> station.operators.isNotEmpty() } }
                ?.let { remote -> data = remote.withBundledDetails(bundled) }
        }
        unavailable = data == null
    }
    val mapData = data
    if (mapData == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(if (unavailable) "National Rail map unavailable" else "Loading National Rail map…")
        }
        return
    }

    val visibleOperators = mapData.operators.keys - hiddenRailOperators
    val visibleStations = remember(mapData, visibleOperators) {
        mapData.stations.filter { station -> station.operators.any(visibleOperators::contains) }
            .sortedByDescending { it.operators.count(visibleOperators::contains) }
    }
    val density = LocalDensity.current
    val darkMode = Shared.theme.isDarkMode
    val labelStyle = remember(density, darkMode) {
        with(density) {
            StationLabelStyle(12.sp.toPx(), 10.dp.toPx(), 3.dp.toPx(), darkMode)
        }
    }
    var mapLoaded by remember { mutableStateOf(false) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var labeledStations by remember { mutableStateOf(emptySet<String>()) }
    LaunchedEffect(camera.isMoving, mapLoaded, viewport, visibleStations, labelStyle) {
        if (!mapLoaded || camera.isMoving) return@LaunchedEffect
        val projection = camera.projection
        labeledStations = if (camera.position.zoom < STATION_LABEL_ZOOM || projection == null) {
            emptySet()
        } else {
            val stationPoints = visibleStations.map { it to projection.toScreenLocation(it.position) }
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
    val operatorColors = remember(mapData) { mapData.operators.mapValues { it.value.mapColor() } }
    val polylines = remember(mapData) {
        mapData.segments.map { segment -> segment.operators to segment.points.map { LatLng(it[0], it[1]) } }
    }
    Box(Modifier.fillMaxSize()) {
        GoogleMap(
            modifier = Modifier.fillMaxSize().onSizeChanged { viewport = it },
            cameraPositionState = camera,
            onMapLoaded = { mapLoaded = true },
            uiSettings = MapUiSettings(zoomControlsEnabled = false, mapToolbarEnabled = false),
            mapColorScheme = if (darkMode) ComposeMapColorScheme.DARK else ComposeMapColorScheme.LIGHT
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
            for (station in visibleStations) {
                key(station.board.crs) {
                    val selectStation = {
                        selectedStation = station.board.crs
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
        PlatformFloatingActionButton(
            modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp),
            onClick = { showOperators = true }
        ) {
            Column(Modifier.padding(10.dp)) {
                Text("Operators", style = MaterialTheme.typography.titleMedium)
                Text("${visibleOperators.size} of ${mapData.operators.size} shown")
            }
        }
    }

    val station = visibleStations.firstOrNull { it.board.crs == selectedStation }
    if (isOnPage && station != null) {
        val board = station.board
        NationalRailGeoStationSheet(
            instance, board.copy(location = board.location ?: Coordinates(station.lat, station.lng)),
            active = isOnPage && appActive,
            dismiss = { selectedStation = null }
        )
    }
    if (isOnPage && showOperators) {
        RailOperatorSheet(mapData, visibleOperators) { showOperators = false }
    }
}

private fun GeoRailMap.withBundledDetails(bundled: GeoRailMap?): GeoRailMap {
    if (bundled == null) return this
    val olderGeometry = trackGeometryVersion < bundled.trackGeometryVersion
    val trackPaths = bundled.segments.associateBy { it.endpoints ?: it.points }
    val bundledStations = bundled.stations.associateBy { it.board.crs }
    return copy(
        trackSource = trackSource ?: bundled.trackSource,
        segments = segments.map { segment ->
            val stored = when {
                olderGeometry -> trackPaths[segment.endpoints ?: segment.points]
                segment.endpoints == null -> trackPaths[segment.points]?.takeIf { it.endpoints != null }
                else -> null
            }
            if (stored == null) segment else segment.copy(points = stored.points, endpoints = stored.endpoints)
        },
        stations = stations.map { station ->
            val board = station.board
            val stored = bundledStations[board.crs]
            if (stored == null) station else station.copy(
                lat = if (olderGeometry) stored.lat else station.lat,
                lng = if (olderGeometry) stored.lng else station.lng,
                board = board.copy(
                    stationInfo = board.stationInfo ?: stored.board.stationInfo,
                    stepFreeCategory = board.stepFreeCategory ?: stored.board.stepFreeCategory
                ).withPayAsYouGoFallback(stored.board)
            )
        }
    )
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RailOperatorSheet(data: GeoRailMap, visible: Set<String>, dismiss: () -> Unit) {
    val allSelected = visible.size == data.operators.size
    val selectAllState = when {
        allSelected -> ToggleableState.On
        visible.isEmpty() -> ToggleableState.Off
        else -> ToggleableState.Indeterminate
    }
    val uriHandler = LocalUriHandler.current
    PlatformModalBottomSheet(dismiss, sheetState = rememberPlatformModalBottomSheetState()) {
        LazyColumn(Modifier.fillMaxWidth().fillMaxHeight(0.65F).padding(horizontal = 16.dp)) {
            item {
                Row(
                    Modifier.fillMaxWidth()
                        .triStateToggleable(selectAllState, role = Role.Checkbox) {
                            hiddenRailOperators = if (allSelected) hiddenRailOperators + data.operators.keys
                                else hiddenRailOperators - data.operators.keys
                        }.padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TriStateCheckbox(selectAllState, onClick = null)
                    Text("Select all")
                }
            }
            items(data.operators.entries.sortedBy { it.value.name }, key = { it.key }) { (id, operator) ->
                val checked = id in visible
                Row(
                    Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox) {
                        hiddenRailOperators = if (it) hiddenRailOperators - id else hiddenRailOperators + id
                    }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Checkbox(checked, onCheckedChange = null)
                    Canvas(Modifier.size(16.dp)) { drawCircle(operator.mapColor()) }
                    Text(operator.name)
                }
            }
            item {
                Text(
                    "Rail timetables: Rail Delivery Group via GB Transit. Stations: Department for Transport, NaPTAN.",
                    Modifier.padding(top = 12.dp, bottom = 4.dp),
                    style = MaterialTheme.typography.bodySmall
                )
                if (data.trackSource != null) Text(
                    "Track geometry © OpenStreetMap contributors",
                    Modifier.clickable { uriHandler.openUri("https://www.openstreetmap.org/copyright") }
                        .padding(bottom = 12.dp),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
