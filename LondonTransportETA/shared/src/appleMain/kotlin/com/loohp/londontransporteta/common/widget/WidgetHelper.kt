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

package com.loohp.londontransporteta.common.widget

import co.touchlab.stately.collections.ConcurrentMutableList
import com.loohp.londontransporteta.common.objects.Coordinates
import com.loohp.londontransporteta.common.objects.FavouriteResolvedStop
import com.loohp.londontransporteta.common.objects.FavouriteRouteStop
import com.loohp.londontransporteta.common.objects.FavouriteStopMode
import com.loohp.londontransporteta.common.objects.JsonWidgetPrecomputedData
import com.loohp.londontransporteta.common.objects.Route
import com.loohp.londontransporteta.common.objects.WidgetPrecomputedData
import com.loohp.londontransporteta.common.objects.WidgetStopData
import com.loohp.londontransporteta.common.objects.isBus
import com.loohp.londontransporteta.common.objects.Operator
import com.loohp.londontransporteta.common.objects.asLocalizedText
import com.loohp.londontransporteta.common.objects.formatRouteDestination
import com.loohp.londontransporteta.common.utils.FormattedText
import com.loohp.londontransporteta.common.utils.LocationPriority
import com.loohp.londontransporteta.common.utils.currentBranchStatus
import com.loohp.londontransporteta.common.utils.currentLocalDateTime
import com.loohp.londontransporteta.common.utils.nextLocalDateTimeAfter
import com.loohp.londontransporteta.common.utils.pad
import com.loohp.londontransporteta.common.utils.remove
import com.loohp.londontransporteta.common.utils.toggleCache
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UnsafeNumber
import kotlinx.cinterop.convert
import kotlinx.cinterop.useContents
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.toNSDateComponents
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLLocationAccuracy
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedAlways
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedWhenInUse
import platform.CoreLocation.kCLLocationAccuracyBest
import platform.CoreLocation.kCLLocationAccuracyBestForNavigation
import platform.CoreLocation.kCLLocationAccuracyHundredMeters
import platform.CoreLocation.kCLLocationAccuracyNearestTenMeters
import platform.Foundation.NSCalendar
import platform.Foundation.NSDateComponents
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSDateFormatterNoStyle
import platform.Foundation.NSDateFormatterShortStyle
import platform.Foundation.NSError
import platform.Foundation.NSLocale
import platform.Foundation.NSProcessInfo
import platform.Foundation.currentLocale
import platform.Foundation.isiOSAppOnMac
import platform.darwin.NSObject
import kotlin.native.runtime.GC
import kotlin.native.runtime.NativeRuntimeApi


@OptIn(NativeRuntimeApi::class)
fun restrictHeapSize(bytes: Long) {
    GC.autotune = false
    GC.targetHeapBytes = bytes
    toggleCache(false)
    GC.collect()
}

data class WidgetLineEntry(
    val date: NSDateComponents? = null,
    val text: String? = null
)

fun LocalDateTime.toWidgetLineEntry(): WidgetLineEntry {
    return WidgetLineEntry(date = toNSDateComponents())
}

fun String.toWidgetLineEntry(): WidgetLineEntry {
    return WidgetLineEntry(text = this)
}

data class ExtendedWidgetData(
    private val etaLines: List<WidgetLineEntry>,
    val hasServices: Boolean,
    val resolvedStopName: String,
    val resolvedDestName: String,
    val closestStopLabel: String,
    val lastUpdatedLabel: String
) {
    fun getEtaLines(size: Int): List<WidgetLineEntry> {
        return etaLines.subList(0, size.coerceAtMost(etaLines.size))
    }
}

private fun FavouriteRouteStop.resolveStopWidget(stops: List<WidgetStopData>, branches: List<Route>, originGetter: () -> Coordinates?): FavouriteResolvedStop {
    if (favouriteStopMode == FavouriteStopMode.FIXED) {
        return FavouriteResolvedStop(index, stopId, stop, route)
    }
    val origin = originGetter.invoke()?: return FavouriteResolvedStop(index, stopId, stop, route)
    return stops
        .withIndex()
        .minBy { it.value.stop.location.distance(origin) }
        .let { FavouriteResolvedStop(it.index + 1, it.value.stopId, it.value.stop, branches.getOrElse(it.value.route) { branches.first() }) }
}

fun formatWidgetDestination(destination: String, operatorName: String): FormattedText {
    val operator = Operator.BUSES.takeIf { it.name == operatorName }
    return destination.asLocalizedText().formatRouteDestination(operator, prependTo = false).en
}

fun LocalDateTime.formatTimeWidget(): String {
    return toNSDateComponents().formatTimeWidget()
}

@OptIn(UnsafeNumber::class, ExperimentalForeignApi::class)
fun NSDateComponents.formatTimeWidget(): String {
    return NSCalendar.currentCalendar.dateFromComponents(this)?.let {
        NSDateFormatter().apply {
            locale = NSLocale.currentLocale
            dateStyle = NSDateFormatterNoStyle.convert()
            timeStyle = NSDateFormatterShortStyle.convert()
        }.stringFromDate(it)
    }?: "${hour.convert<Int>().pad(2)}:${minute.convert<Int>().pad(2)}"
}

expect fun CLLocationManager.authorizedForWidgetUpdates(): Boolean

private fun getGPSLocationAppleWidget(
    objectPreferenceStore: MutableList<Any>,
    priority: LocationPriority = LocationPriority.ACCURATE
): Deferred<Coordinates?> {
    val defer = CompletableDeferred<Coordinates?>()
    CoroutineScope(Dispatchers.Main).launch {
        val locationManager = CLLocationManager()
        when (locationManager.authorizationStatus) {
            kCLAuthorizationStatusAuthorizedWhenInUse, kCLAuthorizationStatusAuthorizedAlways -> {
                if (locationManager.authorizedForWidgetUpdates()) {
                    val delegate = object : NSObject(), CLLocationManagerDelegateProtocol {
                        override fun locationManager(manager: CLLocationManager, didUpdateLocations: List<*>) {
                            val location = didUpdateLocations.lastOrNull() as? CLLocation
                            if (location != null) {
                                defer.complete(location.toCoordinates())
                            } else {
                                defer.complete(null)
                            }
                            locationManager.stopUpdatingLocation()
                            objectPreferenceStore.remove(locationManager)
                            objectPreferenceStore.remove(this)
                        }

                        override fun locationManager(manager: CLLocationManager, didFailWithError: NSError) {
                            defer.complete(null)
                            objectPreferenceStore.remove(locationManager)
                            objectPreferenceStore.remove(this)
                        }
                    }
                    objectPreferenceStore.add(locationManager)
                    objectPreferenceStore.add(delegate)

                    locationManager.delegate = delegate
                    locationManager.desiredAccuracy = priority.toCLLocationAccuracy()
                    locationManager.requestLocation()
                } else {
                    defer.complete(null)
                }
            }
            else -> defer.complete(null)
        }
    }
    return defer
}

@OptIn(ExperimentalForeignApi::class)
fun CLLocation.toCoordinates(): Coordinates {
    return coordinate.useContents { Coordinates(latitude, longitude) }
}

fun LocationPriority.toCLLocationAccuracy(): CLLocationAccuracy {
    return if (NSProcessInfo.processInfo.isiOSAppOnMac()) {
        when (this) {
            LocationPriority.MOST_ACCURATE -> kCLLocationAccuracyBestForNavigation
            else -> kCLLocationAccuracyBest
        }
    } else {
        when (this) {
            LocationPriority.FASTEST -> kCLLocationAccuracyHundredMeters
            LocationPriority.FASTER -> kCLLocationAccuracyNearestTenMeters
            LocationPriority.ACCURATE -> kCLLocationAccuracyBest
            LocationPriority.MOST_ACCURATE -> kCLLocationAccuracyBestForNavigation
        }
    }
}

@OptIn(NativeRuntimeApi::class)
fun buildPreviewWidgetData(destName: String): ExtendedWidgetData {
    try {
        val now = currentLocalDateTime()
        return ExtendedWidgetData(
            etaLines = listOf(
                LocalTime(9, 0).nextLocalDateTimeAfter(now).toWidgetLineEntry(),
                LocalTime(9, 15).nextLocalDateTimeAfter(now).toWidgetLineEntry(),
                LocalTime(9, 30).nextLocalDateTimeAfter(now).toWidgetLineEntry()
            ),
            hasServices = false,
            resolvedStopName = "",
            resolvedDestName = destName,
            closestStopLabel = "",
            lastUpdatedLabel = ""
        )
    } finally {
        GC.collect()
    }
}

@OptIn(NativeRuntimeApi::class)
fun buildWidgetData(precomputedData: String): ExtendedWidgetData {
    try {
        val widgetPrecomputedData = JsonWidgetPrecomputedData.decodeFromString<WidgetPrecomputedData>(precomputedData)
        GC.collect()
        val language = widgetPrecomputedData.language
        val objectPreferenceStore = ConcurrentMutableList<Any>()
        var hasLocation = false
        val resolved = widgetPrecomputedData.fav.resolveStopWidget(widgetPrecomputedData.allStops, widgetPrecomputedData.allBranches) {
            runBlocking { withTimeoutOrNull(10000) {
                getGPSLocationAppleWidget(objectPreferenceStore).await().apply { hasLocation = this != null }
            } }
        }
        objectPreferenceStore.clear()
        val route = resolved.route
        val resolvedStopName = if (widgetPrecomputedData.co.isBus) {
            "${resolved.index}. ${resolved.stop.name[language]}"
        } else {
            resolved.stop.name[language]
        }
        val currentBranch = widgetPrecomputedData.allBranches
            .currentBranchStatus(currentLocalDateTime()) { null }
            .asSequence()
            .sortedByDescending { it.value.activeness }
            .first()
            .key
        GC.collect()
        val resolvedDestName = currentBranch.dest[language]
        GC.collect()
        val widgetResults = getEtaWidget(resolved.stopId, resolved.index, widgetPrecomputedData.co, route, widgetPrecomputedData)
        val etaLines = widgetResults.lines.takeIf { it.isNotEmpty() }?: listOf(element = ("No scheduled departures").toWidgetLineEntry())
        val hasServices = widgetResults.hasServices
        val closestStopLabel = if (hasLocation) {
            " - Closest"
        } else {
            " - No Location"
        }
        val lastUpdatedLabel = ("Last Updated: ") + currentLocalDateTime().formatTimeWidget()
        GC.collect()
        return ExtendedWidgetData(etaLines, hasServices, resolvedStopName, resolvedDestName, closestStopLabel, lastUpdatedLabel)
    } finally {
        GC.collect()
    }
}