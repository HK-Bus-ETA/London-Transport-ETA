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

package com.loohp.londontransporteta.appcontext

import com.loohp.londontransporteta.common.appcontext.AppContext
import com.loohp.londontransporteta.common.appcontext.ToastDuration
import com.loohp.londontransporteta.common.shared.Shared
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import platform.WatchConnectivity.WCSession

actual fun sendToWatch(context: AppContext, routeKey: String, stopId: String?, stopIndex: Int?) {
    val payload = mutableMapOf<String, Any>()
    payload["messageType"] = Shared.START_ACTIVITY_ID
    payload["k"] = routeKey
    if (stopId != null) {
        payload["s"] = stopId
        payload["sd"] = true
        if (stopIndex != null) {
            payload["si"] = stopIndex
        }
    }
    if (WCSession.defaultSession.isReachable()) {
        WCSession.defaultSession.sendMessage(payload.toMap(),
            replyHandler = { /* do nothing */ },
            errorHandler = {
                context.showToastText("Failed to connect to watch", ToastDuration.SHORT)
            }
        )
    } else {
        context.showToastText("Unable to find watch", ToastDuration.SHORT)
    }
}

actual fun hasWatchAppInstalled(context: AppContext): Deferred<Boolean> {
    return CompletableDeferred(WCSession.defaultSession.watchAppInstalled)
}