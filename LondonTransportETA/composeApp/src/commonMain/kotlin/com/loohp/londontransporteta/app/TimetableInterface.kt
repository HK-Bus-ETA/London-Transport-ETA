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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.loohp.londontransporteta.appcontext.composePlatform
import com.loohp.londontransporteta.common.appcontext.AppActiveContext
import com.loohp.londontransporteta.common.objects.Route
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.common.utils.Immutable
import com.loohp.londontransporteta.common.utils.NBSP
import com.loohp.londontransporteta.common.utils.TimetableIntervalEntry
import com.loohp.londontransporteta.common.utils.TimetableSingleEntry
import com.loohp.londontransporteta.common.utils.TimetableSpecialEntry
import com.loohp.londontransporteta.common.utils.createTimetable
import com.loohp.londontransporteta.common.utils.currentEntry
import com.loohp.londontransporteta.common.utils.currentMinuteState
import com.loohp.londontransporteta.common.utils.serviceDayOfWeek
import com.loohp.londontransporteta.common.utils.dayServiceMidnight
import com.loohp.londontransporteta.common.utils.getCircledNumber
import com.loohp.londontransporteta.common.utils.getServiceTimeCategory
import com.loohp.londontransporteta.common.utils.nightServiceMidnight
import com.loohp.londontransporteta.common.utils.toDisplayText
import com.loohp.londontransporteta.compose.ArrowDropDown
import com.loohp.londontransporteta.compose.PlatformIcon
import com.loohp.londontransporteta.compose.PlatformIcons
import com.loohp.londontransporteta.compose.PlatformText
import com.loohp.londontransporteta.compose.ScrollBarConfig
import com.loohp.londontransporteta.compose.applyIf
import com.loohp.londontransporteta.compose.clickable
import com.loohp.londontransporteta.compose.collectAsStateMultiplatform
import com.loohp.londontransporteta.compose.verticalScrollWithScrollbar
import com.loohp.londontransporteta.utils.append
import com.loohp.londontransporteta.utils.asAnnotatedString
import com.loohp.londontransporteta.utils.fontScaledDp
import kotlinx.collections.immutable.ImmutableList


@Composable
fun TimetableInterface(
    instance: AppActiveContext,
    routes: ImmutableList<Route>,
    coColor: (() -> Color)? = null
) {
    val now by currentMinuteState.collectAsStateMultiplatform()
    val timetableData = remember(routes) { routes.createTimetable(instance) }
    val compareMidnight = remember(timetableData) { if (timetableData.getServiceTimeCategory().day) dayServiceMidnight else nightServiceMidnight }
    val weekday by remember(timetableData, compareMidnight) { derivedStateOf { now.serviceDayOfWeek(compareMidnight) } }
    val timetableKeysSorted by remember(timetableData) { derivedStateOf { timetableData.keys.sorted() } }
    val timetableCurrentEntries by remember(timetableData) { derivedStateOf { timetableKeysSorted.associateWith { if (it.contains(weekday)) timetableData[it]!!.currentEntry(timetableData.routeNumber, timetableData.co, now) else emptyList() } } }
    val currentBranches by remember(timetableData) { derivedStateOf { timetableCurrentEntries.asSequence().map { (k, v) -> timetableData[k]!!.asSequence().filterIndexed { i, _ -> v.contains(i) }.map { it.route } }.flatten().toSet() } }
    val scroll = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScrollWithScrollbar(
                state = scroll,
                flingBehavior = ScrollableDefaults.flingBehavior(),
                scrollbarConfig = ScrollBarConfig(
                    indicatorThickness = 4.dp
                )
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column (
            modifier = Modifier.padding(top = 25.dp, bottom = 60.dp, start = 50.dp, end = 50.dp)
        ) {
            var denoteIndex = 1
            val remarks = timetableData.values.asSequence()
                .flatten()
                .sortedBy { it.specialRouteRemark != null }
                .groupBy { it.specialRouteRemark }
                .mapValues { it.value to denoteIndex++ }
            val anyRemarks = remarks.any { it.key != null }
            val onlyDaily by remember { derivedStateOf { timetableKeysSorted.size <= 1 } }
            timetableKeysSorted.forEach { weekdays ->
                var dayExpanded by remember { mutableStateOf(onlyDaily || composePlatform.hasLargeScreen || weekdays.contains(weekday)) }
                val dayDropdownIconDegree by animateFloatAsState(
                    targetValue = if (dayExpanded) 180F else 0F,
                    animationSpec = tween(300)
                )
                val entries = timetableData[weekdays]!!
                val anyIntervals = entries.any { it is TimetableIntervalEntry }
                val currentIndexes = timetableCurrentEntries[weekdays]!!
                var boxWidth by remember { mutableStateOf(0) }
                var leftWidth by remember { mutableStateOf(0) }
                var rightWidth by remember { mutableStateOf(0) }
                var settled by remember { mutableStateOf(false) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 25.dp)
                        .applyIf(!onlyDaily) { clickable { dayExpanded = !dayExpanded } }
                        .onSizeChanged { boxWidth = it.width }
                        .applyIf(settled) { animateContentSize() },
                    contentAlignment = Alignment.TopStart
                ) {
                    val style = FontWeight.Bold.takeIf { weekdays.contains(weekday) && currentIndexes.isNotEmpty() }
                    Row(
                        modifier = Modifier.onSizeChanged { leftWidth = it.width },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlatformText(
                            modifier = Modifier.iosExtraHeight(),
                            textAlign = TextAlign.Start,
                            fontSize = 16.sp,
                            fontWeight = style,
                            text = weekdays.displayText[Shared.language]
                        )
                        if (!onlyDaily) {
                            PlatformIcon(
                                modifier = Modifier
                                    .rotate(dayDropdownIconDegree)
                                    .size(20.fontScaledDp),
                                painter = PlatformIcons.Filled.ArrowDropDown,
                                contentDescription = "Expand/Contract"
                            )
                        }
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        modifier = Modifier.align(Alignment.BottomEnd),
                        visible = anyIntervals && dayExpanded
                    ) {
                        PlatformText(
                            modifier = Modifier
                                .iosExtraHeight()
                                .onSizeChanged { rightWidth = it.width }
                                .layout { measurable, constraints ->
                                    val placeable = measurable.measure(constraints)
                                    val flow = if (leftWidth + rightWidth > boxWidth) placeable.height else 0
                                    layout(placeable.width, placeable.height + flow) {
                                        placeable.placeRelative(0, flow)
                                    }.apply {
                                        settled = true
                                    }
                                },
                            textAlign = TextAlign.End,
                            fontSize = 16.sp,
                            fontWeight = style,
                            maxLines = 1,
                            text = "Interval (min)"
                        )
                    }
                }
                HorizontalDivider()
                Column(
                    modifier = Modifier
                        .wrapContentSize()
                        .animateContentSize()
                ) {
                    if (dayExpanded) {
                        val timetableDisplayEntries = mutableListOf<TimetableDisplayEntries>()
                        for ((index, entry) in entries.withIndex()) {
                            val style = SpanStyle(fontWeight = FontWeight.Bold.takeIf { currentIndexes.contains(index) })
                            val denote = if (anyRemarks) {
                                buildAnnotatedString {
                                    append(remarks[entry.specialRouteRemark]!!.second.getCircledNumber(), coColor?.invoke()?.let { style.copy(color = it, fontWeight = FontWeight.Normal) }?: style.copy(fontWeight = FontWeight.Normal))
                                    append(NBSP, style)
                                }
                            } else {
                                "".asAnnotatedString(style)
                            }
                            when (entry) {
                                is TimetableIntervalEntry -> {
                                    val currentSubIndexes by remember(entry) { derivedStateOf { if (weekdays.contains(weekday)) entry.subEntries.currentEntry(timetableData.routeNumber, timetableData.co, now) else emptyList() } }
                                    val subDisplayEntries: List<TimetableDisplayEntries>? = if (entry.subEntries.size > 1) {
                                        buildList {
                                            for ((subIndex, subEntry) in entry.subEntries.withIndex()) {
                                                val subStyle = SpanStyle(fontWeight = FontWeight.Bold.takeIf { currentSubIndexes.contains(subIndex) })
                                                add(
                                                    TimetableDisplayEntries(
                                                        timeString = denote + subEntry.toString(Shared.language).asAnnotatedString(subStyle),
                                                        intervalString = subEntry.interval.toDisplayText().asAnnotatedString(subStyle)
                                                    )
                                                )
                                            }
                                        }
                                    } else {
                                        null
                                    }
                                    timetableDisplayEntries.add(
                                        TimetableDisplayEntries(
                                            timeString = denote + entry.toString(Shared.language).asAnnotatedString(style),
                                            intervalString = entry.interval.toDisplayText().asAnnotatedString(style),
                                            subDisplayEntries = subDisplayEntries
                                        )
                                    )
                                }
                                is TimetableSingleEntry -> {
                                    if (anyIntervals || timetableDisplayEntries.lastOrNull()?.intervalString?.isNotEmpty() == true) {
                                        timetableDisplayEntries.add(
                                            TimetableDisplayEntries(
                                                timeString = denote + entry.toString(Shared.language).asAnnotatedString(style),
                                                intervalString = "".asAnnotatedString()
                                            )
                                        )
                                    } else {
                                        val lastEntry = timetableDisplayEntries.removeLastOrNull()
                                        val lastString = lastEntry?.timeString?.let { it + ", ".asAnnotatedString() }?: "".asAnnotatedString()
                                        timetableDisplayEntries.add(
                                            TimetableDisplayEntries(
                                                timeString = lastString + denote + entry.toString(Shared.language).asAnnotatedString(style),
                                                intervalString = "".asAnnotatedString()
                                            )
                                        )
                                    }
                                }
                                is TimetableSpecialEntry -> {
                                    timetableDisplayEntries.add(
                                        TimetableDisplayEntries(
                                            timeString = denote + entry.toString(Shared.language).asAnnotatedString(style),
                                            intervalString = " ".asAnnotatedString()
                                        )
                                    )
                                }
                            }
                        }
                        for (entry in timetableDisplayEntries) {
                            var expanded by remember { mutableStateOf(false) }
                            val dropdownIconDegree by animateFloatAsState(
                                targetValue = if (expanded) 180F else 0F,
                                animationSpec = tween(300)
                            )
                            Column(
                                modifier = Modifier
                                    .applyIf(entry.subDisplayEntries != null) { clickable { expanded = !expanded } }
                                    .animateContentSize()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.wrapContentSize(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        PlatformText(
                                            modifier = Modifier.iosExtraHeight(),
                                            fontSize = 16.sp,
                                            text = entry.timeString
                                        )
                                        if (entry.subDisplayEntries != null) {
                                            PlatformIcon(
                                                modifier = Modifier
                                                    .rotate(dropdownIconDegree)
                                                    .size(20.fontScaledDp),
                                                painter = PlatformIcons.Filled.ArrowDropDown,
                                                contentDescription = "Expand/Contract"
                                            )
                                        }
                                    }
                                    PlatformText(
                                        modifier = Modifier.iosExtraHeight(),
                                        fontSize = 16.sp,
                                        text = entry.intervalString
                                    )
                                }
                                if (expanded && entry.subDisplayEntries != null) {
                                    for (subEntry in entry.subDisplayEntries) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 20.fontScaledDp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            PlatformText(
                                                modifier = Modifier.iosExtraHeight(),
                                                fontSize = 14.sp,
                                                text = subEntry.timeString
                                            )
                                            PlatformText(
                                                modifier = Modifier.iosExtraHeight(),
                                                fontSize = 14.sp,
                                                text = subEntry.intervalString
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.size(25.dp))
            if (anyRemarks) {
                for ((remark, pair) in remarks) {
                    val (entries, denote) = pair
                    val style = SpanStyle(fontWeight = FontWeight.Bold.takeIf { entries.any { e -> currentBranches.contains(e.route) } })
                    PlatformText(
                        modifier = Modifier
                            .fillMaxWidth()
                            .iosExtraHeight(),
                        fontSize = 16.sp,
                        text = buildAnnotatedString {
                            append(denote.getCircledNumber(), coColor?.invoke()?.let { style.copy(color = it, fontWeight = FontWeight.Normal) }?: style.copy(fontWeight = FontWeight.Normal))
                            append(NBSP, style)
                            append((remark?: ("Normal Route".asLocalizedText()))[Shared.language], style)
                        }
                    )
                }
            }
        }
    }
}

@Immutable
data class TimetableDisplayEntries(
    val timeString: AnnotatedString,
    val intervalString: AnnotatedString,
    val subDisplayEntries: List<TimetableDisplayEntries>? = null
)

private fun Modifier.iosExtraHeight(): Modifier {
    return applyIf(composePlatform.applePlatform) { padding(vertical = 2.dp) }
}
