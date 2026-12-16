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

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import com.loohp.londontransporteta.appcontext.ScreenState
import com.loohp.londontransporteta.appcontext.isDarkMode
import com.loohp.londontransporteta.common.appcontext.AppActiveContext
import com.loohp.londontransporteta.common.objects.Coordinates
import com.loohp.londontransporteta.common.objects.isTrain
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.common.utils.Stable
import com.loohp.londontransporteta.compose.ChangedEffect
import com.loohp.londontransporteta.compose.LanguageDarkModeChangeEffect
import com.loohp.londontransporteta.compose.collectAsStateMultiplatform
import com.loohp.londontransporteta.compose.platformBackgroundColor
import com.loohp.londontransporteta.utils.closenessTo
import com.loohp.londontransporteta.utils.mapRouteColor
import com.loohp.londontransporteta.utils.getOperatorColor
import com.loohp.londontransporteta.utils.pathsInRouteDirection
import com.loohp.londontransporteta.utils.toHexString
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.launch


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
    val shouldHide by ScreenState.hasInterruptElement.collectAsStateMultiplatform()

    val closures = rememberMapBusStopClosures(sections)
    val stopNames = remember(sections, closures) {
        sections.mapIndexed { sectionIndex, section ->
            section.waypoints.stops.mapIndexed { index, stop ->
                mapStopCalloutHtml(stop.name[Shared.language], stop.remark?.get(Shared.language), closures[sectionIndex][index])
            }.joinToString("\u0000")
        }
    }
    val stopsJsArrays by remember(sections) { derivedStateOf { sections.map { s -> s.waypoints.stops.joinToString("\u0000") { "${it.location.lat}\u0000${it.location.lng}" } } } }
    val pathsJsArrays by remember(sections) { derivedStateOf { sections.map { s -> s.waypoints.pathsInRouteDirection().joinToString("\u0000") { path -> path.joinToString(separator = "|") { "${it.lat}|${it.lng}" } } } } }
    val darkMode = Shared.theme.isDarkMode
    val pathColors = remember(sections, darkMode) { sections.map { it.waypoints.mapRouteColor(darkMode) } }
    val iconFiles = remember(sections) {
        sections.map { if (it.waypoints.co.isTrain) "rail_stop.svg" else "bus_tfl.svg" }
    }
    val anchors = remember { sections.map { s -> if (s.waypoints.co.isTrain) Offset(0.5F, 0.5F) else Offset(0.5F, 1.0F) } }
    var selectedStop by selectedStopState
    var selectedSection by selectedSectionState
    val indexMap by remember(sections) { derivedStateOf { sections.map { s -> s.waypoints.buildStopListMapping(instance, s.stops) } } }
    val scope = rememberCoroutineScope()
    val backgroundColor = platformBackgroundColor
    var sizeToggle by sizeToggleState

    val webMap = rememberWebMap(
        darkMode = Shared.theme.isDarkMode,
        backgroundColor = backgroundColor.toArgb(),
        sizeToggleCallback = { sizeToggle = it }
    )

    LaunchedEffect (useSizeToggle, sizeToggle) {
        webMap.setUseSizeToggleContainer(useSizeToggle, sizeToggle)
    }

    LaunchedEffect (sections, stopNames, closures) {
        webMap.show()
        webMap.clearMarkings()
        for ((index, section) in sections.withIndex()) {
            val colorHex = pathColors[index].toHexString()
            val clearness = pathColors[index].closenessTo(Color(0xFFFDE293))
            val (outlineHex, outlineOpacity) = if (clearness > 0.8F) { Color.Blue.toHexString() to ((clearness - 0.8) / 0.05).toFloat() } else null to 0F
            webMap.addMarkings(stopsJsArrays[index], stopNames[index], pathsJsArrays[index], colorHex, 1F, outlineHex, outlineOpacity, "assets/${iconFiles[index]}", closures[index].mapIndexedNotNull { stop, closure -> stop.takeIf { closure != null } }.joinToString(","), anchors[index].x, anchors[index].y, indexMap[index].joinToString(separator = ","), !section.waypoints.co.isTrain) {
                scope.launch {
                    selectedSection = index
                    selectedStop = indexMap[index][it] + 1
                }
            }
        }
    }
    LaunchedEffect (pathColors) {
        for ((index, pathColor) in pathColors.withIndex()) {
            val colorHex = pathColor.toHexString()
            val clearness = pathColor.closenessTo(Color(0xFFFDE293))
            val (outlineHex, outlineOpacity) = if (clearness > 0.8F) { Color.Blue.toHexString() to ((clearness - 0.8) / 0.05).toFloat() } else null to 0F
            webMap.updateLineColor(index, colorHex, 1F, outlineHex, outlineOpacity)
        }
    }
    LaunchedEffect (selectedSection, selectedStop) {
        webMap.show()
        val location = sections[selectedSection].stops[selectedStop - 1].stop.location
        webMap.mapFlyTo(location.lat, location.lng)
    }
    LaunchedEffect(webMap, busMarkers) {
        if (webMap.valid) updateLeafletBusMarkers(webMap.map, busMarkersJson(busMarkers))
    }
    DisposableEffect(webMap) {
        onDispose {
            if (webMap.valid) updateLeafletBusMarkers(webMap.map, "[]")
            webMap.remove()
        }
    }
    LaunchedEffect (shouldHide) {
        if (shouldHide) {
            webMap.hide()
        } else {
            webMap.show()
        }
    }
    LanguageDarkModeChangeEffect { _, darkMode ->
        webMap.reloadTiles(darkMode, backgroundColor.toArgb())
    }
    ChangedEffect (selectedSection, selectedStop) {
        val index = indexMap[selectedSection].indexOf(selectedStop - 1)
        if (index >= 0) {
            webMap.showMarker(selectedSection, index)
        }
    }

    WebMapContainer(webMap)
}

@Composable
actual fun MapSelectInterface(
    instance: AppActiveContext,
    initialPosition: Coordinates,
    currentRadius: Float,
    busStops: List<NearbyBusStopMarker>,
    onMove: (Coordinates, Float) -> Unit
) {
    val shouldHide by ScreenState.hasInterruptElement.collectAsStateMultiplatform()
    var position by remember { mutableStateOf(initialPosition) }
    var init by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val backgroundColor = platformBackgroundColor

    val webMap = rememberWebMap(
        darkMode = Shared.theme.isDarkMode,
        backgroundColor = backgroundColor.toArgb(),
        sizeToggleCallback = { /* do nothing */ }
    )

    LaunchedEffect (Unit) {
        webMap.show()
        webMap.startSelect(initialPosition.lat, initialPosition.lng, currentRadius) { lat, lng, zoom ->
            scope.launch {
                val pos = Coordinates(lat, lng)
                position = pos
                onMove.invoke(position, zoom.toFloat())
            }
        }
        init = true
    }
    LaunchedEffect (position, currentRadius) {
        webMap.show()
        webMap.updateSelect(position.lat, position.lng, currentRadius * 1000F)
    }
    LaunchedEffect(busStops) {
        webMap.updateNearbyBusStops(busStops.nearbyBusStopsJson())
    }
    LaunchedEffect (initialPosition) {
        if (init) {
            webMap.flyToSelect(initialPosition.lat, initialPosition.lng)
        }
    }
    DisposableEffect (Unit) {
        onDispose { webMap.remove() }
    }
    LaunchedEffect (shouldHide) {
        if (shouldHide) {
            webMap.hide()
        } else {
            webMap.show()
        }
    }
    LanguageDarkModeChangeEffect { _, darkMode ->
        webMap.reloadTiles(darkMode, backgroundColor.toArgb())
    }

    WebMapContainer(webMap)
}

@Suppress("NOTHING_TO_INLINE")
@Composable
inline fun rememberWebMap(
    darkMode: Boolean,
    backgroundColor: Int,
    noinline sizeToggleCallback: (Boolean) -> Unit
): WebMap = remember { WebMap(darkMode, backgroundColor, sizeToggleCallback) }

@OptIn(ExperimentalComposeUiApi::class)
@Suppress("NOTHING_TO_INLINE")
@Composable
inline fun WebMapContainer(webMap: WebMap) {
    val density = LocalDensity.current
    Spacer(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned {
                if (webMap.valid) {
                    val size = it.size
                    val pos = it.positionInRoot()
                    webMap.setMapPosition(
                        x = pos.x / density.density,
                        y = pos.y / density.density,
                        width = size.width.toFloat() / density.density,
                        height = size.height.toFloat() / density.density
                    )
                }
            }
    )
}

actual val isMapOverlayAlwaysOnTop: Boolean = true

@JsFun(UPDATE_LEAFLET_BUS_MARKERS)
private external fun updateLeafletBusMarkers(map: JsAny, busMarkers: String)

@Stable
external class WebMap(
    darkMode: Boolean,
    backgroundColor: Int,
    sizeToggleCallback: (Boolean) -> Unit
): JsAny {
    val valid: Boolean
    val map: JsAny
    fun getMapElementId(): String
    fun setUseSizeToggleContainer(useSizeToggle: Boolean, sizeToggleIsLarge: Boolean)
    fun enableNationalRail()
    fun setRailVisible(visible: Boolean)
    fun reloadTiles(darkMode: Boolean, backgroundColor: Int)
    fun remove()
    fun setMapPosition(x: Float, y: Float, width: Float, height: Float)
    fun show()
    fun hide()
    fun startSelect(lat: Double, lng: Double, radius: Float, onMoveCallback: (Double, Double, Double) -> Unit)
    fun flyToSelect(lat: Double, lng: Double)
    fun updateSelect(lat: Double, lng: Double, radius: Float)
    fun updateNearbyBusStops(stops: String)
    fun clearMarkings()
    fun addMarkings(stopsJsArray: String, stopNamesJsArray: String, pathsJsArray: String, colorHex: String, opacity: Float, outlineHex: String?, outlineOpacity: Float, iconFile: String, closedStopIndices: String, anchorX: Float, anchorY: Float, indexMap: String, shouldShowStopIndex: Boolean, selectStopCallback: (Int) -> Unit)
    fun updateLineColor(sectionIndex: Int, colorHex: String, opacity: Float, outlineHex: String?, outlineOpacity: Float)
    fun mapFlyTo(lat: Double, lng: Double)
    fun showMarker(sectionIndex: Int, stopIndex: Int)
}
