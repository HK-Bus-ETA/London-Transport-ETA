package com.loohp.londontransporteta.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import com.loohp.londontransporteta.appcontext.ScreenState
import com.loohp.londontransporteta.appcontext.isDarkMode
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.compose.collectAsStateMultiplatform
import com.loohp.londontransporteta.compose.platformBackgroundColor

@JsFun(DRAW_NATIONAL_RAIL_LEAFLET)
private external fun drawNationalRail(map: JsAny, features: String, onSelect: (String) -> Unit, onLongPress: (String) -> Unit)

@JsFun(SET_RAIL_PULSE_LEAFLET)
private external fun updateRailStationPulse(map: JsAny, slot: String, lat: Double, lng: Double, color: String)

@JsFun("(map, lat, lng) => map.flyTo([lat, lng], Math.max(14, map.getZoom()), {duration: 0.5})")
private external fun panNationalRail(map: JsAny, lat: Double, lng: Double)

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
    val shouldHide by ScreenState.hasInterruptElement.collectAsStateMultiplatform()
    val dark = Shared.theme.isDarkMode
    val background = platformBackgroundColor.toArgb()
    val map = rememberWebMap(dark, background) {}
    val selected = rememberUpdatedState(onStationSelected)
    val longPressed = rememberUpdatedState(onStationLongPressed)
    var appliedPan by remember(map) { mutableStateOf<RailMapPan?>(null) }
    val features = rememberLeafletRailFeatures(data, visibleOperators, stations)
    LaunchedEffect(map) { map.enableNationalRail() }
    LaunchedEffect(map, dark, background) { map.reloadTiles(dark, background) }
    LaunchedEffect(map, features) {
        drawNationalRail(map.map, features, { selected.value(it) }, { longPressed.value(it) })
    }
    LaunchedEffect(map, nearest, starting, visible, shouldHide) {
        val blue = nearest.takeIf { visible && !shouldHide }
        val green = starting.takeIf { visible && !shouldHide }
        updateRailStationPulse(map.map, "nearestRailPulse", blue?.lat ?: Double.NaN, blue?.lng ?: Double.NaN, NEAREST_RAIL_STATION_COLOR_CSS)
        updateRailStationPulse(map.map, "startingRailPulse", green?.lat ?: Double.NaN, green?.lng ?: Double.NaN, STARTING_RAIL_STATION_COLOR_CSS)
    }
    LaunchedEffect(map, visible, shouldHide) {
        map.setRailVisible(visible && !shouldHide)
    }
    LaunchedEffect(map, pan, visible) {
        if (visible && pan != null && pan != appliedPan) {
            panNationalRail(map.map, pan.station.lat, pan.station.lng)
            appliedPan = pan
        }
    }
    DisposableEffect(map) { onDispose { map.remove() } }
    WebMapContainer(map)
}
