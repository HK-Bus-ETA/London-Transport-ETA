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
import com.loohp.londontransporteta.common.objects.FirstStopTimetable
import com.loohp.londontransporteta.common.objects.Operator
import com.loohp.londontransporteta.common.objects.Route
import com.loohp.londontransporteta.common.utils.JsonIgnoreUnknownKeys
import com.loohp.londontransporteta.common.utils.applyPlatformHeaders
import com.loohp.londontransporteta.common.utils.bodyAsStringReadChannel
import com.loohp.londontransporteta.common.utils.currentEpochSeconds
import com.loohp.londontransporteta.common.utils.decodeFromStringReadChannel
import com.loohp.londontransporteta.common.utils.httpClient
import com.loohp.londontransporteta.common.utils.optDouble
import com.loohp.londontransporteta.common.utils.optInt
import com.loohp.londontransporteta.common.utils.optJsonArray
import com.loohp.londontransporteta.common.utils.optJsonObject
import com.loohp.londontransporteta.common.utils.optString
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.headers
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLPathPart
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.math.roundToInt

object LondonBusTimetables {

    private const val CACHE_SECONDS = 24 * 60 * 60L
    private const val CACHE_LIMIT = 128
    private val cache = ConcurrentMutableMap<Request, CachedTimetable>()
    private val calendars = ConcurrentMutableMap<String, CachedCalendar>()

    private data class Request(val line: String, val stops: Set<StopPair>, val direction: String)
    private data class CachedTimetable(val loadedAt: Long, val schedules: List<Schedule>)

    private data class CachedCalendar(val loadedAt: Long, val data: StopCalendar?)

    @Serializable
    private data class StopCalendar(
        val stopIds: List<String>,
        val firstDate: LocalDate,
        val dayProfiles: List<Int>,
        val profiles: List<List<List<Int>>>
    ) {
        fun atStop(index: Int): FirstStopTimetable? {
            val departures = dayProfiles.map { profiles.getOrNull(it)?.getOrNull(index) ?: return null }
            return FirstStopTimetable(firstDate, departures)
        }
    }

    data class StopPair(val stop: String, val destination: String)
    data class StopVisit(val route: Route, val index: Int)
    data class Schedule(
        val name: String,
        val departures: List<Int>,
        val frequencies: List<Frequency>,
        val operatingDate: LocalDate? = null
    )
    data class Frequency(val start: Int, val end: Int, val minimumMinutes: Int, val maximumMinutes: Int)

    suspend fun get(line: String, stops: List<StopPair>, direction: String): List<Schedule> {
        val request = Request(line.lowercase(), stops.toSet(), direction)
        val now = currentEpochSeconds
        cache[request]?.takeIf { now - it.loadedAt in 0L until CACHE_SECONDS }?.let { return it.schedules }

        val sections = coroutineScope {
            request.stops.map { pair -> async { fetchSchedules(request.line, pair, request.direction) } }
                .awaitAll()
                .flatten()
        }
        val schedules = parseSchedules(sections.distinct())
        if (cache.size >= CACHE_LIMIT) cache.clear()
        cache[request] = CachedTimetable(currentEpochSeconds, schedules)
        return schedules
    }

    suspend fun getDated(context: AppContext, visits: List<StopVisit>): Map<LocalDate, List<Int>> = coroutineScope {
        if (visits.isEmpty()) return@coroutineScope emptyMap()
        val baseUrl = context.londonCatalogueBaseUrl?.trimEnd('/')
        val registry = Registry.getInstance(context)
        val timetables = visits.map { (route, index) ->
            async {
                if (index == 0 && route.firstStopTimetable != null) return@async route.firstStopTimetable
                val key = registry.getRouteKey(route) ?: return@async null
                val stops = route.stops[Operator.BUSES].orEmpty()
                if (baseUrl == null) return@async null
                val url = "$baseUrl/bus-stop-timetables/${key.encodeURLPathPart()}.json"
                getCalendar(url)?.takeIf { it.stopIds == stops }?.atStop(index)
            }
        }.awaitAll()
        if (timetables.any { it == null }) return@coroutineScope emptyMap()
        val complete = timetables.filterNotNull()
        val start = complete.maxOf { it.firstDate.toEpochDays() }
        val end = complete.minOf { it.firstDate.toEpochDays() + it.departures.size }
        (start until end).associate { day ->
            LocalDate.fromEpochDays(day) to complete.flatMap { dates ->
                dates.departures[(day - dates.firstDate.toEpochDays()).toInt()]
            }.distinct().sorted()
        }
    }

    private suspend fun getCalendar(url: String): StopCalendar? {
        val now = currentEpochSeconds
        calendars[url]?.takeIf { now - it.loadedAt in 0L until 1800L }?.let { return it.data }
        val response = httpClient.get(url) {
            headers { applyPlatformHeaders() }
            timeout {
                requestTimeoutMillis = 8_000
                connectTimeoutMillis = 5_000
            }
        }
        val calendar = when (response.status) {
            HttpStatusCode.OK -> JsonIgnoreUnknownKeys.decodeFromStringReadChannel<StopCalendar>(response.bodyAsStringReadChannel())
            HttpStatusCode.NotFound -> null
            else -> return null
        }
        if (calendars.size >= CACHE_LIMIT) calendars.clear()
        calendars[url] = CachedCalendar(now, calendar)
        return calendar
    }

    private suspend fun fetchSchedules(line: String, stops: StopPair, direction: String): List<JsonObject> {
        val destinationPath = if (stops.stop == stops.destination) "" else "/to/${stops.destination.encodeURLPathPart()}"
        val path = "Line/${line.encodeURLPathPart()}/Timetable/${stops.stop.encodeURLPathPart()}$destinationPath"
        val response = httpClient.get("${LondonBusData.API}/$path") {
            headers { applyPlatformHeaders() }
            timeout {
                requestTimeoutMillis = 15_000
                connectTimeoutMillis = 8_000
            }
        }
        return when (response.status) {
            HttpStatusCode.OK -> {
                val data = JsonIgnoreUnknownKeys.decodeFromStringReadChannel<JsonObject>(response.bodyAsStringReadChannel())
                val responseDirection = data.optString("direction")
                if (responseDirection.isNotBlank() && !responseDirection.equals(direction, ignoreCase = true)) {
                    emptyList()
                } else {
                    data.optJsonObject("timetable")?.optJsonArray("routes").orEmpty()
                        .flatMap { it.jsonObject.optJsonArray("schedules").orEmpty() }
                        .map { it.jsonObject }
                }
            }
            HttpStatusCode.NotFound -> emptyList()
            else -> error("TfL timetable request failed (HTTP ${response.status.value})")
        }
    }

    private fun parseSchedules(sections: List<JsonObject>): List<Schedule> {
        return sections
            .groupBy { it.optString("name", "Schedule") }
            .mapNotNull { (name, schedules) ->
                val departures = schedules.flatMap { it.optJsonArray("knownJourneys").orEmpty() }
                    .mapNotNull { it.jsonObject.minuteOfServiceDay() }
                    .distinct()
                    .sorted()
                // If TfL returns multiple patterns for the same day, keep their combined departures.
                val frequencies = schedules.singleOrNull()?.optJsonArray("periods").orEmpty()
                    .mapNotNull { period ->
                        val item = period.jsonObject
                        if (item.optString("type") != "FrequencyMinutes") return@mapNotNull null
                        val start = item.optJsonObject("fromTime")?.minuteOfServiceDay() ?: return@mapNotNull null
                        val end = item.optJsonObject("toTime")?.minuteOfServiceDay() ?: return@mapNotNull null
                        val frequency = item.optJsonObject("frequency") ?: return@mapNotNull null
                        val a = frequency.optDouble("lowestFrequency")
                        val b = frequency.optDouble("highestFrequency")
                        if (end < start || !a.isFinite() || !b.isFinite() || a < 1 || b < 1) return@mapNotNull null
                        Frequency(start, end, minOf(a, b).roundToInt(), maxOf(a, b).roundToInt())
                    }.sortedBy { it.start }
                if (departures.isEmpty() && frequencies.isEmpty()) null else Schedule(name, departures, frequencies)
            }
    }

    private fun JsonObject.minuteOfServiceDay(): Int? {
        val hour = optInt("hour", -1)
        val minute = optInt("minute", -1)
        return if (hour >= 0 && minute in 0..59) hour * 60 + minute else null
    }
}

fun busTimetableDateLabel(date: LocalDate): String {
    val weekday = date.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }.take(3)
    val month = date.month.name.lowercase().replaceFirstChar { it.uppercase() }.take(3)
    return "$weekday ${date.day} $month"
}
