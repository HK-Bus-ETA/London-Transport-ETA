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
import com.loohp.londontransporteta.common.utils.londonTimeZone
import com.loohp.londontransporteta.common.utils.parseInstant
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.LocalTime
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlin.time.Instant

object NationalRailDepartures {

    private const val ENDPOINT = "https://nationalrail.londontransporteta.co.uk/rail/departures"
    private const val CACHE_SECONDS = 30L
    private val boards = ConcurrentMutableMap<String, CachedBoard>()

    // TfL NaPTAN IDs and the CRS codes used by Darwin's public departure boards.
    // The station board can group Elizabeth line platforms with the mainline station.
    private val elizabethLineCrs = mapOf(
        "910GABWDXR" to "ABW",
        "910GACTONML" to "AML",
        "910GBNHAM" to "BNM",
        "910GBONDST" to "BDS",
        "910GBRTWOOD" to "BRE",
        "910GCANWHRF" to "CWX",
        "910GCHDWLHT" to "CTH",
        "910GCUSTMHS" to "CUS",
        "910GEALINGB" to "EAL",
        "910GFRNDXR" to "ZFD",
        "910GFRSTGT" to "FOG",
        "910GGIDEAPK" to "GDP",
        "910GGODMAYS" to "GMY",
        "910GHANWELL" to "HAN",
        "910GHAYESAH" to "HAY",
        "910GHRLDWOD" to "HRO",
        "910GHTRWAPT" to "HXX",
        "910GHTRWTM4" to "HAF",
        "910GHTRWTM5" to "HWV",
        "910GILFORD" to "IFD",
        "910GIVER" to "IVR",
        "910GLANGLEY" to "LNY",
        "910GLIVST" to "LST",
        "910GLIVSTLL" to "LST",
        "910GMANRPK" to "MNP",
        "910GMDNHEAD" to "MAI",
        "910GMRYLAND" to "MYL",
        "910GPADTLL" to "PAD",
        "910GPADTON" to "PAD",
        "910GRDNGSTN" to "RDG",
        "910GROMFORD" to "RMF",
        "910GSHENFLD" to "SNF",
        "910GSLOUGH" to "SLO",
        "910GSTFD" to "SRA",
        "910GSTHALL" to "STL",
        "910GSVNKNGS" to "SVK",
        "910GTAPLOW" to "TAP",
        "910GTOTCTRD" to "TCR",
        "910GTWYFORD" to "TWY",
        "910GWCHAPXR" to "ZLW",
        "910GWDRYTON" to "WDT",
        "910GWEALING" to "WEA",
        "910GWOLWXR" to "WWC"
    )

    private class CachedBoard {
        val lock = Mutex()
        var board: Board? = null
        var fetchedAt: Long? = null
    }

    @Serializable
    data class Board(
        val crs: String, val generatedAt: String?, val departures: List<Departure>,
        val servicesAvailable: Boolean? = null
    )

    @Serializable
    data class Departure(
        val serviceId: String?,
        val operatorCode: String?,
        val platform: String?,
        val scheduledDeparture: String?,
        val cancelled: Boolean,
        val futureCancellation: Boolean,
        val destinations: List<Destination>,
        val callingPointGroups: List<CallingPointGroup>?,
        val operator: String? = null,
        val expectedDeparture: String? = null,
        val cancellationReason: String? = null,
        val delayReason: String? = null,
        val origins: List<Destination> = emptyList(),
        val length: Int? = null,
        val coaches: List<Coach> = emptyList(),
        val alerts: List<String> = emptyList(),
        val previousCallingPointGroups: List<CallingPointGroup>? = null,
        val serviceType: String? = null
    ) {
        val isBus: Boolean get() = serviceType.equals("bus", ignoreCase = true)
        val isTflRail: Boolean get() = operatorCode.equals("XR", ignoreCase = true) ||
            operatorCode.equals("LO", ignoreCase = true) ||
            operator.equals("Elizabeth line", ignoreCase = true) || operator.equals("London Overground", ignoreCase = true)
    }

    @Serializable
    data class Destination(val crs: String?, val name: String? = null, val via: String? = null)

    @Serializable
    data class CallingPointGroup(
        val serviceChangeRequired: Boolean,
        val associationCancelled: Boolean,
        val stops: List<CallingPoint>,
        val serviceType: String? = null
    )

    @Serializable
    data class CallingPoint(
        val crs: String?, val cancelled: Boolean, val name: String? = null,
        val scheduledTime: String? = null, val expectedTime: String? = null, val actualTime: String? = null,
        val delayReason: String? = null, val cancellationReason: String? = null
    )

    @Serializable
    data class Coach(
        val number: String?, val coachClass: String?, val toiletType: String?, val toiletStatus: String?
    )

    suspend fun getStationBoard(crs: String): Board? = getBoard(crs, 12_000L)

    private suspend fun getBoard(crs: String, timeout: Long = 2_000L): Board? {
        val cache = boards.getOrPut(crs) { CachedBoard() }
        return withTimeoutOrNull(timeout) {
            cache.lock.withLock {
                val now = currentEpochSeconds
                val maxAge = if (cache.board == null) 5L else CACHE_SECONDS
                if (cache.fetchedAt?.let { now - it in 0L until maxAge } != true) {
                    val board = getJSONResponse<Board>("$ENDPOINT/$crs")?.takeIf { it.crs == crs }
                    currentCoroutineContext().ensureActive()
                    cache.board = board
                    cache.fetchedAt = currentEpochSeconds
                }
                cache.board
            }
        }
    }

    internal suspend fun skippedElizabethLineStops(
        station: String,
        arrivals: List<LondonBusData.Arrival>,
        stationDepartures: List<LondonBusData.Arrival>,
        paths: Set<List<String>>
    ): Map<LondonBusData.Arrival, List<String>> {
        val stationCrs = elizabethLineCrs[station] ?: return emptyMap()
        val datedArrivals = arrivals.mapNotNull { arrival ->
            val scheduled = arrival.scheduledDeparture ?: stationDepartures.singleOrNull { departure ->
                departure.destinationId == arrival.destinationId &&
                    (departure.expectedArrival == arrival.expectedArrival ||
                        departure.estimatedStationArrival == arrival.expectedArrival) &&
                    (arrival.platformLabels.isEmpty() || departure.platformLabels.isEmpty() ||
                        arrival.platformLabels.any { it in departure.platformLabels })
            }?.scheduledDeparture
            scheduled?.let { arrival to it }
        }
        if (datedArrivals.isEmpty()) return emptyMap()

        val board = getBoard(stationCrs) ?: return emptyMap()
        val generatedAt = runCatching { board.generatedAt?.parseInstant()?.epochSeconds }.getOrNull() ?: return emptyMap()
        if (currentEpochSeconds - generatedAt !in -30L..90L) return emptyMap()
        val elizabethDepartures = board.departures.filter { it.operatorCode == "XR" }

        return datedArrivals.mapNotNull arrivalMatch@{ (arrival, scheduled) ->
            val destination = elizabethLineCrs[arrival.destinationId] ?: return@arrivalMatch null
            if (scheduled - generatedAt !in -3_600L..3_600L) return@arrivalMatch null
            val local = Instant.fromEpochSeconds(scheduled).toLocalDateTime(londonTimeZone)
            val time = LocalTime(local.hour, local.minute)
            val departure = elizabethDepartures.singleOrNull { service ->
                service.scheduledDeparture?.let { runCatching { LocalTime.parse(it) }.getOrNull() } == time &&
                    service.destinations.singleOrNull()?.crs == destination &&
                    (service.platform.isNullOrBlank() || arrival.platformLabels.isEmpty() ||
                        service.platform.trim().uppercase() in arrival.platformLabels)
            } ?: return@arrivalMatch null
            if (departure.serviceId.isNullOrBlank() || departure.cancelled || departure.futureCancellation) return@arrivalMatch null
            val calls = departure.callingPointGroups?.singleOrNull()
                ?.takeUnless { it.serviceChangeRequired || it.associationCancelled }
                ?.stops ?: return@arrivalMatch null
            if (calls.lastOrNull()?.let { it.crs == destination && !it.cancelled } != true) return@arrivalMatch null
            val callingCodes = calls.map { it.crs ?: return@arrivalMatch null }

            val possiblePaths = paths.mapNotNull stationPath@{ path ->
                val lastIndex = path.indexOf(arrival.destinationId)
                if (lastIndex < 0) return@stationPath null
                val section = path.take(lastIndex + 1)
                val codes = section.map { elizabethLineCrs[it] ?: return@stationPath null }
                if (callingCodes.isSubsequenceOf(codes)) section to codes else null
            }.distinctBy { it.second }
            // A shorter stopping pattern may omit intermediate stations. Only use the
            // longer path when it contains every other compatible pattern in order.
            val (section, codes) = possiblePaths.singleOrNull { (_, candidate) ->
                possiblePaths.all { (_, other) -> other.isSubsequenceOf(candidate) }
            } ?: return@arrivalMatch null
            val served = calls.filterNot { it.cancelled }.mapTo(hashSetOf()) { it.crs }
            arrival to section.filterIndexed { index, _ -> codes[index] !in served }
        }.toMap()
    }

    private fun <T> List<T>.isSubsequenceOf(path: List<T>): Boolean {
        var matched = 0
        for (stop in path) {
            if (matched == size) return true
            if (this[matched] == stop) matched++
        }
        return matched == size
    }
}
