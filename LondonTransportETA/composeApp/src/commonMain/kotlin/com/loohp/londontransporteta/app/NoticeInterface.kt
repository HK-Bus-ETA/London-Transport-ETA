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

import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.loohp.londontransporteta.appcontext.ComposePlatform
import com.loohp.londontransporteta.appcontext.common
import com.loohp.londontransporteta.appcontext.composePlatform
import com.loohp.londontransporteta.common.appcontext.AppActiveContext
import com.loohp.londontransporteta.common.appcontext.AppIntent
import com.loohp.londontransporteta.common.appcontext.AppScreen
import com.loohp.londontransporteta.common.appcontext.ToastDuration
import com.loohp.londontransporteta.common.objects.RouteNotice
import com.loohp.londontransporteta.common.objects.RouteNoticeExternal
import com.loohp.londontransporteta.common.objects.RouteNoticeImportance
import com.loohp.londontransporteta.common.objects.RouteNoticeText
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.common.utils.FormattedText
import com.loohp.londontransporteta.compose.CurrencyExchange
import com.loohp.londontransporteta.compose.OpenInNew
import com.loohp.londontransporteta.compose.PlatformIcon
import com.loohp.londontransporteta.compose.PlatformIcons
import com.loohp.londontransporteta.compose.PlatformModalBottomSheet
import com.loohp.londontransporteta.compose.PlatformText
import com.loohp.londontransporteta.compose.PriorityHigh
import com.loohp.londontransporteta.compose.ScrollBarConfig
import com.loohp.londontransporteta.compose.applyIf
import com.loohp.londontransporteta.compose.clickable
import com.loohp.londontransporteta.compose.combinedClickable
import com.loohp.londontransporteta.compose.loadingPlaceholder
import com.loohp.londontransporteta.compose.rememberPlatformModalBottomSheetState
import com.loohp.londontransporteta.compose.verticalScrollWithScrollbar
import com.loohp.londontransporteta.utils.asContentAnnotatedString
import com.loohp.londontransporteta.utils.copyToClipboard
import com.loohp.londontransporteta.utils.getOperatorColor
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.launch
import kotlin.random.Random

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NoticeInterface(
    instance: AppActiveContext,
    notices: ImmutableList<RouteNotice>?,
    emptyMessage: String? = null,
    showSingleInline: Boolean = false,
    retry: (() -> Unit)? = null,
    upcomingBusRoute: String? = null,
    upcomingFeed: UpcomingFeed? = null
) {
    Column(
        Modifier.fillMaxWidth()
            .applyIf(composePlatform is ComposePlatform.AndroidPlatform) {
                windowInsetsPadding(WindowInsets.navigationBars)
            }
            .verticalScrollWithScrollbar(
                state = rememberScrollState(),
                flingBehavior = ScrollableDefaults.flingBehavior(),
                scrollbarConfig = ScrollBarConfig(indicatorThickness = 4.dp)
            )
    ) {
        if (upcomingBusRoute != null) {
            PlatformText("Live notices", Modifier.padding(horizontal = 16.dp, vertical = 8.dp), fontSize = 18.sp)
        }
        CurrentRouteNotices(instance, notices, emptyMessage, showSingleInline, retry)
        if (upcomingBusRoute != null) {
            HorizontalDivider()
            PlatformText("Upcoming", Modifier.padding(start = 16.dp, top = 16.dp), fontSize = 18.sp)
            UpcomingDisruptions(listOf(upcomingBusRoute.lowercase()), showLine = false, defaultFeed = upcomingFeed)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CurrentRouteNotices(
    instance: AppActiveContext,
    notices: ImmutableList<RouteNotice>?,
    emptyMessage: String?,
    showSingleInline: Boolean,
    retry: (() -> Unit)?
) {
    val inline = if (showSingleInline) notices?.singleOrNull() as? RouteNoticeText else null
    if (retry == null && inline != null) {
        val haptic = LocalHapticFeedback.current
        SelectionContainer(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            PlatformText(
                modifier = Modifier.fillMaxWidth(),
                fontSize = 17.sp,
                text = inline.display[Shared.language].asContentAnnotatedString(
                    onClickUrls = { url -> instance.handleWebpages(url, false, haptic.common).invoke() }
                ).annotatedString
            )
        }
    } else if (retry != null || notices?.isEmpty() == true && emptyMessage != null) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (retry != null) {
                PlatformText(text = "Couldn’t load notices from TfL.")
                TextButton(onClick = retry) { PlatformText(text = "Retry") }
            } else {
                PlatformText(text = emptyMessage.orEmpty())
            }
        }
    } else if (notices == null) {
        val count = remember { Random.nextInt(1, 4) }
        Column(
            modifier = Modifier.fillMaxWidth(),
        ) {
            for (i in 0 until count) {
                val repeat = remember { Random.nextInt(5, 20) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .height(60.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.Start)
                ) {
                    PlatformText(
                        modifier = Modifier
                            .weight(1F)
                            .size(25.dp)
                            .loadingPlaceholder(true),
                        fontSize = 17.sp,
                        textAlign = TextAlign.Start,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        text = "A".repeat(repeat)
                    )
                    PlatformIcon(
                        modifier = Modifier
                            .size(25.dp)
                            .loadingPlaceholder(true),
                        painter = PlatformIcons.Outlined.CurrencyExchange,
                        contentDescription = null
                    )
                    PlatformIcon(
                        modifier = Modifier
                            .size(25.dp)
                            .loadingPlaceholder(true),
                        painter = PlatformIcons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null
                    )
                }
                HorizontalDivider()
            }
        }
    } else {
        val importantNotices by remember(notices) { derivedStateOf { notices.asSequence().filter { it.importance != RouteNoticeImportance.NOT_IMPORTANT }.sortedBy { it.importance }.toList() } }
        val notImportantNotices by remember(notices) { derivedStateOf { notices.filter { it.importance == RouteNoticeImportance.NOT_IMPORTANT } } }
        var showNoticeText: FormattedText? by remember { mutableStateOf(null) }

        val scope = rememberCoroutineScope()
        val sheetState = rememberPlatformModalBottomSheetState(skipPartiallyExpanded = true)
        val haptic = LocalHapticFeedback.current

        Column(
            modifier = Modifier.fillMaxWidth(),
        ) {
            for (notice in importantNotices) {
                Row(
                    modifier = Modifier
                        .drawWithContent {
                            drawContent()
                            notice.co?.let {
                                val thickness = 5.dp.toPx()
                                drawLine(
                                    color = it.getOperatorColor(Color.Transparent),
                                    alpha = if (notice.importance == RouteNoticeImportance.IMPORTANT) 1F else 0.6F,
                                    start = Offset(thickness / 2F, 0F),
                                    end = Offset(thickness / 2F, size.height),
                                    strokeWidth = thickness
                                )
                            }
                        }
                        .combinedClickable(
                            onClick = when (notice) {
                                is RouteNoticeExternal -> if (notice.isPdf) ({
                                    instance.startActivity(AppIntent(instance, AppScreen.PDF).apply {
                                        putExtra("title", notice.title[Shared.language])
                                        putExtra("url", notice.url[Shared.language])
                                    })
                                }) else {
                                    instance.handleWebpages(notice.url[Shared.language], false, haptic.common)
                                }
                                is RouteNoticeText -> ({ showNoticeText = notice.display[Shared.language] })
                            },
                            onLongClick = when (notice) {
                                is RouteNoticeExternal -> ({
                                    scope.launch {
                                        val result = copyToClipboard(notice.url[Shared.language])
                                        instance.showToastText(if (result) {
                                            "Copied to clipboard"
                                        } else {
                                            "Failed to copy to clipboard"
                                        }, ToastDuration.SHORT)
                                    }
                                })
                                else -> ({ /* do nothing */})
                            }
                        )
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .height(60.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.Start)
                ) {
                    PlatformText(
                        modifier = Modifier.weight(1F),
                        fontSize = 17.sp,
                        textAlign = TextAlign.Start,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        text = notice.title[Shared.language]
                    )
                    if (notice.importance == RouteNoticeImportance.IMPORTANT) {
                        PlatformIcon(
                            modifier = Modifier.size(25.dp),
                            painter = PlatformIcons.Filled.PriorityHigh,
                            contentDescription = "Important"
                        )
                    }
                    if (notice is RouteNoticeExternal) {
                        PlatformIcon(
                            modifier = Modifier.size(25.dp),
                            painter = PlatformIcons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "External Link"
                        )
                    }
                }
                HorizontalDivider()
            }
            if (importantNotices.isNotEmpty() && notImportantNotices.isNotEmpty()) {
                HorizontalDivider(thickness = 5.dp)
            }
            for (notice in notImportantNotices) {
                Box(
                    modifier = Modifier
                        .drawWithContent {
                            drawContent()
                            notice.co?.let {
                                val thickness = 5.dp.toPx()
                                drawLine(
                                    color = it.getOperatorColor(Color.Transparent),
                                    alpha = 0.6F,
                                    start = Offset(thickness / 2F, 0F),
                                    end = Offset(thickness / 2F, size.height),
                                    strokeWidth = thickness
                                )
                            }
                        }
                        .clickable(
                            onClick = when (notice) {
                                is RouteNoticeExternal -> instance.handleWebpages(notice.url[Shared.language], false, haptic.common)
                                is RouteNoticeText -> { { showNoticeText = notice.display[Shared.language] } }
                            }
                        )
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .height(60.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    PlatformText(
                        fontSize = 17.sp,
                        textAlign = TextAlign.Start,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        text = notice.title[Shared.language]
                    )
                }
                HorizontalDivider()
            }
        }
        showNoticeText?.let {
            val sheetScroll = rememberScrollState()
            PlatformModalBottomSheet(
                onDismissRequest = { showNoticeText = null },
                sheetState = sheetState
            ) {
                Column (
                    modifier = Modifier
                        .fillMaxHeight(0.9F)
                        .verticalScrollWithScrollbar(
                            state = sheetScroll,
                            flingBehavior = ScrollableDefaults.flingBehavior(),
                            scrollbarConfig = ScrollBarConfig(
                                indicatorThickness = 4.dp
                            )
                        )
                        .padding(30.dp)
                        .padding(bottom = 30.dp),
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.Top
                ) {
                    val text = it.asContentAnnotatedString(
                        onClickUrls = { url -> instance.handleWebpages(url, false, haptic.common).invoke() }
                    ).annotatedString
                    SelectionContainer {
                        PlatformText(
                            modifier = Modifier.fillMaxWidth(),
                            fontSize = 17.sp,
                            text = text
                        )
                    }
                }
            }
        }
    }
}