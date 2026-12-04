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

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.Serializable

@Serializable
data class FirstStopTimetable(val firstDate: LocalDate, val departures: List<List<Int>>) {

    fun minutesFrom(time: LocalDateTime): Sequence<Int>? {
        val dayIndex = (time.date.toEpochDays() - firstDate.toEpochDays()).toInt()
        if (dayIndex !in departures.indices) return null
        val now = time.hour * 60 + time.minute
        return ((dayIndex - 2).coerceAtLeast(0)..(dayIndex + 1).coerceAtMost(departures.lastIndex))
            .asSequence()
            .flatMap { day -> departures[day].asSequence().map { it + (day - dayIndex) * 1440 - now } }
    }
}

internal fun hasDailyAroundTheClockService(timetables: List<FirstStopTimetable>): Boolean {
    val firstDay = timetables.minOfOrNull { it.firstDate.toEpochDays() } ?: return false
    val dayCount = timetables.maxOf { (it.firstDate.toEpochDays() - firstDay).toInt() + it.departures.size }
    if (dayCount < 7) return false

    // iBus can express after-midnight departures as 24:xx on the previous service day.
    val minutesByCalendarDay = mutableMapOf<Int, MutableSet<Int>>()
    for (timetable in timetables) {
        val offset = (timetable.firstDate.toEpochDays() - firstDay).toInt()
        for ((day, departures) in timetable.departures.withIndex()) {
            for (minute in departures) {
                val calendarDay = offset + day + minute / 1440
                minutesByCalendarDay.getOrPut(calendarDay) { mutableSetOf() }.add(minute % 1440)
            }
        }
    }
    // Skip the boundary days so departures crossing midnight are included.
    val completeDays = 1 until dayCount - 1
    val aroundClockDays = completeDays.count { day ->
        val times = minutesByCalendarDay[day].orEmpty().sorted()
        if (times.distinctBy { it / 60 }.size != 24) return@count false
        val previous = minutesByCalendarDay[day - 1]?.maxOrNull() ?: return@count false
        val next = minutesByCalendarDay[day + 1]?.minOrNull() ?: return@count false
        times.first() + 1440 - previous <= 75 &&
            next + 1440 - times.last() <= 75 &&
            times.zipWithNext().all { (a, b) -> b - a <= 75 }
    }
    return aroundClockDays >= maxOf(5, completeDays.count() - 1)
}
