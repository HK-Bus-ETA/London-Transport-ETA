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
import com.loohp.londontransporteta.common.appcontext.AppContext
import com.loohp.londontransporteta.common.objects.Operator
import com.loohp.londontransporteta.common.objects.Route
import com.loohp.londontransporteta.common.objects.idBound
import com.loohp.londontransporteta.common.utils.JsonIgnoreUnknownKeys
import com.loohp.londontransporteta.common.utils.applyPlatformHeaders
import com.loohp.londontransporteta.common.utils.bodyAsStringReadChannel
import com.loohp.londontransporteta.common.utils.currentEpochSeconds
import com.loohp.londontransporteta.common.utils.decodeFromStringReadChannel
import com.loohp.londontransporteta.common.utils.httpClient
import com.loohp.londontransporteta.common.utils.londonRailServiceRows
import com.loohp.londontransporteta.common.utils.optDouble
import com.loohp.londontransporteta.common.utils.optJsonArray
import com.loohp.londontransporteta.common.utils.optJsonObject
import com.loohp.londontransporteta.common.utils.optString
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.headers
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLPathPart
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlin.math.roundToInt

object LondonJourneyTimes {

    private const val CACHE_SECONDS = 60 * 60L
    private const val CACHE_LIMIT = 128
    private val busCache = ConcurrentMutableMap<String, CachedTimes<JourneyTimes>>()
    private val railCache = ConcurrentMutableMap<String, CachedTimes<List<List<Pair<String, Double>>>>>()

    private data class CachedTimes<T>(val loadedAt: Long, val data: T)

    @Serializable
    data class JourneyTimes(val stopIds: List<String>, val seconds: List<List<Int?>>) {
        fun between(start: Int, end: Int, hour: Int): Registry.TimeBetweenStopResult {
            if (start !in seconds.indices || end !in start + 1..seconds.size) {
                return Registry.TimeBetweenStopResult.NOT_AVAILABLE
            }
            var average = 0
            var hourly: Int? = 0
            for (i in start until end) {
                val segment = seconds[i]
                average += segment.firstOrNull() ?: return Registry.TimeBetweenStopResult.NOT_AVAILABLE
                hourly = hourly?.let { total -> segment.getOrNull(hour + 1)?.let { total + it } }
            }
            return Registry.TimeBetweenStopResult(average, hourly)
        }
    }

    suspend fun getBus(route: Route, context: AppContext): JourneyTimes? {
        val stops = route.stops[Operator.BUSES].orEmpty()
        if (stops.size < 2) return null
        val baseUrl = context.londonCatalogueBaseUrl?.trimEnd('/') ?: return null
        val key = Registry.getInstance(context).getRouteKey(route) ?: return null
        val url = "$baseUrl/bus-journey-times/${key.encodeURLPathPart()}.json"
        return cached(busCache, "$url|${stops.joinToString(",")}") {
            fetch<JourneyTimes>(url)?.takeIf { it.stopIds == stops && it.seconds.size == stops.lastIndex }
        }
    }

    fun JourneyTimes.indicesFor(route: Route, stops: List<Registry.StopData>): List<Int> {
        var nextIndex = 0
        return stops.map { stop ->
            if (route !in stop.branchIds) return@map -1
            val stopId = stop.mergedStopIds.entries.firstOrNull { (_, branches) -> route in branches }?.key
                ?: stop.stopId
            val position = (nextIndex until stopIds.size).firstOrNull { stopIds[it] == stopId }
                ?: return@map -1
            nextIndex = position + 1
            position
        }
    }

    suspend fun between(
        operator: Operator,
        route: Route,
        stops: List<Registry.StopData>,
        start: Int,
        end: Int,
        hour: Int,
        context: AppContext
    ): Registry.TimeBetweenStopResult {
        if (operator == Operator.BUSES) {
            val journeys = getBus(route, context) ?: return Registry.TimeBetweenStopResult.NOT_AVAILABLE
            val indices = journeys.indicesFor(route, stops)
            return journeys.between(indices.getOrElse(start) { -1 }, indices.getOrElse(end) { -1 }, hour)
        }
        return getRail(operator, listOf(route), stops, start)[end] ?: Registry.TimeBetweenStopResult.NOT_AVAILABLE
    }

    suspend fun getRail(
        operator: Operator,
        branches: List<Route>,
        stops: List<Registry.StopData>,
        originIndex: Int
    ): Map<Int, Registry.TimeBetweenStopResult> {
        if (!operator.isRail) return emptyMap()
        val origin = stops.getOrNull(originIndex)?.stopId ?: return emptyMap()
        val direction = branches.firstOrNull()?.idBound(operator)?.substringBefore(':') ?: return emptyMap()
        val url = "${LondonBusData.API}/Line/${operator.name.encodeURLPathPart()}/Timetable/${origin.encodeURLPathPart()}?direction=${direction.encodeURLPathPart()}"
        val profiles = cached(railCache, url) {
            fetch<JsonObject>(url)?.let { railProfiles(it, origin) }
        } ?: return emptyMap()

        val timesByRow = mutableMapOf<Int, Int>()
        for (branch in branches) {
            val rows = londonRailServiceRows(stops, operator, branch)
            val start = rows.indexOf(originIndex)
            if (start < 0 || start == rows.lastIndex) continue
            val ids = branch.stops[operator].orEmpty().drop(start)
            val arrivals = railArrivals(profiles, ids)
            for ((index, seconds) in arrivals.withIndex()) {
                val row = rows[start + index + 1] ?: continue
                if (row <= originIndex) continue
                timesByRow[row] = minOf(timesByRow[row] ?: seconds, seconds)
            }
        }
        return timesByRow.mapValues { Registry.TimeBetweenStopResult(it.value) }
    }

    private suspend fun <T : Any> cached(
        cache: ConcurrentMutableMap<String, CachedTimes<T>>,
        key: String,
        load: suspend () -> T?
    ): T? {
        cache[key]?.takeIf { currentEpochSeconds - it.loadedAt in 0L until CACHE_SECONDS }?.let { return it.data }
        return load()?.also {
            if (cache.size >= CACHE_LIMIT) cache.clear()
            cache[key] = CachedTimes(currentEpochSeconds, it)
        }
    }

    private suspend inline fun <reified T> fetch(url: String): T? {
        return try {
            val response = httpClient.get(url) {
                headers { applyPlatformHeaders() }
                timeout {
                    requestTimeoutMillis = 12_000
                    connectTimeoutMillis = 6_000
                }
            }
            if (response.status != HttpStatusCode.OK) return null
            JsonIgnoreUnknownKeys.decodeFromStringReadChannel<T>(response.bodyAsStringReadChannel())
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private fun railProfiles(data: JsonObject, origin: String): List<List<Pair<String, Double>>>? {
        val timetable = data.optJsonObject("timetable") ?: return null
        if (timetable.optString("departureStopId") != origin) return null
        return timetable.optJsonArray("routes").orEmpty().filterIsInstance<JsonObject>()
            .flatMap { it.optJsonArray("stationIntervals").orEmpty().filterIsInstance<JsonObject>() }
            .map { profile ->
                val intervals = profile.optJsonArray("intervals").orEmpty().filterIsInstance<JsonObject>()
                    .map { it.optString("stopId") to it.optDouble("timeToArrival") }
                    .dropWhile { (id, offset) -> id == origin && offset == 0.0 }
                // Repeated offsets for the same visit can include station dwell. Keep its first arrival.
                intervals.filterIndexed { index, interval -> intervals.getOrNull(index - 1)?.first != interval.first }
            }.takeIf { it.isNotEmpty() }
    }

    private fun railArrivals(profiles: List<List<Pair<String, Double>>>, stops: List<String>): List<Int> {
        val matches = profiles.map { profile ->
            buildList {
                var prior = 0.0
                for ((id, offset) in profile) {
                    if (id != stops.getOrNull(size + 1) || !offset.isFinite() || offset < prior) break
                    add((offset * 60).roundToInt())
                    prior = offset
                }
            }
        }
        // Prefer profiles that follow the requested branch the furthest.
        val matchedStops = matches.maxOfOrNull { it.size } ?: return emptyList()
        val best = matches.filter { it.size == matchedStops }.distinct()
        return List(matchedStops) { index -> best.map { it[index] }.average().roundToInt() }
    }
}
