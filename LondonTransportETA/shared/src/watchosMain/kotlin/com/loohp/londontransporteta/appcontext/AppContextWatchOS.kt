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

package com.loohp.londontransporteta.appcontext

import com.loohp.londontransporteta.common.appcontext.AppActiveContext
import com.loohp.londontransporteta.common.appcontext.AppBundle
import com.loohp.londontransporteta.common.appcontext.AppContext
import com.loohp.londontransporteta.common.appcontext.AppIntent
import com.loohp.londontransporteta.common.appcontext.AppIntentFlag
import com.loohp.londontransporteta.common.appcontext.AppIntentResult
import com.loohp.londontransporteta.common.appcontext.AppScreen
import com.loohp.londontransporteta.common.appcontext.AppShortcutIcon
import com.loohp.londontransporteta.common.appcontext.FormFactor
import com.loohp.londontransporteta.common.appcontext.HapticFeedback
import com.loohp.londontransporteta.common.appcontext.HapticFeedbackType
import com.loohp.londontransporteta.common.appcontext.ToastDuration
import com.loohp.londontransporteta.common.appcontext.withGlobalWritingFilesCounter
import com.loohp.londontransporteta.common.external.extractShareLink
import com.loohp.londontransporteta.common.external.shareLaunch
import com.loohp.londontransporteta.common.objects.AppAlert
import com.loohp.londontransporteta.common.objects.takeFirstValidAtOrNull
import com.loohp.londontransporteta.common.objects.LocalizedText
import com.loohp.londontransporteta.common.objects.Coordinates
import com.loohp.londontransporteta.common.objects.GeneralDirection
import com.loohp.londontransporteta.common.objects.Operator
import com.loohp.londontransporteta.common.objects.Preferences
import com.loohp.londontransporteta.common.objects.Route
import com.loohp.londontransporteta.common.objects.RouteSearchResultEntry
import com.loohp.londontransporteta.common.objects.displayName
import com.loohp.londontransporteta.common.objects.extendedDisplayName
import com.loohp.londontransporteta.common.objects.next
import com.loohp.londontransporteta.common.services.AlightReminderActiveState
import com.loohp.londontransporteta.common.services.AlightReminderRemoteData
import com.loohp.londontransporteta.common.shared.Registry
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.common.shared.Tiles
import com.loohp.londontransporteta.common.utils.BackgroundRestrictionType
import com.loohp.londontransporteta.common.utils.MutableNonNullStateFlow
import com.loohp.londontransporteta.common.utils.MutableNonNullStateFlowList
import com.loohp.londontransporteta.common.utils.MutableNullableStateFlow
import com.loohp.londontransporteta.common.utils.RouteBranchStatus
import com.loohp.londontransporteta.common.utils.StringReadChannel
import com.loohp.londontransporteta.common.utils.ignoreExceptions
import com.loohp.londontransporteta.common.utils.isReachable
import com.loohp.londontransporteta.common.utils.normalizeUrlScheme
import com.loohp.londontransporteta.common.utils.pad
import com.loohp.londontransporteta.common.utils.toStringReadChannel
import com.loohp.londontransporteta.common.utils.wrap
import com.loohp.londontransporteta.common.utils.wrapList
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.charsets.Charset
import io.ktor.utils.io.toByteArray
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UnsafeNumber
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.allocArrayOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CompletableDeferred
import com.loohp.londontransporteta.common.utils.currentLocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toNSDateComponents
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import platform.Foundation.NSBundle
import platform.Foundation.NSCalendar
import platform.Foundation.NSData
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSDateFormatterMediumStyle
import platform.Foundation.NSDateFormatterNoStyle
import platform.Foundation.NSDateFormatterShortStyle
import platform.Foundation.NSFileManager
import platform.Foundation.NSLocale
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.create
import platform.Foundation.currentLocale
import platform.Foundation.writeToURL
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNUserNotificationCenter
import platform.WatchConnectivity.WCSession
import platform.WatchKit.WKHapticType
import platform.WatchKit.WKInterfaceDevice
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.posix.memcpy
import platform.posix.sleep
import platform.posix.usleep
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds


object HistoryStack {

    val historyStack: MutableNonNullStateFlowList<AppActiveContextWatchOS> = MutableStateFlow(listOf(element = AppActiveContextWatchOS.INIT_ENTRY)).wrapList()

    fun popHistoryStack() {
        val stack = historyStack.value.toMutableList()
        val last = stack.removeLastOrNull()
        if (stack.isEmpty()) {
            stack.add(AppActiveContextWatchOS.DEFAULT_ENTRY)
        }
        historyStack.value = stack
        last?.finishCallback?.invoke(last.result)
    }

}

data class ToastTextData(val text: String, val duration: ToastDuration) {

    companion object {

        val RESET: ToastTextData = ToastTextData("", ToastDuration.SHORT)

    }

}

object ToastTextState {

    val toastState: MutableNonNullStateFlow<ToastTextData> = MutableStateFlow(ToastTextData.RESET).wrap()

    fun resetToastState() {
        toastState.value = ToastTextData.RESET
    }

}

val applicationContext: AppContextWatchOS = AppContextWatchOS()

private var firebaseImpl: (String, AppBundle) -> Unit = { _, _ -> }
private var openMapsImpl: (Double, Double, String, Boolean, HapticFeedback) -> Unit = { _, _, _, _, _ -> }
private var openWebpagesImpl: (String, Boolean, HapticFeedback) -> Unit = { _, _, _ -> }
private var openWebImagesImpl: (String, Boolean, HapticFeedback) -> Unit = { _, _, _ -> }
private var syncPreferencesImpl: (String) -> Unit = { }

fun setFirebaseLogImpl(handler: (String, AppBundle) -> Unit) {
    firebaseImpl = handler
}

fun setOpenMapsImpl(handler: (Double, Double, String, Boolean, HapticFeedback) -> Unit) {
    openMapsImpl = handler
}

fun setOpenWebpagesImpl(handler: (String, Boolean, HapticFeedback) -> Unit) {
    openWebpagesImpl = handler
}

fun setOpenImagesImpl(handler: (String, Boolean, HapticFeedback) -> Unit) {
    openWebImagesImpl = handler
}

fun setSyncPreferencesImpl(handler: (String) -> Unit) {
    syncPreferencesImpl = handler
}

fun setTilesUpdateImpl(handler: () -> Unit) {
    Tiles.providePlatformUpdate(handler)
}

@OptIn(ExperimentalForeignApi::class, UnsafeNumber::class, BetaInteropApi::class)
open class AppContextWatchOS internal constructor() : AppContext {

    override val londonCatalogueBaseUrl: String?
        get() = (NSBundle.mainBundle.objectForInfoDictionaryKey("LondonCatalogueBaseURL") as? String)
            ?.trim()?.takeIf { it.isNotEmpty() }

    override val packageName: String
        get() = NSBundle.mainBundle.bundleIdentifier?.split('.')?.subList(0, 3)?.joinToString(".") ?: "Unknown"

    override val versionName: String
        get() = NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString")?.toString()?: "Unknown"

    override val versionCode: Long
        get() = NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleVersion")?.toString()?.toLong()?: -1L

    override val screenWidth: Int
        get() = WKInterfaceDevice.currentDevice().screenBounds.useContents { size.width }.toInt()

    override val screenHeight: Int
        get() = WKInterfaceDevice.currentDevice().screenBounds.useContents { size.height }.toInt()

    override val minScreenSize: Int
        get() = screenWidth.coerceAtMost(screenHeight)

    override val screenScale: Float
        get() = minScreenSize / 198F

    override val density: Float
        get() = 1F

    override val scaledDensity: Float
        get() = 1F

    override val formFactor: FormFactor = FormFactor.WATCH

    override suspend fun readTextFile(fileName: String, charset: Charset): StringReadChannel {
        return NSFileManager.defaultManager.containerURLForSecurityApplicationGroupIdentifier("group.com.loohp.londontransporteta")!!.let { dir ->
            val fileURL = dir.URLByAppendingPathComponent(fileName)!!
            val text = NSString.create(contentsOfURL = fileURL)
            text.toString().toStringReadChannel(charset)
        }
    }

    override suspend fun writeTextFile(fileName: String, writeText: () -> StringReadChannel) {
        withGlobalWritingFilesCounter {
            NSFileManager.defaultManager.containerURLForSecurityApplicationGroupIdentifier("group.com.loohp.londontransporteta")!!.let { dir ->
                val fileURL = dir.URLByAppendingPathComponent(fileName)!!
                val text = writeText.invoke().string().ns
                text.writeToURL(fileURL, atomically = true)
            }
        }
    }

    override suspend fun readRawFile(fileName: String): ByteReadChannel {
        return NSFileManager.defaultManager.containerURLForSecurityApplicationGroupIdentifier("group.com.loohp.londontransporteta")!!.let { dir ->
            val fileURL = dir.URLByAppendingPathComponent(fileName)!!
            val data = NSData.create(contentsOfURL = fileURL)!!
            ByteReadChannel(ByteArray(data.length.toInt()).apply {
                usePinned { memcpy(it.addressOf(0), data.bytes, data.length) }
            })
        }
    }

    override suspend fun writeRawFile(fileName: String, writeBytes: () -> ByteReadChannel) {
        withGlobalWritingFilesCounter {
            NSFileManager.defaultManager.containerURLForSecurityApplicationGroupIdentifier("group.com.loohp.londontransporteta")!!.let { dir ->
                val fileURL = dir.URLByAppendingPathComponent(fileName)!!
                val array = writeBytes.invoke().toByteArray()
                val data = memScoped { NSData.create(bytes = allocArrayOf(array), length = array.size.convert()) }
                data.writeToURL(fileURL, atomically = true)
            }
        }
    }

    @OptIn(ExperimentalForeignApi::class)
    override suspend fun listFiles(): List<String> {
        val fileManager = NSFileManager.defaultManager
        return fileManager.containerURLForSecurityApplicationGroupIdentifier("group.com.loohp.londontransporteta")!!.let { dir ->
            fileManager.contentsOfDirectoryAtURL(dir, includingPropertiesForKeys = null, options = 0u, error = null)?.mapNotNull {
                it as NSURL
                it.lastPathComponent
            }.orEmpty()
        }
    }

    @OptIn(ExperimentalForeignApi::class)
    override suspend fun deleteFile(fileName: String): Boolean {
        val fileManager = NSFileManager.defaultManager
        return fileManager.containerURLForSecurityApplicationGroupIdentifier("group.com.loohp.londontransporteta")!!.let { dir ->
            val fileURL = dir.URLByAppendingPathComponent(fileName)!!
            if (fileManager.fileExistsAtPath(fileURL.path!!)) {
                fileManager.removeItemAtURL(fileURL, error = null)
            } else {
                false
            }
        }
    }

    override fun syncPreference(preferences: Preferences) {
        syncPreferencesImpl.invoke(preferences.serialize().toString())
    }

    override fun requestPreferencesIfPossible(): Deferred<Boolean> {
        return if (WCSession.defaultSession.isCompanionAppInstalled()) {
            WCSession.defaultSession.sendMessage(mapOf("messageType" to Shared.REQUEST_PREFERENCES_ID), { /* do nothing */ }, { /* do nothing */ })
            CompletableDeferred(true)
        } else {
            CompletableDeferred(false)
        }
    }

    override fun hasConnection(): Boolean {
        val url = londonCatalogueBaseUrl?.let { "${it.trimEnd('/')}/manifest.json" } ?: return false
        return runBlocking(Dispatchers.IO) { isReachable(url) }
    }

    override fun currentBackgroundRestrictions(): BackgroundRestrictionType {
        return BackgroundRestrictionType.NONE
    }

    override fun logFirebaseEvent(title: String, values: AppBundle) {
        firebaseImpl.invoke(title, values)
    }

    override fun getResourceString(resId: Int): String {
        throw RuntimeException("Unsupported Platform Operation")
    }

    override fun isScreenRound(): Boolean {
        return false
    }

    override fun startActivity(appIntent: AppIntent) {
        HistoryStack.historyStack.value = HistoryStack.historyStack.value.toMutableList().apply {
            if (appIntent.hasFlags(AppIntentFlag.NEW_TASK) || appIntent.hasFlags(AppIntentFlag.CLEAR_TASK)) {
                clear()
            }
            add(AppActiveContextWatchOS(appIntent.screen, appIntent.extras.data))
        }
    }

    override fun startForegroundService(appIntent: AppIntent) {
        throw RuntimeException("Unsupported Platform Operation")
    }

    override fun showToastText(text: String, duration: ToastDuration) {
        ToastTextState.toastState.value = ToastTextData(text, duration)
    }

    override fun formatTime(localDateTime: LocalDateTime): String {
        return NSCalendar.currentCalendar.dateFromComponents(localDateTime.toNSDateComponents())?.let {
            NSDateFormatter().apply {
                locale = NSLocale.currentLocale
                dateStyle = NSDateFormatterNoStyle
                timeStyle = NSDateFormatterShortStyle
            }.stringFromDate(it)
        }?: localDateTime.let { "${it.hour.pad(2)}:${it.minute.pad(2)}" }
    }

    override fun formatDateTime(localDateTime: LocalDateTime, includeTime: Boolean): String {
        return NSCalendar.currentCalendar.dateFromComponents(localDateTime.toNSDateComponents())?.let {
            NSDateFormatter().apply {
                locale = NSLocale.currentLocale
                dateStyle = NSDateFormatterMediumStyle
                timeStyle = NSDateFormatterShortStyle
            }.stringFromDate(it)
        }?: localDateTime.let {
            "${it.dayOfMonth.pad(2)}/${it.monthNumber.pad(2)}/${it.year} ${it.hour.pad(2)}:${it.minute.pad(2)}"
        }
    }

    override fun setAppShortcut(id: String, shortLabel: String, longLabel: String, icon: AppShortcutIcon, tint: Long?, rank: Int, url: String) {
        //do nothing
    }

    override fun sendLocalNotification(id: Int, channel: String, title: String, content: String, url: String) {
        val notificationContent = UNMutableNotificationContent()
        notificationContent.setTitle(title)
        notificationContent.setBody(content)
        notificationContent.setUserInfo(mapOf("url" to url))

        val request = UNNotificationRequest.requestWithIdentifier(
            identifier = "Standard_$id",
            content = notificationContent,
            trigger = null
        )

        UNUserNotificationCenter.currentNotificationCenter().addNotificationRequest(request) { /* do nothing */ }
    }

    override fun removeAppShortcut(id: String) {
        //do nothing
    }

    override suspend fun <T> withHighBandwidthNetwork(block: suspend () -> T): T {
        return block.invoke()
    }

}

class AppActiveContextWatchOS internal constructor(
    val screen: AppScreen,
    val data: Map<String, Any?>,
    val storage: MutableMap<String, Any?> = mutableMapOf(),
    internal val finishCallback: ((AppIntentResult) -> Unit)? = null
) : AppContextWatchOS(), AppActiveContext {

    companion object {

        val INIT_ENTRY get() = AppActiveContextWatchOS(AppScreen.DUMMY, emptyMap())

        val DEFAULT_ENTRY get() = AppActiveContextWatchOS(AppScreen.MAIN, emptyMap())

    }

    val activeContextId = Random.nextLong()
    internal var result: AppIntentResult = AppIntentResult.NORMAL

    override fun runOnUiThread(runnable: () -> Unit) {
        dispatch_async(dispatch_get_main_queue(), runnable)
    }

    override fun startActivity(appIntent: AppIntent, callback: (AppIntentResult) -> Unit) {
        HistoryStack.historyStack.value = HistoryStack.historyStack.value.toMutableList().apply {
            if (appIntent.hasFlags(AppIntentFlag.NEW_TASK) || appIntent.hasFlags(AppIntentFlag.CLEAR_TASK)) {
                clear()
            }
            add(AppActiveContextWatchOS(appIntent.screen, appIntent.extras.data, finishCallback = callback))
        }
    }

    override fun handleOpenMaps(lat: Double, lng: Double, label: String, longClick: Boolean, haptics: HapticFeedback): () -> Unit {
        return { openMapsImpl.invoke(lat, lng, label, longClick, haptics) }
    }

    override fun handleWebpages(url: String, longClick: Boolean, haptics: HapticFeedback): () -> Unit {
        return { openWebpagesImpl.invoke(url.normalizeUrlScheme(), longClick, haptics) }
    }

    override fun handleWebImages(url: String, longClick: Boolean, haptics: HapticFeedback): () -> Unit {
        return { openWebImagesImpl.invoke(url.normalizeUrlScheme(), longClick, haptics) }
    }

    override fun setResult(result: AppIntentResult) {
        this.result = result
    }

    override fun finish() {
        val stack = HistoryStack.historyStack.value.toMutableList()
        val removed = stack.remove(this)
        if (stack.isEmpty()) {
            stack.add(DEFAULT_ENTRY)
        }
        HistoryStack.historyStack.value = stack
        if (removed) {
            finishCallback?.invoke(result)
        }
    }

    override fun finishAffinity() {
        val stack = HistoryStack.historyStack.value.toMutableList()
        val index = stack.indexOf(this)
        if (index < 0) {
            return
        }
        (0..index).onEach { stack.removeFirstOrNull() }
        if (stack.isEmpty()) {
            stack.add(DEFAULT_ENTRY)
        }
        HistoryStack.historyStack.value = stack
        finishCallback?.invoke(result)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AppActiveContextWatchOS) return false

        return activeContextId == other.activeContextId
    }

    override fun hashCode(): Int {
        return activeContextId.hashCode()
    }

}

@OptIn(BetaInteropApi::class)
val String.ns get() = NSString.create(string = this)

fun createMutableAppDataContainer(): MutableMap<String, Any?> {
    return mutableMapOf()
}

fun createAppIntent(context: AppContext, screen: AppScreen, appDataContainer: MutableMap<String, Any?>): AppIntent {
    return AppIntent(context, screen).apply { extras.data.putAll(appDataContainer) }
}

fun dispatcherIO(task: () -> Unit) {
    CoroutineScope(Dispatchers.IO).launch { task.invoke() }
}

val HapticFeedbackType.native: WKHapticType get() = when (this) {
    HapticFeedbackType.LongPress -> WKHapticType.WKHapticTypeClick
    HapticFeedbackType.TextHandleMove -> WKHapticType.WKHapticTypeClick
}

val hapticFeedback: HapticFeedback = object : HapticFeedback {

    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        WKInterfaceDevice.currentDevice().playHaptic(hapticFeedbackType.native)
    }

}

fun syncPreference(context: AppContext, preferenceJson: String, sync: Boolean) {
    runBlocking(Dispatchers.IO) {
        ignoreExceptions {
            if (Registry.isNewInstall(context)) {
                Registry.writeRawPreference(preferenceJson, context)
            } else {
                val data = Preferences.deserialize(Json.decodeFromString(preferenceJson))
                Registry.getInstance(context).syncPreference(context, data, sync)
            }
        }
    }
}

fun getRawPreference(context: AppContext): String {
    return runBlocking(Dispatchers.IO) { Registry.getRawPreferences(context).toString() }
}

fun isNewInstall(context: AppContext): Boolean {
    return runBlocking(Dispatchers.IO) { Registry.isNewInstall(context) }
}

fun invalidateCache(context: AppContext) {
    runBlocking { Shared.invalidateCache(context) }
}

@OptIn(ExperimentalForeignApi::class)
fun runDailyUpdate(onComplete: () -> Unit) {
    val existing = Registry.hasInstanceCreated()
    val registry = Registry.getInstance(applicationContext)
    if (existing) registry.checkUpdate(applicationContext, suppressUpdateCheck = false)
    while (registry.state.value.isProcessing) {
        usleep(100000.convert())
    }
    sleep(2.convert())
    onComplete.invoke()
}

val remoteAlightReminderService: MutableNullableStateFlow<AlightReminderRemoteData> = MutableNullableStateFlow(null)

fun receiveAlightReminderRemoteData(launch: Boolean, json: String?) {
    json?.let {
        val remoteData = AlightReminderRemoteData.deserialize(Json.decodeFromString(it))
        if (remoteData.active == AlightReminderActiveState.STOPPED) {
            remoteAlightReminderService.valueNullable = null
        } else {
            remoteAlightReminderService.valueNullable = remoteData
            if (launch) {
                CoroutineScope(Dispatchers.IO).launch {
                    while (Registry.getInstance(applicationContext).state.value.isProcessing) {
                        delay(100.milliseconds)
                    }
                    delay(500.milliseconds)
                    if (HistoryStack.historyStack.value.lastOrNull()?.screen != AppScreen.ALIGHT_REMINDER_SERVICE) {
                        applicationContext.startActivity(AppIntent(applicationContext, AppScreen.ALIGHT_REMINDER_SERVICE))
                    }
                }
            }
        }
    }?: run {
        remoteAlightReminderService.valueNullable = null
    }
}

fun Registry.findRoutesBlocking(input: String, exact: Boolean): List<RouteSearchResultEntry> {
    return runBlocking(Dispatchers.IO) { findRoutes(input, exact) }
}

fun Registry.findRoutesBlocking(input: String, exact: Boolean, predicate: (Route) -> Boolean): List<RouteSearchResultEntry> {
    return runBlocking(Dispatchers.IO) { findRoutes(input, exact, predicate) }
}

fun Registry.findRoutesBlocking(input: String, exact: Boolean, coPredicate: (String, Route, Operator) -> Boolean): List<RouteSearchResultEntry> {
    return runBlocking(Dispatchers.IO) { findRoutes(input, exact, coPredicate) }
}

fun Registry.getNearbyRoutesBlocking(origin: Coordinates, excludedRoutes: Map<Operator, Set<String>>, isInterchangeSearch: Boolean): Registry.NearbyRoutesResult {
    return runBlocking(Dispatchers.IO) { getNearbyRoutes(origin, 0.3, excludedRoutes, isInterchangeSearch) }
}

fun Registry.getNearbyRoutesBlocking(origin: Coordinates, radius: Double, excludedRoutes: Map<Operator, Set<String>>, isInterchangeSearch: Boolean): Registry.NearbyRoutesResult {
    return runBlocking(Dispatchers.IO) { getNearbyRoutes(origin, radius, excludedRoutes, isInterchangeSearch) }
}

fun handleSearchInputLaunch(
    context: AppContext,
    input: Char,
    text: String,
    preRun: () -> Unit,
    loadingIndicator: () -> Unit,
    launch: (List<RouteSearchResultEntry>) -> Unit,
    complete: () -> Unit
) {
    CoroutineScope(Dispatchers.IO).launch {
        preRun.invoke()
        val job = CoroutineScope(Dispatchers.IO).launch {
            delay(500.milliseconds)
            loadingIndicator.invoke()
        }
        val result = when (input) {
            '!' -> Registry.getInstance(context).findRoutes("", false, Shared.LONDON_RAIL_ROUTE_FILTER)
            '~' -> Registry.getInstance(context).findRoutes("", false, Shared.LONDON_TRAM_ROUTE_FILTER)
            '<' -> Registry.getInstance(context).findRoutes("", false, Shared.RECENT_ROUTE_FILTER)
            else -> Registry.getInstance(context).findRoutes(text, true)
        }
        if (result.isNotEmpty()) {
            launch.invoke(result)
        }
        job.cancelAndJoin()
        complete.invoke()
    }
}

fun getGeneralDirectionDisplayName(generalDirection: GeneralDirection?): LocalizedText {
    return generalDirection.displayName
}

fun getGeneralDirectionExtendedDisplayName(generalDirection: GeneralDirection?): LocalizedText {
    return generalDirection.extendedDisplayName
}

fun nextGeneralDirection(generalDirection: GeneralDirection?, availableDirections: List<GeneralDirection>): GeneralDirection? {
    return generalDirection.next(availableDirections)
}

fun Map<Route, RouteBranchStatus>.findMostActiveRoute(): Route {
    return asSequence().sortedByDescending { it.value.activeness }.first().key
}

suspend fun getAppAlert(context: AppContext): AppAlert? = withContext(Dispatchers.IO) {
    val alert = Registry.getInstance(context).getAppAlerts()
    alert.takeFirstValidAtOrNull(currentLocalDateTime())
}

fun extractAndLaunchShareLink(url: String, instance: AppActiveContext, noAnimation: Boolean, skipTitle: Boolean) {
    CoroutineScope(Dispatchers.IO).launch {
        val registry = Registry.getInstance(instance)
        while (registry.state.value.isProcessing) {
            delay(100.milliseconds)
        }
        delay(1000.milliseconds)
        url.extractShareLink()?.apply { shareLaunch(instance, noAnimation, skipTitle) }
    }
}