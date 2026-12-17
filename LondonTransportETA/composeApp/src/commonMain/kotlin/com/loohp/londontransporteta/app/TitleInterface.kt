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

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.NavigationBarItemColors
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.loohp.londontransporteta.appcontext.AppScreenGroup
import com.loohp.londontransporteta.appcontext.ComposePlatform
import com.loohp.londontransporteta.appcontext.HistoryStack
import com.loohp.londontransporteta.appcontext.compose
import com.loohp.londontransporteta.appcontext.composePlatform
import com.loohp.londontransporteta.appcontext.isTopOfStack
import com.loohp.londontransporteta.appcontext.screenGroup
import com.loohp.londontransporteta.common.appcontext.AppActiveContext
import com.loohp.londontransporteta.common.appcontext.AppIntent
import com.loohp.londontransporteta.common.appcontext.AppIntentFlag
import com.loohp.londontransporteta.common.appcontext.AppScreen
import com.loohp.londontransporteta.common.objects.RecentSortMode
import com.loohp.londontransporteta.common.objects.RouteListType
import com.loohp.londontransporteta.common.objects.RouteSearchResultEntry
import com.loohp.londontransporteta.common.objects.toStopIndexed
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.common.shared.Splash
import com.loohp.londontransporteta.common.utils.IO
import com.loohp.londontransporteta.common.utils.Immutable
import com.loohp.londontransporteta.common.utils.asImmutableList
import com.loohp.londontransporteta.compose.AdaptiveNavBar
import com.loohp.londontransporteta.compose.AdaptiveNavBarItem
import com.loohp.londontransporteta.compose.AutoResizeText
import com.loohp.londontransporteta.compose.FontSizeRange
import com.loohp.londontransporteta.compose.IconPainterLayer
import com.loohp.londontransporteta.compose.MutableSignalState
import com.loohp.londontransporteta.compose.NearMe
import com.loohp.londontransporteta.compose.PlatformIcon
import com.loohp.londontransporteta.compose.PlatformIcons
import com.loohp.londontransporteta.compose.PlatformModalBottomSheet
import com.loohp.londontransporteta.compose.PlatformText
import com.loohp.londontransporteta.compose.Search
import com.loohp.londontransporteta.compose.Settings
import com.loohp.londontransporteta.compose.Star
import com.loohp.londontransporteta.compose.StarOutline
import com.loohp.londontransporteta.compose.applyIf
import com.loohp.londontransporteta.compose.animateScrollToPageClearingFocus
import com.loohp.londontransporteta.compose.collectAsStateMultiplatform
import com.loohp.londontransporteta.compose.mutableSignalStateOf
import com.loohp.londontransporteta.compose.platformPrimaryContainerColor
import com.loohp.londontransporteta.compose.platformSurfaceContainerColor
import com.loohp.londontransporteta.compose.platformTopBarColor
import com.loohp.londontransporteta.compose.rememberAutoResizeTextState
import com.loohp.londontransporteta.compose.rememberPlatformModalBottomSheetState
import com.loohp.londontransporteta.utils.adjustAlpha
import com.loohp.londontransporteta.utils.checkNotificationPermission
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import londontransporteta.composeapp.generated.resources.Res
import londontransporteta.composeapp.generated.resources.london_rail_roundel
import org.jetbrains.compose.resources.painterResource


@Immutable
data class TitleTabItem(
    val title: String,
    val unselectedIconLayers: List<IconPainterLayer>,
    val selectedIconLayers: List<IconPainterLayer>,
    val unselectedColors: @Composable () -> NavigationBarItemColors? = { null },
    val selectedColors: @Composable () -> NavigationBarItemColors? = { null },
    val appScreens: Set<AppScreen>,
    val alreadyOnPageClickAction: (AppActiveContext.(MutableSignalState) -> Unit)? = null
) {

    constructor(
        title: String,
        unselectedIcon: @Composable () -> Painter,
        selectedIcon: @Composable () -> Painter,
        unselectedColors: @Composable () -> NavigationBarItemColors? = { null },
        selectedColors: @Composable () -> NavigationBarItemColors? = { null },
        appScreens: Set<AppScreen>,
        alreadyOnPageClickAction: (AppActiveContext.(MutableSignalState) -> Unit)? = null
    ): this(
        title = title,
        unselectedIconLayers = listOf(IconPainterLayer(unselectedIcon)),
        selectedIconLayers = listOf(IconPainterLayer(selectedIcon)),
        unselectedColors = unselectedColors,
        selectedColors = selectedColors,
        appScreens = appScreens,
        alreadyOnPageClickAction = alreadyOnPageClickAction
    )

    fun iconLayers(selected: Boolean): List<IconPainterLayer> {
        return if (selected) selectedIconLayers else unselectedIconLayers
    }

    fun colors(selected: Boolean): @Composable () -> NavigationBarItemColors? {
        return if (selected) selectedColors else unselectedColors
    }

}

val titleTabItems = listOf(
    TitleTabItem(
        title = "Nearby",
        unselectedIcon = { PlatformIcons.Outlined.NearMe },
        selectedIcon = { PlatformIcons.Filled.NearMe },
        appScreens = setOf(AppScreen.NEARBY, AppScreen.TITLE)
    ),
    TitleTabItem(
        title = "Favourites",
        unselectedIcon = { PlatformIcons.Outlined.StarOutline },
        selectedIcon = { PlatformIcons.Filled.Star },
        appScreens = setOf(AppScreen.FAV, AppScreen.FAV_ROUTE_LIST_VIEW),
        alreadyOnPageClickAction = { it.notifySignal() }
    ),
    TitleTabItem(
        title = "Search",
        unselectedIcon = { PlatformIcons.Outlined.Search },
        selectedIcon = { PlatformIcons.Filled.Search },
        appScreens = setOf(AppScreen.SEARCH, AppScreen.LIST_ROUTES),
        alreadyOnPageClickAction = { startActivity(AppIntent(this, AppScreen.RECENT)) }
    ),
    TitleTabItem(
        title = "Rail map",
        unselectedIcon = { painterResource(Res.drawable.london_rail_roundel) },
        selectedIcon = { painterResource(Res.drawable.london_rail_roundel) },
        selectedColors = { NavigationBarItemDefaults.colors(selectedIconColor = Color(0xFF000F9F)) },
        appScreens = setOf(AppScreen.RAIL_MAP),
        alreadyOnPageClickAction = { it.notifySignal() }
    ),
    TitleTabItem(
        title = "Settings",
        unselectedIcon = { PlatformIcons.Outlined.Settings },
        selectedIcon = { PlatformIcons.Filled.Settings },
        appScreens = setOf(AppScreen.SETTINGS)
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TitleInterface(instance: AppActiveContext) {
    val pagerState = rememberPagerState(
        initialPage = titleTabItems.indexOfFirst { it.appScreens.contains(instance.compose.screen) }.takeIf { it >= 0 }?: 0,
        pageCount = { titleTabItems.size }
    )
    val historyStack by HistoryStack.historyStack.collectAsStateMultiplatform()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val quickActionSignals = remember { titleTabItems.map { mutableSignalStateOf() } }
    val frontGroup by remember { derivedStateOf { historyStack.last().screenGroup == AppScreenGroup.TITLE } }

    val routes by remember(instance) { derivedStateOf { instance.compose.data["result"] as? List<*> } }
    var showBottomRouteSheet by rememberSaveable { mutableStateOf(false) }

    instance.compose.setStatusNavBarColor(
        status = platformPrimaryContainerColor,
        nav = platformSurfaceContainerColor
    )

    LaunchedEffect (routes, instance) {
        if (instance.compose.screen == AppScreen.LIST_ROUTES && routes?.let { it.size > 1 && it.any { r -> r is RouteSearchResultEntry } } == true) {
            showBottomRouteSheet = true
        }
    }
    LaunchedEffect (instance) {
        titleTabItems.indexOfFirst {
            it.appScreens.contains(instance.compose.screen)
        }.takeIf {
            it >= 0
        }?.let {
            if (instance.compose.flags.contains(AppIntentFlag.NO_ANIMATION)) {
                focusManager.clearFocus(force = true)
                pagerState.scrollToPage(it)
            } else {
                pagerState.animateScrollToPageClearingFocus(it, focusManager)
            }
        }
    }
    LaunchedEffect (pagerState.currentPage, pagerState.isScrollInProgress) {
        if (!pagerState.isScrollInProgress && instance.isTopOfStack()) {
            instance.compose.switchActivity(AppIntent(instance, titleTabItems[pagerState.currentPage].appScreens.first()))
        }
    }
    LaunchedEffect (Unit) {
        if (Shared.downloadSplash) {
            CoroutineScope(Dispatchers.IO).launch {
                Splash.downloadMissingImages(instance)
            }
        }
    }
    LaunchedEffect (Unit) {
        checkNotificationPermission(instance, true) { /* do nothing */ }
    }

    val autoFontSizeState = rememberAutoResizeTextState(
        fontSizeRange = FontSizeRange(min = 9F.sp, max = 17F.sp),
        preferSingleLine = true
    )
    AdaptiveNavBar(
        itemCount = titleTabItems.size,
        items = { index ->
            val item = titleTabItems[index]
            val selected = index == pagerState.currentPage
            AdaptiveNavBarItem(
                selected = selected,
                onClick = {
                    scope.launch {
                        if (selected && !Shared.disableNavBarQuickActions) {
                            item.alreadyOnPageClickAction?.invoke(instance, quickActionSignals[index])
                        } else {
                            pagerState.animateScrollToPageClearingFocus(index, focusManager)
                        }
                    }
                },
                label = {
                    AutoResizeText(
                        autoResizeTextState = autoFontSizeState,
                        lineHeight = 1.1F.em,
                        textAlign = TextAlign.Center,
                        text = item.title
                    )
                },
                icon = {
                    val scale by animateFloatAsState(
                        targetValue = if (selected) 1.1F else 1F,
                        animationSpec = tween(200, easing = LinearEasing)
                    )
                    Box {
                        for ((icon, overrideColor, modifier) in item.iconLayers(selected)) {
                            PlatformIcon(
                                modifier = Modifier
                                    .size(22.dp)
                                    .scale(scale)
                                    .run(modifier),
                                painter = icon.invoke(),
                                tint = overrideColor,
                                contentDescription = item.title
                            )
                        }
                    }
                },
                colors = item.colors(selected).invoke()
            )
        },
        content = {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                TemporaryPinInterface(
                    instance = instance,
                    emptyBackgroundColor = if (pagerState.currentPage == 0) platformTopBarColor else platformTopBarColor.adjustAlpha(0F)
                )
                HorizontalPager(
                    modifier = Modifier
                        .fillMaxSize()
                        .applyIf(composePlatform is ComposePlatform.AndroidPlatform) {
                            consumeWindowInsets(WindowInsets.navigationBars)
                        },
                    state = pagerState,
                    userScrollEnabled = AppScreen.RAIL_MAP !in titleTabItems[pagerState.currentPage].appScreens
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        val tab = titleTabItems[it]
                        val isOnPage = frontGroup && pagerState.currentPage == it && instance.compose.screen in tab.appScreens
                        when (tab.appScreens.first()) {
                            AppScreen.NEARBY -> NearbyInterface(instance, isOnPage)
                            AppScreen.FAV -> FavouriteInterface(instance, isOnPage, quickActionSignals[it].signal)
                            AppScreen.SEARCH -> SearchInterface(instance, isOnPage, pagerState.isScrollInProgress)
                            AppScreen.RAIL_MAP -> LondonRailMapInterface(instance, isOnPage, quickActionSignals[it].signal)
                            AppScreen.SETTINGS -> SettingsInterface(instance)
                            else -> PlatformText(tab.title)
                        }
                    }
                }
            }
        }
    )
    if (showBottomRouteSheet) {
        val sheetState = rememberPlatformModalBottomSheetState()
        PlatformModalBottomSheet(
            onDismissRequest = { showBottomRouteSheet = false },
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
                                text = "Routes",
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
                        @Suppress("UNCHECKED_CAST")
                        ListRoutesInterface(
                            instance = instance,
                            routes = (routes as List<RouteSearchResultEntry>).toStopIndexed(instance).asImmutableList(),
                            checkSpecialDest = false,
                            listType = RouteListType.NORMAL,
                            showEta = false,
                            refreshWhenSizeChange = true,
                            showCircularOrigin = true,
                            recentSort = RecentSortMode.DISABLED,
                            proximitySortOrigin = null
                        )
                    }
                }
            )
        }
    }
}
