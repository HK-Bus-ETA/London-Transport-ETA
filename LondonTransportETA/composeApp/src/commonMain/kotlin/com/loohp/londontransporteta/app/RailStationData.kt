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

import com.loohp.londontransporteta.common.utils.currentEpochSeconds
import com.loohp.londontransporteta.common.utils.getJSONResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

@Serializable
internal data class RailStationData(
    val railFirstLast: RailFirstLast? = null,
    val outOfStationInterchanges: StationInterchanges? = null
)

@Serializable
internal data class RailFirstLast(
    val fromDate: LocalDate,
    val throughDate: LocalDate,
    val stations: Map<String, Map<String, List<RailDepartureTimes>>>
)

@Serializable
internal data class RailDepartureTimes(
    val direction: String,
    val destinationId: String,
    val times: Map<LocalDate, List<Int>>,
    val nightTube: Map<LocalDate, Int> = emptyMap()
) {
    fun firstIsNightTube(date: LocalDate): Boolean = ((nightTube[date] ?: 0) and 1) != 0
    fun lastIsNightTube(date: LocalDate): Boolean = ((nightTube[date] ?: 0) and 2) != 0

    fun timesOn(date: LocalDate): Pair<Int, Int>? {
        val limits = times[date] ?: return null
        if (limits.size != 2 || limits[0] < 0 || limits[1] < limits[0]) return null
        return limits[0] to limits[1]
    }
}

@Serializable
internal data class StationInterchanges(val interchanges: List<StationInterchange>)

@Serializable
internal data class StationInterchange(
    val a: InterchangeEndpoint,
    val b: InterchangeEndpoint,
    val minutesAB: Int,
    val minutesBA: Int,
    val sameStation: Boolean,
    val ticketType: String,
    val magneticMinutes: Int? = null,
    val note: String? = null
)

@Serializable
internal data class InterchangeEndpoint(val name: String, val stopIds: Set<String>)

internal class RailStationDataCache(private val baseUrl: String?) {
    private val lock = Mutex()
    private var cached: RailStationData? = null
    private var fetchedAt = 0L

    suspend fun fetch(refresh: Boolean): RailStationData? {
        val base = baseUrl?.trimEnd('/') ?: return null
        return lock.withLock {
            val cached = cached
            if (!refresh && cached != null && currentEpochSeconds - fetchedAt in 0L until 3600L) {
                return@withLock cached
            }
            val result = withTimeoutOrNull(15_000) {
                withContext(Dispatchers.Default) {
                    val data = getJSONResponse<RailStationData>("$base/rail-station-data.json")
                    ensureActive()
                    data
                }
            }
            if (result != null) {
                this.cached = result
                fetchedAt = currentEpochSeconds
            }
            result
        }
    }
}
