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

import com.loohp.londontransporteta.common.utils.FormattedText
import com.loohp.londontransporteta.common.utils.IOSerializable
import com.loohp.londontransporteta.common.utils.Immutable
import com.loohp.londontransporteta.common.utils.JSONSerializable
import com.loohp.londontransporteta.common.utils.asFormattedText
import com.loohp.londontransporteta.common.utils.optJsonObject
import io.ktor.utils.io.ByteReadChannel
import kotlinx.io.Sink
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject


@Immutable
class LocalizedFormattedText(val en: FormattedText) : JSONSerializable, IOSerializable {

    companion object {

        val EMPTY = LocalizedFormattedText("".asFormattedText())

        fun deserialize(json: JsonObject): LocalizedFormattedText {
            val en = FormattedText.deserialize(json.optJsonObject("en")!!)
            return LocalizedFormattedText(en)
        }

        suspend fun deserialize(input: ByteReadChannel): LocalizedFormattedText {
            val en = FormattedText.deserialize(input)
            return LocalizedFormattedText(en)
        }
    }

    operator fun get(language: String): FormattedText {
        return en
    }

    operator fun component1(): FormattedText {
        return this.en
    }

    operator fun plus(other: LocalizedFormattedText): LocalizedFormattedText {
        return LocalizedFormattedText(en + other.en)
    }

    operator fun plus(other: String): LocalizedFormattedText {
        val formattedOther = other.asFormattedText()
        return LocalizedFormattedText(en + formattedOther)
    }

    override fun toString(): String {
        return en.string
    }

    override fun serialize(): JsonObject {
        return buildJsonObject {
            put("en", en.serialize())
        }
    }

    override fun serialize(out: Sink) {
        en.serialize(out)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || this::class != other::class) return false

        other as LocalizedFormattedText

        return en == other.en
    }

    override fun hashCode(): Int {
        return en.hashCode()
    }

}

inline fun FormattedText.asLocalizedText(): LocalizedFormattedText {
    return LocalizedFormattedText(this)
}
