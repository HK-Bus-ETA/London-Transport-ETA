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

import co.touchlab.stately.collections.ConcurrentMutableMap
import com.loohp.londontransporteta.common.objects.Operator
import com.loohp.londontransporteta.common.objects.RouteNoticeImportance
import com.loohp.londontransporteta.common.objects.RouteNoticeText
import com.loohp.londontransporteta.common.objects.asLocalizedText
import com.loohp.londontransporteta.common.utils.JsonIgnoreUnknownKeys
import com.loohp.londontransporteta.common.utils.applyPlatformHeaders
import com.loohp.londontransporteta.common.utils.bodyAsStringReadChannel
import com.loohp.londontransporteta.common.utils.currentEpochSeconds
import com.loohp.londontransporteta.common.utils.decodeFromStringReadChannel
import com.loohp.londontransporteta.common.utils.httpClient
import com.loohp.londontransporteta.common.utils.optJsonArray
import com.loohp.londontransporteta.common.utils.optJsonObject
import com.loohp.londontransporteta.common.utils.optString
import com.loohp.londontransporteta.common.utils.parseInstant
import io.ktor.client.plugins.timeout
import io.ktor.client.request.accept
import io.ktor.client.request.get
import io.ktor.client.request.headers
import io.ktor.client.request.parameter
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLPathPart
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

object LondonBusNotices {

    private const val CACHE_SECONDS = 5 * 60L
    private const val CACHE_LIMIT = 128
    private data class CachedStatus(val fetchedAt: Long, val statuses: JsonArray)

    private val cache = ConcurrentMutableMap<String, CachedStatus>()

    suspend fun get(line: String, operator: Operator = Operator.BUSES): List<RouteNoticeText> {
        val id = line.lowercase()
        val now = currentEpochSeconds
        val statuses = cache[id]?.takeIf { now - it.fetchedAt in 0L until CACHE_SECONDS }?.statuses
            ?: fetch(id).also {
                if (cache.size >= CACHE_LIMIT) cache.clear()
                cache[id] = CachedStatus(currentEpochSeconds, it)
            }
        return parseNotices(statuses, currentEpochSeconds, operator)
    }

    private suspend fun fetch(id: String): JsonArray {
        val response = httpClient.get("${LondonBusData.API}/Line/${id.encodeURLPathPart()}/Status") {
            headers { applyPlatformHeaders() }
            accept(ContentType.Application.Json)
            parameter("detail", true)
            timeout {
                requestTimeoutMillis = 15_000
                connectTimeoutMillis = 8_000
            }
        }
        check(response.status == HttpStatusCode.OK) { "TfL line status request failed (HTTP ${response.status.value})" }
        val lines = JsonIgnoreUnknownKeys.decodeFromStringReadChannel<JsonArray>(response.bodyAsStringReadChannel())
        val matchingLine = lines.filterIsInstance<JsonObject>().firstOrNull { it.optString("id").equals(id, true) }
        return checkNotNull(matchingLine) { "TfL line status unavailable for $id" }
            .optJsonArray("lineStatuses") ?: JsonArray(emptyList())
    }

    private fun parseNotices(statuses: JsonArray, now: Long, operator: Operator): List<RouteNoticeText> {
        return statuses.filterIsInstance<JsonObject>().mapNotNull { status ->
            val periods = status.optJsonArray("validityPeriods").orEmpty()
            if (periods.isNotEmpty() && periods.all { period ->
                    val window = period as? JsonObject
                    val start = runCatching { window?.optString("fromDate")?.parseInstant()?.epochSeconds }.getOrNull()
                    val end = runCatching { window?.optString("toDate")?.parseInstant()?.epochSeconds }.getOrNull()
                    start != null && start > now || end != null && end <= now
                }) return@mapNotNull null

            val disruption = status.optJsonObject("disruption")
            val body = disruption?.optString("description")?.trim().orEmpty().ifBlank {
                status.optString("reason").trim()
            }
            if (body.isBlank()) return@mapNotNull null

            val heading = body.substringBefore(": ").takeIf { it.length in 4..72 && it != body }
                ?: body.substringBefore(". ").let { if (it.length <= 88) it else it.take(87).trimEnd() + "…" }
            val contents = listOfNotNull(body, disruption?.optString("additionalInfo")?.trim())
                .filter { it.isNotEmpty() }.distinct().joinToString("\n\n")
            RouteNoticeText(
                title = heading.asLocalizedText(),
                co = operator,
                importance = if (disruption?.optString("category") == "PlannedWork") {
                    RouteNoticeImportance.NORMAL
                } else {
                    RouteNoticeImportance.IMPORTANT
                },
                isRealTitle = false,
                content = contents.asLocalizedText()
            )
        }.sorted().distinctBy { it.content.en }
    }
}
