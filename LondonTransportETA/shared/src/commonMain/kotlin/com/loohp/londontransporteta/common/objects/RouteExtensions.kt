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

import com.loohp.londontransporteta.common.appcontext.AppContext
import com.loohp.londontransporteta.common.appcontext.ReduceDataOmitted
import com.loohp.londontransporteta.common.shared.BASE_URL
import com.loohp.londontransporteta.common.shared.Registry
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.common.utils.BoldStyle
import com.loohp.londontransporteta.common.utils.Colored
import com.loohp.londontransporteta.common.utils.FormattedText
import com.loohp.londontransporteta.common.utils.FormattingTextContentStyle
import com.loohp.londontransporteta.common.utils.RouteBranchStatus
import com.loohp.londontransporteta.common.utils.ServiceTimeCategory
import com.loohp.londontransporteta.common.utils.SmallSize
import com.loohp.londontransporteta.common.utils.any
import com.loohp.londontransporteta.common.utils.asFormattedText
import com.loohp.londontransporteta.common.utils.buildFormattedString
import com.loohp.londontransporteta.common.utils.cache
import com.loohp.londontransporteta.common.utils.createTimetable
import com.loohp.londontransporteta.common.utils.currentBranchStatus
import com.loohp.londontransporteta.common.utils.currentLocalDateTime
import com.loohp.londontransporteta.common.utils.differenceSequence
import com.loohp.londontransporteta.common.utils.editDistance
import com.loohp.londontransporteta.common.utils.eitherContains
import com.loohp.londontransporteta.common.utils.getRouteProportions
import com.loohp.londontransporteta.common.utils.indexesOf
import com.loohp.londontransporteta.common.utils.mergeSequences
import com.loohp.londontransporteta.common.utils.minuteUnit
import com.loohp.londontransporteta.common.utils.nonNullEquals
import com.loohp.londontransporteta.common.utils.outOfOrderSequence
import com.loohp.londontransporteta.common.utils.remove
import com.loohp.londontransporteta.common.utils.sequenceSimilarity
import com.loohp.londontransporteta.common.utils.toIntOrElse
import io.ktor.http.encodeURLPathPart
import kotlinx.datetime.LocalTime
import kotlin.math.absoluteValue
import kotlin.math.max


val routeDestinationPrefix = "To ".asLocalizedText()


inline val Route.endOfLineText: LocalizedText get() =
    LocalizedText(if (co.firstCo()?.isTrain == true) "End of Line" else "End of Route")

inline val Operator.isTrain: Boolean get() = isRail
inline val Operator.isBus: Boolean get() = !isTrain

fun Route.idBound(co: Operator): String = bound[co] ?: "O"

inline val Route.idBound: String get() = idBound(co.firstCo()!!)

fun Route.idBoundWithRegion(co: Operator): String = idBound(co)

inline val Route.idBoundWithRegion: String get() = idBoundWithRegion(co.firstCo()!!)

fun Route.routeGroupKey(co: Operator): String = "$routeNumber,${co.name},${idBoundWithRegion(co)}"

inline val Route.routeGroupKey: String get() = routeGroupKey(co.firstCo()!!)

fun Operator.getOperatorColor(elseColor: Long): Long {
    return getColor("", elseColor)
}

fun Operator.getColor(routeNumber: String, elseColor: Long): Long =
    if (isLondonTransport) color else elseColor

fun Operator.getLineColor(routeNumber: String, elseColor: Long): Long = getColor(routeNumber, elseColor)

fun Operator.requireSmallerFontForRouteDisplay(routeNumber: String): Boolean = false

fun Operator.getDisplayRouteNumber(routeNumber: String, shortened: Boolean = false): String =
    if (!isRail) routeNumber else if (shortened) shortName else displayName

fun Operator.getListDisplayRouteNumber(routeNumber: String, shortened: Boolean = false): String =
    getDisplayRouteNumber(routeNumber, shortened)

fun Operator.getRouteRemarks(context: AppContext, routeNumber: String): LocalizedText? {
    return Registry.getInstance(context).getRouteRemarks()[this]?.get(routeNumber)
}

fun Operator.getOperatorName(language: String, elseName: String = "???"): String {
    return getDisplayName("", language, elseName)
}

fun Operator.getDisplayName(routeNumber: String, language: String, elseName: String = "???"): String =
    if (isLondonTransport) displayName else elseName

fun Operator.getDisplayFormattedName(routeNumber: String, language: String, elseName: FormattedText = "???".asFormattedText(), elseColor: Long = 0xFFFFFFFF): FormattedText {
    if (!isLondonTransport) return elseName
    val name = if (this === Operator.RAIL_REPLACEMENT_BUS) modeLabel else displayName
    return name.asFormattedText(Colored(getColor(routeNumber, elseColor)))
}

val bracketsRemovalRegex: Regex = " *\\([^)]*\\) *".toRegex()
val busTerminusEnRegex: Regex = "(?i) *(?:Bus )?Terminus".toRegex()
val circularBracketRegex: Regex = "( *\\([^)]*(?:Circular)[^)]*\\)) *".toRegex()
val alightingStopBracketRegex: Regex = " *\\([^)]*(?:[A-Z]{1,2}[0-9]{1,3})[^)]*\\) *".toRegex()

fun Route.getCircularPivotIndex(stops: List<Registry.StopData>): Int {
    if (!isCircular) return -1
    val circularMiddle = dest.en.replace(circularBracketRegex, "").trim()
    return stops.asSequence()
        .mapIndexedNotNull { i, s ->
            val name = s.stop.name.en.trim()
            val matches = name.eitherContains(circularMiddle)
            if (matches) ((i + 1) to name) else null
        }
        .minByOrNull { (_, n) -> n.editDistance(circularMiddle) }
        ?.first
        ?: stops.first().stop.location.let {
            stops.asSequence()
                .mapIndexed { i, s -> (i + 1) to s }
                .maxBy { (_, s) -> s.stop.location.distance(it) }
                .first
        }
}

fun LocalizedText.removeCircularBracket(): LocalizedText {
    val en = this.en.remove(circularBracketRegex)
    return LocalizedText(en)
}

fun LocalizedText.extractCircularBracket(): LocalizedText {
    val en = circularBracketRegex.findAll(this.en).lastOrNull()?.groupValues?.get(1)
    return LocalizedText(en.orEmpty())
}

fun Route.resolvedDest(prependTo: Boolean): LocalizedText {
    val destination = dest.withBusDestinationQualifier(co.firstCo())
    return if (prependTo) destination.prependTo() else destination
}

private fun LocalizedText.busDestinationParts(operator: Operator?): Pair<LocalizedText, String>? {
    if (operator != Operator.BUSES) return null
    val destination = en.substringBefore(',').trim()
    val qualifier = en.substringAfter(',', "").trim()
    if (destination.isEmpty() || qualifier.isEmpty()) return null
    return LocalizedText(destination) to " ($qualifier)"
}

private fun LocalizedText.withBusDestinationQualifier(operator: Operator?): LocalizedText {
    val (destination, qualifier) = busDestinationParts(operator) ?: return this
    return destination + qualifier.asLocalizedText()
}

internal fun LocalizedText.formatRouteDestination(
    operator: Operator?,
    prependTo: Boolean,
    vararg style: FormattingTextContentStyle
): LocalizedFormattedText {
    val parts = busDestinationParts(operator)
    val main = parts?.first ?: this
    val formatted = if (prependTo) main.prependToFormatted(*style) else main.asFormattedText(*style)
    return if (parts != null) formatted + parts.second.asLocalizedText().asFormattedText(SmallSize, *style) else formatted
}

fun Route.resolvedDestFormatted(prependTo: Boolean, vararg style: FormattingTextContentStyle): LocalizedFormattedText {
    val circular = dest.extractCircularBracket()
    val dest = dest.removeCircularBracket().formatRouteDestination(co.firstCo(), prependTo, *style)
    return dest + circular.asFormattedText(SmallSize, *style)
}

fun StopIndexedRouteSearchResultEntry.resolvedDest(prependTo: Boolean, context: AppContext): LocalizedText {
    return if (stopInfo == null || !co.isBus || !route!!.isCircular) {
        route!!.resolvedDest(prependTo)
    } else {
        val stops = Registry.getInstance(context).getAllStops(route!!.routeNumber, route!!.idBound(co), co)
        val middleIndex = route!!.getCircularPivotIndex(stops)
        if (middleIndex >= 0) {
            val stopIndex = stops.indexesOf { it.stopId == stopInfo!!.stopId }.minByOrNull { (it - stopInfoIndex).absoluteValue }
            if (stopIndex != null && stopIndex + 1 >= middleIndex) {
                var dest = stops.last().stop.name
                dest = LocalizedText(dest.en.remove(busTerminusEnRegex)).withBusDestinationQualifier(co)
                dest.let { if (prependTo) it.prependTo() else it } + route!!.dest.extractCircularBracket()
            } else {
                route!!.resolvedDest(prependTo)
            }
        } else {
            route!!.resolvedDest(prependTo)
        }
    }
}

fun StopIndexedRouteSearchResultEntry.resolvedDestFormatted(prependTo: Boolean, context: AppContext, vararg style: FormattingTextContentStyle): LocalizedFormattedText {
    return if (stopInfo == null || !co.isBus || !route!!.isCircular) {
        route!!.resolvedDestFormatted(prependTo, *style)
    } else {
        val stops = Registry.getInstance(context).getAllStops(route!!.routeNumber, route!!.idBound(co), co)
        val middleIndex = route!!.getCircularPivotIndex(stops)
        if (middleIndex >= 0) {
            val stopIndex = stops.indexesOf { it.stopId == stopInfo!!.stopId }.minByOrNull { (it - stopInfoIndex).absoluteValue }
            if (stopIndex != null && stopIndex + 1 >= middleIndex) {
                var dest = stops.last().stop.name
                dest = LocalizedText(dest.en.remove(busTerminusEnRegex))
                dest.formatRouteDestination(co, prependTo, *style) + route!!.dest.extractCircularBracket().asFormattedText(SmallSize, *style)
            } else {
                route!!.resolvedDestFormatted(prependTo, *style)
            }
        } else {
            route!!.resolvedDestFormatted(prependTo, *style)
        }
    }
}

fun Route.resolvedDestWithBranch(prependTo: Boolean, branch: Route): LocalizedText {
    val destination = branch.dest.withBusDestinationQualifier(co.firstCo())
    return if (prependTo) destination.prependTo() else destination
}

fun Route.resolvedDestWithBranchFormatted(prependTo: Boolean, branch: Route, vararg style: FormattingTextContentStyle): LocalizedFormattedText {
    val circular = branch.dest.extractCircularBracket()
    val dest = branch.dest.removeCircularBracket().formatRouteDestination(co.firstCo(), prependTo, *style)
    return dest + circular.asFormattedText(SmallSize, *style)
}

fun Route.resolvedDestWithBranch(prependTo: Boolean, branch: Route, selectedStop: Int, selectedStopId: String, context: AppContext): LocalizedText {
    val co = co.firstCo()!!
    return if (!co.isBus || !branch.isCircular) {
        resolvedDestWithBranch(prependTo, branch)
    } else {
        val stops = Registry.getInstance(context).getAllStops(routeNumber, idBound(co), co)
        val middleIndex = branch.getCircularPivotIndex(stops)
        if (middleIndex >= 0) {
            val stopIndex = stops.indexesOf { it.stopId == selectedStopId }.minByOrNull { (it - selectedStop).absoluteValue }
            if (stopIndex != null && stopIndex + 1 >= middleIndex) {
                var dest = stops.last().stop.name
                dest = LocalizedText(dest.en.remove(busTerminusEnRegex)).withBusDestinationQualifier(co)
                dest.let { if (prependTo) it.prependTo() else it } + branch.dest.extractCircularBracket()
            } else {
                resolvedDestWithBranch(prependTo, branch)
            }
        } else {
            resolvedDestWithBranch(prependTo, branch)
        }
    }
}

fun Route.resolvedDestWithBranchFormatted(prependTo: Boolean, branch: Route, selectedStop: Int, selectedStopId: String, context: AppContext, vararg style: FormattingTextContentStyle): LocalizedFormattedText {
    val co = co.firstCo()!!
    return if (!co.isBus || !branch.isCircular) {
        resolvedDestWithBranchFormatted(prependTo, branch, *style)
    } else {
        val stops = Registry.getInstance(context).getAllStops(routeNumber, idBound(co), co)
        val middleIndex = branch.getCircularPivotIndex(stops)
        if (middleIndex >= 0) {
            val stopIndex = stops.indexesOf { it.stopId == selectedStopId }.minByOrNull { (it - selectedStop).absoluteValue }
            if (stopIndex != null && stopIndex + 1 >= middleIndex) {
                var dest = stops.last().stop.name
                dest = LocalizedText(dest.en.remove(busTerminusEnRegex))
                dest.formatRouteDestination(co, prependTo, *style) + branch.dest.extractCircularBracket().asFormattedText(SmallSize, *style)
            } else {
                resolvedDestWithBranchFormatted(prependTo, branch, *style)
            }
        } else {
            resolvedDestWithBranchFormatted(prependTo, branch, *style)
        }
    }
}

val Route.isCircular: Boolean get() {
    val stops = stops[co.firstCo()]
    return stops != null && stops.size > 1 && stops.first() == stops.last()
}

fun LocalizedText.prependTo(): LocalizedText {
    return routeDestinationPrefix + this
}

fun LocalizedText.prependToFormatted(vararg style: FormattingTextContentStyle): LocalizedFormattedText {
    return routeDestinationPrefix.asFormattedText(SmallSize) + this.asFormattedText(*style)
}

fun DoubleArray.toCoordinates(): Coordinates {
    return Coordinates.fromArray(this)
}

fun DoubleArray.toCoordinatesOrNull(): Coordinates? {
    return if (size >= 2) Coordinates.fromArray(this) else null
}

fun Route.getRouteKey(context: AppContext): String? {
    return Registry.getInstance(context).getRouteKey(this)
}

fun String.asRoute(context: AppContext): Route? {
    return Registry.getInstance(context).findRouteByKey(this, null)
}

fun String.asStop(context: AppContext): Stop? {
    return Registry.getInstance(context).getStopById(this)
}

fun String.identifyStopCo(): Set<Operator> = setOf(Operator.BUSES)

fun LocalizedText.asFormattedText(vararg style: FormattingTextContentStyle): LocalizedFormattedText {
    return LocalizedFormattedText(en.asFormattedText(*style))
}

inline val RouteSearchResultEntry.uniqueKey: String get() {
    return when {
        this is StopIndexedRouteSearchResultEntry -> stopInfo?.let { "$routeKey:${it.stopId}:${stopInfoIndex}:${favouriteStopMode.toString()}" }?: routeKey
        stopInfo?.stopIndex != null -> stopInfo?.let { "$routeKey:${it.stopId}:${it.stopIndex}:${favouriteStopMode.toString()}" }?: routeKey
        else -> stopInfo?.let { "$routeKey:${it.stopId}:${favouriteStopMode.toString()}" }?: routeKey
    }
}

inline val CharSequence.operator: Operator get() = Operator.valueOf(toString())


data class FavouriteResolvedStop(val index: Int, val stopId: String, val stop: Stop, val route: Route)

fun FavouriteRouteStop.asResolvedStop(): FavouriteResolvedStop {
    return FavouriteResolvedStop(index, stopId, stop, route)
}

inline fun FavouriteRouteStop.resolveStop(context: AppContext, originGetter: () -> Coordinates?): FavouriteResolvedStop {
    if (favouriteStopMode == FavouriteStopMode.FIXED) {
        return FavouriteResolvedStop(index, stopId, stop, route)
    }
    val origin = originGetter.invoke()?: return FavouriteResolvedStop(index, stopId, stop, route)
    return Registry.getInstance(context).getAllStops(route.routeNumber, route.idBound(co), co)
        .withIndex()
        .minBy { it.value.stop.location.distance(origin) }
        .let { FavouriteResolvedStop(it.index + 1, it.value.stopId, it.value.stop, it.value.route) }
}

inline fun List<FavouriteRouteStop>.resolveStops(context: AppContext, originGetter: () -> Coordinates?): List<Pair<FavouriteRouteStop, FavouriteResolvedStop?>> {
    if (isEmpty()) {
        return emptyList()
    }
    if (any { it.favouriteStopMode == FavouriteStopMode.FIXED }) {
        return map { it to FavouriteResolvedStop(it.index, it.stopId, it.stop, it.route) }
    }
    val origin = originGetter.invoke()?: this[0].stop.location
    val eachAllStop = map { Registry.getInstanceNoUpdateCheck(context).getAllStops(it.route.routeNumber, it.route.idBound(it.co), it.co) }
    val closestStop = eachAllStop.flatten().minBy { it.stop.location.distance(origin) }
    return eachAllStop.withIndex().map { (index, allStops) ->
        allStops.withIndex()
            .map { it.value.stop.location.distance(closestStop.stop.location) to it }
            .minBy { it.first }
            .let { this[index] to (if (it.first <= 0.15) FavouriteResolvedStop(it.second.index + 1, it.second.value.stopId, it.second.value.stop, it.second.value.route) else null) }
    }
}

val Operator.flatFare: String? get() = if (this === Operator.BUSES) "£1.85" else null

inline fun Collection<Operator>.firstCo(): Operator? {
    return Operator.values().firstOrNull { contains(it) }
}

enum class RemarkType {
    RAW, LABEL_MAIN_BRANCH, LABEL_ALL, LABEL_ALL_AND_MAIN
}

sealed interface RouteDifference {
    fun displayText(stopList: Map<String, Stop>): LocalizedText
}
data object RouteDifferenceMain: RouteDifference {
    override fun displayText(stopList: Map<String, Stop>): LocalizedText {
        return LocalizedText.EMPTY
    }
}
data object RouteDifferenceUnknown: RouteDifference {
    override fun displayText(stopList: Map<String, Stop>): LocalizedText {
        return "Regular Alt. Route".asLocalizedText()
    }
}
data class RouteDifferenceDestination(
    val destinationName: LocalizedText
): RouteDifference {
    override fun displayText(stopList: Map<String, Stop>): LocalizedText {
        return ("To ".asLocalizedText()) + destinationName
    }
}
data class RouteDifferenceOrigin(
    val originName: LocalizedText
): RouteDifference {
    override fun displayText(stopList: Map<String, Stop>): LocalizedText {
        return ("From ".asLocalizedText()) + originName + ("".asLocalizedText())
    }
}
data class RouteDifferenceVia(
    val viaDiff: List<List<String>>
): RouteDifference {
    override fun displayText(stopList: Map<String, Stop>): LocalizedText {
        return viaDiff.asSequence().mapNotNull {
            when (it.size) {
                0 -> null
                1 -> stopList[it.first()]!!.name
                else -> stopList[it.first()]!!.name + (" to ".asLocalizedText()) + stopList[it.last()]!!.name
            }
        }.distinct().joinLocalizedText(", ".asLocalizedText(), "Via ".asLocalizedText())
    }
}
data class RouteDifferenceOmit(
    val omitDiff: List<List<String>>
): RouteDifference {
    override fun displayText(stopList: Map<String, Stop>): LocalizedText {
        return omitDiff.asSequence().mapNotNull {
            when (it.size) {
                0 -> null
                1 -> stopList[it.first()]!!.name
                else -> stopList[it.first()]!!.name + (" to ".asLocalizedText()) + stopList[it.last()]!!.name
            }
        }.distinct().joinLocalizedText(", ".asLocalizedText(), "Omit ".asLocalizedText())
    }
}
data class RouteDifferenceViaFirst(
    val firstVia: LocalizedText
): RouteDifference {
    override fun displayText(stopList: Map<String, Stop>): LocalizedText {
        return ("Via ".asLocalizedText()) + firstVia + (" first".asLocalizedText())
    }
}

fun Collection<RouteDifference>.displayText(allStops: List<String>, stopList: Map<String, Stop>): LocalizedText {
    val diff = distinct()
    if (diff.size == 1) return diff.first().displayText(stopList)
    return buildList {
        diff.asSequence().filterIsInstance<RouteDifferenceMain>().forEach { add(it.displayText(stopList)) }
        diff.asSequence().filterIsInstance<RouteDifferenceDestination>().forEach { add(it.displayText(stopList)) }
        diff.asSequence().filterIsInstance<RouteDifferenceOrigin>().forEach { add(it.displayText(stopList)) }
        diff.filterIsInstance<RouteDifferenceVia>().let { f ->
            if (f.isNotEmpty()) {
                add(RouteDifferenceVia(f.asSequence().flatMap { it.viaDiff }.toList().mergeSequences(allStops)).displayText(stopList))
            }
        }
        diff.filterIsInstance<RouteDifferenceOmit>().let { f ->
            if (f.isNotEmpty()) {
                add(RouteDifferenceOmit(f.asSequence().flatMap { it.omitDiff }.toList().mergeSequences(allStops)).displayText(stopList))
            }
        }
        diff.asSequence().filterIsInstance<RouteDifferenceViaFirst>().forEach { add(it.displayText(stopList)) }
    }.joinLocalizedText(" ".asLocalizedText())
}

fun Route.findDifference(mainRoute: Route, stopList: Map<String, Stop>, definitiveMain: Boolean): RouteDifference {
    val co = bound.keys.firstCo()?: throw RuntimeException()
    return when {
        mainRoute.stops[co]?.last() != stops[co]?.last() -> RouteDifferenceDestination(dest)
        mainRoute.stops[co]?.first() != stops[co]?.first() -> RouteDifferenceOrigin(orig)
        else -> {
            val mainRouteStops = mainRoute.stops[co]!!
            val routeStops = stops[co]!!

            val mainRouteFirstStop = stopList[mainRouteStops.first()]!!.name
            val mainRouteLastStop = stopList[mainRouteStops.last()]!!.name
            val routeFirstStop = stopList[routeStops.first()]!!.name
            val routeLastStop = stopList[routeStops.last()]!!.name

            when {
                mainRouteLastStop.en != routeLastStop.en -> RouteDifferenceDestination(routeLastStop)
                mainRouteFirstStop.en != routeFirstStop.en -> RouteDifferenceOrigin(routeFirstStop)
                else -> {
                    val viaDiff = if (routeStops.none { x -> !mainRouteStops.contains(x) }) emptyList() else routeStops.differenceSequence(mainRouteStops)
                    if (viaDiff.isNotEmpty()) {
                        RouteDifferenceVia(viaDiff)
                    } else {
                        val omitDiff = if (mainRouteStops.none { x -> !routeStops.contains(x) }) emptyList() else mainRouteStops.differenceSequence(routeStops)
                        if (omitDiff.isNotEmpty()) {
                            RouteDifferenceOmit(omitDiff)
                        } else {
                            val orderDiff = outOfOrderSequence(mainRouteStops, routeStops)
                            if (orderDiff.isNotEmpty()) {
                                val (diff, shuffled, isViaLater) = orderDiff.first()
                                if (diff.isNotEmpty() && shuffled.isNotEmpty()) {
                                    RouteDifferenceViaFirst(if (isViaLater) {
                                        if (mainRouteFirstStop.en == mainRouteLastStop.en) {
                                            val matching = mainRoute.dest.en.replace(circularBracketRegex, "")
                                            shuffled.asSequence()
                                                .map { stopList[it]!!.name }
                                                .filter { it.en.contains(matching) }
                                                .minByOrNull { it.en.editDistance(matching) }
                                                ?: stopList[shuffled.first()]!!.name
                                        } else {
                                            stopList[shuffled.first()]!!.name
                                        }
                                    } else {
                                        stopList[diff.first()]!!.name
                                    })
                                } else {
                                    if (definitiveMain) RouteDifferenceUnknown else RouteDifferenceMain
                                }
                            } else {
                                if (definitiveMain) RouteDifferenceUnknown else RouteDifferenceMain
                            }
                        }
                    }
                }
            }
        }
    }
}

fun Route.resolveSpecialRemark(context: AppContext, labelType: RemarkType = RemarkType.RAW): LocalizedText {
    return cache("resolveSpecialRemark", this, labelType) {
        val co = bound.keys.firstCo()?: throw RuntimeException()
        val bound = idBound(co)
        val (routeList, stopList) = Registry.getInstance(context).let { it.getAllBranchRoutes(routeNumber, bound, co) to it.getStopList() }
        val allStops by lazy { Registry.getInstance(context).getAllStops(routeNumber, bound, co).map { it.stopId } }
        val timetable = routeList.createTimetable(null) { LocalizedText.EMPTY }
        val proportions = mapOf(routeList.first() to 1F)
        val mainRoute = proportions.maxBy { it.value }.takeIf { (_, v) -> v > 0.9F }?.key?: routeList.first()
        if (proportions[mainRoute]?.let { it > 0.4F } == true) {
            val remark = if (this != mainRoute) {
                buildList {
                    for (branch in routeList.sortedBy { proportions[it]?: 0F }) {
                        if (this@resolveSpecialRemark != branch) {
                            add(findDifference(branch, stopList, true))
                        }
                    }
                }.displayText(allStops, stopList)
            } else {
                RouteDifferenceMain.displayText(stopList)
            }
            when (labelType) {
                RemarkType.RAW -> remark
                RemarkType.LABEL_MAIN_BRANCH -> remark.let {
                    if (it.isNotBlank()) {
                        it
                    } else {
                        "Normal Route".asLocalizedText()
                    }
                }
                RemarkType.LABEL_ALL, RemarkType.LABEL_ALL_AND_MAIN -> remark.let {
                    if (it.isNotBlank()) {
                        val entries = timetable.values.asSequence().flatten().filter { e -> e.route == this }.toList()
                        it + when {
                            entries.isNotEmpty() && entries.all { l -> l.within(LocalTime(5, 0), LocalTime(10, 0)) } -> " - Morning Peak Special".asLocalizedText()
                            entries.isNotEmpty() && entries.all { l -> l.within(LocalTime(16, 30), LocalTime(21, 0)) } -> " - Evening Peak Special".asLocalizedText()
                            else -> " - Special".asLocalizedText()
                        }
                    } else {
                        if (labelType == RemarkType.LABEL_ALL) {
                            "Normal Route".asLocalizedText()
                        } else {
                            resolvedDest(true) + (" - Normal Route".asLocalizedText())
                        }
                    }
                }
            }
        } else {
            val remark = buildList {
                for (branch in routeList.sortedBy { proportions[it]?: 0F }) {
                    if (this@resolveSpecialRemark != branch) {
                        add(findDifference(branch, stopList, false))
                    }
                }
            }.displayText(allStops, stopList)
            when (labelType) {
                RemarkType.RAW -> remark
                RemarkType.LABEL_MAIN_BRANCH, RemarkType.LABEL_ALL, RemarkType.LABEL_ALL_AND_MAIN -> remark.let {
                    val extra = if (routeList.size != 2) {
                        LocalizedText.EMPTY
                    } else {
                        val entries = timetable.values.asSequence().flatten().filter { e -> e.route == this }.toList()
                        when {
                            entries.isNotEmpty() && entries.all { l -> l.within(LocalTime(5, 0), LocalTime(13, 0)) } -> "AM Service".asLocalizedText()
                            entries.isNotEmpty() && entries.all { l -> l.within(LocalTime(11, 30), LocalTime(1, 0)) } -> "PM Service".asLocalizedText()
                            else -> LocalizedText.EMPTY
                        }
                    }
                    if (it.isNotBlank()) {
                        it + extra.let { e -> if (e.isBlank()) e else " - ".asLocalizedText() + e }
                    } else {
                        extra
                    }
                }
            }
        }
    }
}

sealed interface SpecialRouteAlerts {
    data object AlightingStop : SpecialRouteAlerts
    data object CheckRoute : SpecialRouteAlerts
    data object CheckDest : SpecialRouteAlerts
    data class SpecialDest(val routes: List<Route>) : SpecialRouteAlerts
}

fun StopIndexedRouteSearchResultEntry.getSpecialRouteAlerts(context: AppContext): Set<SpecialRouteAlerts> {
    val isAlightingStop = if (co.isBus) {
        val allStops = cachedAllStops?: Registry.getInstance(context).getAllStops(route!!.routeNumber, route!!.idBound(co), co)
        val branches = allStops.getOrNull(stopInfoIndex - 1)?.branchIds
        if (branches == null) {
            false
        } else {
            val branchStops = branches.associateWith { b ->
                allStops.mapIndexedNotNull { i, e -> if (e.branchIds.contains(b)) ((i + 1) to e) else null }
            }
            branchStops.isNotEmpty() && branchStops.values.all {
                when {
                    it.last().first == stopInfoIndex -> true
                    it.first().second.stopId == stopInfo?.stopId -> false
                    else -> false
                }
            }
        }
    } else {
        false
    }
    return if (isAlightingStop) {
        buildSet {
            addAll(route!!.getSpecialRouteAlerts(context))
            add(SpecialRouteAlerts.AlightingStop)
        }
    } else {
        route!!.getSpecialRouteAlerts(context)
    }
}

fun Route.getSpecialRouteAlerts(context: AppContext): Set<SpecialRouteAlerts> {
    if (co.firstCo()!!.isTrain) return emptySet()
    val branches = cache("getSpecialRouteAlerts", routeGroupKey) {
        Registry.getInstance(context).getAllBranchRoutes(routeNumber, idBound, co.firstCo()!!)
    }
    val status = branches.currentBranchStatus(currentLocalDateTime(), context, false)
    return buildSet {
        val nonInactiveRoutes = status.filter { (_, v) -> v.activeness > 1 }
        if (nonInactiveRoutes.size > 1) {
            add(SpecialRouteAlerts.CheckRoute)
            if (nonInactiveRoutes.asSequence().mapNotNull { (k) -> k.stops[k.co.firstCo()!!]?.lastOrNull() }.distinct().any(2)) {
                add(SpecialRouteAlerts.CheckDest)
            }
        }
        val activeRoutes = status.asSequence()
            .filter { (_, v) -> v == RouteBranchStatus.ACTIVE }
            .distinctBy { (k) -> k.stops[k.co.firstCo()!!]?.lastOrNull() }
            .map { (k) -> k }
            .toList()
        if (activeRoutes.size > 1) {
            add(SpecialRouteAlerts.SpecialDest(activeRoutes))
        }
    }
}

fun FavouriteRouteStop.sameAs(stopId: String, co: Operator, index: Int, stop: Stop, route: Route): Boolean {
    if (this.co !== co) return false
    if (this.route.routeNumber != route.routeNumber) return false
    val railGroup = this.route.londonRailListKey(co)
    if (railGroup != null) {
        if (railGroup != route.londonRailListKey(co)) return false
    } else if (this.route.bound[co] != route.bound[co]) return false
    if (this.favouriteStopMode == FavouriteStopMode.FIXED) {
        return if (this.index != index || this.stopId != stopId) {
            false
        } else {
            this.stop.name.en == stop.name.en
        }
    }
    return true
}

infix fun Route?.similarTo(other: Route?): Boolean {
    if (this == other) return true
    if (this == null || other == null) return false
    if (routeNumber != other.routeNumber) return false
    if (!co.containsAll(other.co) && !other.co.containsAll(co)) return false
    return true
}

fun Route.getDeepLink(context: AppContext, stopId: String?, stopIndex: Int?): String {
    var link = "${BASE_URL}/route/${getRouteKey(context)?.encodeURLPathPart()}"
    if (stopId != null) {
        link += "/$stopId%2C${stopIndex?: 0}"
    }
    return link
}

fun Route.getShareLink(context: AppContext, stopId: String, stopIndex: Int): String {
    return getDeepLink(context, stopId, stopIndex)
}

fun RouteSearchResultEntry.getDeepLink(): String {
    var link = "${BASE_URL}/route/${routeKey.encodeURLPathPart()}"
    if (stopInfo != null) {
        link += "/${stopInfo!!.stopId}"
    }
    return link
}

fun StopIndexedRouteSearchResultEntry.getDeepLink(): String {
    var link = "${BASE_URL}/route/${routeKey.encodeURLPathPart()}"
    if (stopInfo != null) {
        link += "/${stopInfo!!.stopId}%2C$stopInfoIndex"
    }
    return link
}

private val numberExtractRegex = "[0-9]+".toRegex()

val routeNumberComparator: Comparator<String> = Comparator { a, b ->
    val matchA = numberExtractRegex.find(a)
    val matchB = numberExtractRegex.find(b)
    val diff = (matchA?.range?.start?: Int.MAX_VALUE).compareTo(matchB?.range?.start?: Int.MAX_VALUE)
    if (diff != 0) diff else (matchA?.value?.toIntOrNull()?: Int.MAX_VALUE).compareTo(matchB?.value?.toIntOrNull()?: Int.MAX_VALUE)
}

fun String.compareRouteNumber(other: String): Int {
    val diff = routeNumberComparator.compare(this, other)
    return if (diff == 0) compareTo(other) else diff
}

val routeComparatorRouteNumberFirst: Comparator<Route> = compareBy<Route, String>(routeNumberComparator) {
    it.routeNumber
}.thenBy {
    it.routeNumber
}.thenByDescending {
    if (it.co.firstCo()!!.isTrain) it.bound[it.co.firstCo()!!] else ""
}.thenBy {
    it.co.firstCo()!!
}.thenBy {
    it.serviceType.toIntOrElse()
}.thenByDescending {
    it.bound[it.co.firstCo()!!]
}

val routeComparator: Comparator<Route> = compareBy<Route> {
    it.co.firstCo()!!
}.thenByDescending {
    if (it.co.firstCo()!!.isTrain) it.bound[it.co.firstCo()!!] else ""
}.thenBy(routeNumberComparator) {
    it.routeNumber
}.thenBy {
    it.routeNumber
}.thenBy {
    it.serviceType.toIntOrElse()
}.thenByDescending {
    it.bound[it.co.firstCo()!!]
}

fun RouteSearchResultEntry.findReverse(context: AppContext): RouteSearchResultEntry? {
    route?.londonRailGroup(co)?.let { group ->
        val reverse = if (group.startsWith("inbound")) "outbound" else "inbound"
        val key = reverse + group.removePrefix(group.substringBefore(':'))
        return Registry.getInstance(context).findRoutes(route!!.routeNumber, true) { _, other, operator ->
            operator == co && other.londonRailGroup(co) == key
        }.firstOrNull()
    }
    return when {
        co.isRail -> {
            val stops = route!!.stops[co]?.takeIf { it.size > 1 }?: return null
            val firstId = stops.first()
            val lastId = stops.last()
            val first = firstId.asStop(context)!!.location
            val last = lastId.asStop(context)!!.location
            val predicate: (String, Route, Operator) -> Boolean = predicate@{ _, r, c ->
                if (co != c) return@predicate false
                val routeStops = r.stops[c]?.takeIf { it.size > 1 }?: return@predicate false
                val routeFirstStopId = routeStops.first()
                val routeLastStopId = routeStops.last()
                if (routeFirstStopId == lastId && routeLastStopId == firstId) return@predicate true
                if (routeFirstStopId.asStop(context)!!.location.distance(last) >= 0.3F) return@predicate false
                return@predicate routeLastStopId.asStop(context)!!.location.distance(first) < 0.3F
            }
            Registry.getInstance(context).findRoutes(route!!.routeNumber, true, predicate).firstOrNull()
        }
        else -> Registry.getInstance(context).findRoutes(route!!.routeNumber, true) { _, r, c ->
            co == c && r.bound[co] != route!!.bound[co]
        }.firstOrNull()
    }
}

fun Route.findSimilarRoutes(co: Operator, context: AppContext): List<RouteSearchResultEntry> {
    val registry = Registry.getInstance(context)
    val stops = stops[co]?.takeIf { it.isNotEmpty() }.orEmpty()
    val equality: (String, String) -> Boolean = { a, b ->
        a == b || a.asStop(context)!!.location.distance(b.asStop(context)!!.location) < 0.3
    }
    val similarities = mutableMapOf<String, Float>()
    return registry.findRoutes("", false) { _, r, c ->
        if (c != co) return@findRoutes false
        if (r.routeNumber == routeNumber) return@findRoutes false
        val s = r.stops[c]?.takeIf { it.isNotEmpty() }?: return@findRoutes false
        val simA = stops.sequenceSimilarity(s, equality)
        val simB = s.sequenceSimilarity(stops, equality)
        if (simA > 0.7F || simB > 0.5F) {
            val key = r.routeGroupKey(c)
            similarities[key] = max(simA, simB).coerceAtLeast(similarities[key]?: 0F)
            true
        } else {
            false
        }
    }.sortedWith(compareBy<RouteSearchResultEntry> {
        routeNumber.firstOrNull()?.takeIf { c -> c.isLetter() } != it.route!!.routeNumber.firstOrNull()?.takeIf { c -> c.isLetter() }
    }.thenBy {
        routeNumber.lastOrNull()?.takeIf { c -> c.isLetter() } != it.route!!.routeNumber.lastOrNull()?.takeIf { c -> c.isLetter() }
    }.thenBy {
        similarities.getOrPut(it.route!!.routeGroupKey(it.co)) {
            val s = it.route!!.stops[it.co]?.takeIf { s -> s.isNotEmpty() }?: listOf(element = "----")
            max(stops.sequenceSimilarity(s, equality), s.sequenceSimilarity(stops, equality))
        }
    })
}

fun List<StopIndexedRouteSearchResultEntry>.identifyGeneralDirections(context: AppContext): Map<GeneralDirection, List<StopIndexedRouteSearchResultEntry>> {
    val registry = Registry.getInstance(context)
    val axisDeviations: MutableMap<String, MutableMap<GeneralDirectionAxis, MutableList<Double>>> = mutableMapOf()
    val map: MutableMap<StopIndexedRouteSearchResultEntry, Double> = mutableMapOf()
    for (entry in this@identifyGeneralDirections) {
        val originStop = entry.stopInfo?: continue
        val origin = originStop.data?.location?: continue
        val stops = entry.route?.stops?.get(entry.co)?: continue
        val stopIndex = stops.indexOfFirst { it == originStop.stopId }.takeIf { it >= 0 }?: continue
        val nextStop = stops.getOrNull(stopIndex + 1)?.asStop(context)?.location
        val (direction, bearing) = if (nextStop == null) {
            val previousStop = stops.getOrNull(stopIndex - 1)?.asStop(context)?.location?: continue
            val bearing = previousStop.bearingTo(origin)
            bearing.toGeneralDirection().opposite to bearing
        } else {
            val bearing = nextStop.bearingTo(origin)
            bearing.toGeneralDirection() to bearing
        }
        val deviation = direction.deviation(bearing)
        map[entry] = bearing
        registry.findEquivalentStops(originStop.stopId, 0.3).forEach {
            axisDeviations.getOrPut(it.stopId) { mutableMapOf() }.getOrPut(direction.axis) { mutableListOf() }.add(deviation)
        }
    }
    val axisDeviationsResult: Map<String, GeneralDirectionAxis> = axisDeviations.mapValues { (_, v) ->
        v.minBy { (_, d) -> d.asSequence().map { it.absoluteValue }.average() }.key
    }
    val result: MutableMap<GeneralDirection, MutableList<StopIndexedRouteSearchResultEntry>> = mutableMapOf()
    for ((entry, bearing) in map) {
        val axis = axisDeviationsResult[entry.stopInfo?.stopId]?.directions?: GeneralDirection.entries
        val direction = bearing.toGeneralDirection(axis)
        result.getOrPut(direction) { mutableListOf() }.add(entry)
    }
    return result.asSequence().sortedBy { (k) -> k }.associate { (k, v) -> k to v }
}

val nightRouteNumberRegex = "(?i)N[0-9].*|.*[0-9]N".toRegex()

fun String.isRouteNumberNight(): Boolean = nightRouteNumberRegex.matches(this)

fun calculateServiceTimeCategory(routeNumber: String, co: Operator, timetableCalculate: () -> ServiceTimeCategory): ServiceTimeCategory {
    return if (co.isBus && routeNumber.isRouteNumberNight()) {
        ServiceTimeCategory.NIGHT
    } else {
        timetableCalculate.invoke()
    }
}

enum class NextBusTextDisplayMode {
    FULL, COMPACT
}

fun Registry.NextBusPosition?.getDisplayText(
    allStops: List<Registry.StopData>,
    mode: NextBusTextDisplayMode
): FormattedText? {
    return this?.let { (_, nextStopId, nextStopTime, type, stopsCount) ->
        if (stopsCount <= 0) return@let null
        val nextStopIndex = allStops.indexOfFirst { it.stopId == nextStopId }
        if (nextStopIndex < 0) return@let null
        val nextStop = allStops[nextStopIndex].stop
        buildFormattedString {
            if (nextStopTime > 0) {
                when (type) {
                    Registry.NextBusStatusType.ARRIVING -> {
                        when (mode) {
                            NextBusTextDisplayMode.FULL -> {
                                append("Next Bus is ")
                                append("$nextStopTime ${minuteUnit(nextStopTime)}", BoldStyle)
                                append(" to ")
                            }
                            NextBusTextDisplayMode.COMPACT -> {
                                append("Next Bus on route to ")
                            }
                        }
                    }
                    Registry.NextBusStatusType.DEPARTING -> {
                        when (mode) {
                            NextBusTextDisplayMode.FULL -> {
                                append("Next Bus will depart in ")
                                append("$nextStopTime ${minuteUnit(nextStopTime)}", BoldStyle)
                                append(" from ")
                            }
                            NextBusTextDisplayMode.COMPACT -> {
                                append("Next Bus to depart from ")
                            }
                        }
                    }
                }
            } else {
                append("Next Bus is at ")
            }
            append(nextStop.name.en, BoldStyle)
            if (type == Registry.NextBusStatusType.ARRIVING) {
                append(" (")
                append("$stopsCount", BoldStyle)
                when (mode) {
                    NextBusTextDisplayMode.FULL -> append(" stops left)")
                    NextBusTextDisplayMode.COMPACT -> append(" stops)")
                }
            }
        }
    }
}
