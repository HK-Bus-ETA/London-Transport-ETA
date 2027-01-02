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

package com.loohp.londontransporteta.shared

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import com.loohp.londontransporteta.common.appcontext.AppActiveContext
import com.loohp.londontransporteta.common.objects.AppAlert
import com.loohp.londontransporteta.common.objects.TimedHolder
import com.loohp.londontransporteta.common.objects.atTime
import com.loohp.londontransporteta.common.objects.collectValidAlertsAt
import com.loohp.londontransporteta.common.shared.Registry
import com.loohp.londontransporteta.common.utils.currentLocalDateTime
import com.loohp.londontransporteta.compose.AppAlertCarousel
import com.loohp.londontransporteta.compose.ImmediateEffect
import com.loohp.londontransporteta.compose.collectAsStateMultiplatform
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.datetime.LocalDateTime
import kotlin.time.Duration.Companion.milliseconds

object ComposeShared {

    private val appAlertsState: MutableStateFlow<TimedHolder<AppAlert>?> = MutableStateFlow(null)

    @Composable
    fun rememberAppAlert(context: AppActiveContext): State<TimedHolder<AppAlert>?> {
        LaunchedEffect (Unit) {
            while (true) {
                appAlertsState.value = Registry.getInstance(context).getAppAlerts()?.atTime(currentLocalDateTime())
                delay(30000.milliseconds)
            }
        }
        return appAlertsState.collectAsStateMultiplatform()
    }

    @Composable
    fun AnimatedVisibilityColumnAppAlert(context: AppActiveContext, appAlert: AppAlert?, time: LocalDateTime?, visible: Boolean = true) {
        var validAppAlerts by remember { mutableStateOf(emptyList<AppAlert>()) }

        ImmediateEffect (appAlert, time) {
            validAppAlerts = appAlert.collectValidAlertsAt(time?: currentLocalDateTime())
        }

        AnimatedVisibility(
            visible = visible && validAppAlerts.isNotEmpty(),
            enter = slideInVertically(
                initialOffsetY = { -it },
                animationSpec = tween(durationMillis = 300)
            ) + expandVertically(
                expandFrom = Alignment.Top,
                animationSpec = tween(durationMillis = 300)
            ),
            exit = slideOutVertically(
                targetOffsetY = { -it },
                animationSpec = tween(durationMillis = 300)
            ) + shrinkVertically(
                shrinkTowards = Alignment.Top,
                animationSpec = tween(durationMillis = 300)
            )
        ) {
            AppAlertCarousel(context, validAppAlerts)
        }
    }
}
