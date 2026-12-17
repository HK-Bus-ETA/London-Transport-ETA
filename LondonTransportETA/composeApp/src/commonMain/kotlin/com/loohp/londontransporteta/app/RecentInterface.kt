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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.loohp.londontransporteta.appcontext.ComposePlatform
import com.loohp.londontransporteta.appcontext.composePlatform
import com.loohp.londontransporteta.common.appcontext.AppActiveContext
import com.loohp.londontransporteta.common.objects.RecentSortMode
import com.loohp.londontransporteta.common.objects.RouteListType
import com.loohp.londontransporteta.common.objects.StopIndexedRouteSearchResultEntry
import com.loohp.londontransporteta.common.objects.toStopIndexed
import com.loohp.londontransporteta.common.shared.Registry
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.common.utils.asImmutableList
import com.loohp.londontransporteta.compose.ArrowBack
import com.loohp.londontransporteta.compose.DeleteDialog
import com.loohp.londontransporteta.compose.DeleteForever
import com.loohp.londontransporteta.compose.PlatformButton
import com.loohp.londontransporteta.compose.PlatformIcon
import com.loohp.londontransporteta.compose.PlatformIcons
import com.loohp.londontransporteta.compose.PlatformSwitch
import com.loohp.londontransporteta.compose.PlatformText
import com.loohp.londontransporteta.compose.applyIf
import com.loohp.londontransporteta.compose.collectAsStateMultiplatform
import com.loohp.londontransporteta.compose.plainTooltip
import com.loohp.londontransporteta.compose.platformHorizontalDividerShadow
import com.loohp.londontransporteta.compose.platformLargeShape
import com.loohp.londontransporteta.compose.platformLocalContentColor
import com.loohp.londontransporteta.compose.platformTopBarColor
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.MutableStateFlow


private val listedRoutes: MutableStateFlow<ImmutableList<StopIndexedRouteSearchResultEntry>> = MutableStateFlow(persistentListOf())

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentInterface(instance: AppActiveContext, visible: Boolean = true) {
    var routes by listedRoutes.collectAsStateMultiplatform()
    var realVisible by remember { mutableStateOf(visible) }
    val recentRouteKeys by Shared.lastLookupRoutes.collectAsStateMultiplatform()
    var clearingHistory by remember { mutableStateOf(false) }
    var historyEnabled by remember { mutableStateOf(Shared.historyEnabled) }

    LaunchedEffect(visible, recentRouteKeys) {
        if (visible) {
            routes = Registry.getInstance(instance).findRoutes("", false, Shared.RECENT_ROUTE_FILTER).toStopIndexed(instance).asImmutableList()
        }
        realVisible = visible
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0.dp),
        topBar = {
            RouteScreenHeader(
                title = "Recent History",
                onBack = { instance.finish() },
                titleActions = {
                    PlatformSwitch(
                        checked = historyEnabled,
                        onCheckedChange = {
                            Registry.getInstance(instance).setHistoryEnabled(it, instance)
                            historyEnabled = Shared.historyEnabled
                        }
                    )
                }
            ) {
                if (routes.isNotEmpty()) {
                    PlatformButton(
                        modifier = Modifier
                            .padding(end = 3.dp)
                            .size(50F.dp)
                            .clip(CircleShape)
                            .align(Alignment.CenterEnd)
                            .plainTooltip("Clear Recent History"),
                        onClick = { clearingHistory = true },
                        contentPadding = PaddingValues(0.dp),
                        shape = platformLargeShape,
                        colors = ButtonDefaults.textButtonColors(),
                        content = {
                            PlatformIcon(
                                modifier = Modifier.size(23.dp),
                                painter = PlatformIcons.Filled.DeleteForever,
                                tint = Color.Red,
                                contentDescription = "Clear Recent History"
                            )
                        }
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
                    routes = routes,
                    checkSpecialDest = false,
                    listType = RouteListType.RECENT,
                    showEta = false,
                    refreshWhenSizeChange = true,
                    showCircularOrigin = false,
                    recentSort = RecentSortMode.FORCED,
                    proximitySortOrigin = null,
                    showEmptyText = realVisible,
                    visible = realVisible
                )
            }
        }
    )

    if (clearingHistory) {
        DeleteDialog(
            icon = PlatformIcons.Filled.DeleteForever,
            title = "Confirm Clear Recent History".asLocalizedText(),
            text = "This action cannot be undone.".asLocalizedText(),
            onDismissRequest = { clearingHistory = false },
            onConfirmation = {
                clearingHistory = false
                Registry.getInstance(instance).clearLastLookupRoutes(instance)
            }
        )
    }
}

@Composable
internal fun RouteScreenHeader(
    title: String,
    onBack: () -> Unit,
    titleActions: @Composable () -> Unit = {},
    trailingActions: @Composable BoxScope.() -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .platformHorizontalDividerShadow(5.dp)
            .background(platformTopBarColor)
            .applyIf(composePlatform is ComposePlatform.AndroidPlatform) {
                this.statusBarsPadding()
                    .consumeWindowInsets(WindowInsets.statusBars)
                    .consumeWindowInsets(WindowInsets.navigationBars)
            }
            .height(50.dp)
            .padding(horizontal = 5.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .align(Alignment.CenterStart),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            PlatformButton(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape),
                colors = ButtonDefaults.textButtonColors(
                    containerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent
                ),
                contentPadding = PaddingValues(0.dp),
                onClick = onBack
            ) {
                PlatformIcon(
                    modifier = Modifier.size(30.dp),
                    painter = PlatformIcons.AutoMirrored.Filled.ArrowBack,
                    tint = platformLocalContentColor,
                    contentDescription = "Back"
                )
            }
            PlatformText(
                fontSize = 21.sp,
                lineHeight = 1.1F.em,
                text = title
            )
            titleActions()
        }
        trailingActions()
    }
}
