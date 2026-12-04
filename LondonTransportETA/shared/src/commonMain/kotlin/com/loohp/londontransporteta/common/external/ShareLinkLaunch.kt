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

package com.loohp.londontransporteta.common.external

import com.loohp.londontransporteta.common.appcontext.AppActiveContext
import com.loohp.londontransporteta.common.appcontext.AppScreen

import com.loohp.londontransporteta.common.objects.operator
import com.loohp.londontransporteta.common.shared.Shared
import io.ktor.http.decodeURLPart
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put


private val londonLinkPrefix = "https://app.londontransporteta.co.uk/"
private val londonRoutePath = """^route/([^/?#]+)(?:/([^/?#,]+?)(?:(?:%2[cC]|,)([0-9]+))?)?(?:[?#]|$)""".toRegex()

suspend fun String.extractShareLink(): JsonObject? {
    if (!startsWith(londonLinkPrefix)) return null
    val path = removePrefix(londonLinkPrefix).removePrefix("#").trimStart('/')
    val route = londonRoutePath.find(path)
    return buildJsonObject {
        if (route == null) {
            put("screen", path)
        } else {
            put("k", route.groupValues[1].decodeURLPart())
            route.groups[2]?.value?.let {
                put("s", it)
                put("sd", true)
            }
            route.groups[3]?.value?.toIntOrNull()?.let { put("si", it) }
        }
    }
}

fun JsonObject.shareLaunch(instance: AppActiveContext, noAnimation: Boolean = false, skipTitle: Boolean = false) {
    val queryKey = this["k"]?.jsonPrimitive?.content
    val queryRouteNumber = this["r"]?.jsonPrimitive?.content
    val queryBound = this["b"]?.jsonPrimitive?.content
    val queryCo = this["c"]?.jsonPrimitive?.content?.operator
    val queryDest = this["d"]?.jsonPrimitive?.content

    val queryStop = this["s"]?.jsonPrimitive?.content
    val queryStopIndex = this["si"]?.jsonPrimitive?.intOrNull?: 0
    val queryStopDirectLaunch = this["sd"]?.jsonPrimitive?.booleanOrNull == true
    val appScreen = this["screen"]?.jsonPrimitive?.content?.let { AppScreen.valueOfNullable(it) }

    Shared.handleLaunchOptions(
        instance = instance,
        stopId = null,
        co = null,
        index = null,
        stop = null,
        route = null,
        listStopRoute = null,
        listStopScrollToStop = null,
        listStopShowEta = null,
        queryKey = queryKey,
        queryRouteNumber = queryRouteNumber,
        queryBound = queryBound,
        queryCo = queryCo,
        queryDest = queryDest,

        queryStop = queryStop,
        queryStopIndex = queryStopIndex,
        queryStopDirectLaunch = queryStopDirectLaunch,
        appScreen = appScreen,
        noAnimation = noAnimation,
        skipTitle = skipTitle
    ) { /* do nothing */ }
}