/*
 * This file is part of London Transport ETA.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.loohp.londontransporteta.app

import androidx.compose.ui.graphics.Color
import com.loohp.londontransporteta.common.utils.parseInstant
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlin.time.Instant

internal val railAccessRed = Color(0xFFD0182D)
internal val railAccessYellow = Color(0xFFFFCD45)
internal val railAccessInk = Color(0xFF252015)

internal const val RAIL_MAP_ACCESS_FILE = "rail-map-access-v1.json"

@Serializable
internal data class RailMapAccessSnapshot(
    val schemaVersion: Int,
    val badgeLevels: Map<String, Map<String, String>>,
    val topology: Map<String, RailAccessTopology>
) {
    fun isUsable(): Boolean = schemaVersion == 1 && badgeLevels.size >= 300 && topology.size >= 100
}

internal data class RailAccessService(val stop: String, val line: String)

@Serializable
internal data class RailAccessTopology(
    val edges: List<RailAccessPath>,
    val platforms: List<RailAccessPlatform>
) {
    fun accessChanges(lifts: Set<String>): Map<RailAccessService, RailAccessLevel> {
        if (edges.none { it.lift in lifts }) return emptyMap()
        val forward = edges.groupBy { it.from }
        val reverse = edges.groupBy { it.to }
        val usualEntry = reachable(forward, emptySet(), reverse = false)
        val usualExit = reachable(reverse, emptySet(), reverse = true)
        val entry = reachable(forward, lifts, reverse = false)
        val exit = reachable(reverse, lifts, reverse = true)
        return platforms.groupBy { it.service }.mapNotNull { (service, served) ->
            val lost = served.any { (it.node in usualEntry && it.node !in entry) || (it.node in usualExit && it.node !in exit) }
            if (!lost) null else service to if (served.any { it.node in entry || it.node in exit }) {
                RailAccessLevel.REDUCED
            } else RailAccessLevel.UNAVAILABLE
        }.toMap()
    }

    private fun reachable(graph: Map<Int, List<RailAccessPath>>, excluding: Set<String>, reverse: Boolean): Set<Int> {
        // The bundled topology numbers the street entrance as node 0.
        val visited = mutableSetOf(0)
        val pending = ArrayDeque<Int>().apply { add(0) }
        while (pending.isNotEmpty()) {
            for (edge in graph[pending.removeLast()].orEmpty()) {
                if (edge.lift in excluding) continue
                val next = if (reverse) edge.from else edge.to
                if (visited.add(next)) pending.add(next)
            }
        }
        return visited
    }
}

@Serializable
internal data class RailAccessPath(val from: Int, val to: Int, val lift: String? = null)

@Serializable
internal data class RailAccessPlatform(val node: Int, val stop: String, val line: String) {
    val service get() = RailAccessService(stop, line)
}

internal data class RailLiftOutage(val station: String, val lifts: Set<String>, val message: String)

internal data class RailAccessNotice(
    val stops: Set<String>,
    val mode: String?,
    val message: String,
    val from: Instant?,
    val until: Instant?
) {
    fun activeAt(now: Instant): Boolean = (from == null || from <= now) && (until == null || now < until)
}

internal enum class RailAccessLevel { REDUCED, UNAVAILABLE }

internal data class RailAccessWarning(val level: RailAccessLevel, val messages: List<String>)

internal data class RailAccessWarnings(val byService: Map<RailAccessService, RailAccessWarning> = emptyMap()) {
    fun at(stops: Collection<String>, line: String): RailAccessWarning? {
        val matches = stops.mapNotNull { byService[RailAccessService(it, line)] }
        if (matches.isEmpty()) return null
        val level = if (matches.size == stops.size && matches.all { it.level == RailAccessLevel.UNAVAILABLE }) RailAccessLevel.UNAVAILABLE
            else RailAccessLevel.REDUCED
        return RailAccessWarning(level, matches.flatMap { it.messages }.distinct())
    }
}


private fun JsonObject.field(name: String): String? =
    (get(name) as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }

internal fun parseRailLiftOutages(response: JsonArray): List<RailLiftOutage> =
    response.filterIsInstance<JsonObject>().mapNotNull { outage ->
        val station = outage.field("stationUniqueId") ?: return@mapNotNull null
        val message = outage.field("message") ?: return@mapNotNull null
        val lifts = (outage["disruptedLiftUniqueIds"] as? JsonArray).orEmpty()
            .filterIsInstance<JsonPrimitive>().mapNotNull { it.contentOrNull }.toSet()
        RailLiftOutage(station, lifts, message)
    }

private val accessEffect = Regex(
    """no step[ -]free access|step[ -]free access[^.]{0,100}(?:not available|unavailable)|(?:lift|ramp)s?[^.]{0,130}(?:out of service|lift replacement|faulty|not in service|unavailable|does not operate)|lift replacement""",
    RegexOption.IGNORE_CASE
)

internal fun parseRailAccessNotices(response: JsonArray): List<RailAccessNotice> =
    response.filterIsInstance<JsonObject>().mapNotNull { point ->
        val type = point.field("type")
        if (type != "Information" && type != "Interchange Message") return@mapNotNull null
        val message = point.field("description")?.takeIf(accessEffect::containsMatchIn) ?: return@mapNotNull null
        if (message.startsWith("Although step-free", ignoreCase = true) ||
            message.contains("Please note that if travelling", ignoreCase = true)) return@mapNotNull null
        val ids = setOfNotNull(point.field("atcoCode"), point.field("stationAtcoCode"))
        if (ids.isEmpty()) return@mapNotNull null
        fun instant(key: String): Instant? = point.field(key)?.let { runCatching { it.parseInstant() }.getOrNull() }
        RailAccessNotice(ids, point.field("mode"), message, instant("fromDate"), instant("toDate"))
    }

private val lineNames = mapOf(
    "bakerloo" to "Bakerloo", "central" to "Central", "circle" to "Circle",
    "district" to "District", "elizabeth" to "Elizabeth", "hammersmith-city" to """Hammersmith\s*(?:&|and)\s*City""",
    "jubilee" to "Jubilee", "liberty" to "Liberty", "lioness" to "Lioness", "metropolitan" to "Metropolitan",
    "mildmay" to "Mildmay", "northern" to "Northern", "piccadilly" to "Piccadilly",
    "suffragette" to "Suffragette", "victoria" to "Victoria", "waterloo-city" to """Waterloo\s*(?:&|and)\s*City""",
    "weaver" to "Weaver", "windrush" to "Windrush"
).mapValues { (_, name) ->
    Regex("\\b$name(?= (?:line|(?:north|south|east|west)bound)\\b| (?:and|&) |,)", RegexOption.IGNORE_CASE)
}

private fun accessEffectSentence(message: String): String =
    message.substringAfter(':', message).substringBefore(". ")

private fun namedAccessLines(message: String): Set<String> =
    lineNames.filterValues { it.containsMatchIn(accessEffectSentence(message)) }.keys

private val fullLoss = Regex(
    """step[ -]free access (?:is )?(?:not available|unavailable)(?: due to| because of|[.!]?$)""",
    RegexOption.IGNORE_CASE
)

private fun reportsFullLoss(message: String): Boolean {
    val effect = accessEffectSentence(message)
    return fullLoss.containsMatchIn(effect) &&
        !message.contains("alternative lift", ignoreCase = true) &&
        !message.contains("step-free entry", ignoreCase = true)
}

internal fun railAccessWarnings(
    topology: Map<String, RailAccessTopology>,
    lifts: List<RailLiftOutage>,
    notices: List<RailAccessNotice>,
    services: Set<RailAccessService>,
    modeForLine: (String) -> String
): RailAccessWarnings {
    val available = services.filter { it.line != "tram" }
    val warnings = mutableMapOf<RailAccessService, RailAccessWarning>()
    fun add(targets: Iterable<RailAccessService>, message: String, levels: Map<RailAccessService, RailAccessLevel> = emptyMap()) {
        for (service in targets) {
            val existing = warnings[service]
            val level = levels[service] ?: RailAccessLevel.REDUCED
            warnings[service] = RailAccessWarning(
                maxOf(level, existing?.level ?: level), (existing?.messages.orEmpty() + message).distinct()
            )
        }
    }
    val stationsByStop = topology.values.flatMap { station ->
        station.platforms.map { it.stop }.distinct().map { it to station }
    }.groupBy({ it.first }, { it.second })
    val knownLiftTargets = mutableMapOf<String, Set<RailAccessService>>()
    for ((station, outages) in lifts.groupBy { it.station }) {
        val layout = topology[station]
        val allChanges = layout?.accessChanges(outages.flatMapTo(mutableSetOf()) { it.lifts }).orEmpty()
        val stationServices = layout?.platforms.orEmpty().map { it.service }.toSet()
        for (outage in outages) {
            val named = namedAccessLines(outage.message)
            val individual = layout?.accessChanges(outage.lifts).orEmpty()
            val affected = if (named.isNotEmpty()) stationServices.filter { it.line in named }.toSet()
                else individual.keys.ifEmpty {
                    allChanges.keys.ifEmpty {
                        if (reportsFullLoss(outage.message)) stationServices + available.filter { it.stop == station }
                        else emptySet()
                    }
                }
            val targets = available.filter { it in affected }.toSet()
            knownLiftTargets[outage.message] = targets
            val levels = if (reportsFullLoss(outage.message) && layout == null) {
                targets.associateWith { RailAccessLevel.UNAVAILABLE }
            } else allChanges
            add(targets, outage.message, levels)
        }
    }
    for (notice in notices) {
        val named = namedAccessLines(notice.message)
        val direct = available.filter { it.stop in notice.stops }
        val stationServices = notice.stops.flatMap { stationsByStop[it].orEmpty() }
            .flatMap { it.platforms }.mapTo(mutableSetOf()) { it.service }
        val matching = when {
            !knownLiftTargets[notice.message].isNullOrEmpty() -> knownLiftTargets.getValue(notice.message)
            named.isNotEmpty() -> available.filter { (it in stationServices || it in direct) && it.line in named }
            else -> direct.filter { notice.mode == null || modeForLine(it.line) == notice.mode }
        }
        val explicitLoss = if (reportsFullLoss(notice.message)) {
            matching.associateWith { RailAccessLevel.UNAVAILABLE }
        } else emptyMap()
        add(matching, notice.message, explicitLoss)
    }
    return RailAccessWarnings(warnings)
}
