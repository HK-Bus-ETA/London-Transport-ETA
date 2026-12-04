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
package com.loohp.londontransporteta.listeners

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.analytics
import com.loohp.londontransporteta.MainActivity
import com.loohp.londontransporteta.appcontext.HistoryStack
import com.loohp.londontransporteta.appcontext.componentActivityInternal
import com.loohp.londontransporteta.appcontext.componentActivityPaused
import com.loohp.londontransporteta.appcontext.nonActiveAppContext
import com.loohp.londontransporteta.common.objects.Preferences
import com.loohp.londontransporteta.common.services.AlightReminderService
import com.loohp.londontransporteta.common.shared.Registry
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.utils.RemoteActivityUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

class WearDataLayerListenerService : WearableListenerService() {

    @SuppressLint("WearRecents")
    override fun onMessageReceived(event: MessageEvent) {
        super.onMessageReceived(event)
        when (event.path) {
            Shared.START_ACTIVITY_ID -> {
                try {
                    val data = Json.decodeFromString<JsonObject>(String(event.data))
                    val intent = Intent(this, MainActivity::class.java)
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    for ((key, value) in data) {
                        intent.putExtra(key, value.jsonPrimitive.content)
                    }
                    if (FirebaseApp.getApps(this).isNotEmpty()) {
                        Firebase.analytics.logEvent("remote_launch", Bundle().apply {
                            putString("value", "1")
                        })
                    }
                    startActivity(intent)
                } catch (e: SerializationException) {
                    e.printStackTrace()
                }
            }
            Shared.SYNC_PREFERENCES_ID -> {
                runBlocking(Dispatchers.IO) {
                    try {
                        val json = String(event.data)
                        if (Registry.isNewInstall(nonActiveAppContext)) {
                            Registry.writeRawPreference(json, nonActiveAppContext)
                        } else {
                            val preferences = Preferences.deserialize(Json.decodeFromString(json))
                            Registry.getInstanceNoUpdateCheck(nonActiveAppContext).syncPreference(nonActiveAppContext, preferences, false)
                        }
                    } catch (e: SerializationException) {
                        e.printStackTrace()
                    }
                }
            }
            Shared.REQUEST_PREFERENCES_ID -> {
                try {
                    RemoteActivityUtils.dataToWatch(this, Shared.SYNC_PREFERENCES_ID, runBlocking { Registry.getRawPreferences(nonActiveAppContext) })
                } catch (e: SerializationException) {
                    e.printStackTrace()
                }
            }
            Shared.REQUEST_ALIGHT_REMINDER_ID -> {
                try {
                    val remoteData = AlightReminderService.currentInstance.valueNullable?.remoteData?.serialize()
                    RemoteActivityUtils.dataToWatch(this, Shared.RESPONSE_ALIGHT_REMINDER_ID, remoteData)
                } catch (e: SerializationException) {
                    e.printStackTrace()
                }
            }
            Shared.TERMINATE_ALIGHT_REMINDER_ID -> {
                AlightReminderService.kill()
            }
            Shared.INVALIDATE_CACHE_ID -> {
                runBlocking(Dispatchers.Main) {
                    Registry.getInstanceNoUpdateCheck(nonActiveAppContext).redownloadCatalogue(nonActiveAppContext)
                    if (componentActivityInternal == null) {
                        val intent = Intent(this@WearDataLayerListenerService, MainActivity::class.java)
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                        startActivity(intent)
                    } else {
                        HistoryStack.clearAll()
                        if (componentActivityPaused == true) {
                            val intent = Intent(this@WearDataLayerListenerService, MainActivity::class.java)
                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                            startActivity(intent)
                        }
                    }
                }
            }
        }
    }
}
