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

import com.loohp.londontransporteta.common.objects.asLocalizedText
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.glance.appwidget.updateAll
import com.google.android.gms.common.GoogleApiAvailability
import com.loohp.londontransporteta.appcontext.HistoryStack
import com.loohp.londontransporteta.appcontext.componentActivityPaused
import com.loohp.londontransporteta.appcontext.context
import com.loohp.londontransporteta.appcontext.setApplicationContext
import com.loohp.londontransporteta.appcontext.setComponentActivity
import com.loohp.londontransporteta.common.appcontext.AppIntent
import com.loohp.londontransporteta.common.appcontext.AppScreen
import com.loohp.londontransporteta.common.external.extractShareLink
import com.loohp.londontransporteta.common.external.shareLaunch
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.common.shared.Tiles
import com.loohp.londontransporteta.common.utils.remove
import com.loohp.londontransporteta.glance.FavouriteRoutesWidget
import com.loohp.londontransporteta.shared.AndroidShared
import com.loohp.londontransporteta.utils.RouteStopETALiveActivity
import com.loohp.londontransporteta.utils.hasGooglePlayService
import com.loohp.londontransporteta.utils.isHuaweiDevice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.Timer
import java.util.TimerTask
import kotlin.random.Random

class MainActivity : ComponentActivity() {

    private var pipModeState: PipModeState = PipModeState.Left

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val alightReminderChannel = NotificationChannel(
            "alight_reminder_channel",
            resources.getString(R.string.alight_reminder_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            enableVibration(true)
            enableLights(true)
        }
        notificationManager.createNotificationChannel(alightReminderChannel)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            val routeStopEtaChannel = NotificationChannel(
                "route_stop_eta_channel",
                resources.getString(R.string.route_stop_eta_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                enableVibration(true)
                enableLights(true)
            }
            notificationManager.createNotificationChannel(routeStopEtaChannel)
        }

        val alertChannel = NotificationChannel(
            "alert_channel",
            resources.getString(R.string.alert_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            enableVibration(true)
            enableLights(true)
        }
        notificationManager.createNotificationChannel(alertChannel)

        val generalChannel = NotificationChannel(
            "general_channel",
            resources.getString(R.string.general_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            enableVibration(true)
            enableLights(true)
        }
        notificationManager.createNotificationChannel(generalChannel)

        if (isHuaweiDevice() || !hasGooglePlayService(this)) {
            val gmsChannel = NotificationChannel(
                "gms_availability_channel",
                resources.getString(R.string.gms_availability_channel_name),
                NotificationManager.IMPORTANCE_NONE
            ).apply {
                enableVibration(false)
                enableLights(false)
                setSound(null, null)
                setShowBadge(false)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    setAllowBubbles(false)
                }
            }
            notificationManager.createNotificationChannel(gmsChannel)
            GoogleApiAvailability.getInstance().setDefaultNotificationChannelId(this, gmsChannel.id)
        }

        setApplicationContext(applicationContext)
        setComponentActivity(this)

        AndroidShared.setDefaultExceptionHandler()
        AndroidShared.scheduleBackgroundUpdateService(this)
        Shared.provideBackgroundUpdateScheduler { c, t -> AndroidShared.scheduleBackgroundUpdateService(c.context, t) }
        Tiles.providePlatformUpdate {
            CoroutineScope(Dispatchers.Main).launch {
                FavouriteRoutesWidget.updateAll(this@MainActivity)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            RouteStopETALiveActivity.setDataUpdateHandler(
                name = "Live Notification".asLocalizedText(),
                handler = { RouteStopETALiveForegroundService.updateOrStart(it, this) }
            )
            Timer().schedule(TimerTask { RouteStopETALiveActivity.trigger() }, 0, 10000)
        }

        enableEdgeToEdge()

        setContent {
            App()
        }
        CoroutineScope(Dispatchers.IO).launch {
            intent.extractUrl()?.extractShareLink()?.apply {
                val instance = HistoryStack.historyStack.value.last()
                instance.startActivity(AppIntent(instance, AppScreen.MAIN))
                instance.finishAffinity()
                delay(500)
                shareLaunch(instance, true)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        CoroutineScope(Dispatchers.IO).launch {
            intent.extractUrl()?.extractShareLink()?.apply {
                val instance = HistoryStack.historyStack.value.last()
                instance.startActivity(AppIntent(instance, AppScreen.MAIN))
                instance.finishAffinity()
                delay(500)
                shareLaunch(instance, true)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        componentActivityPaused = true
    }

    override fun onResume() {
        super.onResume()
        componentActivityPaused = false
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        if (isInPictureInPictureMode) {
            pipModeState = PipModeState.Entered
        } else {
            val id = Random.nextInt()
            pipModeState = PipModeState.JustLeft(id)
            CoroutineScope(Dispatchers.IO).launch {
                delay(1500)
                if (pipModeState.matchesJustLeft(id)) {
                    pipModeState = PipModeState.Left
                }
            }
        }
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
    }

    override fun onMultiWindowModeChanged(isInMultiWindowMode: Boolean, newConfig: Configuration) {
        if (pipModeState is PipModeState.Left) {
            recreate()
        }
        super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig)
    }

}

internal fun Intent.extractUrl(): String? {
    return when (action) {
        Intent.ACTION_SEND -> if (type == "text/plain") getStringExtra(Intent.EXTRA_TEXT)?.remove("\n") else null
        Intent.ACTION_VIEW -> data.toString()
        else -> null
    }
}

private sealed interface PipModeState {
    data object Entered: PipModeState
    data class JustLeft(val id: Int): PipModeState
    data object Left: PipModeState
}

private fun PipModeState.matchesJustLeft(id: Int): Boolean {
    return this is PipModeState.JustLeft && this.id == id
}

private inline fun TimerTask(crossinline block: suspend () -> Unit): TimerTask {
    return object : TimerTask() {
        override fun run() {
            runBlocking { block.invoke() }
        }
    }
}