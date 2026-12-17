package com.loohp.londontransporteta.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.loohp.londontransporteta.common.appcontext.AppActiveContext
import com.loohp.londontransporteta.common.objects.Operator
import com.loohp.londontransporteta.common.objects.idBound
import com.loohp.londontransporteta.common.shared.Registry
import com.loohp.londontransporteta.common.utils.currentLocalDateTime
import com.loohp.londontransporteta.common.utils.getJSONResponse
import com.loohp.londontransporteta.common.utils.londonTimeZone
import com.loohp.londontransporteta.common.utils.parseInstant
import com.loohp.londontransporteta.utils.withRailContrast
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.*
import kotlinx.serialization.json.*
import kotlin.time.Instant

internal data class UpcomingPeriod(val start: Instant, val end: Instant)
internal data class UpcomingNotice(
    val line: String,
    val severity: String,
    val message: String,
    val periods: List<UpcomingPeriod>,
    val affected: List<DisruptedStop>,
    val sections: List<List<DisruptedStop>>
)
internal data class UpcomingDates(val start: LocalDate, val end: LocalDate)

private var railUpcomingSessionDates by mutableStateOf<UpcomingDates?>(null)

internal data class UpcomingNoticeGroup(
    val notices: List<UpcomingNotice>,
    val periods: List<UpcomingPeriod>
)

internal fun groupRailNotices(notices: List<UpcomingNotice>, range: UpcomingPeriod): List<UpcomingNoticeGroup> =
    notices.groupBy { it.line }.values.flatMap { lineNotices ->
        val boundaries = buildSet {
            add(range.start)
            add(range.end)
            for (notice in lineNotices) {
                for (period in notice.periods) {
                    if (period.start > range.start && period.start < range.end) add(period.start)
                    if (period.end > range.start && period.end < range.end) add(period.end)
                }
            }
        }.sorted()
        val groups = linkedMapOf<List<UpcomingNotice>, MutableList<UpcomingPeriod>>()
        for ((from, to) in boundaries.zipWithNext()) {
            val active = lineNotices.filter { notice -> notice.periods.any { it.start < to && it.end > from } }
            if (active.isEmpty()) continue
            val periods = groups.getOrPut(active) { mutableListOf() }
            val previous = periods.lastOrNull()
            if (previous?.end == from) periods[periods.lastIndex] = UpcomingPeriod(previous.start, to)
            else periods.add(UpcomingPeriod(from, to))
        }
        groups.map { (active, periods) -> UpcomingNoticeGroup(active, periods) }
    }.sortedBy { it.periods.first().start }

private fun JsonObject.value(key: String): String? = (get(key) as? JsonPrimitive)?.contentOrNull
private fun JsonObject.objects(key: String): List<JsonObject> = (get(key) as? JsonArray).orEmpty().filterIsInstance<JsonObject>()

private suspend fun loadUpcoming(ids: List<String>, dates: UpcomingDates): List<UpcomingNotice>? {
    val start = dates.start.atStartOfDayIn(londonTimeZone)
    val end = dates.end.plus(DatePeriod(days = 1)).atStartOfDayIn(londonTimeZone)
    val lines = withTimeoutOrNull(15_000) {
        getJSONResponse<JsonArray>("https://api.tfl.gov.uk/Line/${ids.joinToString(",")}/Status/$start/to/$end?detail=true")
    }?.filterIsInstance<JsonObject>()?.associateBy { it.value("id") } ?: return null
    if (!lines.keys.containsAll(ids)) return null
    return ids.flatMap { line ->
        val service = lines.getValue(line)
        val isBus = service.value("modeName") == "bus"
        service.objects("lineStatuses").mapNotNull { status ->
            val severity = status.value("statusSeverityDescription") ?: return@mapNotNull null
            if (severity in setOf("Good Service", "No Issues", "Service Closed") || status.value("statusSeverity") == "20") {
                return@mapNotNull null
            }
            val disruption = status["disruption"] as? JsonObject ?: return@mapNotNull null
            val category = disruption.value("category")
            if (category != "PlannedWork" && category != "Information" && severity != "Planned Closure") return@mapNotNull null
            if (category == "RealTime") return@mapNotNull null
            val periods = status.objects("validityPeriods").mapNotNull { period ->
                val from = period.value("fromDate")?.let { runCatching { it.parseInstant() }.getOrNull() }
                val to = period.value("toDate")?.let { runCatching { it.parseInstant() }.getOrNull() }
                if (from != null && to != null && from < to && from < end && to > start) UpcomingPeriod(from, to) else null
            }.distinct().sortedBy { it.start }
            if (periods.isEmpty()) return@mapNotNull null
            val message = listOfNotNull(
                disruption.value("description")?.takeIf { it.isNotBlank() } ?: status.value("reason"),
                disruption.value("additionalInfo")
            ).map(String::trim).filter(String::isNotEmpty).distinct().joinToString("\n\n")
            val affected = disruption.objects("affectedStops").mapNotNull(JsonObject::disruptedStop)
            val sections = if (isBus) emptyList() else disruption.objects("affectedRoutes").mapNotNull { route ->
                route.objects("routeSectionNaptanEntrySequence")
                    .sortedBy { it.value("ordinal")?.toIntOrNull() ?: Int.MAX_VALUE }
                    .mapNotNull { (it["stopPoint"] as? JsonObject)?.disruptedStop() }
                    .takeIf { it.isNotEmpty() }
            }
            if (message.isBlank()) null else UpcomingNotice(line, severity, message, periods, affected, sections)
        }
    }.distinct().sortedBy { it.periods.first().start }
}

private fun JsonObject.disruptedStop(): DisruptedStop? {
    val id = value("stationNaptan") ?: value("naptanId") ?: value("id") ?: return null
    return DisruptedStop(id, value("commonName") ?: id)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UpcomingRailDisruptions(instance: AppActiveContext) {
    val lines = remember { Operator.values().filter { it.isRail }.map { it.name } }
    val registry = remember(instance) { Registry.getInstance(instance) }
    val railRoutes = remember(registry) {
        registry.getRouteList().values.flatMap { route ->
            route.stops.keys.filter { it.isRail }.map { Triple(it, route.routeNumber, route.idBound(it)) }
        }.distinct().groupBy({ it.first.name }, { (operator, number, bound) ->
            registry.getAllStops(number, bound, operator)
        })
    }
    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        topBar = { RouteScreenHeader(title = "Upcoming disruptions", onBack = { instance.finish() }) }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).navigationBarsPadding()
                .verticalScroll(rememberScrollState()).padding(bottom = 16.dp)
        ) {
            UpcomingDisruptions(lines, showLine = true, railRoutes = railRoutes)
        }
    }
}

internal data class UpcomingFeed(
    val dates: UpcomingDates,
    val notices: List<UpcomingNotice>?,
    val loading: Boolean,
    val retry: () -> Unit
) {
    fun countOutside(liveMessages: List<String>): Int {
        val live = liveMessages.mapTo(mutableSetOf(), String::noticeCountKey)
        return notices.orEmpty().map { it.message.noticeCountKey() }.distinct().count { it !in live }
    }
}

private val noticeWhitespace = Regex("""\s+""")
private fun String.noticeCountKey(): String = trim().replace(noticeWhitespace, " ").lowercase()

internal fun upcomingSevenDays(): UpcomingDates {
    val today = currentLocalDateTime().date
    return UpcomingDates(today, today.plus(DatePeriod(days = 6)))
}

@Composable
internal fun rememberUpcomingFeed(lines: List<String>, dates: UpcomingDates): UpcomingFeed {
    var retry by remember(lines, dates) { mutableIntStateOf(0) }
    var notices by remember(lines, dates) { mutableStateOf<List<UpcomingNotice>?>(null) }
    var loading by remember(lines, dates, retry) { mutableStateOf(true) }
    LaunchedEffect(lines, dates, retry) {
        val result = loadUpcoming(lines, dates)
        ensureActive()
        notices = result
        loading = false
    }
    return UpcomingFeed(dates, notices, loading) { retry++ }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UpcomingDisruptions(
    lines: List<String>,
    showLine: Boolean,
    railRoutes: Map<String, List<List<Registry.StopData>>> = emptyMap(),
    defaultFeed: UpcomingFeed? = null
) {
    val defaults = (if (showLine) railUpcomingSessionDates else defaultFeed?.dates) ?: upcomingSevenDays()
    var first by rememberSaveable { mutableStateOf<String?>(null) }
    var last by rememberSaveable { mutableStateOf<String?>(null) }
    var picker by rememberSaveable { mutableStateOf(false) }
    val dates = remember(first, last, defaults) {
        UpcomingDates(first?.let(LocalDate::parse) ?: defaults.start, last?.let(LocalDate::parse) ?: defaults.end)
    }
    val feed = if (defaultFeed?.dates == dates) defaultFeed else rememberUpcomingFeed(lines, dates)
    val notices = feed.notices
    val noticeGroups = remember(showLine, notices, dates) {
        if (showLine) {
            val range = UpcomingPeriod(
                dates.start.atStartOfDayIn(londonTimeZone),
                dates.end.plus(DatePeriod(days = 1)).atStartOfDayIn(londonTimeZone)
            )
            groupRailNotices(notices.orEmpty(), range)
        } else {
            notices.orEmpty().map { UpcomingNoticeGroup(listOf(it), it.periods) }
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        OutlinedButton(onClick = { picker = true }) {
            Text("${dates.start.label()} – ${dates.end.label()}")
        }
        when {
            feed.loading -> Text("Loading upcoming disruptions…", Modifier.padding(vertical = 12.dp))
            notices == null -> {
                Text("Couldn’t load upcoming disruptions from TfL.", Modifier.padding(top = 12.dp))
                TextButton(onClick = feed.retry) { Text("Retry") }
            }
            noticeGroups.isEmpty() -> Text("No planned disruptions reported for these dates.", Modifier.padding(vertical = 12.dp))
            else -> for (group in noticeGroups) {
                HorizontalDivider(Modifier.padding(vertical = 12.dp))
                val notice = group.notices.first()
                val operator = Operator.valueOf(notice.line)
                val sharedSeverity = group.notices.map { it.severity }.distinct().singleOrNull()
                val title = when {
                    !showLine -> notice.severity
                    sharedSeverity != null -> "${operator.displayName} · $sharedSeverity"
                    else -> operator.displayName
                }
                val lineColor = Color(operator.color).withRailContrast(MaterialTheme.colorScheme.surface)
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (showLine) lineColor
                    else MaterialTheme.colorScheme.onSurface
                )
                for (period in group.periods) {
                    Text(period.label(), style = MaterialTheme.typography.bodySmall)
                }
                for (detail in group.notices) {
                    if (sharedSeverity == null) {
                        Text(detail.severity, Modifier.padding(top = 10.dp),
                            style = MaterialTheme.typography.labelLarge, color = lineColor)
                    }
                    Text(detail.message, Modifier.padding(top = 6.dp))
                }
                if (showLine) {
                    RailDisruptionDiagram(operator, railRoutes[notice.line].orEmpty(), group.notices, Color(operator.color))
                } else {
                    BusDisruptedStops(notice.affected, notice.message, notice.severity)
                }
            }
        }
    }

    if (picker) {
        val state = rememberDateRangePickerState(
            initialSelectedStartDateMillis = dates.start.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds(),
            initialSelectedEndDateMillis = dates.end.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()
        )
        DatePickerDialog(
            onDismissRequest = { picker = false },
            confirmButton = {
                val start = state.selectedStartDateMillis
                val end = state.selectedEndDateMillis
                TextButton(enabled = start != null && end != null, onClick = {
                    if (start != null && end != null) {
                        val selection = UpcomingDates(start.pickerDate(), end.pickerDate())
                        if (showLine) {
                            railUpcomingSessionDates = selection
                        } else {
                            first = selection.start.toString()
                            last = selection.end.toString()
                        }
                        picker = false
                    }
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { picker = false }) { Text("Cancel") } }
        ) {
            DateRangePicker(
                state = state,
                modifier = Modifier.heightIn(max = 500.dp),
                title = {
                    Text("Select dates", Modifier.padding(start = 16.dp, top = 24.dp, bottom = 8.dp))
                },
                headline = {
                    val start = state.selectedStartDateMillis?.pickerDate()
                    val end = state.selectedEndDateMillis?.pickerDate()
                    Text(
                        "${start?.shortLabel() ?: "Start date"} – ${end?.shortLabel() ?: "End date"}",
                        Modifier.padding(start = 16.dp, end = 4.dp),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            )
        }
    }
}

private fun LocalDate.label(): String = "$day ${month.name.lowercase().replaceFirstChar(Char::uppercaseChar).take(3)} $year"
private fun LocalTime.label(): String = "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"

private fun Long.pickerDate(): LocalDate = Instant.fromEpochMilliseconds(this).toLocalDateTime(TimeZone.UTC).date
private fun LocalDate.shortLabel(): String = "${label().substringBeforeLast(' ')} ${(year % 100).toString().padStart(2, '0')}"


private fun UpcomingPeriod.label(): String {
    val from = start.toLocalDateTime(londonTimeZone)
    val to = end.toLocalDateTime(londonTimeZone)
    return "${from.date.label()}, ${from.time.label()} – ${to.date.label()}, ${to.time.label()}"
}
