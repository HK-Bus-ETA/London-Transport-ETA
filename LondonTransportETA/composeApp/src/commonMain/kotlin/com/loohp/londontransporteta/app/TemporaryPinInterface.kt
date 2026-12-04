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

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.loohp.londontransporteta.appcontext.AppScreenGroup
import com.loohp.londontransporteta.appcontext.ComposePlatform
import com.loohp.londontransporteta.appcontext.HistoryStack
import com.loohp.londontransporteta.appcontext.composePlatform
import com.loohp.londontransporteta.appcontext.screenGroup
import com.loohp.londontransporteta.common.appcontext.AppActiveContext
import com.loohp.londontransporteta.common.appcontext.AppIntent
import com.loohp.londontransporteta.common.appcontext.AppScreen
import com.loohp.londontransporteta.common.objects.Operator
import com.loohp.londontransporteta.common.objects.RouteListType
import com.loohp.londontransporteta.common.objects.StopIndexedRouteSearchResultEntry
import com.loohp.londontransporteta.common.objects.StopInfo
import com.loohp.londontransporteta.common.objects.getRouteKey
import com.loohp.londontransporteta.common.shared.Registry
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.common.utils.IO
import com.loohp.londontransporteta.common.utils.asImmutableList
import com.loohp.londontransporteta.common.utils.asImmutableState
import com.loohp.londontransporteta.common.utils.currentBranchStatus
import com.loohp.londontransporteta.common.utils.currentMinuteState
import com.loohp.londontransporteta.compose.Close
import com.loohp.londontransporteta.compose.PlatformButton
import com.loohp.londontransporteta.compose.PlatformIcon
import com.loohp.londontransporteta.compose.PlatformIcons
import com.loohp.londontransporteta.compose.RightToLeftRow
import com.loohp.londontransporteta.compose.ScrollBarConfig
import com.loohp.londontransporteta.compose.applyIf
import com.loohp.londontransporteta.compose.applyIfNotNull
import com.loohp.londontransporteta.compose.collectAsStateMultiplatform
import com.loohp.londontransporteta.compose.combinedClickable
import com.loohp.londontransporteta.compose.currentLocalWindowSize
import com.loohp.londontransporteta.compose.plainTooltip
import com.loohp.londontransporteta.compose.platformTopBarColor
import com.loohp.londontransporteta.compose.verticalScrollBar
import com.loohp.londontransporteta.utils.clearColors
import com.loohp.londontransporteta.utils.equivalentDp
import com.loohp.londontransporteta.utils.getLineColor
import com.loohp.londontransporteta.utils.renderedSize
import io.ktor.util.collections.ConcurrentMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemporaryPinInterface(
    instance: AppActiveContext,
    emptyBackgroundColor: Color = platformTopBarColor,
    onSizeChange: ((IntSize) -> Unit)? = null
) {
    var items by Shared.pinnedItems.collectAsStateMultiplatform()

    val window = currentLocalWindowSize
    val now by currentMinuteState.collectAsStateMultiplatform()

    val scroll = rememberLazyListState()
    val routeNumberWidth = "249M".renderedSize(30F.sp)

    val etaResults: MutableMap<String, Registry.ETAQueryResult> = remember { ConcurrentMap() }
    val etaUpdateTimes: MutableMap<String, Long> = remember { ConcurrentMap() }

    val etaResultsState = remember { etaResults.asImmutableState() }
    val etaUpdateTimesState = remember { etaUpdateTimes.asImmutableState() }

    val animatedBackgroundColor by animateColorAsState(
        targetValue = if (items.isEmpty()) emptyBackgroundColor else platformTopBarColor,
        animationSpec = tween(durationMillis = 300),
        label = ""
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .requiredHeightIn(max = (window.height / 4F).equivalentDp)
            .verticalScrollBar(
                state = scroll,
                scrollbarConfig = ScrollBarConfig(
                    indicatorThickness = 6.dp,
                    padding = PaddingValues(0.dp, 2.dp, 0.dp, 2.dp)
                )
            )
            .background(animatedBackgroundColor)
            .applyIf(composePlatform is ComposePlatform.AndroidPlatform) { statusBarsPadding() }
            .animateContentSize()
            .applyIfNotNull(onSizeChange) { this.onSizeChanged(it) },
        state = scroll
    ) {
        items(items, key = { it.key }) { item ->
            val allStops by remember(item) { derivedStateOf { Registry.getInstance(instance).getAllStops(item.routeNumber, item.bound, item.co) } }
            val stopData by remember { derivedStateOf { allStops[item.stopIndex - 1] } }
            val branchByActiveness by remember(item) { derivedStateOf { item.branches.currentBranchStatus(now, instance, false).asSequence().sortedByDescending { it.value.activeness }.map { it.key }.toList() } }

            val route by remember { derivedStateOf { branchByActiveness.firstOrNull { stopData.branchIds.contains(it) }?: stopData.route } }
            val routeKey by remember(item) { derivedStateOf { route.getRouteKey(instance)!! } }

            val primaryColor by remember(item) { derivedStateOf { item.co.getLineColor(route.routeNumber, Color.Red) } }
            val routeEntry by remember(item) { derivedStateOf {
                StopIndexedRouteSearchResultEntry(
                    routeKey = route.getRouteKey(instance)!!,
                    route = route,
                    co = item.co,
                    stopInfo = StopInfo(
                        stopId = stopData.stopId,
                        data = stopData.stop,
                        distance = 0.0,
                        co = item.co,
                        stopIndex = item.stopIndex
                    ),
                    stopInfoIndex = item.stopIndex,
                    origin = null,
                    isInterchangeSearch = false,
                    favouriteStopMode = null,
                    cachedAllStops = allStops.asImmutableList(),
                )
            } }

            RightToLeftRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawWithContent {
                        drawContent()
                        drawLine(
                            color = primaryColor,
                            strokeWidth = 4.dp.toPx(),
                            start = Offset(8.dp.toPx(), 7.dp.toPx()),
                            end = Offset(8.dp.toPx(), size.height - 7.dp.toPx())
                        )
                    }
                    .combinedClickable(
                        onClick = {
                            CoroutineScope(Dispatchers.IO).launch {
                                Registry.getInstance(instance).addLastLookupRoute(routeKey, instance)
                                val intent = AppIntent(instance, AppScreen.LIST_STOPS)
                                intent.putExtra("route", routeEntry)
                                if (routeEntry.stopInfo != null) {
                                    intent.putExtra("stopId", routeEntry.stopInfo!!.stopId)
                                }
                                intent.putExtra("stopIndex", routeEntry.stopInfoIndex)
                                if (HistoryStack.historyStack.value.last().screenGroup == AppScreenGroup.ROUTE_STOPS) {
                                    instance.startActivity(AppIntent(instance, AppScreen.DUMMY))
                                    delay(300)
                                }
                                instance.startActivity(intent)
                            }
                        },
                    )
                    .animateItem()
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlatformButton(
                    modifier = Modifier
                        .size(32F.dp)
                        .clip(CircleShape)
                        .plainTooltip("Remove From Pinned"),
                    colors = ButtonDefaults.clearColors(),
                    contentPadding = PaddingValues(0.dp),
                    onClick = {
                        items = items.toMutableList().apply { removeAll { it.key == item.key } }
                    }
                ) {
                    PlatformIcon(
                        modifier = Modifier.size(27F.dp),
                        painter = PlatformIcons.Filled.Close,
                        tint = Color.Red,
                        contentDescription = "Remove From Pinned"
                    )
                }
                RouteRow(
                    key = route.getRouteKey(instance)!!,
                    listType = RouteListType.NORMAL,
                    routeNumberWidth = routeNumberWidth.size.width,
                    showEta = true,
                    showCircularOrigin = false,
                    deleteFunction = null,
                    route = routeEntry,
                    checkSpecialDest = true,
                    etaResults = etaResultsState,
                    etaUpdateTimes = etaUpdateTimesState,
                    simpleStyle = true,
                    instance = instance
                )
            }
            HorizontalDivider()
        }
    }
    if (items.isNotEmpty() && (scroll.canScrollForward || scroll.canScrollBackward)) {
        HorizontalDivider()
    }
}