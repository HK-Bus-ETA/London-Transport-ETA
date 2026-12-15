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
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.github.ajalt.colormath.model.RGB
import com.loohp.londontransporteta.appcontext.PlatformType
import com.loohp.londontransporteta.appcontext.compose
import com.loohp.londontransporteta.appcontext.composePlatform
import com.loohp.londontransporteta.appcontext.isDarkMode
import com.loohp.londontransporteta.common.appcontext.AppActiveContext
import com.loohp.londontransporteta.common.appcontext.AppContext
import com.loohp.londontransporteta.common.appcontext.AppIntent
import com.loohp.londontransporteta.common.appcontext.AppIntentFlag
import com.loohp.londontransporteta.common.appcontext.AppScreen
import com.loohp.londontransporteta.common.appcontext.ToastDuration
import com.loohp.londontransporteta.common.objects.ETADisplayMode
import com.loohp.londontransporteta.common.objects.Preferences
import com.loohp.londontransporteta.common.objects.Theme
import com.loohp.londontransporteta.common.objects.WearableConnectionState
import com.loohp.londontransporteta.common.shared.BASE_URL
import com.loohp.londontransporteta.common.shared.LONDON_PRIVACY_POLICY_URL
import com.loohp.londontransporteta.common.shared.Registry
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.common.utils.currentLocalDateTime
import com.loohp.londontransporteta.common.utils.currentTimeMillis
import com.loohp.londontransporteta.common.utils.decodeFromStringReadChannel
import com.loohp.londontransporteta.common.utils.pad
import com.loohp.londontransporteta.common.utils.toLocalDateTime
import com.loohp.londontransporteta.compose.Bolt
import com.loohp.londontransporteta.compose.Computer
import com.loohp.londontransporteta.compose.Dangerous
import com.loohp.londontransporteta.compose.DarkMode
import com.loohp.londontransporteta.compose.DismissRequestType
import com.loohp.londontransporteta.compose.Download
import com.loohp.londontransporteta.compose.Fingerprint
import com.loohp.londontransporteta.compose.FormatBold
import com.loohp.londontransporteta.compose.LightMode
import com.loohp.londontransporteta.compose.Map
import com.loohp.londontransporteta.compose.PhotoLibrary
import com.loohp.londontransporteta.compose.Palette
import com.loohp.londontransporteta.compose.PlatformAlertDialog
import com.loohp.londontransporteta.compose.PlatformIcon
import com.loohp.londontransporteta.compose.PlatformIcons
import com.loohp.londontransporteta.compose.PlatformOutlinedTextField
import com.loohp.londontransporteta.compose.PlatformText
import com.loohp.londontransporteta.compose.Schedule
import com.loohp.londontransporteta.compose.ScrollBarConfig
import com.loohp.londontransporteta.compose.Share
import com.loohp.londontransporteta.compose.Settings
import com.loohp.londontransporteta.compose.Smartphone
import com.loohp.londontransporteta.compose.Tablet
import com.loohp.londontransporteta.compose.TextFields
import com.loohp.londontransporteta.compose.TextRotationNone
import com.loohp.londontransporteta.compose.Timer
import com.loohp.londontransporteta.compose.Update
import com.loohp.londontransporteta.compose.Upload
import com.loohp.londontransporteta.compose.Watch
import com.loohp.londontransporteta.compose.applyIf
import com.loohp.londontransporteta.compose.colorpicker.ClassicColorPicker
import com.loohp.londontransporteta.compose.colorpicker.HsvColor
import com.loohp.londontransporteta.appcontext.common
import com.loohp.londontransporteta.compose.combinedClickable
import com.loohp.londontransporteta.compose.platformShowDownloadAppBottomSheet
import com.loohp.londontransporteta.compose.rememberSpamClickDetector
import com.loohp.londontransporteta.compose.shouldBeTintedForIcons
import com.loohp.londontransporteta.compose.verticalScrollWithScrollbar
import com.loohp.londontransporteta.utils.DrawableResource
import com.loohp.londontransporteta.utils.adjustAlpha
import com.loohp.londontransporteta.utils.asAnnotatedString
import com.loohp.londontransporteta.utils.dp
import com.loohp.londontransporteta.utils.toHexString
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource


fun relaunch(instance: AppActiveContext, skipSplash: Boolean = true) {
    val intent = AppIntent(instance, AppScreen.MAIN)
    intent.addFlags(AppIntentFlag.NEW_TASK, AppIntentFlag.CLEAR_TASK, AppIntentFlag.NO_ANIMATION)
    intent.putExtra("relaunch", AppScreen.SETTINGS.name)
    if (skipSplash) {
        intent.putExtra("skipSplash", true)
    }
    instance.startActivity(intent)
    instance.finishAffinity()
}

expect suspend fun invalidateWatchCache(context: AppContext)

@Composable
expect fun rememberWearableConnected(context: AppContext): State<WearableConnectionState>

@Composable
fun SettingsInterface(instance: AppActiveContext) {
    val haptic = LocalHapticFeedback.current
    val scroll = rememberScrollState()
    val wearableConnection by rememberWearableConnected(instance)
    val testMode by Shared.useExperimentalData.collectAsState()
    val testModeTapDetector = rememberSpamClickDetector(requiredClicks = 10, timeWindowMillis = 5000)

    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .padding(10.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlatformIcon(
                modifier = Modifier.size(26.dp),
                painter = PlatformIcons.Filled.Settings,
                contentDescription = "Settings"
            )
            PlatformText(
                fontSize = 22.sp,
                lineHeight = 1.1F.em,
                text = "Settings"
            )
        }
        HorizontalDivider()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScrollWithScrollbar(
                    state = scroll,
                    flingBehavior = ScrollableDefaults.flingBehavior(),
                    scrollbarConfig = ScrollBarConfig(
                        indicatorThickness = 6.dp
                    )
                )
        ) {
            SettingsRow(
                onClick = {
                    Registry.getInstance(instance).redownloadCatalogue(instance)
                    CoroutineScope(Dispatchers.Main).launch { invalidateWatchCache(instance) }
                    relaunch(instance, skipSplash = false)
                },
                icon = PlatformIcons.Filled.Update,
                text = "Update Route Database".asAnnotatedString(),
                subText = "Last updated: ${Registry.getInstance(instance).getLastUpdatedTime()?.let { instance.formatDateTime(it.toLocalDateTime(), true) } ?: "Never"}".asAnnotatedString()
            )
            SettingsRow(
                onClick = {
                    Registry.getInstance(instance).setTheme(Shared.theme.next, instance)
                    relaunch(instance)
                },
                icon = if (Shared.theme.isDarkMode) PlatformIcons.Filled.DarkMode else PlatformIcons.Outlined.LightMode,
                text = "Theme".asAnnotatedString(),
                subText = when (Shared.theme) {
                    Theme.LIGHT -> "Light Mode".asAnnotatedString()
                    Theme.DARK -> "Dark Mode".asAnnotatedString()
                    Theme.SYSTEM -> "System Default".asAnnotatedString()
                }
            )
            val showingColorPickerState = remember { mutableStateOf(false) }
            var showingColorPicker by showingColorPickerState
            SettingsRow(
                onClick = { showingColorPicker = true },
                icon = PlatformIcons.Filled.Palette,
                text = "Color".asAnnotatedString(),
                subText = if (Shared.color == null) {
                    "Default Color".asAnnotatedString()
                } else {
                    "Custom Color".asAnnotatedString()
                }
            )
            if (showingColorPicker) {
                ThemeColorPicker(instance, showingColorPickerState)
            }
            var etaDisplayMode by remember { mutableStateOf(Shared.etaDisplayMode) }
            SettingsRow(
                onClick = {
                    Registry.getInstance(instance).setEtaDisplayMode(Shared.etaDisplayMode.next, instance)
                    etaDisplayMode = Shared.etaDisplayMode
                },
                icon = when (etaDisplayMode) {
                    ETADisplayMode.COUNTDOWN -> PlatformIcons.Outlined.Timer
                    ETADisplayMode.CLOCK_TIME -> PlatformIcons.Outlined.Schedule
                    ETADisplayMode.CLOCK_TIME_WITH_COUNTDOWN -> PlatformIcons.Outlined.Update
                },
                text = "Clock Time Display Mode".asAnnotatedString(),
                subText = when (etaDisplayMode) {
                    ETADisplayMode.COUNTDOWN -> "Countdown".asAnnotatedString()
                    ETADisplayMode.CLOCK_TIME -> "Clock Time".asAnnotatedString()
                    ETADisplayMode.CLOCK_TIME_WITH_COUNTDOWN -> "Clock Time + Countdown".asAnnotatedString()
                }
            )
            var disableMarquee by remember { mutableStateOf(Shared.disableMarquee) }
            SettingsRow(
                onClick = {
                    Registry.getInstance(instance).setDisableMarquee(!Shared.disableMarquee, instance)
                    disableMarquee = Shared.disableMarquee
                },
                icon = PlatformIcons.Outlined.TextRotationNone,
                text = "Text Marquee Mode".asAnnotatedString(),
                subText = if (disableMarquee) {
                    "Disable Text Marquee".asAnnotatedString()
                } else {
                    "Enable Text Marquee".asAnnotatedString()
                }
            )
            if (!composePlatform.browserEnvironment) {
                val useMetropolitanFont by Shared.useMetropolitanFont.collectAsState()
                SettingsRow(
                    onClick = { Registry.getInstance(instance).setUseMetropolitanFont(!useMetropolitanFont, instance) },
                    icon = PlatformIcons.Outlined.TextFields,
                    text = "App Font".asAnnotatedString(),
                    subText = (if (useMetropolitanFont) "Metropolitan Line" else "System Font").asAnnotatedString()
                )
            }
            var disableBoldDest by remember { mutableStateOf(Shared.disableBoldDest) }
            SettingsRow(
                onClick = {
                    Registry.getInstance(instance).setDisableBoldDest(!Shared.disableBoldDest, instance)
                    disableBoldDest = Shared.disableBoldDest
                },
                icon = PlatformIcons.Outlined.FormatBold,
                text = "Destination Text Format".asAnnotatedString(),
                subText = if (disableBoldDest) {
                    "Disable Bold".asAnnotatedString()
                } else {
                    "Enable Bold".asAnnotatedString()
                }
            )
            var showRouteMap by remember { mutableStateOf(Shared.showRouteMap) }
            SettingsRow(
                onClick = {
                    Registry.getInstance(instance).setShowRouteMap(!Shared.showRouteMap, instance)
                    showRouteMap = Shared.showRouteMap
                },
                icon = PlatformIcons.Outlined.Map,
                text = "Show/Hidden Route Map".asAnnotatedString(),
                subText = if (showRouteMap) {
                    "Showing Route Map".asAnnotatedString()
                } else {
                    "Hidden Route Map".asAnnotatedString()
                }
            )
            var downloadSplash by remember { mutableStateOf(Shared.downloadSplash) }
            SettingsRow(
                onClick = {
                    Registry.getInstance(instance).setDownloadSplash(!Shared.downloadSplash, instance)
                    downloadSplash = Shared.downloadSplash
                },
                icon = PlatformIcons.Outlined.PhotoLibrary,
                text = "Splash Screen".asAnnotatedString(),
                subText = if (downloadSplash) {
                    "Show London Photos".asAnnotatedString()
                } else {
                    "Simple Version".asAnnotatedString()
                }
            )
            var disableNavBarQuickActions by remember { mutableStateOf(Shared.disableNavBarQuickActions) }
            SettingsRow(
                onClick = {
                    Registry.getInstance(instance).setDisableNavBarQuickActions(!Shared.disableNavBarQuickActions, instance)
                    disableNavBarQuickActions = Shared.disableNavBarQuickActions
                },
                icon = if (disableNavBarQuickActions) PlatformIcons.Outlined.Bolt else PlatformIcons.Filled.Bolt,
                text = "Bottom Nav Bar Quick Actions".asAnnotatedString(),
                subText = if (disableNavBarQuickActions) {
                    "Disabled Navigation Bar Quick Actions".asAnnotatedString()
                } else {
                    "Enabled Navigation Bar Quick Actions".asAnnotatedString()
                }
            )
            SettingsRow(
                onClick = {
                    val preferences = Registry.getInstance(instance).exportPreference().toString()
                    val time = currentLocalDateTime().run {
                        "${year.pad(4)}${monthNumber.pad(2)}${dayOfMonth.pad(2)}_${hour.pad(2)}${minute.pad(2)}${second.pad(2)}"
                    }
                    val fileName = "LondonTransportETA_Preferences_${time}.json"
                    instance.compose.writeFileToFileChooser("application/json", fileName, preferences) {
                        instance.showToastText("Export Preferences Success", ToastDuration.LONG)
                    }
                },
                icon = PlatformIcons.Outlined.Upload,
                text = "Export Preferences".asAnnotatedString()
            )
            SettingsRow(
                onClick = {
                    instance.compose.readFileFromFileChooser("application/json") {
                        try {
                            val preferences = Preferences.deserialize(Json.decodeFromStringReadChannel(it)).apply {
                                lastSaved = currentTimeMillis()
                            }
                            Registry.getInstance(instance).syncPreference(instance, preferences, true)
                            relaunch(instance)
                            delay(1000)
                            instance.showToastText("Import Preferences Success", ToastDuration.LONG)
                        } catch (e: Throwable) {
                            e.printStackTrace()
                            instance.showToastText("Import Preferences Failed", ToastDuration.LONG)
                        }
                    }
                },
                icon = PlatformIcons.Outlined.Download,
                text = "Import Preferences".asAnnotatedString(),
            )
            val smartwatchStatus = when (wearableConnection) {
                WearableConnectionState.CONNECTED -> "Connected ✓"
                WearableConnectionState.PAIRED -> "Paired (watch app in the background)"
                else -> null
            }
            SettingsRow(
                onClick = platformShowDownloadAppBottomSheet ?: instance.handleWebpages(BASE_URL, false, haptic.common),
                enabled = smartwatchStatus == null,
                icon = PlatformIcons.Outlined.Watch,
                text = (if (smartwatchStatus == null) "Smart Watch App" else "Smart Watch Sync").asAnnotatedString(),
                subText = (smartwatchStatus ?: when {
                    !composePlatform.mayHaveWatch -> "watchOS / Wear OS"
                    composePlatform.applePlatform -> "Apple Watch"
                    else -> "Wear OS"
                }).asAnnotatedString()
            )
            SettingsRow(
                onClick = { instance.compose.shareUrl(BASE_URL, "London Transport ETA") },
                icon = PlatformIcons.Outlined.Share,
                text = "Share App".asAnnotatedString()
            )
            SettingsRow(
                onClick = instance.handleWebpages(LONDON_PRIVACY_POLICY_URL, false, haptic.common),
                icon = PlatformIcons.Outlined.Fingerprint,
                text = "Privacy Policy".asAnnotatedString()
            )
            SettingsRow(
                onClick = {
                    if (!testMode && testModeTapDetector.onClick { tapsLeft ->
                            if (tapsLeft in 1..5) {
                                instance.showToastText("$tapsLeft more taps to enable test mode", ToastDuration.SHORT)
                            }
                        }) {
                        Registry.getInstance(instance).setUseExperimentalData(true, instance)
                        instance.showToastText("Test mode enabled", ToastDuration.SHORT)
                    }
                },
                icon = when (composePlatform.type) {
                    PlatformType.PHONE -> PlatformIcons.Outlined.Smartphone
                    PlatformType.TABLET -> PlatformIcons.Outlined.Tablet
                    PlatformType.COMPUTER -> PlatformIcons.Outlined.Computer
                },
                text = "App Platform".asAnnotatedString(),
                subText = composePlatform.displayName.asAnnotatedString()
            )
            if (testMode) {
                SettingsRow(
                    onClick = { Registry.getInstance(instance).setUseExperimentalData(false, instance) },
                    icon = PlatformIcons.Filled.Dangerous,
                    text = "Test Mode".asAnnotatedString(),
                    subText = "Tap to disable".asAnnotatedString()
                )
            }
            SettingsRow(
                icon = DrawableResource("icon_circle.png"),
                text = "London Transport ETA v${instance.versionName} (${instance.versionCode})".asAnnotatedString(),
                subText = "@LoohpJames".asAnnotatedString()
            )
        }
    }
}

@Composable
fun SettingsRow(
    onClick: () -> Unit = { /* do nothing */ },
    onLongClick: () -> Unit = { /* do nothing */ },
    enabled: Boolean = true,
    icon: DrawableResource,
    text: AnnotatedString,
    subText: AnnotatedString? = null
) {
    SettingsRow(
        onClick = onClick,
        onLongClick = onLongClick,
        enabled = enabled,
        icon = painterResource(icon),
        text = text,
        subText = subText
    )
}

@Composable
fun SettingsRow(
    onClick: () -> Unit = { /* do nothing */ },
    onLongClick: () -> Unit = { /* do nothing */ },
    enabled: Boolean = true,
    icon: Painter,
    text: AnnotatedString,
    subText: AnnotatedString? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .applyIf(enabled) {
                combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                )
            },
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon.shouldBeTintedForIcons) {
            PlatformIcon(
                modifier = Modifier
                    .padding(horizontal = 15.dp, vertical = 10.dp)
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outline.adjustAlpha(0.5F))
                    .padding(10.dp),
                painter = icon,
                tint = MaterialTheme.colorScheme.outline,
                contentDescription = text.text
            )
        } else {
            Image(
                modifier = Modifier
                    .padding(horizontal = 15.dp, vertical = 10.dp)
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outline.adjustAlpha(0.5F))
                    .padding(10.dp),
                painter = icon,
                contentDescription = text.text
            )
        }
        Column(
            modifier = Modifier.weight(1F),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.Center
        ) {
            PlatformText(
                modifier = Modifier
                    .heightIn(min = 22.5F.sp.dp)
                    .fillMaxWidth(),
                fontSize = 19F.sp,
                lineHeight = 22.5F.sp,
                textAlign = TextAlign.Start,
                text = text
            )
            if (subText != null) {
                PlatformText(
                    modifier = Modifier
                        .heightIn(min = 17.5F.sp.dp)
                        .fillMaxWidth(),
                    fontSize = 14F.sp,
                    lineHeight = 17.5F.sp,
                    textAlign = TextAlign.Start,
                    text = subText
                )
            }
        }
    }
    HorizontalDivider()
}

@Composable
fun ThemeColorPicker(instance: AppActiveContext, showingState: MutableState<Boolean>) {
    var showing by showingState
    val colorState = rememberSaveable(stateSaver = HsvColor.Saver) { mutableStateOf(HsvColor.from(Shared.color?.let { Color(it) }?: Color.Red)) }
    var color by colorState
    var hexInput by remember { mutableStateOf(TextFieldValue(text = color.toColor().toHexString())) }
    var error by remember { mutableStateOf(false) }

    LaunchedEffect (hexInput) {
        val hex = hexInput.text
        if (hex.matches("#[0-9A-F]{6}".toRegex())) {
            color = HsvColor.from(Color(RGB(hex = hexInput.text).toRGBInt().argb.toLong()))
            error = false
        } else {
            error = true
        }
    }
    LaunchedEffect (color) {
        hexInput = hexInput.copy(text = color.toColor().toHexString())
    }

    PlatformAlertDialog(
        icon = {
            PlatformIcon(
                painter = PlatformIcons.Filled.Palette,
                contentDescription = "Pick Color"
            )
        },
        title = {
            PlatformText(text = "Pick Color", textAlign = TextAlign.Center)
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ClassicColorPicker(
                    modifier = Modifier
                        .weight(1F, fill = false)
                        .layout { measurable, constraints ->
                            val adjusted = constraints.copy(maxHeight = constraints.maxWidth.coerceAtMost(constraints.maxHeight))
                            val placeable = measurable.measure(adjusted)
                            layout(placeable.width, placeable.height) {
                                placeable.placeRelative(0, 0)
                            }
                        },
                    colorPickerValueState = colorState,
                    showAlphaBar = false
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .requiredSize(50.dp)
                            .clip(CircleShape)
                            .background(color.toColor())
                            .border(0.5F.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    )
                    PlatformOutlinedTextField(
                        modifier = Modifier,
                        value = hexInput,
                        singleLine = true,
                        isError = error,
                        onValueChange = { hexInput = it.copy(text = it.text.uppercase()) }
                    )
                }
            }
        },
        dismissButton = {
            PlatformText(
                textAlign = TextAlign.Center,
                lineHeight = 1.1F.em,
                text = "App Default"
            )
        },
        onDismissRequest = { when (it) {
            DismissRequestType.BUTTON -> {
                Shared.color = null
                Registry.getInstance(instance).setColor(Shared.color, instance)
                showing = false
                relaunch(instance)
            }
            DismissRequestType.CLICK_OUTSIDE -> {
                showing = false
            }
        } },
        iosCloseButton = true,
        confirmButton = {
            PlatformText(
                text = "Confirm"
            )
        },
        onConfirm = {
            Shared.color = color.toColor().toArgb().toLong()
            Registry.getInstance(instance).setColor(Shared.color, instance)
            showing = false
            relaunch(instance)
        }
    )
}