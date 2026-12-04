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

import com.loohp.londontransporteta.common.utils.Closeable
import com.loohp.londontransporteta.common.utils.currentEpochSeconds
import com.loohp.londontransporteta.common.utils.getJSONResponse
import com.loohp.londontransporteta.common.utils.optString
import com.loohp.londontransporteta.common.utils.parseInstant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

enum class LondonBusStopClosure(val label: String, val message: String) {
    CLOSED("Stop Closed", "This bus stop is closed"),
    ROUTE_NOT_SERVING("Not Served by This Route", "This route is not serving this bus stop")
}

data class LondonBusStopClosureSnapshot internal constructor(
    private val closedStops: Set<String> = emptySet(),
    private val skippedRoutesByStop: Map<String, Set<String>> = emptyMap()
) {
    fun status(stopId: String, routeNumber: String): LondonBusStopClosure? = when {
        stopId in closedStops -> LondonBusStopClosure.CLOSED
        routeNumber.uppercase() in skippedRoutesByStop[stopId].orEmpty() -> LondonBusStopClosure.ROUTE_NOT_SERVING
        else -> null
    }
}

object LondonBusStopClosures {
    const val MARKER_COLOR = 0xFFFFD429
    private const val REFRESH_SECONDS = 60L
    private val routeList = Regex(
        """\broutes?\s+([A-Z]{0,2}\d{1,3}[A-Z]?(?:\s*(?:,|/|&|\band\b)\s*[A-Z]{0,2}\d{1,3}[A-Z]?)*)\b""",
        RegexOption.IGNORE_CASE
    )
    private val routeNumber = Regex("""\b[A-Z]{0,2}\d{1,3}[A-Z]?\b""", RegexOption.IGNORE_CASE)

    private data class Closure(val stopId: String, val start: Long, val end: Long, val routes: Set<String>)

    val state = flow {
        var records = emptyList<Closure>()
        var nextRefresh = 0L
        while (true) {
            val time = currentEpochSeconds
            if (time >= nextRefresh) {
                val feed = withTimeoutOrNull(12_000) {
                    getJSONResponse<JsonArray>("${LondonBusData.API}/StopPoint/Mode/bus/Disruption")
                }
                if (feed != null) records = feed.mapNotNull { (it as? JsonObject)?.toClosure() }
                nextRefresh = currentEpochSeconds + REFRESH_SECONDS
            }
            val now = currentEpochSeconds
            val closedStops = mutableSetOf<String>()
            val skippedRoutesByStop = mutableMapOf<String, MutableSet<String>>()
            for (record in records) {
                if (now !in record.start until record.end) continue
                if (record.routes.isEmpty()) closedStops.add(record.stopId)
                else skippedRoutesByStop.getOrPut(record.stopId) { mutableSetOf() }.addAll(record.routes)
            }
            emit(LondonBusStopClosureSnapshot(closedStops, skippedRoutesByStop))
            val nextChange = records.asSequence().flatMap { sequenceOf(it.start, it.end) }
                .filter { it > now }.minOrNull() ?: nextRefresh
            delay((minOf(nextRefresh, nextChange) - now).coerceAtLeast(1L) * 1000)
        }
    }.stateIn(
        CoroutineScope(SupervisorJob() + Dispatchers.Default),
        SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000, replayExpirationMillis = 0),
        LondonBusStopClosureSnapshot()
    )

    fun watch(onChange: (LondonBusStopClosureSnapshot) -> Unit): Closeable {
        val job = state.onEach(onChange).launchIn(CoroutineScope(Dispatchers.Main))
        return Closeable { job.cancel() }
    }

    private fun JsonObject.toClosure(): Closure? {
        if (optString("type") != "Closure") return null
        val stopId = optString("atcoCode").takeIf { it.isNotBlank() } ?: return null
        val start = runCatching { optString("fromDate").parseInstant().epochSeconds }.getOrNull() ?: return null
        val end = runCatching { optString("toDate").parseInstant().epochSeconds }.getOrNull() ?: return null
        if (end <= start) return null
        val description = optString("description").replace("\\n", " ")
        val routes = routeList.findAll(description).flatMap { group -> routeNumber.findAll(group.groupValues[1]) }
            .map { it.value.uppercase() }.toSet()
        return Closure(stopId, start, end, routes)
    }
}
