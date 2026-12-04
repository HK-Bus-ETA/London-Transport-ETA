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
import com.loohp.londontransporteta.common.utils.optString
import com.loohp.londontransporteta.common.utils.readString
import com.loohp.londontransporteta.common.utils.writeString
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.charsets.Charsets
import kotlinx.io.Sink
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonIgnoreUnknownKeys
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@OptIn(ExperimentalSerializationApi::class)
@JsonIgnoreUnknownKeys
@Serializable
@Immutable
class LocalizedText(
    val en: String
) : JSONSerializable, IOSerializable {


    companion object {

        val EMPTY = LocalizedText("")

        fun deserialize(json: JsonObject): LocalizedText {
            return LocalizedText(json.optString("en"))
        }

        suspend fun deserialize(input: ByteReadChannel): LocalizedText {
            return LocalizedText(input.readString(Charsets.UTF_8))
        }

    }

    operator fun get(language: String): String {
        return en
    }

    operator fun component1(): String {
        return this.en
    }

    operator fun plus(other: LocalizedText): LocalizedText {
        return LocalizedText(en + other.en)
    }

    operator fun plus(other: String): LocalizedText {
        return LocalizedText(en + other)
    }

    inline infix fun anyEquals(other: LocalizedText): Boolean {
        return en == other.en
    }

    override fun toString(): String {
        return en
    }

    override fun serialize(): JsonObject {
        return buildJsonObject {
            put("en", en)
        }
    }

    override fun serialize(out: Sink) {
        out.writeString(en, Charsets.UTF_8)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || this::class != other::class) return false

        other as LocalizedText

        return en == other.en
    }

    override fun hashCode(): Int {
        return en.hashCode()
    }

}

inline fun LocalizedText.trim(): LocalizedText {
    return LocalizedText(en.trim())
}

inline fun LocalizedText.isEmpty(): Boolean {
    return !isNotEmpty()
}

inline fun LocalizedText.isBlank(): Boolean {
    return !isNotBlank()
}

inline fun LocalizedText.isNotEmpty(): Boolean {
    return en.isNotEmpty()
}

inline fun LocalizedText.isNotBlank(): Boolean {
    return en.isNotBlank()
}

inline fun String.asLocalizedText(): LocalizedText {
    return LocalizedText(this)
}

inline infix fun String.anyEquals(other: LocalizedText): Boolean {
    return this == other.en
}

fun <T> Iterable<T>.joinToLocalizedText(separator: LocalizedText = ", ".asLocalizedText(), prefix: LocalizedText = "".asLocalizedText(), postfix: LocalizedText = "".asLocalizedText(), limit: Int = -1, truncated: LocalizedText = "...".asLocalizedText(), transform: ((T) -> LocalizedText)? = null): LocalizedText {
    return LocalizedText(joinToString(separator.en, prefix.en, postfix.en, limit, truncated.en, transform?.let { f -> { f.invoke(it).en } }))
}

fun <T> Sequence<T>.joinToLocalizedText(separator: LocalizedText = ", ".asLocalizedText(), prefix: LocalizedText = "".asLocalizedText(), postfix: LocalizedText = "".asLocalizedText(), limit: Int = -1, truncated: LocalizedText = "...".asLocalizedText(), transform: ((T) -> LocalizedText)? = null): LocalizedText {
    return LocalizedText(joinToString(separator.en, prefix.en, postfix.en, limit, truncated.en, transform?.let { f -> { f.invoke(it).en } }))
}

fun Iterable<LocalizedText>.joinLocalizedText(separator: LocalizedText = ", ".asLocalizedText(), prefix: LocalizedText = "".asLocalizedText(), postfix: LocalizedText = "".asLocalizedText(), limit: Int = -1, truncated: LocalizedText = "...".asLocalizedText(), transform: ((LocalizedText) -> LocalizedText)? = null): LocalizedText {
    val en = mutableListOf<String>()
    for ((index, text) in withIndex()) {
        val transformed = transform?.takeIf { limit < 0 || index < limit }?.invoke(text)?: text
        en.add(transformed.en)
    }
    return LocalizedText(en.joinToString(separator.en, prefix.en, postfix.en, limit, truncated.en))
}

fun Sequence<LocalizedText>.joinLocalizedText(separator: LocalizedText = ", ".asLocalizedText(), prefix: LocalizedText = "".asLocalizedText(), postfix: LocalizedText = "".asLocalizedText(), limit: Int = -1, truncated: LocalizedText = "...".asLocalizedText(), transform: ((LocalizedText) -> LocalizedText)? = null): LocalizedText {
    val en = mutableListOf<String>()
    for ((index, text) in withIndex()) {
        val transformed = transform?.takeIf { limit < 0 || index < limit }?.invoke(text)?: text
        en.add(transformed.en)
    }
    return LocalizedText(en.joinToString(separator.en, prefix.en, postfix.en, limit, truncated.en))
}
