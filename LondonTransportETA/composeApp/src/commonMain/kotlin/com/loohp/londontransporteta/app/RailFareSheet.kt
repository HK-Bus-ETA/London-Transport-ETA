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

package com.loohp.londontransporteta.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.loohp.londontransporteta.common.utils.currentEpochSeconds
import com.loohp.londontransporteta.common.utils.getJSONResponse
import com.loohp.londontransporteta.compose.PlatformText
import io.ktor.http.encodeURLQueryComponent
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

private enum class RailFarePassenger(val apiValue: String, val label: String) {
    ADULT("Adult", "Adult"),
    HALF("Age16To18", "Half"),
    RAILCARD("Railcard", "National Railcard"),
    DISABLED_RAILCARD("DisabledPersonsRailcard", "Disabled Persons Railcard")
}

internal data class RailFareStation(val id: String, val name: String, val crs: String? = null)

internal val heathrowTerminalStopGroups = listOf(
    setOf("910GHTRWAPT", "940GZZLUHRC"),
    setOf("910GHTRWTM4", "940GZZLUHR4"),
    setOf("910GHTRWTM5", "940GZZLUHR5")
)

private val heathrowFreeTravelStops = heathrowTerminalStopGroups.flatten().toSet() + "940GZZLUHNX"

private fun fareStopId(id: String): String = if (id == "910GCLPHMJ1") "910GCLPHMJC" else id

internal fun railFareSameStation(origin: String, destination: String): Boolean =
    fareStopId(origin) == fareStopId(destination) ||
        heathrowTerminalStopGroups.any { origin in it && destination in it }

private fun isFreeHeathrowJourney(origin: String, destination: String): Boolean =
    !railFareSameStation(origin, destination) &&
        origin in heathrowFreeTravelStops && destination in heathrowFreeTravelStops

internal class RailFareCache {
    private val entries = linkedMapOf<Pair<String, String>, Pair<Long, List<JsonArray>>>()
    private val stationIds = mutableMapOf<String, String>()

    suspend fun nationalRailStation(board: NationalRailMapStation): RailFareStation? {
        board.fareStopId?.takeIf { it.startsWith("910G") }?.let { return RailFareStation(it, board.name, board.crs) }
        stationIds[board.crs]?.let { return RailFareStation(it, board.name, board.crs) }
        val hub = "HUB${board.crs}"
        val id = withTimeoutOrNull(8_000L) {
            val stop = getJSONResponse<JsonObject>("https://api.tfl.gov.uk/StopPoint/$hub")
            matchingRailStation(stop?.fareObjects("children").orEmpty(), board.name)?.let { return@withTimeoutOrNull it }
            val query = board.name.encodeURLQueryComponent()
            val results = getJSONResponse<JsonObject>("https://api.tfl.gov.uk/StopPoint/Search?modes=national-rail&query=$query")
            matchingRailStation(results?.fareObjects("matches").orEmpty(), board.name)
        } ?: return null
        if (stationIds.size >= 64) stationIds.clear()
        stationIds[board.crs] = id
        return RailFareStation(id, board.name, board.crs)
    }

    suspend fun fetch(origin: String, destination: String): List<JsonArray>? = coroutineScope {
        val key = fareStopId(origin) to fareStopId(destination)
        entries[key]?.takeIf { currentEpochSeconds - it.first in 0L until 3600L }?.let { return@coroutineScope it.second }
        val responses = RailFarePassenger.entries.map { passenger ->
            async {
                withTimeoutOrNull(12_000) {
                    getJSONResponse<JsonArray>(
                        "https://api.tfl.gov.uk/StopPoint/${key.first}/FareTo/${key.second}?passengerType=${passenger.apiValue}"
                    )
                }
            }
        }.awaitAll()
        ensureActive()
        if (responses.any { it == null }) return@coroutineScope null
        val result = responses.filterNotNull()
        entries.remove(key)
        if (entries.size >= 32) entries.remove(entries.keys.first())
        entries[key] = currentEpochSeconds to result
        result
    }
}

internal fun railFareStationNameKey(name: String): String = name.trim().lowercase()
    .removeSuffix(" national rail station").removeSuffix(" railway station").removeSuffix(" rail station")
    .removeSuffix(" underground station").removeSuffix(" dlr station")
    .removePrefix("london ").filter(Char::isLetterOrDigit)

private fun matchingRailStation(stations: List<JsonObject>, name: String): String? {
    val target = railFareStationNameKey(name)
    return stations.mapNotNull { station ->
        val id = station.fareText("id")?.takeIf { it.startsWith("910G") } ?: return@mapNotNull null
        val label = station.fareText("commonName") ?: station.fareText("name") ?: return@mapNotNull null
        id.takeIf { railFareStationNameKey(label) == target }
    }.distinct().singleOrNull()
}

private data class RailFarePrices(val peak: String?, val offPeak: String?, val paper: String?)

private fun JsonObject.fareText(key: String): String? = (get(key) as? JsonPrimitive)?.contentOrNull
private fun JsonObject.fareObjects(key: String): List<JsonObject> = (get(key) as? JsonArray).orEmpty().filterIsInstance<JsonObject>()

private fun railFareTables(responses: List<JsonArray>): Map<String, Map<RailFarePassenger, RailFarePrices>> {
    val tables = linkedMapOf<String, MutableMap<RailFarePassenger, RailFarePrices>>()
    for ((passenger, sections) in RailFarePassenger.entries.zip(responses)) {
        for (section in sections.filterIsInstance<JsonObject>()) {
            for (row in section.fareObjects("rows")) {
                if (row.fareText("passengerType") != passenger.apiValue) continue
                val condition = row.fareText("routeDescription")?.trim().orEmpty().ifBlank {
                    row.fareText("displayName") ?: "Default route"
                }
                val fares = row.fareObjects("ticketsAvailable")
                fun price(type: String, time: String? = null): String? = fares.firstNotNullOfOrNull { ticket ->
                    val ticketType = (ticket["ticketType"] as? JsonObject)?.fareText("type")?.trim()
                    val ticketTime = (ticket["ticketTime"] as? JsonObject)?.fareText("type")?.trim()
                    if (ticketType != type || (time != null && ticketTime != time)) return@firstNotNullOfOrNull null
                    val cost = ticket.fareText("cost") ?: return@firstNotNullOfOrNull null
                    val amount = cost.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 }
                        ?: return@firstNotNullOfOrNull null
                    if (amount == 0.0) "£0.00" else "£$cost"
                }
                val anytime = price("Pay as you go", "Anytime")
                tables.getOrPut(condition) { linkedMapOf() }.getOrPut(passenger) {
                    RailFarePrices(
                        peak = price("Pay as you go", "Peak") ?: anytime,
                        offPeak = price("Pay as you go", "Off Peak") ?: anytime,
                        paper = price("CashSingle")
                    )
                }
            }
        }
    }
    return tables.filterValues { prices -> prices[RailFarePassenger.ADULT]?.paper != null || prices.values.any { it.peak != null || it.offPeak != null } }
}

@Composable
internal fun RailFareSheet(
    origin: String,
    destination: String,
    originName: String,
    destinationName: String,
    cache: RailFareCache,
    back: () -> Unit
) {
    var attempt by remember(origin, destination) { mutableStateOf(0) }
    var loading by remember(origin, destination) { mutableStateOf(true) }
    var tables by remember(origin, destination) { mutableStateOf<Map<String, Map<RailFarePassenger, RailFarePrices>>?>(null) }
    LaunchedEffect(origin, destination, attempt) {
        loading = true
        tables = cache.fetch(origin, destination)?.let(::railFareTables)
        if (isFreeHeathrowJourney(origin, destination) && tables.orEmpty().values.none { prices ->
                prices[RailFarePassenger.ADULT]?.let { it.peak == "£0.00" && it.offPeak == "£0.00" } == true
            }) {
            tables = mapOf(
                "Heathrow free travel" to mapOf(RailFarePassenger.ADULT to RailFarePrices("£0.00", "£0.00", null))
            ) + tables.orEmpty()
        }
        loading = false
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                StationSheetHeading("Fares")
                TextButton(onClick = back) { PlatformText("Back to station") }
                PlatformText(
                    text = "$originName → $destinationName",
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    textAlign = TextAlign.Center,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        val results = tables
        when {
            loading -> item { PlatformText("Loading fares…", Modifier.padding(16.dp)) }
            results == null -> item {
                Column {
                    PlatformText("Unable to load fares", Modifier.padding(16.dp))
                    TextButton(onClick = { attempt++ }) { PlatformText("Retry") }
                }
            }
            results.isEmpty() -> item { PlatformText("TfL has no fares for this journey", Modifier.padding(16.dp)) }
            else -> items(results.entries.toList(), key = { it.key }) { (condition, prices) ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                    PlatformText(
                        text = condition,
                        modifier = Modifier.padding(top = 6.dp, bottom = 8.dp),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    RailFareRow(listOf("Fare", "Peak", "Off-peak"), heading = true)
                    for ((passenger, fare) in prices) {
                        if (fare.peak != null || fare.offPeak != null) {
                            RailFareRow(listOf(passenger.label, fare.peak ?: "—", fare.offPeak ?: "—"))
                        }
                    }
                    prices[RailFarePassenger.ADULT]?.paper?.let { fare ->
                        RailFareRow(listOf("Paper single", fare, fare))
                    }
                }
            }
        }
    }
}

@Composable
private fun RailFareRow(cells: List<String>, heading: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(if (heading) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        cells.forEachIndexed { index, cell ->
            PlatformText(
                text = cell,
                modifier = Modifier.weight(if (index == 0) 1.6F else 1F),
                textAlign = if (index == 0) TextAlign.Start else TextAlign.Center,
                fontSize = 13.sp,
                fontWeight = if (heading) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
    HorizontalDivider()
}
