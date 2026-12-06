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

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.loohp.londontransporteta.appcontext.ComposePlatform
import com.loohp.londontransporteta.appcontext.compose
import com.loohp.londontransporteta.appcontext.composePlatform
import com.loohp.londontransporteta.appcontext.isDarkMode
import com.loohp.londontransporteta.common.appcontext.AppActiveContext
import com.loohp.londontransporteta.common.appcontext.AppIntent
import com.loohp.londontransporteta.common.appcontext.AppScreen
import com.loohp.londontransporteta.common.objects.LocalizedText
import com.loohp.londontransporteta.common.objects.Coordinates
import com.loohp.londontransporteta.common.objects.Operator
import com.loohp.londontransporteta.common.objects.RecentSortMode
import com.loohp.londontransporteta.common.objects.RouteListType
import com.loohp.londontransporteta.common.objects.StopIndexedRouteSearchResultEntry
import com.loohp.londontransporteta.common.objects.asLocalizedText
import com.loohp.londontransporteta.common.objects.getDisplayName
import com.loohp.londontransporteta.common.objects.toStopIndexed
import com.loohp.londontransporteta.common.shared.Registry
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.common.shared.getPossibleNextChar
import com.loohp.londontransporteta.common.utils.IO
import com.loohp.londontransporteta.common.utils.ImmutableState
import com.loohp.londontransporteta.common.utils.asImmutableList
import com.loohp.londontransporteta.common.utils.asImmutableState
import com.loohp.londontransporteta.compose.AdaptiveTopBottomLayout
import com.loohp.londontransporteta.compose.AdaptiveTopBottomMode
import com.loohp.londontransporteta.compose.AutoResizeText
import com.loohp.londontransporteta.compose.Backspace
import com.loohp.londontransporteta.compose.Delete
import com.loohp.londontransporteta.compose.FontSizeRange
import com.loohp.londontransporteta.compose.History
import com.loohp.londontransporteta.compose.PlatformButton
import com.loohp.londontransporteta.compose.PlatformFloatingActionButton
import com.loohp.londontransporteta.compose.PlatformIcon
import com.loohp.londontransporteta.compose.PlatformIcons
import com.loohp.londontransporteta.compose.PlatformText
import com.loohp.londontransporteta.compose.ScrollBarConfig
import com.loohp.londontransporteta.compose.applyIf
import com.loohp.londontransporteta.compose.collectAsStateMultiplatform
import com.loohp.londontransporteta.compose.currentLocalWindowSize
import com.loohp.londontransporteta.compose.isNarrow
import com.loohp.londontransporteta.compose.plainTooltip
import com.loohp.londontransporteta.compose.platformBackgroundColor
import com.loohp.londontransporteta.compose.platformExtraLargeShape
import com.loohp.londontransporteta.compose.platformHorizontalDividerShadow
import com.loohp.londontransporteta.compose.platformLargeShape
import com.loohp.londontransporteta.compose.platformLocalContentColor
import com.loohp.londontransporteta.compose.rememberAutoResizeTextState
import com.loohp.londontransporteta.compose.verticalScrollWithScrollbar
import com.loohp.londontransporteta.utils.DrawableResource
import com.loohp.londontransporteta.utils.adjustAlpha
import com.loohp.londontransporteta.utils.checkNotificationPermission
import com.loohp.londontransporteta.utils.equivalentDp
import com.loohp.londontransporteta.utils.keyChar
import com.loohp.londontransporteta.utils.pixelsToDp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import kotlin.math.min


@Immutable
data class RouteKeyboardState(
    val text: String,
    val nextCharResult: Registry.PossibleNextCharResult,
    val categories: Set<OperatorCategory>,
    val routes: ImmutableList<StopIndexedRouteSearchResultEntry>
)

enum class OperatorCategory(
    val operators: Set<Operator>,
    val displayName: (String) -> String
) {
    BUS(
        operators = setOf(Operator.BUSES, Operator.RAIL_REPLACEMENT_BUS),
        displayName = { "Bus" }
    ),
    RAIL(
        operators = emptySet(),
        displayName = { "Rail" }
    ),
    TRAM(
        operators = emptySet(),
        displayName = { "Tram" }
    );

    fun matches(operator: Operator): Boolean = when (this) {
        RAIL -> Shared.matchesLondonRailSearch(operator)
        TRAM -> operator == Operator.TRAM
        else -> operator in operators
    }
}

private val searchCategories = setOf(OperatorCategory.BUS, OperatorCategory.RAIL, OperatorCategory.TRAM)

fun Set<OperatorCategory>.contains(operator: Operator): Boolean {
    return any { it.matches(operator) }
}

fun Set<OperatorCategory>.containsAll(operators: Collection<Operator>): Boolean {
    return operators.all { contains(it) }
}

fun Set<OperatorCategory>.toggle(operatorCategory: OperatorCategory): Set<OperatorCategory> {
    return if (containsAll(searchCategories)) {
        setOf(operatorCategory)
    } else {
        val copy = toMutableSet()
        if (!copy.remove(operatorCategory)) {
            copy.add(operatorCategory)
        }
        copy.ifEmpty { searchCategories }
    }
}

private val searchState: MutableStateFlow<RouteKeyboardState> = MutableStateFlow(RouteKeyboardState("", Registry.PossibleNextCharResult(emptySet(), false), searchCategories, persistentListOf()))

private suspend fun updateSearchState(text: String = searchState.value.text, categories: Set<OperatorCategory> = searchState.value.categories, resultProvider: (suspend (String, Set<OperatorCategory>) -> List<StopIndexedRouteSearchResultEntry>)? = null) {
    val result = resultProvider?.invoke(text, categories)?: searchState.value.routes
    val possibleNextChar = result.getPossibleNextChar(text)
    searchState.value = RouteKeyboardState(text, possibleNextChar, categories, result.asImmutableList())
}

private val floatingKeyboardState: MutableStateFlow<Offset> = MutableStateFlow(Offset.Zero)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchInterface(instance: AppActiveContext, visible: Boolean, isChangingPage: Boolean) {
    val scope = rememberCoroutineScope()

    val listType = instance.compose.data["listType"] as? RouteListType ?: RouteListType.NORMAL
    val showEta = instance.compose.data["showEta"] as? Boolean?: false
    val showCircularOrigin = instance.compose.data["showCircularOrigin"] as? Boolean?: true
    val recentSort = instance.compose.data["recentSort"] as? RecentSortMode ?: RecentSortMode.DISABLED
    val proximitySortOrigin = instance.compose.data["proximitySortOrigin"] as? Coordinates

    var showEmptyText by rememberSaveable { mutableStateOf(false) }
    var language by rememberSaveable { mutableStateOf(Shared.language) }
    val state by searchState.collectAsStateMultiplatform()
    val keyPressFocus = remember { FocusRequester() }
    val window = currentLocalWindowSize
    var size by remember { mutableStateOf(window) }
    var sizeInit by remember { mutableStateOf(false) }

    val keyboardOffsetState = floatingKeyboardState.collectAsStateMultiplatform()
    var keyboardHidden by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect (visible, state.categories) {
        if (visible) {
            updateSearchState { t, c -> Registry.getInstance(instance).findRoutes(t, false) { r -> c.containsAll(r.co) }.toStopIndexed(instance) }
            keyPressFocus.requestFocus()
        }
        language = Shared.language
    }
    LaunchedEffect (state) {
        if (visible) {
            keyPressFocus.requestFocus()
        }
    }
    LaunchedEffect (state) {
        showEmptyText = state.text.isNotEmpty() || state.categories != searchCategories
    }
    LaunchedEffect (visible) {
        if (visible) {
            keyPressFocus.requestFocus()
        }
    }
    LaunchedEffect (Unit) {
        checkNotificationPermission(instance, true) { /* do nothing */ }
    }

    AdaptiveTopBottomLayout(
        modifier = Modifier.onSizeChanged {
            size = it
            if (!sizeInit) {
                sizeInit = true
            }
        },
        context = instance,
        mode = AdaptiveTopBottomMode.BottomToFloating(
            alignment = Alignment.BottomStart,
            aspectRatio = 4F / 3F,
            offsetState = keyboardOffsetState
        ),
        animateSize = sizeInit && visible,
        bottomSize = {
            if (keyboardHidden || (!visible && !isChangingPage)) {
                0.dp
            } else if (it.isNarrow) {
                (size.height / 11F * 4F).pixelsToDp(instance).dp.coerceIn(178.dp, 248.dp)
            } else {
                min(412F, (size.width / 2F).pixelsToDp(instance)).dp
            }
        },
        top = {  _ ->
            Column {
                Column(
                    modifier = Modifier
                        .zIndex(1F)
                        .platformHorizontalDividerShadow(5.dp)
                        .background(platformBackgroundColor)
                        .padding(top = 10.dp, start = 10.dp, end = 10.dp, bottom = 5.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box {
                        PlatformButton(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(65.dp)
                                .plainTooltip("Toggle Keyboard"),
                            colors = ButtonDefaults.filledTonalButtonColors(),
                            shape = platformExtraLargeShape,
                            onClick = {
                                keyboardHidden = !keyboardHidden
                                keyPressFocus.requestFocus()
                            }
                        ) {
                            PlatformText(
                                modifier = Modifier
                                    .onKeyEvent {
                                        if (it.type == KeyEventType.KeyDown) {
                                            val key = it.key
                                            return@onKeyEvent when {
                                                key == Key.Backspace || (key == Key.Back && composePlatform.isMobileAppRunningOnDesktop && composePlatform.applePlatform) -> {
                                                    CoroutineScope(Dispatchers.IO).launch {
                                                        handleInput(instance, '<')
                                                    }
                                                    true
                                                }
                                                key == Key.Delete -> {
                                                    CoroutineScope(Dispatchers.IO).launch {
                                                        handleInput(instance, '-')
                                                    }
                                                    true
                                                }
                                                key.keyChar?.let { c -> state.nextCharResult.characters.contains(c) } == true -> {
                                                    CoroutineScope(Dispatchers.IO).launch {
                                                        handleInput(instance, key.keyChar!!)
                                                    }
                                                    true
                                                }
                                                else -> false
                                            }
                                        }
                                        false
                                    }
                                    .focusRequester(keyPressFocus)
                                    .focusable(),
                                textAlign = TextAlign.Center,
                                fontSize = 30.sp,
                                maxLines = 1,
                                text = state.text.takeUnless { it.isEmpty() }?: "Input Route"
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.height(40.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        val autoFontSizeState = rememberAutoResizeTextState(fontSizeRange = FontSizeRange(max = 17F.sp))
                        for (category in searchCategories) {
                            val isSelected = category in state.categories
                            PlatformButton(
                                onClick = {
                                    CoroutineScope(Dispatchers.IO).launch {
                                        updateSearchState(categories = state.categories.toggle(category))
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight(1F)
                                    .semantics { selected = isSelected },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = ButtonDefaults.filledTonalButtonColors().containerColor
                                        .adjustAlpha(if (isSelected) 1F else 0.2F)
                                ),
                                shape = platformLargeShape,
                                contentPadding = PaddingValues(0.dp),
                                content = {
                                    AutoResizeText(
                                        autoResizeTextState = autoFontSizeState,
                                        lineHeight = 1.1F.em,
                                        maxLines = 1,
                                        text = category.displayName.invoke(language)
                                    )
                                }
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .applyIf(composePlatform is ComposePlatform.AndroidPlatform) {
                            consumeWindowInsets(WindowInsets.navigationBars)
                        },
                ) {
                    ListRoutesInterface(
                        instance = instance,
                        routes = state.routes,
                        checkSpecialDest = false,
                        listType = listType,
                        showEta = showEta,
                        refreshWhenSizeChange = true,
                        showCircularOrigin = showCircularOrigin,
                        recentSort = recentSort,
                        proximitySortOrigin = proximitySortOrigin,
                        showEmptyText = showEmptyText,
                        visible = visible,
                        maintainScrollPosition = false,
                        replacementBusesLast = OperatorCategory.RAIL in state.categories && OperatorCategory.BUS !in state.categories
                    )
                    PlatformFloatingActionButton(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                            .plainTooltip("Recent Searches"),
                        onClick = {
                            instance.startActivity(AppIntent(instance, AppScreen.RECENT))
                        },
                    ) {
                        Image(
                            modifier = Modifier.size(27.dp),
                            painter = PlatformIcons.Outlined.History,
                            contentDescription = "Recent Searches",
                            colorFilter = ColorFilter.tint(LocalContentColor.current)
                        )
                    }
                }
            }
        },
        bottom = { _ ->
            val spacing = 8.dp
            val onClick: () -> Unit = { scope.launch { keyPressFocus.requestFocus() } }
            var keyHeight by remember { mutableIntStateOf(0) }
            Spacer(
                modifier = Modifier
                    .matchParentSize()
                    .pointerHoverIcon(PointerIcon.Default)
            )
            Column(
                modifier = Modifier
                    .platformHorizontalDividerShadow(5.dp)
                    .fillMaxSize()
                    .background(if (Shared.theme.isDarkMode) Color(0xff111111) else Color(0xFFEAEAEA))
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier.weight(1F),
                    horizontalArrangement = Arrangement.spacedBy(spacing)
                ) {
                    Column(
                        modifier = Modifier.weight(1F),
                        verticalArrangement = Arrangement.spacedBy(spacing)
                    ) {
                        Box(modifier = Modifier.weight(1F).onSizeChanged { keyHeight = it.height }) { KeyboardButton(instance, '1', onClick) }
                        Box(modifier = Modifier.weight(1F)) { KeyboardButton(instance, '4', onClick) }
                        Box(modifier = Modifier.weight(1F)) { KeyboardButton(instance, '7', onClick) }
                        Box(modifier = Modifier.weight(1F)) { KeyboardButton(instance, '-', Color.Red, persistentListOf(PlatformIcons.Outlined.Delete.asImmutableState()), onClick) }
                    }
                    Column(
                        modifier = Modifier.weight(1F),
                        verticalArrangement = Arrangement.spacedBy(spacing)
                    ) {
                        Box(modifier = Modifier.weight(1F)) { KeyboardButton(instance, '2', onClick) }
                        Box(modifier = Modifier.weight(1F)) { KeyboardButton(instance, '5', onClick) }
                        Box(modifier = Modifier.weight(1F)) { KeyboardButton(instance, '8', onClick) }
                        Box(modifier = Modifier.weight(1F)) { KeyboardButton(instance, '0', onClick) }
                    }
                    Column(
                        modifier = Modifier.weight(1F),
                        verticalArrangement = Arrangement.spacedBy(spacing)
                    ) {
                        Box(modifier = Modifier.weight(1F)) { KeyboardButton(instance, '3', onClick) }
                        Box(modifier = Modifier.weight(1F)) { KeyboardButton(instance, '6', onClick) }
                        Box(modifier = Modifier.weight(1F)) { KeyboardButton(instance, '9', onClick) }
                        Box(modifier = Modifier.weight(1F)) { KeyboardButton(instance, '<', Color.Red, persistentListOf(PlatformIcons.AutoMirrored.Outlined.Backspace.asImmutableState()), onClick) }
                    }
                    Box (
                        modifier = Modifier.weight(1.2F),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        val scroll = rememberScrollState()
                        val possibleValues by remember { derivedStateOf { state.nextCharResult.characters } }

                        Column (
                            modifier = Modifier
                                .verticalScrollWithScrollbar(
                                    state = scroll,
                                    flingBehavior = ScrollableDefaults.flingBehavior(),
                                    scrollbarConfig = ScrollBarConfig(
                                        indicatorThickness = 4.dp
                                    )
                                )
                                .padding(horizontal = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(spacing - 3.dp)
                        ) {
                            for (alphabet in 'A'..'Z') {
                                if (possibleValues.contains(alphabet)) {
                                    Box(modifier = Modifier.heightIn(max = keyHeight.equivalentDp * 0.95F)) {
                                        KeyboardButton(instance, alphabet, onClick)
                                    }
                                }
                            }
                            if (possibleValues.contains('*')) {
                                Box(modifier = Modifier.heightIn(max = keyHeight.equivalentDp * 0.95F)) {
                                    KeyboardButton(instance, '*', onClick)
                                }
                            }
                        }
                    }
                }
            }
        }
    )
}

fun handleInput(instance: AppActiveContext, input: Char) {
    val originalText = searchState.value.text
    val categories = searchState.value.categories
    val (newText, newCategories) = if (input == '<') {
        if (originalText.isNotEmpty()) {
            originalText.dropLast(1)
        } else {
            originalText
        } to categories
    } else if (input == '-') {
        if (originalText.isEmpty()) {
            "" to searchCategories
        } else {
            "" to categories
        }
    } else {
        (originalText + input) to categories
    }
    val result = Registry.getInstance(instance).findRoutes(newText, false) { r -> newCategories.containsAll(r.co) }.toStopIndexed(instance)
    val possibleNextChar = result.getPossibleNextChar(newText)
    searchState.value = RouteKeyboardState(newText, possibleNextChar, newCategories, result.asImmutableList())
}

@Composable
fun KeyboardButton(instance: AppActiveContext, content: Char, onClick: () -> Unit = { /* do nothing */ }) {
    KeyboardButton(instance, content, Color.Unspecified, persistentListOf(), onClick)
}

@Composable
fun KeyboardButton(instance: AppActiveContext, content: Char, color: Color, icons: ImmutableList<ImmutableState<Any>>, onClick: () -> Unit = { /* do nothing */ }) {
    val state by searchState.collectAsStateMultiplatform()
    val icon = if (icons.isEmpty()) null else icons[0].value
    val enabled = when (content) {
        '<', '-' -> true
        else -> state.nextCharResult.characters.contains(content)
    }
    val actualColor = color.takeOrElse { platformLocalContentColor }.adjustAlpha(if (enabled) 1F else 0.25F)

    PlatformButton(
        onClick = {
            CoroutineScope(Dispatchers.IO).launch {
                handleInput(instance, content)
                onClick.invoke()
            }
        },
        modifier = Modifier
            .applyIf(content.isLetter() || content == '!') { heightIn(max = 47.5F.dp) }
            .fillMaxSize(),
        enabled = enabled,
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = if (Shared.theme.isDarkMode) Color.DarkGray else Color.White),
        shape = MaterialTheme.shapes.medium,
        contentPadding = PaddingValues(0.dp),
        content = {
            when (icon) {
                null -> {
                    PlatformText(
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        fontSize = 26.sp,
                        color = actualColor,
                        text = content.toString()
                    )
                }
                is Painter -> {
                    PlatformIcon(
                        modifier = Modifier.requiredSize(26.dp),
                        painter = icon,
                        contentDescription = content.description()[Shared.language],
                        tint = actualColor,
                    )
                }
                is String -> {
                    Image(
                        modifier = Modifier.requiredSize(26.dp),
                        painter = painterResource(DrawableResource(icon)),
                        contentDescription = content.description()[Shared.language]
                    )
                }
            }
        }
    )
}

private fun Char.description(isLookupButton: Boolean = false): LocalizedText {
    return when (this) {
        '!' -> "Rail".asLocalizedText()
        '~' -> "Tram".asLocalizedText()
        '<' -> {
            if (isLookupButton) {
                "Recent Searches".asLocalizedText()
            } else {
                "Backspace".asLocalizedText()
            }
        }
        '-' -> "Delete".asLocalizedText()
        '/' -> "Done".asLocalizedText()
        else -> toString().asLocalizedText()
    }
}