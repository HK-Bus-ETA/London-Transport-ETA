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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.loohp.londontransporteta.appcontext.common
import com.loohp.londontransporteta.appcontext.composePlatform
import com.loohp.londontransporteta.common.appcontext.AppActiveContext
import com.loohp.londontransporteta.common.objects.AppAlert
import com.loohp.londontransporteta.common.objects.TimedHolder
import com.loohp.londontransporteta.common.objects.atTime
import com.loohp.londontransporteta.common.objects.collectValidAlertsAt
import com.loohp.londontransporteta.common.shared.Registry
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.common.utils.currentLocalDateTime
import com.loohp.londontransporteta.compose.ImmediateEffect
import com.loohp.londontransporteta.compose.PlatformText
import com.loohp.londontransporteta.compose.applyIfNotNull
import com.loohp.londontransporteta.compose.clickable
import com.loohp.londontransporteta.compose.collectAsStateMultiplatform
import com.loohp.londontransporteta.compose.platformPrimaryContainerColor
import com.loohp.londontransporteta.compose.platformSurfaceContainerColor
import com.loohp.londontransporteta.utils.adjustBrightness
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
        val haptics = LocalHapticFeedback.current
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
            Column {
                for ((index, currentAppAlert) in validAppAlerts.withIndex()) {
                    val darker = index % 2 != 0
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .applyIfNotNull(currentAppAlert.url()?.takeIf { it.isNotBlank() }) { clickable(
                                onClick = context.handleWebpages(it, false, haptics.common),
                                role = Role.Button
                            ) }
                            .background(
                                color = (if (composePlatform.applePlatform) platformPrimaryContainerColor else platformSurfaceContainerColor)
                                    .adjustBrightness(if (darker) 0.8F else 1F)
                            )
                            .padding(10.dp)
                    ) {
                        PlatformText(
                            fontSize = 16.sp,
                            lineHeight = 1.1F.em,
                            text = currentAppAlert.content?.get(Shared.language)?: ""
                        )
                    }
                }
            }
        }
    }
}
