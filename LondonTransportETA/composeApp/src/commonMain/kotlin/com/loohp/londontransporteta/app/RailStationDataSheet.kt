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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.loohp.londontransporteta.common.objects.Operator
import com.loohp.londontransporteta.common.objects.Stop
import com.loohp.londontransporteta.common.objects.elizabethSurfaceToThroughStation
import com.loohp.londontransporteta.common.objects.idBound
import com.loohp.londontransporteta.common.utils.currentLocalDateTime
import com.loohp.londontransporteta.compose.ArrowDropDown
import com.loohp.londontransporteta.compose.PlatformDropdownMenu
import com.loohp.londontransporteta.compose.PlatformDropdownMenuItem
import com.loohp.londontransporteta.compose.PlatformIcon
import com.loohp.londontransporteta.compose.PlatformIcons
import com.loohp.londontransporteta.compose.PlatformText
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

internal enum class RailStationPanel(val title: String) {
    FIRST_LAST("First & Last Trains"),
    INTERCHANGES("Out-of-Station Interchanges")
}

@Composable
internal fun RailStationDataSheet(
    panel: RailStationPanel,
    stationName: String,
    stationIds: Set<String>,
    line: Operator,
    stops: Map<String, Stop>,
    cache: RailStationDataCache,
    directions: List<RailMapDepartureDirection>,
    back: () -> Unit
) {
    var attempt by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var data by remember { mutableStateOf<RailStationData?>(null) }
    LaunchedEffect(cache, attempt) {
        loading = true
        data = cache.fetch(refresh = attempt > 0)
        loading = false
    }

    val now = currentLocalDateTime()
    val serviceDate = if (now.hour < 4) now.date.plus(-1, DateTimeUnit.DAY) else now.date
    val timetable = data?.railFirstLast?.takeIf { it.throughDate >= serviceDate }
    val dates = remember(timetable, serviceDate) {
        timetable?.let {
            generateSequence(maxOf(serviceDate, it.fromDate)) { date -> date.plus(1, DateTimeUnit.DAY) }
                .takeWhile { date -> date <= it.throughDate }.take(31).toList()
        }.orEmpty()
    }
    var selectedDate by rememberSaveable { mutableStateOf<String?>(null) }
    val date = dates.firstOrNull { it.toString() == selectedDate } ?: dates.firstOrNull()
    val openUri = LocalUriHandler.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column {
                StationSheetHeading(panel.title)
                TextButton(onClick = back) { PlatformText("Back to station") }
                PlatformText(
                    text = if (panel == RailStationPanel.FIRST_LAST) "$stationName · ${line.displayName}" else stationName,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    textAlign = TextAlign.Center,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        if (panel == RailStationPanel.INTERCHANGES) {
            item {
                PlatformText(
                    text = "An out-of-station interchange (OSI) lets you tap out and back in at designated stations or entrances within a time limit and continue the same pay-as-you-go journey. Use the same card or device.",
                    modifier = Modifier.padding(horizontal = 16.dp),
                    fontSize = 15.sp
                )
            }
        }
        when {
            loading -> item { PlatformText("Loading…", Modifier.padding(16.dp)) }
            panel == RailStationPanel.FIRST_LAST && (timetable == null || date == null) ||
                panel == RailStationPanel.INTERCHANGES && data?.outOfStationInterchanges == null -> item {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    PlatformText("Station data is currently unavailable.")
                    TextButton(onClick = { attempt++ }) { PlatformText("Retry") }
                }
            }
            panel == RailStationPanel.FIRST_LAST && timetable != null && date != null -> {
                item { ServiceDatePicker(dates, date) { selectedDate = it.toString() } }
                firstLastRows(date, timetable, stationIds, line, stops, directions)
                item {
                    val (sourceName, source) = if (line == Operator.ELIZABETH || line.modeLabel == "LO") {
                        "GB Transit and National Rail" to "https://planarnetwork.github.io/gb-transit/feeds/using-this-data/"
                    } else {
                        "TfL" to "https://tfl.gov.uk/info-for/open-data-users/our-open-data"
                    }
                    TextButton(onClick = { openUri.openUri(source) }, modifier = Modifier.padding(horizontal = 8.dp)) {
                        PlatformText("Scheduled data from $sourceName")
                    }
                }
            }
            else -> {
                interchangeRows(data?.outOfStationInterchanges?.interchanges.orEmpty(), stationIds)
                item {
                    TextButton(
                        onClick = { openUri.openUri("https://tfl.gov.uk/corporate/publications-and-reports/out-of-station-interchanges") },
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) { PlatformText("Source: TfL") }
                }
            }
        }
    }
}

private fun LocalDate.serviceDateLabel(): String =
    "${dayOfWeek.name.lowercase().replaceFirstChar { it.titlecase() }}, $dayOfMonth ${month.name.take(3).lowercase().replaceFirstChar { it.titlecase() }}"

@Composable
private fun ServiceDatePicker(dates: List<LocalDate>, selected: LocalDate, select: (LocalDate) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box(Modifier.padding(horizontal = 8.dp)) {
        TextButton(onClick = { expanded = true }) {
            PlatformText(selected.serviceDateLabel(), fontWeight = FontWeight.Bold)
            PlatformIcon(PlatformIcons.Filled.ArrowDropDown, contentDescription = "Choose service date")
        }
        PlatformDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            dates.forEach { date ->
                PlatformDropdownMenuItem(
                    text = { size ->
                        PlatformText(date.serviceDateLabel(), fontSize = size,
                            fontWeight = if (date == selected) FontWeight.Bold else FontWeight.Normal)
                    },
                    onClick = {
                        select(date)
                        expanded = false
                    }
                )
            }
        }
    }
}

private fun LazyListScope.firstLastRows(
    date: LocalDate,
    timetable: RailFirstLast,
    stationIds: Set<String>,
    line: Operator,
    stops: Map<String, Stop>,
    directions: List<RailMapDepartureDirection>
) {
    val scheduled = stationIds.mapNotNull { id ->
        val trips = timetable.stations[id]?.get(line.name).orEmpty()
        val departures = trips.mapNotNull { trip -> trip.timesOn(date)?.let { trip to it } }
        departures.takeIf { it.isNotEmpty() }?.let { id to it }
    }
    if (scheduled.isEmpty()) {
        item { PlatformText("No scheduled departures are listed for this date.", Modifier.padding(16.dp)) }
        return
    }
    val headingOrder = directions.mapIndexed { index, direction -> direction.heading to index }.toMap()
    for ((id, departures) in scheduled) {
        val byHeading = departures.groupBy { (trip, _) ->
            firstLastDirectionHeading(id, trip, directions)
                ?: "To ${stops[trip.destinationId]?.name?.en?.stationDestinationHeading()?.takeIf { it.isNotBlank() } ?: trip.destinationId}"
        }.entries.sortedWith(compareBy({ headingOrder[it.key] ?: Int.MAX_VALUE }, { it.key }))
        item {
            Column(Modifier.padding(horizontal = 12.dp)) {
                if (line == Operator.ELIZABETH && id in elizabethSurfaceToThroughStation.keys) {
                    PlatformText("Mainline platforms", fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 6.dp))
                } else if (line == Operator.ELIZABETH && id in elizabethSurfaceToThroughStation.values) {
                    PlatformText("Elizabeth line platforms", fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 6.dp))
                }
                DepartureRow("Destination", "First", "Last", heading = true)
                for ((heading, trips) in byHeading) {
                    PlatformText(
                        text = heading,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    val byDestination = trips.sortedBy { (trip, _) -> stops[trip.destinationId]?.name?.en ?: trip.destinationId }
                    for ((trip, times) in byDestination) {
                        DepartureRow(
                            stops[trip.destinationId]?.name?.en ?: trip.destinationId,
                            if (trip.firstIsNightTube(date)) "Night Tube" else times.first.departureClockTime(),
                            if (trip.lastIsNightTube(date)) "Night Tube" else times.second.departureClockTime()
                        )
                    }
                }
            }
        }
    }
}

private fun firstLastDirectionHeading(
    stationId: String,
    trip: RailDepartureTimes,
    directions: List<RailMapDepartureDirection>
): String? {
    val matches = directions.mapNotNull { direction ->
        val score = direction.variants.maxOfOrNull { branch ->
            val route = branch.route!!
            val path = route.stops.getValue(branch.co)
            val stationIndex = path.indexOf(stationId)
            if (stationIndex !in 0 until path.lastIndex) {
                0
            } else {
                val sameDirection = route.idBound(branch.co).substringBefore(':') == trip.direction
                // Match the ordered path first. Timetable direction flags can differ from the ETA feed.
                val destinationAhead = path.lastIndexOf(trip.destinationId) > stationIndex
                if (destinationAhead) {
                    (if (sameDirection) 4 else 2) + if (path.last() == trip.destinationId) 1 else 0
                } else {
                    if (sameDirection) 1 else 0
                }
            }
        } ?: 0
        direction.heading.takeIf { score > 0 }?.let { it to score }
    }
    val best = matches.maxOfOrNull { it.second } ?: return null
    return matches.filter { it.second == best }.map { it.first }.distinct().singleOrNull()
}

private fun Int.departureClockTime(): String {
    val hour = ((this / 60) % 24).toString().padStart(2, '0')
    val minute = (this % 60).toString().padStart(2, '0')
    return "$hour:$minute"
}

@Composable
private fun DepartureRow(destination: String, first: String, last: String, heading: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(if (heading) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface)
            .padding(horizontal = 4.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val weight = if (heading) FontWeight.Bold else FontWeight.Normal
        PlatformText(destination, Modifier.weight(1.8F), fontWeight = weight, fontSize = 14.sp)
        PlatformText(first, Modifier.weight(1F), fontWeight = weight, textAlign = TextAlign.Center, fontSize = 14.sp)
        PlatformText(last, Modifier.weight(1F), fontWeight = weight, textAlign = TextAlign.Center, fontSize = 14.sp)
    }
    HorizontalDivider()
}

private fun LazyListScope.interchangeRows(interchanges: List<StationInterchange>, stationIds: Set<String>) {
    val matching = interchanges.filter { interchange ->
        interchange.a.stopIds.any(stationIds::contains) || interchange.b.stopIds.any(stationIds::contains)
    }.distinct()
    if (matching.isEmpty()) {
        item { PlatformText("TfL lists no out-of-station interchanges here.", Modifier.padding(16.dp)) }
        return
    }

    for (interchange in matching) {
        item {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val (a, b, ab, ba) = interchange
                PlatformText(if (interchange.sameStation) a.name else "${a.name} ↔ ${b.name}", fontWeight = FontWeight.Bold)
                if (interchange.sameStation) {
                    interchange.note?.let { PlatformText(it, fontSize = 14.sp) }
                    PlatformText(
                        if (ab == ba) ab.minutesAllowed() else "${ab.minutesAllowed()} / ${ba.minutesAllowed()} (reverse)",
                        fontSize = 14.sp
                    )
                } else if (ab == ba) {
                    PlatformText("${ab.minutesAllowed()} each way", fontSize = 14.sp)
                } else {
                    PlatformText("${a.name} → ${b.name} · ${ab.minutesAllowed()}", fontSize = 14.sp)
                    PlatformText("${b.name} → ${a.name} · ${ba.minutesAllowed()}", fontSize = 14.sp)
                }
                if (!interchange.sameStation) {
                    interchange.note?.let { PlatformText(it, fontSize = 14.sp) }
                }
                if (interchange.ticketType.isNotBlank()) {
                    PlatformText(interchange.ticketType.ticketLabel(), fontSize = 13.sp)
                }
                interchange.magneticMinutes?.let {
                    PlatformText("Magnetic paper tickets · ${it.minutesAllowed()}", fontSize = 13.sp)
                }
                HorizontalDivider(Modifier.padding(top = 6.dp))
            }
        }
    }
}

private fun Int.minutesAllowed(): String = if (this == 1) "1 minute" else "$this minutes"

private fun String.ticketLabel(): String = when (lowercase()) {
    "payg only" -> "Pay as you go only"
    "contactless only" -> "Contactless only"
    "magnetic & payg" -> "Magnetic paper tickets and pay as you go"
    "magnetic & contactless" -> "Magnetic paper tickets and contactless"
    else -> this
}
