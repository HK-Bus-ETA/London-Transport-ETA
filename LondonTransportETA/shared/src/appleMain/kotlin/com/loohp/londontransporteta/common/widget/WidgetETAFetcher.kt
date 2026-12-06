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

package com.loohp.londontransporteta.common.widget

import com.loohp.londontransporteta.common.objects.Operator
import com.loohp.londontransporteta.common.objects.Route
import com.loohp.londontransporteta.common.objects.WidgetPrecomputedData
import com.loohp.londontransporteta.common.objects.endOfLineText
import com.loohp.londontransporteta.common.objects.idBound
import com.loohp.londontransporteta.common.objects.isTrain
import com.loohp.londontransporteta.common.shared.LondonBusData
import com.loohp.londontransporteta.common.utils.londonTimeZone
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

data class WidgetETAResult(
    val lines: List<WidgetLineEntry>,
    val hasServices: Boolean
)

fun getEtaWidget(stopId: String, stopIndex: Int, co: Operator, route: Route, precomputedData: WidgetPrecomputedData): WidgetETAResult = runBlocking {
    if (co === Operator.RAIL_REPLACEMENT_BUS) {
        return@runBlocking WidgetETAResult(emptyList(), false)
    }
    try {
        val direction = route.idBound(co).substringBefore(':')
        val arrivals = if (co.isTrain) {
            val downstream = (precomputedData.allBranches + route).flatMap { branch ->
                val stops = branch.stops[co].orEmpty()
                val index = (stopIndex - 1).takeIf { stops.getOrNull(it) == stopId } ?: stops.indexOf(stopId)
                if (index < 0) emptyList() else stops.drop(index + 1)
            }.toSet()
            if (downstream.isEmpty()) {
                return@runBlocking WidgetETAResult(listOf(route.endOfLineText.en.toWidgetLineEntry()), false)
            }
            LondonBusData.mergeRailArrivals(LondonBusData.getArrivals(route.routeNumber, stopId, direction, downstream))
        } else {
            LondonBusData.getArrivals(route.routeNumber, stopId, direction)
        }
        WidgetETAResult(arrivals.map {
            Instant.fromEpochSeconds(it.expectedArrival).toLocalDateTime(londonTimeZone).toWidgetLineEntry()
        }, arrivals.isNotEmpty())
    } catch (e: Exception) {
        e.printStackTrace()
        WidgetETAResult(emptyList(), false)
    }
}
