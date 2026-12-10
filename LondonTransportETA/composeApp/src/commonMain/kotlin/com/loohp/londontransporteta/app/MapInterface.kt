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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import com.loohp.londontransporteta.common.appcontext.AppActiveContext
import com.loohp.londontransporteta.common.appcontext.AppContext
import com.loohp.londontransporteta.common.objects.Operator
import com.loohp.londontransporteta.common.objects.Coordinates
import com.loohp.londontransporteta.common.objects.Route
import com.loohp.londontransporteta.common.objects.RouteWaypoints
import com.loohp.londontransporteta.common.objects.asStop
import com.loohp.londontransporteta.common.objects.getCircularPivotIndex
import com.loohp.londontransporteta.common.shared.Registry
import com.loohp.londontransporteta.common.shared.LondonBusStopClosure
import com.loohp.londontransporteta.common.shared.LondonBusStopClosures
import androidx.compose.runtime.getValue
import com.loohp.londontransporteta.compose.collectAsStateMultiplatform
import com.loohp.londontransporteta.common.utils.Immutable
import com.loohp.londontransporteta.common.utils.buildImmutableList
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonArray
import kotlinx.serialization.json.buildJsonArray


@Immutable
data class MapRouteSection(
    val waypoints: RouteWaypoints,
    val stops: List<Registry.StopData>,
)

@Composable
fun MapRouteInterface(
    instance: AppActiveContext,
    waypoints: RouteWaypoints,
    stops: ImmutableList<Registry.StopData>,
    selectedStopState: MutableIntState,
    useSizeToggle: Boolean,
    sizeToggleState: MutableState<Boolean>,
    mapVisible: Boolean,
    routeDirection: String
) {
    val sections = remember(waypoints, stops) {
        persistentListOf(MapRouteSection(waypoints, stops))
    }
    val selectedSectionState = remember { mutableIntStateOf(0) }
    val routeNumber = waypoints.routeNumber.takeIf { mapVisible && waypoints.co == Operator.BUSES }
    val busMarkers = key(routeNumber) { rememberBusPositionMarkers(routeNumber, routeDirection) }
    MapRouteInterface(
        instance = instance,
        sections = sections,
        selectedStopState = selectedStopState,
        selectedSectionState = selectedSectionState,
        useSizeToggle = useSizeToggle,
        sizeToggleState = sizeToggleState,
        busMarkers = busMarkers
    )
}

@Composable
expect fun MapRouteInterface(
    instance: AppActiveContext,
    sections: ImmutableList<MapRouteSection>,
    selectedStopState: MutableIntState,
    selectedSectionState: MutableIntState,
    useSizeToggle: Boolean,
    sizeToggleState: MutableState<Boolean>,
    busMarkers: List<BusMapMarker>
)

@Composable
expect fun MapSelectInterface(
    instance: AppActiveContext,
    initialPosition: Coordinates,
    currentRadius: Float,
    busStops: List<NearbyBusStopMarker>,
    onMove: (Coordinates, Float) -> Unit
)

@Immutable
data class NearbyBusStopMarker(val id: String, val location: Coordinates, val letter: String)

internal const val NEARBY_BUS_STOP_RED = 0xFFD41B29

internal fun List<NearbyBusStopMarker>.nearbyBusStopsJson(): String = buildJsonArray {
    for (stop in this@nearbyBusStopsJson) {
        addJsonArray {
            add(stop.location.lat)
            add(stop.location.lng)
            add(stop.letter)
        }
    }
}.toString()

internal fun List<NearbyBusStopMarker>.nearbyBusStopsLeafletScript(): String = """
    (() => {
        if (!map.nearbyBusStopLayer) map.nearbyBusStopLayer = L.layerGroup().addTo(map);
        map.nearbyBusStopLayer.clearLayers();
        for (const [lat, lng, letter] of ${nearbyBusStopsJson()}) {
            const badge = document.createElement('span');
            badge.style.cssText = 'display:grid;place-items:center;width:20px;height:20px;box-sizing:border-box;border:1px solid white;border-radius:50%;background:#d41b29;color:white;font:bold 10px sans-serif';
            badge.textContent = letter;
            if (!letter) {
                badge.style.backgroundImage = 'linear-gradient(white, white), radial-gradient(circle, transparent 3.4px, white 3.5px, white 4.9px, transparent 5px)';
                badge.style.backgroundSize = '12px 2px, 10px 10px';
                badge.style.backgroundPosition = 'center';
                badge.style.backgroundRepeat = 'no-repeat';
            }
            L.marker([lat, lng], {
                icon: L.divIcon({html: badge, className: '', iconSize: [20, 20], iconAnchor: [10, 10]}),
                interactive: false
            }).addTo(map.nearbyBusStopLayer);
        }
    })();
""".trimIndent()

expect val isMapOverlayAlwaysOnTop: Boolean

fun RouteWaypoints.buildStopListMapping(context: AppContext, allStops: List<Registry.StopData>): ImmutableList<Int> {
    return buildImmutableList {
        var waypointStopIndex = 0
        for ((index, stopData) in allStops.withIndex().drop(firstStopIndexOffset)) {
            val waypointStop = stops.getOrNull(waypointStopIndex)?: break
            if (waypointStop == stopData.stop || stopData.mergedStopIds.keys.any { it.asStop(context) == waypointStop }) {
                add(index)
                waypointStopIndex++
            }
        }
    }
}

fun Route.isStopOnOtherSideOfPivot(stopIndex: Int, selectedStop: Int, allStops: List<Registry.StopData>, indexMap: ImmutableList<Int>): Boolean {
    val pivotIndex = ((getCircularPivotIndex(allStops) - 1) downTo 0).asSequence().map { indexMap.indexOf(it) }.firstOrNull { it >= 0 }?: return false
    if (pivotIndex == stopIndex) return false
    val selectedIndex = ((selectedStop - 1) downTo 0).asSequence().map { indexMap.indexOf(it) }.firstOrNull { it >= 0 }?: 0
    val selectedAfterPivot = selectedIndex >= pivotIndex
    val stopAfterPivot = stopIndex >= pivotIndex
    return selectedAfterPivot != stopAfterPivot
}
@Composable
internal fun rememberBusStopClosure(co: Operator, stopId: String?, routeNumber: String): LondonBusStopClosure? {
    if (co !== Operator.BUSES || stopId == null) return null
    val closures by LondonBusStopClosures.state.collectAsStateMultiplatform()
    return closures.status(stopId, routeNumber)
}

@Composable
internal fun rememberMapBusStopClosures(sections: List<MapRouteSection>): List<List<LondonBusStopClosure?>> {
    if (sections.none { it.waypoints.co === Operator.BUSES }) {
        return remember(sections) { sections.map { section -> List(section.waypoints.stops.size) { null } } }
    }
    val closures by LondonBusStopClosures.state.collectAsStateMultiplatform()
    return remember(sections, closures) {
        sections.map { (waypoints) ->
            List(waypoints.stops.size) { index ->
                if (waypoints.co === Operator.BUSES) {
                    waypoints.stopIds.getOrNull(index)?.let { closures.status(it, waypoints.routeNumber) }
                } else null
            }
        }
    }
}

internal fun String.withClosureLabel(closure: LondonBusStopClosure?): String =
    if (closure == null) this else "$this (${closure.label})"

internal fun mapStopCalloutHtml(name: String, remark: String?, closure: LondonBusStopClosure?): String = buildString {
    append("<b>")
    appendMapCalloutText(name, strike = closure != null)
    if (closure != null) appendMapCalloutText(" (${closure.label})", strike = false)
    append("</b>")
    if (!remark.isNullOrEmpty()) {
        append("<br><small>")
        appendMapCalloutText(remark, strike = closure != null)
        append("</small>")
    }
}

private fun StringBuilder.appendMapCalloutText(text: String, strike: Boolean) {
    if (strike) append("<s>")
    append(text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"))
    if (strike) append("</s>")
}
