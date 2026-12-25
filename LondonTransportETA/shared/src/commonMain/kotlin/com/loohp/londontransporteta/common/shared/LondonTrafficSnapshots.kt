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

package com.loohp.londontransporteta.common.shared

import com.loohp.londontransporteta.common.appcontext.AppContext
import com.loohp.londontransporteta.common.objects.Coordinates
import com.loohp.londontransporteta.common.objects.Route
import com.loohp.londontransporteta.common.objects.RouteWaypoints
import com.loohp.londontransporteta.common.objects.findPointsWithinDistanceOrdered
import com.loohp.londontransporteta.common.objects.splitByClosestPoints
import com.loohp.londontransporteta.common.utils.currentEpochSeconds
import com.loohp.londontransporteta.common.utils.getJSONResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable

object LondonTrafficSnapshots {
    private const val CAMERA_DISTANCE_KM = 0.05
    private const val DIRECTORY_CACHE_SECONDS = 60 * 60L
    private val directoryLock = Mutex()
    private var cachedDirectory: CameraDirectory? = null

    private data class CameraDirectory(val url: String, val loadedAt: Long, val cameras: List<Camera>)

    @Serializable
    data class Camera(
        val id: String,
        val name: String,
        val lat: Double,
        val lng: Double,
        val videoUrl: String,
        val imageUrl: String
    ) {
        val location: Coordinates get() = Coordinates(lat, lng)
    }

    suspend fun load(context: AppContext): List<Camera>? {
        val baseUrl = context.londonCatalogueBaseUrl?.trimEnd('/') ?: return null
        val url = "$baseUrl/traffic-cameras.json"
        return directoryLock.withLock {
            cachedDirectory?.takeIf {
                it.url == url && currentEpochSeconds - it.loadedAt in 0L until DIRECTORY_CACHE_SECONDS
            }?.let { return@withLock it.cameras }
            val cameras = withTimeoutOrNull(10_000L) { getJSONResponse<List<Camera>>(url) }
                ?.filter {
                    it.lat in -90.0..90.0 && it.lng in -180.0..180.0 &&
                        it.videoUrl.startsWith("https://") && it.imageUrl.startsWith("https://")
                } ?: return@withLock null
            cachedDirectory = CameraDirectory(url, currentEpochSeconds, cameras)
            cameras
        }
    }

    suspend fun match(
        waypoints: RouteWaypoints,
        cameras: List<Camera>,
        route: Route,
        stops: List<Registry.StopData>
    ): List<List<Camera>> = withContext(Dispatchers.Default) {
        if (!waypoints.isHighRes || waypoints.stopIds.size < 2 || cameras.isEmpty()) {
            return@withContext emptyList()
        }
        val paths = if (waypoints.paths.size == waypoints.stopIds.lastIndex) {
            waypoints.paths
        } else {
            waypoints.paths.singleOrNull()?.takeIf { it.size > 1 }
                ?.splitByClosestPoints(waypoints.stops.map { it.location })
                ?: return@withContext emptyList()
        }
        val seen = mutableSetOf<String>()
        val camerasBySegment = paths.map { path ->
            path.findPointsWithinDistanceOrdered(cameras, Camera::location, CAMERA_DISTANCE_KM)
                .filter { seen.add(it.id) }
        }
        waypoints.stopIds.indicesForBusBranch(route, stops).map { camerasBySegment.getOrNull(it).orEmpty() }
    }
}

internal fun List<String>.indicesForBusBranch(route: Route, stops: List<Registry.StopData>): List<Int> {
    var nextIndex = 0
    return stops.map { stop ->
        if (route !in stop.branchIds) return@map -1
        val stopId = stop.mergedStopIds.entries.firstOrNull { (_, branches) -> route in branches }?.key
            ?: stop.stopId
        val position = (nextIndex until size).firstOrNull { this[it] == stopId } ?: return@map -1
        nextIndex = position + 1
        position
    }
}
