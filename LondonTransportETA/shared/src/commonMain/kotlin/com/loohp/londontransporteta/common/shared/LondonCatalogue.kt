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

import com.loohp.londontransporteta.common.objects.LocalizedText
import com.loohp.londontransporteta.common.objects.Coordinates
import com.loohp.londontransporteta.common.objects.DataContainer
import com.loohp.londontransporteta.common.objects.DataSheet
import com.loohp.londontransporteta.common.objects.FirstStopTimetable
import com.loohp.londontransporteta.common.objects.Operator
import com.loohp.londontransporteta.common.objects.RailStationInfo
import com.loohp.londontransporteta.common.objects.Route
import com.loohp.londontransporteta.common.objects.SplashEntry
import com.loohp.londontransporteta.common.objects.Stop
import com.loohp.londontransporteta.common.objects.withoutLondonRailStationSuffix
import com.loohp.londontransporteta.common.utils.JsonIgnoreUnknownKeys
import com.loohp.londontransporteta.common.utils.currentTimeMillis
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
internal data class LondonCatalogue(
    val routes: Map<String, LondonRoute>,
    val stops: Map<String, LondonStop>,
    val catalogueVersion: String? = null,
    val updatedTime: Long? = null,
    val railStationInfo: Map<String, RailStationInfo> = emptyMap(),
    val holidays: List<LocalDate> = emptyList(),
    val splashEntries: List<SplashEntry>? = null,
    val busFlatFare: String? = null
) {

    fun toDataContainer(): DataContainer {
        require(routes.isNotEmpty() && stops.isNotEmpty())
        val routeList = routes.mapValues { (_, route) ->
            require(route.stops.isNotEmpty() && route.stops.all(stops::containsKey))
            val operator = Operator.valueOf(route.operator)
            val rail = operator.isRail
            Route(
                routeNumber = route.number,
                bound = mapOf(operator to route.direction),
                co = listOf(operator),
                serviceType = route.variant.toString(),
                orig = englishText(if (rail) route.origin.withoutLondonRailStationSuffix() else route.origin),
                dest = englishText(if (rail) route.destination.withoutLondonRailStationSuffix() else route.destination),
                stops = mapOf(operator to route.stops),
                firstStopTimetable = route.firstStopTimetable,
                replacementTimetable = route.replacementTimetable,
                replacementLiveLine = route.replacementLiveLine
            )
        }
        val railStopIds = routeList.values.asSequence()
            .flatMap { route -> route.stops.asSequence().filter { it.key.isRail }.flatMap { it.value.asSequence() } }
            .toSet()
        val stopList = stops.mapValues { (id, stop) ->
            val name = if (id in railStopIds) stop.name.withoutLondonRailStationSuffix() else stop.name
            val remark = stop.remark ?: stop.letter?.let(::legacyStopRemark)
            Stop(Coordinates(stop.lat, stop.lng), englishText(name), remark?.let(::englishText))
        }
        return DataContainer(
            dataSheet = DataSheet(holidays = holidays, routeList = routeList, stopList = stopList),
            catalogueVersion = catalogueVersion,
            splashEntries = splashEntries,
            updatedTime = updatedTime ?: currentTimeMillis(),
            railStationInfo = railStationInfo,
            busFlatFare = busFlatFare
        )
    }

    companion object {

        fun decode(json: JsonObject): DataContainer {
            if ("dataSheet" in json) {
                val data = JsonIgnoreUnknownKeys.decodeFromJsonElement(DataContainer.serializer(), json)
                val sheet = data.dataSheet
                val busStopIds = sheet.routeList.values.flatMapTo(mutableSetOf()) { it.stops[Operator.BUSES].orEmpty() }
                if (busStopIds.isEmpty()) return data
                val stops = sheet.stopList.mapValues { (id, stop) ->
                    if (id in busStopIds) {
                        val remark = stop.remark?.en?.let(::legacyStopRemark)
                        stop.copy(remark = remark?.let(::englishText))
                    } else {
                        stop
                    }
                }
                return data.copy(dataSheet = DataSheet(holidays = sheet.holidays, routeList = sheet.routeList, stopList = stops))
            }
            return JsonIgnoreUnknownKeys.decodeFromJsonElement(serializer(), json).toDataContainer()
        }

        fun from(data: DataContainer): LondonCatalogue {
            val routes = data.dataSheet.routeList.mapValues { (_, route) ->
                val operator = route.co.single()
                LondonRoute(
                    number = route.routeNumber,
                    operator = operator.name,
                    direction = route.bound.getValue(operator),
                    variant = route.serviceType.toInt(),
                    origin = route.orig.en,
                    destination = route.dest.en,
                    stops = route.stops.getValue(operator),
                    firstStopTimetable = route.firstStopTimetable,
                    replacementTimetable = route.replacementTimetable,
                    replacementLiveLine = route.replacementLiveLine
                )
            }
            val stops = data.dataSheet.stopList.mapValues { (_, stop) ->
                LondonStop(stop.name.en, stop.location.lat, stop.location.lng, remark = stop.remark?.en)
            }
            return LondonCatalogue(
                routes = routes,
                stops = stops,
                catalogueVersion = data.catalogueVersion,
                updatedTime = data.updatedTime,
                railStationInfo = data.railStationInfo,
                holidays = data.dataSheet.holidays,
                splashEntries = data.splashEntries,
                busFlatFare = data.busFlatFare
            )
        }

        private fun legacyStopRemark(value: String): String? {
            val letter = value.trim()
            return when {
                letter.isEmpty() -> null
                letter.startsWith("(") && letter.endsWith(")") -> letter
                letter.startsWith("Stop ", ignoreCase = true) -> "($letter)"
                else -> "(Stop $letter)"
            }
        }

        private fun englishText(text: String): LocalizedText = LocalizedText(text)
    }
}

@Serializable
internal data class LondonRoute(
    val number: String,
    val operator: String,
    val direction: String,
    val variant: Int,
    val origin: String,
    val destination: String,
    val stops: List<String>,
    val firstStopTimetable: FirstStopTimetable? = null,
    val replacementTimetable: Map<String, List<List<Int>>> = emptyMap(),
    val replacementLiveLine: String? = null
)

@Serializable
internal data class LondonStop(
    val name: String,
    val lat: Double,
    val lng: Double,
    val letter: String? = null,
    val remark: String? = null
)
