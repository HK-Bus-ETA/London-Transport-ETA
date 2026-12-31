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

package com.loohp.londontransporteta

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.loohp.londontransporteta.appcontext.nonActiveAppContext
import com.loohp.londontransporteta.common.shared.Registry
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.common.utils.debugLog
import kotlinx.coroutines.runBlocking
import java.util.concurrent.TimeUnit


class MainFirebaseMessagingService: FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        // debugLog("Refreshed token: $token")
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val payload = message.data
        when (payload["action"]) {
            "Alert" -> {
                runBlocking { Shared.handleAlertRemoteNotification(payload["data"]!!, nonActiveAppContext) }
            }
            "Refresh" -> {
                val registry = Registry.getInstance(nonActiveAppContext)
                registry.checkUpdateIfDue(nonActiveAppContext)
                while (registry.state.value.isProcessing) {
                    TimeUnit.MILLISECONDS.sleep(100)
                }
            }
        }
    }

}