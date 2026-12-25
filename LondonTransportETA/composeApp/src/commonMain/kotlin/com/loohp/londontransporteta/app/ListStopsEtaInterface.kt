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

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeightIn
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetState
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.loohp.londontransporteta.appcontext.HistoryStack
import com.loohp.londontransporteta.appcontext.ScreenState
import com.loohp.londontransporteta.appcontext.applicationAppContext
import com.loohp.londontransporteta.appcontext.common
import com.loohp.londontransporteta.appcontext.compose
import com.loohp.londontransporteta.appcontext.composePlatform
import com.loohp.londontransporteta.appcontext.isDarkMode
import com.loohp.londontransporteta.appcontext.sendToWatch
import com.loohp.londontransporteta.common.appcontext.AppActiveContext
import com.loohp.londontransporteta.common.appcontext.AppContext
import com.loohp.londontransporteta.common.appcontext.AppIntent
import com.loohp.londontransporteta.common.appcontext.AppScreen
import com.loohp.londontransporteta.common.appcontext.ToastDuration
import com.loohp.londontransporteta.common.objects.LocalizedText
import com.loohp.londontransporteta.common.objects.ETADisplayMode
import com.loohp.londontransporteta.common.objects.FavouriteRouteGroup
import com.loohp.londontransporteta.common.objects.FavouriteRouteStop
import com.loohp.londontransporteta.common.objects.FavouriteStop
import com.loohp.londontransporteta.common.objects.FavouriteStopMode

import com.loohp.londontransporteta.common.objects.NextBusTextDisplayMode
import com.loohp.londontransporteta.common.objects.Operator
import com.loohp.londontransporteta.common.objects.OriginData
import com.loohp.londontransporteta.common.objects.RecentSortMode
import com.loohp.londontransporteta.common.objects.RemarkType
import com.loohp.londontransporteta.common.objects.Route
import com.loohp.londontransporteta.common.objects.RouteListType
import com.loohp.londontransporteta.common.objects.RouteSearchResultEntry
import com.loohp.londontransporteta.common.objects.StopIndexedRouteSearchResultEntry
import com.loohp.londontransporteta.common.objects.TemporaryPinItem
import com.loohp.londontransporteta.common.objects.WearableConnectionState
import com.loohp.londontransporteta.common.objects.add
import com.loohp.londontransporteta.common.objects.anyEquals
import com.loohp.londontransporteta.common.objects.asLocalizedText
import com.loohp.londontransporteta.common.objects.routeDestinationPrefix
import com.loohp.londontransporteta.common.objects.component3
import com.loohp.londontransporteta.common.objects.findSame
import com.loohp.londontransporteta.common.objects.getShareLink
import com.loohp.londontransporteta.common.objects.getDisplayName
import com.loohp.londontransporteta.common.objects.getDisplayRouteNumber
import com.loohp.londontransporteta.common.objects.getDisplayText
import com.loohp.londontransporteta.common.objects.getOperatorName
import com.loohp.londontransporteta.common.objects.hasStop
import com.loohp.londontransporteta.common.objects.idBound
import com.loohp.londontransporteta.common.objects.indexOfName
import com.loohp.londontransporteta.common.objects.isBus
import com.loohp.londontransporteta.common.objects.isTrain
import com.loohp.londontransporteta.common.objects.isLondonTransport
import com.loohp.londontransporteta.common.objects.remove
import com.loohp.londontransporteta.common.objects.removeStop
import com.loohp.londontransporteta.common.objects.resolveSpecialRemark
import com.loohp.londontransporteta.common.objects.resolvedDest
import com.loohp.londontransporteta.common.objects.resolvedDestFormatted
import com.loohp.londontransporteta.common.objects.toStopIndexed
import com.loohp.londontransporteta.common.services.AlightReminderService
import com.loohp.londontransporteta.common.services.AlightReminderServiceState
import com.loohp.londontransporteta.common.services.StopIdIndexed
import com.loohp.londontransporteta.common.shared.LondonJourneyTimes
import com.loohp.londontransporteta.common.shared.LondonJourneyTimes.indicesFor
import com.loohp.londontransporteta.common.shared.LondonTrafficSnapshots
import com.loohp.londontransporteta.common.shared.Registry
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.common.shared.Shared.getResolvedText
import com.loohp.londontransporteta.common.utils.FormattedText
import com.loohp.londontransporteta.common.utils.IO
import com.loohp.londontransporteta.common.utils.Immutable
import com.loohp.londontransporteta.common.utils.ImmutableState
import com.loohp.londontransporteta.common.utils.Optional
import com.loohp.londontransporteta.common.utils.RouteBranchStatus
import com.loohp.londontransporteta.common.utils.asImmutableList
import com.loohp.londontransporteta.common.utils.asImmutableState
import com.loohp.londontransporteta.common.utils.currentBranchStatus
import com.loohp.londontransporteta.common.utils.currentMinuteState
import com.loohp.londontransporteta.common.utils.currentTimeMillis
import com.loohp.londontransporteta.common.utils.floorToInt
import com.loohp.londontransporteta.common.utils.isNotNullAndNotEmpty
import com.loohp.londontransporteta.common.utils.minuteUnit
import com.loohp.londontransporteta.compose.Add
import com.loohp.londontransporteta.compose.ArrowDropDown
import com.loohp.londontransporteta.compose.AutoResizeText
import com.loohp.londontransporteta.compose.Code
import com.loohp.londontransporteta.compose.DeleteDialog
import com.loohp.londontransporteta.compose.DeleteForever
import com.loohp.londontransporteta.compose.EmojiFlags
import com.loohp.londontransporteta.compose.FontSizeRange
import com.loohp.londontransporteta.compose.Fullscreen
import com.loohp.londontransporteta.compose.LocationOn
import com.loohp.londontransporteta.compose.Map
import com.loohp.londontransporteta.compose.MoreHoriz
import com.loohp.londontransporteta.compose.MoreVert
import com.loohp.londontransporteta.compose.NotificationsActive
import com.loohp.londontransporteta.compose.NotificationsOff
import com.loohp.londontransporteta.compose.PlatformButton
import com.loohp.londontransporteta.compose.PlatformFilledTonalIconButton
import com.loohp.londontransporteta.compose.PlatformIcon
import com.loohp.londontransporteta.compose.PlatformIcons
import com.loohp.londontransporteta.compose.PlatformModalBottomSheet
import com.loohp.londontransporteta.compose.PlatformText
import com.loohp.londontransporteta.compose.PushPin
import com.loohp.londontransporteta.compose.RestartEffect
import com.loohp.londontransporteta.compose.ScrollBarConfig
import com.loohp.londontransporteta.compose.Share
import com.loohp.londontransporteta.compose.Star
import com.loohp.londontransporteta.compose.StarOutline
import com.loohp.londontransporteta.compose.Streetview
import com.loohp.londontransporteta.compose.SwipeRightAlt
import com.loohp.londontransporteta.compose.SyncAlt
import com.loohp.londontransporteta.compose.Table
import com.loohp.londontransporteta.compose.TableColumn
import com.loohp.londontransporteta.compose.TableColumnWidth
import com.loohp.londontransporteta.compose.TableRow
import com.loohp.londontransporteta.compose.TableRowAlignment
import com.loohp.londontransporteta.compose.TextInputDialog
import com.loohp.londontransporteta.compose.Train
import com.loohp.londontransporteta.compose.TransferWithinAStation
import com.loohp.londontransporteta.compose.Watch
import com.loohp.londontransporteta.compose.Widget
import com.loohp.londontransporteta.compose.WidgetAdd
import com.loohp.londontransporteta.compose.applyIf
import com.loohp.londontransporteta.compose.clickable
import com.loohp.londontransporteta.compose.collectAsStateMultiplatform
import com.loohp.londontransporteta.compose.combinedClickable
import com.loohp.londontransporteta.compose.currentLocalWindowSize
import com.loohp.londontransporteta.compose.enterPipMode
import com.loohp.londontransporteta.compose.itemsIndexedPossiblySticky
import com.loohp.londontransporteta.compose.plainTooltip
import com.loohp.londontransporteta.compose.platformBackgroundColor
import com.loohp.londontransporteta.compose.platformHorizontalDividerShadow
import com.loohp.londontransporteta.compose.platformLargeShape
import com.loohp.londontransporteta.compose.platformLocalContentColor
import com.loohp.londontransporteta.compose.platformPrimaryContainerColor
import com.loohp.londontransporteta.compose.rememberIsInPipMode
import com.loohp.londontransporteta.compose.rememberPlatformModalBottomSheetState
import com.loohp.londontransporteta.compose.userMarquee
import com.loohp.londontransporteta.compose.userMarqueeMaxLines
import com.loohp.londontransporteta.compose.verticalScrollBar
import com.loohp.londontransporteta.compose.verticalScrollWithScrollbar
import com.loohp.londontransporteta.utils.withRailContrast
import com.loohp.londontransporteta.utils.Big
import com.loohp.londontransporteta.utils.BusLineSection
import com.loohp.londontransporteta.utils.BusLineSectionExtension
import com.loohp.londontransporteta.utils.BusRouteLineData
import com.loohp.londontransporteta.utils.DrawableResource
import com.loohp.londontransporteta.utils.LondonRailDiagramRow
import com.loohp.londontransporteta.utils.LondonRailDiagramSection
import com.loohp.londontransporteta.utils.buildLondonRailDiagram
import com.loohp.londontransporteta.utils.RouteHighlightType
import com.loohp.londontransporteta.utils.RouteStopETALiveActivity
import com.loohp.londontransporteta.utils.RouteStopETASelectedRouteStop
import com.loohp.londontransporteta.utils.Small
import com.loohp.londontransporteta.utils.adjustAlpha
import com.loohp.londontransporteta.utils.adjustBrightness
import com.loohp.londontransporteta.utils.append
import com.loohp.londontransporteta.utils.asAnnotatedString
import com.loohp.londontransporteta.utils.asContentAnnotatedString
import com.loohp.londontransporteta.utils.checkNotificationPermission
import com.loohp.londontransporteta.utils.clearColors
import com.loohp.londontransporteta.utils.copyToClipboard
import com.loohp.londontransporteta.utils.dp
import com.loohp.londontransporteta.utils.equivalentDp
import com.loohp.londontransporteta.utils.fontScaledDp
import com.loohp.londontransporteta.utils.generateLineTypes
import com.loohp.londontransporteta.utils.getColor
import com.loohp.londontransporteta.utils.getGPSLocation
import com.loohp.londontransporteta.utils.getLineColor
import com.loohp.londontransporteta.utils.getOperatorColor
import com.loohp.londontransporteta.utils.isGPSServiceEnabled
import com.loohp.londontransporteta.utils.px
import com.loohp.londontransporteta.utils.sp
import io.ktor.util.collections.ConcurrentMap
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.DateTimeUnit
import org.jetbrains.compose.resources.painterResource
import kotlin.time.Duration.Companion.milliseconds


@Immutable
data class KeyedNextBusPosition(
    val position: Registry.NextBusPosition,
    val branch: Route,
    val etaQueryOptions: Registry.EtaQueryOptions
)

enum class ListStopsInterfaceType(val showBranches: Boolean, val canChangeBranch: Boolean) {
    ETA(true, true),
    TIMES(false, false),
    TRAFFIC_SNAPSHOTS(false, false),
    ALIGHT_REMINDER(true, false)
}

enum class BottomSheetType(val show: Boolean = true) {
    ACTIONS, FAV, NEARBY, NONE(false)
}

val RouteBranchStatus?.indicatorColor: Color get() = when (this) {
    RouteBranchStatus.SOON_BEGIN -> Color.Green.adjustAlpha(0.2F)
    RouteBranchStatus.ACTIVE -> Color.Green
    RouteBranchStatus.HOUR_GAP -> Color(0xFFFFCC66)
    RouteBranchStatus.LAST_LEFT_TERMINUS -> Color.Yellow
    RouteBranchStatus.INACTIVE -> Color.Gray
    else -> Color.Gray
}

val RouteBranchStatus?.description: LocalizedText get() = when (this) {
    RouteBranchStatus.SOON_BEGIN -> "Scheduled service within 60 minutes".asLocalizedText()
    RouteBranchStatus.ACTIVE -> "Active scheduled services".asLocalizedText()
    RouteBranchStatus.HOUR_GAP -> "Last scheduled service departed from terminus, next scheduled service within 60 minutes".asLocalizedText()
    RouteBranchStatus.LAST_LEFT_TERMINUS -> "Last scheduled service departed from terminus".asLocalizedText()
    RouteBranchStatus.INACTIVE -> "No scheduled services within 60 minutes".asLocalizedText()
    else -> "No scheduled services".asLocalizedText()
}

private val etaUpdateScope: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(4)

private fun generateRouteLineData(co: Operator, lineColor: Color, stopsList: ImmutableList<Registry.StopData>, selectedBranch: Route): List<Any> {
    if (co.isRail) return buildLondonRailDiagram(co, stopsList, lineColor)
    return generateLineTypes(lineColor, stopsList, selectedBranch)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListStopsEtaInterface(
    instance: AppActiveContext,
    type: ListStopsInterfaceType,
    location: OriginData?,
    listRoute: RouteSearchResultEntry,
    selectedStopState: MutableIntState,
    selectedBranchState: MutableState<Route>,
    alertCheckRoute: Boolean = false,
    floatingActions: (@Composable BoxScope.(LazyListState) -> Unit)? = null,
    timesStartIndexState: MutableIntState = remember { mutableIntStateOf(1) },
    timesInitState: MutableState<Boolean> = remember { mutableStateOf(false) },
    timesVisible: Boolean = true,
    trafficSnapshots: List<List<LondonTrafficSnapshots.Camera>> = emptyList()
) {
    val routeNumber by remember(listRoute) { derivedStateOf { listRoute.route!!.routeNumber } }
    val co by remember(listRoute) { derivedStateOf { listRoute.co } }
    val bound by remember(listRoute) { derivedStateOf { listRoute.route!!.idBound(co) } }



    val routeBranches by remember(listRoute) { derivedStateOf { Registry.getInstance(instance).getAllBranchRoutes(routeNumber, bound, co).asImmutableList() } }
    val selectedBranch by selectedBranchState
    var selectedStop by selectedStopState
    var expandedCamera by rememberSaveable(selectedBranch) { mutableStateOf<String?>(null) }
    val allStops by remember(listRoute) { derivedStateOf { Registry.getInstance(instance).getAllStops(routeNumber, bound, co).asImmutableList() } }

    val baseLineColor = co.getLineColor(routeNumber, Color.Red)
    val lineColor = if (co.isRail) {
        baseLineColor.withRailContrast(CardDefaults.elevatedCardColors().containerColor, minimumContrast = 3.0)
    } else baseLineColor

    val routeLineData by remember(listRoute, lineColor) { derivedStateOf { generateRouteLineData(co, lineColor, allStops, selectedBranch).asImmutableState() } }

    val etaResults = remember { ConcurrentMap<Int, Registry.ETAQueryResult>().asImmutableState() }
    val etaUpdateTimes = remember { ConcurrentMap<Int, Long>().asImmutableState() }
    val nextBusPositions = remember { ConcurrentMap<Int, Optional<KeyedNextBusPosition>>().asImmutableState() }

    val times: SnapshotStateMap<Int, Registry.TimeBetweenStopResult> = remember { mutableStateMapOf() }
    var timesStartIndex by timesStartIndexState
    var timesInit by timesInitState


    val optAlightReminderService by AlightReminderService.currentInstance.collectAsStateMultiplatform()
    val alightReminderService by remember { derivedStateOf { optAlightReminderService.value } }
    val isActiveReminderService by remember { derivedStateOf { alightReminderService?.selectedRoute?.let { routeBranches.contains(it) } == true } }
    val alightReminderHighlightBlinkState = remember { mutableStateOf(false) }
    val alightReminderCurrentStopState: MutableState<StopIdIndexed?> = remember { mutableStateOf(null) }
    val alightReminderStateState: MutableState<AlightReminderServiceState?> = remember { mutableStateOf(null) }
    val alightReminderTimeLeftState = remember { mutableIntStateOf(-1) }
    val alightReminderStopsLeftState = remember { mutableIntStateOf(-1) }
    var alightReminderHighlightBlink by alightReminderHighlightBlinkState
    var alightReminderCurrentStop by alightReminderCurrentStopState
    var alightReminderState by alightReminderStateState
    var alightReminderTimeLeft by alightReminderTimeLeftState
    var alightReminderStopsLeft by alightReminderStopsLeftState

    val togglingAlightReminderState = remember { mutableStateOf(false) }

    val scroll = rememberLazyListState()
    val sheetState = rememberPlatformModalBottomSheetState()
    val sheetTypeState = rememberSaveable { mutableStateOf(BottomSheetType.NONE) }
    val sheetType by sheetTypeState



    val pipMode = rememberIsInPipMode(instance)

    LaunchedEffect (isActiveReminderService) {
        if (isActiveReminderService) {
            while (true) {
                alightReminderService?.let {
                    alightReminderCurrentStop = it.currentStop
                    alightReminderState = it.state
                }
                delay(1000.milliseconds)
            }
        }
    }
    LaunchedEffect (alightReminderService, alightReminderCurrentStop, alightReminderState) {
        alightReminderService?.let { service -> alightReminderCurrentStop?.let { currentStop ->
            alightReminderStopsLeft = service.stopsRemaining
            alightReminderTimeLeft = LondonJourneyTimes.between(
                service.co, service.selectedRoute, service.allStops, currentStop.index - 1,
                service.destinationStopId.index - 1, currentMinuteState.value.hour, instance
            ).interval ?: -1
        } }
    }
    LaunchedEffect (sheetType) {
        ScreenState.hasInterruptElement.value = sheetType.show
        if (sheetType.show) {
            sheetState.show()
        }
    }
    LaunchedEffect (location) {
        if (location != null) {
            val (index, _, distance) = allStops.asSequence()
                .mapIndexed { i, s -> Triple(i, s, location.distance(s.stop.location)) }
                .minBy { it.third }
            when (type) {
                ListStopsInterfaceType.ETA -> {
                    if (!location.onlyInRange || distance < 0.75) {
                        scroll.scrollToItem(index)
                        selectedStop = index + 1
                    }
                }
                ListStopsInterfaceType.TIMES -> {
                    if (!timesInit) {
                        scroll.scrollToItem(index)
                        if (type == ListStopsInterfaceType.TIMES) {
                            timesStartIndex = if (index >= allStops.size - 1) index else index + 1
                        }
                        timesInit = true
                    }
                }
                else -> { /* do nothing */ }
            }
        }
    }
    val londonHour = if (co === Operator.BUSES && type == ListStopsInterfaceType.TIMES && timesVisible) {
        val now by currentMinuteState.collectAsStateMultiplatform()
        now.hour
    } else 0
    val timesBranch = selectedBranch.takeIf { !co.isRail }
    LaunchedEffect(listRoute, timesStartIndex, timesBranch, timesVisible, londonHour) {
        if (type == ListStopsInterfaceType.TIMES && timesVisible) {
            times.clear()
            for (i in 1..allStops.size) {
                times[i] = Registry.TimeBetweenStopResult.LOADING
            }
            if (co.isRail) {
                val railTimes = LondonJourneyTimes.getRail(co, routeBranches, allStops, timesStartIndex - 1)
                times.clear()
                railTimes.forEach { (row, time) -> times[row + 1] = time }
                return@LaunchedEffect
            }
            if (co === Operator.BUSES) {
                val branchTimes = LondonJourneyTimes.getBus(selectedBranch, instance)
                if (branchTimes == null) {
                    times.clear()
                    return@LaunchedEffect
                }
                val indices = branchTimes.indicesFor(selectedBranch, allStops)
                val origin = indices.getOrNull(timesStartIndex - 1) ?: -1
                for (i in allStops.size downTo timesStartIndex) {
                    times[i] = branchTimes.between(origin, indices[i - 1], londonHour)
                }
                return@LaunchedEffect
            }
            times.clear()
        }
    }
    var previousBranch by remember { mutableStateOf(selectedBranch) }
    LaunchedEffect (selectedBranch) {
        val branchChanged = selectedBranch != previousBranch
        previousBranch = selectedBranch
        if ((co != Operator.BUSES || branchChanged) && !pipMode && !allStops[selectedStop - 1].branchIds.contains(selectedBranch)) {
            val firstBranchStopIndex = allStops.indexOfFirst { it.branchIds.contains(selectedBranch) }
            if (firstBranchStopIndex >= 0 && scroll.firstVisibleItemIndex < firstBranchStopIndex) {
                selectedStop = firstBranchStopIndex + 1
            }
        }
    }
    LaunchedEffect (selectedStop) {
        if (!pipMode) {
            if (type == ListStopsInterfaceType.ALIGHT_REMINDER || type == ListStopsInterfaceType.ETA || scroll.layoutInfo.visibleItemsInfo.lastOrNull()?.let { it.index == selectedStop - 1 } == true) {
                delay(200.milliseconds)
                scroll.animateScrollToItem(selectedStop - 1)
            }
        }
    }
    LaunchedEffect (Unit) {
        while (true) {
            alightReminderHighlightBlink = !alightReminderHighlightBlink
            delay(1000.milliseconds)
        }
    }

    var refresh by remember { mutableIntStateOf(0) }

    if (pipMode) {
        PipModeInterface(
            index = selectedStop,
            route = selectedBranch,
            co = co,

            stopData = allStops[selectedStop - 1],
            etaResults = etaResults,
            etaUpdateTimes = etaUpdateTimes,
            instance = instance
        )
    } else {
        Box (
            modifier = Modifier.onSizeChanged { refresh++ }
        ) {
            key(refresh) {
                Scaffold(
                    content = { padding ->
                        Column(
                            modifier = Modifier
                                .padding(padding)
                                .fillMaxSize()
                        ) {
                            RouteBranchBar(
                                instance = instance,
                                type = type,
                                co = co,
                                routeBranches = routeBranches,
                                selectedBranchState = selectedBranchState
                            )
                            Box(
                                modifier = Modifier.fillMaxSize()
                            ) {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScrollBar(
                                            state = scroll,
                                            scrollbarConfig = ScrollBarConfig(
                                                indicatorThickness = 6.dp,
                                                padding = PaddingValues(0.dp, 2.dp, 0.dp, 2.dp)
                                            )
                                        ),
                                    state = scroll
                                ) {
                                    itemsIndexedPossiblySticky(
                                        items = allStops,
                                        key = { i, _ -> i + 1 },
                                        sticky = { i, _ -> type == ListStopsInterfaceType.TIMES && i + 1 == timesStartIndex }
                                    ) { i, stopData, sticky ->
                                        StopEntry(
                                            instance = instance,
                                            type = type,
                                            selectedStopState = selectedStopState,
                                            selectedBranchState = selectedBranchState,
                                            alertCheckRoute = alertCheckRoute,
                                            index = i + 1,
                                            allStops = allStops,
                                            stopData = stopData,
                                            routeBranches = routeBranches,
                                            routeLineData = routeLineData,
                                            routeNumber = routeNumber,
                                            co = co,


                                            timesStartIndexState = timesStartIndexState,
                                            times = times,
                                            alightReminderHighlightBlinkState = alightReminderHighlightBlinkState,
                                            alightReminderStateState = alightReminderStateState,
                                            alightReminderTimeLeftState = alightReminderTimeLeftState,
                                            alightReminderStopsLeftState = alightReminderStopsLeftState,
                                            etaResultsState = etaResults,
                                            etaUpdateTimesState = etaUpdateTimes,
                                            nextBusPositionState = nextBusPositions,
                                            sheetTypeState = sheetTypeState,
                                            togglingAlightReminderState = togglingAlightReminderState,
                                            sticky = sticky,
                                            trafficSnapshots = trafficSnapshots.getOrElse(i) { emptyList() },
                                            expandedCamera = expandedCamera,
                                            onCameraClick = { id -> expandedCamera = id.takeUnless { it == expandedCamera } }
                                        )
                                        if (sticky) {
                                            androidx.compose.animation.AnimatedVisibility(
                                                visible = scroll.firstVisibleItemIndex >= i
                                            ) {
                                                HorizontalDivider()
                                            }
                                        }
                                    }
                                    if (selectedStop >= allStops.size) {
                                        item { HorizontalDivider() }
                                    }
                                    if (type == ListStopsInterfaceType.TRAFFIC_SNAPSHOTS) {
                                        item {
                                            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                                                if (trafficSnapshots.none { it.isNotEmpty() }) {
                                                    PlatformText("No traffic snapshots available for this route.")
                                                }
                                                PlatformText("Powered by TfL Open Data", fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                                floatingActions?.invoke(this, scroll)
                            }
                        }
                        if (sheetType.show) {
                            ListStopsBottomSheet(
                                instance = instance,
                                listRoute = listRoute,
                                routeBranches = routeBranches,
                                selectedStopState = selectedStopState,
                                selectedBranchState = selectedBranchState,
                                allStops = allStops,
                                routeNumber = routeNumber,
                                co = co,

                                sheetTypeState = sheetTypeState,
                                togglingAlightReminderState = togglingAlightReminderState,
                                sheetState = sheetState
                            )
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun RouteBranchBar(
    instance: AppActiveContext,
    type: ListStopsInterfaceType,
    co: Operator,
    routeBranches: ImmutableList<Route>,
    selectedBranchState: MutableState<Route>,
) {
    var selectedBranch by selectedBranchState
    val now by currentMinuteState.collectAsStateMultiplatform()
    if (!co.isTrain && routeBranches.isNotEmpty() && type.showBranches) {
        val journeyTimes by produceState(emptyMap<Route, LondonJourneyTimes.JourneyTimes>(), instance, routeBranches) {
            value = emptyMap()
            value = routeBranches.map { route ->
                async { LondonJourneyTimes.getBus(route, instance)?.let { route to it } }
            }.awaitAll().filterNotNull().toMap()
        }
        val branchStatus by remember(instance, routeBranches) {
            derivedStateOf { routeBranches.currentBranchStatus(now, instance, journeyTimes) }
        }
        var dropdownExpanded by remember { mutableStateOf(false) }
        val dropdownIconDegree by animateFloatAsState(
            targetValue = if (dropdownExpanded) 180F else 0F,
            animationSpec = tween(300)
        )
        Column (
            modifier = Modifier
                .fillMaxWidth()
                .platformHorizontalDividerShadow(5.dp)
                .background(platformPrimaryContainerColor)
                .animateContentSize()
                .zIndex(10F),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CompositionLocalProvider(
                LocalContentColor provides contentColorFor(platformPrimaryContainerColor)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(platformPrimaryContainerColor)
                        .combinedClickable(
                            role = Role.DropdownList,
                            onClick = {
                                if (type.canChangeBranch && routeBranches.size > 1) {
                                    dropdownExpanded = !dropdownExpanded && type.canChangeBranch
                                } else {
                                    instance.showToastText(branchStatus[selectedBranch].description[Shared.language], ToastDuration.SHORT)
                                }
                            },
                            onLongClick = {
                                instance.showToastText(branchStatus[selectedBranch].description[Shared.language], ToastDuration.SHORT)
                            }
                        )
                        .padding(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.Start)
                ) {
                    branchStatus[selectedBranch].let {
                        if (it != RouteBranchStatus.NO_TIMETABLE) {
                            Box(
                                modifier = Modifier
                                    .size(width = 20.fontScaledDp, height = 29.fontScaledDp)
                                    .align(Alignment.Top),
                                contentAlignment = Alignment.Center
                            ) {
                                Spacer(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .size(14.fontScaledDp)
                                        .background(it.indicatorColor)
                                        .border(1.dp, LocalContentColor.current, CircleShape)
                                )
                            }
                        }
                    }
                    AutoResizeText(
                        modifier = Modifier
                            .weight(1F)
                            .userMarquee(),
                        overflow = TextOverflow.Ellipsis,
                        fontSizeRange = FontSizeRange(max = 19.sp),
                        maxLines = 2,
                        lineHeight = 1.1F.em,
                        text = selectedBranch.resolveSpecialRemark(instance, RemarkType.LABEL_ALL)[Shared.language]
                    )
                    if (routeBranches.size > 1 && type.canChangeBranch) {
                        PlatformIcon(
                            modifier = Modifier
                                .rotate(dropdownIconDegree)
                                .size(29.fontScaledDp)
                                .align(Alignment.Top),
                            painter = PlatformIcons.Filled.ArrowDropDown,
                            contentDescription = null
                        )
                    }
                }
                if (dropdownExpanded && type.canChangeBranch) {
                    val dropdownScroll = rememberScrollState()
                    with(LocalDensity.current) {
                        if (dropdownScroll.value > DividerDefaults.Thickness.toPx()) {
                            HorizontalDivider()
                        }
                    }
                    Column(
                        modifier = Modifier
                            .verticalScrollWithScrollbar(
                                state = dropdownScroll,
                                flingBehavior = ScrollableDefaults.flingBehavior(),
                                scrollbarConfig = ScrollBarConfig(
                                    indicatorThickness = 4.dp
                                )
                            )
                    ) {
                        for (branch in routeBranches) {
                            if (branch != selectedBranch) {
                                HorizontalDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(platformPrimaryContainerColor)
                                        .combinedClickable(
                                            role = Role.DropdownList,
                                            onClick = {
                                                dropdownExpanded = !dropdownExpanded
                                                selectedBranch = branch
                                            },
                                            onLongClick = {
                                                instance.showToastText(branchStatus[branch].description[Shared.language], ToastDuration.SHORT)
                                            }
                                        )
                                        .padding(5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.Start)
                                ) {
                                    branchStatus[branch].let {
                                        if (it != RouteBranchStatus.NO_TIMETABLE) {
                                            Box(
                                                modifier = Modifier
                                                    .size(width = 20.fontScaledDp, height = 22.fontScaledDp)
                                                    .align(Alignment.Top),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Spacer(
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .size(12.fontScaledDp)
                                                        .background(it.indicatorColor)
                                                        .border(1.dp, LocalContentColor.current, CircleShape)
                                                )
                                            }
                                        }
                                    }
                                    PlatformText(
                                        modifier = Modifier.userMarquee(),
                                        overflow = TextOverflow.Ellipsis,
                                        fontSize = 16.sp,
                                        text = branch.resolveSpecialRemark(instance, RemarkType.LABEL_ALL)[Shared.language]
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListStopsBottomSheet(
    instance: AppActiveContext,
    listRoute: RouteSearchResultEntry,
    routeBranches: ImmutableList<Route>,
    selectedStopState: MutableIntState,
    selectedBranchState: MutableState<Route>,
    allStops: ImmutableList<Registry.StopData>,
    routeNumber: String,
    co: Operator,

    sheetTypeState: MutableState<BottomSheetType>,
    togglingAlightReminderState: MutableState<Boolean>,
    sheetState: SheetState
) {

    val selectedBranch by selectedBranchState
    val selectedStop by selectedStopState

    val favouriteStops by Shared.favoriteStops.collectAsStateMultiplatform()
    val favouriteRouteStops by Shared.favoriteRouteStops.collectAsStateMultiplatform()

    val optAlightReminderService by AlightReminderService.currentInstance.collectAsStateMultiplatform()
    val alightReminderService by remember { derivedStateOf { optAlightReminderService.value } }
    val isActiveReminderService by remember { derivedStateOf { alightReminderService?.selectedRoute?.let { routeBranches.contains(it) } == true } }

    val scope = rememberCoroutineScope()
    var sheetType by sheetTypeState

    PlatformModalBottomSheet(
        onDismissRequest = {
            scope.launch {
                sheetState.hide()
                sheetType = BottomSheetType.NONE
            }
        },
        sheetState = sheetState
    ) {
        val haptic = LocalHapticFeedback.current
        val stopData = allStops[selectedStop - 1]
        val favouriteStopAlreadySet by remember { derivedStateOf { favouriteStops.hasStop(stopData.stopId) || favouriteRouteStops.hasStop(stopData.stopId, co, selectedStop, stopData.stop, stopData.route) } }
        val stopName by remember(stopData) { derivedStateOf {
            stopData.stop.name
        } }
        when (sheetType) {
            BottomSheetType.ACTIONS -> {
                Scaffold(
                    topBar = {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .platformHorizontalDividerShadow(5.dp)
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
                                    text = stopName[Shared.language],
                                    fontSize = 25.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    },
                    content = { padding ->
                        val actionScroll = rememberScrollState()
                        Column(
                            modifier = Modifier
                                .padding(padding)
                                .fillMaxWidth()
                                .verticalScrollWithScrollbar(
                                    state = actionScroll,
                                    flingBehavior = ScrollableDefaults.flingBehavior(),
                                    scrollbarConfig = ScrollBarConfig(
                                        indicatorThickness = 4.dp
                                    )
                                ),
                        ) {
                            ActionRow(
                                onClick = {
                                    scope.launch {
                                        sheetState.hide()
                                        sheetType = BottomSheetType.NEARBY
                                    }
                                },
                                icon = PlatformIcons.Outlined.SyncAlt,
                                text = ("Find Nearby Interchanges").asAnnotatedString()
                            )
                            ActionRow(
                                onClick = instance.handleOpenMaps(stopData.stop.location.lat, stopData.stop.location.lng, stopName[Shared.language], false, haptic.common),
                                icon = PlatformIcons.Outlined.Map,
                                text = ("Open Stop Location on Maps").asAnnotatedString()
                            )
                            if (composePlatform.hasBackgroundLocation) {
                                ActionRow(
                                    onClick = {
                                        scope.launch {
                                            sheetState.hide()
                                            sheetType = BottomSheetType.NONE
                                        }
                                        handleToggleAlightReminder(
                                            instance = instance,
                                            isActiveReminderService = isActiveReminderService,
                                            co = co,
                                            stopData = stopData,
                                            allStops = allStops,
                                            selectedBranch = selectedBranch,
                                            selectedStop = selectedStop,
                                            togglingAlightReminderState = togglingAlightReminderState
                                        )
                                    },
                                    icon = if (isActiveReminderService) PlatformIcons.Outlined.NotificationsOff else PlatformIcons.Outlined.NotificationsActive,
                                    text = if (isActiveReminderService) {
                                        ("Disable Alight Reminder").asAnnotatedString()
                                    } else {
                                        ("Enable Alight Reminder").asAnnotatedString()
                                    }
                                )
                            }
                            ActionRow(
                                onClick = {
                                    scope.launch {
                                        sheetState.hide()
                                        sheetType = BottomSheetType.FAV
                                    }
                                },
                                icon = if (favouriteStopAlreadySet) PlatformIcons.Outlined.Star else PlatformIcons.Outlined.StarOutline,
                                text = ("Add to Favourites").asAnnotatedString()
                            )
                            val pinnedItems by Shared.pinnedItems.collectAsStateMultiplatform()
                            val pinItem by remember(allStops) { derivedStateOf {
                                val stopBranches = allStops[selectedStop - 1].branchIds
                                val branch = if (stopBranches.contains(selectedBranch)) selectedBranch else stopBranches.first()
                                TemporaryPinItem(branch, co, selectedStop, routeBranches)
                            } }
                            ActionRow(
                                onClick = {
                                    scope.launch {
                                        Shared.togglePinnedItems(pinItem)
                                        sheetState.hide()
                                        sheetType = BottomSheetType.NONE
                                    }
                                },
                                icon = if (pinnedItems.any { it.key == pinItem.key }) PlatformIcons.Filled.PushPin else PlatformIcons.Outlined.PushPin,
                                text = ("Pin to Top").asAnnotatedString()
                            )
                            if (RouteStopETALiveActivity.isSupported() && composePlatform.supportPip) {
                                ActionRow(
                                    onClick = {
                                        scope.launch {
                                            instance.enterPipMode()
                                            sheetState.hide()
                                            sheetType = BottomSheetType.NONE
                                        }
                                    },
                                    icon = PlatformIcons.Outlined.Fullscreen,
                                    text = ("Picture-in-picture Display Mode").asAnnotatedString()
                                )
                            }
                            ActionRow(
                                onClick = {
                                    instance.compose.shareUrl(
                                        url = selectedBranch.getShareLink(instance, allStops[selectedStop - 1].stopId, selectedStop - 1),
                                        title = "${"Share Route"} - ${co.getDisplayName(
                                            routeNumber,
                                            Shared.language
                                        )} ${co.getDisplayRouteNumber(routeNumber)} ${selectedBranch.resolvedDest(true)[Shared.language]} ${if (!co.isTrain) "${selectedStop}." else ""} ${allStops[selectedStop - 1].stop.name[Shared.language]}"
                                    )
                                    scope.launch {
                                        sheetState.hide()
                                        sheetType = BottomSheetType.NONE
                                    }
                                },
                                icon = PlatformIcons.Outlined.Share,
                                text = ("Share Route").asAnnotatedString()
                            )
                            if (composePlatform.mayHaveWatch) {
                                val watchStatus by rememberWearableConnected(instance)
                                ActionRow(
                                    onClick = {
                                        scope.launch {
                                            sheetState.hide()
                                            sheetType = BottomSheetType.NONE
                                        }
                                        sendToWatch(instance, listRoute.routeKey, stopData.stopId, selectedStop)
                                    },
                                    icon = PlatformIcons.Outlined.Watch,
                                    text = ("Open on Watch").asAnnotatedString(),
                                    subText = when (watchStatus) {
                                        WearableConnectionState.PAIRED -> "Watch app must be in the foreground"
                                        WearableConnectionState.CONNECTED -> "Watch App Connected ✓"
                                        else -> "No watch app paired"
                                    }.asAnnotatedString()
                                )
                            }
                            for ((stopId, branches) in stopData.mergedStopIds) {
                                val subText = if (stopData.mergedStopIds.size <= 1) {
                                    "$stopId"
                                } else {
                                    val branchRemark = branches.asSequence()
                                        .map { it.resolveSpecialRemark(instance, RemarkType.LABEL_MAIN_BRANCH)[Shared.language] }
                                        .joinToString(separator = "/")
                                    "$stopId ($branchRemark)"
                                }
                                ActionRow(
                                    onClick = {
                                        scope.launch {
                                            val result = copyToClipboard(stopId)
                                            sheetState.hide()
                                            sheetType = BottomSheetType.NONE
                                            instance.showToastText(if (result) {
                                                "Copied to clipboard"
                                            } else {
                                                "Failed to copy to clipboard"
                                            }, ToastDuration.SHORT)
                                        }
                                    },
                                    icon = PlatformIcons.Outlined.Code,
                                    text = ("Copy Stop ID").asAnnotatedString(),
                                    subText = subText.asAnnotatedString()
                                )
                            }
                        }
                    }
                )
            }
            BottomSheetType.FAV -> {
                SetFavouriteInterface(instance, co, selectedStop, stopData)
            }
            BottomSheetType.NEARBY -> {
                val origin by remember { derivedStateOf { allStops[selectedStop - 1].stop.location } }
                var routes: ImmutableList<StopIndexedRouteSearchResultEntry>? by remember(origin) { mutableStateOf(null) }

                LaunchedEffect (origin) {
                    routes = Registry.getInstance(instance).getNearbyRoutes(origin, mapOf(listRoute.co to setOf(listRoute.route!!.routeNumber)), true).result.toStopIndexed(instance).asImmutableList()
                }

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
                                    text = "${stopName[Shared.language]}${" - Nearby Routes"}",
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
                                routes = routes?: persistentListOf(),
                                checkSpecialDest = true,
                                listType = RouteListType.NEARBY,
                                showEta = true,
                                refreshWhenSizeChange = false,
                                showCircularOrigin = false,
                                recentSort = RecentSortMode.CHOICE,
                                proximitySortOrigin = origin,
                                showEmptyText = routes != null
                            )
                        }
                    }
                )
            }
            else -> { /* do nothing */ }
        }
    }
}

@Composable
fun StopEntry(
    instance: AppActiveContext,
    type: ListStopsInterfaceType,
    selectedStopState: MutableIntState,
    selectedBranchState: MutableState<Route>,
    alertCheckRoute: Boolean,
    index: Int,
    allStops: ImmutableList<Registry.StopData>,
    stopData: Registry.StopData,
    routeBranches: ImmutableList<Route>,
    routeLineData: ImmutableState<List<Any>>,
    routeNumber: String,
    co: Operator,


    timesStartIndexState: MutableIntState,
    times: SnapshotStateMap<Int, Registry.TimeBetweenStopResult>,
    alightReminderHighlightBlinkState: MutableState<Boolean>,
    alightReminderStateState: MutableState<AlightReminderServiceState?>,
    alightReminderTimeLeftState: MutableIntState,
    alightReminderStopsLeftState: MutableIntState,
    etaResultsState: ImmutableState<out MutableMap<Int, Registry.ETAQueryResult>>,
    etaUpdateTimesState: ImmutableState<out MutableMap<Int, Long>>,
    nextBusPositionState: ImmutableState<out MutableMap<Int, Optional<KeyedNextBusPosition>>>,
    sheetTypeState: MutableState<BottomSheetType>,
    togglingAlightReminderState: MutableState<Boolean>,
    sticky: Boolean,
    trafficSnapshots: List<LondonTrafficSnapshots.Camera> = emptyList(),
    expandedCamera: String? = null,
    onCameraClick: (String) -> Unit = {}
) {
    val selectedBranch by selectedBranchState
    val selectedStop by selectedStopState

    val timesStartIndex by timesStartIndexState

    val expanded = if (type == ListStopsInterfaceType.TRAFFIC_SNAPSHOTS) {
        trafficSnapshots.isNotEmpty()
    } else {
        (selectedStop == index || (type == ListStopsInterfaceType.TIMES && timesStartIndex == index)) &&
            (type == ListStopsInterfaceType.ETA || co.isTrain || stopData.branchIds.contains(selectedBranch))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .applyIf(sticky) { background(platformBackgroundColor) }
    ) {
        StopEntryCard(
            instance = instance,
            type = type,
            selectedStopState = selectedStopState,
            timesStartIndexState = timesStartIndexState,
            selectedBranchState = selectedBranchState,
            index = index,
            stopData = stopData,
            stopList = allStops,
            routeLineData = routeLineData,
            routeNumber = routeNumber,

            co = co,
            alightReminderHighlightBlinkState = alightReminderHighlightBlinkState
        )
        Box(
            modifier = Modifier.applyIf(type != ListStopsInterfaceType.TRAFFIC_SNAPSHOTS) {
                animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessHigh))
            }
        ) {
            if (expanded) {
                StopEntryExpansion(
                    instance = instance,
                    type = type,
                    selectedStopState = selectedStopState,
                    selectedBranchState = selectedBranchState,
                    alertCheckRoute = alertCheckRoute,
                    index = index,
                    allStops = allStops,
                    stopData = stopData,
                    routeBranches = routeBranches,
                    routeLineData = routeLineData,
                    routeNumber = routeNumber,
                    co = co,


                    timesStartIndexState = timesStartIndexState,
                    times = times,
                    alightReminderHighlightBlinkState = alightReminderHighlightBlinkState,
                    alightReminderStateState = alightReminderStateState,
                    alightReminderTimeLeftState = alightReminderTimeLeftState,
                    alightReminderStopsLeftState = alightReminderStopsLeftState,
                    etaResultsState = etaResultsState,
                    etaUpdateTimesState = etaUpdateTimesState,
                    nextBusPositionState = nextBusPositionState,
                    sheetTypeState = sheetTypeState,
                    togglingAlightReminderState = togglingAlightReminderState,
                    trafficSnapshots = trafficSnapshots,
                    expandedCamera = expandedCamera,
                    onCameraClick = onCameraClick
                )
            }
        }
    }
}

@Composable
fun StopEntryCard(
    instance: AppActiveContext,
    type: ListStopsInterfaceType,
    selectedStopState: MutableIntState,
    timesStartIndexState: MutableIntState,
    selectedBranchState: MutableState<Route>,
    index: Int,
    stopData: Registry.StopData,
    stopList: ImmutableList<Registry.StopData>,
    routeLineData: ImmutableState<List<Any>>,
    routeNumber: String,
    co: Operator,

    alightReminderHighlightBlinkState: MutableState<Boolean>,
) {
    val i = index - 1
    val selectedBranch by selectedBranchState
    var selectedStop by selectedStopState

    val timesStartIndex by timesStartIndexState

    val optAlightReminderService by AlightReminderService.currentInstance.collectAsStateMultiplatform()
    val alightReminderService by remember { derivedStateOf { optAlightReminderService.value } }

    val alightReminderHighlightBlink by alightReminderHighlightBlinkState

    val closure = rememberBusStopClosure(co, stopData.stopId, routeNumber)
    val onSelectedBranch = stopData.branchIds.contains(selectedBranch)
    val highlightType = when (type) {
        ListStopsInterfaceType.ALIGHT_REMINDER -> {
            alightReminderService?.run {
                when {
                    currentStop.index == index -> if (alightReminderHighlightBlink) RouteHighlightType.BRIGHT else RouteHighlightType.NORMAL
                    currentStop.index > index || destinationStopId.index < index -> RouteHighlightType.DIM
                    else -> RouteHighlightType.BRIGHT
                }
            }?: RouteHighlightType.NORMAL
        }
        ListStopsInterfaceType.TIMES -> {
            if ((stopList[selectedStop - 1].branchIds.contains(selectedBranch) && index in timesStartIndex..selectedStop) || index == timesStartIndex) {
                if (index == selectedStop && index != timesStartIndex && alightReminderHighlightBlink) RouteHighlightType.NORMAL else RouteHighlightType.BRIGHT
            } else {
                RouteHighlightType.NORMAL
            }
        }
        else -> RouteHighlightType.NORMAL
    }


    ElevatedCard(
        modifier = Modifier.clickable {
            if (type != ListStopsInterfaceType.ALIGHT_REMINDER) {
                selectedStop = index
            }
        },
        shape = RoundedCornerShape(0.dp)
    ) {
        Row(
            modifier = Modifier.height(55.fontScaledDp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (val data = routeLineData.value[i]) {
                is BusRouteLineData -> {
                    Box(
                        modifier = Modifier
                            .requiredWidth(60.dp)
                            .fillMaxHeight()
                    ) {
                        BusLineSection(data, highlightType, closed = closure != null)
                    }
                }
                is LondonRailDiagramRow -> Box(Modifier.requiredWidth(data.width).fillMaxHeight().padding(start = 10.dp, end = data.labelGap)) {
                    LondonRailDiagramSection(data, highlight = highlightType)
                }
            }
            Row(
                modifier = Modifier.weight(1F),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                var lineCount by remember { mutableIntStateOf(1) }
                if (!co.isTrain) {
                    PlatformText(
                        modifier = Modifier
                            .width(35.fontScaledDp)
                            .applyIf(lineCount <= 1) { alignByBaseline() },
                        text = "${index}.",
                        fontSize = 19.sp * listEntryTextScale,
                        lineHeight = 1.1F.em,
                        color = platformLocalContentColor.adjustAlpha(if (onSelectedBranch) 1F else 0.5F)
                    )
                }
                val displayStop = stopData.stop
                val displayName = if (co == Operator.BUSES) displayStop.nameWithStopLetter else displayStop.remarkedName
                AutoResizeText(
                    modifier = Modifier
                        .weight(1F, false)
                        .padding(end = 5.dp)
                        .alignByBaseline(),
                    onTextLayout = { lineCount = it.lineCount },
                    text = displayName[Shared.language].asContentAnnotatedString().annotatedString,
                    textDecoration = if (closure != null) TextDecoration.LineThrough else null,
                    fontSizeRange = FontSizeRange(max = 19.sp * listEntryTextScale),
                    lineHeight = 1.1F.em,
                    color = platformLocalContentColor.adjustAlpha(if (onSelectedBranch || co.isTrain) 1F else 0.5F)
                )
            }
            when (type) {
                ListStopsInterfaceType.ALIGHT_REMINDER -> {
                    val service = alightReminderService
                    when {
                        service == null -> { /* do nothing */ }
                        service.currentStop.index == index -> {
                            PlatformIcon(
                                modifier = Modifier
                                    .size(36.dp)
                                    .padding(end = 5.dp),
                                tint = Color(0xff199fff),
                                painter = PlatformIcons.Outlined.LocationOn,
                                contentDescription = "Current Stop"
                            )
                        }
                        service.destinationStopId.index == index -> {
                            PlatformIcon(
                                modifier = Modifier
                                    .size(36.dp)
                                    .padding(end = 5.dp),
                                tint = Color.Red,
                                painter = PlatformIcons.Outlined.EmojiFlags,
                                contentDescription = "Destination"
                            )
                        }
                        service.currentStop.index < index && service.destinationStopId.index >= index -> {
                            PlatformIcon(
                                modifier = Modifier
                                    .size(36.dp)
                                    .padding(end = 5.dp),
                                painter = PlatformIcons.Outlined.MoreVert,
                                contentDescription = "Remaining Stops"
                            )
                        }
                        else -> { /* do nothing*/ }
                    }
                }
                else -> { /* do nothing */ }
            }
        }
        HorizontalDivider()
    }
}

@Composable
fun StopEntryExpansion(
    instance: AppActiveContext,
    type: ListStopsInterfaceType,
    selectedStopState: MutableIntState,
    selectedBranchState: MutableState<Route>,
    alertCheckRoute: Boolean,
    index: Int,
    allStops: ImmutableList<Registry.StopData>,
    stopData: Registry.StopData,
    routeBranches: ImmutableList<Route>,
    routeLineData: ImmutableState<List<Any>>,
    routeNumber: String,
    co: Operator,


    timesStartIndexState: MutableIntState,
    times: SnapshotStateMap<Int, Registry.TimeBetweenStopResult>,
    alightReminderHighlightBlinkState: MutableState<Boolean>,
    alightReminderStateState: MutableState<AlightReminderServiceState?>,
    alightReminderTimeLeftState: MutableIntState,
    alightReminderStopsLeftState: MutableIntState,
    etaResultsState: ImmutableState<out MutableMap<Int, Registry.ETAQueryResult>>,
    etaUpdateTimesState: ImmutableState<out MutableMap<Int, Long>>,
    nextBusPositionState: ImmutableState<out MutableMap<Int, Optional<KeyedNextBusPosition>>>,
    sheetTypeState: MutableState<BottomSheetType>,
    togglingAlightReminderState: MutableState<Boolean>,
    trafficSnapshots: List<LondonTrafficSnapshots.Camera> = emptyList(),
    expandedCamera: String? = null,
    onCameraClick: (String) -> Unit = {}
) {
    val i = index - 1
    if (type == ListStopsInterfaceType.TRAFFIC_SNAPSHOTS) {
        Box(Modifier.fillMaxWidth()) {
            Box(Modifier.padding(start = 60.dp)) {
                TrafficSnapshotCards(trafficSnapshots, expandedCamera, onCameraClick)
            }
            val line = routeLineData.value[i] as? BusRouteLineData
            if (line != null) {
                Box(Modifier.matchParentSize()) {
                    Box(Modifier.width(60.dp).fillMaxHeight()) {
                        BusLineSectionExtension(line)
                    }
                }
            }
        }
        return
    }
    val density = LocalDensity.current
    val window = currentLocalWindowSize
    var height by remember(density.density, density.fontScale, window) { mutableIntStateOf(0) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { height = it.height },
        verticalAlignment = Alignment.CenterVertically
    ) {
        when (val data = routeLineData.value[i]) {
            is BusRouteLineData -> {
                Box(
                    modifier = Modifier
                        .requiredSize(60.dp, height.equivalentDp)
                ) {
                    BusLineSectionExtension(data)
                }
            }
            is LondonRailDiagramRow -> Box(Modifier.requiredSize(data.width, height.equivalentDp).padding(start = 10.dp, end = data.labelGap)) {
                LondonRailDiagramSection(data, extension = true)
            }
        }
        when (type) {
            ListStopsInterfaceType.ETA -> StopEntryExpansionEta(
                instance = instance,
                selectedStopState = selectedStopState,
                selectedBranchState = selectedBranchState,
                alertCheckRoute = alertCheckRoute,
                index = index,
                allStops = allStops,
                stopData = stopData,
                routeBranches = routeBranches,
                routeNumber = routeNumber,
                co = co,


                etaResultsState = etaResultsState,
                etaUpdateTimesState = etaUpdateTimesState,
                nextBusPositionState = nextBusPositionState,
                sheetTypeState = sheetTypeState,
                togglingAlightReminderState = togglingAlightReminderState
            )
            ListStopsInterfaceType.TIMES -> {
                val timesStartIndex = timesStartIndexState.intValue
                val origin = allStops.getOrNull(timesStartIndex - 1)
                val noDirectRailService = if (co.isRail && index > timesStartIndex && origin != null) {
                    val originBranches = origin.branchIds.ifEmpty { setOf(origin.route) }
                    val destinationBranches = stopData.branchIds.ifEmpty { setOf(stopData.route) }
                    originBranches.none { it in destinationBranches }
                } else false
                StopEntryExpansionTimes(
                    index = index,
                    timesStartIndexState = timesStartIndexState,
                    times = times[index],
                    noDirectRailService = noDirectRailService
                )
            }
            ListStopsInterfaceType.TRAFFIC_SNAPSHOTS -> Unit
            ListStopsInterfaceType.ALIGHT_REMINDER -> StopEntryExpansionAlightReminder(
                instance = instance,
                selectedStopState = selectedStopState,
                selectedBranchState = selectedBranchState,
                allStops = allStops,
                stopData = stopData,
                routeBranches = routeBranches,
                routeNumber = routeNumber,
                co = co,


                sheetTypeState = sheetTypeState,
                togglingAlightReminderState = togglingAlightReminderState,
                alightReminderHighlightBlinkState = alightReminderHighlightBlinkState,
                alightReminderStateState = alightReminderStateState,
                alightReminderTimeLeftState = alightReminderTimeLeftState,
                alightReminderStopsLeftState = alightReminderStopsLeftState,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StopEntryExpansionEta(
    instance: AppActiveContext,
    selectedStopState: MutableIntState,
    selectedBranchState: MutableState<Route>,
    alertCheckRoute: Boolean,
    index: Int,
    allStops: ImmutableList<Registry.StopData>,
    stopData: Registry.StopData,
    routeBranches: ImmutableList<Route>,
    routeNumber: String,
    co: Operator,


    etaResultsState: ImmutableState<out MutableMap<Int, Registry.ETAQueryResult>>,
    etaUpdateTimesState: ImmutableState<out MutableMap<Int, Long>>,
    nextBusPositionState: ImmutableState<out MutableMap<Int, Optional<KeyedNextBusPosition>>>,
    sheetTypeState: MutableState<BottomSheetType>,
    togglingAlightReminderState: MutableState<Boolean>
) {
    val selectedBranch by selectedBranchState
    val selectedStop by selectedStopState

    val favouriteStops by Shared.favoriteStops.collectAsStateMultiplatform()
    val favouriteRouteStops by Shared.favoriteRouteStops.collectAsStateMultiplatform()

    val optAlightReminderService by AlightReminderService.currentInstance.collectAsStateMultiplatform()
    val alightReminderService by remember { derivedStateOf { optAlightReminderService.value } }
    val isActiveReminderService by remember { derivedStateOf { alightReminderService?.selectedRoute?.let { routeBranches.contains(it) } == true } }

    val togglingAlightReminder by togglingAlightReminderState

    val closure = rememberBusStopClosure(co, stopData.stopId, routeNumber)
    val etaQueryOptions by remember { derivedStateOf { Registry.EtaQueryOptions(selectedBranch = selectedBranch) } }

    val favouriteStopAlreadySet by remember { derivedStateOf { favouriteStops.hasStop(stopData.stopId) || favouriteRouteStops.hasStop(stopData.stopId, co, selectedStop, stopData.stop, stopData.route) } }

    val etaUpdateTimes = etaUpdateTimesState.value
    val nextBusPositions = nextBusPositionState.value


    var keyedNextBusPosition: KeyedNextBusPosition? by remember(selectedStop, selectedBranch) { mutableStateOf(null) }

    var sheetType by sheetTypeState

    val pipMode = rememberIsInPipMode(instance)

    val alerts = if (alertCheckRoute) {
        listOf("Check Actual Route on Bus".asAnnotatedString(SpanStyle(fontWeight = FontWeight.Bold)))
    } else {
        emptyList()
    }

    LaunchedEffect (Unit) {
        val previous = nextBusPositions[selectedStop]?.value
        if (previous?.branch == selectedBranch && previous.etaQueryOptions == etaQueryOptions) {
            val waitTime = etaUpdateTimes[index]?.let { (Shared.ETA_UPDATE_INTERVAL - (currentTimeMillis() - it)).coerceAtLeast(0) }?: 0
            if (waitTime > 1000) {
                keyedNextBusPosition = previous
            }
            etaUpdateTimes[index]?.apply {
                delay(waitTime.milliseconds)
            }
        }
        while (true) {
            val nextBusPosition = if (co.isBus && stopData.branchIds.contains(selectedBranch)) {
                Registry.getInstance(instance).findNextBusPosition(stopData.stopId, index, co, selectedBranch, allStops, instance, etaQueryOptions).query(Shared.ETA_UPDATE_INTERVAL, DateTimeUnit.MILLISECOND)
            } else {
                null
            }
            val keyed = nextBusPosition?.let { KeyedNextBusPosition(it, selectedBranch, etaQueryOptions) }
            keyedNextBusPosition = keyed
            nextBusPositions[selectedStop] = Optional(keyed)
            delay(Shared.ETA_UPDATE_INTERVAL.milliseconds)
        }
    }
    LaunchedEffect (selectedBranch, etaQueryOptions) {
        val nextBusPosition = if (co.isBus && stopData.branchIds.contains(selectedBranch)) {
            Registry.getInstance(instance).findNextBusPosition(stopData.stopId, index, co, selectedBranch, allStops, instance, etaQueryOptions).query(Shared.ETA_UPDATE_INTERVAL, DateTimeUnit.MILLISECOND)
        } else {
            null
        }
        val keyed = nextBusPosition?.let { KeyedNextBusPosition(it, selectedBranch, etaQueryOptions) }
        keyedNextBusPosition = keyed
        nextBusPositions[selectedStop] = Optional(keyed)
    }

    Column(
        modifier = Modifier.padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
    ) {
        var height by remember { mutableIntStateOf(0) }
        Column(
            modifier = Modifier
                .animateContentSize()
                .requiredHeightIn(min = height.equivalentDp)
                .onSizeChanged { height = it.height },
            verticalArrangement = Arrangement.Top
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(15.dp, Alignment.Start),
                verticalArrangement = Arrangement.Center,
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                val flatFare = if (co == Operator.BUSES) {
                    Registry.getInstanceNoUpdateCheck(instance).getOptDataContainer()?.busFlatFare
                } else null
                if (flatFare != null) {
                    PlatformText(
                        fontSize = 14.sp,
                        lineHeight = 1.3F.em,
                        text = "Fare: $flatFare"
                    )
                }
                for (alert in alerts) {
                    PlatformText(
                        fontSize = 14.sp,
                        lineHeight = 1.3F.em,
                        text = alert
                    )
                }
            }
            if (closure != null) {
                PlatformText(
                    fontSize = 14.sp,
                    lineHeight = 1.3F.em,
                    fontWeight = FontWeight.Bold,
                    text = closure.message
                )
            }
            if (co.isBus) {
                val nextBusText = keyedNextBusPosition?.position.getDisplayText(
                    allStops = allStops,
                    mode = NextBusTextDisplayMode.FULL
                )
                if (nextBusText != null) {
                    PlatformText(
                        modifier = Modifier.padding(top = 5.dp, end = 10.dp),
                        fontSize = 14.sp,
                        lineHeight = 1.3F.em,
                        text = nextBusText.asContentAnnotatedString().annotatedString
                    )
                }
            }
        }
        if (!pipMode) {
            ETAColumn(
                modifier = Modifier
                    .height(100.fontScaledDp(0.5F))
                    .padding(end = 30.dp),
                index = index,
                co = co,
                stopData = stopData,
                etaResults = etaResultsState,
                etaUpdateTimes = etaUpdateTimesState,
                options = etaQueryOptions,
                fontSize = 16F.sp,
                lineRange = 1..4,
                dynamicLineRange = false,
                instance = instance
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start,
            verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically)
        ) {
            val haptic = LocalHapticFeedback.current
            PlatformFilledTonalIconButton(
                modifier = Modifier
                    .padding(end = 5.dp)
                    .size(42.dp, 32.dp)
                    .plainTooltip("Nearby Routes"),
                onClick = { sheetType = BottomSheetType.NEARBY },
                shape = RoundedCornerShape(5.dp)
            ) {
                PlatformIcon(
                    modifier = Modifier.size(25.dp),
                    painter = PlatformIcons.Outlined.SyncAlt,
                    tint = Color(0xFFC4AB48),
                    contentDescription = "Nearby Routes"
                )
            }
            if (composePlatform.hasBackgroundLocation) {
                PlatformFilledTonalIconButton(
                    modifier = Modifier
                        .padding(end = 5.dp)
                        .size(42.dp, 32.dp)
                        .plainTooltip("Toggle Alight Reminder"),
                    enabled = !togglingAlightReminder,
                    onClick = { handleToggleAlightReminder(
                        instance = instance,
                        isActiveReminderService = isActiveReminderService,
                        co = co,
                        stopData = stopData,
                        allStops = allStops,
                        selectedBranch = selectedBranch,
                        selectedStop = selectedStop,
                        togglingAlightReminderState = togglingAlightReminderState
                    ) },
                    shape = RoundedCornerShape(5.dp)
                ) {
                    PlatformIcon(
                        modifier = Modifier.size(25.dp),
                        painter = if (isActiveReminderService) PlatformIcons.Outlined.NotificationsOff else PlatformIcons.Outlined.NotificationsActive,
                        tint = Color(0xFFC4AB48),
                        contentDescription = "Toggle Alight Reminder"
                    )
                }
            }
            PlatformFilledTonalIconButton(
                modifier = Modifier
                    .padding(end = 5.dp)
                    .size(42.dp, 32.dp)
                    .plainTooltip("Add to Favourites"),
                onClick = { sheetType = BottomSheetType.FAV },
                shape = RoundedCornerShape(5.dp)
            ) {
                PlatformIcon(
                    modifier = Modifier.size(25.dp),
                    painter = if (favouriteStopAlreadySet) PlatformIcons.Outlined.Star else PlatformIcons.Outlined.StarOutline,
                    tint = Color(0xFFC4AB48),
                    contentDescription = "Add to Favourites"
                )
            }
            run {
                val pinnedItems by Shared.pinnedItems.collectAsStateMultiplatform()
                val pinItem by remember(allStops) { derivedStateOf {
                    val pinnedStopData = allStops[selectedStop - 1]
                    val stopBranches = pinnedStopData.branchIds
                    val branch = if (stopBranches.contains(selectedBranch)) selectedBranch else (stopBranches.firstOrNull()?: pinnedStopData.route)
                    TemporaryPinItem(branch, co, selectedStop, routeBranches)
                } }
                PlatformFilledTonalIconButton(
                    modifier = Modifier
                        .padding(end = 5.dp)
                        .size(42.dp, 32.dp)
                        .plainTooltip("Pin to Top"),
                    onClick = { Shared.togglePinnedItems(pinItem) },
                    shape = RoundedCornerShape(5.dp)
                ) {
                    PlatformIcon(
                        modifier = Modifier.size(25.dp),
                        painter = if (pinnedItems.any { it.key == pinItem.key }) PlatformIcons.Filled.PushPin else PlatformIcons.Outlined.PushPin,
                        tint = Color(0xFFC4AB48),
                        contentDescription = "Pin to Top"
                    )
                }
            }
            when {
                RouteStopETALiveActivity.isSupported() -> {
                    val selected = RouteStopETASelectedRouteStop(
                        stopId = stopData.stopId,
                        stopIndex = index,
                        co = co,
                        stopRoute = stopData.route,
                        stopBranches = stopData.branchIds,
                        allBranches = routeBranches.toList(),
                        context = instance,
                        etaQueryOptions = etaQueryOptions
                    )
                    var isCurrentlySelected by remember { mutableStateOf(RouteStopETALiveActivity.isCurrentSelectedStop(selected)) }
                    val name = RouteStopETALiveActivity.getPlatformName()?: LocalizedText.EMPTY
                    RestartEffect {
                        isCurrentlySelected = RouteStopETALiveActivity.isCurrentSelectedStop(selected)
                    }
                    PlatformFilledTonalIconButton(
                        modifier = Modifier
                            .padding(end = 5.dp)
                            .size(42.dp, 32.dp)
                            .plainTooltip("${name.en} Display"),
                        onClick = {
                            if (isCurrentlySelected) {
                                RouteStopETALiveActivity.clearCurrentSelectedStop()
                            } else {
                                RouteStopETALiveActivity.setCurrentSelectedStop(selected)
                            }
                            isCurrentlySelected = RouteStopETALiveActivity.isCurrentSelectedStop(selected)
                            instance.showToastText(if (isCurrentlySelected) {
                                "Enabled ${name.en} Display"
                            } else {
                                "Disable ${name.en} Display"
                            }, ToastDuration.SHORT)
                        },
                        shape = RoundedCornerShape(5.dp)
                    ) {
                        PlatformIcon(
                            modifier = Modifier.size(25.dp),
                            painter = if (isCurrentlySelected) PlatformIcons.Outlined.Widget else PlatformIcons.Outlined.WidgetAdd,
                            tint = if (isCurrentlySelected) Color(0xFFFF0000) else Color(0xFFC4AB48),
                            contentDescription = "Dynamic Island Display Mode"
                        )
                    }
                }
                composePlatform.supportPip -> {
                    PlatformFilledTonalIconButton(
                        modifier = Modifier
                            .padding(end = 5.dp)
                            .size(42.dp, 32.dp)
                            .plainTooltip("Picture-in-picture Display Mode"),
                        onClick = { instance.enterPipMode() },
                        shape = RoundedCornerShape(5.dp)
                    ) {
                        PlatformIcon(
                            modifier = Modifier.size(25.dp),
                            painter = PlatformIcons.Outlined.Fullscreen,
                            tint = Color(0xFFC4AB48),
                            contentDescription = "Picture-in-picture Display Mode"
                        )
                    }
                }
                else -> {
                    PlatformFilledTonalIconButton(
                        modifier = Modifier
                            .padding(end = 5.dp)
                            .size(42.dp, 32.dp)
                            .plainTooltip("Share Route"),
                        onClick = { instance.compose.shareUrl(
                            url = selectedBranch.getShareLink(instance, allStops[selectedStop - 1].stopId, selectedStop - 1),
                            title = "${"Share Route"} - ${co.getDisplayName(routeNumber, Shared.language)} ${co.getDisplayRouteNumber(routeNumber)} ${selectedBranch.resolvedDest(true)[Shared.language]} ${if (!co.isTrain) "${selectedStop}." else ""} ${allStops[selectedStop - 1].stop.name[Shared.language]}"
                        ) },
                        shape = RoundedCornerShape(5.dp)
                    ) {
                        PlatformIcon(
                            modifier = Modifier.size(25.dp),
                            painter = PlatformIcons.Outlined.Share,
                            tint = Color(0xFFC4AB48),
                            contentDescription = "Share Route"
                        )
                    }
                }
            }
            PlatformFilledTonalIconButton(
                modifier = Modifier
                    .padding(end = 5.dp)
                    .size(42.dp, 32.dp)
                    .plainTooltip("More"),
                onClick = { sheetType = BottomSheetType.ACTIONS },
                shape = RoundedCornerShape(5.dp)
            ) {
                PlatformIcon(
                    modifier = Modifier.size(25.dp),
                    painter = PlatformIcons.Outlined.MoreHoriz,
                    tint = Color(0xFFC4AB48),
                    contentDescription = "More"
                )
            }
        }
    }
}

@Composable
fun StopEntryExpansionTimes(
    index: Int,
    timesStartIndexState: MutableIntState,
    times: Registry.TimeBetweenStopResult?,
    noDirectRailService: Boolean
) {
    var timesStartIndex by timesStartIndexState

    Column(
        modifier = Modifier
            .padding(vertical = 10.dp)
            .animateContentSize(),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        when {
            index > timesStartIndex -> {
                val time = times?.takeIf { !noDirectRailService && it.averageInterval >= 0 }
                val timeText = when {
                    noDirectRailService -> ("No direct service from the selected origin").asAnnotatedString()
                    time == null -> ("Unable to provide Journey Times").asAnnotatedString()
                    time.isLoading -> ("Journey Times: Loading...").asAnnotatedString()
                    else -> {
                        val interval = (time.averageInterval / 60).coerceAtLeast(1)
                        buildAnnotatedString {
                            append("Journey Times: $interval ${minuteUnit(interval.toLong())}")
                            append(" (Ref. Only)", SpanStyle(fontSize = TextUnit.Small))
                        }
                    }
                }
                PlatformText(
                    modifier = Modifier.fillMaxWidth(),
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Start,
                    fontSize = 16.sp,
                    lineHeight = 1.1F.em,
                    text = timeText
                )
                time?.currentHourlyInterval?.let { hourTime ->
                    val intervalHour = (hourTime / 60).coerceAtLeast(1)
                    val hourlyText = buildAnnotatedString {
                        append("Average at this hour: $intervalHour ${minuteUnit(intervalHour.toLong())}")
                        append(" (Ref. Only)", SpanStyle(fontSize = TextUnit.Small))
                    }
                    PlatformText(
                        modifier = Modifier.fillMaxWidth(),
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Start,
                        fontSize = 16.sp,
                        lineHeight = 1.1F.em,
                        text = hourlyText
                    )
                }
            }
            index == timesStartIndex -> {
                PlatformText(
                    textAlign = TextAlign.Start,
                    maxLines = 1,
                    fontSize = 16.sp,
                    lineHeight = 1.1F.em,
                    text = "Set as Origin"
                )
            }
            else -> {
                PlatformText(
                    textAlign = TextAlign.Start,
                    maxLines = 1,
                    fontSize = 16.sp,
                    lineHeight = 1.1F.em,
                    text = "Origin is set at a later stop"
                )
            }
        }
        PlatformButton(
            onClick = {
                timesStartIndex = index
            },
            modifier = Modifier
                .size(200.fontScaledDp, 40.fontScaledDp),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = if (timesStartIndex != index) Color(0xff2b87ff) else Color(0xff919191)
            ),
            enabled = timesStartIndex != index,
            shape = platformLargeShape,
            content = {
                PlatformText(
                    maxLines = 1,
                    fontSize = 16.sp,
                    lineHeight = 1.1F.em,
                    text = if (timesStartIndex == index) {
                        "Set as Origin"
                    } else {
                        "Set Origin"
                    }
                )
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StopEntryExpansionAlightReminder(
    instance: AppActiveContext,
    selectedStopState: MutableIntState,
    selectedBranchState: MutableState<Route>,
    allStops: ImmutableList<Registry.StopData>,
    stopData: Registry.StopData,
    routeBranches: ImmutableList<Route>,
    routeNumber: String,
    co: Operator,


    alightReminderHighlightBlinkState: MutableState<Boolean>,
    alightReminderStateState: MutableState<AlightReminderServiceState?>,
    alightReminderTimeLeftState: MutableIntState,
    alightReminderStopsLeftState: MutableIntState,
    sheetTypeState: MutableState<BottomSheetType>,
    togglingAlightReminderState: MutableState<Boolean>
) {
    val selectedBranch by selectedBranchState
    val selectedStop by selectedStopState

    val favouriteStops by Shared.favoriteStops.collectAsStateMultiplatform()
    val favouriteRouteStops by Shared.favoriteRouteStops.collectAsStateMultiplatform()

    val optAlightReminderService by AlightReminderService.currentInstance.collectAsStateMultiplatform()
    val alightReminderService by remember(optAlightReminderService) { derivedStateOf { optAlightReminderService.value } }
    val isActiveReminderService by remember(alightReminderService) { derivedStateOf { alightReminderService?.selectedRoute?.let { routeBranches.contains(it) } == true } }

    val alightReminderHighlightBlink by alightReminderHighlightBlinkState
    val alightReminderState by alightReminderStateState
    val alightReminderTimeLeft by alightReminderTimeLeftState
    val alightReminderStopsLeft by alightReminderStopsLeftState

    val togglingAlightReminder by togglingAlightReminderState

    val favouriteStopAlreadySet by remember(favouriteStops, favouriteRouteStops) { derivedStateOf { favouriteStops.hasStop(stopData.stopId) || favouriteRouteStops.hasStop(stopData.stopId, co, selectedStop, stopData.stop, stopData.route) } }

    var sheetType by sheetTypeState

    Column(
        modifier = Modifier
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(15.dp, Alignment.CenterVertically)
        ) {
            val timesText = alightReminderTimeLeft
                .takeIf { it >= 0 }
                ?.let { (it / 60).coerceAtLeast(1) }
                ?.let {
                    if (it > 1000) {
                        "Journey Times Remaining:\nLoading..."
                    } else {
                        "Journey Times Remaining:\n$it ${minuteUnit(it.toLong())} (Ref. Only)"
                    }
                }
                ?: "Unable to provide\nJourney Times"
            PlatformText(
                modifier = Modifier
                    .fillMaxWidth()
                    .userMarquee(),
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Start,
                fontSize = 16.sp,
                maxLines = 2,
                text = timesText
            )
            val stopsRemainingText = buildAnnotatedString {
                append("There are ")
                append(alightReminderStopsLeft.takeIf { it >= 0 }?.toString()?: "-", SpanStyle(fontSize = TextUnit.Big, fontWeight = FontWeight.Bold))
                append(" stops left")
            }
            PlatformText(
                modifier = Modifier
                    .fillMaxWidth()
                    .userMarquee(),
                textAlign = TextAlign.Start,
                fontSize = 21.sp,
                lineHeight = 1.5F.em,
                maxLines = userMarqueeMaxLines(),
                text = stopsRemainingText
            )
            val dest = alightReminderService?.destinationStop?.stop?.name
            PlatformText(
                modifier = Modifier
                    .fillMaxWidth()
                    .userMarquee(),
                textAlign = TextAlign.Start,
                fontSize = 16.sp,
                maxLines = userMarqueeMaxLines(),
                text = when (alightReminderState) {
                    null -> ""
                    AlightReminderServiceState.ARRIVED -> {
                        "Arrived at ${dest?.en}"
                    }
                    AlightReminderServiceState.ALMOST_THERE -> {
                        "Arriving at ${dest?.en}"
                    }
                    AlightReminderServiceState.TRAVELLING -> {
                        "Going to ${dest?.en}"
                    }
                }
            )
        }
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .height(35.dp),
            horizontalArrangement = Arrangement.Start,
            verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically)
        ) {
            val haptic = LocalHapticFeedback.current
            PlatformFilledTonalIconButton(
                modifier = Modifier
                    .padding(end = 5.dp)
                    .size(42.dp, 32.dp)
                    .plainTooltip("Nearby Routes"),
                onClick = { sheetType = BottomSheetType.NEARBY },
                shape = RoundedCornerShape(5.dp)
            ) {
                PlatformIcon(
                    modifier = Modifier.size(25.dp),
                    painter = PlatformIcons.Outlined.SyncAlt,
                    tint = Color(0xFFC4AB48),
                    contentDescription = "Nearby Routes"
                )
            }
            if (composePlatform.hasBackgroundLocation) {
                PlatformFilledTonalIconButton(
                    modifier = Modifier
                        .padding(end = 5.dp)
                        .size(42.dp, 32.dp)
                        .plainTooltip("Toggle Alight Reminder"),
                    enabled = !togglingAlightReminder,
                    onClick = { handleToggleAlightReminder(
                        instance = instance,
                        isActiveReminderService = isActiveReminderService,
                        co = co,
                        stopData = stopData,
                        allStops = allStops,
                        selectedBranch = selectedBranch,
                        selectedStop = selectedStop,
                        togglingAlightReminderState = togglingAlightReminderState
                    ) },
                    shape = RoundedCornerShape(5.dp)
                ) {
                    PlatformIcon(
                        modifier = Modifier.size(25.dp),
                        painter = if (isActiveReminderService) PlatformIcons.Outlined.NotificationsOff else PlatformIcons.Outlined.NotificationsActive,
                        tint = if (isActiveReminderService && alightReminderState == AlightReminderServiceState.ARRIVED && alightReminderHighlightBlink) Color(0xff52bb0a) else Color(0xFFC4AB48),
                        contentDescription = "Toggle Alight Reminder"
                    )
                }
            }
            PlatformFilledTonalIconButton(
                modifier = Modifier
                    .padding(end = 5.dp)
                    .size(42.dp, 32.dp)
                    .plainTooltip("Add to Favourites"),
                onClick = { sheetType = BottomSheetType.FAV },
                shape = RoundedCornerShape(5.dp)
            ) {
                PlatformIcon(
                    modifier = Modifier.size(25.dp),
                    painter = if (favouriteStopAlreadySet) PlatformIcons.Outlined.Star else PlatformIcons.Outlined.StarOutline,
                    tint = Color(0xFFC4AB48),
                    contentDescription = "Add to Favourites"
                )
            }
            val pinnedItems by Shared.pinnedItems.collectAsStateMultiplatform()
            val pinItem by remember(allStops) { derivedStateOf {
                val stopBranches = allStops[selectedStop - 1].branchIds
                val branch = if (stopBranches.contains(selectedBranch)) selectedBranch else stopBranches.first()
                TemporaryPinItem(branch, co, selectedStop, routeBranches)
            } }
            PlatformFilledTonalIconButton(
                modifier = Modifier
                    .padding(end = 5.dp)
                    .size(42.dp, 32.dp)
                    .plainTooltip("Pin to Top"),
                onClick = { Shared.togglePinnedItems(pinItem) },
                shape = RoundedCornerShape(5.dp)
            ) {
                PlatformIcon(
                    modifier = Modifier.size(25.dp),
                    painter = if (pinnedItems.any { it.key == pinItem.key }) PlatformIcons.Filled.PushPin else PlatformIcons.Outlined.PushPin,
                    tint = Color(0xFFC4AB48),
                    contentDescription = "Pin to Top"
                )
            }
            PlatformFilledTonalIconButton(
                modifier = Modifier
                    .padding(end = 5.dp)
                    .size(42.dp, 32.dp)
                    .plainTooltip("Share Route"),
                onClick = { instance.compose.shareUrl(
                    url = selectedBranch.getShareLink(instance, allStops[selectedStop - 1].stopId, selectedStop - 1),
                    title = "${"Share Route"} - ${co.getDisplayName(routeNumber, Shared.language)} ${co.getDisplayRouteNumber(routeNumber)} ${selectedBranch.resolvedDest(true)[Shared.language]} ${if (!co.isTrain) "${selectedStop}." else ""} ${allStops[selectedStop - 1].stop.name[Shared.language]}"
                ) },
                shape = RoundedCornerShape(5.dp)
            ) {
                PlatformIcon(
                    modifier = Modifier.size(25.dp),
                    painter = PlatformIcons.Outlined.Share,
                    tint = Color(0xFFC4AB48),
                    contentDescription = "Share Route"
                )
            }
            PlatformFilledTonalIconButton(
                modifier = Modifier
                    .padding(end = 5.dp)
                    .size(42.dp, 32.dp)
                    .plainTooltip("More"),
                onClick = { sheetType = BottomSheetType.ACTIONS },
                shape = RoundedCornerShape(5.dp)
            ) {
                PlatformIcon(
                    modifier = Modifier.size(25.dp),
                    painter = PlatformIcons.Outlined.MoreHoriz,
                    tint = Color(0xFFC4AB48),
                    contentDescription = "More"
                )
            }
        }
    }
}

@Composable
fun SetFavouriteInterface(instance: AppActiveContext, co: Operator, stopIndex: Int, stopData: Registry.StopData) {
    val favouriteStops by Shared.favoriteStops.collectAsStateMultiplatform()
    val favouriteRouteStops by Shared.favoriteRouteStops.collectAsStateMultiplatform()
    val favouriteStopAlreadySet by remember(favouriteStops) { derivedStateOf { favouriteStops.hasStop(stopData.stopId) } }
    var addingRouteGroup by remember { mutableStateOf(false) }
    var deletingRouteGroup: LocalizedText? by remember { mutableStateOf(null) }
    val stopName by remember(stopData) { derivedStateOf {
        stopData.stop.name
    } }
    if (addingRouteGroup) {
        TextInputDialog(
            title = "New Group".asLocalizedText(),
            confirmText = "Add".asLocalizedText(),
            inputValidation = { it.isNotBlank() && favouriteRouteStops.none { g -> it anyEquals g.name } },
            placeholder = "Name".asLocalizedText(),
            onDismissRequest = { _, _ -> addingRouteGroup = false },
            onConfirmation = {
                addingRouteGroup = false
                val updated = Shared.favoriteRouteStops.value.toMutableList().apply {
                    add(FavouriteRouteGroup(it.asLocalizedText(), emptyList()))
                }
                Registry.getInstance(instance).setFavouriteRouteGroups(updated, instance)
            }
        )
    }
    if (deletingRouteGroup != null) {
        DeleteDialog(
            icon = PlatformIcons.Filled.DeleteForever,
            title = LocalizedText("Confirm Removal\n${deletingRouteGroup?.en}"),
            text = "This action cannot be undone.".asLocalizedText(),
            onDismissRequest = { deletingRouteGroup = null },
            onConfirmation = {
                val deleteName = deletingRouteGroup
                deletingRouteGroup = null
                val updated = Shared.favoriteRouteStops.value.filter { (n, _) -> n != deleteName }
                Registry.getInstance(instance).setFavouriteRouteGroups(updated, instance)
            }
        )
    }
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
                        text = stopName[Shared.language],
                        fontSize = 25.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        },
        content = { padding ->
            val scroll = rememberScrollState()
            Column (
                modifier = Modifier
                    .padding(padding)
                    .verticalScrollWithScrollbar(
                        state = scroll,
                        flingBehavior = ScrollableDefaults.flingBehavior(),
                        scrollbarConfig = ScrollBarConfig(
                            indicatorThickness = 4.dp
                        )
                    ),
            ) {
                PlatformText(
                    modifier = Modifier.padding(vertical = 2.dp, horizontal = 8.dp),
                    fontSize = 22.sp,
                    text = "Favourite Stops"
                )
                HorizontalDivider()
                ActionRow(
                    onClick = {
                        if (favouriteStopAlreadySet) {
                            Registry.getInstance(instance).setFavouriteStops(Shared.favoriteStops.value.toMutableList().apply { removeStop(stopData.stopId) }, instance)
                        } else {
                            Registry.getInstance(instance).setFavouriteStops(Shared.favoriteStops.value.toMutableList().apply { add(FavouriteStop(stopData.stopId, stopData.stop)) }, instance)
                        }
                    },
                    icon = PlatformIcons.Outlined.Star,
                    iconColor = Color.Yellow.takeIf { favouriteStopAlreadySet },
                    text = ("Add to Favourite Stops").asAnnotatedString(),
                    subText = ("Favourite Stops Count: ${favouriteStops.size}").asAnnotatedString()
                )
                HorizontalDivider(thickness = 5.dp)
                Box(
                    modifier = Modifier
                        .padding(vertical = 2.dp, horizontal = 8.dp)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.CenterStart
                ) {
                    PlatformText(
                        fontSize = 22.sp,
                        text = "Favourite Route Stops"
                    )
                    PlatformButton(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .align(Alignment.CenterEnd),
                        colors = ButtonDefaults.clearColors(),
                        contentPadding = PaddingValues(0.dp),
                        onClick = { addingRouteGroup = true }
                    ) {
                        PlatformIcon(
                            modifier = Modifier.size(22.dp),
                            painter = PlatformIcons.Outlined.Add,
                            contentDescription = "New"
                        )
                    }
                }
                HorizontalDivider()
                for ((name, routes, isDefaultGroup) in favouriteRouteStops) {
                    val same by remember(favouriteRouteStops) { derivedStateOf { routes.findSame(stopData.stopId, co, stopIndex, stopData.stop, stopData.route) } }
                    Box(
                        modifier = Modifier
                            .padding(vertical = 2.dp, horizontal = 8.dp)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        PlatformText(
                            fontSize = 20.sp,
                            text = name[Shared.language]
                        )
                        if (!isDefaultGroup) {
                            PlatformButton(
                                modifier = Modifier
                                    .padding(horizontal = 2.dp)
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .align(Alignment.CenterEnd),
                                colors = ButtonDefaults.clearColors(),
                                contentPadding = PaddingValues(0.dp),
                                onClick = { deletingRouteGroup = name }
                            ) {
                                PlatformIcon(
                                    modifier = Modifier.size(20.dp),
                                    painter = PlatformIcons.Filled.DeleteForever,
                                    tint = Color.Red,
                                    contentDescription = "Delete"
                                )
                            }
                        }
                    }
                    HorizontalDivider()
                    ActionRow(
                        onClick = {
                            if (same.any { it.favouriteStopMode == FavouriteStopMode.FIXED }) {
                                val updated = Shared.favoriteRouteStops.value.toMutableList().apply {
                                    val groupIndex = indexOfName(name)
                                    set(groupIndex, get(groupIndex).remove(stopData.stopId, co, stopIndex, stopData.stop, stopData.route, FavouriteStopMode.FIXED))
                                }
                                Registry.getInstance(instance).setFavouriteRouteGroups(updated, instance)
                            } else {
                                val fav = FavouriteRouteStop(stopData.stopId, co, stopIndex, stopData.stop, stopData.route, FavouriteStopMode.FIXED)
                                val updated = Shared.favoriteRouteStops.value.toMutableList().apply {
                                    val groupIndex = indexOfName(name)
                                    set(groupIndex, get(groupIndex).add(fav))
                                }
                                Registry.getInstance(instance).setFavouriteRouteGroups(updated, instance)
                            }
                        },
                        icon = PlatformIcons.Outlined.Star,
                        iconColor = Color.Yellow.takeIf { same.any { it.favouriteStopMode == FavouriteStopMode.FIXED } },
                        text = ("Add This Route Stop").asAnnotatedString(),
                        subText = ("Route Stops Count: ${routes.size}").asAnnotatedString()
                    )
                    ActionRow(
                        onClick = {
                            if (same.any { it.favouriteStopMode == FavouriteStopMode.CLOSEST }) {
                                val updated = Shared.favoriteRouteStops.value.toMutableList().apply {
                                    val groupIndex = indexOfName(name)
                                    set(groupIndex, get(groupIndex).remove(stopData.stopId, co, stopIndex, stopData.stop, stopData.route, FavouriteStopMode.CLOSEST))
                                }
                                Registry.getInstance(instance).setFavouriteRouteGroups(updated, instance)
                            } else {
                                val fav = FavouriteRouteStop(stopData.stopId, co, stopIndex, stopData.stop, stopData.route, FavouriteStopMode.CLOSEST)
                                val updated = Shared.favoriteRouteStops.value.toMutableList().apply {
                                    val groupIndex = indexOfName(name)
                                    set(groupIndex, get(groupIndex).remove(fav).add(fav))
                                }
                                Registry.getInstance(instance).setFavouriteRouteGroups(updated, instance)
                            }
                        },
                        icon = PlatformIcons.Outlined.Star,
                        iconColor = Color(0xFFFFE496).takeIf { same.any { it.favouriteStopMode == FavouriteStopMode.CLOSEST } },
                        text = ("Add Any Closest Stop on This Route").asAnnotatedString(),
                        subText = ("Route Stops Count: ${routes.size}").asAnnotatedString()
                    )
                }
            }
        }
    )
}

@Composable
fun ActionRow(
    onClick: () -> Unit = { /* do nothing */ },
    onLongClick: () -> Unit = { /* do nothing */ },
    icon: Painter,
    text: AnnotatedString,
    subText: AnnotatedString? = null,
    iconColor: Color? = null,
    iconBackgroundColor: Color? = null,
    textColor: Color? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically
    ) {
        PlatformIcon(
            modifier = Modifier
                .padding(horizontal = 15.dp, vertical = 10.dp)
                .size(50.dp)
                .clip(CircleShape)
                .background(iconBackgroundColor?: MaterialTheme.colorScheme.outline.adjustAlpha(0.5F))
                .padding(10.dp),
            painter = icon,
            tint = iconColor?: MaterialTheme.colorScheme.outline,
            contentDescription = text.text
        )
        Column(
            modifier = Modifier
                .weight(1F)
                .padding(end = 20.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.Center
        ) {
            PlatformText(
                modifier = Modifier.fillMaxWidth(),
                fontSize = 19F.sp,
                lineHeight = 21.5F.sp,
                textAlign = TextAlign.Start,
                color = textColor?: MaterialTheme.colorScheme.outline,
                text = text
            )
            if (subText != null) {
                PlatformText(
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 14F.sp,
                    lineHeight = 16.5F.sp,
                    textAlign = TextAlign.Start,
                    color = textColor?: MaterialTheme.colorScheme.outline,
                    text = subText
                )
            }
        }
    }
    HorizontalDivider()
}

@Composable
fun ETAColumn(
    modifier: Modifier = Modifier,
    index: Int,
    co: Operator,
    options: Registry.EtaQueryOptions?,
    stopData: Registry.StopData,
    etaResults: ImmutableState<out MutableMap<Int, Registry.ETAQueryResult>>,
    etaUpdateTimes: ImmutableState<out MutableMap<Int, Long>>,
    fontSize: TextUnit,
    lineRange: IntRange,
    dynamicLineRange: Boolean,
    instance: AppActiveContext
) {
    var etaState by remember { mutableStateOf(etaResults.value[index]) }
    var errorCounter by remember { mutableIntStateOf(0) }

    val refreshEta = suspend {
        val optionsCopy = options?.copy()
        val result = CoroutineScope(etaUpdateScope).async {
            Registry.getInstance(instance).buildEtaQuery(stopData.stopId, index, co, stopData.route, instance, options).query(Shared.ETA_UPDATE_INTERVAL, DateTimeUnit.MILLISECOND)
        }.await()
        if (options == optionsCopy) {
            if (result.isConnectionError) {
                errorCounter++
                if (errorCounter > 1) {
                    etaState = result
                    etaResults.value[index] = result
                }
            } else {
                errorCounter = 0
                etaState = result
                etaResults.value[index] = result
            }
            etaUpdateTimes.value[index] = currentTimeMillis()
        }
    }
    LaunchedEffect (options) {
        refreshEta.invoke()
    }
    LaunchedEffect (Unit) {
        etaUpdateTimes.value[index]?.apply {
            delay((etaUpdateTimes.value[index]?.let { (Shared.ETA_UPDATE_INTERVAL - (currentTimeMillis() - it)).coerceAtLeast(0) }?: 0).milliseconds)
        }
        while (true) {
            refreshEta.invoke()
            delay(Shared.ETA_UPDATE_INTERVAL.milliseconds)
        }
    }
    RestartEffect {
        refreshEta.invoke()
    }

    ETADisplay(modifier, etaState, Shared.etaDisplayMode, co.isTrain, fontSize, lineRange, dynamicLineRange, instance)
}

@Composable
fun ETADisplay(
    modifier: Modifier, 
    lines: Registry.ETAQueryResult?,
    etaDisplayMode: ETADisplayMode,
    isTrain: Boolean,
    fontSize: TextUnit,
    lineRange: IntRange,
    dynamicLineRange: Boolean,
    instance: AppActiveContext,
    remarkOnNextLine: Boolean = false
) {
    val resolvedText by remember(lineRange, lines, etaDisplayMode) { derivedStateOf { lineRange.associateWith { lines.getResolvedText(it, etaDisplayMode, instance) } } }
    val updating by remember(lines) { derivedStateOf { lines == null } }
    var freshness by remember { mutableStateOf(true) }

    val hasClockTime by remember(resolvedText) { derivedStateOf { resolvedText.any { it.value.clockTime.isNotEmpty() } } }
    val hasPlatform by remember(resolvedText) { derivedStateOf { resolvedText.any { it.value.platform.isNotEmpty() } } }
    val hasRouteNumber by remember(resolvedText) { derivedStateOf { resolvedText.any { it.value.routeNumber.isNotEmpty() } } }
    val hasDestination by remember(resolvedText) { derivedStateOf { resolvedText.any { it.value.destination.isNotEmpty() } } }
    val hasTime by remember(resolvedText) { derivedStateOf { resolvedText.any { it.value.time.isNotEmpty() } } }
    val hasOperator by remember(resolvedText) { derivedStateOf { resolvedText.any { it.value.operator.isNotEmpty() } } }
    val hasRemark by remember(resolvedText) { derivedStateOf { resolvedText.any { it.value.remark.isNotEmpty() } } }
    
    val columns by remember(resolvedText) { derivedStateOf { buildList {
        if (hasClockTime && !isTrain) add(TableColumn(width = TableColumnWidth.Wrap, alignment = Alignment.End))
        if (hasPlatform) add(TableColumn(width = TableColumnWidth.Wrap))
        if (hasRouteNumber) add(TableColumn(width = TableColumnWidth.Wrap))
        if (hasDestination) add(TableColumn(width = TableColumnWidth.Weight(1F)))
        if (hasClockTime && isTrain) add(TableColumn(width = TableColumnWidth.Wrap, alignment = Alignment.End))
        if (hasTime) add(TableColumn(
            width = TableColumnWidth.Wrap,
            alignment = if ((lines?.nextScheduledBus?: -1) < 0) Alignment.Start else Alignment.End
        ))
        if (hasOperator) add(TableColumn(width = TableColumnWidth.Wrap))
        if (hasRemark && !remarkOnNextLine) add(TableColumn(width = TableColumnWidth.Weight(1F)))
    } } }

    LaunchedEffect (lines) {
        while (true) {
            freshness = lines?.isOutdated() != true
            delay(500.milliseconds)
        }
    }

    BoxWithConstraints {
        val rowHeight = 26.fontScaledDp(0.5F) * (fontSize.px / 18.sp.px)
        val range = if (dynamicLineRange && maxHeight != Dp.Infinity) {
            lineRange.first..lineRange.last.coerceAtMost((maxHeight / rowHeight).floorToInt())
        } else {
            lineRange
        }
        Table(
            modifier = modifier.fillMaxWidth(),
            columns = { columns[it] },
            columnsCount = columns.size,
            rowDivider = { Spacer(modifier = Modifier.size(1.dp)) },
            rows = { row ->
                val seq = range.first + row
                val remark = resolvedText[seq]?.remark
                TableRow(
                    remark = remark?.takeIf { remarkOnNextLine && it.isNotBlank() }?.let { {
                        EtaText(it, seq, updating, freshness, fontSize * 0.8F)
                    } },
                    alignment = TableRowAlignment.Baseline(FirstBaseline),
                    minHeight = if (isTrain) rowHeight else 0.dp
                )
            },
            rowSpacing = 2.dp,
            columnSpacing = 2.dp,
        ) {
            for (seq in range) {
                if (hasClockTime && !isTrain) {
                    EtaText(resolvedText[seq]!!.clockTime, seq, updating, freshness, fontSize)
                }
                if (hasPlatform) {
                    EtaText(resolvedText[seq]!!.platform, seq, updating, freshness, fontSize)
                }
                if (hasRouteNumber) {
                    EtaText(resolvedText[seq]!!.routeNumber, seq, updating, freshness, fontSize)
                }
                if (hasDestination) {
                    EtaText(resolvedText[seq]!!.destination, seq, updating, freshness, fontSize)
                }
                if (hasClockTime && isTrain) {
                    EtaText(resolvedText[seq]!!.clockTime, seq, updating, freshness, fontSize)
                }
                if (hasTime) {
                    EtaText(resolvedText[seq]!!.time, seq, updating, freshness, fontSize)
                }
                if (hasOperator) {
                    EtaText(resolvedText[seq]!!.operator, seq, updating, freshness, fontSize)
                }
                if (hasRemark && !remarkOnNextLine) {
                    EtaText(resolvedText[seq]!!.remark, seq, updating, freshness, fontSize)
                }
            }
        }
    }
}

@Composable
fun EtaText(
    text: FormattedText,
    seq: Int,
    updating: Boolean,
    freshness: Boolean,
    fontSize: TextUnit
) {
    val content = text.asContentAnnotatedString()
    if (seq == 1 || !updating) {
        PlatformText(
            modifier = Modifier
                .heightIn(min = fontSize.dp)
                .basicMarquee(Int.MAX_VALUE),
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Start,
            lineHeight = fontSize * 1.1F,
            fontSize = fontSize,
            color = if (freshness) platformLocalContentColor.adjustAlpha(if (updating) 0.7F else 1F) else Color(0xFFFFB0B0),
            maxLines = 1,
            text = content.annotatedString,
            inlineContent = content.createInlineContent(fontSize)
        )
    }
}

@Composable
fun PipModeInterface(
    index: Int,
    route: Route,
    co: Operator,
    stopData: Registry.StopData,
    etaResults: ImmutableState<out MutableMap<Int, Registry.ETAQueryResult>>,
    etaUpdateTimes: ImmutableState<out MutableMap<Int, Long>>,
    instance: AppActiveContext
) {
    Dialog(
        onDismissRequest = { /* do nothing */ },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        var size by remember { mutableStateOf(IntSize(599, 336)) }
        val factor by remember(size) { derivedStateOf { size.height / 336F } }
        val darkMode = Shared.theme.isDarkMode
        val routeNumber = route.routeNumber
        val stopName by remember(stopData) { derivedStateOf {
            stopData.stop.name
        } }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { size = it },
            verticalArrangement = Arrangement.Top,
            horizontalAlignment = Alignment.Start
        ) {
            Column(
                modifier = Modifier
                    .background(co.getColor(routeNumber, Color.White).adjustBrightness(if (darkMode) 0.4F else 1.6F))
                    .padding(top = 5.dp, bottom = 2.5F.dp, start = 10.dp, end = 10.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    PlatformText(
                        modifier = Modifier
                            .alignByBaseline()
                            .padding(end = 2.dp),
                        fontSize = 16.dp.sp * factor,
                        lineHeight = 1.1F.em,
                        fontWeight = FontWeight.Bold,
                        text = co.getDisplayRouteNumber(routeNumber, true),
                        maxLines = 1
                    )
                    AutoResizeText(
                        modifier = Modifier
                            .weight(1F)
                            .alignByBaseline(),
                        fontSizeRange = FontSizeRange(max = 13.dp.sp * factor),
                        lineHeight = 1.1F.em,
                        text = buildAnnotatedString {
                            append(routeDestinationPrefix[Shared.language], SpanStyle(fontSize = TextUnit.Small))
                            pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                            append(route.resolvedDestFormatted(false)[Shared.language].asContentAnnotatedString().annotatedString)
                            pop()
                        },
                        maxLines = 1
                    )
                    Image(
                        modifier = Modifier
                            .requiredSize(19.dp * factor)
                            .offset(y = 5.dp)
                            .padding(start = 2.5F.dp)
                            .align(Alignment.Top),
                        painter = painterResource(DrawableResource("icon_max.png")),
                        contentDescription = "London Transport ETA"
                    )
                }
                AutoResizeText(
                    fontSizeRange = FontSizeRange(max = 12.dp.sp * factor),
                    lineHeight = 1.1F.em,
                    text = "${if (co.isTrain) "" else "${index}. "}${stopName[Shared.language]}",
                    maxLines = 1
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1F)
                    .background(platformBackgroundColor)
                    .padding(top = 2.5F.dp, bottom = 10.dp, start = 10.dp, end = 10.dp),
                contentAlignment = Alignment.TopStart
            ) {
                ETAColumn(
                    modifier = Modifier.fillMaxWidth(),
                    index = index,
                    co = co,
                    stopData = stopData,
                    etaResults = etaResults,
                    etaUpdateTimes = etaUpdateTimes,
                    options = null,
                    fontSize = 12F.dp.sp * factor,
                    lineRange = 1..4,
                    dynamicLineRange = true,
                    instance = instance
                )
            }

        }
    }
}

fun handleToggleAlightReminder(
    instance: AppActiveContext,
    isActiveReminderService: Boolean,
    co: Operator,
    stopData: Registry.StopData,
    allStops: ImmutableList<Registry.StopData>,
    selectedBranch: Route,
    selectedStop: Int,
    togglingAlightReminderState: MutableState<Boolean>
) {
    when {
        isActiveReminderService -> {
            AlightReminderService.kill()
        }
        co.isTrain || stopData.branchIds.contains(selectedBranch) -> {
            if (isGPSServiceEnabled(instance, true)) {
                checkNotificationPermission(instance, true) { result ->
                    if (result) {
                        togglingAlightReminderState.value = true
                        CoroutineScope(Dispatchers.Main).launch {
                            val job = CoroutineScope(Dispatchers.IO).launch {
                                delay(500.milliseconds)
                                instance.showToastText("Getting alight reminder service ready...", ToastDuration.LONG)
                            }
                            try {
                                val originStopId = getGPSLocation(instance).await()?.location?.let { location ->
                                    val closestStop = allStops.asSequence().take(selectedStop).filter { it.branchIds.contains(selectedBranch) }.minBy { location.distance(it.stop.location) }
                                    StopIdIndexed(closestStop.stopId, allStops.indexOf(closestStop) + 1)
                                }?: run {
                                    val firstStop = selectedBranch.stops[co]!!.first()
                                    val firstStopIndex = allStops.indexOfFirst { firstStop == it.stopId } + 1
                                    StopIdIndexed(firstStop, firstStopIndex)
                                }
                                AlightReminderService.startNewService(
                                    context = applicationAppContext,
                                    locationUpdater = { a, i, c -> getGPSLocation(a, i, c) },
                                    selectedRoute = selectedBranch,
                                    co = co,
                                    originStopId = originStopId,
                                    destinationStopId = StopIdIndexed(stopData.stopId, selectedStop)
                                )
                                instance.showToastText("Alight reminder service started", ToastDuration.SHORT)
                            } finally {
                                job.cancelAndJoin()
                                togglingAlightReminderState.value = false
                            }
                        }
                    } else {
                        instance.showToastText("Notification Permission Denied", ToastDuration.LONG)
                    }
                }
            }
        }
        else -> {
            instance.showToastText("Selected service branch does not stop at this stop", ToastDuration.LONG)
        }
    }
}
