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
package com.loohp.londontransporteta.common.objects

import com.loohp.londontransporteta.common.shared.Registry

fun Route.londonRailGroup(operator: Operator): String? {
    if (!operator.isRail || operator == Operator.TRAM) return null
    val direction = idBound(operator).substringBefore(':')
    val stops = stops[operator].orEmpty()
    val anchor = when (operator) {
        Operator.ELIZABETH -> if ("910GSHENFLD" in stops) "shenfield" else "abbey-wood"
        Operator.DLR -> when {
            "940GZZDLWLA" in stops -> "woolwich-arsenal"
            "940GZZDLBEC" in stops -> "beckton"
            else -> "lewisham"
        }
        else -> return direction
    }
    return "$direction:$anchor"
}

internal fun Route.londonRailListKey(operator: Operator): String? =
    londonRailGroup(operator)?.let { "$routeNumber,${operator.name},$it" }

/** Choose a branch that serves the station when opening a stop from a merged rail list. */
fun Route.londonRailBranchAtStop(operator: Operator, stop: Registry.StopData): Route {
    if (londonRailGroup(operator) == null || this in stop.branchIds) return this
    return stop.branchIds.maxByOrNull { it.stops[operator].orEmpty().size } ?: this
}

val elizabethSurfaceToThroughStation: Map<String, String> = mapOf(
    "910GLIVST" to "910GLIVSTLL",
    "910GPADTON" to "910GPADTLL"
)

fun normalizeLondonRouteSearch(query: String): String = query.filter { it.isLetterOrDigit() }.lowercase()

val Operator.isLondonTransport: Boolean get() = this === Operator.BUSES || this === Operator.RAIL_REPLACEMENT_BUS || isRail

val londonRailViaSuffix = Regex("""\s+(?:\(\s*)?via\s+(.+)$""", RegexOption.IGNORE_CASE)

private val railStationSuffix = Regex(
    " (?:London Overground Station|Elizabeth line Station|Underground Station|Overground Station|DLR Station|Railway Station|Rail Station|Train Station|Tramlink Stop|Tram Stop|Tram Station|Station)$",
    RegexOption.IGNORE_CASE
)

internal fun String.withoutLondonRailStationSuffix(): String {
    val label = trim()
    return if (label.equals("Battersea Power Station", ignoreCase = true)) label else label.replace(railStationSuffix, "")
}
