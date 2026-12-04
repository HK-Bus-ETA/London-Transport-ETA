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

package com.loohp.londontransporteta.notificationserver.notices

import com.loohp.londontransporteta.common.objects.ANRouteId
import com.loohp.londontransporteta.common.objects.ANRouteIdUrl
import com.loohp.londontransporteta.common.objects.AlertNotification
import com.loohp.londontransporteta.common.objects.LocalizedText
import com.loohp.londontransporteta.common.objects.Operator
import com.loohp.londontransporteta.common.objects.Route
import com.loohp.londontransporteta.common.objects.RouteNotice
import com.loohp.londontransporteta.common.objects.RouteNoticeExternal
import com.loohp.londontransporteta.common.objects.RouteNoticeImportance
import com.loohp.londontransporteta.common.objects.RouteNoticeText
import com.loohp.londontransporteta.common.objects.asLocalizedText
import com.loohp.londontransporteta.common.objects.getDeepLink
import com.loohp.londontransporteta.common.shared.BASE_URL
import com.loohp.londontransporteta.common.shared.LondonBusNotices
import com.loohp.londontransporteta.common.utils.JsonIgnoreUnknownKeys
import com.loohp.londontransporteta.common.utils.currentLocalDateTime
import com.loohp.londontransporteta.common.utils.decodeFromStringReadChannel
import com.loohp.londontransporteta.common.utils.pad
import com.loohp.londontransporteta.notificationserver.ServerAppContext
import com.loohp.londontransporteta.notificationserver.registry
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.random.Random


@Serializable
data class SeenNotices(
    val routeNotices: List<RouteNotices>,
    val operatorNotices: List<OperatorNotices>
) {
    val routeNoticesMapView by lazy { routeNotices.associate { it.id to it.notices } }
    val operatorNoticesMapView by lazy { operatorNotices.associate { it.co to it.notices } }
}

@Serializable
data class RouteNotices(
    val id: ANRouteId,
    val notices: Set<RouteNotice>
)

@Serializable
data class OperatorNotices(
    val co: Operator,
    val notices: Set<RouteNotice>
)

data class AlertNotificationBuilder(
    val id: Int,
    val routes: List<ANRouteIdUrl>,
    val title: LocalizedText,
    val content: LocalizedText,
    val contentUrl: LocalizedText?,
    val fallbackUrl: LocalizedText,
) {
    fun toAlertNotification(): AlertNotification {
        return AlertNotification(
            id = id,
            routes = routes,
            title = title,
            content = content,
            fallbackUrl = fallbackUrl
        )
    }
}

private val executor = Executors.newFixedThreadPool(8)

suspend fun checkNoticeUpdates(): List<AlertNotification> {
    val registry = registry()
    val idToRoute = ConcurrentHashMap<ANRouteId, Route>()
    val routeNotices = ConcurrentHashMap<ANRouteId, MutableSet<RouteNotice>>()
    registry.getRouteList().values.filter { Operator.BUSES in it.co }.distinctBy { it.toANRouteId() }.map { route ->
        executor.submit {
            runBlocking {
                val notices = LondonBusNotices.get(route.routeNumber)
                val id = route.toANRouteId()
                routeNotices.computeIfAbsent(id) { ConcurrentHashMap.newKeySet() }.addAll(notices)
                idToRoute.put(id, route)
            }
        }
    }.forEach { it.get() }
    val operatorNotices = ConcurrentHashMap<Operator, MutableSet<RouteNotice>>()
    val previousSeenNotices = previousSeenNotices()
    val notifications = mutableListOf<AlertNotificationBuilder>()
    val now = currentLocalDateTime()
    val timeLabel = "(${now.hour.pad(2)}:${now.minute.pad(2)}) ".asLocalizedText()
    if (previousSeenNotices != null) {
        for ((id, notices) in routeNotices) {
            val previousNotices = previousSeenNotices.routeNoticesMapView[id].orEmpty()
            for (notice in notices) {
                if (previousNotices.none { it isSimilarTo notice } && notice.importance == RouteNoticeImportance.IMPORTANT) {
                    val url = idToRoute[id]!!.getDeepLink(ServerAppContext, null, null).asLocalizedText()
                    val notification = AlertNotificationBuilder(
                        id = Random.nextInt(),
                        routes = listOf(ANRouteIdUrl(id, url)),
                        title = timeLabel + notice.title,
                        content = (notice as? RouteNoticeText)?.content?: "".asLocalizedText(),
                        contentUrl = (notice as? RouteNoticeExternal)?.url?: "".asLocalizedText(),
                        fallbackUrl = url
                    )
                    notifications.add(notification)
                }
            }
        }
        for ((co, notices) in operatorNotices) {
            val previousNotices = previousSeenNotices.operatorNoticesMapView[co].orEmpty()
            for (notice in notices) {
                if (previousNotices.none { it isSimilarTo notice } && notice.importance == RouteNoticeImportance.IMPORTANT) {
                    val notification = AlertNotificationBuilder(
                        id = Random.nextInt(),
                        routes = emptyList(),
                        title = timeLabel + notice.title,
                        content = (notice as? RouteNoticeText)?.content?: "".asLocalizedText(),
                        contentUrl = (notice as? RouteNoticeExternal)?.url?: "".asLocalizedText(),
                        fallbackUrl = BASE_URL.asLocalizedText()
                    )
                    notifications.add(notification)
                }
            }
        }
    }
    val seenNotices = SeenNotices(
        routeNotices = routeNotices.map { (k, v) -> RouteNotices(k, v) },
        operatorNotices = operatorNotices.map { (k, v) -> OperatorNotices(k, v) }
    )
    saveSeenNotices(seenNotices)
    return notifications.mergeToAlertNotifications()
}

suspend fun previousSeenNotices(): SeenNotices? {
    return if (ServerAppContext.listFiles().contains("seen_notices.json")) {
        val channel = ServerAppContext.readTextFile("seen_notices.json")
        JsonIgnoreUnknownKeys.decodeFromStringReadChannel(channel)
    } else {
        null
    }
}

suspend fun saveSeenNotices(seenNotices: SeenNotices) {
    ServerAppContext.writeTextFile("seen_notices.json", JsonIgnoreUnknownKeys, SeenNotices.serializer()) { seenNotices }
}

fun Route.toANRouteId(): ANRouteId = ANRouteId(routeNumber, co)

fun Collection<AlertNotificationBuilder>.mergeToAlertNotifications(): List<AlertNotification> {
    val grouped = groupBy { Triple(it.title, it.content, it.contentUrl) }
    return grouped.values.map {
        val first = it.first()
        AlertNotification(
            id = first.id,
            routes = it.asSequence().flatMap { r -> r.routes }.distinctBy { r -> r.id }.toList(),
            title = first.title,
            content = first.content,
            fallbackUrl = first.fallbackUrl
        )
    }
}

infix fun RouteNotice.isSimilarTo(other: RouteNotice): Boolean {
    if (title != other.title) return false
    if (this is RouteNoticeExternal && other is RouteNoticeExternal) {
        if (url != other.url) return false
    }
    return true
}
