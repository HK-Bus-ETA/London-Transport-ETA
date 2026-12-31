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

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.loohp.londontransporteta.appcontext.ComposePlatform
import com.loohp.londontransporteta.appcontext.composePlatform
import com.loohp.londontransporteta.common.objects.Coordinates
import com.loohp.londontransporteta.common.objects.RailStationInfo
import com.loohp.londontransporteta.common.shared.NationalRailDepartures
import com.loohp.londontransporteta.common.shared.NationalRailDepartures.CallingPointGroup
import com.loohp.londontransporteta.common.shared.NationalRailDepartures.Departure
import com.loohp.londontransporteta.common.shared.NationalRailDepartures.Destination
import com.loohp.londontransporteta.common.shared.Registry
import com.loohp.londontransporteta.common.utils.currentLocalDateTime
import com.loohp.londontransporteta.compose.PlatformAlertDialog
import com.loohp.londontransporteta.compose.PlatformDropdownMenu
import com.loohp.londontransporteta.compose.PlatformDropdownMenuItem
import com.loohp.londontransporteta.compose.PlatformText
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.datetime.LocalTime
import kotlinx.serialization.Serializable

internal const val NATIONAL_RAIL_TAB = "national-rail"
internal const val NATIONAL_RAIL_TAB_LABEL = "National Rail"

@Serializable
internal data class NationalRailMapStations(
    val stops: Map<String, List<String>> = emptyMap(),
    val boards: Map<String, NationalRailMapStation> = emptyMap()
) {
    fun at(ids: List<String>): List<NationalRailMapStation> =
        ids.flatMap { stops[it].orEmpty() }.distinct().mapNotNull(boards::get)
}

@Serializable
internal data class NationalRailMapStation(
    val crs: String,
    val name: String,
    val url: String,
    val terminal: Boolean,
    val towardsLondon: Boolean,
    val directions: Map<String, String>,
    val directionLabels: List<String> = emptyList(),
    val fallbackDirections: Map<String, String> = emptyMap(),
    val firstStopDirections: Map<String, String> = emptyMap(),
    val layoutUrl: String? = null,
    val location: Coordinates? = null,
    val stationInfo: RailStationInfo? = null,
    val stepFreeCategory: String? = null,
    val corridorGrouping: Boolean = false,
    val oysterPayAsYouGo: Boolean? = null,
    val contactlessPayAsYouGo: Boolean? = null,
    val directionOrder: List<String> = emptyList(),
    val fareStopId: String? = null
) {
    fun withPayAsYouGoFallback(stored: NationalRailMapStation?): NationalRailMapStation {
        if (stored == null || (stored.oysterPayAsYouGo == null && stored.contactlessPayAsYouGo == null)) return this
        val info = stationInfo ?: RailStationInfo()
        return copy(
            stationInfo = info.copy(fareZones = info.fareZones.ifEmpty { stored.stationInfo?.fareZones.orEmpty() }),
            oysterPayAsYouGo = oysterPayAsYouGo ?: stored.oysterPayAsYouGo,
            contactlessPayAsYouGo = contactlessPayAsYouGo ?: stored.contactlessPayAsYouGo
        )
    }

    val payAsYouGoNote: String?
        get() = when {
            oysterPayAsYouGo == false && contactlessPayAsYouGo == false ->
                "Oyster and contactless pay as you go are not valid"
            oysterPayAsYouGo == false && contactlessPayAsYouGo == true ->
                "Contactless pay as you go only. Oyster is not valid."
            oysterPayAsYouGo == false -> "Oyster pay as you go is not valid"
            contactlessPayAsYouGo == false -> "Contactless pay as you go is not valid"
            oysterPayAsYouGo == true && contactlessPayAsYouGo == true ->
                "Oyster and contactless pay as you go accepted"
            else -> null
        }
}

private val centralLondonCallingCodes = setOf(
    "BFR", "CST", "CHX", "CTK", "EUS", "FST", "KGX", "LBG", "LST", "MYB", "MOG", "PAD", "STP", "VIC", "WAE", "WAT", "ZFD"
)
private const val CENTRAL_DIRECTION = "Towards Central London"
private const val AWAY_DIRECTION = "Away from Central London"
private const val OTHER_DIRECTION = "Other departures"
private const val ALL_DEPARTURES = "All departures"

private fun Departure.direction(station: NationalRailMapStation): String {
    if (station.terminal && !station.corridorGrouping) return "Departures"
    val directGroups = callingPointGroups.orEmpty().filter { !it.associationCancelled && !it.serviceChangeRequired }
        .map { group -> group.stops.filterNot { it.cancelled || it.crs == station.crs }.mapNotNull { it.crs } }
        .filter { it.isNotEmpty() }
    val directCalls = directGroups.flatten()
    // A destination with a change of train is unsuitable for inferring this train's direction.
    val codes = if (directCalls.isEmpty() && callingPointGroups.isNullOrEmpty()) {
        destinations.mapNotNull { it.crs }.filterNot { it == station.crs }
    } else {
        directCalls
    }
    val named = codes.firstNotNullOfOrNull(station.directions::get)
    if (named != null) return named
    // The next call can identify the initial direction independently of a later return to London.
    val firstCall = directGroups.map { it.first() }.distinct().singleOrNull()
    firstCall?.let { station.firstStopDirections[it] }?.let { return it }
    if (station.towardsLondon && codes.any(centralLondonCallingCodes::contains)) return CENTRAL_DIRECTION
    return codes.mapNotNull(station.fallbackDirections::get).distinct().singleOrNull() ?: OTHER_DIRECTION
}

private fun String?.asRailTime(): LocalTime? =
    this?.trim()?.let { runCatching { LocalTime.parse(it) }.getOrNull() }

private fun LocalTime.clockLabel(): String =
    "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

private fun LocalTime.minutesAfter(reference: LocalTime): Int {
    val difference = hour * 60 + minute - reference.hour * 60 - reference.minute
    return ((difference + 2160) % 1440 - 720)
}

private fun Destination.displayName(): String? {
    val displayName = name?.takeIf(String::isNotBlank) ?: crs ?: return null
    val viaText = via?.trim()?.takeIf(String::isNotEmpty) ?: return displayName
    return if (viaText.startsWith("via ", ignoreCase = true)) "$displayName $viaText" else "$displayName via $viaText"
}

private fun Departure.displayDestination() =
    destinations.mapNotNull { it.displayName() }.distinct().joinToString(" / ").ifBlank { "Destination unavailable" }

private fun Departure.displayPlatform(): String? =
    if (isBus) "Bus" else platform?.takeIf(String::isNotBlank)?.let { "Platform $it" }

private fun Departure.upcomingCallNames(): String =
    callingPointGroups.orEmpty().filter { !it.associationCancelled && !it.serviceChangeRequired }
        .map { group -> group.stops.filterNot { it.cancelled }.mapNotNull { it.name ?: it.crs }.joinToString(", ") }
        .filter(String::isNotBlank).distinct().joinToString(" / ")

@Composable
internal fun NationalRailStationDepartures(
    stations: List<NationalRailMapStation>,
    active: Boolean,
    stationDetails: @Composable (NationalRailMapStation) -> Unit
) {
    var crs by rememberSaveable(stations) { mutableStateOf(stations.first().crs) }
    val station = stations.firstOrNull { it.crs == crs } ?: stations.first()
    var allDepartures by rememberSaveable(station.crs) { mutableStateOf(false) }
    var collapsedGroups by remember(station.crs) { mutableStateOf(emptySet<String>()) }
    var board by remember(station) { mutableStateOf<NationalRailDepartures.Board?>(null) }
    var unavailable by remember(station) { mutableStateOf(false) }
    var attempt by remember(station) { mutableStateOf(0) }
    var selectedTrain by remember(station) { mutableStateOf<Departure?>(null) }

    LaunchedEffect(station, active, attempt) {
        if (!active) return@LaunchedEffect
        while (true) {
            val update = NationalRailDepartures.getStationBoard(station.crs)
            ensureActive()
            if (update != null) board = update
            unavailable = update == null
            delay(30_000)
        }
    }

    val now = currentLocalDateTime().time
    val services = remember(board, now.hour, now.minute) {
        board?.departures.orEmpty()
            .filterNot { it.isTflRail || it.expectedDeparture.equals("Departed", ignoreCase = true) }
            .sortedBy {
                val scheduled = it.scheduledDeparture.asRailTime()
                val predicted = it.expectedDeparture.asRailTime()
                (predicted ?: scheduled)?.minutesAfter(now)?.coerceAtLeast(0) ?: Int.MAX_VALUE
            }
    }
    val showAll = allDepartures && station.corridorGrouping
    val directions = remember(services, station, showAll) {
        if (showAll && services.isNotEmpty()) mapOf(ALL_DEPARTURES to services) else services.groupBy { it.direction(station) }
    }
    val displayOrder = listOf(CENTRAL_DIRECTION) + station.directionOrder + station.directions.values +
        listOf("Departures", AWAY_DIRECTION, OTHER_DIRECTION)
    val visibleDirections = when {
        showAll -> listOf(ALL_DEPARTURES)
        station.corridorGrouping -> displayOrder.distinct().filter(directions::containsKey)
        else -> displayOrder.distinct().filter { it in directions || it in station.directionLabels }
    }
    val canCollapseGroups = !showAll && (station.corridorGrouping || visibleDirections.size > 1)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        if (stations.size > 1) {
            item {
                var expanded by remember { mutableStateOf(false) }
                Box(Modifier.padding(horizontal = 8.dp)) {
                    TextButton(onClick = { expanded = true }) {
                        PlatformText(station.name, fontWeight = FontWeight.Bold)
                    }
                    PlatformDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        stations.forEach { option ->
                            PlatformDropdownMenuItem(
                                text = { size -> PlatformText(option.name, fontSize = size) },
                                onClick = {
                                    crs = option.crs
                                    expanded = false
                                }
                            )
                        }
                    }
                }
            }
        }
        if (station.corridorGrouping && services.isNotEmpty() && board?.servicesAvailable != false) {
            item(key = "${station.crs}:board-view") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { allDepartures = !allDepartures },
                        modifier = Modifier.weight(1F, fill = false)
                    ) {
                        PlatformText(if (showAll) "Group by direction" else "Show all departures")
                    }
                    if (canCollapseGroups && visibleDirections.isNotEmpty()) {
                        val allCollapsed = visibleDirections.all { it in collapsedGroups }
                        TextButton(onClick = {
                            collapsedGroups = if (allCollapsed) emptySet() else displayOrder.toSet()
                        }) {
                            PlatformText(if (allCollapsed) "Expand all" else "Collapse all")
                        }
                    }
                }
            }
        }
        if (directions.isEmpty() || board?.servicesAvailable == false) {
            item(key = "${station.crs}:all-destinations") {
                RailMapDepartureHeading("All destinations", Modifier.animateItem())
            }
        }
        if (unavailable) {
            item(key = "${station.crs}:status") {
                Column(Modifier.animateItem().padding(horizontal = 12.dp, vertical = 8.dp)) {
                    PlatformText(if (board == null) "Unable to load National Rail departures" else "Showing last available departures")
                    TextButton(onClick = { attempt++ }) { PlatformText("Retry") }
                }
            }
        }
        when {
            board == null -> if (!unavailable) {
                item(key = "${station.crs}:loading") {
                    PlatformText("Loading departures…", Modifier.animateItem().padding(16.dp))
                }
            }
            board?.servicesAvailable == false -> item(key = "${station.crs}:unavailable") {
                PlatformText("This station’s departure board is unavailable", Modifier.animateItem().padding(16.dp))
            }
            board != null && directions.isEmpty() -> item(key = "${station.crs}:empty") {
                NoNationalRailDepartures(Modifier.animateItem())
            }
            else -> {
                for (heading in visibleDirections) {
                    val trains = directions[heading].orEmpty()
                    val limit = if (showAll) trains.size else if (visibleDirections.size == 1) 14 else 7
                    val directionKey = "${station.crs}:direction:$heading"
                    val expanded = !canCollapseGroups || heading !in collapsedGroups
                    item(key = "$directionKey:heading") {
                        val toggle: (() -> Unit)? = if (canCollapseGroups) {
                            {
                                collapsedGroups = if (heading in collapsedGroups) {
                                    collapsedGroups - heading
                                } else {
                                    collapsedGroups + heading
                                }
                            }
                        } else null
                        RailMapDepartureHeading(heading, Modifier.animateItem(), expanded, toggle)
                    }
                    if (!expanded) continue
                    if (trains.isEmpty()) {
                        item(key = "$directionKey:empty") { NoNationalRailDepartures(Modifier.animateItem()) }
                    } else {
                        val occurrences = mutableMapOf<String, Int>()
                        trains.take(limit).forEachIndexed { index, train ->
                            val service = train.serviceId?.takeIf(String::isNotBlank)
                                ?: "${train.scheduledDeparture}:${train.operatorCode}:${train.displayDestination()}"
                            val number = occurrences.getOrElse(service) { 0 }
                            occurrences[service] = number + 1
                            item(key = "$directionKey:service:$service:$number") {
                                Column(Modifier.animateItem().animateContentSize()) {
                                    NationalRailDepartureRow(train, index < 3) { selectedTrain = train }
                                }
                            }
                        }
                    }
                }
            }
        }
        item(key = "${station.crs}:details") {
            Box(Modifier.animateItem()) { stationDetails(station) }
        }
    }
    selectedTrain?.let { train ->
        val updated = train.serviceId?.let { id -> services.firstOrNull { it.serviceId == id } }
        NationalRailDepartureDetails(updated ?: train) { selectedTrain = null }
    }
}

@Composable
private fun NoNationalRailDepartures(modifier: Modifier) {
    PlatformText(Registry.NO_LIVE_ARRIVALS, modifier.padding(horizontal = 12.dp, vertical = 7.dp), maxLines = 1)
}

@Composable
private fun NationalRailDepartureRow(train: Departure, showCallingPoints: Boolean, open: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = open).padding(horizontal = 12.dp, vertical = 7.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1F)) {
                PlatformText(train.displayDestination(), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                val details = listOfNotNull(
                    train.operator ?: train.operatorCode,
                    train.displayPlatform(),
                    "Part-cancelled".takeIf { train.futureCancellation && !train.cancelled }
                ).joinToString(" · ")
                if (details.isNotBlank()) {
                    PlatformText(details, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            RailClockTimes(train.scheduledDeparture, train.expectedDeparture, cancelled = train.cancelled)
        }
        if (showCallingPoints) {
            val names = train.upcomingCallNames()
            if (names.isNotEmpty()) {
                PlatformText("Calling at $names", fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp))
            }
        }
    }
    HorizontalDivider()
}

@Composable
private fun RailClockTimes(scheduled: String?, expected: String?, actual: String? = null, cancelled: Boolean = false) {
    val scheduledTime = scheduled.asRailTime()
    val revised = actual.asRailTime() ?: expected.asRailTime()
    val changed = scheduledTime != null && revised != null && scheduledTime.clockLabel() != revised.clockLabel()
    val isCancelled = cancelled || expected.equals("Cancelled", true)
    val isDelayed = revised == null && expected.equals("Delayed", true)
    Column(horizontalAlignment = Alignment.End) {
        PlatformText(
            text = (scheduledTime ?: revised)?.clockLabel() ?: "—",
            fontWeight = if (changed || isCancelled || isDelayed) FontWeight.Normal else FontWeight.Bold,
            textDecoration = if (changed || isCancelled || isDelayed) TextDecoration.LineThrough else null,
            fontSize = 15.sp
        )
        if (changed && revised != null && !isCancelled) {
            PlatformText(revised.clockLabel(), fontWeight = FontWeight.Bold, fontSize = 15.sp,
                color = MaterialTheme.colorScheme.error)
        } else if (isCancelled) {
            PlatformText("Cancelled", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
        } else if (isDelayed) {
            PlatformText("Delayed", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun NationalRailDepartureDetails(train: Departure, close: () -> Unit) {
    val horizontalInset = if (composePlatform is ComposePlatform.IOSPlatform) 16.dp else 0.dp
    PlatformAlertDialog(
        iosSheetStyle = true,
        onDismissRequest = { close() },
        confirmButton = { PlatformText("Close") },
        onConfirm = close,
        title = {
            PlatformText(
                train.displayDestination(),
                modifier = Modifier.padding(horizontal = horizontalInset),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            LazyColumn(
                Modifier.fillMaxWidth().heightIn(max = 410.dp),
                contentPadding = PaddingValues(horizontal = horizontalInset),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1F), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            (train.operator ?: train.operatorCode)?.let { PlatformText(it, fontWeight = FontWeight.Bold) }
                            train.displayPlatform()?.let { PlatformText(it) }
                            val origin = train.origins.mapNotNull { it.displayName() }.distinct().joinToString(" / ")
                            if (origin.isNotBlank()) PlatformText("From $origin")
                        }
                        RailClockTimes(train.scheduledDeparture, train.expectedDeparture, cancelled = train.cancelled)
                    }
                }
                for (notice in listOfNotNull(train.cancellationReason, train.delayReason) + train.alerts) {
                    if (notice.isNotBlank()) item { PlatformText(notice) }
                }
                callingPoints("Calling at", train.callingPointGroups.orEmpty(), showEmpty = true)
                callingPoints("Already called at", train.previousCallingPointGroups.orEmpty(), showEmpty = false)
                val coaches = train.coaches.filter { it.toiletType != null || it.coachClass != null }
                if (train.coaches.isNotEmpty() || train.length != null) {
                    item {
                        PlatformText("Coach information", fontWeight = FontWeight.Bold)
                        if (train.coaches.isNotEmpty()) {
                            val count = train.coaches.size
                            PlatformText(if (count == 1) "1 coach" else "$count coaches")
                        } else {
                            train.length?.let { PlatformText("Reported train length · $it") }
                        }
                    }
                    items(coaches) { coach ->
                        val description = listOfNotNull(coach.number?.let { "Coach $it" }, coach.coachClass,
                            coach.toiletType?.takeUnless { it.equals("Unknown", true) }?.let { type ->
                                when {
                                    type.equals("None", true) -> "No toilet"
                                    else -> "$type toilet" + (coach.toiletStatus?.takeIf {
                                        !it.equals("Unknown", true)
                                    }?.let { " ($it)" } ?: "")
                                }
                            }).joinToString(" · ")
                        if (description.isNotBlank()) PlatformText(description, fontSize = 13.sp)
                    }
                }
            }
        }
    )
}

private fun LazyListScope.callingPoints(title: String, groups: List<CallingPointGroup>, showEmpty: Boolean) {
    if (groups.isEmpty()) {
        if (showEmpty) item { PlatformText("Calling points unavailable") }
        return
    }
    item { PlatformText(title, modifier = Modifier.padding(top = 6.dp), fontWeight = FontWeight.Bold) }
    for ((index, group) in groups.withIndex()) {
        val association = when {
            group.associationCancelled -> "Connecting service cancelled"
            group.serviceChangeRequired -> "Change trains for these stops"
            groups.size > 1 -> group.stops.lastOrNull()?.let { it.name ?: it.crs } ?: "Service portion ${index + 1}"
            else -> null
        }
        association?.let { item { PlatformText(it, fontWeight = FontWeight.Bold, fontSize = 13.sp) } }
        items(group.stops) { stop ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Column(Modifier.weight(1F)) {
                    PlatformText(stop.name ?: stop.crs ?: "Unknown station", fontSize = 14.sp)
                    (stop.cancellationReason ?: stop.delayReason)?.let { PlatformText(it, fontSize = 12.sp) }
                }
                RailClockTimes(stop.scheduledTime, stop.expectedTime, actual = stop.actualTime,
                    cancelled = stop.cancelled || group.associationCancelled)
            }
            HorizontalDivider()
        }
    }
}
