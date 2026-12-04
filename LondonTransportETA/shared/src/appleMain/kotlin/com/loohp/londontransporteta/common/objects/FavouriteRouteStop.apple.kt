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
import com.loohp.londontransporteta.common.objects.isCircular
import com.loohp.londontransporteta.common.shared.Registry
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.common.utils.ColorContentStyle
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put


actual val FavouriteRouteStop.platformDisplayInfo: JsonObject? get() = buildJsonObject {
    put("routeNumber", co.getDisplayRouteNumber(route.routeNumber, false))
    put("co", co.name)
    put("coDisplay", buildJsonArray {
        co.getDisplayFormattedName(route.routeNumber, Shared.language).content.forEach {
            add(buildJsonObject {
                put("string", it.string)
                it.style.asSequence().filterIsInstance<ColorContentStyle>().firstOrNull()?.let { style ->
                    put("color", style.color)
                }
            })
        }
    })
    put("prependTo", routeDestinationPrefix[Shared.language])
    route.resolvedDest(false).let {
        put("dest", it[Shared.language])
    }
    if (route.isCircular) {
        put("coSpecialRemark", "From ${route.orig.en}")
    } else {
        co.getRouteRemarks(appContextForWidget, route.routeNumber)?.let {
            put("coSpecialRemark", it[Shared.language])
        }
    }
    if (favouriteStopMode == FavouriteStopMode.FIXED) {
        put("secondLine", if (co.isTrain) stop.name[Shared.language] else "${index}. ${stop.name[Shared.language]}")
    }
    put("deeplink", route.getDeepLink(appContextForWidget, stopId, index))
    put("precomputedData", JsonWidgetPrecomputedData.encodeToString(buildWidgetPrecomputedData()))
}

expect val appContextForWidget: AppContext

val JsonWidgetPrecomputedData: Json = Json {
    encodeDefaults = false
    explicitNulls = false
    ignoreUnknownKeys = true
}

fun FavouriteRouteStop.buildWidgetPrecomputedData(): WidgetPrecomputedData {
    val registry = Registry.getInstanceNoUpdateCheck(appContextForWidget)
    val allBranches = registry.getAllBranchRoutes(route.routeNumber, route.idBound(co), co)
    val allStops = registry.getAllStops(route.routeNumber, route.idBound(co), co)
    return WidgetPrecomputedData(
        language = Shared.language,
        fav = this,
        co = co,
        allBranches = allBranches,
        allStops = allStops.map { WidgetStopData(it.stopId, it.stop, allBranches.indexOf(it.route)) }
    )
}

@Serializable
data class WidgetPrecomputedData(
    val language: String,
    val fav: FavouriteRouteStop,
    val co: Operator,
    val allBranches: List<Route>,
    val allStops: List<WidgetStopData>
)

@Serializable
data class WidgetStopData(val stopId: String, val stop: Stop, val route: Int)