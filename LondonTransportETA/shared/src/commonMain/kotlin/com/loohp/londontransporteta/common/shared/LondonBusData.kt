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
import com.loohp.londontransporteta.common.objects.DataContainer
import com.loohp.londontransporteta.common.objects.londonRailViaSuffix
import com.loohp.londontransporteta.common.objects.normalizeLondonRouteSearch
import com.loohp.londontransporteta.common.objects.withoutLondonRailStationSuffix
import com.loohp.londontransporteta.common.utils.JsonIgnoreUnknownKeys
import com.loohp.londontransporteta.common.utils.currentEpochSeconds
import com.loohp.londontransporteta.common.utils.decodeFromStringReadChannel
import com.loohp.londontransporteta.common.utils.getJSONResponse
import com.loohp.londontransporteta.common.utils.getTextResponseWithPercentageCallback
import com.loohp.londontransporteta.common.utils.optLong
import com.loohp.londontransporteta.common.utils.optString
import com.loohp.londontransporteta.common.utils.parseInstant
import io.ktor.http.encodeURLPathPart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlin.math.abs

internal object LondonBusData {

    const val API = "https://api.tfl.gov.uk"
    private const val ARRIVALS_CACHE_SECONDS = 15L
    private const val RAIL_PLATFORM_MATCH_WINDOW_SECONDS = 120L
    private val catalogueVersionPattern = Regex("[0-9a-f]{64}")
    private val arrivalsByLine = ConcurrentMutableMap<String, LineArrivals>()
    private val departuresByStation = ConcurrentMutableMap<Pair<String, String>, LineArrivals>()

    private class LineArrivals {
        val lock = Mutex()
        var predictions = emptyList<Arrival>()
        var fetchedAt: Long? = null
    }

    data class CatalogueManifest(val version: String, val updatedTime: Long, val size: Long)

    suspend fun getCatalogueManifest(baseUrl: String, refreshToken: Long?): CatalogueManifest? {
        val base = baseUrl.trimEnd('/')
        val query = refreshToken?.let { "?refresh=$it" }.orEmpty()
        val manifest = getJSONResponse<JsonObject>("$base/manifest.json$query") ?: return null
        val version = manifest.optString("version")
        val updatedTime = manifest.optLong("updatedTime")
        if (!catalogueVersionPattern.matches(version) || updatedTime <= 0) return null
        val size = manifest.optLong("size").takeIf { it > 0 } ?: -1L
        return CatalogueManifest(version, updatedTime, size)
    }

    suspend fun downloadCatalogue(
        baseUrl: String,
        manifest: CatalogueManifest,
        refreshToken: Long?,
        onProgress: (Float) -> Unit
    ): DataContainer? {
        val base = baseUrl.trimEnd('/')
        val query = refreshToken?.let { "?refresh=$it" }.orEmpty()
        val url = "$base/data-${manifest.version}.json$query"
        val json = getTextResponseWithPercentageCallback(url, manifest.size, onProgress) {
            JsonIgnoreUnknownKeys.decodeFromStringReadChannel<JsonObject>(it)
        } ?: return null
        val data = LondonCatalogue.decode(json)
        if (data.dataSheet.routeList.isEmpty() || data.dataSheet.stopList.isEmpty()) return null
        return data.copy(catalogueVersion = manifest.version, updatedTime = manifest.updatedTime)
    }

    suspend fun getArrivals(
        lineId: String,
        stopId: String,
        direction: String,
        destinations: Set<String>? = null,
        destinationsInOtherDirections: Set<String> = emptySet(),
        showTerminusArrivals: Boolean = false,
        destinationNames: Map<String, Set<String>> = emptyMap(),
        canReachVia: ((Arrival) -> Boolean)? = null
    ): List<Arrival> {
        val predictions = getLineArrivals(lineId)
        val now = currentEpochSeconds
        return predictions.asSequence()
            .filter { it.stopId == stopId && it.isCurrentLinePrediction(now, includeArrived = destinations != null) }
            .mapNotNull { arrival ->
                when {
                    // TfL can predict when a train reaches the terminus before publishing its onward destination.
                    showTerminusArrivals && arrival.destinationId == stopId ->
                        arrival.copy(destination = "Check front of train", via = "")
                    else -> arrival.matchRailDirection(direction, destinations, destinationsInOtherDirections, destinationNames)
                        ?: arrival.takeIf {
                            canReachVia != null && destinations != null &&
                                it.destinationId.isNotEmpty() && it.destinationId !in destinations &&
                                it.matchesThroughDirection(direction, canReachVia)
                        }
                }
            }.sortedBy { it.expectedArrival }.toList()
    }

    data class BusStopPass(val stopIndex: Int, val previousStops: List<String>, val nextStops: List<String>)

    data class DestinationIndex(
        val stopsByDirection: Map<String, Set<String>>,
        val stopsByName: Map<String, Set<String>>
    ) {
        fun otherDirections(direction: String): Set<String> =
            stopsByDirection.entries.filter { it.key != direction }.flatMapTo(mutableSetOf()) { it.value }
    }

    fun destinationNameKey(name: String): String =
        normalizeLondonRouteSearch(name.replace(londonRailViaSuffix, "").withoutLondonRailStationSuffix())

    suspend fun getBusArrivals(
        lineId: String,
        stopId: String,
        direction: String,
        stopIndex: Int,
        passes: List<BusStopPass>,
        originStops: Set<String>,
        resolvePositions: Boolean,
        destinationsAtStop: (String) -> DestinationIndex
    ): List<Arrival> {
        val predictions = getLineArrivals(lineId)
        val now = currentEpochSeconds
        val arrivals = filterBusArrivals(predictions, stopId, direction, stopIndex, passes, destinationsAtStop)
            .filter { it.expectedArrival >= now }.sortedBy { it.expectedArrival }
        // A current prediction at the origin links this ETA to a trip that may not have departed.
        val departuresByVehicle = predictions.asSequence().filter {
            it.stopId in originStops && it.direction == direction && it.vehicleId.isNotBlank() && it.expectedArrival >= now
        }.groupBy { it.vehicleId }
        val linkedArrivals = arrivals.map { arrival ->
            val originDeparture = departuresByVehicle[arrival.vehicleId]
                ?.filter { it.expectedArrival <= arrival.expectedArrival }
                ?.maxOfOrNull { it.expectedArrival }
            if (originDeparture == null) arrival else arrival.copy(predictedOriginDeparture = originDeparture)
        }
        if (!resolvePositions || linkedArrivals.none { it.predictedOriginDeparture != null }) return linkedArrivals
        val positions = LondonBusPositions.get(lineId, timeoutMillis = 2_000L).orEmpty()
        return markBusTripStarts(linkedArrivals, direction, positions)
    }

    fun markBusTripStarts(arrivals: List<Arrival>, direction: String, positions: List<BusPosition>): List<Arrival> {
        val oppositeDirection = when (direction) {
            "inbound" -> "outbound"
            "outbound" -> "inbound"
            else -> return arrivals
        }
        val now = currentEpochSeconds
        // Older reports can still identify the previous run while TfL predicts the origin departure.
        val positionsByRegistration = positions.asSequence()
            .filter { it.recordedAt <= now }
            .mapNotNull { position ->
                position.registration?.let(::registrationKey)?.takeIf { it.isNotEmpty() }?.let { it to position }
            }.groupBy({ it.first }, { it.second })
        return arrivals.map { arrival ->
            val position = positionsByRegistration[registrationKey(arrival.vehicleId)]?.singleOrNull()
            val scheduled = (arrival.predictedOriginDeparture ?: Long.MIN_VALUE) >= now &&
                position?.direction == oppositeDirection
            if (scheduled == arrival.awaitingTripStart) arrival else arrival.copy(awaitingTripStart = scheduled)
        }
    }

    private fun registrationKey(registration: String): String =
        registration.filter(Char::isLetterOrDigit).uppercase()

    internal fun filterBusArrivals(
        predictions: List<Arrival>,
        stopId: String,
        direction: String,
        stopIndex: Int,
        passes: List<BusStopPass>,
        destinationsAtStop: (String) -> DestinationIndex
    ): List<Arrival> {
        fun Arrival.matchDirection(): Arrival? = when (this.direction) {
            direction -> this
            "inbound", "outbound" -> null
            else -> matchBusDirection(direction, destinationsAtStop(this.stopId))
        }
        val atStop = predictions.filter { it.stopId == stopId }.mapNotNull { it.matchDirection() }
        if (passes.none { it.stopIndex == stopIndex }) return atStop

        val vehicles = atStop.mapNotNullTo(mutableSetOf()) { it.vehicleId.takeIf(String::isNotEmpty) }
        // Use the same fallback for nearby predictions that can identify which visit this is.
        val neighbours = predictions.asSequence()
            .filter { it.stopId != stopId && it.vehicleId in vehicles }
            .mapNotNull { it.matchDirection() }
            .toList()
        return filterBusStopPass(atStop + neighbours, stopId, stopIndex, passes)
    }

    internal fun filterBusStopPass(
        predictions: List<Arrival>,
        stopId: String,
        stopIndex: Int,
        passes: List<BusStopPass>
    ): List<Arrival> {
        val atStop = predictions.filter { it.stopId == stopId }
        val knownVehicles = atStop.mapTo(mutableSetOf()) { it.vehicleId }.apply { remove("") }
        val byVehicle = predictions.filter { it.vehicleId in knownVehicles }.groupBy { it.vehicleId }
        val passByArrival = mutableMapOf<Arrival, Int>()
        for (vehiclePredictions in byVehicle.values) {
            val timeline = vehiclePredictions.groupBy { it.expectedArrival }.entries.sortedBy { it.key }
            val stopAtTime = timeline.map { (_, arrivals) -> arrivals.map { it.stopId }.distinct().singleOrNull() }
            for ((index, group) in timeline.withIndex()) {
                if (stopAtTime[index] != stopId) continue
                val previous = stopAtTime.getOrNull(index - 1)
                val next = stopAtTime.getOrNull(index + 1)
                // Consecutive predictions for the same vehicle can straddle two trips.
                // Assign a pass only when the neighboring stop evidence identifies one row.
                val matches = passes.filter {
                    (previous != null && it.previousStops.firstOrNull() == previous) ||
                        (next != null && it.nextStops.firstOrNull() == next)
                }.ifEmpty {
                    // When an adjacent prediction is missing, require two stops in route order.
                    // Stop at another prediction for this stop ID so evidence cannot cross that visit.
                    fun nearby(indices: IntProgression): List<String> = indices.asSequence()
                        .takeWhile { row -> timeline[row].value.none { it.stopId == stopId } }
                        .mapNotNull { stopAtTime[it] }.toList()
                    val earlier = nearby(index - 1 downTo 0)
                    val later = nearby(index + 1 until timeline.size)
                    passes.filter { matchesBusPassSegment(it.previousStops, earlier) || matchesBusPassSegment(it.nextStops, later) }
                }
                val matchedIndex = matches.map { it.stopIndex }.distinct().singleOrNull() ?: continue
                for (arrival in group.value) passByArrival[arrival] = matchedIndex
            }
        }
        return atStop.distinct().filter { (passByArrival[it] ?: stopIndex) == stopIndex }
    }

    private fun matchesBusPassSegment(orderedStops: List<String>, observedStops: List<String>): Boolean {
        val firstTwo = observedStops.asSequence().filter { it in orderedStops }.distinct().take(2).toList()
        return firstTwo.size == 2 && orderedStops.indexOf(firstTwo[0]) < orderedStops.lastIndexOf(firstTwo[1])
    }

    private suspend fun getLineArrivals(lineId: String): List<Arrival> {
        val key = lineId.lowercase()
        val line = arrivalsByLine.getOrPut(key) { LineArrivals() }
        return line.lock.withLock {
            val now = currentEpochSeconds
            val fetchedAt = line.fetchedAt
            if (fetchedAt == null || now - fetchedAt !in 0L until ARRIVALS_CACHE_SECONDS) {
                val response = requireNotNull(getJSONResponse<JsonArray>("$API/Line/${key.encodeURLPathPart()}/Arrivals")) {
                    "TfL arrivals unavailable"
                }
                line.predictions = response.mapNotNull { parseLineArrival(it.jsonObject) }
                line.fetchedAt = currentEpochSeconds
            }
            line.predictions
        }
    }

    private val atPlatformLocation = Regex("""At (?:(.+) )?Platform(?: .+)?""", RegexOption.IGNORE_CASE)

    private fun parseLineArrival(prediction: JsonObject): Arrival? {
        val expectedArrival = runCatching { prediction.optString("expectedArrival").parseInstant().epochSeconds }.getOrNull()
            ?: return null
        val timeToStation = prediction.optLong("timeToStation", default = -1L)
        return Arrival(
            stopId = prediction.optString("naptanId"),
            direction = prediction.predictionText("direction"),
            destination = prediction.predictionText("destinationName"),
            destinationId = prediction.predictionText("destinationNaptanId"),
            via = londonRailViaSuffix.find(prediction.optString("towards").trim())
                ?.groupValues?.get(1)?.trim().orEmpty(),
            platformName = prediction.optString("platformName"),
            expectedArrival = expectedArrival,
            vehicleId = (prediction["vehicleId"] as? JsonPrimitive)?.contentOrNull.orEmpty().trim(),
            predictionId = (prediction["id"] as? JsonPrimitive)?.contentOrNull.orEmpty().trim(),
            atPlatform = isAtStationPlatform(prediction, timeToStation)
        )
    }

    private fun isAtStationPlatform(prediction: JsonObject, timeToStation: Long): Boolean {
        val location = atPlatformLocation.matchEntire(prediction.optString("currentLocation").trim()) ?: return false
        val locationStation = location.groupValues[1]
        if (locationStation.isEmpty()) return true
        // A named platform farther away in time can be a later visit to this station.
        return timeToStation in 0L..60L &&
            normalizeLondonRouteSearch(locationStation.withoutLondonRailStationSuffix()) ==
            normalizeLondonRouteSearch(prediction.optString("stationName").withoutLondonRailStationSuffix())
    }

    private fun JsonObject.predictionText(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty().trim()

    internal fun Arrival.matchBusDirection(direction: String, index: DestinationIndex): Arrival? {
        if (this.direction == direction) return this
        if (this.direction == "inbound" || this.direction == "outbound") return null
        val candidates = if (destinationId.isEmpty()) index.stopsByName[destinationNameKey(destination)].orEmpty()
            else setOf(destinationId)
        val possibleDirections = index.stopsByDirection.filterValues { stops -> candidates.any { it in stops } }.keys
        if (possibleDirections.singleOrNull() != direction) return null
        return copy(direction = direction, destinationId = candidates.singleOrNull() ?: destinationId)
    }

    internal fun Arrival.matchRailDirection(
        direction: String,
        destinations: Set<String>?,
        destinationsInOtherDirections: Set<String>,
        destinationNames: Map<String, Set<String>>
    ): Arrival? {
        if (destinations == null) return takeIf { this.direction == direction }
        if (destinationId.isEmpty()) {
            val candidates = destinationNames[destinationNameKey(destination)].orEmpty()
            if (candidates.isEmpty()) return takeIf { destinations.isNotEmpty() && this.direction == direction }
            val matching = candidates.filter { it in destinations }
            if (matching.isEmpty()) return null
            if (this.direction != direction && candidates.any { it in destinationsInOtherDirections }) return null
            // A shared label can also identify a different branch in this direction.
            if (candidates.any { it !in destinations && it !in destinationsInOtherDirections }) return null
            return copy(destinationId = matching.singleOrNull().orEmpty())
        }
        if (destinationId !in destinations) return null
        if (destinationId !in destinationsInOtherDirections) return this
        // A loop can reach the same destination in either direction. Use TfL's direction when supplied.
        return when (this.direction) {
            "inbound", "outbound" -> takeIf { this.direction == direction }
            else -> this
        }
    }

    private fun Arrival.matchesThroughDirection(
        requestedDirection: String,
        canReachVia: (Arrival) -> Boolean
    ): Boolean = when (direction) {
        "inbound", "outbound" -> direction == requestedDirection
        else -> via.isNotBlank() && canReachVia(this)
    }

    suspend fun getRailDepartures(
        lineId: String, stopId: String, direction: String, destinations: Set<String>,
        destinationsInOtherDirections: Set<String>, destinationNames: Map<String, Set<String>>
    ): List<Arrival> {
        val line = lineId.lowercase()
        val key = line to stopId
        if (departuresByStation.size >= 128 && key !in departuresByStation) departuresByStation.clear()
        val cache = departuresByStation.getOrPut(key) { LineArrivals() }
        val predictions = cache.lock.withLock {
            val now = currentEpochSeconds
            val fetchedAt = cache.fetchedAt
            if (fetchedAt == null || now - fetchedAt !in 0L until ARRIVALS_CACHE_SECONDS) {
                val response = getJSONResponse<JsonArray>(
                    "$API/StopPoint/${stopId.encodeURLPathPart()}/ArrivalDepartures?lineIds=${line.encodeURLPathPart()}"
                ) ?: return@withLock emptyList()
                cache.predictions = response.mapNotNull { item ->
                    val row = item as? JsonObject ?: return@mapNotNull null
                    if (row.optString("departureStatus").startsWith("Cancel", ignoreCase = true)) return@mapNotNull null
                    val time = runCatching { row.optString("estimatedTimeOfDeparture").parseInstant().epochSeconds }
                        .getOrNull() ?: return@mapNotNull null
                    Arrival(
                        stopId = stopId,
                        direction = "",
                        destination = row.predictionText("destinationName"),
                        destinationId = row.predictionText("destinationNaptanId"),
                        via = "",
                        platformName = row.optString("platformName"),
                        expectedArrival = time,
                        vehicleId = "",
                        predictionId = "",
                        scheduledDeparture = runCatching { row.optString("scheduledTimeOfDeparture").parseInstant().epochSeconds }.getOrNull(),
                        estimatedStationArrival = runCatching { row.optString("estimatedTimeOfArrival").parseInstant().epochSeconds }.getOrNull()
                    )
                }
                cache.fetchedAt = currentEpochSeconds
            }
            cache.predictions
        }
        return predictions.mapNotNull { it.matchRailDirection(direction, destinations, destinationsInOtherDirections, destinationNames) }
    }

    fun railPlatformGroups(labels: List<String>, sharedTracks: List<Set<String>>): Collection<List<String>> {
        return labels.groupBy { label ->
            sharedTracks.firstOrNull { label in it } ?: setOf(label)
        }.values
    }

    fun mergeRailArrivals(
        predictions: List<Arrival>,
        sharedTracksByStop: Map<String, List<Set<String>>> = emptyMap()
    ): List<Arrival> {
        val byService = predictions.distinct().sortedBy { it.expectedArrival }.groupBy {
            RailArrivalKey(
                it.stopId, it.direction, it.destinationId.ifBlank { it.destination }, it.vehicleId,
                if (it.vehicleId.isEmpty()) it.predictionId else ""
            )
        }
        return byService.flatMap { (service, arrivals) ->
            // The same train can have different arrival estimates for its possible platforms.
            // Blank and zero-filled vehicle IDs cannot identify a train reliably.
            val hasVehicleId = service.vehicleId.isNotBlank() && service.vehicleId.any { it != '0' }
            val maxPlatformTimeDifference = if (hasVehicleId) RAIL_PLATFORM_MATCH_WINDOW_SECONDS else 1L
            if (service.vehicleId.isEmpty() && (service.predictionId.isEmpty() || service.destination.isEmpty())) {
                return@flatMap arrivals
            }
            val merged = buildList<Arrival> {
                for (arrival in arrivals) {
                    val previous = lastOrNull()
                    val labels = arrival.platformLabels
                    if (previous != null && arrival.expectedArrival - previous.expectedArrival <= maxPlatformTimeDifference &&
                        previous.platformLabels.isNotEmpty() && labels.isNotEmpty() &&
                        labels.none { it in previous.platformLabels }
                    ) {
                        this[lastIndex] = previous.withRailPlatformsFrom(arrival)
                    } else {
                        add(arrival)
                    }
                }
            }
            val sharedTracks = sharedTracksByStop[service.stopId].orEmpty()
            if (hasVehicleId || sharedTracks.isEmpty()) merged else mergeSameTrackArrivals(merged, sharedTracks)
        }.sortedBy { it.expectedArrival }
    }

    private fun mergeSameTrackArrivals(arrivals: List<Arrival>, sharedTracks: List<Set<String>>): List<Arrival> {
        val labels = arrivals.map { it.platformLabels.singleOrNull() }
        val matches = arrivals.mapIndexed { index, arrival ->
            val label = labels[index] ?: return@mapIndexed null
            val track = sharedTracks.firstOrNull { label in it } ?: return@mapIndexed null
            arrivals.indices.singleOrNull { otherIndex ->
                val otherLabel = labels[otherIndex]
                otherLabel != null && otherLabel != label && otherLabel in track &&
                    arrivals[otherIndex].via == arrival.via &&
                    abs(arrivals[otherIndex].expectedArrival - arrival.expectedArrival) <= RAIL_PLATFORM_MATCH_WINDOW_SECONDS
            }
        }
        // TfL can reuse a prediction ID for several trains. Pair only mutually unique matches.
        return arrivals.mapIndexedNotNull { index, arrival ->
            val otherIndex = matches[index]
            when {
                otherIndex == null || matches[otherIndex] != index -> arrival
                otherIndex > index -> arrival.withRailPlatformsFrom(arrivals[otherIndex])
                else -> null
            }
        }
    }

    private fun Arrival.withRailPlatformsFrom(other: Arrival): Arrival = copy(
        via = via.ifBlank { other.via },
        matchedLineArrival = listOfNotNull(matchedLineArrival, other.matchedLineArrival).minOrNull(),
        atPlatform = atPlatform || other.atPlatform,
        mergedPlatformLabels = (platformLabels + other.platformLabels).sortedWith(
            compareBy({ it.takeWhile(Char::isDigit).toIntOrNull() ?: Int.MAX_VALUE }, { it })
        )
    )

    fun mergeRailDepartureSources(arrivals: List<Arrival>, departures: List<Arrival>): List<Arrival> {
        if (departures.isEmpty()) return arrivals
        // TfL's station board supplies the boarding time, including trains missing from line arrivals.
        val confirmedArrivals = arrivals.filter { it.platformLabels.isNotEmpty() }.toMutableList()
        val boardingTimes = departures.map { departure ->
            val arrivalTime = departure.estimatedStationArrival ?: departure.expectedArrival
            val platform = departure.platformLabels
            val destinationName = destinationNameKey(departure.destination)
            val match = confirmedArrivals.indices.filter { index ->
                val arrival = confirmedArrivals[index]
                val sameDestination = if (arrival.destinationId.isNotEmpty() && departure.destinationId.isNotEmpty()) {
                    arrival.destinationId == departure.destinationId
                } else {
                    destinationName.isNotEmpty() && destinationNameKey(arrival.destination) == destinationName
                }
                sameDestination &&
                    abs(arrival.expectedArrival - arrivalTime) <= 60 &&
                    (platform.isEmpty() || arrival.platformLabels.any(platform::contains))
            }.minByOrNull { abs(confirmedArrivals[it].expectedArrival - arrivalTime) }
                ?: return@map departure
            val arrival = confirmedArrivals.removeAt(match)
            departure.copy(
                platformName = departure.platformName.takeIf { platform.isNotEmpty() } ?: arrival.platformName,
                via = arrival.via,
                matchedLineArrival = arrival.expectedArrival,
                atPlatform = arrival.atPlatform
            )
        }
        return boardingTimes + confirmedArrivals
    }

    private data class RailArrivalKey(
        val stopId: String,
        val direction: String,
        val destination: String,
        val vehicleId: String,
        val predictionId: String
    )

    private val platformPrefix = Regex("\\bPlatforms?\\s+", RegexOption.IGNORE_CASE)
    private val platformToken = Regex("[0-9]{1,2}[A-Za-z]?|[A-Za-z]")
    private val platformSeparator = Regex("""\s*(?:/|&|,|\band\b)\s*""", RegexOption.IGNORE_CASE)

    data class Arrival(
        val stopId: String,
        val direction: String,
        val destination: String,
        val expectedArrival: Long,
        val destinationId: String,
        val via: String,
        val platformName: String,
        val vehicleId: String,
        val predictionId: String,
        private val mergedPlatformLabels: List<String>? = null,
        val scheduledDeparture: Long? = null,
        val estimatedStationArrival: Long? = null,
        val matchedLineArrival: Long? = null,
        val atPlatform: Boolean = false,
        val awaitingTripStart: Boolean = false,
        val predictedOriginDeparture: Long? = null
    ) {
        // Retain returned rail predictions after their ETA so the board can show them as arrived.
        fun isCurrentLinePrediction(now: Long, includeArrived: Boolean): Boolean =
            includeArrived || expectedArrival >= now

        fun hasArrived(now: Long): Boolean = atPlatform || minOf(expectedArrival, matchedLineArrival ?: expectedArrival) <= now

        val platformLabels: List<String>
            get() {
                mergedPlatformLabels?.let { return it }
                val value = platformPrefix.find(platformName)?.let { platformName.substring(it.range.last + 1) }
                    ?: platformName.trim()
                return value.split(platformSeparator).map(String::trim)
                    .filter(platformToken::matches).map(String::uppercase).distinct()
            }
    }
}
