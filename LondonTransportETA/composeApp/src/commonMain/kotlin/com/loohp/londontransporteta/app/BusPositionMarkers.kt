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

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.loohp.londontransporteta.common.objects.Coordinates
import com.loohp.londontransporteta.common.utils.currentEpochSeconds
import com.loohp.londontransporteta.common.utils.getJSONResponse
import com.loohp.londontransporteta.common.utils.minuteUnit
import io.ktor.http.URLBuilder
import io.ktor.http.path
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val PRODUCTION_BUS_POSITIONS_URL = "https://live.londontransporteta.co.uk"
private const val BUS_POSITION_FRESH_SECONDS = 120
private const val BUS_POSITION_MAX_AGE_SECONDS = 15 * 60
internal const val LIVE_BUS_MARKER_COLOR = 0xFFAD1424
internal const val STALE_BUS_MARKER_COLOR = 0xFF62666E

@Serializable
internal data class BusPosition(
    val id: String,
    val registration: String? = null,
    val direction: String? = null,
    val lat: Double,
    val lng: Double,
    val recordedAt: Long,
    val model: String? = null,
    val powertrain: String? = null
) {
    val location: Coordinates get() = Coordinates(lat, lng)
}

@Serializable
private data class BusPositionResponse(val vehicles: List<BusPosition>)

@Serializable
data class BusMapMarker(
    val id: String,
    val routeNumber: String,
    val registration: String,
    val lat: Double,
    val lng: Double,
    val ageLabel: String,
    val stale: Boolean,
    val details: List<String> = emptyList()
) {
    val location: Coordinates get() = Coordinates(lat, lng)
    val popupText: String get() = (details + ageLabel).joinToString("\n")
}

@Composable
internal fun rememberBusPositionMarkers(routeNumber: String?, direction: String): List<BusMapMarker> {
    if (routeNumber == null) return emptyList()
    val requestUrl = remember(routeNumber) {
        URLBuilder(PRODUCTION_BUS_POSITIONS_URL).apply {
            path("bus-positions", routeNumber.uppercase())
        }.buildString()
    }
    val positions by produceState(emptyList<BusPosition>(), requestUrl) {
        value = emptyList()
        while (isActive) {
            val response = withTimeoutOrNull(9_000) { getJSONResponse<BusPositionResponse>(requestUrl) }
            if (response != null) {
                value = response.vehicles.filter {
                    it.lat in -90.0..90.0 && it.lng in -180.0..180.0 && it.recordedAt > 0
                }.distinctBy { it.id }
            }
            delay(15_000)
        }
    }
    var now by remember(requestUrl) { mutableStateOf(currentEpochSeconds) }
    LaunchedEffect(requestUrl, positions.isNotEmpty()) {
        while (positions.isNotEmpty()) {
            now = currentEpochSeconds
            delay(5_000)
        }
    }
    return remember(positions, now, routeNumber, direction) {
        positions.mapNotNull { bus ->
            val age = (now - bus.recordedAt).coerceAtLeast(0)
            if (bus.direction != direction || age > BUS_POSITION_MAX_AGE_SECONDS) return@mapNotNull null
            val ago = when {
                age < 5 -> "just now"
                age < 60 -> "$age seconds ago"
                age < 3600 -> (age / 60).let { "$it ${minuteUnit(it)} ago" }
                else -> (age / 3600).let { if (it == 1L) "1 hour ago" else "$it hours ago" }
            }
            BusMapMarker(
                bus.id, routeNumber, bus.registration ?: "Registration unavailable",
                bus.lat, bus.lng, "Updated $ago", age >= BUS_POSITION_FRESH_SECONDS,
                details = listOfNotNull(
                    bus.model?.takeIf { it.isNotBlank() },
                    bus.powertrain?.takeIf { it.isNotBlank() }
                )
            )
        }
    }
}

internal suspend fun animateBusMarker(start: Coordinates, target: Coordinates, move: (Coordinates) -> Unit) {
    if (start == target) return
    if (start.distance(target) > 1.0) {
        move(target)
        return
    }
    animate(0F, 1F, animationSpec = tween(480)) { progress, _ ->
        move(Coordinates(
            start.lat + (target.lat - start.lat) * progress,
            start.lng + (target.lng - start.lng) * progress
        ))
    }
}

internal fun busMarkersJson(markers: List<BusMapMarker>): String = Json.encodeToString(markers)

// Kotlin/Wasm calls the function directly, and the native Leaflet webviews evaluate the same function.
internal const val UPDATE_LEAFLET_BUS_MARKERS = """
(map, raw) => {
    const buses = JSON.parse(raw);
    const markers = map.londonBusMarkers || (map.londonBusMarkers = new Map());
    const visible = new Set(buses.map(bus => bus.id));
    const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    for (const [id, entry] of markers) {
        if (!visible.has(id)) {
            cancelAnimationFrame(entry.frame);
            entry.marker.remove();
            markers.delete(id);
        }
    }
    function popup(bus) {
        const content = document.createElement('div');
        const registration = document.createElement('strong');
        registration.textContent = bus.registration;
        content.append(registration);
        for (const text of [...(bus.details || []), bus.ageLabel]) {
            const line = document.createElement('div');
            line.textContent = text;
            content.append(line);
        }
        return content;
    }
    for (const bus of buses) {
        const target = L.latLng(bus.lat, bus.lng);
        let entry = markers.get(bus.id);
        const color = bus.stale ? '#62666e' : '#ad1424';
        if (!entry || entry.color !== color || entry.routeNumber !== bus.routeNumber) {
            const badge = document.createElement('div');
            badge.textContent = bus.routeNumber;
            badge.style.cssText = 'box-sizing:border-box;display:grid;place-items:center;width:32px;height:32px;' +
                'border:2px solid white;border-radius:50%;color:white;box-shadow:0 1px 3px #0007;' +
                'font:bold ' + (bus.routeNumber.length > 3 ? '9' : '12') + 'px sans-serif;background:' + color;
            const icon = L.divIcon({className: '', html: badge, iconSize: [32, 32], iconAnchor: [16, 16], popupAnchor: [0, -13]});
            if (!entry) {
                const marker = L.marker(target, {icon, zIndexOffset: 1000, alt: 'Bus ' + bus.routeNumber}).addTo(map);
                marker.bindPopup(popup(bus));
                entry = {marker, target, frame: 0};
                markers.set(bus.id, entry);
            } else {
                entry.marker.setIcon(icon);
            }
            entry.color = color;
            entry.routeNumber = bus.routeNumber;
        }
        const popupKey = JSON.stringify([bus.registration, bus.details, bus.ageLabel]);
        if (entry.popupKey !== popupKey) {
            entry.marker.setPopupContent(popup(bus));
            entry.popupKey = popupKey;
        }
        if (entry.target.equals(target)) continue;
        entry.target = target;
        cancelAnimationFrame(entry.frame);
        const start = entry.marker.getLatLng();
        if (reduceMotion || start.distanceTo(target) > 1000) {
            entry.marker.setLatLng(target);
            continue;
        }
        const started = performance.now();
        function frame(now) {
            const t = Math.min(1, (now - started) / 480);
            const progress = t * t * (3 - 2 * t);
            entry.marker.setLatLng([
                start.lat + (target.lat - start.lat) * progress,
                start.lng + (target.lng - start.lng) * progress
            ]);
            if (t < 1) entry.frame = requestAnimationFrame(frame);
        }
        entry.frame = requestAnimationFrame(frame);
    }
}
"""
