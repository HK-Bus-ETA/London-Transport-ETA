package com.loohp.londontransporteta.app

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.loohp.londontransporteta.appcontext.ComposePlatform
import com.loohp.londontransporteta.appcontext.composePlatform
import com.loohp.londontransporteta.common.appcontext.AppActiveContext
import com.loohp.londontransporteta.common.objects.Coordinates
import com.loohp.londontransporteta.common.shared.Registry
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.common.utils.JsonIgnoreUnknownKeys
import com.loohp.londontransporteta.common.utils.LocationPriority
import com.loohp.londontransporteta.common.utils.getJSONResponse
import com.loohp.londontransporteta.compose.PauseEffect
import com.loohp.londontransporteta.compose.PlatformAlertDialog
import com.loohp.londontransporteta.compose.PlatformFloatingActionButton
import com.loohp.londontransporteta.compose.PlatformIcons
import com.loohp.londontransporteta.compose.PlatformModalBottomSheet
import com.loohp.londontransporteta.compose.PlatformTab
import com.loohp.londontransporteta.compose.PlatformTabRow
import com.loohp.londontransporteta.compose.RestartEffect
import com.loohp.londontransporteta.compose.Search
import com.loohp.londontransporteta.compose.Signal
import com.loohp.londontransporteta.compose.plainTooltip
import com.loohp.londontransporteta.compose.rememberPlatformModalBottomSheetState
import com.loohp.londontransporteta.utils.checkLocationPermission
import com.loohp.londontransporteta.utils.dp
import com.loohp.londontransporteta.utils.getGPSLocation
import com.loohp.londontransporteta.utils.lastLocation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import londontransporteta.composeapp.generated.resources.Res
import londontransporteta.composeapp.generated.resources.london_rail_roundel
import londontransporteta.composeapp.generated.resources.national_rail_double_arrow
import org.jetbrains.compose.resources.painterResource

private const val RAIL_MAP_FILE = "national-rail-geo-map.json"
private const val RECENT_STATION_LIMIT = 8
private val stationSearchWhitespace = Regex(" +")

@Serializable
internal data class GeoRailMap(
    val operators: Map<String, GeoRailOperator>,
    val segments: List<GeoRailSegment>,
    val stations: List<GeoRailStation>,
    val trackSource: String? = null,
    val trackGeometryVersion: Int = 1
)

@Serializable
internal data class GeoRailOperator(val name: String, val color: String) {
    fun mapColor(): Color = Color(0xFF000000L or (color.toLongOrNull(16) ?: 0x42566BL))
}

@Serializable
internal data class GeoRailSegment(
    val operators: List<String>,
    val points: List<List<Double>>,
    val endpoints: List<List<Double>>? = null
)

@Serializable
internal data class GeoRailStation(
    val lat: Double,
    val lng: Double,
    val board: NationalRailMapStation,
    val operators: List<String> = emptyList()
)

internal data class RailMapPan(val sequence: Int, val station: GeoRailStation)

internal const val NEAREST_RAIL_STATION_COLOR_CSS = "#199fff"
internal const val STARTING_RAIL_STATION_COLOR_CSS = "#53ff19"
internal val nearestRailStationColor = Color(0xFF199FFF)
internal val startingRailStationColor = Color(0xFF53FF19)
internal const val RAIL_PULSE_MIN_RADIUS = 30
internal const val RAIL_PULSE_MAX_RADIUS = 42
internal const val RAIL_PULSE_DURATION_MS = 1000
internal const val RAIL_PULSE_STROKE = 3
internal const val RAIL_PULSE_FILL_ALPHA = 0.3F

@Composable
internal fun rememberRailStationPulseRadius() = rememberInfiniteTransition(label = "Station marker").animateFloat(
    initialValue = RAIL_PULSE_MIN_RADIUS.toFloat(),
    targetValue = RAIL_PULSE_MAX_RADIUS.toFloat(),
    animationSpec = infiniteRepeatable(tween(RAIL_PULSE_DURATION_MS, easing = LinearEasing), RepeatMode.Reverse),
    label = "Station marker radius"
)

@Composable
internal fun rememberRailMapLocation(instance: AppActiveContext, active: Boolean): Coordinates? {
    var location by remember { mutableStateOf(lastLocation?.location) }
    var allowed by remember { mutableStateOf(false) }
    LaunchedEffect(instance, active) {
        if (active) checkLocationPermission(instance, askIfNotGranted = false) { allowed = it }
    }
    LaunchedEffect(instance, active, allowed) {
        while (active && allowed) {
            getGPSLocation(instance, LocationPriority.FASTER).await()?.location?.let { location = it }
            delay(60_000)
        }
    }
    return location
}

@Composable
internal expect fun RailGeoBasemap(
    data: GeoRailMap,
    visibleOperators: Set<String>,
    stations: List<GeoRailStation>,
    nearest: GeoRailStation?,
    starting: GeoRailStation?,
    pan: RailMapPan?,
    visible: Boolean,
    onStationSelected: (String) -> Unit,
    onStationLongPressed: (String) -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LondonRailMapInterface(instance: AppActiveContext, isOnPage: Boolean, quickActionSignal: Signal) {
    val testMode by Shared.useExperimentalData.collectAsState()
    var fareOriginId by rememberSaveable { mutableStateOf<String?>(null) }
    var fareOriginName by rememberSaveable { mutableStateOf<String?>(null) }
    var fareOriginCrs by rememberSaveable { mutableStateOf<String?>(null) }
    val fareOrigin = fareOriginId?.let { RailFareStation(it, fareOriginName ?: it, fareOriginCrs) }
    val setFareOrigin: (RailFareStation) -> Unit = {
        fareOriginId = it.id
        fareOriginName = it.name
        fareOriginCrs = it.crs
    }
    if (!testMode) {
        TubeMapInterface(instance, isOnPage, fareOrigin, setFareOrigin)
        return
    }

    var selected by rememberSaveable { mutableStateOf(0) }
    var lastQuickActionSignal by remember { mutableStateOf(quickActionSignal) }
    LaunchedEffect(quickActionSignal, isOnPage) {
        val tapCount = quickActionSignal - lastQuickActionSignal
        lastQuickActionSignal = quickActionSignal
        if (isOnPage && tapCount % 2 != 0) {
            selected = 1 - selected
        }
    }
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
                    Icon(painterResource(Res.drawable.national_rail_double_arrow), null,
                        Modifier.size(18.sp.dp), tint = Color.Unspecified)
                }
            )
        }
        Box(Modifier.weight(1F).fillMaxWidth()) {
            stateHolder.SaveableStateProvider(selected) {
                if (selected == 0) TubeMapInterface(instance, isOnPage, fareOrigin, setFareOrigin)
                else NationalRailGeoMap(instance, isOnPage, fareOrigin, setFareOrigin)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NationalRailGeoMap(
    instance: AppActiveContext, isOnPage: Boolean, fareOrigin: RailFareStation?,
    setFareOrigin: (RailFareStation) -> Unit
) {
    val preferences by Shared.railMapPreferences.collectAsState()
    val registry = remember(instance) { Registry.getInstance(instance) }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var searchStation by rememberSaveable { mutableStateOf<String?>(null) }
    var pan by remember { mutableStateOf<RailMapPan?>(null) }
    val baseUrl = instance.londonCatalogueBaseUrl
    var data by remember { mutableStateOf<GeoRailMap?>(null) }
    var unavailable by remember { mutableStateOf(false) }
    var selectedStation by rememberSaveable { mutableStateOf<String?>(null) }
    var startingRequest by remember { mutableStateOf<String?>(null) }
    val fareCache = remember { RailFareCache() }
    var showOperators by rememberSaveable { mutableStateOf(false) }
    var appActive by remember { mutableStateOf(true) }
    RestartEffect { appActive = true }
    PauseEffect { appActive = false }
    LaunchedEffect(baseUrl) {
        val bundled = withContext(Dispatchers.Default) {
            runCatching {
                val json = Res.readBytes("files/rail-map/$RAIL_MAP_FILE").decodeToString()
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

    val visibleOperators = mapData.operators.keys - preferences.hiddenNationalRailOperators
    val visibleStations = remember(mapData, visibleOperators, searchStation) {
        mapData.stations.filter { station ->
            station.board.crs == searchStation || station.operators.any(visibleOperators::contains)
        }.sortedWith(compareByDescending<GeoRailStation> { it.board.crs == searchStation }
            .thenByDescending { it.operators.count(visibleOperators::contains) })
    }
    val deviceLocation = rememberRailMapLocation(instance, isOnPage && appActive)
    val location = if (composePlatform is ComposePlatform.DesktopPlatform) {
        Shared.lastNearbyLocation?.let { Coordinates(it.lat, it.lng) }
    } else deviceLocation
    val nearest = remember(location, visibleStations, visibleOperators) {
        location?.let { position ->
            visibleStations.asSequence()
                .filter { it.operators.any(visibleOperators::contains) }
                .minByOrNull { Coordinates(it.lat, it.lng).distance(position) }
        }
    }
    val starting = remember(fareOrigin, mapData) {
        fareOrigin?.let { origin ->
            val nameKey = railFareStationNameKey(origin.name)
            mapData.stations.firstOrNull { it.board.crs == origin.crs }
                ?: mapData.stations.firstOrNull { it.board.fareStopId?.let { id -> railFareSameStation(origin.id, id) } == true }
                ?: mapData.stations.singleOrNull { railFareStationNameKey(it.board.name) == nameKey }
        }
    }
    LaunchedEffect(startingRequest, isOnPage) {
        val board = mapData.stations.firstOrNull { it.board.crs == startingRequest }?.board
        if (board != null && isOnPage) {
            val origin = fareCache.nationalRailStation(board)
            ensureActive()
            origin?.let(setFareOrigin)
            startingRequest = null
        } else if (!isOnPage) {
            startingRequest = null
        }
    }
    val station = visibleStations.firstOrNull { it.board.crs == selectedStation }
    val mapVisible = isOnPage && !showOperators && !showSearch && station == null
    val map: @Composable () -> Unit = {
        RailGeoBasemap(
            data = mapData,
            visibleOperators = visibleOperators,
            stations = visibleStations,
            nearest = nearest.takeIf { appActive && it != starting },
            starting = starting?.takeIf(visibleStations::contains),
            pan = pan,
            visible = mapVisible,
            onStationSelected = {
                startingRequest = null
                selectedStation = it
            },
            onStationLongPressed = { startingRequest = it }
        )
    }
    val controls: @Composable (Modifier) -> Unit = { modifier ->
        Row(
            modifier = modifier.padding(10.dp).height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PlatformFloatingActionButton(
                modifier = Modifier.fillMaxHeight().plainTooltip("Search stations"),
                onClick = { showSearch = true }
            ) {
                Icon(PlatformIcons.Outlined.Search, contentDescription = "Search stations")
            }
            PlatformFloatingActionButton(onClick = { showOperators = true }) {
                Column(Modifier.padding(10.dp)) {
                    Text("Operators", style = MaterialTheme.typography.titleMedium)
                    Text("${visibleOperators.size} of ${mapData.operators.size} shown")
                }
            }
        }
    }
    if (composePlatform.browserEnvironment || composePlatform is ComposePlatform.DesktopPlatform) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.End) {
            Box(Modifier.weight(1F).fillMaxWidth()) { map() }
            controls(Modifier)
        }
    } else {
        Box(Modifier.fillMaxSize()) {
            map()
            controls(Modifier.align(Alignment.BottomEnd))
        }
    }

    if (isOnPage && station != null) {
        val board = station.board
        NationalRailGeoStationSheet(
            instance, board.copy(location = board.location ?: Coordinates(station.lat, station.lng)),
            active = isOnPage && appActive,
            fareOrigin = fareOrigin,
            setStarting = setFareOrigin,
            dismiss = { selectedStation = null }
        )
    }
    if (isOnPage && showOperators) {
        RailOperatorSheet(
            data = mapData,
            visible = visibleOperators,
            onVisibilityChanged = { operators, visible ->
                registry.updateRailMapPreferences(instance) { current ->
                    val hidden = current.hiddenNationalRailOperators
                    current.copy(hiddenNationalRailOperators = if (visible) hidden - operators else hidden + operators)
                }
                searchStation = null
            },
            dismiss = { showOperators = false }
        )
    }
    if (isOnPage && showSearch) {
        val searchEntries = remember(mapData.stations) {
            mapData.stations.map { station ->
                val code = station.board.crs
                RailStationSearchEntry(code, station.board.name, code, listOf(code), station)
            }
        }
        RailStationSearchDialog(searchEntries, preferences.recentNationalRailStations, "Station name or code", dismiss = { showSearch = false }) { result ->
            val code = result.id
            registry.updateRailMapPreferences(instance) { current ->
                current.copy(recentNationalRailStations = current.recentNationalRailStations.withRecentRailStation(code))
            }
            searchStation = code
            showSearch = false
            pan = RailMapPan((pan?.sequence ?: 0) + 1, result.station)
        }
    }
}

internal data class RailStationSearchEntry<T>(
    val id: String,
    val name: String,
    val detail: String?,
    val aliases: List<String>,
    val station: T
)

internal fun List<String>.withRecentRailStation(id: String): List<String> =
    (listOf(id) + filterNot { it == id }).take(RECENT_STATION_LIMIT)

@Composable
internal fun <T> RailStationSearchDialog(
    stations: List<RailStationSearchEntry<T>>,
    recentStations: List<String>,
    fieldLabel: String,
    dismiss: () -> Unit,
    onStationSelected: (RailStationSearchEntry<T>) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val stationsById = remember(stations) { stations.associateBy { it.id } }
    val searchable = remember(stations) {
        stations.sortedBy { it.name }.map { station ->
            station to (listOf(station.name) + station.aliases).map(String::stationSearchText).distinct()
        }
    }
    val search = query.stationSearchText()
    val results = remember(search, searchable, recentStations) {
        if (search.isEmpty()) {
            recentStations.mapNotNull(stationsById::get)
        } else {
            val words = search.split(' ')
            searchable.mapNotNull { (station, names) ->
                when {
                    search in names -> station to 0
                    names.any { it.startsWith(search) } -> station to 1
                    names.any { name -> words.all(name::contains) } -> station to 2
                    else -> null
                }
            }.sortedBy { it.second }.map { it.first }
        }
    }

    PlatformAlertDialog(
        onDismissRequest = { dismiss() },
        confirmButton = { Text("Close") },
        onConfirm = dismiss,
        title = { Text("Search stations") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    singleLine = true,
                    label = { Text(fieldLabel) }
                )
                LaunchedEffect(Unit) { focusRequester.requestFocus() }
                if (search.isEmpty() && results.isNotEmpty()) {
                    Text(
                        "Recent searches",
                        modifier = Modifier.padding(top = 6.dp),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                if (results.isEmpty() && search.isNotEmpty()) {
                    Text("No stations found", modifier = Modifier.padding(vertical = 8.dp))
                }
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 240.dp)) {
                    items(results, key = { it.id }) { station ->
                        Column(Modifier.fillMaxWidth().clickable { onStationSelected(station) }.padding(vertical = 10.dp)) {
                            Text(station.name, style = MaterialTheme.typography.bodyLarge)
                            station.detail?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
            }
        }
    )
}

private fun String.stationSearchText(): String =
    lowercase().replace("'", "").replace("’", "")
        .map { if (it.isLetterOrDigit()) it else ' ' }.joinToString("")
        .replace(stationSearchWhitespace, " ").trim()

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
                    stepFreeCategory = board.stepFreeCategory ?: stored.board.stepFreeCategory,
                    fareStopId = board.fareStopId ?: stored.board.fareStopId
                ).withPayAsYouGoFallback(stored.board)
            )
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RailOperatorSheet(
    data: GeoRailMap,
    visible: Set<String>,
    onVisibilityChanged: (Set<String>, Boolean) -> Unit,
    dismiss: () -> Unit
) {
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
                            onVisibilityChanged(data.operators.keys, !allSelected)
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
                        onVisibilityChanged(setOf(id), it)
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

@Serializable
internal data class LeafletRailTrack(val points: List<List<Double>>, val color: String, val width: Int)

@Serializable
internal data class LeafletRailStop(val code: String, val name: String, val lat: Double, val lng: Double)

@Serializable
internal data class LeafletRailFeatures(val tracks: List<LeafletRailTrack>, val stops: List<LeafletRailStop>)

@Composable
internal fun rememberLeafletRailFeatures(
    data: GeoRailMap,
    visibleOperators: Set<String>,
    stations: List<GeoRailStation>
): String {
    val tracks = remember(data, visibleOperators) {
        data.segments.flatMap { segment ->
            val visible = segment.operators.filter(visibleOperators::contains)
            visible.mapIndexed { index, id ->
                val color = data.operators.getValue(id).color
                val hex = color.takeIf { it.length == 6 && it.toLongOrNull(16) != null } ?: "42566B"
                LeafletRailTrack(segment.points, "#$hex", 4 + 3 * (visible.lastIndex - index))
            }
        }
    }
    return remember(tracks, stations) {
        kotlinx.serialization.json.Json.encodeToString(
            LeafletRailFeatures(tracks, stations.map { LeafletRailStop(it.board.crs, it.board.name, it.lat, it.lng) })
        )
    }
}

internal const val DRAW_NATIONAL_RAIL_LEAFLET = """
(map, features, onSelect, onLongPress) => {
    const data = JSON.parse(features);
    if (!map.nationalRailFeatures) {
        const layer = L.layerGroup().addTo(map);
        const rail = { layer, stops: [] };
        map.nationalRailFeatures = rail;
        rail.updateLabels = () => {
            const zoom = map.getZoom();
            const viewport = map.getSize();
            const occupied = [];
            const inView = zoom >= 12 ? rail.stops.map(entry => {
                const point = map.latLngToContainerPoint(entry.marker.getLatLng());
                return { ...entry, point };
            }).filter(({point}) => point.x >= 0 && point.y >= 0 && point.x < viewport.x && point.y < viewport.y) : [];
            const show = new Set();
            for (const {point} of inView) {
                occupied.push([point.x - 6, point.y - 6, point.x + 6, point.y + 6]);
            }
            for (const {point, marker, name} of inView) {
                const box = [point.x + 8, point.y - 10, point.x + 23 + name.length * 7, point.y + 10];
                if (box[2] > viewport.x || box[1] < 0 || box[3] > viewport.y) continue;
                if (occupied.some(other => box[0] < other[2] && box[2] > other[0] && box[1] < other[3] && box[3] > other[1])) continue;
                occupied.push(box);
                show.add(marker);
            }
            for (const {marker} of rail.stops) {
                if (show.has(marker)) marker.openTooltip();
                else marker.closeTooltip();
            }
        };
        map.on('moveend zoomend resize', rail.updateLabels);
    }
    const rail = map.nationalRailFeatures;
    rail.layer.clearLayers();
    for (const {points, color, width} of data.tracks) {
        L.polyline(points, {color, weight: width, interactive: false}).addTo(rail.layer);
    }
    rail.stops = data.stops.map(({code, name, lat, lng}) => {
        const label = document.createElement('span');
        label.textContent = name;
        const marker = L.circleMarker([lat, lng], {
            radius: 5, color: '#28313c', weight: 2, fillColor: '#ffffff', fillOpacity: 1
        }).addTo(rail.layer);
        marker.bindTooltip(label, {direction: 'right', offset: [7, 0], permanent: true});
        marker.on('click', () => onSelect(code));
        marker.on('contextmenu', event => {
            if (event.originalEvent) L.DomEvent.preventDefault(event.originalEvent);
            onLongPress(code);
        });
        return {marker, name};
    });
    rail.updateLabels();
}
"""

internal const val SET_RAIL_PULSE_LEAFLET = """
(map, slot, lat, lng, color) => {
    const current = map[slot];
    if (current && Number.isFinite(lat) && Number.isFinite(lng) && current.getLatLng().equals([lat, lng])) return;
    if (current) {
        current.remove();
        map[slot] = null;
    }
    if (!Number.isFinite(lat) || !Number.isFinite(lng)) return;
    const icon = L.divIcon({
        className: 'national-rail-station-pulse',
        iconSize: [90, 90],
        iconAnchor: [45, 45],
        html: '<svg viewBox="0 0 90 90" width="90" height="90" aria-hidden="true">' +
            '<circle cx="45" cy="45" r="$RAIL_PULSE_MIN_RADIUS" fill="' + color +
            '" stroke="' + color + '" fill-opacity="$RAIL_PULSE_FILL_ALPHA" stroke-width="$RAIL_PULSE_STROKE">' +
            '<animate attributeName="r" values="$RAIL_PULSE_MIN_RADIUS;$RAIL_PULSE_MAX_RADIUS;$RAIL_PULSE_MIN_RADIUS"' +
            ' dur="2s" repeatCount="indefinite"/></circle></svg>'
    });
    map[slot] = L.marker([lat, lng], {
        icon, interactive: false, keyboard: false
    }).addTo(map);
}
"""
