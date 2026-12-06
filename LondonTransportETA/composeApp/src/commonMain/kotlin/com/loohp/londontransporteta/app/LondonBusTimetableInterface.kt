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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.loohp.londontransporteta.appcontext.ComposePlatform
import com.loohp.londontransporteta.appcontext.composePlatform
import com.loohp.londontransporteta.common.objects.Operator
import com.loohp.londontransporteta.common.objects.Route
import com.loohp.londontransporteta.common.shared.LondonBusTimetables
import com.loohp.londontransporteta.common.shared.LondonBusTimetables.Frequency
import com.loohp.londontransporteta.common.shared.LondonBusTimetables.Schedule
import com.loohp.londontransporteta.common.shared.LondonBusTimetables.StopPair
import com.loohp.londontransporteta.common.shared.Registry.StopData
import com.loohp.londontransporteta.common.utils.currentMinuteState
import com.loohp.londontransporteta.common.utils.minuteUnit
import com.loohp.londontransporteta.compose.ArrowDropDown
import com.loohp.londontransporteta.compose.PlatformCircularProgressIndicator
import com.loohp.londontransporteta.compose.PlatformDropdownMenu
import com.loohp.londontransporteta.compose.PlatformDropdownMenuItem
import com.loohp.londontransporteta.compose.PlatformIcon
import com.loohp.londontransporteta.compose.PlatformIcons
import com.loohp.londontransporteta.compose.PlatformText
import com.loohp.londontransporteta.compose.applyIf
import com.loohp.londontransporteta.compose.collectAsStateMultiplatform
import com.loohp.londontransporteta.compose.platformLocalContentColor
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate

private sealed interface TimetableLoad {
    data object Loading : TimetableLoad
    data object Failed : TimetableLoad
    data class Loaded(val schedules: List<Schedule>) : TimetableLoad
}

private fun List<StopData>.timetableStopPairs(): List<List<StopPair>> {
    val occurrences = mutableMapOf<Pair<Route, String>, Int>()
    return map { stop ->
        stop.branchIds.ifEmpty { setOf(stop.route) }.mapNotNull { branch ->
            val branchStops = branch.stops[Operator.BUSES].orEmpty()
            val stopId = stop.mergedStopIds.entries.firstOrNull { (_, branches) -> branch in branches }?.key
                ?: stop.stopId
            val identity = branch to stopId
            val occurrence = occurrences.getOrElse(identity) { 0 }
            occurrences[identity] = occurrence + 1
            val index = branchStops.indices.asSequence().filter { branchStops[it] == stopId }.drop(occurrence).firstOrNull()
            if (index == null || index == branchStops.lastIndex) null else StopPair(stopId, branchStops.last())
        }.distinct()
    }
}

@Composable
fun LondonBusTimetableInterface(
    routeNumber: String,
    direction: String,
    stops: List<StopData>,
    selectedIndex: Int,
    visible: Boolean,
    replacementSchedules: List<Schedule>? = null,
    onStopSelected: (Int) -> Unit
) {
    if (stops.isEmpty()) return
    val stopLabels = remember(stops) {
        stops.mapIndexed { index, stop ->
            "${index + 1}. ${stop.stop.name.en}${stop.stop.stopLetterSuffix.orEmpty()}"
        }
    }
    val stopPairs = remember(stops) { stops.timetableStopPairs() }
    var chosenDay by rememberSaveable(routeNumber, direction) { mutableStateOf<String?>(null) }
    val index = selectedIndex.coerceIn(stops.indices)
    val pairs = stopPairs[index]
    var attempt by remember(routeNumber, direction, index, pairs) { mutableIntStateOf(0) }
    var state by remember(routeNumber, direction, index, pairs) { mutableStateOf<TimetableLoad>(TimetableLoad.Loading) }

    LaunchedEffect(visible, routeNumber, direction, index, pairs, attempt) {
        if (replacementSchedules != null || !visible || pairs.isEmpty() || state is TimetableLoad.Loaded) return@LaunchedEffect
        state = TimetableLoad.Loading
        try {
            state = TimetableLoad.Loaded(LondonBusTimetables.get(routeNumber, pairs, direction))
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            state = TimetableLoad.Failed
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .applyIf(composePlatform is ComposePlatform.AndroidPlatform) { navigationBarsPadding() }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TimetableDropdown("Stop", stopLabels, index, onSelect = onStopSelected)
        if (replacementSchedules != null) {
            PlatformText(text = Operator.RAIL_REPLACEMENT_BUS.displayName, fontSize = 13.sp)
            if (replacementSchedules.isEmpty()) {
                PlatformText(text = "No replacement bus timetable at this stop.")
            } else {
                key(routeNumber, direction, index) {
                    ScheduledDepartures(replacementSchedules, chosenDay, Modifier.weight(1F)) { chosenDay = it }
                }
            }
        } else if (pairs.isEmpty()) {
            PlatformText(text = "This is the last stop. There are no onward departures.")
        } else {
            when (val load = state) {
                TimetableLoad.Loading -> Box(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    PlatformCircularProgressIndicator(Modifier.size(24.dp))
                }
                TimetableLoad.Failed -> {
                    PlatformText(text = "Couldn’t load the TfL timetable.")
                    TextButton(onClick = { attempt++ }) { PlatformText(text = "Retry") }
                }
                is TimetableLoad.Loaded -> {
                    if (load.schedules.isEmpty()) {
                        PlatformText(text = "TfL has no timetable for this stop in this direction.")
                    } else {
                        key(routeNumber, direction, index) {
                            ScheduledDepartures(load.schedules, chosenDay, Modifier.weight(1F)) { chosenDay = it }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimetableDropdown(
    label: String,
    options: List<String>,
    selected: Int,
    boldIndex: Int = selected,
    boldSelectedValue: Boolean = false,
    onSelect: (Int) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = { expanded = true }) {
            PlatformText(
                modifier = Modifier.weight(1F),
                text = "$label: ${options[selected]}",
                fontWeight = FontWeight.Bold.takeIf { boldSelectedValue && selected == boldIndex }
            )
            PlatformIcon(PlatformIcons.Filled.ArrowDropDown, contentDescription = null)
        }
        PlatformDropdownMenu(
            modifier = Modifier.heightIn(max = 380.dp),
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEachIndexed { index, option ->
                PlatformDropdownMenuItem(
                    text = { size ->
                        PlatformText(text = option, fontSize = size, fontWeight = FontWeight.Bold.takeIf { boldIndex == index })
                    },
                    onClick = {
                        expanded = false
                        onSelect(index)
                    }
                )
            }
        }
    }
}

private sealed interface ScheduledRow {
    val start: Int

    data class ClockTimes(val times: List<Int>) : ScheduledRow {
        override val start: Int get() = times.first()
    }

    data class Interval(val frequency: Frequency) : ScheduledRow {
        override val start: Int get() = frequency.start
    }
}

private fun Schedule.displayRows(): List<ScheduledRow> {
    val clockTimes = departures.filterNot { minute ->
        frequencies.any { minute in it.start..it.end }
    }.groupBy { it / 60 }.values.map(ScheduledRow::ClockTimes)
    return (clockTimes + frequencies.map(ScheduledRow::Interval)).sortedBy { it.start }
}

private fun scheduleIncludesDay(name: String, day: DayOfWeek): Boolean {
    val label = name.lowercase()
    val days = DayOfWeek.entries
    val namedDays = days.filter { it.name.lowercase() in label }
    return when {
        "daily" in label || "every day" in label -> true
        "weekday" in label -> day in DayOfWeek.MONDAY..DayOfWeek.FRIDAY
        "weekend" in label -> day in DayOfWeek.SATURDAY..DayOfWeek.SUNDAY
        namedDays.size == 2 && " to " in label -> {
            val first = namedDays.minBy { label.indexOf(it.name.lowercase()) }
            val last = namedDays.first { it != first }
            if (first <= last) day in first..last else day >= first || day <= last
        }
        else -> day in namedDays
    }
}

private data class CurrentEntry(val scheduleIndex: Int, val minute: Int, val minutesUntilDeparture: Int)

private fun Schedule.runsOn(date: LocalDate): Boolean =
    operatingDate?.let { it == date } ?: scheduleIncludesDay(name, date.dayOfWeek)

private fun findCurrentEntry(schedules: List<Schedule>, day: LocalDate, minute: Int): CurrentEntry? {
    val previousDay = LocalDate.fromEpochDays(day.toEpochDays() - 1)
    return schedules.flatMapIndexed { index, schedule ->
        buildList {
            if (schedule.runsOn(previousDay)) {
                schedule.currentEntry(index, minute + 1440)?.let(::add)
            }
            if (schedule.runsOn(day)) {
                schedule.currentEntry(index, minute)?.let(::add)
            }
        }
    }.minByOrNull { it.minutesUntilDeparture }
}

private fun Schedule.currentEntry(scheduleIndex: Int, minute: Int): CurrentEntry? {
    val interval = frequencies.firstOrNull { minute in it.start..it.end }
    if (interval != null) return CurrentEntry(scheduleIndex, interval.start, 0)
    val departure = departures.firstOrNull { time ->
        time - minute in 0..60 && frequencies.none { time in it.start..it.end }
    } ?: return null
    return CurrentEntry(scheduleIndex, departure, departure - minute)
}

@Composable
private fun ScheduledDepartures(
    schedules: List<Schedule>,
    chosenDay: String?,
    modifier: Modifier = Modifier,
    onDaySelected: (String) -> Unit
) {
    val now by currentMinuteState.collectAsStateMultiplatform()
    val minute = now.hour * 60 + now.minute
    val today = now.date
    val current = remember(schedules, today, minute) { findCurrentEntry(schedules, today, minute) }
    val defaultDay = schedules.indexOfFirst { it.runsOn(today) }
    val nextDatedDay = schedules.indexOfFirst { it.operatingDate?.let { day -> day > today } == true }
    val preferredIndex = schedules.indexOfFirst { it.name == chosenDay }
    val selected = preferredIndex.takeIf { it >= 0 }
        ?: current?.scheduleIndex
        ?: defaultDay.takeIf { it >= 0 }
        ?: nextDatedDay.takeIf { it >= 0 }
        ?: 0
    val schedule = schedules[selected]
    val highlighted = current?.takeIf { it.scheduleIndex == selected }?.minute
    val rows = remember(schedule) { schedule.displayRows() }

    val labelColor = platformLocalContentColor.copy(alpha = 0.72F)

    TimetableDropdown(
        "Day",
        schedules.map { it.name },
        selected,
        boldIndex = current?.scheduleIndex ?: defaultDay,
        boldSelectedValue = true
    ) { onDaySelected(schedules[it].name) }
    if (chosenDay != null && preferredIndex < 0) {
        PlatformText(text = "$chosenDay is unavailable at this stop.", fontSize = 13.sp, color = labelColor)
    }
    if (rows.isEmpty()) {
        PlatformText(text = "No scheduled departures on this day.")
        return
    }
    Column(modifier = modifier.fillMaxWidth()) {
        TimetableColumns {
            PlatformText(modifier = Modifier.weight(0.36F), text = "Hour", fontSize = 16.sp, color = labelColor)
            PlatformText(
                modifier = Modifier.weight(0.64F),
                text = "Departures",
                fontSize = 16.sp,
                color = labelColor
            )
        }
        HorizontalDivider()
        key(selected) {
            LazyColumn(modifier = Modifier.weight(1F).fillMaxWidth()) {
                items(rows) { row ->
                    DepartureRow(row, highlighted, labelColor)
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun TimetableColumns(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.Top,
        content = content
    )
}

@Composable
private fun DepartureRow(row: ScheduledRow, highlighted: Int?, labelColor: Color) {
    TimetableColumns {
        when (row) {
            is ScheduledRow.ClockTimes -> {
                val hour = (row.start / 60 % 24).toString().padStart(2, '0')
                PlatformText(
                    modifier = Modifier.weight(0.36F),
                    text = hour,
                    fontSize = 16.sp,
                    color = labelColor
                )
                val times = buildAnnotatedString {
                    row.times.forEachIndexed { index, departure ->
                        if (index > 0) append("  ")
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold.takeIf { departure == highlighted })) {
                            append(formatBusTime(departure))
                        }
                    }
                }
                PlatformText(modifier = Modifier.weight(0.64F), text = times, fontSize = 16.sp)
            }
            is ScheduledRow.Interval -> {
                val frequency = row.frequency
                val weight = FontWeight.Bold.takeIf { row.start == highlighted }
                val end = frequency.end
                val minimum = frequency.minimumMinutes
                val maximum = frequency.maximumMinutes
                val minuteRange = if (minimum == maximum) "$minimum ${minuteUnit(minimum.toLong())}" else "$minimum–$maximum mins"
                PlatformText(
                    modifier = Modifier.weight(0.36F),
                    text = "${formatBusTime(row.start)}–${formatBusTime(end)}",
                    fontSize = 16.sp,
                    fontWeight = weight
                )
                PlatformText(
                    modifier = Modifier.weight(0.64F),
                    text = "Every $minuteRange",
                    fontSize = 16.sp,
                    fontWeight = weight
                )
            }
        }
    }
}

private fun formatBusTime(minutes: Int): String {
    return (minutes / 60 % 24).toString().padStart(2, '0') + ":" + (minutes % 60).toString().padStart(2, '0')
}
