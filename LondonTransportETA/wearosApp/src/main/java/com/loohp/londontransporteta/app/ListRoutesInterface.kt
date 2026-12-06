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

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateValue
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.requiredWidthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.ExperimentalWearFoundationApi
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import com.loohp.londontransporteta.R
import com.loohp.londontransporteta.common.appcontext.AppActiveContext
import com.loohp.londontransporteta.common.appcontext.AppIntent
import com.loohp.londontransporteta.common.appcontext.AppScreen
import com.loohp.londontransporteta.common.objects.Coordinates
import com.loohp.londontransporteta.common.objects.GeneralDirection
import com.loohp.londontransporteta.common.objects.Operator
import com.loohp.londontransporteta.common.objects.RecentSortMode
import com.loohp.londontransporteta.common.objects.RouteListType
import com.loohp.londontransporteta.common.objects.RouteSortMode
import com.loohp.londontransporteta.common.objects.RouteSortPreference
import com.loohp.londontransporteta.common.objects.StopIndexedRouteSearchResultEntry
import com.loohp.londontransporteta.common.objects.asStop
import com.loohp.londontransporteta.common.objects.routeDestinationPrefix
import com.loohp.londontransporteta.common.objects.bySortModes
import com.loohp.londontransporteta.common.objects.endOfLineText
import com.loohp.londontransporteta.common.objects.extendedDisplayName
import com.loohp.londontransporteta.common.objects.firstCo
import com.loohp.londontransporteta.common.objects.getDisplayFormattedName
import com.loohp.londontransporteta.common.objects.getListDisplayRouteNumber
import com.loohp.londontransporteta.common.objects.getRouteRemarks
import com.loohp.londontransporteta.common.objects.identifyGeneralDirections
import com.loohp.londontransporteta.common.objects.identifyStopCo
import com.loohp.londontransporteta.common.objects.isCircular
import com.loohp.londontransporteta.common.objects.next
import com.loohp.londontransporteta.common.objects.requireSmallerFontForRouteDisplay
import com.loohp.londontransporteta.common.objects.resolvedDestFormatted
import com.loohp.londontransporteta.common.objects.uniqueKey
import com.loohp.londontransporteta.common.shared.LondonBusStopClosures
import com.loohp.londontransporteta.common.shared.Registry
import com.loohp.londontransporteta.common.shared.Registry.ETAQueryResult
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.common.shared.Shared.getResolvedText
import com.loohp.londontransporteta.common.utils.FormattedText
import com.loohp.londontransporteta.common.utils.asFormattedText
import com.loohp.londontransporteta.common.utils.londonRailWatchColor
import com.loohp.londontransporteta.common.utils.ImmutableState
import com.loohp.londontransporteta.common.utils.asImmutableList
import com.loohp.londontransporteta.common.utils.asImmutableMap
import com.loohp.londontransporteta.common.utils.asImmutableState
import com.loohp.londontransporteta.common.utils.buildImmutableList
import com.loohp.londontransporteta.common.utils.toLocalDateTime
import com.loohp.londontransporteta.compose.AutoResizeText
import com.loohp.londontransporteta.compose.DrawPhaseColorText
import com.loohp.londontransporteta.compose.FontSizeRange
import com.loohp.londontransporteta.compose.FullPageScrollBarConfig
import com.loohp.londontransporteta.compose.RestartEffect
import com.loohp.londontransporteta.compose.fullPageVerticalLazyScrollbar
import com.loohp.londontransporteta.compose.rotaryScroll
import com.loohp.londontransporteta.compose.userMarquee
import com.loohp.londontransporteta.compose.userMarqueeMaxLines
import com.loohp.londontransporteta.shared.WearOSShared
import com.loohp.londontransporteta.theme.LondonTransportETATheme
import com.loohp.londontransporteta.utils.adjustBrightness
import com.loohp.londontransporteta.utils.append
import com.loohp.londontransporteta.utils.asAnnotatedString
import com.loohp.londontransporteta.utils.asContentAnnotatedString
import com.loohp.londontransporteta.utils.clamp
import com.loohp.londontransporteta.utils.clampSp
import com.loohp.londontransporteta.utils.dp
import com.loohp.londontransporteta.utils.findTextLengthDp
import com.loohp.londontransporteta.utils.getColor
import com.loohp.londontransporteta.utils.getOperatorColor
import com.loohp.londontransporteta.utils.scaledSize
import com.loohp.londontransporteta.utils.spToPixels
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.datetime.DateTimeUnit
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.milliseconds


@OptIn(ExperimentalWearFoundationApi::class)
@Composable
fun ListRouteMainElement(
    ambientMode: Boolean,
    instance: AppActiveContext,
    result: ImmutableList<StopIndexedRouteSearchResultEntry>,
    listType: RouteListType,
    showEta: Boolean,
    showCircularOrigin: Boolean,
    recentSort: RecentSortMode,
    proximitySortOrigin: Coordinates?,
    replacementBusesLast: Boolean,
    schedule: (Boolean, String, (() -> Unit)?) -> Unit
) {
    LondonTransportETATheme {
        val scroll = rememberLazyListState()
        val scope = rememberCoroutineScope()

        val etaTextWidth by remember { derivedStateOf { if (showEta) "99".findTextLengthDp(instance, 16F.scaledSize(instance).clampSp(instance, dpMax = 19F)) + 1F else 0F } }

        val defaultTextWidth by remember { derivedStateOf { "N373".findTextLengthDp(instance, 20F.scaledSize(instance).clampSp(instance, dpMax = 23F.scaledSize(instance))) + 1F } }

        val etaUpdateTimes = remember { ConcurrentHashMap<String, Long>().asImmutableState() }
        val etaResults = remember { ConcurrentHashMap<String, ETAQueryResult>().asImmutableState() }

        val lastLookupRoutes by if (listType == RouteListType.RECENT) Shared.lastLookupRoutes.collectAsStateWithLifecycle() else remember { mutableStateOf("") }

        var routeGroupedByDirections: Map<GeneralDirection, List<StopIndexedRouteSearchResultEntry>> by remember { mutableStateOf(emptyMap()) }
        var filterDirections: GeneralDirection? by remember { mutableStateOf(null) }
        val filterRoutesProvider = remember { {
            if (routeGroupedByDirections.isEmpty() || filterDirections == null) {
                result
            } else {
                routeGroupedByDirections[filterDirections]?.asImmutableList()?: persistentListOf()
            }
        } }

        val routeSortPreferenceProvider by remember(listType, recentSort, proximitySortOrigin) { derivedStateOf { {
            if (recentSort.forcedMode) {
                RouteSortPreference(recentSort.defaultSortMode, false)
            } else {
                val preference = Shared.routeSortModePreference[listType]
                val routeSortMode = preference?.routeSortMode?.let { if (it.isLegalMode(
                        allowRecentSort = recentSort == RecentSortMode.CHOICE,
                        allowProximitySort = proximitySortOrigin != null
                    )) it else null }?: RouteSortMode.NORMAL
                val filterTimetableActive = preference?.filterTimetableActive == true
                RouteSortPreference(routeSortMode, filterTimetableActive)
            }
        } } }
        var activeSortMode by remember { mutableStateOf(routeSortPreferenceProvider.invoke()) }

        val sortedByModeProvider = { filterRoutesProvider.invoke().bySortModes(instance, recentSort, listType != RouteListType.RECENT, activeSortMode.filterTimetableActive, proximitySortOrigin, replacementBusesLast).asImmutableMap() }
        var sortedByMode by remember { mutableStateOf(sortedByModeProvider.invoke()) }
        val sortedResults by remember { derivedStateOf { (sortedByMode[activeSortMode.routeSortMode]?: filterRoutesProvider.invoke()).asImmutableList() } }

        LaunchedEffect (Unit) {
            CoroutineScope(Dispatchers.IO).launch {
                val newSorted = sortedByModeProvider.invoke()
                if (newSorted != sortedByMode) {
                    withContext(Dispatchers.Main) { sortedByMode = newSorted }
                    scope.launch {
                        scroll.scrollToItem(0)
                    }
                }
            }
            CoroutineScope(Dispatchers.IO).launch {
                val byDirection = result.identifyGeneralDirections(instance).takeIf { it.size > 1 }.orEmpty()
                withContext(Dispatchers.Main) { routeGroupedByDirections = byDirection }
            }
        }
        RestartEffect {
            val newSorted = sortedByModeProvider.invoke()
            if (newSorted != sortedByMode) {
                sortedByMode = newSorted
                scope.launch {
                    scroll.scrollToItem(0)
                }
            }
        }
        LaunchedEffect (lastLookupRoutes) {
            val newSorted = sortedByModeProvider.invoke()
            if (newSorted != sortedByMode) {
                sortedByMode = newSorted
                if (scroll.firstVisibleItemIndex in 0..2) {
                    scope.launch {
                        scroll.scrollToItem(0)
                    }
                }
            }
        }

        Box (
            modifier = Modifier.fillMaxSize()
        ) {
            LazyColumn (
                modifier = Modifier
                    .fillMaxSize()
                    .fullPageVerticalLazyScrollbar(
                        state = scroll,
                        context = instance,
                        scrollbarConfigFullPage = FullPageScrollBarConfig(
                            alpha = if (ambientMode) 0F else null
                        )
                    )
                    .rotaryScroll(scroll)
                    .composed {
                        LaunchedEffect (activeSortMode) {
                            Shared.routeSortModePreference[listType].let {
                                if (activeSortMode != it) {
                                    Registry.getInstance(instance).setRouteSortModePreference(instance, listType, activeSortMode)
                                }
                            }
                        }
                        this
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                state = scroll
            ) {
                item {
                    when {
                        ambientMode -> {
                            Spacer(modifier = Modifier.size(45.scaledSize(instance).dp))
                        }
                        recentSort == RecentSortMode.FORCED -> {
                            Button(
                                onClick = {
                                    Registry.getInstance(instance).clearLastLookupRoutes(instance)
                                    instance.finish()
                                },
                                modifier = Modifier
                                    .padding(20.dp, 25.dp, 20.dp, 0.dp)
                                    .width(35.scaledSize(instance).dp)
                                    .height(35.scaledSize(instance).dp),
                                colors = ButtonDefaults.buttonColors(
                                    backgroundColor = MaterialTheme.colors.secondary,
                                    contentColor = Color(0xFFFF0000)
                                ),
                                content = {
                                    Icon(
                                        modifier = Modifier.size(17F.scaledSize(instance).sp.clamp(max = 17.dp).dp),
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = "Clear",
                                        tint = Color(0xFFFF0000),
                                    )
                                }
                            )
                        }
                        recentSort == RecentSortMode.CHOICE || proximitySortOrigin != null -> {
                            Column(
                                modifier = Modifier.padding(20.dp, 25.dp, 20.dp, 0.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Button(
                                    onClick = {
                                        activeSortMode = activeSortMode.copy(
                                            routeSortMode = activeSortMode.routeSortMode.nextMode(
                                                allowRecentSort = recentSort == RecentSortMode.CHOICE,
                                                allowProximitySort = proximitySortOrigin != null
                                            )
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth(0.8F)
                                        .height(35.scaledSize(instance).dp),
                                    colors = ButtonDefaults.buttonColors(
                                        backgroundColor = MaterialTheme.colors.secondary,
                                        contentColor = Color(0xFFFFFFFF)
                                    ),
                                    content = {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(0.9F),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                modifier = Modifier.size(17F.scaledSize(instance).sp.clamp(max = 17.dp).dp),
                                                painter = painterResource(R.drawable.baseline_sort_24),
                                                contentDescription = activeSortMode.routeSortMode.sortPrefixedTitle[Shared.language],
                                                tint = MaterialTheme.colors.primary,
                                            )
                                            AutoResizeText(
                                                textAlign = TextAlign.Center,
                                                color = MaterialTheme.colors.primary,
                                                fontSizeRange = FontSizeRange(
                                                    max = 14F.scaledSize(instance).sp.clamp(max = 14.dp)
                                                ),
                                                lineHeight = 14F.scaledSize(instance).sp.clamp(max = 14.dp),
                                                maxLines = 2,
                                                fontWeight = FontWeight.Bold,
                                                text = activeSortMode.routeSortMode.extendedTitle[Shared.language]
                                            )
                                        }
                                    }
                                )
                                Button(
                                    onClick = {
                                        activeSortMode = activeSortMode.copy(
                                            filterTimetableActive = !activeSortMode.filterTimetableActive
                                        )
                                        sortedByMode = sortedByModeProvider.invoke()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth(0.8F)
                                        .height(35.scaledSize(instance).dp),
                                    colors = ButtonDefaults.buttonColors(
                                        backgroundColor = MaterialTheme.colors.secondary,
                                        contentColor = Color(0xFFFFFFFF)
                                    ),
                                    content = {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(0.9F),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                modifier = Modifier.scale(14F.scaledSize(instance).sp.clamp(max = 17.dp).dp / 20.dp),
                                                checked = activeSortMode.filterTimetableActive,
                                                onCheckedChange = null
                                            )
                                            AutoResizeText(
                                                textAlign = TextAlign.Center,
                                                color = MaterialTheme.colors.primary,
                                                fontSizeRange = FontSizeRange(
                                                    max = 14F.scaledSize(instance).sp.clamp(max = 14.dp)
                                                ),
                                                lineHeight = 14F.scaledSize(instance).sp.clamp(max = 14.dp),
                                                maxLines = 2,
                                                fontWeight = FontWeight.Bold,
                                                text = "Prioritize In Service"
                                            )
                                        }
                                    }
                                )
                                if (routeGroupedByDirections.isNotEmpty()) {
                                    Button(
                                        onClick = {
                                            filterDirections = filterDirections.next(routeGroupedByDirections.keys)
                                            sortedByMode = sortedByModeProvider.invoke()
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth(0.8F)
                                            .height(35.scaledSize(instance).dp),
                                        colors = ButtonDefaults.buttonColors(
                                            backgroundColor = MaterialTheme.colors.secondary,
                                            contentColor = Color(0xFFFFFFFF)
                                        ),
                                        content = {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(0.9F),
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    modifier = Modifier.size(17F.scaledSize(instance).sp.clamp(max = 17.dp).dp),
                                                    painter = painterResource(R.drawable.baseline_keyboard_double_arrow_right_24),
                                                    contentDescription = filterDirections.extendedDisplayName[Shared.language],
                                                    tint = MaterialTheme.colors.primary,
                                                )
                                                AutoResizeText(
                                                    textAlign = TextAlign.Center,
                                                    color = MaterialTheme.colors.primary,
                                                    fontSizeRange = FontSizeRange(
                                                        max = 14F.scaledSize(instance).sp.clamp(max = 14.dp)
                                                    ),
                                                    lineHeight = 14F.scaledSize(instance).sp.clamp(max = 14.dp),
                                                    maxLines = 2,
                                                    fontWeight = FontWeight.Bold,
                                                    text = filterDirections.extendedDisplayName[Shared.language]
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                        }
                        else -> {
                            Spacer(modifier = Modifier.size(45.scaledSize(instance).dp))
                        }
                    }
                }
                items(items = sortedResults, key = { route -> route.uniqueKey }) { route ->
                    RouteRow(
                        key = route.uniqueKey,
                        listType = listType,
                        showEta = showEta,
                        showCircularOrigin = showCircularOrigin,
                        defaultTextWidth = defaultTextWidth,
                        route = route,
                        etaTextWidth = etaTextWidth,
                        etaResults = etaResults,
                        etaUpdateTimes = etaUpdateTimes,
                        instance = instance,
                        schedule = schedule
                    )
                    HorizontalDivider(
                        modifier = Modifier
                            .padding(25.dp, 0.dp)
                            .animateItem(),
                        color = Color(0xFF333333).adjustBrightness(if (ambientMode) 0.5F else 1F)
                    )
                }
                item {
                    Spacer(modifier = Modifier.size(45.scaledSize(instance).dp))
                }
            }
            if (ambientMode) {
                Spacer(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(35.scaledSize(instance).dp)
                        .background(
                            Brush.verticalGradient(
                                0F to Color(0xFF000000),
                                1F to Color(0x00000000),
                                startY = 23.scaledSize(instance).spToPixels(instance)
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Transparent),
                    verticalArrangement = Arrangement.Top
                ) {
                    WearOSShared.MainTime()
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Transparent),
                    verticalArrangement = Arrangement.Top
                ) {
                    WearOSShared.MainTime(scroll)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LazyItemScope.RouteRow(
    key: String,
    listType: RouteListType,
    showEta: Boolean,
    showCircularOrigin: Boolean,
    defaultTextWidth: Float,
    route: StopIndexedRouteSearchResultEntry,
    etaTextWidth: Float,
    etaResults: ImmutableState<out MutableMap<String, ETAQueryResult>>,
    etaUpdateTimes: ImmutableState<out MutableMap<String, Long>>,
    instance: AppActiveContext,
    schedule: (Boolean, String, (() -> Unit)?) -> Unit
) {

    val co = route.co

    val routeNumber = route.route!!.routeNumber
    val closed = if (co === Operator.BUSES && route.stopInfo != null) {
        val snapshot by LondonBusStopClosures.state.collectAsStateWithLifecycle()
        snapshot.status(route.stopInfo!!.stopId, routeNumber) != null
    } else false
    val strike = if (closed) TextDecoration.LineThrough else null
    val routeNumberDisplay = co.getListDisplayRouteNumber(routeNumber, true)

    val routeTextWidth = defaultTextWidth
    val railLine = co.takeIf { it.isRail }
    val rawColor = railLine?.let { Color(londonRailWatchColor(it.color)) } ?: co.getColor(routeNumber, Color.White)
    val railEndpoints = remember(route, instance) {
        if (railLine != null) Registry.getInstance(instance).getLondonRailEndpoints(route.route!!, co, route.stopInfo?.stopId) else null
    }
    val dest = railEndpoints?.second?.asFormattedText() ?: route.resolvedDestFormatted(false, instance)[Shared.language]
    val operatorName = remember(route, co) {
        (railLine?.modeLabel?.asFormattedText() ?: co.getDisplayFormattedName(routeNumber, Shared.language))
            .asContentAnnotatedString().annotatedString
    }

    val operatingDays = Registry.getInstance(instance).replacementBusOperatingDays(route.route!!)
    val secondLine = remember(route, co, routeNumberDisplay, rawColor, listType, strike, operatingDays) { buildImmutableList {
        operatingDays?.let { add(it.asAnnotatedString()) }
        if (listType == RouteListType.RECENT) {
            add(instance.formatDateTime((Shared.findLookupRouteTime(route.routeKey)?: 0).toLocalDateTime(), true).asAnnotatedString())
        }
        if (route.stopInfo != null) {
            val stopName = route.stopInfo!!.data!!.name
            add(stopName[Shared.language].asAnnotatedString(SpanStyle(textDecoration = strike)))
        }
        if (railLine != null) {
            add("From ${railEndpoints?.first ?: route.route!!.orig.en}".asAnnotatedString())
        } else if (showCircularOrigin && route.route!!.isCircular) {
            add(("From ".plus(route.route!!.orig.en)).asAnnotatedString(SpanStyle(color = rawColor.adjustBrightness(0.75F))))
        }
        co.getRouteRemarks(instance, routeNumber)?.let {
            add(it[Shared.language].asAnnotatedString(SpanStyle(color = rawColor.adjustBrightness(0.75F))))
        }
    } }

    Box (
        modifier = Modifier
            .fillParentMaxWidth()
            .heightIn(min = 43F.scaledSize(instance).sp.dp)
            .animateItem()
            .clickable {
                Registry.getInstance(instance).addLastLookupRoute(route.routeKey, instance)
                val intent = AppIntent(instance, AppScreen.LIST_STOPS)
                intent.putExtra("route", route)
                if (route.stopInfo != null) {
                    intent.putExtra("stopId", route.stopInfo!!.stopId)
                }
                intent.putExtra("stopIndex", route.stopInfoIndex)
                instance.startActivity(intent)
            },
        contentAlignment = Alignment.Center
    ) {
        Row (
            modifier = Modifier
                .padding(25.dp, 0.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            RouteRowText(
                color = rawColor,

                routeTextWidth = routeTextWidth,
                routeNumber = routeNumber,
                routeNumberDisplay = routeNumberDisplay,
                operatorName = operatorName,
                secondLine = secondLine,
                dest = dest,
                strike = strike,
                co = co,
                route = route,
                instance = instance
            )
            if (showEta) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .requiredWidthIn(min = etaTextWidth.dp)
                ) {
                    ETAElement(key, route, etaResults, etaUpdateTimes, instance, schedule)
                }
            }
        }
    }
}

@Composable
fun RowScope.RouteRowText(
    color: Color,

    routeTextWidth: Float,
    routeNumber: String,
    routeNumberDisplay: String,
    operatorName: AnnotatedString,
    secondLine: ImmutableList<AnnotatedString>,
    dest: FormattedText,
    strike: TextDecoration?,
    co: Operator,
    route: StopIndexedRouteSearchResultEntry,
    instance: AppActiveContext
) {
    val destText by remember(dest) { derivedStateOf { dest.asContentAnnotatedString().annotatedString } }
    Column {
        DrawPhaseColorText(
            modifier = Modifier.requiredWidth(routeTextWidth.dp),
            textAlign = TextAlign.Start,
            fontSize = if (co.requireSmallerFontForRouteDisplay(routeNumber)) {
                16F.scaledSize(instance).sp.clamp(max = 19F.scaledSize(instance).dp)
            } else {
                20F.scaledSize(instance).sp.clamp(max = 23F.scaledSize(instance).dp)
            },
            color = { color },
            maxLines = 1,
            textDecoration = strike,
            text = routeNumberDisplay
        )
        DrawPhaseColorText(
            textAlign = TextAlign.Start,
            fontSize = 8F.scaledSize(instance).sp.clamp(max = 11F.scaledSize(instance).dp),
            color = { color },
            maxLines = 1,
            text = operatorName
        )
    }
    if (secondLine.isEmpty()) {
        val fontSize = 15F.scaledSize(instance).sp.clamp(max = 18F.scaledSize(instance).dp)
        Row(
            modifier = Modifier.weight(1F),
            horizontalArrangement = Arrangement.Start
        ) {
            DrawPhaseColorText(
                modifier = Modifier.alignByBaseline(),
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Start,
                color = { color },
                fontWeight = FontWeight.Normal,
                fontSize = 12F.scaledSize(instance).sp.clamp(max = 15F.scaledSize(instance).dp),
                text = routeDestinationPrefix[Shared.language]
            )
            DrawPhaseColorText(
                modifier = Modifier
                    .alignByBaseline()
                    .weight(1F)
                    .userMarquee(),
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Start,
                fontWeight = if (Shared.disableBoldDest) FontWeight.Normal else FontWeight.Bold,
                fontSize = fontSize,
                color = { color },
                maxLines = userMarqueeMaxLines(),
                text = destText
            )
        }
    } else {
        WithSecondLine(
            color = color,
            secondLine = secondLine,
            dest = destText,
            co = co,
            route = route,
            instance = instance
        )
    }
}

@Composable
fun RowScope.WithSecondLine(
    color: Color,
    secondLine: ImmutableList<AnnotatedString>,
    dest: AnnotatedString,
    co: Operator,
    route: StopIndexedRouteSearchResultEntry,
    instance: AppActiveContext
) {
    val density = LocalDensity.current
    var maxHeight by remember(density.density, density.fontScale, secondLine) { mutableIntStateOf(0) }
    Column (
        modifier = Modifier
            .weight(1F)
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val height = placeable.height.coerceAtLeast(maxHeight)
                maxHeight = height
                layout(placeable.width, height) {
                    placeable.placeRelative(0, 0)
                }
            }
    ) {
        Row(
            horizontalArrangement = Arrangement.Start
        ) {
            DrawPhaseColorText(
                modifier = Modifier.alignByBaseline(),
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Start,
                color = { color },
                fontWeight = FontWeight.Normal,
                fontSize = 12F.scaledSize(instance).sp.clamp(max = 15F.scaledSize(instance).dp),
                text = routeDestinationPrefix[Shared.language]
            )
            DrawPhaseColorText(
                modifier = Modifier
                    .weight(1F)
                    .userMarquee()
                    .alignByBaseline(),
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (Shared.disableBoldDest) FontWeight.Normal else FontWeight.Bold,
                textAlign = TextAlign.Start,
                fontSize = 15F.scaledSize(instance).sp.clamp(max = 18F.scaledSize(instance).dp),
                color = { color },
                maxLines = userMarqueeMaxLines(),
                text = dest
            )
        }
        CrossfadeSecondLine(
            secondLine = secondLine,
            co = co,
            instance = instance
        )
    }
}

@Composable
fun CrossfadeSecondLine(
    secondLine: ImmutableList<AnnotatedString>,
    co: Operator,
    instance: AppActiveContext
) {
    val secondLineCount = secondLine.size.coerceAtLeast(1)
    val infiniteTransition = rememberInfiniteTransition(label = "SecondLineCrossFade")
    val animatedCurrentLine by infiniteTransition.animateValue(
        initialValue = 0,
        targetValue = secondLine.size,
        typeConverter = Int.VectorConverter,
        animationSpec = infiniteRepeatable(
            animation = tween(5500 * secondLineCount, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "SecondLineCrossFade"
    )
    Crossfade(
        modifier = Modifier.animateContentSize(),
        targetState = animatedCurrentLine,
        animationSpec = tween(durationMillis = 500, easing = LinearEasing),
        label = "SecondLineCrossFade"
    ) {
        Text(
            modifier = Modifier.userMarquee(),
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Start,
            fontSize = 10F.scaledSize(instance).sp.clamp(max = 13F.scaledSize(instance).dp),
            color = Color(0xFFFFFFFF).adjustBrightness(0.75F),
            maxLines = userMarqueeMaxLines(),
            text = secondLine[it.coerceIn(secondLine.indices)]
        )
    }
}

@Composable
fun ETAElement(key: String, route: StopIndexedRouteSearchResultEntry, etaResults: ImmutableState<out MutableMap<String, ETAQueryResult>>, etaUpdateTimes: ImmutableState<out MutableMap<String, Long>>, instance: AppActiveContext, schedule: (Boolean, String, (() -> Unit)?) -> Unit) {
    val etaStateFlow = remember { MutableStateFlow(etaResults.value[key]) }

    LaunchedEffect (Unit) {
        val eta = etaStateFlow.value
        if (eta != null && !eta.isConnectionError) {
            delay((etaUpdateTimes.value[key]?.let { (Shared.ETA_UPDATE_INTERVAL - (System.currentTimeMillis() - it)).coerceAtLeast(0) }?: 0).milliseconds)
        }
        schedule.invoke(true, key) {
            val result = runBlocking(Dispatchers.IO) { Registry.getInstance(instance).buildEtaQuery(route.stopInfo!!.stopId, route.stopInfoIndex, route.co, route.route!!, instance).query(Shared.ETA_UPDATE_INTERVAL, DateTimeUnit.MILLISECOND) }
            etaStateFlow.value = result
            etaUpdateTimes.value[key] = System.currentTimeMillis()
            etaResults.value[key] = result
        }
    }
    DisposableEffect (Unit) {
        onDispose {
            schedule.invoke(false, key, null)
        }
    }

    val etaState by etaStateFlow.collectAsStateWithLifecycle()

    Box (
        modifier = Modifier.fillMaxHeight(),
        contentAlignment = Alignment.CenterEnd
    ) {
        val eta = etaState
        if (eta != null && !eta.isConnectionError) {
            if (eta.nextScheduledBus !in 0..59) {
                if (eta.isRailEndOfLine) {
                    Icon(
                        modifier = Modifier.size(18F.scaledSize(instance).sp.dp),
                        painter = painterResource(R.drawable.baseline_line_end_circle_24),
                        contentDescription = route.route!!.endOfLineText[Shared.language],
                        tint = Color(0xFFAAC3D5),
                    )
                } else {
                    Icon(
                        modifier = Modifier.size(18F.scaledSize(instance).sp.dp),
                        painter = painterResource(R.drawable.baseline_schedule_24),
                        contentDescription = "No scheduled departures at this moment",
                        tint = Color(0xFFAAC3D5),
                    )
                }
            } else {
                val (text, lineHeight) = if (Shared.etaDisplayMode.wearableShortTextClockTime) {
                    val text1 = eta.getResolvedText(1, Shared.etaDisplayMode, instance).resolvedClockTime.string.trim()
                    val fontSize = 15F.scaledSize(instance).sp
                    text1.replace("\\s+".toRegex(), "\n").asAnnotatedString(SpanStyle(fontSize = fontSize)) to fontSize
                } else {
                    val (text1, text2) = eta.firstLine.shortText
                    buildAnnotatedString {
                        append(text1, SpanStyle(fontSize = 16F.scaledSize(instance).sp))
                        append("\n")
                        append(text2, SpanStyle(fontSize = 9F.scaledSize(instance).sp))
                    } to 9F.sp.clamp(max = 11.dp)
                }
                Text(
                    textAlign = TextAlign.End,
                    fontSize = 16F.sp,
                    color = Color(0xFFAAC3D5),
                    lineHeight = lineHeight,
                    text = if (eta.firstLine.shortText.isScheduled) {
                        buildAnnotatedString {
                            append(text)
                            append("\n(Scheduled)", SpanStyle(fontSize = 8F.scaledSize(instance).sp))
                        }
                    } else text
                )
            }
        }
    }
}
