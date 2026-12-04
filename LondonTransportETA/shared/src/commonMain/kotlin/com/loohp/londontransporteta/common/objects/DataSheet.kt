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

import com.loohp.londontransporteta.common.utils.IO
import com.loohp.londontransporteta.common.utils.Immutable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.datetime.LocalDate
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder


private fun String.formatHolidaysDate(): String {
    return if (length == 8 && !contains('-')) {
        "${substring(0, 4)}-${substring(4, 6)}-${substring(6, 8)}"
    } else {
        this
    }
}

object HolidaySerializer : KSerializer<LocalDate> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("Holiday", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): LocalDate {
        return LocalDate.parse(decoder.decodeString().formatHolidaysDate())
    }

    override fun serialize(encoder: Encoder, value: LocalDate) {
        encoder.encodeSerializableValue(LocalDate.serializer(), value)
    }
}

@Serializable
@Immutable
class DataSheet(
    val holidays: List<@Serializable(with = HolidaySerializer::class) LocalDate> = emptyList(),
    val routeList: Map<String, Route>,
    val stopList: Map<String, Stop>
) {

    val routeNumberList: Set<String> by lazy { routeList.values.asSequence().map { it.routeNumber }.toSet() }
    @Transient
    val standardSortedRouteKeys: Deferred<List<String>> = CoroutineScope(Dispatchers.IO).async {
        routeList.entries.asSequence().sortedWith(compareBy(routeComparator) { it.value }).map { it.key }.toList()
    }
    @Transient
    val routeNumberFirstSortedRouteKeys: Deferred<List<String>> = CoroutineScope(Dispatchers.IO).async {
        routeList.entries.asSequence().sortedWith(compareBy(routeComparatorRouteNumberFirst) { it.value }).map { it.key }.toList()
    }
    @Transient
    val routeKeysByStopId: Deferred<Map<String, Set<Pair<String, Int>>>> = CoroutineScope(Dispatchers.IO).async {
        val byStopId = mutableMapOf<String, MutableSet<Pair<String, Int>>>()
        for ((key, route) in routeList) {
            for (stopIds in route.stops.values) {
                for ((index, stopId) in stopIds.withIndex()) {
                    byStopId.getOrPut(stopId) { HashSet() }.add(key to index)
                }
            }
        }
        byStopId
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DataSheet) return false

        if (holidays != other.holidays) return false
        if (routeList != other.routeList) return false
        return stopList == other.stopList
    }

    override fun hashCode(): Int {
        var result = holidays.hashCode()
        result = 31 * result + routeList.hashCode()
        result = 31 * result + stopList.hashCode()
        return result
    }

}
