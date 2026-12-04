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

import com.loohp.londontransporteta.common.objects.GeneralDirection.Companion.ORDER
import kotlin.math.absoluteValue
import kotlin.math.min

enum class GeneralDirection(
    val bearing: Double
) {
    NORTH(0.0),
    EAST(90.0),
    SOUTH(180.0),
    WEST(270.0);

    companion object {
        val ORDER = listOf(null, NORTH, SOUTH, EAST, WEST)
    }

    val opposite: GeneralDirection get() = when (this) {
        NORTH -> SOUTH
        EAST -> WEST
        SOUTH -> NORTH
        WEST -> EAST
    }

    fun deviation(angle: Number): Double {
        val a = angle.toDouble() % 360
        val results = listOf(a - bearing, a - (bearing + 360))
        return results.minBy { it.absoluteValue }
    }
}

val GeneralDirection?.displayName: LocalizedText get() = when (this) {
    GeneralDirection.NORTH -> "N".asLocalizedText()
    GeneralDirection.EAST -> "E".asLocalizedText()
    GeneralDirection.SOUTH -> "S".asLocalizedText()
    GeneralDirection.WEST -> "W".asLocalizedText()
    null -> "All".asLocalizedText()
}

val GeneralDirection?.extendedDisplayName: LocalizedText get() = when (this) {
    GeneralDirection.NORTH -> "Northbound".asLocalizedText()
    GeneralDirection.EAST -> "Eastbound".asLocalizedText()
    GeneralDirection.SOUTH -> "Southbound".asLocalizedText()
    GeneralDirection.WEST -> "Westbound".asLocalizedText()
    null -> "All Routes".asLocalizedText()
}

fun GeneralDirection?.next(availableDirections: Collection<GeneralDirection>): GeneralDirection? {
    var current = this
    for (i in ORDER.indices) {
        val next = ORDER[(ORDER.indexOf(current) + 1) % ORDER.size]
        if (next == null || availableDirections.contains(next)) {
            return next
        }
        current = next
    }
    return null
}

fun Number.toGeneralDirection(availableDirections: Collection<GeneralDirection> = GeneralDirection.entries): GeneralDirection {
    val bearing = toDouble() % 360.0
    return availableDirections.minBy { min((it.bearing - bearing).absoluteValue, ((it.bearing + 360.0) - bearing).absoluteValue) }
}

enum class GeneralDirectionAxis(
    val directions: Set<GeneralDirection>
) {
    NORTH_SOUTH(GeneralDirection.NORTH, GeneralDirection.SOUTH),
    EAST_WEST(GeneralDirection.EAST, GeneralDirection.WEST);

    constructor(vararg directions: GeneralDirection): this(directions.toSet())
}

val GeneralDirection.axis: GeneralDirectionAxis get() = GeneralDirectionAxis.entries.first { it.directions.contains(this) }