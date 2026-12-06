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

import com.loohp.londontransporteta.common.appcontext.AppContext
import com.loohp.londontransporteta.common.utils.IOSerializable
import com.loohp.londontransporteta.common.utils.Immutable
import com.loohp.londontransporteta.common.utils.IntOrStringAsStringSerializer
import com.loohp.londontransporteta.common.utils.JSONSerializable
import com.loohp.londontransporteta.common.utils.mapToMutableList
import com.loohp.londontransporteta.common.utils.mapToMutableMap
import com.loohp.londontransporteta.common.utils.optJsonArray
import com.loohp.londontransporteta.common.utils.optJsonObject
import com.loohp.londontransporteta.common.utils.optString
import com.loohp.londontransporteta.common.utils.readCollection
import com.loohp.londontransporteta.common.utils.readMap
import com.loohp.londontransporteta.common.utils.readString
import com.loohp.londontransporteta.common.utils.toJsonArray
import com.loohp.londontransporteta.common.utils.toJsonObject
import com.loohp.londontransporteta.common.utils.writeCollection
import com.loohp.londontransporteta.common.utils.writeMap
import com.loohp.londontransporteta.common.utils.writeString
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.charsets.Charsets
import kotlinx.io.Sink
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

@Serializable
@Immutable
class Route(
    @SerialName("route") val routeNumber: String,
    val bound: Map<Operator, String>,
    val co: List<Operator>,
    @Serializable(with = IntOrStringAsStringSerializer::class) val serviceType: String,
    val dest: LocalizedText,
    val orig: LocalizedText,
    val stops: Map<Operator, List<String>>,
    val firstStopTimetable: FirstStopTimetable? = null,
    // The full schedule is stored by LondonCatalogue. Widget route snapshots stay small.
    @Transient val replacementTimetable: Map<String, List<List<Int>>> = emptyMap(),
    @Transient val replacementLiveLine: String? = null
) : JSONSerializable, IOSerializable {

    companion object {

        fun deserialize(json: JsonObject): Route {
            val route = json.optString("route")
            val bound = json.optJsonObject("bound")!!.mapToMutableMap({ Operator.valueOf(it) }, { it.jsonPrimitive.content })
            val co = json.optJsonArray("co")!!.map { Operator.valueOf(it.jsonPrimitive.content) }
            val serviceType = json.optString("serviceType")

            val dest = LocalizedText.deserialize(json.optJsonObject("dest")!!)
            val orig = LocalizedText.deserialize(json.optJsonObject("orig")!!)
            val stops = json.optJsonObject("stops")!!.mapToMutableMap({ Operator.valueOf(it) }, { it.jsonArray.mapToMutableList { e -> e.jsonPrimitive.content } })
            return Route(route, bound, co, serviceType, dest, orig, stops)
        }

        suspend fun deserialize(input: ByteReadChannel): Route {
            val route = input.readString(Charsets.UTF_8)
            val bound = input.readMap(linkedMapOf()) { Operator.valueOf(it.readString(Charsets.UTF_8)) to it.readString(Charsets.UTF_8) }
            val co = input.readCollection(mutableListOf()) { Operator.valueOf(it.readString(Charsets.UTF_8)) }
            val serviceType = input.readString(Charsets.UTF_8)

            val dest = LocalizedText.deserialize(input)
            val orig = LocalizedText.deserialize(input)
            val stops = input.readMap(linkedMapOf()) { Operator.valueOf(it.readString(Charsets.UTF_8)) to it.readCollection(mutableListOf()) { it1 -> it1.readString(Charsets.UTF_8) } }
            return Route(route, bound, co, serviceType, dest, orig, stops)
        }
    }

    override fun serialize(): JsonObject {
        return buildJsonObject {
            put("route", routeNumber)
            put("bound", bound.toJsonObject { it })
            put("co", co.asSequence().map { o -> o.name }.toJsonArray())
            put("serviceType", serviceType)
            put("dest", dest.serialize())
            put("orig", orig.serialize())
            put("stops", stops.toJsonObject { it.toJsonArray() })
        }
    }

    override fun serialize(out: Sink) {
        out.writeString(routeNumber, Charsets.UTF_8)
        out.writeMap(bound) { o, k, v -> o.writeString(k.name, Charsets.UTF_8) to o.writeString(v, Charsets.UTF_8) }
        out.writeCollection(co) { o, t -> o.writeString(t.name, Charsets.UTF_8) }
        out.writeString(serviceType, Charsets.UTF_8)

        dest.serialize(out)
        orig.serialize(out)
        out.writeMap(stops) { o, k, v -> o.writeString(k.name, Charsets.UTF_8) to o.writeCollection(v) { o1, t1 -> o1.writeString(t1, Charsets.UTF_8) } }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Route) return false

        if (routeNumber != other.routeNumber) return false
        if (bound != other.bound) return false
        if (co != other.co) return false
        if (serviceType != other.serviceType) return false

        if (dest != other.dest) return false
        if (orig != other.orig) return false
        return stops == other.stops
    }

    override fun hashCode(): Int {
        var result = routeNumber.hashCode()
        result = 31 * result + bound.hashCode()
        result = 31 * result + co.hashCode()
        result = 31 * result + serviceType.hashCode()

        result = 31 * result + dest.hashCode()
        result = 31 * result + orig.hashCode()
        result = 31 * result + stops.hashCode()
        return result
    }

    override fun toString(): String {
        val co = co.firstCo()!!
        return "$co $routeNumber ${idBoundWithRegion(co)} ($serviceType): ${super.toString()}"
    }
}

fun Route.toRouteSearchResult(instance: AppContext): RouteSearchResultEntry {
    val routeKey = getRouteKey(instance)!!
    return RouteSearchResultEntry(routeKey, this, co.firstCo()!!)
}

inline infix fun Route?.strictEquals(other: Route?): Boolean {
    return this == other
}