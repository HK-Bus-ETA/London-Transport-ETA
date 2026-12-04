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

import com.loohp.londontransporteta.common.utils.IOSerializable
import com.loohp.londontransporteta.common.utils.Immutable
import com.loohp.londontransporteta.common.utils.JSONSerializable
import com.loohp.londontransporteta.common.utils.SmallSize
import com.loohp.londontransporteta.common.utils.buildFormattedString
import com.loohp.londontransporteta.common.utils.mapToSet
import com.loohp.londontransporteta.common.utils.optJsonArray
import com.loohp.londontransporteta.common.utils.optJsonObject
import com.loohp.londontransporteta.common.utils.optString
import com.loohp.londontransporteta.common.utils.readCollection
import com.loohp.londontransporteta.common.utils.readNullable
import com.loohp.londontransporteta.common.utils.readString
import com.loohp.londontransporteta.common.utils.toJsonArray
import com.loohp.londontransporteta.common.utils.writeCollection
import com.loohp.londontransporteta.common.utils.writeNullable
import com.loohp.londontransporteta.common.utils.writeString
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.charsets.Charsets
import io.ktor.utils.io.readInt
import kotlinx.io.Sink
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

@Serializable
@Immutable
data class Stop(
    val location: Coordinates,
    val name: LocalizedText,
    val remark: LocalizedText? = null
): JSONSerializable, IOSerializable {

    companion object {

        fun deserialize(json: JsonObject): Stop {
            val location = Coordinates.deserialize(json.optJsonObject("location")!!)
            val name = LocalizedText.deserialize(json.optJsonObject("name")!!)
            val remark = if (json.contains("remark")) LocalizedText.deserialize(json.optJsonObject("remark")!!) else null
            return Stop(location, name, remark)
        }

        suspend fun deserialize(input: ByteReadChannel): Stop {
            val location = Coordinates.deserialize(input)
            val name = LocalizedText.deserialize(input)
            val remark = input.readNullable { LocalizedText.deserialize(it) }
            return Stop(location, name, remark)
        }

    }

    val remarkedName: LocalizedFormattedText by lazy { remark?.let {
        LocalizedFormattedText(
            buildFormattedString {
                append(name.en)
                if (!it.en.startsWith(" ")) {
                    append(" ")
                }
                append(it.en, SmallSize)
            }
        )
    }?: name.asFormattedText() }

    val stopLetterSuffix: String get() = remark?.en?.trim()?.takeIf { it.isNotEmpty() }?.let { " $it" }.orEmpty()

    val nameWithStopLetter: LocalizedFormattedText by lazy {
        val suffix = stopLetterSuffix
        LocalizedFormattedText(
            buildFormattedString {
                append(name.en)
                if (suffix.isNotEmpty()) append(suffix, SmallSize)
            }
        )
    }

    override fun serialize(): JsonObject {
        return buildJsonObject {
            put("location", location.serialize())
            put("name", name.serialize())
            if (remark != null) {
                put("remark", remark.serialize())
            }
        }
    }

    override fun serialize(out: Sink) {
        location.serialize(out)
        name.serialize(out)
        out.writeNullable(remark) { o, v -> v.serialize(o) }
    }

}
