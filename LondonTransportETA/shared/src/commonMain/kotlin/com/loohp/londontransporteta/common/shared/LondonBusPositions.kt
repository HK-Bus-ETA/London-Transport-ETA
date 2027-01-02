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

import co.touchlab.stately.collections.ConcurrentMutableMap
import com.loohp.londontransporteta.common.utils.currentEpochSeconds
import com.loohp.londontransporteta.common.utils.getJSONResponse
import io.ktor.http.encodeURLPathPart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable

@Serializable
data class BusPosition(
    val id: String,
    val registration: String? = null,
    val direction: String? = null,
    val lat: Double,
    val lng: Double,
    val recordedAt: Long,
    val model: String? = null,
    val powertrain: String? = null,
    val bearing: Double? = null,
    val deckType: String? = null,
    val lengthMetres: Double? = null
)

object LondonBusPositions {

    private const val CACHE_SECONDS = 15L
    private val routes = ConcurrentMutableMap<String, Snapshot>()

    private class Snapshot {
        val lock = Mutex()
        var fetchedAt: Long? = null
        val vehicles = MutableStateFlow<List<BusPosition>?>(null)
    }

    @Serializable
    private data class Response(val vehicles: List<BusPosition>)

    private fun snapshot(routeNumber: String): Snapshot =
        routes.getOrPut(routeNumber.uppercase()) { Snapshot() }

    internal fun observe(routeNumber: String): StateFlow<List<BusPosition>?> =
        snapshot(routeNumber).vehicles

    suspend fun get(routeNumber: String, timeoutMillis: Long = 9_000L): List<BusPosition>? = withTimeoutOrNull(timeoutMillis) {
        val key = routeNumber.uppercase().encodeURLPathPart()
        val snapshot = snapshot(routeNumber)
        snapshot.lock.withLock {
            val fetchedAt = snapshot.fetchedAt
            if (fetchedAt == null || currentEpochSeconds - fetchedAt !in 0L until CACHE_SECONDS) {
                snapshot.vehicles.value = getJSONResponse<Response>("https://live.londontransporteta.co.uk/bus-positions/$key")
                    ?.vehicles?.filter {
                        it.lat in -90.0..90.0 && it.lng in -180.0..180.0 && it.recordedAt > 0
                    }?.distinctBy { it.id }
                snapshot.fetchedAt = currentEpochSeconds
            }
            snapshot.vehicles.value
        }
    }
}
