package com.loohp.londontransporteta.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.loohp.londontransporteta.common.branchedlist.MutableBranchedList
import com.loohp.londontransporteta.common.objects.Operator
import com.loohp.londontransporteta.common.shared.Registry
import com.loohp.londontransporteta.common.utils.LondonRailDiagramRow
import com.loohp.londontransporteta.common.utils.LondonRailTrack
import com.loohp.londontransporteta.common.utils.buildLondonRailDiagramWithAffectedTracks
import com.loohp.londontransporteta.common.utils.layout
import com.loohp.londontransporteta.compose.Close
import com.loohp.londontransporteta.compose.PlatformIcon
import com.loohp.londontransporteta.compose.PlatformIcons
import com.loohp.londontransporteta.compose.PriorityHigh
import com.loohp.londontransporteta.utils.drawLondonRailTracks
import com.loohp.londontransporteta.utils.withRailContrast

internal data class DisruptedStop(val id: String, val name: String)

@Composable
internal fun RailDisruptionDiagram(
    operator: Operator,
    routes: List<List<Registry.StopData>>,
    notices: List<UpcomingNotice>,
    lineColor: Color
) {
    val affected = remember(notices) { notices.flatMap { it.affected }.distinctBy { it.id } }
    val sections = remember(notices) {
        notices.filterNot { it.severity.equals("Station Closure", ignoreCase = true) }.flatMap { it.sections }
    }
    val unserved = remember(notices) {
        notices.asSequence().flatMap { notice ->
            when (notice.severity.lowercase()) {
                "station closure" -> notice.affected.asSequence()
                "closed", "planned closure", "suspended", "no service", "not running" -> notice.sections.asSequence().flatten()
                // An endpoint can still be served by trains turning back before the closed section.
                "part closure", "part closed", "part suspended" -> notice.sections.asSequence().flatMap { it.drop(1).dropLast(1) }
                else -> emptySequence()
            }
        }.map { it.id }.toSet()
    }
    val impacted = remember(sections, affected) {
        (affected + sections.flatten()).mapTo(mutableSetOf()) { it.id }
    }
    if (impacted.isEmpty()) return
    val lineStops = remember(routes) {
        routes.asSequence().flatten().map { it.stopId }.toSet()
    }
    if (lineStops.isNotEmpty() && impacted.containsAll(lineStops)) {
        Text(
            if (unserved.containsAll(lineStops)) "All stations are closed" else "All stations are disrupted",
            Modifier.padding(top = 12.dp),
            style = MaterialTheme.typography.labelLarge
        )
        return
    }
    val diagram = remember(operator, routes, sections, affected, impacted) {
        val affectedLinks = sections.flatMap { route ->
            route.zipWithNext { a, b -> setOf(a.id, b.id) }
        }.toSet()
        fun affectedEdge(a: String, b: String) = setOf(a, b) in affectedLinks

        val selectedRoutes = selectDisruptionRoutes(routes, impacted)
        val joined = joinDisruptionRoutes(selectedRoutes)
        val rows = buildLondonRailDiagramWithAffectedTracks(operator, joined, ::affectedEdge)
        val laneCount = rows.firstOrNull()?.laneCount ?: 1
        val remaining = impacted - joined.map { it.stopId }.toSet()
        buildList {
            addAll(joined.zip(rows) { stop, row -> DisruptedStop(stop.stopId, stop.stop.name.en) to row })
            val unseen = remaining.toMutableSet()
            // TfL can name a station missing from the route catalogue. Keep it in the
            // same scroll strip without inventing a connection across an unknown gap.
            for (section in sections + affected.map { listOf(it) }) {
                val included = section.map { unseen.remove(it.id) }
                for ((index, stop) in section.withIndex()) {
                    if (!included[index]) continue
                    val before = section.getOrNull(index - 1)?.takeIf { included[index - 1] }
                        ?.let { LondonRailTrack(0, false, affectedEdge(stop.id, it.id)) }
                    val after = section.getOrNull(index + 1)?.takeIf { included[index + 1] }
                        ?.let { LondonRailTrack(0, false, affectedEdge(stop.id, it.id)) }
                    add(stop to LondonRailDiagramRow(laneCount, 0, setOf(0), listOfNotNull(before),
                        listOfNotNull(after), emptyList()))
                }
            }
        }
    }
    if (diagram.isEmpty()) return
    val surface = MaterialTheme.colorScheme.surface
    val routeColor = lineColor.withRailContrast(surface)
    val affectedColor = Color(0xFF777777).withRailContrast(surface)
    Text("Affected stations", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.labelLarge)
    val firstAffected = diagram.indexOfFirst { (stop, _) -> stop.id in impacted }
    val scroll = rememberLazyListState(initialFirstVisibleItemIndex = (firstAffected - 1).coerceAtLeast(0))
    val trackHeight = diagram.first().second.laneCount.let { if (it == 1) 30 else 28 + it * 24 }.dp
    val cellWidth = 110.dp
    LazyRow(state = scroll, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
        itemsIndexed(diagram) { _, (stop, row) ->
            val impact = when (stop.id) {
                in unserved -> StopImpact.NotServed
                in impacted -> StopImpact.Affected
                else -> null
            }
            val drawing = row.layout(trackHeight.value, cellWidth.value, 24F, 9F)
            val markerHeight = if (impact == null) 21F + drawing.stationWidthExpansion else 23F
            val markerTop = drawing.stationX - if (impact == null) 10.5F else 11.5F
            val occupied = drawing.strokes.map { stroke ->
                (minOf(stroke.startX, stroke.endX) - 4.5F)..(maxOf(stroke.startX, stroke.endX) + 4.5F)
            }.sortedBy { it.start }
            val labelStyle = MaterialTheme.typography.labelSmall
            Layout(
                modifier = Modifier.width(cellWidth).semantics { if (impact != null) stateDescription = impact.description },
                content = {
                    Box {
                        Canvas(Modifier.matchParentSize()) {
                            val tracks = row.layout(size.height, size.width, 24.dp.toPx(), 9.dp.toPx())
                            rotate(90F, Offset.Zero) {
                                scale(1F, -1F, Offset.Zero) {
                                    drawLondonRailTracks(tracks, 9.dp.toPx(), routeColor, affectedColor)
                                }
                            }
                        }
                        Box(Modifier.align(Alignment.TopCenter).offset(y = markerTop.dp)) {
                            if (impact == null) {
                                Box(Modifier.width(21.dp).height(markerHeight.dp).background(
                                    Color(0xFF003180).withRailContrast(surface), CircleShape),
                                    contentAlignment = Alignment.Center) {
                                    Box(Modifier.width(15.dp).height((markerHeight - 6F).dp).background(surface, CircleShape))
                                }
                            } else {
                                DisruptionStopMarker(impact)
                            }
                        }
                    }
                    Text(
                        stop.name.removeSuffix(" Underground Station"),
                        Modifier.padding(horizontal = 4.dp),
                        style = labelStyle,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            ) { (tracks, label), constraints ->
                val width = constraints.maxWidth
                val trackPlaceable = tracks.measure(Constraints.fixed(width, trackHeight.roundToPx()))
                val labelPlaceable = label.measure(Constraints(maxWidth = width))
                // Reserve two lines at each usable side, even for short labels.
                val reserve = labelStyle.lineHeight.roundToPx() * 2 + 6.dp.roundToPx()
                val topReserve = if (row.laneCount > 1) reserve else 0
                val labelTop = nearestDiagramLabelTop(markerTop, markerHeight, labelPlaceable.height.toDp().value,
                    occupied, allowAbove = row.laneCount > 1)
                layout(width, topReserve + trackPlaceable.height + reserve) {
                    trackPlaceable.placeRelative(0, topReserve)
                    labelPlaceable.placeRelative((width - labelPlaceable.width) / 2, topReserve + labelTop.dp.roundToPx())
                }
            }
        }
    }
}

private fun selectDisruptionRoutes(
    routes: List<List<Registry.StopData>>,
    impacted: Set<String>
): List<List<Registry.StopData>> {
    val remaining = impacted.toMutableSet()
    val byLength = routes.sortedByDescending { it.size }
    return buildList {
        while (remaining.isNotEmpty()) {
            val route = byLength.maxByOrNull { stops -> stops.count { it.stopId in remaining } } ?: break
            if (!remaining.removeAll(route.map { it.stopId }.toSet())) break
            add(route)
        }
    }
}

internal fun joinDisruptionRoutes(routes: List<List<Registry.StopData>>): List<Registry.StopData> {
    if (routes.size <= 1) return routes.firstOrNull().orEmpty()
    val joined = MutableBranchedList<String, Registry.StopData, Int>(
        branchId = 0,
        conflictResolve = { first, next ->
            first.copy(branchIds = first.branchIds.ifEmpty { setOf(first.route) } +
                next.branchIds.ifEmpty { setOf(next.route) })
        }
    )
    for ((index, route) in routes.withIndex()) {
        val positions = joined.withIndex().associate { (position, entry) -> entry.key to position }
        val direction = route.mapNotNull { positions[it.stopId] }.zipWithNext { before, after ->
            after.compareTo(before)
        }.sum()
        val ordered = if (direction < 0) route.asReversed() else route
        val portion = MutableBranchedList<String, Registry.StopData, Int>(index)
        ordered.forEach { portion.add(it.stopId, it) }
        joined.merge(portion, mergeToFrontIfNotFound = false)
    }
    return joined.map { it.value }
}

private fun nearestDiagramLabelTop(
    markerTop: Float,
    markerHeight: Float,
    labelHeight: Float,
    occupied: List<ClosedFloatingPointRange<Float>>,
    allowAbove: Boolean
): Float {
    val gap = 3F
    val markerBottom = markerTop + markerHeight
    var below = markerBottom + gap
    for (track in occupied) {
        if (below < track.endInclusive + gap && below + labelHeight > track.start - gap) {
            below = track.endInclusive + gap
        }
    }
    if (!allowAbove) return below

    var above = markerTop - gap
    for (track in occupied.asReversed()) {
        if (above > track.start - gap && above - labelHeight < track.endInclusive + gap) {
            above = track.start - gap
        }
    }
    return if (markerTop - above < below - markerBottom) above - labelHeight else below
}

private enum class StopImpact(val description: String) {
    Affected("Affected"), NotServed("Not served")
}

@Composable
private fun DisruptionStopMarker(impact: StopImpact) {
    val notServed = impact == StopImpact.NotServed
    val color = if (notServed) MaterialTheme.colorScheme.error else Color(0xFF777777)
    Box(Modifier.size(23.dp).background(color, CircleShape), contentAlignment = Alignment.Center) {
        PlatformIcon(
            painter = if (notServed) PlatformIcons.Filled.Close else PlatformIcons.Filled.PriorityHigh,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = Color.White.withRailContrast(color)
        )
    }
}

// Bus notices often name skipped stops only in the description. Limit text
// extraction to sentences that explicitly describe stops that are not served.
private val missedBusStops = Regex(
    """(?:stops? not served\s*:|(?:not (?:be )?serving|miss(?:ing)?|(?:will )?not serve)\s+(?:the\s+)?stops?\b)\s*([^\n]+?)(?=\.\s|\n|$)""",
    RegexOption.IGNORE_CASE
)
private val quotedBusStop = Regex("""(?:"([^"]+)"|['‘](.+?)['’](?=\s*[(,.;]|\s+(?:and|to)\b|$)|“([^”]+)”)\s*(\([A-Za-z0-9, /]+\))?""")

private fun unservedBusStopLabels(notice: String): List<String> {
    val named = missedBusStops.findAll(notice).flatMap { match ->
        val text = match.groupValues[1].trim()
        val names = quotedBusStop.findAll(text).map { stop ->
            val name = stop.groupValues.drop(1).take(3).first { it.isNotBlank() }
            listOf(name, stop.groupValues[4]).filter(String::isNotBlank).joinToString(" ")
        }.toList()
        when {
            text.startsWith("from ", ignoreCase = true) && names.size == 2 -> sequenceOf(names.joinToString(" to "))
            names.isNotEmpty() -> names.asSequence()
            else -> sequenceOf(text.trimEnd('.')).filter { it.isNotBlank() }
        }
    }.toList()
    return named.distinctBy { it.lowercase() }
}

@Composable
internal fun BusDisruptedStops(stops: List<DisruptedStop>, notice: String, severity: String) {
    val labels = remember(stops, notice, severity) {
        val stopNames = stops.map { it.name }
        val explicitlyClosed = severity.lowercase() in setOf("stop closure", "stop closed", "station closure", "no service")
        val unserved = unservedBusStopLabels(notice) + if (explicitlyClosed) stopNames else emptyList()
        val known = unserved.mapTo(mutableSetOf(), String::lowercase)
        unserved.distinctBy(String::lowercase).map { it to StopImpact.NotServed } +
            stopNames.distinctBy(String::lowercase).filterNot { it.lowercase() in known }
                .map { it to StopImpact.Affected }
    }
    if (labels.isEmpty()) return
    Text("Affected stops", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.labelLarge)
    for ((label, impact) in labels) {
        Row(
            Modifier.padding(top = 6.dp).semantics { stateDescription = impact.description },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DisruptionStopMarker(impact)
            Text(label, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
