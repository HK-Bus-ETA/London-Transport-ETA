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

import com.loohp.londontransporteta.common.objects.asLocalizedText
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Scaffold
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.loohp.londontransporteta.appcontext.AppScreenGroup
import com.loohp.londontransporteta.appcontext.ComposePlatform
import com.loohp.londontransporteta.appcontext.HistoryStack
import com.loohp.londontransporteta.appcontext.ScreenState
import com.loohp.londontransporteta.appcontext.compose
import com.loohp.londontransporteta.appcontext.composePlatform
import com.loohp.londontransporteta.appcontext.isDarkMode
import com.loohp.londontransporteta.appcontext.screenGroup
import com.loohp.londontransporteta.common.appcontext.AppActiveContext
import com.loohp.londontransporteta.common.appcontext.AppIntent
import com.loohp.londontransporteta.common.appcontext.AppScreen
import com.loohp.londontransporteta.common.appcontext.ReduceDataOmitted
import com.loohp.londontransporteta.common.objects.LocalizedText
import com.loohp.londontransporteta.common.objects.Operator
import com.loohp.londontransporteta.common.objects.OriginData
import com.loohp.londontransporteta.common.objects.RecentSortMode
import com.loohp.londontransporteta.common.objects.Route
import com.loohp.londontransporteta.common.objects.RouteListType
import com.loohp.londontransporteta.common.objects.RouteNotice
import com.loohp.londontransporteta.common.objects.RouteNoticeText
import com.loohp.londontransporteta.common.objects.RouteNoticeImportance
import com.loohp.londontransporteta.common.objects.RouteSearchResultEntry
import com.loohp.londontransporteta.common.objects.RouteWaypoints
import com.loohp.londontransporteta.common.objects.SpecialRouteAlerts
import com.loohp.londontransporteta.common.objects.StopIndexedRouteSearchResultEntry
import com.loohp.londontransporteta.common.objects.asOriginData
import com.loohp.londontransporteta.common.objects.routeDestinationPrefix
import com.loohp.londontransporteta.common.objects.calculateServiceTimeCategory
import com.loohp.londontransporteta.common.objects.defaultWaypoints
import com.loohp.londontransporteta.common.objects.findReverse
import com.loohp.londontransporteta.common.objects.findSimilarRoutes
import com.loohp.londontransporteta.common.objects.getDeepLink
import com.loohp.londontransporteta.common.objects.getDisplayName
import com.loohp.londontransporteta.common.objects.getDisplayRouteNumber
import com.loohp.londontransporteta.common.objects.getListDisplayRouteNumber
import com.loohp.londontransporteta.common.objects.getSpecialRouteAlerts
import com.loohp.londontransporteta.common.objects.idBound
import com.loohp.londontransporteta.common.objects.isBus
import com.loohp.londontransporteta.common.objects.isLondonTransport
import com.loohp.londontransporteta.common.objects.isTrain
import com.loohp.londontransporteta.common.objects.londonRailBranchAtStop
import com.loohp.londontransporteta.common.objects.resolvedDest
import com.loohp.londontransporteta.common.objects.resolvedDestWithBranchFormatted
import com.loohp.londontransporteta.common.objects.toRouteSearchResult
import com.loohp.londontransporteta.common.objects.toStopIndexed
import com.loohp.londontransporteta.common.services.AlightReminderService
import com.loohp.londontransporteta.common.shared.BASE_URL
import com.loohp.londontransporteta.common.shared.LondonBusNotices
import com.loohp.londontransporteta.common.shared.LondonTrafficSnapshots
import com.loohp.londontransporteta.common.shared.Registry
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.common.utils.IO
import com.loohp.londontransporteta.common.utils.Immutable
import com.loohp.londontransporteta.common.utils.LocationPriority
import com.loohp.londontransporteta.common.utils.ServiceTimeCategory
import com.loohp.londontransporteta.common.utils.any
import com.loohp.londontransporteta.common.utils.asImmutableList
import com.loohp.londontransporteta.common.utils.awaitWithTimeout
import com.loohp.londontransporteta.common.utils.createTimetable
import com.loohp.londontransporteta.common.utils.currentBranchStatus
import com.loohp.londontransporteta.common.utils.currentLocalDateTime
import com.loohp.londontransporteta.common.utils.getCircledNumber
import com.loohp.londontransporteta.common.utils.getServiceTimeCategory
import com.loohp.londontransporteta.common.utils.indexesOf
import com.loohp.londontransporteta.compose.AdaptiveTopBottomLayout
import com.loohp.londontransporteta.compose.AltRoute
import com.loohp.londontransporteta.compose.ArrowBack
import com.loohp.londontransporteta.compose.AutoResizeText
import com.loohp.londontransporteta.compose.CalendarClock
import com.loohp.londontransporteta.compose.ChangedEffect
import com.loohp.londontransporteta.compose.ConditionalComposable
import com.loohp.londontransporteta.compose.DepartureBoard
import com.loohp.londontransporteta.compose.FontSizeRange
import com.loohp.londontransporteta.compose.Fullscreen
import com.loohp.londontransporteta.compose.FullscreenExit
import com.loohp.londontransporteta.compose.IconPainterLayer
import com.loohp.londontransporteta.compose.NotificationImportant
import com.loohp.londontransporteta.compose.PlatformButton
import com.loohp.londontransporteta.compose.PlatformFilledTonalIconToggleButton
import com.loohp.londontransporteta.compose.PlatformIcon
import com.loohp.londontransporteta.compose.PlatformIcons
import com.loohp.londontransporteta.compose.PlatformModalBottomSheet
import com.loohp.londontransporteta.compose.PlatformTab
import com.loohp.londontransporteta.compose.PlatformTabRow
import com.loohp.londontransporteta.compose.PlatformCircularProgressIndicator
import com.loohp.londontransporteta.compose.PlatformText
import com.loohp.londontransporteta.compose.PlatformTopAppBar
import com.loohp.londontransporteta.compose.RightToLeftRow
import com.loohp.londontransporteta.compose.Timer
import com.loohp.londontransporteta.compose.UTurnRight
import com.loohp.londontransporteta.compose.applyIf
import com.loohp.londontransporteta.compose.animateScrollToPageClearingFocus
import com.loohp.londontransporteta.compose.collectAsStateMultiplatform
import com.loohp.londontransporteta.compose.currentLocalWindowSize
import com.loohp.londontransporteta.compose.isNarrow
import com.loohp.londontransporteta.compose.plainTooltip
import com.loohp.londontransporteta.compose.platformHorizontalDividerShadow
import com.loohp.londontransporteta.compose.platformBackgroundColor
import com.loohp.londontransporteta.compose.platformLocalContentColor
import com.loohp.londontransporteta.compose.platformLocalTextStyle
import com.loohp.londontransporteta.compose.platformPrimaryContainerColor
import com.loohp.londontransporteta.compose.platformSurfaceContainerColor
import com.loohp.londontransporteta.compose.rememberAutoResizeTextState
import com.loohp.londontransporteta.compose.rememberIsInPipMode
import com.loohp.londontransporteta.compose.rememberPlatformModalBottomSheetState
import com.loohp.londontransporteta.compose.userMarquee
import com.loohp.londontransporteta.utils.withRailContrast
import com.loohp.londontransporteta.utils.Small
import com.loohp.londontransporteta.utils.adjustBrightness
import com.loohp.londontransporteta.utils.asAnnotatedString
import com.loohp.londontransporteta.utils.asContentAnnotatedString
import com.loohp.londontransporteta.utils.checkNotificationPermission
import com.loohp.londontransporteta.utils.clamp
import com.loohp.londontransporteta.utils.clearColors
import com.loohp.londontransporteta.utils.dp
import com.loohp.londontransporteta.utils.equivalentDp
import com.loohp.londontransporteta.utils.getColor
import com.loohp.londontransporteta.utils.getGPSLocation
import com.loohp.londontransporteta.utils.getOperatorColor
import com.loohp.londontransporteta.utils.pixelsToDp
import com.loohp.londontransporteta.utils.sp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.absoluteValue
import kotlin.math.min
import kotlin.time.Duration.Companion.milliseconds


enum class StopsTabItemType {
    STOPS, TIMES, NOTICES, TIMETABLE
}

@Immutable
data class ListStopsTabItem(
    val title: LocalizedText,
    val iconLayers: List<IconPainterLayer>,
    val color: Color? = null,
    val type: StopsTabItemType
) {
    constructor(
        title: LocalizedText,
        icon: @Composable () -> Painter,
        color: Color? = null,
        type: StopsTabItemType
    ): this(
        title = title,
        iconLayers = listOf(IconPainterLayer(icon)),
        color = color,
        type = type
    )
}

val busListStopsTabItem = listOf(
    ListStopsTabItem(
        title = "Stops".asLocalizedText(),
        icon = { PlatformIcons.Outlined.DepartureBoard },
        type = StopsTabItemType.STOPS
    ),
    ListStopsTabItem(
        title = "Times".asLocalizedText(),
        icon = { PlatformIcons.Outlined.Timer },
        type = StopsTabItemType.TIMES
    ),
    ListStopsTabItem(
        title = "Notices".asLocalizedText(),
        icon = { PlatformIcons.Outlined.NotificationImportant },
        type = StopsTabItemType.NOTICES
    ),
    ListStopsTabItem(
        title = "Timetable".asLocalizedText(),
        icon = { PlatformIcons.Outlined.CalendarClock },
        type = StopsTabItemType.TIMETABLE
    )
)

fun listStopsTabItem(co: Operator): List<ListStopsTabItem> {
    return when {
        co === Operator.BUSES -> busListStopsTabItem.filter {
            it.type in setOf(StopsTabItemType.STOPS, StopsTabItemType.TIMES, StopsTabItemType.TIMETABLE, StopsTabItemType.NOTICES)
        }
        co === Operator.RAIL_REPLACEMENT_BUS -> busListStopsTabItem.filter {
            it.type == StopsTabItemType.STOPS || it.type == StopsTabItemType.TIMETABLE
        }
        co.isRail -> {
            val supportsTimes = co.hasTfLTimetable
            busListStopsTabItem.filter {
                it.type == StopsTabItemType.STOPS || it.type == StopsTabItemType.NOTICES ||
                    (supportsTimes && it.type == StopsTabItemType.TIMES)
            }
        }
        else -> busListStopsTabItem
    }
}

expect fun updateBrowserState(title: String, url: String)

@OptIn(ExperimentalMaterial3Api::class, ReduceDataOmitted::class)
@Composable
fun RouteDetailsInterface(instance: AppActiveContext) {
    val route by remember(instance) { derivedStateOf { when (val r = instance.compose.data["route"]) {
        is StopIndexedRouteSearchResultEntry -> r
        is RouteSearchResultEntry -> r.toStopIndexed(instance)
        is Route -> r.toRouteSearchResult(instance).toStopIndexed(instance)
        else -> throw RuntimeException("Missing Route")
    } } }

    var reverseRoute: RouteSearchResultEntry? by remember { mutableStateOf(null) }
    val similarRoutes: MutableMap<Route, ImmutableList<StopIndexedRouteSearchResultEntry>> = remember { mutableStateMapOf() }

    val routeNumber by remember { derivedStateOf { route.route!!.routeNumber } }
    val co by remember { derivedStateOf { route.co } }
    val bound by remember { derivedStateOf { route.route!!.idBound(co) } }

    var isNightRoute by remember { mutableStateOf(false) }
    val londonBadge = rememberLondonBusRouteBadge(route.route!!, co, instance)
    val color by remember { derivedStateOf { co.getColor(routeNumber, Color.White) } }

    var notices: List<RouteNotice>? by remember(co, routeNumber) { mutableStateOf(null) }
    var noticesFailed by remember(co, routeNumber) { mutableStateOf(false) }
    var noticeAttempt by remember(co, routeNumber) { mutableIntStateOf(0) }
    val upcomingFeed = if (co == Operator.BUSES) {
        rememberUpcomingFeed(listOf(routeNumber.lowercase()), upcomingSevenDays())
    } else null
    val upcomingNoticeCount = remember(upcomingFeed?.notices, notices) {
        upcomingFeed?.countOutside(notices.orEmpty().filterIsInstance<RouteNoticeText>().map { it.content.en }) ?: 0
    }
    val noticeBadgeCount = (notices?.count { co.isLondonTransport || it.importance == RouteNoticeImportance.IMPORTANT } ?: 0) +
        upcomingNoticeCount

    val alertCheckRoute by remember { derivedStateOf { route.route!!.getSpecialRouteAlerts(instance).contains(SpecialRouteAlerts.CheckRoute) } }

    val routeBranches by remember { derivedStateOf { Registry.getInstance(instance).getAllBranchRoutes(routeNumber, bound, co) } }
    val selectedBranchState = remember {
        mutableStateOf(if (co.isRail) route.route!! else
            routeBranches.currentBranchStatus(currentLocalDateTime(), instance, false).asSequence().sortedByDescending { it.value.activeness }.first().key)
    }
    var selectedBranch by selectedBranchState
    val selectedStop = remember { mutableIntStateOf(
        ((instance.compose.data["scrollToStop"] as? String)?: (instance.compose.data["stopId"] as? String))
            ?.let { id ->
                val stopIndex = instance.compose.data["stopIndex"] as? Int?: 0
                val allStops = Registry.getInstance(instance).getAllStops(routeNumber, bound, co)
                val index = allStops.indexesOf { it.stopId == id || (co.isRail && id in it.mergedStopIds) }
                    .minBy { (it - stopIndex).absoluteValue }
                if (index >= 0) {
                    index + 1
                } else {
                    null
                }
            }
            ?: route.stopInfoIndex.takeIf { it >= 0 }?.let { it + 1 }?: 1
    ) }
    val allStops by remember { derivedStateOf { Registry.getInstance(instance).getAllStops(routeNumber, bound, co) } }

    LaunchedEffect(selectedStop.intValue, routeBranches) {
        val stop = allStops.getOrNull(selectedStop.intValue - 1)
        if (stop != null) selectedBranch = selectedBranch.londonRailBranchAtStop(co, stop)
    }

    val launchedWithStop = remember { route.stopInfo != null || instance.compose.data.containsKey("scrollToStop") || instance.compose.data.containsKey("stopId") }

    val listStopsTabItem by remember { derivedStateOf { listStopsTabItem(co) } }

    val pagerState = rememberPagerState(
        initialPage = (instance.compose.data["page"] as? Int?: 0).coerceAtMost(listStopsTabItem.size - 1)
    ) { listStopsTabItem.size }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val pagerScrollEnabled = remember { mutableStateOf(true) }

    val sheetState = rememberPlatformModalBottomSheetState()
    var showingSimilarRoutes by rememberSaveable { mutableStateOf(false) }

    var location: OriginData? by remember { mutableStateOf(null) }
    var timetableStopSelected by rememberSaveable(route.routeKey) { mutableStateOf(false) }

    val timesStartIndexState = remember { mutableIntStateOf(1) }
    val timesInitState = remember { mutableStateOf(false) }
    var showTraffic by rememberSaveable(route.routeKey) { mutableStateOf(false) }

    val optAlightReminderService by AlightReminderService.currentInstance.collectAsStateMultiplatform()
    val alightReminderService by remember { derivedStateOf { optAlightReminderService.value } }
    val isActiveReminderService by remember { derivedStateOf { alightReminderService?.selectedRoute?.let { routeBranches.contains(it) } == true } }


    var waypoints by remember { mutableStateOf(if (co.isTrain) route.defaultWaypoints(instance) else selectedBranch.defaultWaypoints(instance)) }

    var pinnedSectionSize: IntSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect (allStops, selectedBranch) {
        if (co.isLondonTransport) return@LaunchedEffect
        CoroutineScope(Dispatchers.IO).launch {
            val waypointsAsync = Registry.getInstance(instance).getRouteWaypoints(selectedBranch, instance).await()
            withContext(Dispatchers.Main) {
                waypoints = waypointsAsync
            }
        }
    }
    LaunchedEffect (route, routeNumber, co) {
        CoroutineScope(Dispatchers.IO).launch {
            val nightRoute = !co.isLondonTransport && co.isBus && calculateServiceTimeCategory(routeNumber, co) {
                Registry.getInstance(instance)
                    .getAllBranchRoutes(routeNumber, route.route!!.idBound(co), co)
                    .createTimetable(instance, false).getServiceTimeCategory()
            } == ServiceTimeCategory.NIGHT
            withContext(Dispatchers.Main) {
                isNightRoute = nightRoute
            }
        }
    }
    LaunchedEffect (Unit) {
        checkNotificationPermission(instance, true) { /* do nothing */ }
    }

    instance.compose.setStatusNavBarColor(
        status = platformPrimaryContainerColor,
        nav = platformSurfaceContainerColor
    )

    ChangedEffect (pagerState.currentPage) {
        instance.compose.data["page"] = pagerState.currentPage
    }
    LaunchedEffect (showingSimilarRoutes) {
        ScreenState.hasInterruptElement.value = showingSimilarRoutes
    }
    LaunchedEffect (isActiveReminderService) {
        if (isActiveReminderService) {
            while (true) {
                alightReminderService?.let {
                    selectedBranch = it.selectedRoute
                    selectedStop.value = it.currentStop.index
                }
                delay(1000.milliseconds)
            }
        }
    }
    LaunchedEffect (Unit) {
        if (!launchedWithStop) {
            val fastResult = getGPSLocation(instance, LocationPriority.FASTER).awaitWithTimeout(3000)
            if (fastResult?.isSuccess == true) {
                val pos = fastResult.location!!
                if (allStops.any(2) { it.stop.location.distance(pos) < 0.1 }) {
                    val result = getGPSLocation(instance).await()
                    if (result?.isSuccess == true) {
                        location = result.location!!.asOriginData(true)
                    }
                } else {
                    location = fastResult.location!!.asOriginData(true)
                }
            }
        }
    }
    val londonNoticesVisible = co == Operator.BUSES &&
        listStopsTabItem.getOrNull(pagerState.currentPage)?.type == StopsTabItemType.NOTICES
    LaunchedEffect(co, routeNumber, noticeAttempt, londonNoticesVisible) {
        if (!londonNoticesVisible && (notices != null || noticesFailed)) return@LaunchedEffect
        noticesFailed = false
        try {
            notices = LondonBusNotices.get(routeNumber, co)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            noticesFailed = true
        }
    }
    LaunchedEffect (route) {
        CoroutineScope(Dispatchers.IO).launch {
            launch {
                val reverse = route.findReverse(instance)
                withContext(Dispatchers.Main) { reverseRoute = reverse }
            }
            for (branch in routeBranches) {
                launch {
                    val result = branch.findSimilarRoutes(co, instance).takeIf { it.isNotEmpty() }?.toStopIndexed(instance)?.asImmutableList()
                    withContext(Dispatchers.Main) {
                        if (result == null) {
                            similarRoutes.remove(branch)
                        } else {
                            similarRoutes[branch] = result
                        }
                    }
                }
            }
        }
    }
    LaunchedEffect (route, selectedBranch, selectedStop.intValue) {
        val stopIndex = selectedStop.intValue
        val stop = allStops[stopIndex - 1]
        updateBrowserState("${co.getDisplayName(routeNumber, Shared.language)} ${co.getDisplayRouteNumber(routeNumber)} ${selectedBranch.resolvedDest(true)[Shared.language]} ${if (!co.isTrain) "${stopIndex}." else ""} ${stop.stop.name[Shared.language]}", selectedBranch.getDeepLink(instance, stop.stopId, stopIndex))
    }
    DisposableEffect (Unit) {
        onDispose { updateBrowserState("", BASE_URL) }
    }

    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        val darkMode = Shared.theme.isDarkMode
        TemporaryPinInterface(
            instance = instance,
            onSizeChange = { scope.launch { pinnedSectionSize = it } }
        )
        PlatformTopAppBar(
            modifier = Modifier.applyIf(
                predicate = { pinnedSectionSize != IntSize.Zero },
                apply = { applyIf(composePlatform is ComposePlatform.AndroidPlatform) { consumeWindowInsets(WindowInsets.statusBars) } }
            ),
            title = {
                @Suppress("RemoveExplicitTypeArguments")
                ConditionalComposable<RowScope>(
                    condition = composePlatform.applePlatform && similarRoutes[selectedBranch] != null,
                    ifTrue = { content ->
                        PlatformButton(
                            modifier = Modifier
                                .applyIf(!composePlatform.applePlatform) { weight(1F) }
                                .plainTooltip("Similar Routes"),
                            shape = RoundedCornerShape(0.dp),
                            colors = ButtonDefaults.clearColors(),
                            contentPadding = PaddingValues(0.dp),
                            onClick = { showingSimilarRoutes = true },
                            content = content
                        )
                    },
                    ifFalse = { content ->
                        Row(
                            modifier = Modifier.applyIf(!composePlatform.applePlatform) { weight(1F) },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Start,
                            content = content
                        )
                    },
                    content = {
                        val autoResizeTextState = rememberAutoResizeTextState(FontSizeRange(max = 22.dp.sp, step = 0.5F.sp))
                        var lineCount by remember { mutableIntStateOf(1) }
                        val badgeBackground = londonBadge?.background ?: Color.Black.takeIf { isNightRoute && !darkMode }
                        PlatformText(
                            modifier = Modifier
                                .applyIf(lineCount == 1) { alignByBaseline() }
                                .applyIf(badgeBackground != null) {
                                    padding(horizontal = 3.sp.dp).drawBehind {
                                        drawRoundRect(
                                            topLeft = Offset(-3.sp.toPx(), 1.sp.toPx() + (if (composePlatform.browserEnvironment) 3 else 0).sp.toPx()),
                                            size = Size(size.width + 6.sp.toPx(), size.height - (if (composePlatform.applePlatform) 2 else 3).sp.toPx()),
                                            cornerRadius = CornerRadius(4.sp.toPx()),
                                            color = badgeBackground ?: Color.Black
                                        )
                                    }
                                },
                            text = co.getListDisplayRouteNumber(routeNumber, true),
                            fontSize = 30.dp.sp.clamp(max = 33.dp),
                            lineHeight = 1.1F.em,
                            color = londonBadge?.foreground ?: if (isNightRoute) (if (darkMode) Color.Yellow else Color.White) else Color.Unspecified
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        AutoResizeText(
                            modifier = Modifier.alignByBaseline(),
                            textAlign = TextAlign.Start,
                            lineHeight = 1.1F.em,
                            autoResizeTextState = autoResizeTextState,
                            maxLines = 1,
                            text = routeDestinationPrefix[Shared.language].asAnnotatedString(SpanStyle(fontSize = TextUnit.Small))
                        )
                        AutoResizeText(
                            modifier = Modifier
                                .alignByBaseline()
                                .userMarquee(),
                            overflow = TextOverflow.Ellipsis,
                            text = route.route!!.resolvedDestWithBranchFormatted(false, selectedBranch, selectedStop.intValue, allStops[selectedStop.intValue - 1].stopId, instance)[Shared.language].asContentAnnotatedString().annotatedString,
                            autoResizeTextState = autoResizeTextState,
                            lineHeight = 1.1F.em,
                            maxLines = 2,
                            onTextLayout = { lineCount = it.lineCount }
                        )
                    }
                )
            },
            navigationIcon = {
                PlatformButton(
                    modifier = Modifier
                        .size(45.dp)
                        .clip(CircleShape),
                    colors = ButtonDefaults.textButtonColors(
                        containerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent
                    ),
                    contentPadding = PaddingValues(0.dp),
                    onClick = { instance.finish() }
                ) {
                    PlatformIcon(
                        modifier = Modifier.size(30.dp),
                        painter = PlatformIcons.AutoMirrored.Filled.ArrowBack,
                        tint = platformLocalContentColor,
                        contentDescription = "Back"
                    )
                }
            },
            actions = {
                RightToLeftRow(
                    modifier = Modifier
                        .height(45.dp)
                        .animateContentSize()
                ) {
                    if (reverseRoute != null) {
                        PlatformButton(
                            modifier = Modifier
                                .size(45.dp)
                                .clip(CircleShape)
                                .plainTooltip("Reverse Direction"),
                            colors = ButtonDefaults.textButtonColors(
                                containerColor = Color.Transparent,
                                disabledContainerColor = Color.Transparent
                            ),
                            contentPadding = PaddingValues(0.dp),
                            onClick = {
                                CoroutineScope(Dispatchers.IO).launch {
                                    reverseRoute?.let {
                                        Registry.getInstance(instance).addLastLookupRoute(it.routeKey, instance)
                                        val intent = AppIntent(instance, AppScreen.LIST_STOPS)
                                        intent.putExtra("route", it)
                                        if (HistoryStack.historyStack.value.last().screenGroup == AppScreenGroup.ROUTE_STOPS) {
                                            instance.startActivity(AppIntent(instance, AppScreen.DUMMY))
                                            delay(300.milliseconds)
                                        }
                                        instance.startActivity(intent)
                                        instance.compose.finishSelfOnly()
                                    }
                                }
                            }
                        ) {
                            PlatformIcon(
                                modifier = Modifier.size(30.dp),
                                painter = PlatformIcons.Outlined.UTurnRight,
                                tint = platformLocalContentColor,
                                contentDescription = "Reverse Direction"
                            )
                        }
                    }
                    if (!composePlatform.applePlatform && similarRoutes[selectedBranch] != null) {
                        PlatformButton(
                            modifier = Modifier
                                .size(45.dp)
                                .clip(CircleShape)
                                .plainTooltip("Similar Routes"),
                            colors = ButtonDefaults.textButtonColors(
                                containerColor = Color.Transparent,
                                disabledContainerColor = Color.Transparent
                            ),
                            contentPadding = PaddingValues(0.dp),
                            onClick = { showingSimilarRoutes = true }
                        ) {
                            PlatformIcon(
                                modifier = Modifier.size(30.dp),
                                painter = PlatformIcons.AutoMirrored.Outlined.AltRoute,
                                tint = platformLocalContentColor,
                                contentDescription = "Similar Routes"
                            )
                        }
                    }
                }
            },
            iosDivider = { /* do nothing */ }
        )
        if (listStopsTabItem.size > 1) {
            val autoFontSizeState = rememberAutoResizeTextState(
                fontSizeRange = FontSizeRange(min = 11F.dp.sp, max = 16F.sp),
                preferSingleLine = true
            )
            PlatformTabRow(
                modifier = Modifier
                    .applyIf(composePlatform.applePlatform) { platformHorizontalDividerShadow() },
                selectedTabIndex = pagerState.currentPage
            ) {
                listStopsTabItem.forEachIndexed { index, (title, iconLayers, color, type) ->
                    PlatformTab(
                        selected = index == pagerState.currentPage,
                        onClick = { scope.launch { pagerState.animateScrollToPageClearingFocus(index, focusManager) } },
                        icon = {
                            Box {
                                for ((icon, overrideColor, modifier) in iconLayers) {
                                    PlatformIcon(
                                        modifier = Modifier.size(18F.sp.dp).run(modifier),
                                        painter = icon.invoke(),
                                        tint = overrideColor?: color,
                                        contentDescription = title[Shared.language]
                                    )
                                }
                            }
                        },
                        text = {
                            Row(
                                modifier = Modifier.applyIf(composePlatform.applePlatform) { padding(horizontal = 5.dp) },
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AutoResizeText(
                                    autoResizeTextState = autoFontSizeState,
                                    lineHeight = 1.1F.em,
                                    text = title[Shared.language]
                                )
                                when (type) {
                                    StopsTabItemType.NOTICES -> {
                                        androidx.compose.animation.AnimatedVisibility(
                                            visible = noticeBadgeCount > 0,
                                            enter = fadeIn() + expandHorizontally(),
                                            exit = shrinkHorizontally() + fadeOut(),
                                        ) {
                                            val density = LocalDensity.current
                                            val textMeasurer = rememberTextMeasurer()
                                            val textToDraw = noticeBadgeCount.getCircledNumber()
                                            val style = platformLocalTextStyle.copy(
                                                fontSize = with(density) { (autoFontSizeState.value.fontSize.toPx() - 0.5F.sp.toPx()).toSp() },
                                                color = platformLocalContentColor
                                            )
                                            val textLayoutResult = remember(textMeasurer, title[Shared.language], textToDraw, style) {
                                                textMeasurer.measure(textToDraw, style) to textMeasurer.measure(title[Shared.language], style)
                                            }
                                            Canvas(
                                                modifier = Modifier.size(
                                                    width = textLayoutResult.first.size.width.equivalentDp,
                                                    height = autoFontSizeState.value.fontSize.dp
                                                ),
                                            ) {
                                                val (textLayout, controlLayout) = textLayoutResult
                                                val (width, height) = textLayout.size
                                                val shiftUp = (textLayout.firstBaseline - controlLayout.firstBaseline).coerceAtLeast(0F)
                                                drawText(
                                                    textMeasurer = textMeasurer,
                                                    text = textToDraw,
                                                    style = style,
                                                    topLeft = Offset(
                                                        x = center.x - width / 2,
                                                        y = center.y - height / 2 - shiftUp,
                                                    )
                                                )
                                            }
                                        }
                                    }
                                    else -> { /* do nothing */ }
                                }
                            }
                        }
                    )
                }
            }
        }
        HorizontalPager(
            modifier = Modifier.weight(1F),
            state = pagerState,
            userScrollEnabled = pagerScrollEnabled.value
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .applyIf(composePlatform is ComposePlatform.AndroidPlatform) {
                        consumeWindowInsets(WindowInsets.statusBars)
                    }
            ) {
                val item = listStopsTabItem[it]
                when (item.type) {
                    StopsTabItemType.STOPS -> MapStopsInterface(instance, location.takeUnless { timetableStopSelected }, route, selectedStop, selectedBranchState, waypoints, alertCheckRoute, isActiveReminderService, pagerScrollEnabled, pinnedSectionSize, pagerState.currentPage == it)
                    StopsTabItemType.TIMES -> Column(Modifier.fillMaxSize()) {
                        val subtabState = rememberSaveableStateHolder()
                        if (co === Operator.BUSES) {
                            PlatformTabRow(selectedTabIndex = if (showTraffic) 1 else 0) {
                                PlatformTab(
                                    selected = !showTraffic,
                                    onClick = { showTraffic = false },
                                    text = { PlatformText("Journey Times") }
                                )
                                PlatformTab(
                                    selected = showTraffic,
                                    onClick = { showTraffic = true },
                                    text = { PlatformText("Traffic Snapshots") }
                                )
                            }
                        }
                        if (co === Operator.BUSES && showTraffic) {
                            if (pagerState.currentPage == it) {
                                subtabState.SaveableStateProvider("traffic") {
                                    val cameraRows by produceState<List<List<LondonTrafficSnapshots.Camera>>?>(
                                        null, instance, selectedBranch, allStops
                                    ) {
                                        value = null
                                        val cameras = LondonTrafficSnapshots.load(instance)
                                        value = if (cameras.isNullOrEmpty()) emptyList() else {
                                            val path = Registry.getInstance(instance).getRouteWaypoints(selectedBranch, instance).await()
                                            LondonTrafficSnapshots.match(path, cameras, selectedBranch, allStops)
                                        }
                                    }
                                    val rows = cameraRows
                                    if (rows == null) {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            PlatformCircularProgressIndicator()
                                        }
                                    } else {
                                        ListStopsEtaInterface(
                                            instance, ListStopsInterfaceType.TRAFFIC_SNAPSHOTS, null, route,
                                            selectedStop, selectedBranchState, trafficSnapshots = rows
                                        )
                                    }
                                }
                            }
                        } else {
                            subtabState.SaveableStateProvider("times") {
                                ListStopsEtaInterface(
                                    instance, ListStopsInterfaceType.TIMES, location, route, selectedStop, selectedBranchState,
                                    timesStartIndexState = timesStartIndexState, timesInitState = timesInitState,
                                    timesVisible = !co.isLondonTransport || pagerState.currentPage == it
                                )
                            }
                        }
                    }
                    StopsTabItemType.NOTICES -> NoticeInterface(
                        instance,
                        notices?.asImmutableList(),
                        emptyMessage = "TfL has no notices for this route.".takeIf { co.isLondonTransport },
                        showSingleInline = co.isLondonTransport,
                        retry = if (noticesFailed) ({ noticeAttempt++ }) else null,
                        upcomingBusRoute = routeNumber.takeIf { londonNoticesVisible },
                        upcomingFeed = upcomingFeed
                    )
                    StopsTabItemType.TIMETABLE -> {
                        if (co == Operator.BUSES || co === Operator.RAIL_REPLACEMENT_BUS) {
                            val replacementSchedules = if (co === Operator.RAIL_REPLACEMENT_BUS) {
                                val stopIndex = (selectedStop.intValue - 1).coerceIn(0, allStops.lastIndex.coerceAtLeast(0))
                                allStops.getOrNull(stopIndex)?.let {
                                    Registry.getInstance(instance).replacementBusTimetable(route.route!!, stopIndex, it.stopId)
                                }.orEmpty()
                            } else null
                            LondonBusTimetableInterface(
                                instance = instance,
                                routeNumber = routeNumber,
                                direction = bound,
                                stops = allStops,
                                selectedIndex = selectedStop.intValue - 1,
                                visible = pagerState.currentPage == it,
                                replacementSchedules = replacementSchedules,
                                onStopSelected = { index ->
                                    timetableStopSelected = true
                                    selectedStop.intValue = index + 1
                                }
                            )
                        } else {
                            val timetableColor = if (co.isRail) color.withRailContrast(platformBackgroundColor)
                                else if (darkMode) color else color.adjustBrightness(0.85F)
                            TimetableInterface(instance, routeBranches.asImmutableList()) { timetableColor }
                        }
                    }
                }
            }
        }
    }

    if (showingSimilarRoutes) {
        PlatformModalBottomSheet(
            onDismissRequest = { showingSimilarRoutes = false },
            sheetState = sheetState
        ) {
            Scaffold(
                topBar = {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(platformPrimaryContainerColor)
                            .padding(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CompositionLocalProvider(
                            LocalContentColor provides contentColorFor(platformPrimaryContainerColor)
                        ) {
                            PlatformText(
                                modifier = Modifier.fillMaxWidth(),
                                text = "Similar Routes",
                                fontSize = 25.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                },
                content = { padding ->
                    Box(
                        modifier = Modifier.padding(padding)
                    ) {
                        ListRoutesInterface(
                            instance = instance,
                            routes = similarRoutes[selectedBranch]?: persistentListOf(),
                            checkSpecialDest = false,
                            listType = RouteListType.NORMAL,
                            showEta = false,
                            refreshWhenSizeChange = false,
                            showCircularOrigin = false,
                            recentSort = RecentSortMode.DISABLED,
                            proximitySortOrigin = null,
                            showEmptyText = true
                        )
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapStopsInterface(
    instance: AppActiveContext,
    location: OriginData?,
    listRoute: RouteSearchResultEntry,
    selectedStopState: MutableIntState,
    selectedBranchState: MutableState<Route>,
    waypoints: RouteWaypoints,
    alertCheckRoute: Boolean,
    isActiveReminderService: Boolean,
    pagerScrollEnabled: MutableState<Boolean>,
    pinnedSectionSize: IntSize,
    mapPageVisible: Boolean
) {
    val mapExpandedState = remember { mutableStateOf(false) }
    var mapExpanded by mapExpandedState

    val window = currentLocalWindowSize

    val routeNumber by remember(listRoute) { derivedStateOf { listRoute.route!!.routeNumber } }
    val co by remember(listRoute) { derivedStateOf { listRoute.co } }
    val bound by remember(listRoute) { derivedStateOf { listRoute.route!!.idBound(co) } }


    val allStops by remember(listRoute) { derivedStateOf { Registry.getInstance(instance).getAllStops(routeNumber, bound, co) } }


    val pipMode = rememberIsInPipMode(instance)

    if (Shared.showRouteMap && !pipMode) {
        val branch by selectedBranchState
        var londonWaypoints by remember(branch) { mutableStateOf<RouteWaypoints?>(null) }
        LaunchedEffect(branch, mapPageVisible) {
            if (co.isLondonTransport && mapPageVisible && londonWaypoints == null) {
                val pending = Registry.getInstance(instance).getRouteWaypoints(branch, instance)
                try {
                    londonWaypoints = pending.await().takeIf { it.isHighRes }
                } finally {
                    pending.cancel()
                }
            }
        }
        val displayedWaypoints = if (co.isLondonTransport) {
            londonWaypoints ?: remember(branch) { branch.defaultWaypoints(instance) }
        } else {
            waypoints
        }

        AdaptiveTopBottomLayout(
            modifier = Modifier.fillMaxWidth(),
            context = instance,
            animateSize = true,
            bottomSize = { when {
                !it.isNarrow -> min(432F, (window.width / 2F).pixelsToDp(instance) + 20F).dp
                mapExpanded -> 220.dp
                else -> ((window.height - pinnedSectionSize.height) / 11F * 6F + 20F).pixelsToDp(instance).dp
            } },
            top = { screenSize ->
                Column(
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1F)
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    awaitFirstDown(pass = PointerEventPass.Initial)
                                    pagerScrollEnabled.value = false
                                    while (true) {
                                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                        if (event.type == PointerEventType.Release) {
                                            pagerScrollEnabled.value = true
                                            break
                                        }
                                    }
                                }
                            }
                    ) {
                        MapRouteInterface(
                            instance = instance,
                            waypoints = displayedWaypoints,
                            stops = allStops.asImmutableList(),
                            selectedStopState = selectedStopState,
                            useSizeToggle = screenSize.isNarrow,
                            sizeToggleState = mapExpandedState,
                            mapVisible = mapPageVisible,
                            routeDirection = branch.idBound(co)
                        )
                        if (screenSize.isNarrow) {
                            PlatformFilledTonalIconToggleButton(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .plainTooltip("Toggle Map Size"),
                                checked = mapExpanded,
                                onCheckedChange = { mapExpanded = !mapExpanded },
                                shape = CircleShape
                            ) {
                                PlatformIcon(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .align(Alignment.Center),
                                    painter = if (mapExpanded) PlatformIcons.Outlined.FullscreenExit else PlatformIcons.Outlined.Fullscreen,
                                    contentDescription = "Toggle Map Size"
                                )
                            }
                        }
                    }
                    if (screenSize.isNarrow) {
                        HorizontalDivider()
                    }
                }
            },
            bottom = { _ ->
                ListStopsEtaInterface(instance, if (isActiveReminderService) ListStopsInterfaceType.ALIGHT_REMINDER else ListStopsInterfaceType.ETA, location, listRoute, selectedStopState, selectedBranchState, alertCheckRoute)
            }
        )
    } else {
        Box (
            modifier = Modifier
                .fillMaxSize()
                .applyIf(composePlatform is ComposePlatform.AndroidPlatform) { consumeWindowInsets(WindowInsets.statusBars) }
        ) {
            ListStopsEtaInterface(instance, if (isActiveReminderService) ListStopsInterfaceType.ALIGHT_REMINDER else ListStopsInterfaceType.ETA, location, listRoute, selectedStopState, selectedBranchState, alertCheckRoute)
        }
    }
}
