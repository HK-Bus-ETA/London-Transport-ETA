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

package com.loohp.londontransporteta.common.utils

import com.loohp.londontransporteta.common.objects.Operator
import com.loohp.londontransporteta.common.objects.Route
import com.loohp.londontransporteta.common.shared.Registry

private data class RailOrderScore(val longestGap: Int, val columns: Int, val gapCost: Long) : Comparable<RailOrderScore> {
    override fun compareTo(other: RailOrderScore): Int =
        compareValuesBy(this, other, RailOrderScore::longestGap, RailOrderScore::columns, RailOrderScore::gapCost)
}

/**
 * Reposition whole branch sections in the merged stop list. Each service's consecutive stops
 * constrain the moves, including repeated visits to a station.
 */
internal fun compactLondonRailStops(stops: List<Registry.StopData>, operator: Operator, branches: List<Route>): List<Registry.StopData> {
    if (branches.size < 2 || stops.size < 2) return stops

    val edges = mutableSetOf<Pair<Int, Int>>()
    for (branch in branches) {
        val rows = londonRailServiceRows(stops, operator, branch).filterNotNull()
        // Keep the existing circular or ambiguous merge when it cannot be represented as an ordered graph.
        if (rows.size != branch.stops[operator].orEmpty().size || rows.zipWithNext().any { (from, to) -> from >= to }) return stops
        edges.addAll(rows.zipWithNext())
    }
    val departures = IntArray(stops.size)
    val arrivals = IntArray(stops.size)
    for ((from, to) in edges) {
        departures[from]++
        arrivals[to]++
    }
    // Keep each uninterrupted run together. A move can only insert it between other runs.
    val sections = buildList {
        var start = 0
        for (row in 1 until stops.size) {
            if (departures[row - 1] != 1 || arrivals[row] != 1 || (row - 1 to row) !in edges) {
                add(start until row)
                start = row
            }
        }
        add(start until stops.size)
    }
    val sectionByRow = IntArray(stops.size)
    for ((index, section) in sections.withIndex()) {
        for (row in section) sectionByRow[row] = index
    }
    val previous = Array(sections.size) { mutableSetOf<Int>() }
    val next = Array(sections.size) { mutableSetOf<Int>() }
    for ((from, to) in edges) {
        val fromSection = sectionByRow[from]
        val toSection = sectionByRow[to]
        if (fromSection != toSection) {
            previous[toSection].add(fromSection)
            next[fromSection].add(toSection)
        }
    }

    var order = IntArray(sections.size) { it }
    val positions = IntArray(stops.size)
    val openTrackChanges = IntArray(stops.size)
    fun score(sectionOrder: IntArray): RailOrderScore {
        var position = 0
        for (section in sectionOrder) {
            for (row in sections[section]) positions[row] = position++
        }
        openTrackChanges.fill(0)
        var longestGap = 0
        var gapCost = 0L
        for ((from, to) in edges) {
            val start = positions[from]
            val end = positions[to]
            val gap = end - start - 1
            longestGap = maxOf(longestGap, gap)
            gapCost += gap.toLong() * gap
            openTrackChanges[start]++
            openTrackChanges[end]--
        }
        var openTracks = 0
        var columns = 0
        for (change in openTrackChanges) {
            openTracks += change
            columns = maxOf(columns, openTracks)
        }
        return RailOrderScore(longestGap, columns, gapCost)
    }

    var current = score(order)
    if (current.longestGap <= 2) return stops
    val maximumColumns = current.columns
    val trial = IntArray(sections.size)
    val remaining = IntArray(sections.size - 1)
    val remainingPositions = IntArray(sections.size)

    // A bounded search keeps first-open work predictable on watches and large merged lines.
    for (pass in 0 until 8) {
        var best = current
        var bestOrder = order
        for (section in sections.indices) {
            var position = 0
            for (other in order) {
                if (other == section) continue
                remainingPositions[other] = position
                remaining[position++] = other
            }
            val earliest = previous[section].maxOfOrNull { remainingPositions[it] + 1 } ?: 0
            val latest = next[section].minOfOrNull { remainingPositions[it] } ?: remaining.size
            for (index in earliest..latest) {
                remaining.copyInto(trial, endIndex = index)
                trial[index] = section
                remaining.copyInto(trial, destinationOffset = index + 1, startIndex = index)
                val candidate = score(trial)
                if (candidate.columns <= maximumColumns && candidate < best) {
                    best = candidate
                    bestOrder = trial.copyOf()
                }
            }
        }
        if (best == current) break
        current = best
        order = bestOrder
    }
    return buildList(stops.size) {
        for (section in order) {
            for (row in sections[section]) add(stops[row])
        }
    }
}
