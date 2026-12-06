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
import com.loohp.londontransporteta.common.objects.Coordinates
import com.loohp.londontransporteta.common.objects.closestPointOnSegment
import com.loohp.londontransporteta.common.objects.subPathByClosest
import com.loohp.londontransporteta.common.utils.JsonIgnoreUnknownKeys
import com.loohp.londontransporteta.common.utils.applyPlatformHeaders
import com.loohp.londontransporteta.common.utils.bodyAsStringReadChannel
import com.loohp.londontransporteta.common.utils.currentEpochSeconds
import com.loohp.londontransporteta.common.utils.decodeFromStringReadChannel
import com.loohp.londontransporteta.common.utils.httpClient
import com.loohp.londontransporteta.common.utils.optJsonArray
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.headers
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLPathPart
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

internal object LondonBusWaypoints {

    private const val CACHE_LIMIT = 128
    private const val STOP_TOLERANCE_KM = 0.15
    private const val TRIM_TOLERANCE_KM = 0.035
    private val cache = ConcurrentMutableMap<Pair<String, String>, List<List<Coordinates>>>()
    private const val HOSTED_CACHE_SECONDS = 5 * 60L
    private val hostedPathsCache = ConcurrentMutableMap<String, CachedPaths>()

    private data class CachedPaths(val loadedAt: Long, val paths: List<List<Coordinates>?>)
    data class RailGeometry(val paths: List<List<Coordinates>>, val usesOpenStreetMap: Boolean)

    suspend fun getRailSegments(
        baseUrl: String?,
        line: String,
        pattern: String,
        stops: List<Coordinates>
    ): RailGeometry? {
        if (baseUrl == null || !pattern.matches(Regex("[0-9a-f]{12}")) || stops.size < 2) return null
        val file = "${line.lowercase().encodeURLPathPart()}/$pattern.json"
        val base = baseUrl.trimEnd('/')
        val osm = fetchHostedPaths("$base/rail-waypoints-osm/$file", stops.lastIndex)
        val official = if (osm?.all { it != null } == true) null else {
            fetchHostedPaths("$base/rail-waypoints/$file", stops.lastIndex)
        }
        val segments = List(stops.lastIndex) { osm?.get(it) ?: official?.get(it) }
        if (segments.all { it == null }) return null

        return RailGeometry(connectHostedSegments(stops, segments), osm?.any { it != null } == true)
    }

    suspend fun getReplacementBusPaths(baseUrl: String?, routeKey: String, stops: List<Coordinates>): List<List<Coordinates>>? {
        if (baseUrl == null || stops.size < 2) return null
        val base = baseUrl.trimEnd('/')
        val file = routeKey.encodeURLPathPart()
        val segments = fetchHostedPaths("$base/replacement-bus-waypoints/$file.json", stops.lastIndex)
            ?.takeIf { paths -> paths.any { it != null } } ?: return null
        return connectHostedSegments(stops, segments)
    }

    private fun connectHostedSegments(stops: List<Coordinates>, segments: List<List<Coordinates>?>): List<List<Coordinates>> {
        val anchors = stops.toMutableList()
        segments.forEachIndexed { index, path ->
            if (path != null) {
                anchors[index] = path.first()
                anchors[index + 1] = path.last()
            }
        }
        return buildList {
            segments.forEachIndexed { index, segment ->
                val path = segment ?: listOf(anchors[index], anchors[index + 1])
                val previousEnd = lastOrNull()?.last()
                add(if (previousEnd != null && previousEnd != path.first()) listOf(previousEnd) + path else path)
            }
        }
    }

    private suspend fun fetchHostedPaths(url: String, count: Int): List<List<Coordinates>?>? {
        hostedPathsCache[url]?.takeIf { currentEpochSeconds - it.loadedAt in 0L until HOSTED_CACHE_SECONDS }
            ?.let { return it.paths.takeIf { paths -> paths.size == count } }
        val data = fetchJson<JsonArray>(url, 4_000)?.takeIf { it.size == count } ?: return null
        val paths = data.map { (it as? JsonArray)?.let(::parseCoordinates) }
        if (hostedPathsCache.size >= CACHE_LIMIT) hostedPathsCache.clear()
        hostedPathsCache[url] = CachedPaths(currentEpochSeconds, paths)
        return paths
    }

    suspend fun get(line: String, direction: String, stops: List<Coordinates>): List<Coordinates>? {
        if (direction != "inbound" && direction != "outbound" || stops.size < 2) return null
        val key = line.lowercase() to direction
        val paths = cache[key] ?: fetch(key.first, direction)?.also {
            if (cache.size >= CACHE_LIMIT) cache.clear()
            cache[key] = it
        } ?: return null

        // TfL returns shapes separately from its stop sequences. Match the whole
        // ordered stop list so a short turn or parallel branch cannot win on endpoints alone.
        return paths.asSequence()
            .flatMap { sequenceOf(it, it.asReversed()) }
            .mapNotNull { path ->
                val start = stops.first()
                val end = stops.last()
                val candidate = if (path.first().distance(start) > TRIM_TOLERANCE_KM ||
                    path.last().distance(end) > TRIM_TOLERANCE_KM
                ) {
                    path.subPathByClosest(start, end)?.deduplicate() ?: path
                } else {
                    path
                }
                candidate.takeIf { it.size >= 2 }?.let { matchCost(it, stops) }?.let { candidate to it }
            }
            .minByOrNull { it.second }
            ?.first
    }

    private suspend fun fetch(line: String, direction: String): List<List<Coordinates>>? {
        val url = "${LondonBusData.API}/Line/${line.encodeURLPathPart()}/Route/Sequence/$direction" +
            "?serviceTypes=Regular,Night&excludeCrowding=true"
        val data = fetchJson<JsonObject>(url, 12_000) ?: return null
        return data.optJsonArray("lineStrings").orEmpty().flatMap { shape ->
            val text = (shape as? JsonPrimitive)?.content ?: return@flatMap emptyList()
            parsePaths(text)
        }.distinct()
    }

    private suspend inline fun <reified T> fetchJson(url: String, timeoutMillis: Long): T? {
        return try {
            val response = httpClient.get(url) {
                headers { applyPlatformHeaders() }
                timeout {
                    requestTimeoutMillis = timeoutMillis
                    connectTimeoutMillis = minOf(timeoutMillis, 6_000)
                }
            }
            if (response.status != HttpStatusCode.OK) return null
            JsonIgnoreUnknownKeys.decodeFromStringReadChannel<T>(response.bodyAsStringReadChannel())
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }
    }

    private fun parsePaths(text: String): List<List<Coordinates>> {
        val parts = runCatching { Json.parseToJsonElement(text) as? JsonArray }.getOrNull() ?: return emptyList()
        val paths = parts.mapNotNull { (it as? JsonArray)?.let(::parseCoordinates) }
        if (paths.size > 1 && paths.size == parts.size &&
            paths.zipWithNext().all { (first, second) -> first.last().distance(second.first()) <= 0.02 }
        ) {
            return paths + listOf(paths.flatten().deduplicate())
        }
        return paths
    }

    private fun parseCoordinates(points: JsonArray): List<Coordinates>? {
        val path = points.map { item ->
            val pair = item as? JsonArray ?: return null
            val lng = (pair.getOrNull(0) as? JsonPrimitive)?.doubleOrNull ?: return null
            val lat = (pair.getOrNull(1) as? JsonPrimitive)?.doubleOrNull ?: return null
            if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return null
            Coordinates(lat, lng)
        }.deduplicate()
        return path.takeIf { it.size >= 2 }
    }

    private fun List<Coordinates>.deduplicate(): List<Coordinates> {
        return filterIndexed { index, point -> index == 0 || this[index - 1] != point }
    }

    private fun matchCost(path: List<Coordinates>, stops: List<Coordinates>): Double? {
        val start = path.first().distance(stops.first())
        val end = path.last().distance(stops.last())
        if (start > STOP_TOLERANCE_KM || end > STOP_TOLERANCE_KM) return null

        val segmentCount = path.size - 1
        val costs = DoubleArray(segmentCount)
        for (stopIndex in 1 until stops.lastIndex) {
            val stop = stops[stopIndex]
            var prefixCost = Double.POSITIVE_INFINITY
            for (i in costs.indices) {
                prefixCost = minOf(prefixCost, costs[i])
                val distance = stop.distance(closestPointOnSegment(stop, path[i], path[i + 1]))
                costs[i] = if (distance <= STOP_TOLERANCE_KM) prefixCost + distance * distance else Double.POSITIVE_INFINITY
            }
        }
        val cost = costs.min() + start * start + end * end
        return cost.takeIf { it.isFinite() }
    }
}
