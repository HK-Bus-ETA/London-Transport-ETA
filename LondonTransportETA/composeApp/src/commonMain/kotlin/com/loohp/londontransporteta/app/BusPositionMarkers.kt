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
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.compose.collectAsStateMultiplatform
import io.ktor.http.URLBuilder
import io.ktor.http.path
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import londontransporteta.composeapp.generated.resources.Res
import kotlin.io.encoding.Base64

@Composable
internal fun rememberLeafletAppFontScript(): String {
    val useMetropolitanFont by Shared.useMetropolitanFont.collectAsStateMultiplatform()
    val fontData by produceState<String?>(null) {
        value = Base64.encode(Res.readBytes("font/metropolitan_line_regular.ttf"))
    }
    val css = if (useMetropolitanFont && fontData != null) {
        "@font-face { font-family: MetropolitanLine; src: url(data:font/ttf;base64,$fontData) format('truetype'); } " +
            ":root { --london-map-font: MetropolitanLine, sans-serif; } " +
            ".leaflet-container { font-family: var(--london-map-font); }"
    } else {
        ""
    }
    return """
        (() => {
            let style = document.getElementById('london-map-font');
            if (!style) {
                style = document.createElement('style');
                style.id = 'london-map-font';
                document.head.appendChild(style);
            }
            style.textContent = ${Json.encodeToString(css)};
        })();
    """.trimIndent()
}

private const val PRODUCTION_BUS_POSITIONS_URL = "https://live.londontransporteta.co.uk"
private const val BUS_MARKER_ANIMATION_MS = 480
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
    val powertrain: String? = null,
    val bearing: Double? = null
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
    val details: List<String> = emptyList(),
    val bearing: Double? = null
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
                ),
                bearing = bus.bearing?.takeIf { it >= 0.0 && it < 360.0 }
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
    animate(0F, 1F, animationSpec = tween(BUS_MARKER_ANIMATION_MS)) { progress, _ ->
        move(Coordinates(
            start.lat + (target.lat - start.lat) * progress,
            start.lng + (target.lng - start.lng) * progress
        ))
    }
}

internal suspend fun animateBusBearing(start: Double?, target: Double?, rotate: (Double?) -> Unit) {
    if (start == target) return
    if (start == null || target == null) {
        rotate(target)
        return
    }
    val turn = (target - start + 540.0) % 360.0 - 180.0
    animate(0F, 1F, animationSpec = tween(BUS_MARKER_ANIMATION_MS)) { progress, _ ->
        rotate((start + turn * progress + 360.0) % 360.0)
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
            cancelAnimationFrame(entry.headingFrame);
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
    function updateHeading(entry, bearing) {
        if (entry.bearing === bearing) return;
        entry.bearing = bearing;
        cancelAnimationFrame(entry.headingFrame);
        entry.headingFrame = 0;
        const start = entry.displayedBearing;
        function rotate(degrees) {
            entry.displayedBearing = degrees;
            if (entry.arrow) entry.arrow.style.transform = 'rotate(' + degrees + 'deg)';
        }
        if (reduceMotion || start === null || bearing === null) {
            rotate(bearing);
            return;
        }
        const turn = (bearing - start + 540) % 360 - 180;
        const started = performance.now();
        function frame(now) {
            const t = Math.min(1, (now - started) / 480);
            const progress = t * t * (3 - 2 * t);
            rotate((start + turn * progress + 360) % 360);
            entry.headingFrame = t < 1 ? requestAnimationFrame(frame) : 0;
        }
        entry.headingFrame = requestAnimationFrame(frame);
    }
    for (const bus of buses) {
        const target = L.latLng(bus.lat, bus.lng);
        let entry = markers.get(bus.id);
        const color = bus.stale ? '#62666e' : '#ad1424';
        const bearing = Number.isFinite(bus.bearing) ? bus.bearing : null;
        if (!entry || entry.color !== color || entry.routeNumber !== bus.routeNumber || Boolean(entry.arrow) !== (bearing !== null)) {
            const badge = document.createElement('div');
            badge.textContent = bus.routeNumber;
            badge.style.cssText = 'position:relative;box-sizing:border-box;display:grid;place-items:center;width:32px;height:32px;' +
                'border:2px solid white;border-radius:50%;color:white;box-shadow:0 1px 3px #0007;' +
                'font:bold ' + (bus.routeNumber.length > 3 ? '9' : '12') + 'px var(--london-map-font, sans-serif);background:' + color;
            let arrow = null;
            if (bearing !== null) {
                const ns = 'http://www.w3.org/2000/svg';
                arrow = document.createElementNS(ns, 'svg');
                arrow.setAttribute('width', '48');
                arrow.setAttribute('height', '48');
                arrow.setAttribute('aria-hidden', 'true');
                arrow.style.cssText = 'position:absolute;left:-10px;top:-10px;pointer-events:none;' +
                    'transform:rotate(' + (entry?.displayedBearing ?? bearing) + 'deg)';
                const tip = document.createElementNS(ns, 'path');
                tip.setAttribute('d', 'M24 1.5 L29 8.5 L19 8.5 Z');
                tip.setAttribute('fill', color);
                tip.setAttribute('stroke', 'white');
                tip.setAttribute('stroke-width', '1.4');
                tip.setAttribute('stroke-linejoin', 'round');
                arrow.append(tip);
                badge.append(arrow);
            }
            const icon = L.divIcon({className: '', html: badge, iconSize: [32, 32], iconAnchor: [16, 16], popupAnchor: [0, -13]});
            if (!entry) {
                const marker = L.marker(target, {icon, zIndexOffset: 1000, alt: 'Bus ' + bus.routeNumber}).addTo(map);
                marker.bindPopup(popup(bus));
                entry = {marker, target, frame: 0, headingFrame: 0, bearing, displayedBearing: bearing};
                markers.set(bus.id, entry);
            } else {
                entry.marker.setIcon(icon);
            }
            entry.color = color;
            entry.routeNumber = bus.routeNumber;
            entry.arrow = arrow;
        }
        updateHeading(entry, bearing);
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
