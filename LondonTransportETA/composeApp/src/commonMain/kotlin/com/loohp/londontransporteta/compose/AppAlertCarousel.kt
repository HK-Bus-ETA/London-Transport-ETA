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

package com.loohp.londontransporteta.compose

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.loohp.londontransporteta.appcontext.common
import com.loohp.londontransporteta.appcontext.composePlatform
import com.loohp.londontransporteta.common.appcontext.AppActiveContext
import com.loohp.londontransporteta.common.objects.AppAlert
import com.loohp.londontransporteta.common.shared.Shared
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private val AlertTextPadding = 10.dp

@Composable
internal fun AppAlertCarousel(context: AppActiveContext, alerts: List<AppAlert>) {
    if (alerts.isEmpty()) return

    val background = if (composePlatform.applePlatform) platformPrimaryContainerColor else platformSurfaceContainerColor
    val bannerModifier = Modifier.fillMaxWidth().background(background)
    if (alerts.size == 1) {
        AppAlertPage(context, alerts.single(), bannerModifier)
    } else {
        key(alerts) { MultipleAppAlerts(context, alerts, bannerModifier) }
    }
}

@Composable
private fun MultipleAppAlerts(context: AppActiveContext, alerts: List<AppAlert>, modifier: Modifier) {
    val count = alerts.size
    // Duplicate the end pages so wrapping looks like any other one-page swipe.
    val pagerState = rememberPagerState(initialPage = 1) { count + 2 }
    var pointerDown by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState) {
        fun isInteracting() = pointerDown || pagerState.isScrollInProgress

        while (true) {
            snapshotFlow { isInteracting() }.first { !it }
            val page = pagerState.settledPage
            val realPage = when (page) {
                0 -> count
                count + 1 -> 1
                else -> page
            }
            if (page != realPage) {
                launch { pagerState.scrollToPage(realPage) }.join()
                continue
            }

            val interaction = withTimeoutOrNull(5000L) {
                snapshotFlow { isInteracting() }.first { it }
            }
            if (interaction == null && !isInteracting()) {
                // A gesture can cancel the animation without stopping the carousel timer.
                launch { pagerState.animateScrollToPage(page + 1) }.join()
            }
        }
    }

    Box(modifier) {
        SubcomposeLayout(Modifier.fillMaxWidth()) { constraints ->
            val textConstraints = constraints.copy(minHeight = 0)
            val tallest = subcompose("alert text") {
                alerts.forEach { AppAlertText(it) }
            }.maxOf { it.measure(textConstraints).height }
            val pager = subcompose("alert pager") {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize().pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            pointerDown = true
                            try {
                                do {
                                    val event = awaitPointerEvent(PointerEventPass.Final)
                                } while (event.changes.any { it.pressed })
                            } finally {
                                pointerDown = false
                            }
                        }
                    },
                    verticalAlignment = Alignment.Top
                ) { page ->
                    AppAlertPage(context, alerts[alertIndex(page, count)], Modifier.fillMaxSize())
                }
            }.single().measure(Constraints.fixed(constraints.maxWidth, constraints.constrainHeight(tallest)))
            layout(pager.width, pager.height) { pager.placeRelative(0, 0) }
        }

        val active = alertIndex(pagerState.currentPage, count)
        val dotColor = platformLocalContentColor
        val position = "Alert ${active + 1} of $count"
        val dotScales = (0 until count).map { index ->
            animateFloatAsState(
                targetValue = if (index == active) 1F else 0.65F,
                animationSpec = tween(durationMillis = 220)
            )
        }
        Canvas(
            Modifier.align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(AlertTextPadding)
                .padding(horizontal = 8.dp)
                .semantics { contentDescription = position }
        ) {
            val spacing = minOf(9.dp.toPx(), size.width / count)
            val radius = minOf(2.5.dp.toPx(), spacing / 3)
            val direction = if (layoutDirection == LayoutDirection.Ltr) 1 else -1
            dotScales.forEachIndexed { index, scale ->
                val offset = (index - (count - 1) / 2F) * spacing * direction
                drawCircle(
                    color = dotColor.copy(alpha = if (index == active) 1F else 0.35F),
                    radius = radius * scale.value,
                    center = Offset(center.x + offset, center.y - 1.dp.toPx())
                )
            }
        }
    }
}

private fun alertIndex(page: Int, count: Int): Int = (page + count - 1) % count

@Composable
private fun AppAlertPage(context: AppActiveContext, alert: AppAlert, modifier: Modifier) {
    val haptics = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .applyIfNotNull(alert.url()?.takeIf { it.isNotBlank() }) {
                clickable(onClick = context.handleWebpages(it, false, haptics.common), role = Role.Button)
            },
        contentAlignment = Alignment.TopStart
    ) {
        AppAlertText(alert)
    }
}

@Composable
private fun AppAlertText(alert: AppAlert) {
    PlatformText(
        modifier = Modifier.fillMaxWidth().padding(AlertTextPadding),
        fontSize = 16.sp,
        lineHeight = 1.1F.em,
        text = alert.content?.get(Shared.language) ?: ""
    )
}
