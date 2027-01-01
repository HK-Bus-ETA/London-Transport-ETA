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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Atm
import androidx.compose.material.icons.outlined.BabyChangingStation
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Elevator
import androidx.compose.material.icons.outlined.Escalator
import androidx.compose.material.icons.outlined.EventSeat
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocalParking
import androidx.compose.material.icons.outlined.LocalTaxi
import androidx.compose.material.icons.outlined.Luggage
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Wc
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.ElevatedCard
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.zIndex
import coil3.size.Size as CoilSize
import com.loohp.londontransporteta.compose.Accessible
import com.loohp.londontransporteta.compose.Map
import com.loohp.londontransporteta.compose.Paid
import com.loohp.londontransporteta.compose.Schedule
import com.loohp.londontransporteta.compose.Star
import com.loohp.londontransporteta.compose.StarOutline
import com.loohp.londontransporteta.compose.Start
import com.loohp.londontransporteta.compose.SyncAlt
import com.loohp.londontransporteta.compose.PlatformButton
import com.loohp.londontransporteta.compose.PlatformIcon
import com.loohp.londontransporteta.compose.PlatformIcons
import com.loohp.londontransporteta.compose.PlatformScrollableTabRow
import com.loohp.londontransporteta.compose.PlatformTab
import com.loohp.londontransporteta.compose.PlatformTabRow
import com.loohp.londontransporteta.compose.PlatformText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.SingletonImageLoader
import coil3.compose.asPainter
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.ErrorResult
import com.loohp.londontransporteta.appcontext.common
import com.loohp.londontransporteta.common.appcontext.AppActiveContext
import com.loohp.londontransporteta.common.appcontext.AppIntent
import com.loohp.londontransporteta.common.appcontext.AppScreen
import com.loohp.londontransporteta.common.objects.FavouriteStop
import com.loohp.londontransporteta.common.objects.Operator
import com.loohp.londontransporteta.common.objects.RailPlatformAccess
import com.loohp.londontransporteta.common.objects.RailStationInfo
import com.loohp.londontransporteta.common.objects.Route
import com.loohp.londontransporteta.common.objects.RouteSearchResultEntry
import com.loohp.londontransporteta.common.objects.StopInfo
import com.loohp.londontransporteta.common.objects.elizabethSurfaceToThroughStation
import com.loohp.londontransporteta.common.objects.hasStop
import com.loohp.londontransporteta.common.objects.idBound
import com.loohp.londontransporteta.common.objects.londonRailGroup
import com.loohp.londontransporteta.common.objects.londonRailViaSuffix
import com.loohp.londontransporteta.common.objects.removeStop
import com.loohp.londontransporteta.common.objects.toStopIndexed
import com.loohp.londontransporteta.common.shared.Registry
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.common.utils.RouteBranchStatus
import com.loohp.londontransporteta.common.utils.currentInstant
import com.loohp.londontransporteta.common.utils.currentLocalDateTime
import com.loohp.londontransporteta.common.utils.parseInstant
import com.loohp.londontransporteta.common.utils.JsonIgnoreUnknownKeys
import com.loohp.londontransporteta.common.utils.getJSONResponse
import com.loohp.londontransporteta.compose.PlatformFloatingActionButton
import com.loohp.londontransporteta.compose.Search
import com.loohp.londontransporteta.compose.CalendarClock
import com.loohp.londontransporteta.compose.plainTooltip
import com.loohp.londontransporteta.compose.PauseEffect
import com.loohp.londontransporteta.compose.RestartEffect
import com.loohp.londontransporteta.compose.PlatformModalBottomSheet
import com.loohp.londontransporteta.compose.collectAsStateMultiplatform
import com.loohp.londontransporteta.compose.rememberPlatformModalBottomSheetState
import com.loohp.londontransporteta.utils.getLineColor
import com.loohp.londontransporteta.utils.withRailContrast
import kotlin.math.min
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import londontransporteta.composeapp.generated.resources.Res
import londontransporteta.composeapp.generated.resources.london_rail_map_preview
import londontransporteta.composeapp.generated.resources.step_free_to_platform
import londontransporteta.composeapp.generated.resources.step_free_to_train
import londontransporteta.composeapp.generated.resources.step_free_reduced
import londontransporteta.composeapp.generated.resources.step_free_unavailable
import org.jetbrains.compose.resources.painterResource

private const val MAP_WIDTH = 2500F
private const val MAP_HEIGHT = 1320F
private val mapBounds = IntRect(0, 0, MAP_WIDTH.toInt(), MAP_HEIGHT.toInt())
private const val CENTRAL_LONDON_WIDTH = 700F
private const val CENTRAL_LONDON_HEIGHT = 1000F
// Matches the high-resolution crop generated alongside the full-map preview.
private val centralPreviewBounds = IntRect(930, 230, 1631, 1231)
private val viewBoxOrigin = Offset(-40.5F, -120.5F)
private val centralLondon = Offset(1240F, 610F) - viewBoxOrigin
private const val PADDINGTON_HAMMERSMITH_CITY = "940GZZLUPAH"
private val paddingtonMainStopIds = setOf("940GZZLUPAC", "910GPADTLL", "910GPADTON")

@Serializable
private data class RailMapIndex(
    val stations: List<RailMapStation>,
    val edges: List<RailMapEdge>,
    val labels: List<RailMapLabel>
)

@Serializable
private data class RailMapLabel(val id: Int, val stops: List<String>, val targets: List<Float> = emptyList())

@Serializable
private data class RailMapStation(
    val x: Float,
    val y: Float,
    val ids: List<String>,
    val targets: List<Float> = emptyList(),
    val markerCenter: List<Float> = emptyList(),
    val accessAreaIds: List<String> = emptyList()
) {
    val position get() = Offset(x, y) - viewBoxOrigin
    val markerPosition get() = if (markerCenter.size == 2) Offset(markerCenter[0], markerCenter[1]) - viewBoxOrigin else position
    val lookupIds get() = ids + accessAreaIds
}

private fun RailMapIndex.withAccessAreaAliases(routeStopIds: Set<String>): RailMapIndex {
    val mappedIds = stations.flatMapTo(mutableSetOf()) { it.ids }
    val stationIds = mappedIds.filter { it.startsWith("910G") }
    val aliases = routeStopIds.asSequence()
        .filter { it.startsWith("9100") && it !in mappedIds }
        .mapNotNull { accessAreaId ->
            // TfL can list a rail access area in route sequences in place of the station.
            val area = accessAreaId.removePrefix("9100")
            val stationId = stationIds.singleOrNull { id ->
                val stem = id.removePrefix("910G")
                val suffix = area.removePrefix(stem)
                suffix != area && suffix.isNotEmpty() && suffix.all(Char::isDigit)
            }
            stationId?.let { it to accessAreaId }
        }.groupBy({ it.first }, { it.second })
    return copy(stations = stations.map { station ->
        station.copy(accessAreaIds = station.ids.flatMap { aliases[it].orEmpty() })
    })
}

@Serializable
private data class RailMapEdge(
    val line: String,
    val a: String,
    val b: String,
    val night: Boolean,
    val points: List<Float>
) {
    // The centreline is sampled in the SVG's coordinates. Keep every contour
    // clockwise so overlapping sections add to the mask, even on reversed edges.
    fun addClipContour(path: Path, extraRadius: Float = 0F, roundEnds: Boolean = false) {
        val centres = points.chunked(2).map { Offset(it[0], it[1]) - viewBoxOrigin }
        if (centres.size < 2) return
        val radius = (if (line == "tram") 2.5F else 4.5F) + extraRadius
        val offsets = centres.indices.map { i ->
            val tangent = centres[(i + 1).coerceAtMost(centres.lastIndex)] - centres[(i - 1).coerceAtLeast(0)]
            val length = hypot(tangent.x, tangent.y)
            if (length > 0F) Offset(-tangent.y, tangent.x) * (radius / length) else Offset.Zero
        }
        val polygon = centres.indices.map { centres[it] + offsets[it] } +
            centres.indices.reversed().map { centres[it] - offsets[it] }
        val area = polygon.indices.sumOf { i ->
            val a = polygon[i]
            val b = polygon[(i + 1) % polygon.size]
            a.x.toDouble() * b.y - b.x.toDouble() * a.y
        }
        val clockwise = if (area < 0) polygon.asReversed() else polygon
        path.moveTo(clockwise.first().x, clockwise.first().y)
        for (i in 1 until clockwise.size) path.lineTo(clockwise[i].x, clockwise[i].y)
        path.close()
        if (roundEnds) {
            path.addOval(Rect(center = centres.first(), radius = radius), Path.Direction.Clockwise)
            path.addOval(Rect(center = centres.last(), radius = radius), Path.Direction.Clockwise)
        }
    }
}

private data class RailMapViewport(val size: IntSize, val pan: Offset, val zoom: Float) {
    val scale get() = fitScale(size) * zoom
    val origin get() = centre(size) + pan - mapCentre * scale

    fun bounds(): IntRect {
        val origin = origin
        return IntRect(
            floor((-origin.x) / scale).toInt().coerceIn(0, MAP_WIDTH.toInt()),
            floor((-origin.y) / scale).toInt().coerceIn(0, MAP_HEIGHT.toInt()),
            ceil((size.width - origin.x) / scale).toInt().coerceIn(0, MAP_WIDTH.toInt()),
            ceil((size.height - origin.y) / scale).toInt().coerceIn(0, MAP_HEIGHT.toInt())
        )
    }
}

private fun DrawScope.drawMapRegion(painter: Painter, bounds: IntRect) {
    translate(bounds.left.toFloat(), bounds.top.toFloat()) {
        with(painter) { draw(Size(bounds.width.toFloat(), bounds.height.toFloat())) }
    }
}

private fun railMapDrawingStatus(
    index: RailMapIndex,
    outOfHours: Set<RailMapEdge>,
    disrupted: Set<RailMapEdge>,
    closedStops: Set<Pair<String, String>>,
    delayed: Set<RailMapEdge>,
    accessLevels: Map<RailAccessService, RailAccessLevel>,
    badgeLevels: Map<String, Map<String, String>>
): RailMapDrawingStatus {
    val sectionsByLine = index.edges.groupingBy { it.line }.eachCount()
    val openEdges = index.edges.filterNot { it in outOfHours || it in disrupted }
    val partialLines = (outOfHours.asSequence() + disrupted.asSequence()).map { it.line }.toSet()
    val openTrackPaths = openEdges.filter { it.line in partialLines }.groupBy { it.line }.mapValues { (_, segments) ->
        Path().apply {
            // Cover the active stroke up to the split, with a smaller margin than the closure mask.
            for (segment in segments) segment.addClipContour(this, extraRadius = -1F, roundEnds = true)
        }
    }
    fun trackMask(edges: Set<RailMapEdge>): RailMapTrackMask {
        val byLine = edges.groupBy { it.line }
        val fullLines = byLine.filter { (line, segments) -> segments.size == sectionsByLine[line] }.keys
        val paths = byLine.filterKeys { it !in fullLines }.mapValues { (line, segments) ->
            val muted = Path().apply {
                for (segment in segments) segment.addClipContour(this)
            }
            // Both branches paint their shared approach. The active stroke paints last.
            val closedOnly = openTrackPaths[line]?.let { Path.combine(PathOperation.Difference, muted, it) } ?: muted
            RailMapSectionMask(muted, closedOnly)
        }
        return RailMapTrackMask(fullLines, paths)
    }

    fun RailMapEdge.stationTracks() = sequenceOf(line to a, line to b)
    val openStationTracks = openEdges.asSequence()
        .flatMap { it.stationTracks() }.filterNot { it in closedStops }.toSet()
    val openStops = openStationTracks.mapTo(mutableSetOf()) { it.second }
    val stationTracks = index.edges.asSequence().flatMap { it.stationTracks() }.toSet()
    val closedStationStops = stationTracks.asSequence().map { it.second }
        .filterNot { it in openStops }.toSet()
    val closedStationTracks = (stationTracks - openStationTracks).groupBy({ it.first }, { it.second })
        .mapValues { (_, stops) -> stops.toSet() }
    val dimLabels = index.labels.filter { label -> label.stops.none { it in openStops } }
        .mapTo(mutableSetOf()) { it.id }
    val delayPaths = delayed.filterNot { it in outOfHours || it in disrupted }.groupBy { it.line }.mapValues { (_, segments) ->
        Path().apply {
            for (segment in segments) segment.addClipContour(this, extraRadius = 4F)
        }
    }
    return RailMapDrawingStatus(
        trackMask(outOfHours), trackMask(disrupted), dimLabels, closedStationStops, closedStationTracks, delayPaths,
        accessLevels, badgeLevels
    )
}

private data class RailMapStatus(
    val knownLines: Set<String>,
    val closedLines: Set<String>,
    val scheduledClosedLines: Set<String>,
    val closedSections: Set<Triple<String, String, String>>,
    val stationClosures: List<RailStationClosure>,
    val notices: Map<String, List<String>>,
    val delayedSections: Set<Triple<String, String, String>>
) {
    fun isDisruptionClosure(edge: RailMapEdge): Boolean =
        edge.line in closedLines || Triple(edge.line, edge.a, edge.b) in closedSections

    fun indicatorColor(line: String, stopIds: Set<String>): Color = when {
        line !in knownLines -> RouteBranchStatus.INACTIVE.indicatorColor
        line in closedLines || stationClosures.any { it.affects(line, stopIds) } ||
            closedSections.any { (affectedLine, a, b) ->
                affectedLine == line && (a in stopIds || b in stopIds)
            } -> Color.Red
        line in notices -> RouteBranchStatus.LAST_LEFT_TERMINUS.indicatorColor
        else -> RouteBranchStatus.ACTIVE.indicatorColor
    }
}

private data class RailStationClosure(
    val stopIds: Set<String>,
    val reason: String,
    val line: String? = null,
    val mode: String? = null,
    val from: kotlin.time.Instant? = null,
    val until: kotlin.time.Instant? = null
) {
    fun affects(line: String, ids: Collection<String>): Boolean =
        (this.line == null || this.line == line) &&
            (mode == null || mode == railDisruptionMode(line)) &&
            stopIds.any(ids::contains)

    fun isActive(now: kotlin.time.Instant): Boolean =
        (from == null || now >= from) && (until == null || now < until)
}

private fun railDisruptionMode(line: String): String = when (Operator.valueOf(line).modeLabel) {
    "LU" -> "tube"
    "LO" -> "overground"
    "EL" -> "elizabeth-line"
    "DLR" -> "dlr"
    "Trams" -> "tram"
    else -> ""
}

private const val RAIL_DISRUPTION_MODES = "tube,overground,dlr,elizabeth-line,tram"
private val stationClosureRed = Color(0xFFD0182D)

private fun DrawScope.drawStationClosure(center: Offset, radius: Float) {
    drawCircle(Color.White, radius * 1.12F, center)
    drawCircle(stationClosureRed, radius, center)
    val d = radius * 0.37F
    val stroke = radius * 0.24F
    drawLine(Color.White, center + Offset(-d, -d), center + Offset(d, d), stroke, StrokeCap.Round)
    drawLine(Color.White, center + Offset(-d, d), center + Offset(d, -d), stroke, StrokeCap.Round)
}

private const val NON_SERVICE_HOURS = "Non-service Hours"
private val nightServiceIndicatorColor = Color(0xFF003688)

private fun railMapServiceLabel(night: Boolean, outsideHours: Boolean, disrupted: Boolean): String = when {
    outsideHours -> NON_SERVICE_HOURS
    night && disrupted -> "Night Tube · Disruption"
    disrupted -> "Disruption"
    night -> "Night Tube"
    else -> "Good service"
}

private fun JsonObject.text(key: String): String? = (get(key) as? JsonPrimitive)?.contentOrNull
private fun JsonObject.objects(key: String): List<JsonObject> = (get(key) as? JsonArray).orEmpty().filterIsInstance<JsonObject>()

private suspend fun railMapStatus(): RailMapStatus? {
    val response = getJSONResponse<JsonArray>(
        "https://api.tfl.gov.uk/Line/Mode/$RAIL_DISRUPTION_MODES/Status?detail=true"
    ) ?: return null
    return parseRailMapStatus(response)
}

private fun parseRailStationClosures(response: JsonArray): List<RailStationClosure> =
    response.filterIsInstance<JsonObject>().mapNotNull { point ->
        if (point.text("type") != "Closure") return@mapNotNull null
        val ids = setOfNotNull(point.text("atcoCode"), point.text("stationAtcoCode"))
        if (ids.isEmpty()) return@mapNotNull null
        RailStationClosure(
            ids,
            reason = point.text("description")?.trim().orEmpty(),
            mode = point.text("mode"),
            from = point.text("fromDate")?.let { runCatching { it.parseInstant() }.getOrNull() },
            until = point.text("toDate")?.let { runCatching { it.parseInstant() }.getOrNull() }
        )
    }

private fun parseRailMapStatus(response: JsonArray): RailMapStatus? {
    if (response.isEmpty()) return null
    val now = currentInstant()
    val knownLines = mutableSetOf<String>()
    val closedLines = mutableSetOf<String>()
    val scheduledClosedLines = mutableSetOf<String>()
    val closedSections = mutableSetOf<Triple<String, String, String>>()
    val stationClosures = mutableListOf<RailStationClosure>()
    val delayedSections = mutableSetOf<Triple<String, String, String>>()
    val notices = mutableMapOf<String, List<String>>()
    for (entry in response.filterIsInstance<JsonObject>()) {
        val line = entry.text("id") ?: continue
        val lineNotices = mutableListOf<String>()
        for (status in entry.objects("lineStatuses")) {
            val severity = status.text("statusSeverityDescription") ?: continue
            knownLines.add(line)
            if (severity == "Good Service" || severity == "No Issues") continue
            val validity = status.objects("validityPeriods").map { period ->
                val start = period.text("fromDate")?.let { runCatching { it.parseInstant() }.getOrNull() }
                val end = period.text("toDate")?.let { runCatching { it.parseInstant() }.getOrNull() }
                Triple(start, end, period.text("isNow") != "false")
            }
            // A planned closure can have isNow=false even while its published window is active.
            val active = validity.isEmpty() || validity.any { (start, end, isNow) ->
                (start == null || start <= now) && (end == null || now < end) &&
                    (isNow || (start != null && end != null))
            }
            // TfL uses severity 20 for the end of scheduled service, including some "No Service" entries.
            if (severity == "Service Closed" || status.text("statusSeverity") == "20") {
                if (active) scheduledClosedLines.add(line)
                continue
            }
            if (!active) continue
            val disruption = status["disruption"] as? JsonObject
            val message = status.text("reason") ?: disruption?.text("description") ?: severity
            message.trim().takeIf { it.isNotEmpty() }?.let(lineNotices::add)
            when (severity) {
                "Station Closure" -> {
                    val ids = disruption?.objects("affectedStops").orEmpty().flatMapTo(mutableSetOf()) { stop ->
                        listOfNotNull(stop.text("id"), stop.text("stationId"), stop.text("stationNaptan"))
                    }
                    if (ids.isNotEmpty()) stationClosures.add(RailStationClosure(ids, message.trim(), line = line))
                }
                "Closed", "Suspended", "Not Running" -> closedLines.add(line)
                "Part Suspended", "Part Closure", "Part Closed", "Planned Closure", "Minor Delays", "Severe Delays" -> {
                    val sections = if (severity.endsWith("Delays")) delayedSections else closedSections
                    for (route in disruption?.objects("affectedRoutes").orEmpty()) {
                        val ids = route.objects("routeSectionNaptanEntrySequence")
                            .sortedBy { it.text("ordinal")?.toIntOrNull() ?: Int.MAX_VALUE }
                            .map { (it["stopPoint"] as? JsonObject)?.text("id") }
                        for ((a, b) in ids.zipWithNext()) {
                            if (a != null && b != null && a != b) {
                                sections.add(Triple(line, minOf(a, b), maxOf(a, b)))
                            }
                        }
                    }
                }
            }
        }
        if (lineNotices.isNotEmpty()) notices[line] = lineNotices.distinct()
    }
    return RailMapStatus(knownLines, closedLines, scheduledClosedLines, closedSections, stationClosures, notices, delayedSections)
}

private fun fitScale(size: IntSize): Float = min(size.width / MAP_WIDTH, size.height / MAP_HEIGHT)
private fun centre(size: IntSize): Offset = Offset(size.width / 2F, size.height / 2F)
private val mapCentre = Offset(MAP_WIDTH / 2, MAP_HEIGHT / 2)
private val mapPanSaver = listSaver<Offset, Float>({ listOf(it.x, it.y) }, { Offset(it[0], it[1]) })

// The map switches at the network's overnight transition, in London local time.
// Individual branches still follow the Night service patterns in the map index.
private fun overnightServiceActive(): Boolean {
    val london = currentLocalDateTime()
    val minute = london.hour * 60 + london.minute
    return london.dayOfWeek in setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY) && minute in 30 until 345
}


private fun constrainPan(pan: Offset, size: IntSize, zoom: Float, bottomClearance: Float): Offset {
    val scale = fitScale(size) * zoom
    val x = ((MAP_WIDTH * scale - size.width) / 2).coerceAtLeast(0F)
    val verticalOverflow = (MAP_HEIGHT * scale - size.height) / 2F
    // The white canvas continues below the map, so its bottom edge can clear the status button.
    val minY = minOf(0F, -verticalOverflow - bottomClearance)
    val maxY = maxOf(0F, verticalOverflow)
    return Offset(pan.x.coerceIn(-x, x), pan.y.coerceIn(minY, maxY))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TubeMapInterface(
    instance: AppActiveContext, isOnPage: Boolean, fareOrigin: RailFareStation?,
    setFareOrigin: (RailFareStation) -> Unit
) {
    var index by remember { mutableStateOf<RailMapIndex?>(null) }
    var bundledStationInfo by remember { mutableStateOf<Map<String, RailStationInfo>>(emptyMap()) }
    var bundledNationalRailStations by remember { mutableStateOf(NationalRailMapStations()) }
    val catalogueBaseUrl = instance.londonCatalogueBaseUrl
    var publishedNationalRailStations by remember(catalogueBaseUrl) { mutableStateOf<NationalRailMapStations?>(null) }
    val nationalRailStations = remember(publishedNationalRailStations, bundledNationalRailStations) {
        publishedNationalRailStations?.let { published ->
            published.copy(boards = published.boards.mapValues { (code, board) ->
                board.withPayAsYouGoFallback(bundledNationalRailStations.boards[code])
            })
        } ?: bundledNationalRailStations
    }
    LaunchedEffect(Unit) {
        try {
            bundledNationalRailStations = withContext(Dispatchers.Default) {
                Json.decodeFromString<NationalRailMapStations>(
                    Res.readBytes("files/rail-map/national-rail-stations.json").decodeToString()
                )
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // The existing TfL station tabs can still be used.
        }
    }
    LaunchedEffect(Unit) {
        try {
            bundledStationInfo = withContext(Dispatchers.Default) {
                Json.decodeFromString(Res.readBytes("files/rail-map/station-info.json").decodeToString())
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // The downloaded catalogue can still provide the station details.
        }
    }
    var indexFailed by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<RailMapStatus?>(null) }
    var liveFailed by remember { mutableStateOf(false) }
    var appActive by remember { mutableStateOf(true) }
    RestartEffect { appActive = true }
    PauseEffect { appActive = false }
    LaunchedEffect(catalogueBaseUrl, isOnPage, appActive) {
        if (!isOnPage || !appActive || catalogueBaseUrl.isNullOrBlank()) return@LaunchedEffect
        val url = "${catalogueBaseUrl.trimEnd('/')}/national-rail-stations.json"
        while (true) {
            val stations = withTimeoutOrNull(15_000) {
                withContext(Dispatchers.Default) { getJSONResponse<NationalRailMapStations>(url) }
            }?.takeIf { it.boards.isNotEmpty() && it.stops.isNotEmpty() &&
                it.stops.values.all { codes -> codes.isNotEmpty() && codes.all(it.boards::containsKey) } }
            ensureActive()
            if (stations != null) publishedNationalRailStations = stations
            delay(if (stations == null) 300_000L else 3_600_000L)
        }
    }
    var night by remember { mutableStateOf(overnightServiceActive()) }
    var drawing by remember { mutableStateOf<RailMapDrawing?>(null) }
    var drawingStatus by remember { mutableStateOf<RailMapDrawingStatus?>(null) }
    val tileCache = remember { RailMapTileCache() }
    var rasterTiles by remember { mutableStateOf<List<RailMapTile>>(emptyList()) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var bottomClearance by remember { mutableStateOf(0F) }
    var zoom by rememberSaveable { mutableStateOf(0F) }
    val zoomScope = rememberCoroutineScope()
    var zoomAnimation by remember { mutableStateOf<Job?>(null) }
    var zoomTarget by remember { mutableStateOf(0F) }
    LaunchedEffect(isOnPage) {
        if (!isOnPage) zoomAnimation?.cancel()
    }
    var pan by rememberSaveable(stateSaver = mapPanSaver) { mutableStateOf(Offset.Zero) }
    var station by remember { mutableStateOf<RailMapStation?>(null) }
    var lastSelectedLine by rememberSaveable { mutableStateOf<String?>(null) }
    val fareStopIds = remember(instance) {
        Registry.getInstance(instance).getRouteList().values.flatMapTo(mutableSetOf()) { route ->
            val operator = route.co.firstOrNull()
            if (operator != null && operator.isRail && operator != Operator.TRAM) route.stops[operator].orEmpty() else emptyList()
        }
    }
    val originId = fareOrigin?.id
    val startingStation = index?.stations?.firstOrNull { originId in it.lookupIds }
    fun startFareAt(id: String) {
        val name = Registry.getInstance(instance).getStopById(id)?.name?.en ?: id
        setFareOrigin(RailFareStation(id, name))
    }
    val location = rememberRailMapLocation(instance, isOnPage && appActive)
    var located by rememberSaveable { mutableStateOf(false) }
    val nearest = remember(index, location, instance) {
        location?.let { position ->
            val stops = Registry.getInstance(instance).getStopList()
            index?.stations.orEmpty().mapNotNull { item ->
                item.lookupIds.mapNotNull { stops[it]?.location?.distance(position) }.minOrNull()
                    ?.let { item to it }
            }.minByOrNull { it.second }?.first
        }
    }
    var showStation by remember { mutableStateOf(false) }
    val mapPreferences by Shared.railMapPreferences.collectAsStateMultiplatform()
    var showSearch by rememberSaveable { mutableStateOf(false) }
    var searchedStationId by rememberSaveable { mutableStateOf<String?>(null) }
    val searchEntries = remember(index, instance, nationalRailStations) {
        val mapIndex = index ?: return@remember emptyList()
        val stops = Registry.getInstance(instance).getStopList()
        val linesByStop = mapIndex.edges.flatMap { listOf(it.a to it.line, it.b to it.line) }
            .groupBy({ it.first }, { it.second })
        mapIndex.stations.mapNotNull { mappedStation ->
            val boards = nationalRailStations.at(mappedStation.ids)
            val names = (mappedStation.lookupIds.mapNotNull { stops[it]?.name?.en } + boards.map { it.name })
                .distinct()
            val name = names.firstOrNull() ?: return@mapNotNull null
            val id = mappedStation.ids.sorted().joinToString("|")
            val detail = mappedStation.ids.flatMap { linesByStop[it].orEmpty() }.distinct()
                .map { Operator.valueOf(it).displayName }.joinToString(" · ").ifEmpty { null }
            RailStationSearchEntry(id, name, detail, names.drop(1) + boards.map { it.crs }, mappedStation)
        }.distinctBy { it.id }
    }
    val searchedStation = remember(searchEntries, searchedStationId) {
        searchEntries.firstOrNull { it.id == searchedStationId }?.station
    }
    var hovering by remember { mutableStateOf(false) }
    var showNotices by remember { mutableStateOf(false) }
    var noticeLine by remember { mutableStateOf<String?>(null) }
    var noticeOutsideHours by remember { mutableStateOf(false) }
    val preview = painterResource(Res.drawable.london_rail_map_preview)
    val context = LocalPlatformContext.current
    var centralPreview by remember(context) { mutableStateOf<Painter?>(null) }

    LaunchedEffect(context, isOnPage) {
        if (!isOnPage || centralPreview != null) return@LaunchedEffect
        val bytes = withContext(Dispatchers.Default) { Res.readBytes("drawable/london_rail_map_central.png") }
        val request = ImageRequest.Builder(context)
            .data(bytes)
            .size(CoilSize.ORIGINAL)
            .memoryCacheKey("london-rail-map-central")
            .build()
        when (val result = SingletonImageLoader.get(context).execute(request)) {
            is SuccessResult -> centralPreview = result.image.asPainter(context)
            is ErrorResult -> result.throwable.printStackTrace()
        }
    }

    val tapRadius = with(LocalDensity.current) { 26.dp.toPx() }
    val markerTargets = remember(index) {
        index?.stations.orEmpty().flatMap { station ->
            station.targets.chunked(2).map { (x, y) -> Offset(x, y) - viewBoxOrigin to station } +
                listOf(station.position to station, station.markerPosition to station)
        }.groupBy({ it.first }, { it.second }).map { (point, stations) ->
            // A named interchange can reuse the same hit target across station records.
            point to stations.minBy { (it.position - point).getDistanceSquared() }
        }
    }
    val hitTargets = remember(index) {
        val stations = index?.stations.orEmpty()
        val byStop = stations.flatMap { station -> station.ids.map { it to station } }.groupBy({ it.first }, { it.second })
        index?.labels.orEmpty().flatMap { label ->
            val candidates = label.stops.flatMap { byStop[it].orEmpty() }.distinct()
            label.targets.chunked(2).mapNotNull { coordinates ->
                if (coordinates.size != 2) return@mapNotNull null
                val point = Offset(coordinates[0], coordinates[1]) - viewBoxOrigin
                candidates.minByOrNull { (it.position - point).getDistanceSquared() }?.let { point to it }
            }
        }
    }
    val markerRadius = if (isOnPage && (nearest != null || startingStation != null)) {
        rememberRailStationPulseRadius()
    } else null

    val delayPulse = if (isOnPage && !drawingStatus?.delayedSections.isNullOrEmpty()) {
        rememberInfiniteTransition(label = "Delay glow").animateFloat(
            initialValue = 0.35F,
            targetValue = 1F,
            animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Reverse),
            label = "Delay glow strength"
        )
    } else null

    LaunchedEffect(isOnPage) {
        if (!isOnPage || index != null) return@LaunchedEffect
        try {
            index = withContext(Dispatchers.Default) {
                Json.decodeFromString<RailMapIndex>(Res.readBytes("files/rail-map/index.json").decodeToString())
                    .withAccessAreaAliases(fareStopIds)
            }
            indexFailed = false
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            indexFailed = true
            error.printStackTrace()
        }
    }

    LaunchedEffect(isOnPage) {
        if (!isOnPage || drawing != null) return@LaunchedEffect
        try {
            drawing = withContext(Dispatchers.Default) {
                RailMapDrawing(Res.readBytes("files/rail-map/geometry.json"))
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            error.printStackTrace()
        }
    }

    LaunchedEffect(isOnPage, drawing) {
        val map = drawing ?: return@LaunchedEffect
        if (!isOnPage) return@LaunchedEffect
        snapshotFlow { RailMapViewport(viewport, pan, zoom) to drawingStatus }.conflate().collect {
            val attempted = mutableSetOf<RailMapTileKey>()
            while (true) {
                val view = RailMapViewport(viewport, pan, zoom)
                if (view.scale <= 0F) break
                val visible = view.bounds()
                if (visible.isEmpty) break
                val status = drawingStatus
                val scale = railMapTileScale(view.scale, visible)
                val visibleKeys = railMapTiles(visible, mapBounds, scale).toSet()
                tileCache.touch(visibleKeys)

                val center = visible.center
                fun distance(tile: RailMapTileKey): Int {
                    val offset = tile.bounds.center - center
                    return offset.x * offset.x + offset.y * offset.y
                }
                fun pending(tiles: Iterable<RailMapTileKey>) = tiles.asSequence()
                    .filter { it !in attempted && !tileCache.contains(it, status) }
                    .minByOrNull(::distance)

                val nearby = visible.inflate((160F / view.scale).toInt()).intersect(mapBounds)
                val next = pending(visibleKeys)
                    ?: pending(railMapTiles(nearby, mapBounds, scale))
                    ?: break
                attempted.add(next)
                try {
                    val tile = withContext(Dispatchers.Default) { map.rasterize(next, status) }
                    val current = RailMapViewport(viewport, pan, zoom)
                    if (status === drawingStatus && current.scale > 0F) {
                        val currentBounds = current.bounds()
                        if (!currentBounds.isEmpty) {
                            val currentScale = railMapTileScale(current.scale, currentBounds)
                            val keep = railMapTiles(currentBounds, mapBounds, currentScale).toSet()
                            rasterTiles = tileCache.store(tile, keep)
                        }
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    error.printStackTrace()
                }
                // Let platforms with one application thread process input between tiles.
                delay(1)
            }
        }
    }

    LaunchedEffect(isOnPage, appActive) {
        if (!isOnPage || !appActive) return@LaunchedEffect
        var retryDelay = 5_000L
        while (true) {
            val current = withTimeoutOrNull(15_000) { railMapStatus() }
            ensureActive()
            liveFailed = current == null
            if (current == null) {
                delay(retryDelay)
                retryDelay = (retryDelay * 2).coerceAtMost(60_000L)
            } else {
                status = current
                retryDelay = 5_000L
                delay(60_000)
            }
        }
    }

    var bundledTopology by remember { mutableStateOf<Map<String, RailAccessTopology>>(emptyMap()) }
    var bundledBadgeLevels by remember { mutableStateOf<Map<String, Map<String, String>>>(emptyMap()) }
    var publishedAccess by remember(catalogueBaseUrl) { mutableStateOf<RailMapAccessSnapshot?>(null) }
    val accessTopology = publishedAccess?.topology ?: bundledTopology
    val badgeLevels = remember(bundledBadgeLevels, publishedAccess) {
        val levels = publishedAccess?.badgeLevels.orEmpty()
        bundledBadgeLevels + levels.mapValues { (stop, values) -> bundledBadgeLevels[stop].orEmpty() + values }
    }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.Default) {
            try {
                bundledTopology = Json.decodeFromString(
                    Res.readBytes("files/rail-map/access-topology.json").decodeToString()
                )
                bundledBadgeLevels = Json.decodeFromString(
                    Res.readBytes("files/rail-map/access-levels.json").decodeToString()
                )
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // The drawing contains a bundled marker for each station.
            }
        }
    }
    val accessCache = remember(catalogueBaseUrl) {
        catalogueBaseUrl?.trimEnd('/')?.let { "rail-map-access-v1-${it.hashCode()}.json" }
    }
    LaunchedEffect(catalogueBaseUrl, isOnPage, appActive) {
        if (!isOnPage || !appActive || catalogueBaseUrl.isNullOrBlank() || accessCache == null) return@LaunchedEffect
        if (publishedAccess == null) {
            try {
                val cached = withContext(Dispatchers.Default) {
                    JsonIgnoreUnknownKeys.decodeFromString<RailMapAccessSnapshot>(instance.readTextFile(accessCache).string())
                }
                if (cached.isUsable()) publishedAccess = cached
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // Keep the bundled version if the cache is missing or invalid.
            }
        }
        while (true) {
            val latest = withTimeoutOrNull(15_000) {
                getJSONResponse<RailMapAccessSnapshot>("${catalogueBaseUrl.trimEnd('/')}/$RAIL_MAP_ACCESS_FILE")
            }?.takeIf { it.isUsable() }
            ensureActive()
            if (latest != null && latest != publishedAccess) {
                publishedAccess = latest
                try {
                    instance.writeTextFile(accessCache, Json, RailMapAccessSnapshot.serializer()) { latest }
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    // The downloaded snapshot is still available for this session.
                }
            }
            delay(if (latest == null) 300_000L else 3_600_000L)
        }
    }
    var pointClosures by remember { mutableStateOf(emptyList<RailStationClosure>()) }
    var accessNotices by remember { mutableStateOf(emptyList<RailAccessNotice>()) }
    var liftOutages by remember { mutableStateOf(emptyList<RailLiftOutage>()) }
    var accessLiveFailed by remember { mutableStateOf(false) }
    LaunchedEffect(isOnPage, appActive) {
        if (!isOnPage || !appActive) return@LaunchedEffect
        var latestClosures = pointClosures
        var latestNotices = accessNotices
        while (true) {
            val (points, lifts) = coroutineScope {
                val points = async {
                    withTimeoutOrNull(15_000) {
                        getJSONResponse<JsonArray>(
                            "https://api.tfl.gov.uk/StopPoint/Mode/$RAIL_DISRUPTION_MODES/Disruption?includeRouteBlockedStops=false"
                        )
                    }
                }
                val lifts = async {
                    withTimeoutOrNull(15_000) {
                        getJSONResponse<JsonArray>("https://api.tfl.gov.uk/Disruptions/Lifts/v2/")
                    }
                }
                points.await() to lifts.await()
            }
            ensureActive()
            if (points != null) {
                latestClosures = parseRailStationClosures(points)
                latestNotices = parseRailAccessNotices(points)
            }
            if (lifts != null) liftOutages = parseRailLiftOutages(lifts)
            val now = currentInstant()
            pointClosures = latestClosures.filter { it.isActive(now) }
            accessNotices = latestNotices.filter { it.activeAt(now) }
            accessLiveFailed = lifts == null || points == null
            delay(if (accessLiveFailed) 15_000 else 60_000)
        }
    }

    LaunchedEffect(nearest) {
        if (nearest != null && !located) {
            located = true
            if (fareOrigin == null) nearest.lookupIds.firstOrNull(fareStopIds::contains)?.let(::startFareAt)
        }
    }
    LaunchedEffect(isOnPage) {
        while (isOnPage) {
            night = overnightServiceActive()
            delay(15_000)
        }
    }

    val currentMarkerTargets by rememberUpdatedState(markerTargets)
    val currentHitTargets by rememberUpdatedState(hitTargets)

    fun stationAt(tap: Offset): RailMapStation? {
        val scale = fitScale(viewport) * zoom
        if (scale <= 0F) return null
        val point = (tap - centre(viewport) - pan) / scale + mapCentre
        val nearestMarker = currentMarkerTargets.minByOrNull { (it.first - point).getDistanceSquared() }
        val radius = min(56F, tapRadius / scale)
        val markerDistance = nearestMarker?.let { (it.first - point).getDistance() } ?: Float.POSITIVE_INFINITY
        if (markerDistance <= min(9F, radius)) return nearestMarker?.second
        val label = currentHitTargets.minByOrNull { (it.first - point).getDistanceSquared() }
        if (label != null && (label.first - point).getDistance() < min(markerDistance, radius)) return label.second
        return nearestMarker?.second?.takeIf { markerDistance <= radius }
    }

    fun zoomAt(
        tap: Offset,
        next: Float,
        movement: Offset = Offset.Zero,
        fromZoom: Float = zoom,
        fromPan: Offset = pan
    ) {
        if (fromZoom == 0F) return
        val anchor = tap - centre(viewport)
        pan = constrainPan(anchor + (fromPan - anchor) * (next / fromZoom) + movement, viewport, next, bottomClearance)
        zoom = next
    }

    fun animateZoomAt(tap: Offset, next: Float) {
        if (zoom == 0F || (zoomAnimation?.isActive == true && zoomTarget == next)) return
        zoomAnimation?.cancel()
        zoomTarget = next
        val fromZoom = zoom
        val fromPan = pan
        zoomAnimation = zoomScope.launch {
            animate(fromZoom, next, animationSpec = tween(220, easing = LinearOutSlowInEasing)) { value, _ ->
                zoomAt(tap, value, fromZoom = fromZoom, fromPan = fromPan)
            }
        }
    }

    val nightEdges = remember(index) { index?.edges.orEmpty().filter { it.night } }
    val nightLines = remember(nightEdges) { nightEdges.mapTo(mutableSetOf()) { it.line } }
    val mappedLines = remember(index) { index?.edges.orEmpty().mapTo(mutableSetOf()) { it.line } }
    val scheduledClosedLines = status?.scheduledClosedLines.orEmpty()
    val linesOutsideHours = remember(mappedLines, scheduledClosedLines, nightLines, night) {
        if (night) scheduledClosedLines + (mappedLines - nightLines) else scheduledClosedLines
    }
    val allOutsideHours = (mappedLines.ifEmpty { status?.knownLines.orEmpty() }).let { lines ->
        lines.isNotEmpty() && linesOutsideHours.containsAll(lines)
    }
    val activeNotices = status?.notices.orEmpty()
    val runningNightLines = remember(night, nightEdges, linesOutsideHours, status) {
        if (!night) emptySet() else nightEdges.asSequence()
            .filter { it.line !in linesOutsideHours && status?.isDisruptionClosure(it) != true }
            .map { it.line }.toSet()
    }
    val hasNightService = runningNightLines.isNotEmpty()
    val outOfHoursEdges = remember(index, linesOutsideHours, night) {
        index?.edges.orEmpty().filterTo(mutableSetOf()) { it.line in linesOutsideHours || (night && !it.night) }
    }
    val disruptedEdges = remember(index, status, outOfHoursEdges) {
        index?.edges.orEmpty().filterTo(mutableSetOf()) { it !in outOfHoursEdges && status?.isDisruptionClosure(it) == true }
    }
    val stationClosures = remember(status?.stationClosures, pointClosures) {
        (status?.stationClosures.orEmpty() + pointClosures).distinct()
    }
    val stationTracksByStop = remember(index) {
        index?.edges.orEmpty().flatMap { edge -> listOf(edge.a to edge.line, edge.b to edge.line) }
            .groupBy({ it.first }, { it.second }).mapValues { (_, lines) -> lines.toSet() }
    }
    val closedStops = remember(index, stationTracksByStop, stationClosures) {
        val accessAreas = index?.stations.orEmpty().flatMap { station ->
            station.ids.map { it to station.accessAreaIds }
        }.groupBy({ it.first }, { it.second })
        stationTracksByStop.flatMap { (id, lines) ->
            val lookupIds = setOf(id) + accessAreas[id].orEmpty().flatten()
            lines.filter { line -> stationClosures.any { it.affects(line, lookupIds) } }.map { it to id }
        }.toSet()
    }
    val closureSymbols = remember(index) {
        val symbols = index?.stations.orEmpty().groupBy { it.markerPosition }.values
        // Parallel tracks can draw one set of station ticks without an explicit capsule centre.
        // Their records share stop IDs and tap targets, and the adjacent tracks are five map units apart.
        val sharedTicks = symbols.mapNotNull { it.singleOrNull() }
            .filter { it.markerCenter.isEmpty() && it.targets.isNotEmpty() }
            .groupBy { it.ids.toSet() to it.targets }
            .values.filter { ticks ->
                ticks.size > 1 && ticks.all { tick ->
                    ticks.any { other -> other != tick && (other.position - tick.position).getDistance() <= 6F } &&
                        ticks.all { other -> (other.position - tick.position).getDistance() <= 10.5F }
                }
            }
        val mergedTicks = sharedTicks.flatten().toSet()
        symbols.filterNot { it.singleOrNull() in mergedTicks } + sharedTicks
    }
    val closureMarkers = remember(closureSymbols, stationTracksByStop, closedStops) {
        closureSymbols.mapNotNull { stations ->
            val tracks = stations.flatMap { station ->
                station.ids.flatMap { id -> stationTracksByStop[id].orEmpty().map { it to id } }
            }
            if (tracks.isEmpty() || !tracks.all(closedStops::contains)) return@mapNotNull null
            val positions = stations.map { it.markerPosition }.distinct()
            positions.reduce { a, b -> a + b } / positions.size.toFloat()
        }
    }
    val delayedSections = status?.delayedSections.orEmpty()
    val delayed = remember(index, delayedSections) {
        index?.edges.orEmpty().filterTo(mutableSetOf()) { Triple(it.line, it.a, it.b) in delayedSections }
    }
    var accessWarnings by remember { mutableStateOf(RailAccessWarnings()) }
    LaunchedEffect(accessTopology, liftOutages, accessNotices, stationTracksByStop) {
        accessWarnings = withContext(Dispatchers.Default) {
            val services = stationTracksByStop.flatMap { (stop, lines) ->
                lines.map { RailAccessService(stop, it) }
            }.toSet()
            railAccessWarnings(accessTopology, liftOutages, accessNotices, services, ::railDisruptionMode)
        }
    }
    val accessLevels = remember(accessWarnings) { accessWarnings.byService.mapValues { it.value.level } }
    LaunchedEffect(isOnPage, index, outOfHoursEdges, disruptedEdges, closedStops, delayed, accessLevels, badgeLevels) {
        if (!isOnPage) return@LaunchedEffect
        val mapIndex = index ?: return@LaunchedEffect
        try {
            drawingStatus = withContext(Dispatchers.Default) {
                railMapDrawingStatus(mapIndex, outOfHoursEdges, disruptedEdges, closedStops, delayed, accessLevels, badgeLevels)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            error.printStackTrace()
        }
    }

    Column(Modifier.fillMaxSize()) {
        if (indexFailed) {
            Text("Station map data unavailable", Modifier.padding(12.dp))
        }
        Box(
            Modifier.weight(1F).fillMaxWidth().background(Color.White).clipToBounds()
                .onSizeChanged { size ->
                    zoomAnimation?.cancel()
                    viewport = size
                    if (size.width > 0 && size.height > 0) {
                        if (zoom == 0F) {
                            val scale = maxOf(size.width / CENTRAL_LONDON_WIDTH, size.height / CENTRAL_LONDON_HEIGHT)
                            zoom = scale / fitScale(size)
                            pan = (mapCentre - centralLondon) * scale
                        }
                        pan = constrainPan(pan, size, zoom, bottomClearance)
                    }
                }
                .pointerHoverIcon(if (hovering) PointerIcon.Hand else PointerIcon.Default)
                .pointerInput(index) {
                    awaitEachGesture {
                        while (true) {
                            val event = awaitPointerEvent()
                            val pointer = event.changes.firstOrNull { it.type == PointerType.Mouse } ?: continue
                            when (event.type) {
                                PointerEventType.Move -> hovering = stationAt(pointer.position) != null
                                PointerEventType.Exit -> hovering = false
                                PointerEventType.Scroll -> {
                                    if (pointer.scrollDelta.y == 0F) continue
                                    val factor = if (pointer.scrollDelta.y < 0) 1.2F else 1F / 1.2F
                                    val baseZoom = if (zoomAnimation?.isActive == true) zoomTarget else zoom
                                    animateZoomAt(pointer.position, (baseZoom * factor).coerceIn(1F, 15F))
                                    pointer.consume()
                                }
                            }
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectTransformGestures { location, movement, factor, _ ->
                        zoomAnimation?.cancel()
                        zoomAt(location, (zoom * factor).coerceIn(1F, 15F), movement)
                    }
                }
                .pointerInput(index) {
                    detectTapGestures(
                        onDoubleTap = { tap ->
                            animateZoomAt(tap, if (zoom >= 12F) 1F else (zoom * 2F).coerceAtMost(15F))
                        },
                        onTap = { tap ->
                            stationAt(tap)?.let { selected ->
                                searchedStationId = null
                                station = selected
                                showStation = true
                            }
                        },
                        onLongPress = { tap ->
                            stationAt(tap)?.lookupIds?.firstOrNull(fareStopIds::contains)?.let(::startFareAt)
                        }
                    )
                }
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val scale = fitScale(viewport) * zoom
                if (scale <= 0F) return@Canvas
                val origin = centre(viewport) + pan - mapCentre * scale
                withTransform({
                    translate(origin.x, origin.y)
                    scale(scale, scale, Offset.Zero)
                }) {
                    with(preview) { draw(Size(MAP_WIDTH, MAP_HEIGHT)) }
                    centralPreview?.let { drawMapRegion(it, centralPreviewBounds) }
                    val visible = RailMapViewport(viewport, pan, zoom).bounds()
                    val status = drawingStatus
                    // Previously rendered tiles remain visible until their replacements arrive.
                    for (tile in rasterTiles) {
                        if (tile.status !== status && tile.key.bounds.overlaps(visible)) tile.draw(this, delayPulse?.value ?: 1F)
                    }
                    for (tile in rasterTiles) {
                        if (tile.status === status && tile.key.bounds.overlaps(visible)) tile.draw(this, delayPulse?.value ?: 1F)
                    }
                    fun marker(item: RailMapStation, color: Color) {
                        val radius = (markerRadius?.value ?: 36F).dp.toPx() / scale
                        drawCircle(color.copy(alpha = RAIL_PULSE_FILL_ALPHA), radius = radius, center = item.markerPosition)
                        drawCircle(color, radius = radius, center = item.markerPosition, style = Stroke(RAIL_PULSE_STROKE.dp.toPx() / scale))
                    }
                    nearest?.takeUnless { it == startingStation }?.let { marker(it, nearestRailStationColor) }
                    startingStation?.let { marker(it, startingRailStationColor) }
                    searchedStation?.takeUnless { it == startingStation || it == nearest }
                        ?.let { marker(it, Color(0xFF8242C1)) }
                    for (position in closureMarkers) drawStationClosure(position, radius = 8F)
                }
            }
            Row(
                modifier = Modifier.align(Alignment.BottomEnd)
                    .onSizeChanged { size ->
                        bottomClearance = size.height.toFloat()
                        if (viewport.width > 0 && viewport.height > 0) {
                            pan = constrainPan(pan, viewport, zoom, bottomClearance)
                        }
                    }
                    .padding(10.dp).height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (searchEntries.isNotEmpty()) {
                    TubeMapIconButton("Search stations", PlatformIcons.Outlined.Search) { showSearch = true }
                }
                TubeMapIconButton("Upcoming disruptions", PlatformIcons.Outlined.CalendarClock) {
                    instance.startActivity(AppIntent(instance, AppScreen.RAIL_UPCOMING))
                }
                PlatformFloatingActionButton(
                    onClick = { noticeLine = null; noticeOutsideHours = false; showNotices = true }
                ) {
                    Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column {
                            Text("Service status", style = MaterialTheme.typography.titleMedium)
                            Text(when {
                                liveFailed && status == null && !hasNightService -> "Status unavailable"
                                status == null && !hasNightService -> "Updating"
                                else -> railMapServiceLabel(hasNightService, allOutsideHours, activeNotices.isNotEmpty())
                            })
                        }
                        val colours = activeNotices.keys.takeUnless { allOutsideHours }.orEmpty().mapNotNull { id ->
                            Operator.valueOf(id).takeIf { it.isRail }?.let { Color(it.color) }
                        }
                        if (colours.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            for (pair in colours.take(8).chunked(2)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    pair.forEach { Box(Modifier.size(9.dp).clip(CircleShape).background(it)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (isOnPage && showSearch) {
        RailStationSearchDialog(searchEntries, mapPreferences.recentTubeStations, "Station name", dismiss = { showSearch = false }) { result ->
            Registry.getInstance(instance).updateRailMapPreferences(instance) { current ->
                current.copy(recentTubeStations = current.recentTubeStations.withRecentRailStation(result.id))
            }
            showSearch = false
            searchedStationId = result.id
            zoomAnimation?.cancel()
            val fit = fitScale(viewport)
            if (fit > 0F) {
                val fromZoom = zoom
                val fromPan = pan
                val targetZoom = maxOf(zoom, maxOf(viewport.width / CENTRAL_LONDON_WIDTH, viewport.height / CENTRAL_LONDON_HEIGHT) / fit)
                    .coerceAtMost(15F)
                val targetPan = (mapCentre - result.station.markerPosition) * (fit * targetZoom)
                zoomTarget = targetZoom
                zoomAnimation = zoomScope.launch {
                    animate(0F, 1F, animationSpec = tween(350, easing = LinearOutSlowInEasing)) { fraction, _ ->
                        zoom = fromZoom + (targetZoom - fromZoom) * fraction
                        pan = constrainPan(fromPan + (targetPan - fromPan) * fraction, viewport, zoom, bottomClearance)
                    }
                }
            }
        }
    }
    val railFareCache = remember { RailFareCache() }
    val stationDataCache = remember(instance.londonCatalogueBaseUrl) {
        RailStationDataCache(instance.londonCatalogueBaseUrl)
    }
    station?.takeIf { showStation && isOnPage }?.let { selected ->
        val isPaddingtonMain = selected.ids.any(paddingtonMainStopIds::contains)
        val isPaddingtonNorth = PADDINGTON_HAMMERSMITH_CITY in selected.ids
        val heathrowStopIds = remember(selected) {
            heathrowTerminalStopGroups.firstOrNull { group -> selected.ids.any(group::contains) }
        }
        val popupStation = remember(selected, index, heathrowStopIds) {
            when {
                isPaddingtonMain -> index?.stations?.firstOrNull { it.ids.containsAll(paddingtonMainStopIds) } ?: selected
                heathrowStopIds != null -> selected.copy(ids = heathrowStopIds.toList())
                else -> selected
            }
        }
        val nearbyIds = remember(selected, index, heathrowStopIds) {
            when {
                isPaddingtonNorth -> setOf(PADDINGTON_HAMMERSMITH_CITY)
                isPaddingtonMain -> paddingtonMainStopIds
                heathrowStopIds != null -> heathrowStopIds
                else -> index?.stations.orEmpty().filter { (it.position - selected.position).getDistance() <= 11F }
                    .flatMapTo(selected.lookupIds.toMutableSet()) { it.lookupIds }
            }
        }
        RailMapStationSheet(
            instance, popupStation, nearbyIds, status,
            when {
                isPaddingtonMain -> originId in paddingtonMainStopIds
                heathrowStopIds != null -> originId in heathrowStopIds
                else -> startingStation == selected
            },
            stationClosures = stationClosures,
            accessWarnings = accessWarnings,
            accessLiveFailed = accessLiveFailed,
            night = night,
            stationNightLines = remember(nearbyIds, nightEdges) {
                nightEdges.asSequence().filter { it.a in nearbyIds || it.b in nearbyIds }.map { it.line }.toSet()
            },
            bundledStationInfo = bundledStationInfo,
            nationalRailBoards = remember(popupStation.ids, nationalRailStations) {
                nationalRailStations.at(popupStation.ids)
            },
            fareOrigin = fareOrigin,
            fareStopIds = fareStopIds,
            railFareCache = railFareCache,
            stationDataCache = stationDataCache,
            liveFailed = liveFailed,
            appActive = appActive,
            lastSelectedLine = lastSelectedLine,
            onLineSelected = { lastSelectedLine = it },
            setStarting = setFareOrigin,
            openStatus = { line, outsideHours ->
                showStation = false
                noticeLine = line
                noticeOutsideHours = outsideHours
                showNotices = true
            },
            dismiss = { showStation = false }
        )
    }
    if (showNotices) {
        val lineFilter: (String) -> Boolean = { noticeLine == null || it == noticeLine }
        val notices = status?.notices.orEmpty().filterKeys(lineFilter)
        val outsideHours = linesOutsideHours.filter(lineFilter).sortedBy { Operator.valueOf(it).ordinal }
        val showNightService = hasNightService && !allOutsideHours && !noticeOutsideHours &&
            (noticeLine == null || noticeLine in runningNightLines)
        PlatformModalBottomSheet(onDismissRequest = { showNotices = false }, sheetState = rememberPlatformModalBottomSheetState()) {
            LazyColumn(Modifier.fillMaxWidth()) {
                item {
                    StationSheetHeading("Service status")
                    if (noticeLine == null) {
                        TextButton(onClick = {
                            showNotices = false
                            instance.startActivity(AppIntent(instance, AppScreen.RAIL_UPCOMING))
                        }, modifier = Modifier.padding(horizontal = 8.dp)) { Text("Upcoming") }
                    }
                    if (liveFailed && status != null) {
                        Text("Showing last known status", Modifier.padding(16.dp))
                    } else if (liveFailed && (showNightService || outsideHours.isNotEmpty() || noticeOutsideHours)) {
                        Text("Live status unavailable", Modifier.padding(16.dp))
                    }
                    if (showNightService) {
                        Text("Night Tube", Modifier.padding(16.dp))
                    }
                    if (outsideHours.isNotEmpty() || noticeOutsideHours) {
                        val names = outsideHours.joinToString(", ") { Operator.valueOf(it).displayName }
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(NON_SERVICE_HOURS, fontWeight = FontWeight.Bold)
                            if (names.isNotEmpty()) Text(names)
                            if (noticeOutsideHours && names.isEmpty()) Text("No overnight service at this station")
                        }
                    }
                    if (outsideHours.isEmpty() && !noticeOutsideHours && !showNightService && notices.isEmpty()) {
                        Text(
                            when {
                                status != null -> "Good service"
                                liveFailed -> "Status unavailable"
                                else -> "Updating"
                            },
                            Modifier.padding(16.dp)
                        )
                    }
                }
                if (notices.isNotEmpty()) {
                    item { Text("Disruption", Modifier.padding(16.dp), fontWeight = FontWeight.Bold) }
                    items(notices.entries.toList()) { (line, messages) -> RailMapNotice(line, messages) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TubeMapIconButton(label: String, icon: Painter, onClick: () -> Unit) {
    // Keep the tooltip's popup anchor out of the row's spaced children.
    Box(Modifier.width(56.dp).fillMaxHeight()) {
        PlatformFloatingActionButton(
            onClick = onClick,
            modifier = Modifier.fillMaxSize().plainTooltip(label)
        ) {
            PlatformIcon(icon, contentDescription = label)
        }
    }
}

@Composable
private fun RailMapNotice(line: String, messages: List<String>) {
    val operator = Operator.valueOf(line).takeIf { it.isRail }
    val background = operator?.let { Color(it.color) } ?: stationHeaderColor
    Text(
        operator?.displayName ?: line,
        Modifier.fillMaxWidth().background(background).padding(horizontal = 16.dp, vertical = 8.dp),
        color = Color.White.withRailContrast(background),
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.titleLarge
    )
    for (message in messages) Text(message, Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
}

private val stationHeaderColor = Color(0xFF001F50)
private val stationDestinationBrackets = Regex("""\([^()]*\)|\[[^\[\]]*\]""")
private val stationDestinationSpacing = Regex("""\s+""")

internal fun String.stationDestinationHeading(): String = replace(stationDestinationBrackets, " ")
    .replace(londonRailViaSuffix, "")
    .replace(stationDestinationSpacing, " ")
    .trim()

internal data class RailMapDepartureDirection(
    val entries: List<RouteSearchResultEntry>,
    val heading: String,
    val variants: List<RouteSearchResultEntry>
)

private fun railMapDepartureDirections(
    co: Operator,
    routes: List<RouteSearchResultEntry>,
    lineRoutes: List<Route>
): List<RailMapDepartureDirection> {
    val crowded = lineRoutes.groupBy { it.idBound(co).substringBefore(':') }
        .values.any { variants -> variants.map { it.stops[co]?.lastOrNull() }.distinct().size > 2 }
    return routes.groupBy { entry ->
        val route = entry.route!!
        if (crowded) route.idBound(co).substringBefore(':')
        else route.londonRailGroup(co) ?: route.idBound(co)
    }.values.map { variants ->
        val entries = variants.groupBy { entry ->
            val route = entry.route!!
            entry.stopInfo!!.stopId to (route.londonRailGroup(co) ?: route.idBound(co))
        }.values.map { branches ->
            branches.maxBy { entry ->
                val points = entry.route!!.stops.getValue(co)
                points.size - points.indexOf(entry.stopInfo!!.stopId)
            }
        }
        val destinations = variants.mapNotNull { branch ->
            val points = branch.route!!.stops.getValue(co)
            branch.route!!.dest.en.takeIf { branch.stopInfo!!.stopId != points.lastOrNull() }
        }.map { it.stationDestinationHeading() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .sorted()
        val heading = if (destinations.isEmpty()) {
            val destination = entries.first().route!!.dest.en
            destination.stationDestinationHeading().ifBlank { destination }
        } else {
            "To ${destinations.joinToString(" / ")}"
        }
        RailMapDepartureDirection(entries, heading, variants)
    }.sortedBy { it.heading }
}

@Composable
internal fun StationSheetHeading(title: String, station: Boolean = false) {
    PlatformText(
        modifier = Modifier.fillMaxWidth().background(stationHeaderColor).padding(5.dp),
        text = title,
        color = Color.White,
        fontSize = if (station) 22.sp else 25.sp,
        textAlign = TextAlign.Center
    )
}

@Composable
internal fun NationalRailGeoStationSheet(
    instance: AppActiveContext,
    board: NationalRailMapStation,
    active: Boolean,
    fareOrigin: RailFareStation?,
    setStarting: (RailFareStation) -> Unit,
    dismiss: () -> Unit
) {
    val station = remember(board.crs) { RailMapStation(0F, 0F, emptyList()) }
    val stationDataCache = remember(instance.londonCatalogueBaseUrl) {
        RailStationDataCache(instance.londonCatalogueBaseUrl)
    }
    RailMapStationSheet(
        instance = instance,
        station = station,
        ids = emptySet(),
        status = null,
        isStarting = false,
        night = false,
        stationNightLines = emptySet(),
        bundledStationInfo = emptyMap(),
        nationalRailBoards = listOf(board),
        fareOrigin = fareOrigin,
        fareStopIds = emptySet(),
        railFareCache = remember { RailFareCache() },
        stationDataCache = stationDataCache,
        liveFailed = false,
        appActive = active,
        lastSelectedLine = NATIONAL_RAIL_TAB,
        onLineSelected = {},
        setStarting = setStarting,
        openStatus = { _, _ -> },
        dismiss = dismiss
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RailMapStationSheet(
    instance: AppActiveContext,
    station: RailMapStation,
    ids: Set<String>,
    status: RailMapStatus?,
    isStarting: Boolean,
    stationClosures: List<RailStationClosure> = emptyList(),
    accessWarnings: RailAccessWarnings = RailAccessWarnings(),
    accessLiveFailed: Boolean = false,
    night: Boolean,
    stationNightLines: Set<String>,
    bundledStationInfo: Map<String, RailStationInfo>,
    nationalRailBoards: List<NationalRailMapStation>,
    fareOrigin: RailFareStation?,
    fareStopIds: Set<String>,
    railFareCache: RailFareCache,
    stationDataCache: RailStationDataCache,
    liveFailed: Boolean,
    appActive: Boolean,
    lastSelectedLine: String?,
    onLineSelected: (String) -> Unit,
    setStarting: (RailFareStation) -> Unit,
    openStatus: (String, Boolean) -> Unit,
    dismiss: () -> Unit
) {
    val registry = remember(instance) { Registry.getInstance(instance) }
    val stops = registry.getStopList()
    val publishedStationInfo = registry.getOptDataContainer()?.railStationInfo.orEmpty()
    val groups = remember(ids, registry) {
        val elizabethIds = ids + elizabethSurfaceToThroughStation.entries
            .filter { (surface, through) -> surface in ids || through in ids }
            .flatMap { (surface, through) -> listOf(surface, through) }
        registry.getRouteList().mapNotNull { (key, route) ->
            val operator = route.co.firstOrNull()?.takeIf { it.isRail } ?: return@mapNotNull null
            val stationIds = if (operator == Operator.ELIZABETH) elizabethIds else ids
            val stopId = route.stops[operator]?.firstOrNull { it in stationIds } ?: return@mapNotNull null
            RouteSearchResultEntry(key, route, operator, StopInfo(stopId, stops[stopId], 0.0, operator), null, false)
        }.groupBy { it.co }.entries.sortedBy { it.key.ordinal }
    }
    val directionsByLine = remember(groups, registry) {
        val lineRoutes = registry.getRouteList().values.groupBy { it.co.firstOrNull() }
        groups.associate { (operator, entries) ->
            operator to railMapDepartureDirections(operator, entries, lineRoutes[operator].orEmpty())
        }
    }
    val name = station.lookupIds.firstNotNullOfOrNull { stops[it]?.name?.en }
        ?: nationalRailBoards.firstOrNull()?.name ?: "Station"
    val lines = remember(groups, nationalRailBoards.isNotEmpty()) {
        buildList {
            addAll(groups.map { it.key.name })
            if (nationalRailBoards.isNotEmpty()) add(NATIONAL_RAIL_TAB)
        }
    }
    val pager = key(station, lines) {
        val fallbackLine = if (PADDINGTON_HAMMERSMITH_CITY in station.ids) Operator.HAMMERSMITH_CITY.name else null
        val initialLine = lastSelectedLine?.takeIf(lines::contains) ?: fallbackLine
        rememberPagerState(initialPage = initialLine?.let(lines::indexOf)?.coerceAtLeast(0) ?: 0) {
            lines.size.coerceAtLeast(1)
        }
    }
    val rememberLine by rememberUpdatedState(onLineSelected)
    LaunchedEffect(pager) {
        // An automatic first-tab fallback should leave the user's last choice intact.
        snapshotFlow { pager.settledPage }.drop(1).collect { page ->
            lines.getOrNull(page)?.let(rememberLine)
        }
    }
    val scope = rememberCoroutineScope()
    val nationalRailSelected = lines.getOrNull(pager.currentPage) == NATIONAL_RAIL_TAB
    val selected = groups.getOrNull(pager.currentPage)?.key
    val stopId = station.lookupIds.firstOrNull(stops::containsKey)
    val stop = stopId?.let(stops::get)
    val haptics = LocalHapticFeedback.current.common
    val favourites by Shared.favoriteStops.collectAsStateMultiplatform()
    val favourite = stopId != null && favourites.hasStop(stopId)
    val selectedStopIds = groups.getOrNull(pager.currentPage)?.value.orEmpty()
        .mapNotNullTo(mutableSetOf()) { it.stopInfo?.stopId }
        .intersect(fareStopIds)
    val fareDestination = if (selected == Operator.TRAM || nationalRailSelected) null else {
        station.lookupIds.firstOrNull(selectedStopIds::contains)
            ?: selectedStopIds.firstOrNull()
            ?: station.lookupIds.firstOrNull(fareStopIds::contains)
    }
    var shownFareId by rememberSaveable(station, fareOrigin) { mutableStateOf<String?>(null) }
    var shownFareName by rememberSaveable(station, fareOrigin) { mutableStateOf<String?>(null) }
    fun showFaresFor(destination: RailFareStation) {
        shownFareId = destination.id
        shownFareName = destination.name
    }
    var stationPanel by rememberSaveable(station) { mutableStateOf<RailStationPanel?>(null) }
    val stationDataIds = remember(station) {
        station.lookupIds.toSet() + elizabethSurfaceToThroughStation.entries
            .filter { (surface, through) -> surface in station.ids || through in station.ids }
            .flatMap { (surface, through) -> listOf(surface, through) }
    }

    PlatformModalBottomSheet(
        onDismissRequest = dismiss,
        sheetState = rememberPlatformModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        val shownDestination = shownFareId
        if (fareOrigin != null && shownDestination != null) {
            RailFareSheet(
                fareOrigin.id, shownDestination,
                fareOrigin.name,
                shownFareName ?: name,
                railFareCache,
                back = { shownFareId = null }
            )
            return@PlatformModalBottomSheet
        }
        val panel = stationPanel
        if (panel != null && selected != null) {
            RailStationDataSheet(
                panel, name, stationDataIds, selected, stops, stationDataCache, directionsByLine[selected].orEmpty(),
                back = { stationPanel = null }
            )
            return@PlatformModalBottomSheet
        }
        Column(Modifier.fillMaxSize()) {
            StationSheetHeading(name, station = true)
            val dividerColor by animateColorAsState(
                targetValue = if (nationalRailSelected) nationalRailTabColor else {
                    selected?.getLineColor(selected.name, stationHeaderColor) ?: stationHeaderColor
                },
                animationSpec = tween(250, easing = LinearEasing),
                label = "Station line divider"
            )
            HorizontalDivider(
                modifier = Modifier.zIndex(100F).drawWithContent {
                    drawContent()
                    drawCircle(Color.White, radius = 9.dp.toPx(), center = center)
                    drawCircle(Color.Black, radius = 9.dp.toPx(), center = center, style = Stroke(3.dp.toPx()))
                },
                thickness = 10.dp,
                color = dividerColor
            )
            if (lines.isEmpty()) {
                Text("No routes available", Modifier.padding(16.dp))
            } else {
                val tabFontSize = 15.sp
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val measurer = rememberTextMeasurer()
                    val style = MaterialTheme.typography.titleSmall.copy(fontSize = tabFontSize)
                    val widestLabel = with(LocalDensity.current) {
                        lines.maxOf { line ->
                            val label = if (line == NATIONAL_RAIL_TAB) NATIONAL_RAIL_TAB_LABEL else Operator.valueOf(line).displayName
                            measurer.measure(label, style, maxLines = 1).size.width
                        }.toDp()
                    }
                    val tabWidth = maxWidth / lines.size
                    val scrollable = lines.size > 2 || widestLabel + 32.dp > tabWidth
                    val lineTabs: @Composable () -> Unit = {
                        lines.forEachIndexed { index, line ->
                            val operator = if (line == NATIONAL_RAIL_TAB) null else Operator.valueOf(line)
                            PlatformTab(
                                selected = index == pager.currentPage,
                                modifier = if (scrollable) Modifier.widthIn(min = tabWidth) else Modifier,
                                onClick = {
                                    onLineSelected(line)
                                    scope.launch { pager.animateScrollToPage(index) }
                                },
                                text = {
                                    PlatformText(
                                        text = operator?.displayName ?: NATIONAL_RAIL_TAB_LABEL,
                                        fontSize = tabFontSize,
                                        maxLines = 1,
                                        color = (operator?.let { Color(it.color) } ?: nationalRailTabColor)
                                            .withRailContrast(MaterialTheme.colorScheme.surface)
                                    )
                                }
                            )
                        }
                    }
                    if (scrollable) {
                        PlatformScrollableTabRow(
                            selectedTabIndex = pager.currentPage,
                            modifier = Modifier.widthIn(min = maxWidth),
                            edgePadding = 0.dp,
                            totalTabSize = lines.size,
                            widestTabWidth = widestLabel,
                            tabs = lineTabs
                        )
                    } else {
                        PlatformTabRow(
                            selectedTabIndex = pager.currentPage,
                            iosDivider = { HorizontalDivider() },
                            tabs = lineTabs
                        )
                    }
                }
                HorizontalPager(state = pager, modifier = Modifier.weight(1F)) { page ->
                    val group = groups.getOrNull(page)
                    if (group == null) {
                        if (nationalRailBoards.isNotEmpty()) {
                            NationalRailStationDepartures(nationalRailBoards, appActive && pager.currentPage == page) { board ->
                                val fareStation by key(board.crs) {
                                    produceState<RailFareStation?>(null, board, pager.currentPage == page) {
                                        if (pager.currentPage == page) value = railFareCache.nationalRailStation(board)
                                    }
                                }
                                val publishedInfo = board.stationInfo ?: RailStationInfo()
                                val zones = publishedInfo.fareZones.ifEmpty {
                                    station.ids.flatMap { id ->
                                        publishedStationInfo[id]?.fareZones.orEmpty()
                                            .ifEmpty { bundledStationInfo[id]?.fareZones.orEmpty() }
                                    }.distinct()
                                }
                                Column(Modifier.fillMaxWidth()) {
                                    RailStationDetails(
                                        details = listOf(publishedInfo.copy(fareZones = zones)),
                                        stepFreeCategory = board.stepFreeCategory,
                                        payAsYouGoNote = board.payAsYouGoNote
                                    )
                                    Column(
                                        Modifier.fillMaxWidth().padding(top = 24.dp, start = 8.dp, end = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        fareStation?.let { destination ->
                                            RailMapFareButtons(
                                                destination, fareOrigin,
                                                isStarting = fareOrigin?.let { railFareSameStation(it.id, destination.id) } == true,
                                                setStarting = setStarting,
                                                showFares = ::showFaresFor
                                            )
                                        }
                                        NationalRailStationLinks(instance, board)
                                        (board.location ?: stop?.location)?.let { location ->
                                            RailMapOptionButton(
                                                onClick = instance.handleOpenMaps(location, board.name, false, haptics),
                                                modifier = Modifier.fillMaxWidth(),
                                                icon = PlatformIcons.Outlined.Map,
                                                title = "Open on Maps"
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        return@HorizontalPager
                    }
                    val (co, routes) = group
                    val directions = directionsByLine[co].orEmpty()
                    val closures = remember(co, stationClosures, station) {
                        stationClosures.filter { it.affects(co.name, station.lookupIds) }
                    }
                    val accessStops = remember(routes, station) {
                        routes.mapNotNull { it.stopInfo?.stopId }.ifEmpty { station.lookupIds }.toSet()
                    }
                    val accessWarning = remember(accessWarnings, accessStops, co) {
                        accessWarnings.at(accessStops, co.name)
                    }
                    LazyColumn(Modifier.fillMaxSize()) {
                        item {
                            val line = co.name
                            val available = status?.knownLines?.contains(line) == true
                            val outsideHours = status?.scheduledClosedLines?.contains(line) == true || (night && line !in stationNightLines)
                            val disruptionColor = status?.takeIf { line in it.notices }?.indicatorColor(line, ids)
                            val (label, color) = when {
                                outsideHours -> NON_SERVICE_HOURS to Color.Gray
                                !available && status == null && !liveFailed -> "Updating" to RouteBranchStatus.INACTIVE.indicatorColor
                                !available -> "Status unavailable" to RouteBranchStatus.INACTIVE.indicatorColor
                                disruptionColor != null -> "Disruption" to disruptionColor
                                night -> "Night Tube" to nightServiceIndicatorColor
                                else -> "Good Service" to RouteBranchStatus.ACTIVE.indicatorColor
                            }
                            if (closures.isNotEmpty()) {
                                Column(
                                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Canvas(Modifier.size(18.dp)) { drawStationClosure(center, size.minDimension * 0.43F) }
                                        Text("Station closed", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                    }
                                    closures.map { it.reason }.filter { it.isNotEmpty() }.distinct().forEach { reason ->
                                        Text(reason, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            } else TextButton(onClick = { openStatus(line, outsideHours) }, enabled = available || outsideHours) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        Modifier.size(12.dp).clip(CircleShape).background(color)
                                            .border(1.dp, LocalContentColor.current, CircleShape)
                                    )
                                    Text(if (available && liveFailed) "$label · Last known" else label, fontSize = 15.sp)
                                }
                            }
                        }
                        if (accessWarning != null) {
                            item { RailAccessWarningNotice(accessWarning, accessLiveFailed) }
                        }
                        items(directions, key = { it.entries.first().routeKey }) { (entries, heading) ->
                            RailMapDepartures(
                                instance, entries, heading,
                                active = appActive && pager.currentPage == page,
                                dismiss = dismiss
                            )
                            HorizontalDivider()
                        }
                        val stationDetails = routes.mapNotNull { route ->
                            val id = route.stopInfo?.stopId ?: return@mapNotNull null
                            val bundled = bundledStationInfo[id]
                            publishedStationInfo[id]?.let { published ->
                                if (published.toilets == null) published.copy(toilets = bundled?.toilets) else published
                            } ?: bundled
                        }.distinct()
                        if (stationDetails.isNotEmpty()) {
                            item {
                                RailStationDetails(
                                    stationDetails, co.name, accessWarning = accessWarning, accessLiveFailed = accessLiveFailed
                                )
                            }
                        }
                        item {
                            Column(
                                Modifier.fillMaxWidth().padding(vertical = 25.dp, horizontal = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (fareDestination != null) {
                                    RailMapFareButtons(
                                        RailFareStation(fareDestination, stops[fareDestination]?.name?.en ?: name),
                                        fareOrigin, isStarting, setStarting, ::showFaresFor
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    RailMapOptionButton(
                                        onClick = { stationPanel = RailStationPanel.FIRST_LAST },
                                        modifier = Modifier.weight(1F),
                                        icon = PlatformIcons.Outlined.Schedule,
                                        title = RailStationPanel.FIRST_LAST.title
                                    )
                                    RailMapOptionButton(
                                        onClick = { stationPanel = RailStationPanel.INTERCHANGES },
                                        modifier = Modifier.weight(1F),
                                        icon = PlatformIcons.Outlined.SyncAlt,
                                        title = RailStationPanel.INTERCHANGES.title
                                    )
                                }
                                nationalRailBoards.firstOrNull()?.let { board -> NationalRailStationLinks(instance, board) }
                                if (stopId != null && stop != null) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        RailMapOptionButton(
                                            onClick = {
                                                val updated = favourites.toMutableList()
                                                if (favourite) updated.removeStop(stopId) else updated.add(FavouriteStop(stopId, stop))
                                                registry.setFavouriteStops(updated, instance)
                                            },
                                            modifier = Modifier.weight(1F),
                                            icon = if (favourite) PlatformIcons.Filled.Star else PlatformIcons.Outlined.StarOutline,
                                            iconColor = if (favourite) Color.Yellow else null,
                                            title = if (favourite) "Remove Favourite Stop" else "Add to Favourite Stops"
                                        )
                                        RailMapOptionButton(
                                            onClick = instance.handleOpenMaps(stop.location, name, false, haptics),
                                            modifier = Modifier.weight(1F),
                                            icon = PlatformIcons.Outlined.Map,
                                            title = "Open on Maps"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val nationalRailTabColor = Color(0xFFD41B29)

@Composable
private fun NationalRailStationLinks(instance: AppActiveContext, board: NationalRailMapStation, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current.common
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        RailMapOptionButton(
            onClick = instance.handleWebpages(board.url, false, haptics),
            modifier = Modifier.weight(1F),
            icon = rememberVectorPainter(Icons.Outlined.Info),
            title = "National Rail Station"
        )
        RailMapOptionButton(
            onClick = { board.layoutUrl?.let { instance.handleWebpages(it, false, haptics).invoke() } },
            enabled = board.layoutUrl != null,
            modifier = Modifier.weight(1F),
            icon = PlatformIcons.Outlined.Map,
            title = "Station Layout"
        )
    }
}

@Composable
private fun RailStationDetails(
    details: List<RailStationInfo>,
    line: String? = null,
    stepFreeCategory: String? = null,
    payAsYouGoNote: String? = null,
    accessWarning: RailAccessWarning? = null,
    accessLiveFailed: Boolean = false
) {
    val zones = details.flatMap { it.fareZones }.map { it.trim() }.filter {
        it.isNotEmpty() && !it.equals("NA", ignoreCase = true) && !it.equals("N/A", ignoreCase = true)
    }.distinct()
    val toilets = details.flatMap { it.toilets.orEmpty() }.distinct()
    val facilities = details.flatMap { it.facilities }.distinct().sorted().filterNot {
        toilets.isNotEmpty() && it in setOf("Toilets", "Accessible Toilets", "Baby Changing")
    }
    val platforms = if (line == null) emptyList() else details.flatMap { it.platforms[line].orEmpty() }.distinct()
    val stationAccess = when (stepFreeCategory) {
        "A" -> "Step-free access to all platforms"
        "B1" -> "Step-free access to all platforms, which may involve ramps or using the street"
        "B", "B2", "B3" -> "Step-free access varies by platform"
        "C" -> "No step-free access to platforms"
        else -> null
    }
    var showPlatforms by rememberSaveable(line) { mutableStateOf(false) }

    if (zones.isEmpty() && facilities.isEmpty() && toilets.isEmpty() && platforms.isEmpty() && stationAccess == null) return
    Column(Modifier.fillMaxWidth().padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (zones.isNotEmpty()) {
            StationSheetHeading(if (zones.size == 1) "Fare Zone" else "Fare Zones")
            PlatformText(
                text = zones.joinToString(" / ") { zone ->
                    if (zone.equals("Outside", ignoreCase = true)) "Outside London fare zones" else zone
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 4.dp),
                fontSize = 18.sp,
                textAlign = TextAlign.Center
            )
        }
        if (zones.any { it.equals("Outside", ignoreCase = true) } && payAsYouGoNote != null) {
            PlatformText(
                text = payAsYouGoNote,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 15.dp),
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
        }
        if (facilities.isNotEmpty() || toilets.isNotEmpty()) {
            StationSheetHeading("Station Facilities")
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 25.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                for (facility in facilities) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (facility == "Accessible Toilets" || facility == "Blue Badge Parking") {
                            PlatformIcon(PlatformIcons.AutoMirrored.Outlined.Accessible, null, Modifier.size(24.dp))
                        } else {
                            val icon = when (facility) {
                                "Lifts" -> Icons.Outlined.Elevator
                                "Escalators" -> Icons.Outlined.Escalator
                                "Ticket Halls", "Ticket Machines", "Ticket Office" -> Icons.Outlined.ConfirmationNumber
                                "Wi-Fi" -> Icons.Outlined.Wifi
                                "Cash Machines" -> Icons.Outlined.Atm
                                "Payphones" -> Icons.Outlined.Phone
                                "Toilets", "Changing Places Toilet" -> Icons.Outlined.Wc
                                "Baby Changing" -> Icons.Outlined.BabyChangingStation
                                "Car Park" -> Icons.Outlined.LocalParking
                                "Taxi Rank" -> Icons.Outlined.LocalTaxi
                                "Left Luggage" -> Icons.Outlined.Luggage
                                "Waiting Room", "Sheltered Waiting Area" -> Icons.Outlined.EventSeat
                                else -> Icons.Outlined.Info
                            }
                            PlatformIcon(icon, null, Modifier.size(24.dp))
                        }
                        PlatformText(text = facility, fontSize = 16.sp)
                    }
                }
                for (toilet in toilets) {
                    val title = when (toilet.type) {
                        "Male" -> "Men’s toilets"
                        "Female" -> "Women’s toilets"
                        "All Genders" -> if (toilet.accessible) "Accessible all-gender toilet" else "All-gender toilet"
                        "ChangingPlaces" -> "Changing Places toilet"
                        "Baby Changing" -> "Baby changing"
                        else -> toilet.type.ifBlank { "Toilets" }
                    }
                    val location = listOfNotNull(
                        toilet.location.takeIf { it.isNotBlank() },
                        toilet.insideGates?.let { if (it) "Inside the ticket gates" else "Outside the ticket gates" },
                        "Accessible".takeIf { toilet.accessible && toilet.type in setOf("Male", "Female", "Baby Changing") },
                        "Baby changing".takeIf { toilet.babyChanging && toilet.type != "Baby Changing" }
                    ).joinToString(" · ")
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        when {
                            toilet.type == "Baby Changing" -> PlatformIcon(Icons.Outlined.BabyChangingStation, null, Modifier.size(24.dp))
                            toilet.accessible -> PlatformIcon(PlatformIcons.AutoMirrored.Outlined.Accessible, null, Modifier.size(24.dp))
                            else -> PlatformIcon(Icons.Outlined.Wc, null, Modifier.size(24.dp))
                        }
                        Column {
                            PlatformText(text = title, fontSize = 16.sp)
                            if (location.isNotEmpty()) PlatformText(text = location, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
        if (stationAccess != null) {
            StationSheetHeading("Step-free Access")
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 25.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (stepFreeCategory == "A" || stepFreeCategory == "B1") {
                    StepFreeStationIcon(toTrain = false)
                } else {
                    PlatformIcon(PlatformIcons.AutoMirrored.Outlined.Accessible, null, Modifier.size(24.dp))
                }
                Column {
                    PlatformText(text = stationAccess, fontSize = 16.sp)
                    PlatformText(text = "National Rail category $stepFreeCategory", fontSize = 14.sp)
                }
            }
        } else if (platforms.isNotEmpty()) {
            StationSheetHeading("Step-free Access")
            val isKnown = platforms.any { it.fromStreet != null || it.toStreet != null }
            val hasAccess = platforms.any { it.fromStreet == true || it.toStreet == true }
            val allPlatformsAccessible = platforms.all { it.fromStreet == true && it.toStreet == true }
            val allTrainsAccessible = platforms.all { it.isStepFreeBetweenStreetAndTrain }
            val summary = when {
                allTrainsAccessible -> "Step-free between street and train at all platforms"
                allPlatformsAccessible -> "Step-free between street and all platforms"
                hasAccess -> "Step-free access varies by platform"
                platforms.all { it.fromStreet == false && it.toStreet == false } -> "No step-free access between street and platform"
                isKnown -> "Step-free access is unconfirmed for some platforms"
                else -> "Street-to-platform information unavailable"
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 25.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (hasAccess || accessWarning != null) {
                        StepFreeStationIcon(allTrainsAccessible, accessWarning?.level)
                    } else {
                        PlatformIcon(PlatformIcons.AutoMirrored.Outlined.Accessible, null, Modifier.size(24.dp))
                    }
                    Column {
                        PlatformText(
                            text = if (accessWarning == null) summary else "Usual access · $summary",
                            fontSize = 16.sp
                        )
                        if (accessLiveFailed && accessWarning == null) {
                            PlatformText(text = "Live step-free status unavailable", fontSize = 14.sp)
                        }
                    }
                }
                TextButton(onClick = { showPlatforms = !showPlatforms }) {
                    val detailsLabel = if (accessWarning == null) "platform details" else "usual platform details"
                    Text(if (showPlatforms) "Hide $detailsLabel" else "Show $detailsLabel")
                }
                AnimatedVisibility(
                    visible = showPlatforms,
                    enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                    exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()
                ) {
                    Column {
                        for (platform in platforms) {
                            RailPlatformDetails(platform)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RailAccessWarningNotice(warning: RailAccessWarning, lastKnown: Boolean) {
    val unavailable = warning.level == RailAccessLevel.UNAVAILABLE
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StepFreeStationIcon(toTrain = false, accessLevel = warning.level)
            val label = if (unavailable) "No step-free access" else "Reduced step-free access"
            Text(if (lastKnown) "$label · Last known" else label, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
        for (message in warning.messages) {
            Text(message, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun StepFreeStationIcon(toTrain: Boolean, accessLevel: RailAccessLevel? = null) {
    val icon = when (accessLevel) {
        RailAccessLevel.REDUCED -> Res.drawable.step_free_reduced
        RailAccessLevel.UNAVAILABLE -> Res.drawable.step_free_unavailable
        null -> if (toTrain) Res.drawable.step_free_to_train else Res.drawable.step_free_to_platform
    }
    Image(
        painter = painterResource(icon),
        contentDescription = null,
        modifier = Modifier.size(24.dp)
    )
}

@Composable
private fun RailPlatformDetails(platform: RailPlatformAccess) {
    val canBoardStepFree = platform.isStepFreeBetweenStreetAndTrain
    val streetAccess = when {
        canBoardStepFree -> "Step-free between street and train"
        platform.fromStreet == true && platform.toStreet == true -> "Step-free between street and platform"
        platform.fromStreet == true -> "Step-free from street to platform"
        platform.toStreet == true -> "Step-free from platform to street"
        platform.fromStreet == false && platform.toStreet == false -> "No step-free route between street and platform"
        else -> "Street-to-platform information unavailable"
    }
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        PlatformText(
            text = listOfNotNull(platform.platform, platform.towards?.let { "towards $it" }).joinToString(" "),
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (platform.fromStreet == true || platform.toStreet == true) {
                StepFreeStationIcon(canBoardStepFree)
            }
            PlatformText(text = streetAccess, fontSize = 14.sp)
        }
        when (platform.boarding) {
            "ramp" -> PlatformText(text = "Boarding ramp available", fontSize = 14.sp)
            "level" -> PlatformText(text = "Designated level boarding point", fontSize = 14.sp)
        }
        platform.boardingLocation?.let { PlatformText(text = it, fontSize = 14.sp) }
        platform.entrance?.let { PlatformText(text = "Step-free entrance · $it", fontSize = 14.sp) }
    }
}

@Composable
private fun RailMapDepartures(
    instance: AppActiveContext,
    entries: List<RouteSearchResultEntry>,
    heading: String,
    active: Boolean,
    dismiss: () -> Unit
) {
    val entry = entries.firstOrNull {
        it.co == Operator.ELIZABETH && it.stopInfo?.stopId in elizabethSurfaceToThroughStation.values
    } ?: entries.first()
    val stopId = entry.stopInfo!!.stopId
    var eta by remember(entries) { mutableStateOf<Registry.ETAQueryResult?>(null) }
    LaunchedEffect(entries, active) {
        if (!active) return@LaunchedEffect
        val registry = Registry.getInstance(instance)
        var consecutiveFailures = 0
        while (true) {
            val results = coroutineScope {
                entries.map { branch ->
                    async {
                        val route = branch.route!!
                        val stop = branch.stopInfo!!.stopId
                        val index = route.stops.getValue(branch.co).indexOf(stop) + 1
                        registry.buildEtaQuery(
                            stop, index, branch.co, route, instance,
                            Registry.EtaQueryOptions(elizabethLineStationBoard = branch.co == Operator.ELIZABETH)
                        )
                            .query(Shared.ETA_UPDATE_INTERVAL, DateTimeUnit.MILLISECOND)
                    }
                }.awaitAll()
            }
            val arrivals = results.flatMap { it.rawLines.values }.filter { it.eta >= 0 }.distinct().sortedBy { it.eta }
            val result = if (arrivals.isNotEmpty() && results.size > 1) {
                Registry.ETAQueryResult.result(false, entry.co, arrivals.take(4).mapIndexed { i, value -> i + 1 to value }.toMap())
            } else {
                results.firstOrNull { !it.isConnectionError && !it.isRailEndOfLine }
                    ?: results.firstOrNull { !it.isConnectionError } ?: results.first()
            }
            ensureActive()
            if (result.isConnectionError) {
                consecutiveFailures++
                if (consecutiveFailures > 1 && eta?.isOutdated() != false) eta = result
            } else {
                consecutiveFailures = 0
                eta = result
            }
            delay(if (consecutiveFailures == 1) 3_000L else Shared.ETA_UPDATE_INTERVAL.toLong())
        }
    }

    Column(Modifier.fillMaxWidth().clickable {
        val indexed = entry.toStopIndexed(instance)
        val intent = AppIntent(instance, AppScreen.LIST_STOPS)
        intent.putExtra("route", indexed)
        intent.putExtra("stopId", stopId)
        intent.putExtra("stopIndex", indexed.stopInfoIndex)
        dismiss()
        instance.startActivity(intent)
    }) {
        RailMapDepartureHeading(heading)
        AnimatedContent(
            targetState = eta,
            modifier = Modifier.fillMaxWidth().heightIn(min = 112.dp).padding(5.dp),
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
            contentKey = { it != null },
            label = "Station arrivals"
        ) { arrivals ->
            ETADisplay(
                Modifier, arrivals, Shared.etaDisplayMode, true, 16.sp, 1..4, false, instance,
                remarkOnNextLine = entry.co == Operator.ELIZABETH
            )
        }
    }
}


@Composable
internal fun RailMapDepartureHeading(
    title: String,
    modifier: Modifier = Modifier,
    expanded: Boolean = true,
    onToggle: (() -> Unit)? = null
) {
    ElevatedCard(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(0.dp)) {
        val toggleModifier = if (onToggle == null) Modifier else Modifier
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" }
        Row(
            modifier = Modifier.fillMaxWidth().then(toggleModifier).padding(horizontal = 5.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlatformText(text = title, modifier = Modifier.weight(1F), fontSize = 18.sp)
            if (onToggle != null) {
                val arrowRotation by animateFloatAsState(
                    targetValue = if (expanded) 180F else 0F,
                    animationSpec = tween(250)
                )
                PlatformIcon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier.padding(start = 4.dp).size(20.dp).rotate(arrowRotation)
                )
            }
        }
        HorizontalDivider()
    }
}

@Composable
private fun RailMapFareButtons(
    destination: RailFareStation,
    origin: RailFareStation?,
    isStarting: Boolean,
    setStarting: (RailFareStation) -> Unit,
    showFares: (RailFareStation) -> Unit
) {
    val currentIsOrigin = isStarting || origin?.let { railFareSameStation(it.id, destination.id) } == true
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        RailMapOptionButton(
            onClick = { setStarting(destination) },
            enabled = !currentIsOrigin,
            modifier = Modifier.weight(1F),
            icon = PlatformIcons.Outlined.Start,
            title = if (currentIsOrigin) "Starting Station" else "Set Starting Station"
        )
        RailMapOptionButton(
            onClick = { showFares(destination) },
            enabled = origin != null && !currentIsOrigin,
            modifier = Modifier.weight(1F),
            icon = PlatformIcons.Outlined.Paid,
            title = "Fares",
            subtitle = when {
                origin == null -> "Set a starting station first"
                currentIsOrigin -> "This is your starting station"
                else -> null
            }
        )
    }
}

@Composable
private fun RailMapOptionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: Painter,
    iconColor: Color? = null,
    title: String,
    subtitle: String? = null
) {
    PlatformButton(
        onClick = onClick,
        modifier = modifier.height(108.dp),
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(8.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.Top),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PlatformIcon(
                modifier = Modifier.padding(5.dp),
                tint = iconColor,
                painter = icon,
                contentDescription = null
            )
            Column(
                modifier = Modifier.weight(1F),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                PlatformText(fontSize = 13.sp, textAlign = TextAlign.Center, text = title)
                if (subtitle != null) {
                    PlatformText(fontSize = 11.sp, textAlign = TextAlign.Center, text = subtitle)
                }
            }
        }
    }
}
