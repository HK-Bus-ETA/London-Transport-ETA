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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import com.loohp.londontransporteta.common.appcontext.AppContext
import com.loohp.londontransporteta.common.objects.Operator
import com.loohp.londontransporteta.common.objects.Route
import com.loohp.londontransporteta.common.objects.isRouteNumberNight
import com.loohp.londontransporteta.common.shared.Registry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal enum class LondonBusRouteBadge(val background: Color, val foreground: Color) {
    REPLACEMENT(Color(0xFFFFB000), Color(0xFF1A1A1A)),
    NIGHT(Color(0xFFD0E7F6), Color.Black),
    AROUND_THE_CLOCK(Color(0xFFFFF59B), Color.Black),
    SUPERLOOP(Color(0xFFDC241F), Color.White),
    BAKERLOOP(Color(0xFF6E472B), Color.White)
}

internal fun londonBusRouteBadge(routeNumber: String): LondonBusRouteBadge? = when {
    routeNumber.startsWith("SL", ignoreCase = true) -> LondonBusRouteBadge.SUPERLOOP
    routeNumber.startsWith("BL", ignoreCase = true) -> LondonBusRouteBadge.BAKERLOOP
    routeNumber.isRouteNumberNight() -> LondonBusRouteBadge.NIGHT
    else -> null
}

@Composable
internal fun rememberLondonBusRouteBadge(route: Route, operator: Operator, context: AppContext): LondonBusRouteBadge? {
    if (operator === Operator.RAIL_REPLACEMENT_BUS) return LondonBusRouteBadge.REPLACEMENT
    if (operator != Operator.BUSES) return null
    londonBusRouteBadge(route.routeNumber)?.let { return it }
    val badge = produceState<LondonBusRouteBadge?>(null, route, context) {
        val aroundClock = withContext(Dispatchers.Default) {
            Registry.getInstance(context).hasDailyLondonBusService(route)
        }
        value = LondonBusRouteBadge.AROUND_THE_CLOCK.takeIf { aroundClock }
    }
    return badge.value
}
