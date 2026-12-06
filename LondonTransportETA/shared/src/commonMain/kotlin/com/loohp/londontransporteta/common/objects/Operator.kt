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

import co.touchlab.stately.collections.ConcurrentMutableMap
import co.touchlab.stately.concurrency.AtomicInt
import co.touchlab.stately.concurrency.synchronize
import com.loohp.londontransporteta.common.appcontext.AppIntent
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.common.utils.Immutable
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable(with = OperatorSerializer::class)
@Immutable
class Operator private constructor(
    val name: String,
    val ordinal: Int,
    private val stopIdPattern: Regex?,
    val isBuiltIn: Boolean,
    val displayName: String = name,
    val shortName: String = displayName,
    val color: Long = 0,
    val modeLabel: String = "",
    val isRail: Boolean = false,
    val hasTfLTimetable: Boolean = false
) : Comparable<Operator> {

    companion object {

        private val VALUES: ConcurrentMutableMap<String, Operator> = ConcurrentMutableMap()
        private val COUNTER = AtomicInt(-1)

        val BUSES = Operator(
            "buses", COUNTER.incrementAndGet(), Regex("^490[A-Z0-9]+$"), true,
            displayName = "Buses", color = 0xFFE53935, modeLabel = "Buses"
        ).also { VALUES[it.name] = it }

        val RAIL_REPLACEMENT_BUS = Operator(
            "rail_replacement_bus", COUNTER.incrementAndGet(), null, true,
            displayName = "Rail replacement bus", shortName = "RRB", color = BUSES.color, modeLabel = "RRB"
        ).also { VALUES[it.name] = it }

        val BAKERLOO = createRail("bakerloo", "Bakerloo", "BL", 0xFFB36305)
        val CENTRAL = createRail("central", "Central", "CEN", 0xFFE32017)
        val CIRCLE = createRail("circle", "Circle", "CIR", 0xFFFFD300)
        val DISTRICT = createRail("district", "District", "DIS", 0xFF00782A)
        val HAMMERSMITH_CITY = createRail("hammersmith-city", "Hammersmith & City", "H&C", 0xFFF3A9BB)
        val JUBILEE = createRail("jubilee", "Jubilee", "JUB", 0xFFA0A5A9)
        val METROPOLITAN = createRail("metropolitan", "Metropolitan", "MET", 0xFF9B0056)
        val NORTHERN = createRail("northern", "Northern", "NOR", 0xFF000000)
        val PICCADILLY = createRail("piccadilly", "Piccadilly", "PIC", 0xFF003688)
        val VICTORIA = createRail("victoria", "Victoria", "VIC", 0xFF0098D4)
        val WATERLOO_CITY = createRail("waterloo-city", "Waterloo & City", "W&C", 0xFF95CDBA)
        val DLR = createRail("dlr", "DLR", "DLR", 0xFF00A4A7, modeLabel = "DLR")
        val ELIZABETH = createRail("elizabeth", "Elizabeth line", "EL", 0xFF6950A1, modeLabel = "EL", hasTfLTimetable = false)
        val LIBERTY = createRail("liberty", "Liberty", "LIB", 0xFF61686B, modeLabel = "LO", hasTfLTimetable = false)
        val LIONESS = createRail("lioness", "Lioness", "LIO", 0xFFFFC80A, modeLabel = "LO", hasTfLTimetable = false)
        val MILDMAY = createRail("mildmay", "Mildmay", "MIL", 0xFF0077AD, modeLabel = "LO", hasTfLTimetable = false)
        val SUFFRAGETTE = createRail("suffragette", "Suffragette", "SUF", 0xFF5BBD72, modeLabel = "LO", hasTfLTimetable = false)
        val WEAVER = createRail("weaver", "Weaver", "WEA", 0xFF823A62, modeLabel = "LO", hasTfLTimetable = false)
        val WINDRUSH = createRail("windrush", "Windrush", "WIN", 0xFFDC241F, modeLabel = "LO", hasTfLTimetable = false)
        val TRAM = createRail("tram", "Tram", "Tram", 0xFF84B817, modeLabel = "Trams")

        private fun createRail(
            name: String,
            displayName: String,
            shortName: String,
            color: Long,
            modeLabel: String = "LU",
            hasTfLTimetable: Boolean = true
        ): Operator {
            return Operator(
                name, COUNTER.incrementAndGet(), null, false,
                displayName, shortName, color, modeLabel, isRail = true, hasTfLTimetable = hasTfLTimetable
            ).also { VALUES[it.name] = it }
        }

        fun valueOf(name: String): Operator {
            return VALUES.synchronize {
                VALUES.getOrPut(name.lowercase()) {
                    Operator(name, COUNTER.incrementAndGet(), null, false)
                }
            }
        }

        fun values(): Array<Operator> {
            return VALUES.synchronize { VALUES.values.toTypedArray() }.apply { sort() }
        }
    }

    private val railSearchCode = if (isRail) normalizeLondonRouteSearch(shortName) else null

    internal fun matchingRailSearchCode(query: String): String? =
        railSearchCode?.takeIf { it.startsWith(query) }

    fun matchStopIdPattern(stopId: String): Boolean {
        return stopIdPattern != null && stopIdPattern.matches(stopId)
    }

    override fun toString(): String {
        return name
    }

    override fun equals(other: Any?): Boolean {
        return this === other
    }

    @Suppress("RedundantOverride")
    override fun hashCode(): Int {
        return super.hashCode()
    }

    override fun compareTo(other: Operator): Int {
        return ordinal - other.ordinal
    }

}

object OperatorSerializer : KSerializer<Operator> {

    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("Operator", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): Operator {
        return Operator.valueOf(decoder.decodeString())
    }

    override fun serialize(encoder: Encoder, value: Operator) {
        encoder.encodeString(value.name)
    }

}

fun AppIntent.putExtra(name: String, value: Operator): AppIntent {
    if (Shared.isWearOS) {
        extras.putString(name, value.name)
    } else {
        extras.data[name] = value
    }
    return this
}
