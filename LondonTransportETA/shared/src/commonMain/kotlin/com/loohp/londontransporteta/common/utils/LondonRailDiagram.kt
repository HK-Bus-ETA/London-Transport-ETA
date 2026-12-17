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
import com.loohp.londontransporteta.common.objects.elizabethSurfaceToThroughStation
import com.loohp.londontransporteta.common.shared.Registry
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sign

private val elizabethSurfaceTermini = elizabethSurfaceToThroughStation.keys
private typealias RailEdge = Pair<Int, Int>

data class LondonRailTrack(val lane: Int, val dashed: Boolean, val affected: Boolean = false)

data class LondonRailDiagramRow(
    val laneCount: Int,
    val stationLane: Int,
    val straightStationLanes: Set<Int>,
    val arriving: List<LondonRailTrack>,
    val departing: List<LondonRailTrack>,
    val passing: List<LondonRailTrack>
) {
    val labelGap: Int get() = if (laneCount > 2) 8 else 0
    val width: Int get() = (if (laneCount == 1) 70 else (100 + (laneCount - 2) * 16).coerceAtMost(148)) + labelGap
}

internal fun londonRailServiceRows(stops: List<Registry.StopData>, operator: Operator, branch: Route): List<Int?> {
    val rowIndices = stops.indices.filter { row ->
        val stop = stops[row]
        branch in stop.branchIds || (stop.branchIds.isEmpty() && stop.route == branch)
    }.groupBy { stops[it].stopId }
    val visits = mutableMapOf<String, Int>()
    return branch.stops[operator].orEmpty().map { id ->
        val visit = visits.getOrElse(id) { 0 }
        visits[id] = visit + 1
        rowIndices[id]?.getOrNull(visit)
    }
}

fun buildLondonRailDiagram(
    operator: Operator,
    stops: List<Registry.StopData>
): List<LondonRailDiagramRow> = buildLondonRailDiagramWithAffectedTracks(operator, stops) { _, _ -> false }

fun buildLondonRailDiagramWithAffectedTracks(
    operator: Operator,
    stops: List<Registry.StopData>,
    isAffected: (String, String) -> Boolean
): List<LondonRailDiagramRow> {
    val edges = mutableSetOf<RailEdge>()
    val continuations = mutableMapOf<RailEdge, MutableMap<RailEdge, Int>>()
    val serviceCounts = mutableMapOf<RailEdge, Int>()
    val downstreamStops = mutableMapOf<RailEdge, Int>()
    val branches = stops.flatMap { it.branchIds.ifEmpty { setOf(it.route) } }.distinct()
    val terminalBranches = if (operator == Operator.ELIZABETH) {
        branches.filter { route ->
            val ids = route.stops[operator].orEmpty()
            ids.firstOrNull() in elizabethSurfaceTermini || ids.lastOrNull() in elizabethSurfaceTermini
        }.toSet()
    } else emptySet()
    val throughStops = branches.asSequence().filterNot { it in terminalBranches }
        .flatMap { it.stops[operator].orEmpty().asSequence() }.toSet()
    val terminalEdges = mutableSetOf<Pair<Int, Int>>()
    val throughEdges = mutableSetOf<Pair<Int, Int>>()
    for (branch in branches) {
        val ids = branch.stops[operator].orEmpty()
        val rows = londonRailServiceRows(stops, operator, branch)
        val edgeByIndex = rows.zipWithNext { a, b ->
            if (a != null && b != null && a != b) minOf(a, b) to maxOf(a, b) else null
        }
        edges.addAll(edgeByIndex.filterNotNull())
        for ((index, edge) in edgeByIndex.withIndex()) {
            if (edge == null) continue
            serviceCounts[edge] = serviceCounts.getOrElse(edge) { 0 } + 1
            downstreamStops[edge] = maxOf(downstreamStops.getOrElse(edge) { 0 }, edgeByIndex.size - index)
        }
        for ((a, b) in edgeByIndex.zipWithNext()) {
            if (a == null || b == null) continue
            val (arrival, departure) = when {
                a.second == b.first -> a to b
                b.second == a.first -> b to a
                else -> continue
            }
            val choices = continuations.getOrPut(arrival) { mutableMapOf() }
            choices[departure] = choices.getOrElse(departure) { 0 } + 1
        }
        if (branch in terminalBranches) {
            val shared = ids.indices.filter { ids[it] in throughStops }
            val split = if (ids.firstOrNull() in elizabethSurfaceTermini) shared.firstOrNull() else shared.lastOrNull()
            if (split != null) {
                val spur = if (ids.firstOrNull() in elizabethSurfaceTermini) {
                    edgeByIndex.take(split)
                } else {
                    edgeByIndex.drop(split)
                }
                terminalEdges.addAll(spur.filterNotNull())
            }
        } else {
            throughEdges.addAll(edgeByIndex.filterNotNull())
        }
    }
    val dashedEdges = terminalEdges - throughEdges
    val arrivingEdges = edges.groupBy { it.second }
    val departingEdges = edges.groupBy { it.first }
    val laneEnds = mutableListOf<Int>()
    val lanes = mutableMapOf<RailEdge, Int>()
    val continuousLanes = mutableMapOf<Int, Set<Int>>()
    val departurePriority = compareByDescending<RailEdge> { serviceCounts.getValue(it) }
        .thenByDescending { downstreamStops.getValue(it) }
        .thenBy { it.second }

    for (row in stops.indices) {
        val incoming = arrivingEdges[row].orEmpty()
        val outgoing = departingEdges[row].orEmpty().sortedWith(departurePriority)
        val candidates = outgoing.associateWith { next ->
            incoming.filter { previous ->
                (next in dashedEdges) == (previous in dashedEdges) && continuations[previous]?.containsKey(next) == true
            }.sortedWith(compareByDescending<RailEdge> { continuations.getValue(it).getValue(next) }
                .thenByDescending { serviceCounts.getValue(it) }
                .thenBy { lanes.getValue(it) })
        }
        val matched = mutableMapOf<RailEdge, RailEdge>()

        // Reuse existing lanes for as many actual service continuations as possible.
        fun match(next: RailEdge, visited: MutableSet<RailEdge>): Boolean {
            val options = candidates.getValue(next)
            for (previous in options) {
                if (previous !in matched && visited.add(previous)) {
                    matched[previous] = next
                    return true
                }
            }
            for (previous in options) {
                if (visited.add(previous) && match(matched.getValue(previous), visited)) {
                    matched[previous] = next
                    return true
                }
            }
            return false
        }

        for (next in outgoing) match(next, mutableSetOf())
        continuousLanes[row] = matched.keys.mapTo(mutableSetOf(), lanes::getValue)
        for ((previous, next) in matched) {
            val lane = lanes.getValue(previous)
            lanes[next] = lane
            laneEnds[lane] = next.second
        }
        for (next in outgoing.filterNot(lanes::containsKey)) {
            val parentLane = incoming.filter { continuations[it]?.containsKey(next) == true }
                .maxByOrNull { continuations.getValue(it).getValue(next) }?.let(lanes::get)
            val free = laneEnds.indices.filter { laneEnds[it] <= row }
            val lane = free.firstOrNull { parentLane != null && it > parentLane }
                ?: free.firstOrNull() ?: laneEnds.size
            if (lane == laneEnds.size) laneEnds.add(next.second) else laneEnds[lane] = next.second
            lanes[next] = lane
        }
    }
    val tracks = lanes.mapValues { (edge, lane) ->
        LondonRailTrack(lane, edge in dashedEdges, isAffected(stops[edge.first].stopId, stops[edge.second].stopId))
    }
    return stops.indices.map { row ->
        val incoming = tracks.filterKeys { it.second == row }.values.distinct()
        val outgoing = tracks.filterKeys { it.first == row }.values.distinct()
        val passing = tracks.filterKeys { it.first < row && it.second > row }.values.distinct()
        val primary = incoming.filterNot { it.dashed }.map { it.lane }
        val continuing = outgoing.filterNot { it.dashed }.map { it.lane }
        val through = continuousLanes[row].orEmpty().intersect(primary.toSet()).intersect(continuing.toSet())
        val stationLane = through.minOrNull()
            ?: (primary + continuing).minOrNull()
            ?: (incoming + outgoing).minOfOrNull { it.lane }
            ?: 0
        val straight = buildSet {
            add(stationLane)
            if (through.size > 1) addAll(through)
        }.filterTo(mutableSetOf()) { lane ->
            // A passing track between two platforms must stay outside the station marker.
            passing.none { it.lane in minOf(stationLane, lane)..maxOf(stationLane, lane) }
        }
        LondonRailDiagramRow(laneEnds.size.coerceAtLeast(1), stationLane, straight, incoming, outgoing, passing)
    }
}

data class LondonRailTurn(
    val centerX: Float,
    val centerY: Float,
    val radius: Float,
    val startAngle: Float,
    val sweepAngle: Float
)

data class LondonRailStroke(
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
    val dashed: Boolean,
    val turn: LondonRailTurn? = null,
    val affected: Boolean = false
)

data class LondonRailDiagramDrawing(
    val strokes: List<LondonRailStroke>,
    val stationX: Float,
    val stationY: Float,
    val stationWidthExpansion: Float
)

fun LondonRailDiagramRow.layout(
    width: Float,
    height: Float,
    laneInset: Float,
    lineWidth: Float,
    continuationOnly: Boolean = false
): LondonRailDiagramDrawing {
    val spacing = when (laneCount) {
        1 -> 0F
        2 -> width * 0.4F
        else -> (width - laneInset * 2F).coerceAtLeast(0F) / (laneCount - 1)
    }
    fun x(lane: Int): Float = width / 2F + spacing * (lane - (laneCount - 1) / 2F)
    fun vertical(track: LondonRailTrack): LondonRailStroke {
        val position = x(track.lane)
        return LondonRailStroke(position, 0F, position, height, track.dashed, affected = track.affected)
    }
    if (continuationOnly) return LondonRailDiagramDrawing((departing + passing).map(::vertical), 0F, 0F, 0F)

    val stationX = x(stationLane)
    val stationY = height / 2F
    // These tracks share only this station row. Merge before the marker and split after it.
    val singleStopJunction = straightStationLanes.size > 1
    val junctionOffset = minOf(lineWidth * 2F, height / 4F)
    val strokes = buildList {
        addAll(passing.map(::vertical))
        for ((tracks, edge) in listOf(arriving to 0F, departing to height)) {
            for (track in tracks) {
                val trackX = x(track.lane)
                val dx = trackX - stationX
                val overlapsStation = singleStopJunction && track.lane in straightStationLanes && dx != 0F
                val junctionY = if (overlapsStation) stationY + (edge - stationY).sign * junctionOffset else stationY
                val dy = edge - junctionY
                if (dx == 0F || dy == 0F) {
                    add(LondonRailStroke(trackX, junctionY, trackX, edge, track.dashed, affected = track.affected))
                } else {
                    val radius = minOf(abs(dx) / 2F, abs(dy))
                    val turn = LondonRailTurn(
                        trackX - dx.sign * radius, junctionY + dy.sign * radius, radius,
                        -90F * dy.sign, 90F * dx.sign * dy.sign
                    )
                    add(LondonRailStroke(stationX, junctionY, trackX, edge, track.dashed, turn, track.affected))
                }
            }
        }
    }
    if (singleStopJunction) return LondonRailDiagramDrawing(strokes, stationX, stationY, 0F)

    val junctionTracks = if (arriving.size > 1 || departing.size > 1) arriving + departing else emptyList()
    val leftExtension = if (junctionTracks.any { it.lane < stationLane }) lineWidth else 0F
    val rightExtension = if (junctionTracks.any { it.lane > stationLane }) lineWidth else 0F
    return LondonRailDiagramDrawing(strokes, stationX - leftExtension, stationY, leftExtension + rightExtension)
}

/** Adjust only colours below the requested contrast against the rendered surface. */
fun londonRailColorForBackground(argb: Long, background: Long, minimumContrast: Double): Long {
    fun channel(color: Long, shift: Int): Int = ((color shr shift) and 255).toInt()
    fun linear(channel: Int): Double {
        val value = channel / 255.0
        return if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
    }
    fun luminance(color: Long): Double =
        0.2126 * linear(channel(color, 16)) + 0.7152 * linear(channel(color, 8)) + 0.0722 * linear(channel(color, 0))

    val surface = luminance(background) + 0.05
    fun contrast(color: Long): Double {
        val foreground = luminance(color) + 0.05
        return maxOf(surface, foreground) / minOf(surface, foreground)
    }
    if (contrast(argb) >= minimumContrast) return argb

    val red = channel(argb, 16)
    val green = channel(argb, 8)
    val blue = channel(argb, 0)
    val black = 0xFF000000L
    val white = 0xFFFFFFFFL
    val directions = if (contrast(white) >= contrast(black)) listOf(255, 0) else listOf(0, 255)
    val reachable = directions.filter { contrast(if (it == 255) white else black) >= minimumContrast }
    for (step in 1..32) {
        for (target in reachable) {
            val r = (red * (32 - step) + target * step) / 32
            val g = (green * (32 - step) + target * step) / 32
            val b = (blue * (32 - step) + target * step) / 32
            val candidate = black or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
            if (contrast(candidate) >= minimumContrast) return candidate
        }
    }
    return if (directions.first() == 255) white else black
}

fun londonRailWatchColor(argb: Long): Long = londonRailColorForBackground(argb, 0xFF121212L, 4.5)
