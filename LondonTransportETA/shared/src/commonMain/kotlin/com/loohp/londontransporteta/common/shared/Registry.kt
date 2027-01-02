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
package com.loohp.londontransporteta.common.shared

import co.touchlab.stately.collections.ConcurrentMutableMap
import co.touchlab.stately.concurrency.AtomicBoolean
import co.touchlab.stately.concurrency.AtomicLong
import co.touchlab.stately.concurrency.AtomicReference
import co.touchlab.stately.concurrency.Lock
import co.touchlab.stately.concurrency.value
import co.touchlab.stately.concurrency.withLock
import com.loohp.londontransporteta.common.appcontext.AppActiveContext
import com.loohp.londontransporteta.common.appcontext.AppBundle
import com.loohp.londontransporteta.common.appcontext.AppContext
import com.loohp.londontransporteta.common.appcontext.AppShortcutIcon
import com.loohp.londontransporteta.common.appcontext.primaryThemeColor
import com.loohp.londontransporteta.common.branchedlist.MutableBranchedList
import com.loohp.londontransporteta.common.objects.AppAlert
import com.loohp.londontransporteta.common.objects.Coordinates
import com.loohp.londontransporteta.common.objects.DataContainer
import com.loohp.londontransporteta.common.objects.ETADisplayMode
import com.loohp.londontransporteta.common.objects.FavouriteRouteGroup
import com.loohp.londontransporteta.common.objects.FavouriteRouteStop
import com.loohp.londontransporteta.common.objects.FavouriteStop
import com.loohp.londontransporteta.common.objects.LocalizedText
import com.loohp.londontransporteta.common.objects.Operator
import com.loohp.londontransporteta.common.objects.Preferences
import com.loohp.londontransporteta.common.objects.RailMapPreferences
import com.loohp.londontransporteta.common.objects.QueryTask
import com.loohp.londontransporteta.common.objects.RadiusCenterPosition
import com.loohp.londontransporteta.common.objects.Route
import com.loohp.londontransporteta.common.objects.RouteListType
import com.loohp.londontransporteta.common.objects.RouteSearchResultEntry
import com.loohp.londontransporteta.common.objects.RouteSortMode
import com.loohp.londontransporteta.common.objects.RouteSortPreference
import com.loohp.londontransporteta.common.objects.RouteWaypoints
import com.loohp.londontransporteta.common.objects.Stop
import com.loohp.londontransporteta.common.objects.StopInfo
import com.loohp.londontransporteta.common.objects.Theme
import com.loohp.londontransporteta.common.objects.asLocalizedText
import com.loohp.londontransporteta.common.objects.asStop
import com.loohp.londontransporteta.common.objects.calculateServiceTimeCategory
import com.loohp.londontransporteta.common.objects.elizabethSurfaceToThroughStation
import com.loohp.londontransporteta.common.objects.endOfLineText
import com.loohp.londontransporteta.common.objects.firstCo
import com.loohp.londontransporteta.common.objects.getCircularPivotIndex
import com.loohp.londontransporteta.common.objects.getColor
import com.loohp.londontransporteta.common.objects.getDeepLink
import com.loohp.londontransporteta.common.objects.getDisplayRouteNumber
import com.loohp.londontransporteta.common.objects.hasDailyAroundTheClockService
import com.loohp.londontransporteta.common.objects.idBound
import com.loohp.londontransporteta.common.objects.identifyStopCo
import com.loohp.londontransporteta.common.objects.isBus
import com.loohp.londontransporteta.common.objects.isCircular
import com.loohp.londontransporteta.common.objects.isLondonTransport
import com.loohp.londontransporteta.common.objects.isTrain
import com.loohp.londontransporteta.common.objects.londonRailGroup
import com.loohp.londontransporteta.common.objects.londonRailListKey
import com.loohp.londontransporteta.common.objects.londonRailViaSuffix
import com.loohp.londontransporteta.common.objects.normalizeLondonRouteSearch
import com.loohp.londontransporteta.common.objects.resolvedDest
import com.loohp.londontransporteta.common.objects.routeComparator
import com.loohp.londontransporteta.common.objects.routeComparatorRouteNumberFirst
import com.loohp.londontransporteta.common.objects.routeGroupKey
import com.loohp.londontransporteta.common.objects.strictEquals
import com.loohp.londontransporteta.common.objects.uniqueKey
import com.loohp.londontransporteta.common.objects.withoutLondonRailStationSuffix
import com.loohp.londontransporteta.common.utils.BackgroundRestrictionType
import com.loohp.londontransporteta.common.utils.BoldStyle
import com.loohp.londontransporteta.common.utils.Colored
import com.loohp.londontransporteta.common.utils.EMSP
import com.loohp.londontransporteta.common.utils.FormattedText
import com.loohp.londontransporteta.common.utils.IO
import com.loohp.londontransporteta.common.utils.Immutable
import com.loohp.londontransporteta.common.utils.JsonIgnoreUnknownKeys
import com.loohp.londontransporteta.common.utils.MutableNonNullStateFlow
import com.loohp.londontransporteta.common.utils.SmallSize
import com.loohp.londontransporteta.common.utils.asFormattedText
import com.loohp.londontransporteta.common.utils.buildFormattedString
import com.loohp.londontransporteta.common.utils.cache
import com.loohp.londontransporteta.common.utils.clearGlobalCache
import com.loohp.londontransporteta.common.utils.compactLondonRailStops
import com.loohp.londontransporteta.common.utils.createTimetable
import com.loohp.londontransporteta.common.utils.currentBranchStatus
import com.loohp.londontransporteta.common.utils.currentEpochSeconds
import com.loohp.londontransporteta.common.utils.currentLocalDateTime
import com.loohp.londontransporteta.common.utils.londonTimeZone
import com.loohp.londontransporteta.common.utils.currentTimeMillis
import com.loohp.londontransporteta.common.utils.decodeFromStringReadChannel
import com.loohp.londontransporteta.common.utils.editDistance
import com.loohp.londontransporteta.common.utils.filterToSet
import com.loohp.londontransporteta.common.utils.getCircledNumber
import com.loohp.londontransporteta.common.utils.getCompletedOrNull
import com.loohp.londontransporteta.common.utils.getJSONResponse
import com.loohp.londontransporteta.common.utils.getServiceTimeCategory
import com.loohp.londontransporteta.common.utils.ifFalse
import com.loohp.londontransporteta.common.utils.ignoreExceptions
import com.loohp.londontransporteta.common.utils.indexesOf
import com.loohp.londontransporteta.common.utils.minuteUnit
import com.loohp.londontransporteta.common.utils.remove
import com.loohp.londontransporteta.common.utils.runIfNotNull
import com.loohp.londontransporteta.common.utils.toIntOrElse
import com.loohp.londontransporteta.common.utils.toStringReadChannel
import com.loohp.londontransporteta.common.utils.wrap
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlin.concurrent.Volatile
import kotlin.math.absoluteValue
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

class Registry {

    companion object {

        const val PREFERENCES_FILE_NAME = "preferences.json"
        const val NO_LIVE_ARRIVALS = "No live arrivals"
        private const val LONDON_DATA_FILE_NAME = "london-data.json"

        private val INSTANCE: AtomicReference<Registry?> = AtomicReference(null)
        private val INSTANCE_LOCK: Lock = Lock()

        fun getInstance(context: AppContext): Registry {
            INSTANCE_LOCK.withLock {
                return INSTANCE.value?: Registry(context, false).apply { INSTANCE.value = this }
            }
        }

        fun getInstanceNoUpdateCheck(context: AppContext): Registry {
            INSTANCE_LOCK.withLock {
                return INSTANCE.value?: Registry(context, true).apply { INSTANCE.value = this }
            }
        }

        fun getInstanceReadOnly(context: AppContext): Registry {
            INSTANCE_LOCK.withLock {
                return INSTANCE.value?: Registry(context, true, readOnlyMode = true).apply { INSTANCE.value = this }
            }
        }

        fun hasInstanceCreated(): Boolean {
            INSTANCE_LOCK.withLock {
                return INSTANCE.value != null
            }
        }

        fun clearInstance() {
            INSTANCE_LOCK.withLock {
                INSTANCE.value = null
            }
            clearGlobalCache()
        }

        suspend fun invalidateCache(context: AppContext) {
            ignoreExceptions {
                context.deleteFile(LONDON_DATA_FILE_NAME)
            }
        }

        suspend fun isNewInstall(context: AppContext): Boolean {
            return !context.listFiles().contains(PREFERENCES_FILE_NAME)
        }

        suspend fun getRawPreferences(context: AppContext): JsonObject {
            return if (context.listFiles().contains(PREFERENCES_FILE_NAME)) {
                Json.decodeFromStringReadChannel(context.readTextFile(PREFERENCES_FILE_NAME))
            } else {
                Preferences.createDefault().serialize()
            }
        }

        suspend fun writeRawPreference(raw: String, context: AppContext) {
            context.writeTextFile(PREFERENCES_FILE_NAME) { raw.toStringReadChannel() }
        }
    }

    private val syncPreferences: AtomicReference<Pair<AppContext, Preferences>?> = AtomicReference(null)
    private val syncPreferencesJob: Job = CoroutineScope(Dispatchers.IO).launch {
        while (true) {
            syncPreferences.value?.let { (context, preferences) ->
                context.syncPreference(preferences)
                syncPreferences.value = null
            }
            delay(3000.milliseconds)
        }
    }

    private var PREFERENCES: Preferences? = null
    private var DATA: DataContainer? = null

    private val readOnlyMode: Boolean

    val state: MutableNonNullStateFlow<State> = MutableStateFlow(State.LOADING).wrap()
    val updatePercentageState: MutableNonNullStateFlow<Float> = MutableStateFlow(0F).wrap()
    private val preferenceWriteLock = Lock()
    private val lastUpdateCheckHolder = AtomicLong(0)
    private val objectCache: MutableMap<String, Any> = ConcurrentMutableMap()
    private val londonCatalogueLock = Mutex()
    private val forcedCatalogueDownloadQueued = AtomicBoolean(false)
    private val catalogueManifestTask = AtomicReference<Deferred<LondonBusData.CatalogueManifest?>?>(null)

    @Suppress("ConvertSecondaryConstructorToPrimary")
    private constructor(context: AppContext, suppressUpdateCheck: Boolean, readOnlyMode: Boolean = false) {
        this.readOnlyMode = readOnlyMode
        checkUpdate(context, suppressUpdateCheck)
    }

    val lastUpdateCheck: Long get() = lastUpdateCheckHolder.get()

    private fun savePreferences(context: AppContext, sync: Boolean = true) {
        if (!readOnlyMode) {
            var preferences: Preferences? = null
            preferenceWriteLock.withLock {
                preferences = PREFERENCES!!.apply { lastSaved = currentTimeMillis() }
                CoroutineScope(Dispatchers.IO).launch {
                    context.writeTextFile(PREFERENCES_FILE_NAME) { preferences.serialize().toString().toStringReadChannel() }
                }
            }
            if (sync) {
                preferences?.apply { syncPreferences.value = context to this@apply }
            }
        }
    }

    suspend fun syncPreference(context: AppContext, preferences: Preferences, sync: Boolean) {
        while (state.value.isProcessing) {
            delay(100.milliseconds)
        }
        val favouriteStopsUpdated = PREFERENCES!!.favouriteStops != preferences.favouriteStops
        val favouriteRouteStopsUpdated = PREFERENCES!!.favouriteRouteStops != preferences.favouriteRouteStops
        PREFERENCES!!.syncWith(preferences).ifFalse { return }
        if (favouriteStopsUpdated) {
            PREFERENCES!!.favouriteStops.mapNotNull {
                val stop = getStopById(it.stopId)
                if (stop != null) {
                    it.copy(stop = stop)
                } else {
                    val closestStop = it.stop?.location?.let { l ->
                        findNearestStops(l) { i, _ -> i.identifyStopCo().firstCo()?.isTrain != true }
                    }
                    if (closestStop == null || closestStop.distance > 0.3) {
                        null
                    } else {
                        it.copy(stopId = closestStop.stopId, stop = closestStop.stop)
                    }
                }
            }
        }
        if (favouriteRouteStopsUpdated) {
            PREFERENCES!!.favouriteRouteStops.forEachIndexed { idx, item ->
                val (name, list) = item
                PREFERENCES!!.favouriteRouteStops[idx] = FavouriteRouteGroup(name, list.mapNotNull { favouriteRoute ->
                    try {
                        val oldRoute = favouriteRoute.route
                        var stopId = favouriteRoute.stopId
                        val co = favouriteRoute.co
                        val newRoutes = findRoutes(
                            input = oldRoute.routeNumber,
                            exact = true,
                            sorted = false,
                            predicate = { it.bound.containsKey(co) && it.idBound(co) == oldRoute.idBound(co) }
                        )
                        if (newRoutes.isEmpty()) {
                            return@mapNotNull null
                        }
                        val newRouteData = newRoutes[0]
                        val newRoute = newRouteData.route!!
                        val stopList = getAllStops(newRoute.routeNumber, newRoute.idBound(co), co)
                        var index = stopList.indexesOf { it.stopId == stopId }
                            .minByOrNull { (favouriteRoute.index - it + 1).absoluteValue }
                            ?.let { it + 1 }
                            ?: 0
                        val stopData: StopData
                        if (index < 1) {
                            index = favouriteRoute.index.coerceIn(1, stopList.size)
                            stopData = stopList[index - 1]
                            stopId = stopData.stopId
                        } else {
                            stopData = stopList[index - 1]
                        }
                        val stop = stopList[index - 1].stop
                        val finalStopId = stopId
                        val finalIndex = index
                        return@mapNotNull FavouriteRouteStop(finalStopId, co, finalIndex, stop, stopData.route, favouriteRoute.favouriteStopMode, favouriteRoute.favouriteId)
                    } catch (e: Throwable) {
                        e.printStackTrace()
                        return@mapNotNull null
                    }
                }.distinctBy { it.similarityKey })
            }
        }
        savePreferences(context, sync)
        Shared.language = PREFERENCES!!.language
        Shared.etaDisplayMode = PREFERENCES!!.etaDisplayMode
        Shared.viewFavTab = PREFERENCES!!.viewFavTab
        Shared.theme = PREFERENCES!!.theme
        Shared.color = PREFERENCES!!.color
        Shared.disableMarquee = PREFERENCES!!.disableMarquee
        Shared.disableBoldDest = PREFERENCES!!.disableBoldDest
        Shared.useMetropolitanFont.value = PREFERENCES!!.useMetropolitanFont
        Shared.receiveAlerts = PREFERENCES!!.receiveAlerts
        Shared.historyEnabled = PREFERENCES!!.historyEnabled
        Shared.showRouteMap = PREFERENCES!!.showRouteMap
        Shared.downloadSplash = PREFERENCES!!.downloadSplash
        Shared.lastNearbyLocation = PREFERENCES!!.lastNearbyLocation
        Shared.disableNavBarQuickActions = PREFERENCES!!.disableNavBarQuickActions
        Shared.useExperimentalData.value = PREFERENCES!!.useExperimentalData
        Shared.railMapPreferences.value = PREFERENCES!!.railMap ?: RailMapPreferences()
        Shared.updateFavoriteStops {
            if (it.value != PREFERENCES!!.favouriteStops) {
                it.value = PREFERENCES!!.favouriteStops.toImmutableList()
            }
        }
        var etaTileConfigurationChanged = Tiles.getRawEtaTileConfigurations() != PREFERENCES!!.etaTileConfigurations
        Shared.updateFavoriteRouteStops {
            if (it.value != PREFERENCES!!.favouriteRouteStops) {
                it.value = PREFERENCES!!.favouriteRouteStops.toImmutableList()
                etaTileConfigurationChanged = true
            }
        }
        if (etaTileConfigurationChanged) {
            val allIds = PREFERENCES!!.favouriteRouteStops.asSequence()
                .flatMap { it.favouriteRouteStops }
                .map { it.favouriteId }
                .toSet()
            val updated = PREFERENCES!!.etaTileConfigurations.asSequence()
                .map { (k, v) -> k to v.toMutableList().apply { retainAll(allIds) } }
                .filter { (_, v) -> v.isNotEmpty() }
                .associate { it }
            PREFERENCES!!.etaTileConfigurations.apply {
                clear()
                putAll(updated)
            }
            Tiles.updateEtaTileConfigurations {
                it.clear()
                it.putAll(updated)
            }
        }
        if (Shared.routeSortModePreference != PREFERENCES!!.routeSortModePreference) {
            (Shared.routeSortModePreference as MutableMap).apply {
                clear()
                putAll(PREFERENCES!!.routeSortModePreference)
            }
        }
        if (Shared.lastLookupRoutes.value != PREFERENCES!!.lastLookupRoutes) {
            Shared.clearLookupRoute()
            val lastLookupRoutes = PREFERENCES!!.lastLookupRoutes
            val itr = lastLookupRoutes.listIterator(lastLookupRoutes.size)
            while (itr.hasPrevious()) {
                val lastLookupRoute = itr.previous()
                if (DATA?.dataSheet?.routeList?.containsKey(lastLookupRoute.routeKey) != false) {
                    Shared.addLookupRoute(lastLookupRoute)
                } else {
                    itr.remove()
                }
            }
            Shared.lastLookupRoutes.value.firstOrNull()?.let { (routeKey) ->
                CoroutineScope(Dispatchers.IO).launch {
                    findRouteByKey(routeKey, null)?.let { route ->
                        val routeNumber = route.co.firstCo()!!.getDisplayRouteNumber(route.routeNumber)
                        val dest = route.resolvedDest(true)[Shared.language]
                        CoroutineScope(Dispatchers.Main).launch {
                            context.setAppShortcut(
                                id = "Recent",
                                shortLabel = "$routeNumber $dest",
                                longLabel = "Recent - $routeNumber $dest",
                                icon = AppShortcutIcon.HISTORY,
                                tint = primaryThemeColor,
                                rank = 11,
                                url = route.getDeepLink(context, null, null)
                            )
                        }
                    }
                }
            }
        }
    }

    fun exportPreference(): JsonObject {
        preferenceWriteLock.withLock {
            val preferences = PREFERENCES!!.serialize()
            return if ("railMap" in preferences) preferences
            else JsonObject(preferences + ("railMap" to RailMapPreferences().serialize()))
        }
    }

    fun setLanguage(language: String, context: AppContext) {
        Shared.language = language
        PREFERENCES!!.language = Shared.language
        savePreferences(context)
        Tiles.requestTileUpdate()
    }

    fun setEtaDisplayMode(etaDisplayMode: ETADisplayMode, context: AppContext) {
        Shared.etaDisplayMode = etaDisplayMode
        PREFERENCES!!.etaDisplayMode = etaDisplayMode
        savePreferences(context)
        Tiles.requestTileUpdate()
    }

    fun setTheme(theme: Theme, context: AppContext) {
        Shared.theme = theme
        PREFERENCES!!.theme = theme
        savePreferences(context)
        Tiles.requestTileUpdate()
    }

    fun setColor(color: Long?, context: AppContext) {
        Shared.color = color
        PREFERENCES!!.color = color
        savePreferences(context)
    }

    fun setViewFavTab(viewFavTab: Int, context: AppContext) {
        Shared.viewFavTab = viewFavTab
        PREFERENCES!!.viewFavTab = viewFavTab
        savePreferences(context)
        Tiles.requestTileUpdate()
    }

    fun setDisableMarquee(disableMarquee: Boolean, context: AppContext) {
        Shared.disableMarquee = disableMarquee
        PREFERENCES!!.disableMarquee = disableMarquee
        savePreferences(context)
    }

    fun setUseMetropolitanFont(useMetropolitanFont: Boolean, context: AppContext) {
        Shared.useMetropolitanFont.value = useMetropolitanFont
        PREFERENCES!!.useMetropolitanFont = useMetropolitanFont
        savePreferences(context)
    }

    fun setDisableBoldDest(disableBoldDest: Boolean, context: AppContext) {
        Shared.disableBoldDest = disableBoldDest
        PREFERENCES!!.disableBoldDest = disableBoldDest
        savePreferences(context)
    }

    fun setReceiveAlerts(receiveAlerts: Boolean, context: AppContext) {
        Shared.receiveAlerts = receiveAlerts
        PREFERENCES!!.receiveAlerts = receiveAlerts
        savePreferences(context)
    }

    fun setHistoryEnabled(historyEnabled: Boolean, context: AppContext) {
        Shared.historyEnabled = historyEnabled
        PREFERENCES!!.historyEnabled = historyEnabled
        savePreferences(context)
    }

    fun setShowRouteMap(showRouteMap: Boolean, context: AppContext) {
        Shared.showRouteMap = showRouteMap
        PREFERENCES!!.showRouteMap = showRouteMap
        savePreferences(context)
    }

    fun setDownloadSplash(downloadSplash: Boolean, context: AppContext) {
        Shared.downloadSplash = downloadSplash
        PREFERENCES!!.downloadSplash = downloadSplash
        CoroutineScope(Dispatchers.IO).launch {
            if (downloadSplash) {
                Splash.downloadMissingImages(context)
            } else {
                Splash.clearDownloadedImages(context)
            }
        }
        savePreferences(context)
    }

    fun setLastNearbyLocation(lastNearbyLocation: RadiusCenterPosition?, context: AppContext) {
        Shared.lastNearbyLocation = lastNearbyLocation
        PREFERENCES!!.lastNearbyLocation = lastNearbyLocation
        savePreferences(context)
    }

    fun setDisableNavBarQuickActions(disableNavBarQuickActions: Boolean, context: AppContext) {
        Shared.disableNavBarQuickActions = disableNavBarQuickActions
        PREFERENCES!!.disableNavBarQuickActions = disableNavBarQuickActions
        savePreferences(context)
    }

    fun updateRailMapPreferences(context: AppContext, update: (RailMapPreferences) -> RailMapPreferences) {
        val preferences = PREFERENCES ?: return
        val updated = update(preferences.railMap ?: RailMapPreferences())
        if (updated == preferences.railMap) return
        preferences.railMap = updated
        Shared.railMapPreferences.value = updated
        savePreferences(context)
    }

    fun setUseExperimentalData(useExperimentalData: Boolean, context: AppContext) {
        Shared.useExperimentalData.value = useExperimentalData
        PREFERENCES!!.useExperimentalData = useExperimentalData
        savePreferences(context)
    }

    fun setFavouriteStops(favouriteStops: List<FavouriteStop>, context: AppContext) {
        val distinct = favouriteStops.asSequence().distinct().toList().toImmutableList()
        Shared.updateFavoriteStops { it.value = distinct }
        PREFERENCES!!.favouriteStops.apply {
            clear()
            addAll(distinct)
        }
        savePreferences(context)
    }

    fun setFavouriteRouteGroups(favouriteRouteStops: List<FavouriteRouteGroup>, context: AppContext) {
        val distinct = favouriteRouteStops.map { (name, routes) -> FavouriteRouteGroup(name, routes.asSequence().distinct().toList()) }.toImmutableList()
        Shared.updateFavoriteRouteStops { it.value = distinct }
        PREFERENCES!!.favouriteRouteStops.apply {
            clear()
            addAll(distinct)
        }
        val allIds = distinct.asSequence()
            .flatMap { it.favouriteRouteStops }
            .map { it.favouriteId }
            .toSet()
        val updated = PREFERENCES!!.etaTileConfigurations.asSequence()
            .map { (k, v) -> k to v.toMutableList().apply { retainAll(allIds) } }
            .filter { (_, v) -> v.isNotEmpty() }
            .associate { it }
        PREFERENCES!!.etaTileConfigurations.apply {
            clear()
            putAll(updated)
        }
        Tiles.updateEtaTileConfigurations {
            it.clear()
            it.putAll(updated)
        }
        savePreferences(context)
        Tiles.requestTileUpdate()
    }

    fun clearEtaTileConfiguration(tileId: Int, context: AppContext) {
        Tiles.updateEtaTileConfigurations { it.remove(tileId) }
        PREFERENCES!!.etaTileConfigurations.remove(tileId)
        savePreferences(context)
    }

    fun setEtaTileConfiguration(tileId: Int, favouriteIndexes: List<Int>, context: AppContext) {
        Tiles.updateEtaTileConfigurations { it[tileId] = favouriteIndexes }
        PREFERENCES!!.etaTileConfigurations[tileId] = favouriteIndexes
        savePreferences(context)
        Tiles.requestTileUpdate()
    }

    fun addLastLookupRoute(routeKey: String, context: AppContext) {
        if (!Shared.historyEnabled) return
        Shared.addLookupRoute(routeKey)
        PREFERENCES!!.lastLookupRoutes.clear()
        PREFERENCES!!.lastLookupRoutes.addAll(Shared.lastLookupRoutes.value)
        savePreferences(context)
        setRecentAppShortcut(routeKey, context)
    }

    fun removeLastLookupRoutes(routeKey: String, context: AppContext) {
        Shared.removeLookupRoute(routeKey)
        PREFERENCES!!.lastLookupRoutes.clear()
        PREFERENCES!!.lastLookupRoutes.addAll(Shared.lastLookupRoutes.value)
        savePreferences(context)
        Shared.lastLookupRoutes.value.firstOrNull().apply {
            if (this == null) {
                CoroutineScope(Dispatchers.Main).launch { context.removeAppShortcut(id = "Recent") }
            } else {
                setRecentAppShortcut(this.routeKey, context)
            }
        }
    }

    private fun setRecentAppShortcut(routeKey: String, context: AppContext) {
        CoroutineScope(Dispatchers.IO).launch {
            findRouteByKey(routeKey, null)?.let { route ->
                val routeNumber = route.co.firstCo()!!.getDisplayRouteNumber(route.routeNumber)
                val dest = route.resolvedDest(true)[Shared.language]
                CoroutineScope(Dispatchers.Main).launch {
                    context.setAppShortcut(
                        id = "Recent",
                        shortLabel = "$routeNumber $dest",
                        longLabel = "Recent - $routeNumber $dest",
                        icon = AppShortcutIcon.HISTORY,
                        tint = primaryThemeColor,
                        rank = 11,
                        url = route.getDeepLink(context, null, null)
                    )
                }
            }
        }
    }

    fun clearLastLookupRoutes(context: AppContext) {
        Shared.clearLookupRoute()
        PREFERENCES!!.lastLookupRoutes.clear()
        savePreferences(context)
        CoroutineScope(Dispatchers.Main).launch { context.removeAppShortcut(id = "Recent") }
    }

    fun setRouteSortModePreference(context: AppContext, listType: RouteListType, sortMode: RouteSortMode) {
        val filterTimetableActive = (Shared.routeSortModePreference as MutableMap)[listType]?.filterTimetableActive == true
        setRouteSortModePreference(context, listType, RouteSortPreference(sortMode, filterTimetableActive))
    }

    fun setRouteSortModePreference(context: AppContext, listType: RouteListType, sortPreference: RouteSortPreference) {
        (Shared.routeSortModePreference as MutableMap)[listType] = sortPreference
        PREFERENCES!!.routeSortModePreference.clear()
        PREFERENCES!!.routeSortModePreference.putAll(Shared.routeSortModePreference)
        savePreferences(context)
    }

    fun skipCatalogueUpdateCheck() {
        catalogueManifestTask.value?.cancel()
    }

    fun getLastUpdatedTime(): Long? {
        return DATA?.updatedTime
    }

    fun getOptDataContainer(): DataContainer? {
        return DATA
    }

    fun getHolidays(): List<LocalDate> {
        return DATA!!.dataSheet.holidays
    }

    fun getRouteList(): Map<String, Route> {
        return DATA!!.dataSheet.routeList
    }

    fun getStopList(): Map<String, Stop> {
        return DATA!!.dataSheet.stopList
    }

    fun getRouteRemarks(): Map<Operator, Map<String, LocalizedText>> {
        return DATA!!.routeRemarks
    }

    suspend fun loadPreferences(context: AppContext) {
        val files = context.listFiles()
        if (files.contains(PREFERENCES_FILE_NAME)) {
            try {
                PREFERENCES = Preferences.deserialize(Json.decodeFromStringReadChannel<JsonObject>(context.readTextFile(PREFERENCES_FILE_NAME)))
            } catch (e: Throwable) {
                e.printStackTrace()
            }
        }
        if (PREFERENCES == null) {
            PREFERENCES = Preferences.createDefault()
            savePreferences(context, false)
        }
        Shared.language = PREFERENCES!!.language
        Shared.etaDisplayMode = PREFERENCES!!.etaDisplayMode
        Shared.viewFavTab = PREFERENCES!!.viewFavTab
        Shared.theme = PREFERENCES!!.theme
        Shared.color = PREFERENCES!!.color
        Shared.downloadSplash = PREFERENCES!!.downloadSplash
        Shared.lastNearbyLocation = PREFERENCES!!.lastNearbyLocation
        Shared.disableMarquee = PREFERENCES!!.disableMarquee
        Shared.disableBoldDest = PREFERENCES!!.disableBoldDest
        Shared.useMetropolitanFont.value = PREFERENCES!!.useMetropolitanFont
        Shared.receiveAlerts = PREFERENCES!!.receiveAlerts
        Shared.historyEnabled = PREFERENCES!!.historyEnabled
        Shared.showRouteMap = PREFERENCES!!.showRouteMap
        Shared.disableNavBarQuickActions = PREFERENCES!!.disableNavBarQuickActions
        Shared.useExperimentalData.value = PREFERENCES!!.useExperimentalData
        Shared.railMapPreferences.value = PREFERENCES!!.railMap ?: RailMapPreferences()
        Shared.updateFavoriteStops {
            it.value = PREFERENCES!!.favouriteStops.toImmutableList()
        }
        Shared.updateFavoriteRouteStops {
            it.value = PREFERENCES!!.favouriteRouteStops.toImmutableList()
        }
        Tiles.updateEtaTileConfigurations {
            it.clear()
            it.putAll(PREFERENCES!!.etaTileConfigurations)
        }
        Shared.clearLookupRoute()
        PREFERENCES!!.lastLookupRoutes.reversed().forEach { Shared.addLookupRoute(it) }
        Shared.routeSortModePreference as MutableMap
        Shared.routeSortModePreference.clear()
        Shared.routeSortModePreference.putAll(PREFERENCES!!.routeSortModePreference)
    }

    private suspend fun reconcileCataloguePreferences(context: AppContext, onRouteProcessed: () -> Unit = {}) {
        val updateFavouriteStops = Shared.favoriteStops.value.mapNotNull {
            val stop = getStopById(it.stopId)
            if (stop != null) {
                it.copy(stop = stop)
            } else {
                val closestStop = it.stop?.location?.let { l ->
                    findNearestStops(l) { i, _ -> i.identifyStopCo().firstCo()?.isTrain != true }
                }
                if (closestStop == null || closestStop.distance > 0.3) {
                    null
                } else {
                    it.copy(stopId = closestStop.stopId, stop = closestStop.stop)
                }
            }
        }
        val updateFavouriteRoutes = Shared.favoriteRouteStops.value.map { (name, list) ->
            FavouriteRouteGroup(name, list.mapNotNull { favouriteRoute ->
                try {
                    val oldRoute = favouriteRoute.route
                    var stopId = favouriteRoute.stopId
                    val co = favouriteRoute.co
                    val newRoutes = findRoutes(
                        input = oldRoute.routeNumber,
                        exact = true,
                        sorted = false,
                        predicate = { it.bound.containsKey(co) && it.idBound(co) == oldRoute.idBound(co) }
                    )
                    when {
                        newRoutes.isEmpty() -> null
                        newRoutes.any { it.route strictEquals favouriteRoute.route } -> favouriteRoute
                        else -> {
                            val keyOrder = DATA!!.dataSheet.standardSortedRouteKeys.await()
                            val newRouteData = newRoutes.minBy { keyOrder.indexOf(it.routeKey) }
                            val newRoute = newRouteData.route!!
                            val stopList = getAllStops(newRoute.routeNumber, newRoute.idBound(co), co)
                            var index = stopList.indexesOf { it.stopId == stopId }
                                .minByOrNull { (favouriteRoute.index - it + 1).absoluteValue }
                                ?.let { it + 1 }
                                ?: 0
                            val stopData: StopData
                            if (index < 1) {
                                index = favouriteRoute.index.coerceIn(1, stopList.size)
                                stopData = stopList[index - 1]
                                stopId = stopData.stopId
                            } else {
                                stopData = stopList[index - 1]
                            }
                            val stop = stopList[index - 1].stop
                            val finalStopId = stopId
                            val finalIndex = index
                            FavouriteRouteStop(finalStopId, co, finalIndex, stop, stopData.route, favouriteRoute.favouriteStopMode, favouriteRoute.favouriteId)
                        }
                    }
                } catch (e: Throwable) {
                    e.printStackTrace()
                    return@mapNotNull null
                } finally {
                    onRouteProcessed()
                }
            }.distinctBy { it.similarityKey })
        }
        Shared.clearLookupRoute()
        val lastLookupRoutes = PREFERENCES!!.lastLookupRoutes
        val itr = lastLookupRoutes.listIterator(lastLookupRoutes.size)
        while (itr.hasPrevious()) {
            val lastLookupRoute = itr.previous()
            if (DATA!!.dataSheet.routeList.containsKey(lastLookupRoute.routeKey)) {
                Shared.addLookupRoute(lastLookupRoute)
            } else {
                itr.remove()
            }
        }
        setFavouriteStops(updateFavouriteStops, context)
        setFavouriteRouteGroups(updateFavouriteRoutes, context)
    }

    private suspend fun checkCatalogueManifest(baseUrl: String, canSkip: Boolean, refreshToken: Long?): LondonBusData.CatalogueManifest? =
        supervisorScope {
            val task = async(start = CoroutineStart.LAZY) {
                withTimeoutOrNull(10_000) { LondonBusData.getCatalogueManifest(baseUrl, refreshToken) }
            }
            if (canSkip) {
                catalogueManifestTask.value = task
                state.value = State.UPDATE_CHECKING
            }
            try {
                runCatching { task.await() }.getOrNull()
            } finally {
                catalogueManifestTask.value = null
            }
        }

    private fun loadLondonCatalogue(context: AppContext, suppressUpdateCheck: Boolean, forceDownload: Boolean = false) {
        CoroutineScope(Dispatchers.IO).launch(start = CoroutineStart.UNDISPATCHED) {
            if (forceDownload) {
                londonCatalogueLock.lock()
                forcedCatalogueDownloadQueued.value = false
            } else if (!londonCatalogueLock.tryLock()) {
                return@launch
            }
            if (!suppressUpdateCheck) lastUpdateCheckHolder.set(currentTimeMillis())
            state.value = State.LOADING
            try {
                yield()
                if (PREFERENCES == null) loadPreferences(context)
                val firstLoad = DATA == null
                val previous = DATA ?: if (LONDON_DATA_FILE_NAME in context.listFiles()) {
                    runCatching {
                        LondonCatalogue.decode(JsonIgnoreUnknownKeys.decodeFromStringReadChannel<JsonObject>(context.readTextFile(LONDON_DATA_FILE_NAME)))
                    }.getOrNull()
                } else {
                    null
                }
                DATA = previous
                val baseUrl = context.londonCatalogueBaseUrl
                val refreshToken = if (forceDownload) currentTimeMillis() else null
                val manifest = if (baseUrl != null && (!suppressUpdateCheck || previous == null)) {
                    checkCatalogueManifest(baseUrl, canSkip = !forceDownload && previous != null, refreshToken = refreshToken)
                } else {
                    null
                }
                val updated = if (baseUrl != null && manifest != null && (forceDownload || manifest.version != previous?.catalogueVersion)) {
                    updatePercentageState.value = 0F
                    state.value = State.UPDATING
                    runCatching {
                        withTimeout(45_000) {
                            LondonBusData.downloadCatalogue(baseUrl, manifest, refreshToken) { progress ->
                                if (progress.isFinite()) updatePercentageState.value = progress * 0.85F
                            }
                        }
                    }.getOrNull()
                } else {
                    null
                }
                if (updated != null) {
                    DATA = updated
                    objectCache.clear()
                    updatePercentageState.value = 0.85F
                }
                if (DATA != null && (firstLoad || updated != null)) {
                    val favourites = Shared.favoriteRouteStops.value.sumOf { it.favouriteRouteStops.size }
                    var processed = 0
                    reconcileCataloguePreferences(context) {
                        if (updated != null && favourites > 0) {
                            processed++
                            updatePercentageState.value = 0.85F + 0.12F * processed / favourites
                        }
                    }
                }
                if (updated != null) {
                    if (!readOnlyMode) {
                        context.writeTextFile(LONDON_DATA_FILE_NAME, Json, LondonCatalogue.serializer()) { LondonCatalogue.from(updated) }
                    }
                    updatePercentageState.value = 1F
                }
                if (!readOnlyMode && (firstLoad || updated != null)) {
                    try {
                        Splash.reloadEntries(DATA?.splashEntries, context)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                state.value = when {
                    forcedCatalogueDownloadQueued.value -> State.LOADING
                    DATA == null -> State.ERROR
                    else -> State.READY
                }
                londonCatalogueLock.unlock()
            }
        }
    }

    fun checkUpdate(context: AppContext, suppressUpdateCheck: Boolean) {
        loadLondonCatalogue(context, suppressUpdateCheck)
    }

    fun checkUpdateIfDue(context: AppContext) {
        if (!state.value.isProcessing && currentTimeMillis() - lastUpdateCheck > 30_000) {
            checkUpdate(context, suppressUpdateCheck = false)
        }
    }

    fun redownloadCatalogue(context: AppContext) {
        if (forcedCatalogueDownloadQueued.compareAndSet(false, true)) {
            loadLondonCatalogue(context, suppressUpdateCheck = false, forceDownload = true)
        }
    }

    fun getRouteKey(route: Route?): String? {
        return DATA!!.dataSheet.routeList.entries.asSequence()
            .filter{ (_, value) -> value == route }
            .firstOrNull()?.let { (key) -> key }
    }

    fun findRouteByKey(lookupKey: String, routeNumber: String?): Route? {
        var inputKey = lookupKey
        val exact = DATA!!.dataSheet.routeList[inputKey]
        if (exact != null) return exact
        inputKey = inputKey.lowercase()
        var nearestRoute: Route? = null
        var distance = Int.MAX_VALUE
        for ((key, route) in DATA!!.dataSheet.routeList.entries) {
            if (routeNumber == null || route.routeNumber.equals(routeNumber, ignoreCase = true)) {
                val editDistance = key.lowercase().editDistance(inputKey)
                if (editDistance < distance) {
                    nearestRoute = route
                    distance = editDistance
                }
            }
        }
        return nearestRoute
    }

    fun getStopById(stopId: String?): Stop? {
        return DATA!!.dataSheet.stopList[stopId]
    }

    fun getPossibleNextChar(input: String): PossibleNextCharResult {
        val result = mutableSetOf<Char>()
        var exactMatch = false
        for (routeNumber in DATA!!.dataSheet.routeNumberList) {
            if (routeNumber.startsWith(input)) {
                if (routeNumber.length > input.length) {
                    result.add(routeNumber[input.length])
                } else {
                    exactMatch = true
                }
            }
        }
        return PossibleNextCharResult(result, exactMatch)
    }

    @Immutable
    data class PossibleNextCharResult(val characters: Set<Char>, val hasExactMatch: Boolean)

    fun isPublicHoliday(date: LocalDate): Boolean {
        return date in getHolidays()
    }

    fun randomRoute(): Route {
        return DATA!!.dataSheet.routeList.let { it.values.elementAt(Random.nextInt(0, it.size)) }
    }

    fun randomStop(): Stop {
        return DATA!!.dataSheet.stopList.let { it.values.elementAt(Random.nextInt(0, it.size)) }
    }

    fun <T> findNearbyStopsBulk(items: Collection<T>, center: (T) -> Coordinates, radius: Double): List<NearbyStopSearchBulkResult<T>> {
        val results = mutableListOf<NearbyStopSearchBulkResult<T>>()
        for ((stopId, stop) in DATA!!.dataSheet.stopList) {
            var shortestDistance = Double.MAX_VALUE
            var shortestDistanceStopId: String? = null
            var shortestDistanceStop: Stop? = null
            var shortestDistanceItem: T? = null
            for (item in items) {
                val distance = stop.location.distance(center.invoke(item))
                if (distance < shortestDistance) {
                    shortestDistance = distance
                    shortestDistanceStopId = stopId
                    shortestDistanceStop = stop
                    shortestDistanceItem = item
                }
            }
            if (shortestDistance <= radius && shortestDistanceStop != null && shortestDistanceStopId != null && shortestDistanceItem != null) {
                results.add(NearbyStopSearchBulkResult(shortestDistanceStopId, shortestDistanceStop, shortestDistance, shortestDistanceItem))
            }
        }
        return results.sortedBy { it.distance }
    }

    fun findNearbyStops(center: Coordinates, radius: Double): List<NearbyStopSearchResult> {
        return DATA!!.dataSheet.stopList.asSequence()
            .map { (i, s) -> NearbyStopSearchResult(i, s, s.location.distance(center)) }
            .filter { it.distance <= radius }
            .sortedBy { it.distance }
            .toList()
    }

    fun findNearestStops(center: Coordinates, predicate: ((String, Stop) -> Boolean)? = null): NearbyStopSearchResult? {
        return DATA!!.dataSheet.stopList.asSequence()
            .runIfNotNull(predicate) { filter { (i, s) -> it.invoke(i, s) } }
            .map { (i, s) -> NearbyStopSearchResult(i, s, s.location.distance(center)) }
            .minByOrNull { it.distance }
    }

    fun findEquivalentStops(stopId: String, radius: Double = 0.1): List<NearbyStopSearchResult> {
        val location = DATA!!.dataSheet.stopList.getValue(stopId).location
        return findNearbyStops(location, radius).map { it.copy(distance = 0.0) }
    }

    data class NearbyStopSearchResult(val stopId: String, val stop: Stop, val distance: Double)
    data class NearbyStopSearchBulkResult<T>(val stopId: String, val stop: Stop, val distance: Double, val item: T)

    fun findRoutes(input: String, exact: Boolean): List<RouteSearchResultEntry> {
        return findRoutes(input, exact, true, { true }, { _, _, _ -> true })
    }

    fun findRoutes(input: String, exact: Boolean, predicate: (Route) -> Boolean): List<RouteSearchResultEntry> {
        return findRoutes(input, exact, true, predicate) { _, _, _ -> true }
    }

    fun findRoutes(input: String, exact: Boolean, coPredicate: (String, Route, Operator) -> Boolean): List<RouteSearchResultEntry> {
        return findRoutes(input, exact, true, { true }, coPredicate)
    }

    private fun findRoutes(input: String, exact: Boolean, sorted: Boolean = true, predicate: (Route) -> Boolean = { true }, coPredicate: (String, Route, Operator) -> Boolean = { _, _, _ -> true }): List<RouteSearchResultEntry> {
        val (routeKeys, comparator) = DATA!!.dataSheet.let { when {
            !sorted -> it.routeList.keys to null
            !exact || input.isEmpty() -> it.routeNumberFirstSortedRouteKeys.getCompletedOrNull() to routeComparatorRouteNumberFirst
            else -> it.standardSortedRouteKeys.getCompletedOrNull() to routeComparator
        } }
        val routeMatcher: (String) -> Boolean = if (exact) ({ it == input }) else ({ it.startsWith(input) })
        val londonQuery = if (!exact) normalizeLondonRouteSearch(input) else null
        val matchingRoutes: MutableMap<String, RouteSearchResultEntry> = linkedMapOf()
        for (key in routeKeys?: DATA!!.dataSheet.routeList.keys) {
            val data = DATA!!.dataSheet.routeList[key]!!
            val matches = if (londonQuery == null) {
                routeMatcher(data.routeNumber)
            } else {
                val operator = data.co.firstCo()
                if (operator?.isRail == true) {
                    operator.matchingRailSearchCode(londonQuery) != null
                } else {
                    normalizeLondonRouteSearch(data.routeNumber).startsWith(londonQuery)
                }
            }
            if (matches && predicate.invoke(data)) {
                val bound = data.bound
                val co = bound.keys.firstCo()?: continue
                if (!coPredicate.invoke(key, data, co)) continue
                val railListKey = data.londonRailListKey(co)
                val routeGroupKey = railListKey ?: data.routeGroupKey
                if (matchingRoutes.containsKey(routeGroupKey)) {
                    try {
                        val existingMatchingRoute = matchingRoutes[routeGroupKey]
                        val type = data.serviceType.toInt()
                        val matchingType = existingMatchingRoute!!.route!!.serviceType.toInt()
                        val replaceRail = railListKey != null &&
                            data.stops[co].orEmpty().size > existingMatchingRoute.route!!.stops[co].orEmpty().size
                        if (replaceRail || (railListKey == null && type < matchingType)) {
                            existingMatchingRoute.routeKey = key
                            existingMatchingRoute.route = data
                            existingMatchingRoute.co = co
                        }
                    } catch (_: NumberFormatException) {
                    }
                } else {
                    matchingRoutes[routeGroupKey] = RouteSearchResultEntry(key, data, co)
                }
            }
        }
        return if (routeKeys != null || comparator == null) {
            matchingRoutes.values.toList()
        } else {
            matchingRoutes.values.sortedWith(compareBy(comparator) { it.route!! })
        }
    }

    suspend fun getNearbyRoutes(origin: Coordinates, excludedRoutes: Map<Operator, Set<String>>, isInterchangeSearch: Boolean): NearbyRoutesResult {
        return getNearbyRoutes(origin, 0.3, excludedRoutes, isInterchangeSearch)
    }

    suspend fun getNearbyRoutes(origin: Coordinates, radius: Double, excludedRoutes: Map<Operator, Set<String>>, isInterchangeSearch: Boolean): NearbyRoutesResult {
        val sheet = DATA!!.dataSheet
        val routeKeysByStop = sheet.routeKeysByStopId.await()
        val nearbyStops: MutableList<StopInfo> = mutableListOf()
        var closestStop: Stop? = null
        var closestStopId: String? = null
        var closestDistance = Double.MAX_VALUE
        for ((stopId, entry) in sheet.stopList) {
            val location = entry.location
            val distance = origin.distance(location)
            if (distance < closestDistance) {
                closestStop = entry
                closestStopId = stopId
                closestDistance = distance
            }
            if (distance <= radius) {
                val operators = if (routeKeysByStop == null) {
                    stopId.identifyStopCo()
                } else {
                    routeKeysByStop[stopId].orEmpty()
                        .mapNotNull { (key, _) -> sheet.routeList[key]?.co?.firstCo() }.toSet()
                }
                for (co in operators) {
                    nearbyStops.add(StopInfo(stopId, entry, distance, co))
                }
            }
        }
        nearbyStops.sortBy { it.distance }
        val now = currentLocalDateTime()
        val nearbyRoutes: MutableMap<String, Pair<Array<RouteSearchResultEntry?>, MutableList<Route>?>> = mutableMapOf()
        val allStopsCache: MutableMap<String, List<StopData>> = mutableMapOf()
        for (nearbyStopOriginal in nearbyStops) {
            val stopId = nearbyStopOriginal.stopId
            for ((key, branchStopIndex) in DATA!!.dataSheet.routeKeysByStopId.await()[stopId].orEmpty()) {
                val data = DATA!!.dataSheet.routeList[key]!!
                val co = nearbyStopOriginal.co
                if (!data.co.contains(nearbyStopOriginal.co)) continue
                if (data.co.any { excludedRoutes[it]?.contains(data.routeNumber) == true }) continue
                val railListKey = data.londonRailListKey(co)
                val routeGroupKey = railListKey ?: data.routeGroupKey(co)
                val allStops = allStopsCache.getOrPut(routeGroupKey) { getAllStops(data.routeNumber, data.idBound(co), co) }
                val matchingRows = allStops.indexesOf { it.stopId == stopId }
                val busPassRow = if (co === Operator.BUSES && matchingRows.size > 1) {
                    val visits = data.stops[co].orEmpty().indexesOf(stopId).sorted()
                    val rows = londonBusStopRows(allStops, data, stopId)
                    rows.takeIf { it.size == visits.size }?.getOrNull(visits.indexOf(branchStopIndex))
                } else null
                val stopIndex = busPassRow ?: matchingRows.minByOrNull { (it - branchStopIndex).absoluteValue } ?: continue
                val nearbyStop = nearbyStopOriginal.copy(stopIndex = stopIndex + 1)
                if (!nearbyRoutes.containsKey(routeGroupKey)) {
                    nearbyRoutes[routeGroupKey] = arrayOfNulls<RouteSearchResultEntry?>(2) to mutableListOf()
                }
                val (existingNearbyRoutes, routeSet) = nearbyRoutes[routeGroupKey]!!
                if (railListKey != null) {
                    val existing = existingNearbyRoutes[0]
                    val existingDistance = existing?.stopInfo?.distance
                    if (existingDistance == null || nearbyStop.distance < existingDistance ||
                        (nearbyStop.distance == existingDistance &&
                            data.stops[co].orEmpty().size > existing.route?.stops?.get(co).orEmpty().size)
                    ) {
                        existingNearbyRoutes[0] = RouteSearchResultEntry(key, data, co, nearbyStop, origin, isInterchangeSearch)
                    }
                    continue
                }
                routeSet!!.apply {
                    if (!contains(data)) {
                        add(data)
                        if (size > 1) {
                            val status = currentBranchStatus(now) { null }
                            sortWith(compareByDescending<Route> { status[it]?.activeness?: 0 }.thenBy { it.serviceType.toIntOrElse(Int.MAX_VALUE) })
                        }
                    }
                }
                val routeSetActive = routeSet.first()
                val middleIndex = routeSetActive.getCircularPivotIndex(allStops)
                if (routeSetActive == data) {
                    if (!routeSetActive.isCircular || stopIndex + 1 < middleIndex) {
                        val existingNearbyRoute = existingNearbyRoutes[0]
                        if (existingNearbyRoute == null) {
                            existingNearbyRoutes[0] = RouteSearchResultEntry(key, data, co, nearbyStop, origin, isInterchangeSearch)
                        } else {
                            val match = (existingNearbyRoute.stopInfo!!.distance > nearbyStop.distance || existingNearbyRoute.route != routeSetActive)
                            if (match) {
                                existingNearbyRoute.routeKey = key
                                existingNearbyRoute.stopInfo = nearbyStop
                                existingNearbyRoute.route = data
                                existingNearbyRoute.co = co
                                existingNearbyRoute.origin = origin
                                existingNearbyRoute.isInterchangeSearch = isInterchangeSearch
                            }
                        }
                        if (!routeSetActive.isCircular) {
                            existingNearbyRoutes[1] = null
                        }
                    } else {
                        val existingNearbyRoute = existingNearbyRoutes[1]
                        if (existingNearbyRoute == null) {
                            existingNearbyRoutes[1] = RouteSearchResultEntry(key, data, co, nearbyStop, origin, isInterchangeSearch)
                        } else {
                            val match = (existingNearbyRoute.stopInfo!!.distance > nearbyStop.distance || existingNearbyRoute.route != routeSetActive)
                            if (match) {
                                existingNearbyRoute.routeKey = key
                                existingNearbyRoute.stopInfo = nearbyStop
                                existingNearbyRoute.route = data
                                existingNearbyRoute.co = co
                                existingNearbyRoute.origin = origin
                                existingNearbyRoute.isInterchangeSearch = isInterchangeSearch
                            }
                        }
                    }
                }
            }
        }
        if (nearbyRoutes.isEmpty()) {
            return NearbyRoutesResult(emptyList(), closestStop!!, closestStopId!!, closestDistance, origin)
        }
        val londonTime = currentLocalDateTime()
        val hour = londonTime.hour
        val isNight = hour in 1..4
        val weekday = londonTime.dayOfWeek
        val date = londonTime.date
        val isHoliday = weekday == DayOfWeek.SATURDAY || weekday == DayOfWeek.SUNDAY || isPublicHoliday(date)
        val nightRouteByTimetable = buildMap {
            for ((ks, v) in nearbyRoutes.values) {
                for (k in ks) {
                    if (k != null && k.route!!.londonRailListKey(k.co) == null) {
                        val routeNumber = k.route!!.routeNumber
                        getOrPut(k.routeKey) {
                            calculateServiceTimeCategory(routeNumber, k.co) { v!!.createTimetable(null) { null }.getServiceTimeCategory() }.night
                        }
                    }
                }
            }
        }
        return NearbyRoutesResult(nearbyRoutes.values.asSequence()
            .flatMap { it.first.asSequence().filterNotNull() }
            .sortedWith(compareBy<RouteSearchResultEntry> { a ->
                val route = a.route!!
                val routeNumber = route.routeNumber
                val bound = route.bound
                val pa = routeNumber[0].toString()
                val sa = routeNumber[routeNumber.length - 1].toString()
                var na = routeNumber.remove("[^0-9]".toRegex()).toIntOrElse()
                if (nightRouteByTimetable[a.routeKey] == true) {
                    na -= (if (isNight) 1 else -1) * 10000
                }
                if (sa == "S" && routeNumber != "89S" && routeNumber != "796S") {
                    na += 3000
                }
                if (!isHoliday && (pa == "R" || sa == "R")) {
                    na += 100000
                }
                na
            }
            .thenBy { a -> a.route!!.routeNumber }
            .thenBy { a -> a.route!!.serviceType.toIntOrElse() }
            .thenBy { a -> a.co }
            .thenBy { a ->
                val route = a.route!!
                val bound = route.bound
                -10
            }
            .thenByDescending { a -> a.route!!.bound[a.co] })
            .distinctBy { it.uniqueKey }
            .toList(), closestStop!!, closestStopId!!, closestDistance, origin)
    }

    @Immutable
    data class NearbyRoutesResult(
        val result: List<RouteSearchResultEntry>,
        val closestStop: Stop,
        val closestStopId: String,
        val closestDistance: Double,
        val origin: Coordinates
    )

    @Immutable
    data class AllBranchRoutesSearchParameters(
        val routeNumber: String,
        val bound: String,
        val co: Operator,

    )

    fun getAllBranchRoutesBulk(parameters: List<AllBranchRoutesSearchParameters>): List<List<Route>> {
        return try {
            val lists: Array<MutableList<Route>> = Array(parameters.size) { mutableListOf() }
            val routes = DATA!!.dataSheet.routeList.values
            val railBounds = routes.mapNotNull { route ->
                val operator = route.co.firstCo() ?: return@mapNotNull null
                route.londonRailGroup(operator)?.let { (operator to route.idBound(operator)) to it }
            }.toMap()
            val railGroups = parameters.map { railBounds[it.co to it.bound] }
            for (route in routes) {
                for (i in parameters.indices) {
                    val (routeNumber, bound, co) = parameters[i]
                    if (routeNumber == route.routeNumber && route.co.contains(co)) {
                        val railGroup = railGroups[i]
                        val match = if (railGroup == null) bound == route.bound[co]
                            else railGroup == route.londonRailGroup(co)
                        if (match) {
                            lists[i].add(route)
                        }
                    }
                }
            }
            buildList {
                for (i in parameters.indices) {
                    val co = parameters[i].co
                    val list = lists[i]
                    list.sortBy { it.serviceType.toIntOrElse(Int.MAX_VALUE) }
                    add(list.distinctBy { it.stops[co] })
                }
            }
        } catch (e: Throwable) {
            throw RuntimeException("Error occurred while getting branch routes for ${parameters.size} routes: ${e.message}", e)
        }
    }

    fun getAllBranchRoutes(routeNumber: String, bound: String, co: Operator): List<Route> {
        return try {
            getAllBranchRoutesBulk(listOf(element = AllBranchRoutesSearchParameters(routeNumber, bound, co))).first()
        } catch (e: Throwable) {
            throw RuntimeException("Error occurred while getting branch routes for $routeNumber, $bound, $co: ${e.message}", e)
        }
    }

    fun hasDailyLondonBusService(route: Route): Boolean {
        val operator = Operator.BUSES
        val bound = route.idBound(operator)
        return cache("hasDailyLondonBusService", DATA?.catalogueVersion, route.routeNumber, bound) {
            hasDailyAroundTheClockService(
                getAllBranchRoutes(route.routeNumber, bound, operator).mapNotNull { it.firstStopTimetable }
            )
        }
    }

    fun getLondonRailEndpoints(route: Route, co: Operator, stopId: String? = null): Pair<String, String>? {
        val group = route.londonRailListKey(co) ?: return null
        val branches = cache("getLondonRailListBranches", DATA?.catalogueVersion, group) {
            getAllBranchRoutes(route.routeNumber, route.idBound(co), co)
        }
        if (branches.size < 2) return null
        val paths = branches.map { it.stops[co].orEmpty() }
        val serving = if (stopId == null) paths else paths.filter { stopId in it }
        if (serving.isEmpty()) return null
        val departures = serving.filter { stopId == null || it.indexOf(stopId) < it.lastIndex }.ifEmpty { serving }
        fun stopNames(ids: List<String>): String = ids.distinct()
            .mapNotNull { getStopById(it)?.name?.en }.distinct().joinToString(" / ")
        val starts = departures.mapNotNull { it.firstOrNull() }
        val ends = departures.mapNotNull { it.lastOrNull() }
        return stopNames(starts) to stopNames(ends)
    }

    fun getAllStops(routeNumber: String, bound: String, co: Operator): List<StopData> {
        return cache("getAllStops", routeNumber, bound, co) {
            try {
                val branches = getAllBranchRoutes(routeNumber, bound, co)
                val stopList = DATA!!.dataSheet.stopList
                val lists: MutableList<BranchData> = mutableListOf()
                for (route in branches) {
                    val localStops: MutableBranchedList<String, StopData, Route> = MutableBranchedList(route)
                    val stops = route.stops[co]
                    val serviceType = route.serviceType.toIntOrElse(1)
                    for (stopId in stops!!) {
                        localStops.add(stopId, StopData(stopId, serviceType, stopList[stopId]!!, route))
                    }
                    lists.add(BranchData(localStops, route, serviceType, co))
                }
                if (lists.isEmpty()) {
                    emptyList()
                } else {
                    val stopBranches = branches.asSequence()
                        .flatMap { it.stops[co].orEmpty() }
                        .associateWith { s -> branches.filterToSet { it.stops[co]?.contains(s) == true } }
                    val mergedStopIds = mutableMapOf<String, MutableMap<String, MutableSet<Route>>>()
                    lists.sortWith(naturalOrder())
                    val result: MutableBranchedList<String, StopData, Route> = MutableBranchedList(
                        branchId = lists.first().branchedList.branchId,
                        conflictResolve = { a, b -> if (a.serviceType > b.serviceType) b else a },
                        equalityPredicate = { (a, _, aRoute), (b, _, bRoute) ->
                            val sameStation = !co.isRail && co !== Operator.RAIL_REPLACEMENT_BUS && stopList[a]?.name == stopList[b]?.name
                            (a == b || (sameStation && stopBranches[a].orEmpty().intersect(stopBranches[b].orEmpty()).isEmpty())).apply {
                                if (this) {
                                    mergedStopIds.getOrPut(a) { mutableMapOf() }.apply {
                                        getOrPut(a) { mutableSetOf() }.addAll(aRoute)
                                        getOrPut(b) { mutableSetOf() }.addAll(bRoute)
                                    }
                                    mergedStopIds.getOrPut(b) { mutableMapOf() }.apply {
                                        getOrPut(a) { mutableSetOf() }.addAll(aRoute)
                                        getOrPut(b) { mutableSetOf() }.addAll(bRoute)
                                    }
                                }
                            }
                        }
                    )
                    val isMainBranchCircular = lists.first().branchedList.branchId.isCircular
                    for ((first) in lists) {
                        result.merge(first, isMainBranchCircular || !first.branchId.isCircular)
                    }
                    result.asSequenceWithBranchIds()
                        .map { (f, s) ->
                            f.copy(
                                branchIds = s,
                                mergedStopIds = mergedStopIds[f.stopId]?.asSequence()
                                    ?.sortedBy { (k) -> stopBranches[k]?.minOf { branches.indexOf(it) } }
                                    ?.associate { (k, v) -> k to v.sortedBy { branches.indexOf(it) } }
                                    ?: f.mergedStopIds
                            )
                        }
                        .toList()
                        .let { stops ->
                            val ordered = if (co == Operator.ELIZABETH) orderElizabethTermini(stops, co) else stops
                            if (co.isRail) compactLondonRailStops(ordered, co, branches) else ordered
                        }
                }
            } catch (e: Throwable) {
                throw RuntimeException("Error occurred while getting stops for $routeNumber, $bound, $co: ${e.message}", e)
            }
        }
    }

    private fun orderElizabethTermini(stops: List<StopData>, operator: Operator): List<StopData> = buildList {
        addAll(stops)
        for ((surfaceId, throughId) in elizabethSurfaceToThroughStation) {
            val surface = indexOfFirst { it.stopId == surfaceId }
            if (surface < 0 || none { it.stopId == throughId }) continue
            val terminal = removeAt(surface)
            var lower = 0
            var upper = size
            for (branch in terminal.branchIds) {
                val ids = branch.stops[operator].orEmpty()
                val position = ids.indexOf(surfaceId)
                val previous = indexOfFirst { it.stopId == ids.getOrNull(position - 1) }
                val next = indexOfFirst { it.stopId == ids.getOrNull(position + 1) }
                if (previous >= 0) lower = maxOf(lower, previous + 1)
                if (next >= 0) upper = minOf(upper, next)
            }
            val through = indexOfFirst { it.stopId == throughId }
            // Prefer the side of the through station that faces the branch junction.
            val adjacent = if (lower == 0) through + 1 else through
            val insertion = if (lower <= upper) adjacent.coerceIn(lower, upper) else surface
            add(insertion, terminal)
        }
    }

    @Immutable
    data class BranchData(
        val branchedList: MutableBranchedList<String, StopData, Route>,
        val route: Route,
        val serviceType: Int,
        val co: Operator
    ): Comparable<BranchData> {
        companion object {
            val COMPARATOR = compareBy<BranchData> { !it.route.isCircular }
                .thenBy { it.serviceType }
                .thenBy { it.route.stops[it.co]?.size?: 0 }
        }
        override fun compareTo(other: BranchData): Int {
            return COMPARATOR.compare(this, other)
        }
    }

    @Immutable
    data class StopData(
        val stopId: String,
        val serviceType: Int,
        val stop: Stop,
        val route: Route,
        val branchIds: Set<Route> = emptySet(),
        val mergedStopIds: Map<String, List<Route>> = mapOf(stopId to listOf(route))
    )

    data class LocationSearchEntry(
        val name: LocalizedText,
        val address: LocalizedText,
        val district: LocalizedText,
        private val locationProvider: suspend () -> Coordinates
    ) {
        val displayAddress by lazy { LocalizedText(

            en = address.en.let { if (it.isEmpty()) "" else "$it, " } + district.en
        ) }
        @Volatile
        private var locationCache: Coordinates? = null
        fun resolveLocation(): Deferred<Coordinates> {
            if (locationCache != null) return CompletableDeferred(locationCache!!)
            return CoroutineScope(Dispatchers.IO).async { locationProvider.invoke().apply { locationCache = this } }
        }
    }

    fun searchLocation(query: String): Deferred<List<LocationSearchEntry>> {
        return CoroutineScope(Dispatchers.IO).async {
            val term = query.trim()
            if (term.isEmpty()) return@async emptyList()
            return@async DATA?.dataSheet?.stopList.orEmpty().asSequence()
                .filter { (id, stop) -> id.equals(term, ignoreCase = true) || stop.name.en.contains(term, ignoreCase = true) }
                .sortedBy { (_, stop) -> stop.name.en }
                .map { (_, stop) ->
                    val label = stop.remark?.en.orEmpty()
                    LocationSearchEntry(stop.name, LocalizedText.EMPTY, label.asLocalizedText()) { stop.location }
                }
                .toList()
        }
    }

    @Immutable
    data class TimeBetweenStopResult(val averageInterval: Int, val currentHourlyInterval: Int? = null) {
        companion object {
            val NOT_AVAILABLE: TimeBetweenStopResult = TimeBetweenStopResult(-1)
            val LOADING: TimeBetweenStopResult = TimeBetweenStopResult(Int.MAX_VALUE)
        }
        constructor(averageInterval: Double, currentHourlyInterval: Double? = null):
                this(averageInterval.roundToInt(), currentHourlyInterval?.roundToInt())
        val isLoading: Boolean = averageInterval >= Int.MAX_VALUE
        val interval: Int? = if (isLoading) null else (currentHourlyInterval?: averageInterval)
    }

    fun getRouteWaypoints(route: Route, context: AppContext): Deferred<RouteWaypoints> {
        val routeNumber = route.routeNumber
        val co = route.co.firstCo()!!
        val stopIds = route.stops.getValue(co)
        val stops = stopIds.map { it.asStop(context)!! }
        val locations = stops.map { it.location }
        return CoroutineScope(Dispatchers.IO).async {
            if (!co.isLondonTransport) {
                return@async RouteWaypoints(routeNumber, co, stopIds, stops, listOf(locations), false)
            }
            val bound = route.idBound(co)
            if (co.isTrain) {
                val geometry = LondonBusWaypoints.getRailSegments(context.londonCatalogueBaseUrl, routeNumber, bound.substringAfter(':', ""), locations)
                if (geometry != null) {
                    return@async RouteWaypoints(
                        routeNumber, co, stopIds, stops, geometry.paths, true,
                        usesOpenStreetMap = geometry.usesOpenStreetMap
                    )
                }
            }
            if (co === Operator.RAIL_REPLACEMENT_BUS) {
                val paths = getRouteKey(route)?.let {
                    LondonBusWaypoints.getReplacementBusPaths(context.londonCatalogueBaseUrl, it, locations)
                }
                return@async RouteWaypoints(routeNumber, co, stopIds, stops, paths ?: listOf(locations), paths != null)
            }
            val path = LondonBusWaypoints.get(routeNumber, bound.substringBefore(':'), locations)
            RouteWaypoints(routeNumber, co, stopIds, stops, listOf(path ?: locations), path != null)
        }
    }

    suspend fun getAppAlerts(): AppAlert? = withTimeoutOrNull(10000.milliseconds) {
        getJSONResponse<AppAlert>("https://app-alerts.londontransporteta.co.uk/alert.json")
    }

    @Immutable
    data class NextBusPosition(
        val routeNumber: String,
        val stopId: String,
        val timeToStop: Long,
        val type: NextBusStatusType,
        val stopsCount: Int
    )

    enum class NextBusStatusType {
        ARRIVING, DEPARTING
    }

    @Immutable
    class NextBusPositionQueryTask(task: suspend () -> NextBusPosition?): QueryTask<NextBusPosition?>(null, task)

    fun findNextBusPosition(stopId: String, stopIndex: Int, co: Operator, route: Route, stopsList: List<StopData>, context: AppContext, options: EtaQueryOptions? = null): NextBusPositionQueryTask {
        if (!co.isBus || co === Operator.RAIL_REPLACEMENT_BUS) return NextBusPositionQueryTask { null }
        val startingIndex = stopsList
            .indexesOf { it.stopId == stopId }
            .minByOrNull { (it - stopIndex).absoluteValue }
            ?: return NextBusPositionQueryTask { null }
        val endingIndex = stopsList.indexOfFirst { it.branchIds.contains(route) }
        return NextBusPositionQueryTask {
            var previousStopTimeRounded = Long.MAX_VALUE
            var previousStopTime = previousStopTimeRounded.toDouble()
            var previousStop: String? = null
            var previousStopIndex = Int.MAX_VALUE
            var type = NextBusStatusType.ARRIVING
            var etaAtThisStop: Double? = null
            var stopsCount = -1
            for (i in startingIndex downTo endingIndex) {
                val stopData = stopsList[i]
                if (!stopData.branchIds.contains(route)) continue
                val result = buildEtaQuery(stopData.stopId, i, co, route, context, options).query().rawLines[1]
                if (i == startingIndex) {
                    etaAtThisStop = result?.eta
                }
                if (result != null && result.etaRounded > 0 && result.eta <= previousStopTime) {
                    previousStopTime = result.eta
                    previousStopTimeRounded = result.etaRounded
                    previousStop = stopData.stopId
                    previousStopIndex = i
                    if (i <= endingIndex) {
                        type = NextBusStatusType.DEPARTING
                    }
                    stopsCount++
                } else {
                    break
                }
            }
            previousStop
                ?.takeIf {
                    if (etaAtThisStop != null) {
                        val timeToStop = LondonJourneyTimes.between(co, route, stopsList, previousStopIndex, startingIndex, currentLocalDateTime().hour, context).interval?.takeIf { it >= 0 }
                        if (timeToStop != null) {
                            val time = (timeToStop / 60) + previousStopTimeRounded
                            time <= (etaAtThisStop + (etaAtThisStop * 0.25).coerceAtLeast(5.0))
                        } else {
                            true
                        }
                    } else {
                        true
                    }
                }
                ?.let { NextBusPosition(route.routeNumber, it, previousStopTimeRounded, type, stopsCount) }
        }
    }

    @Immutable
    data class EtaQueryOptions(
        val selectedBranch: Route? = null,
        val elizabethLineStationBoard: Boolean = false
    )

    fun buildEtaQuery(stopId: String, stopIndex: Int, co: Operator, route: Route, context: AppContext, options: EtaQueryOptions? = null): ETAQueryTask =
        buildEtaQuery(stopId, stopIndex, co, route, context, options, deferBusPositions = false)

    fun buildLiveEtaQuery(stopId: String, stopIndex: Int, co: Operator, route: Route, context: AppContext, options: EtaQueryOptions? = null): ETAQueryTask =
        buildEtaQuery(stopId, stopIndex, co, route, context, options, deferBusPositions = true)

    private fun buildEtaQuery(
        stopId: String, stopIndex: Int, co: Operator, route: Route, context: AppContext,
        options: EtaQueryOptions?, deferBusPositions: Boolean
    ): ETAQueryTask {
        val errorResult: ETAQueryResult by lazy {
            val restrictionType = if (context is AppActiveContext) BackgroundRestrictionType.NONE else context.currentBackgroundRestrictions()
            ETAQueryResult.connectionError(restrictionType, co)
        }
        return ETAQueryTask(errorResult) {
            context.logFirebaseEvent("eta_query", AppBundle().apply {
                putString("by_stop", stopId + "," + stopIndex + "," + route.routeNumber + "," + co.name + "," + route.bound[co])
                putString("by_bound", route.routeNumber + "," + co.name + "," + route.bound[co])
                putString("by_route", route.routeNumber + "," + co.name)
            })
            try {
                if (!co.isLondonTransport) error("Live arrivals are unavailable for ${co.name}")
                val branch = options?.selectedBranch?.takeIf {
                    co === Operator.BUSES && it.routeNumber == route.routeNumber &&
                        it.idBound(co) == route.idBound(co) && stopId in it.stops[co].orEmpty()
                } ?: route
                if (co === Operator.RAIL_REPLACEMENT_BUS) {
                    etaQueryReplacementBus(stopId, stopIndex, route, deferBusPositions)
                } else {
                    etaQueryLondon(stopId, stopIndex, co, branch, options, deferBusPositions)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                e.printStackTrace()
                val restrictionType = if (context is AppActiveContext) BackgroundRestrictionType.NONE else context.currentBackgroundRestrictions()
                ETAQueryResult.connectionError(restrictionType, co)
            }
        }
    }

    private fun replacementBranches(route: Route): List<Route> {
        val co = Operator.RAIL_REPLACEMENT_BUS
        return getAllBranchRoutes(route.routeNumber, route.idBound(co), co).ifEmpty { listOf(route) }
    }

    fun replacementBusOperatingDays(route: Route): String? {
        val co = Operator.RAIL_REPLACEMENT_BUS
        if (co !in route.co) return null
        val now = currentLocalDateTime()
        val today = now.date.toString()
        val yesterday = LocalDate.fromEpochDays(now.date.toEpochDays() - 1).toString()
        val overnightMinute = 1440 + now.hour * 60 + now.minute
        val dates = replacementBranches(route)
            .flatMap { branch ->
                branch.replacementTimetable.entries.filter { (day, stops) ->
                    day >= today || (day == yesterday && stops.any { times -> times.any { it >= overnightMinute } })
                }.map { it.key }
            }
            .distinct().sorted().map(LocalDate::parse)
        if (dates.isEmpty()) return "No upcoming service"
        val labels = dates.take(3).joinToString(", ", transform = ::busTimetableDateLabel)
        return if (dates.size > 3) "$labels +${dates.size - 3} more" else labels
    }

    fun replacementBusTimetable(route: Route, rowIndex: Int, stopId: String): List<LondonBusTimetables.Schedule> {
        val co = Operator.RAIL_REPLACEMENT_BUS
        val bound = route.idBound(co)
        return cache("replacementBusTimetable", DATA?.catalogueVersion, route.routeNumber, bound, rowIndex, stopId) {
            val rows = getAllStops(route.routeNumber, bound, co)
            val timesByDay = mutableMapOf<String, MutableSet<Int>>()
            for (branch in replacementBranches(route)) {
                val stops = branch.stops[co].orEmpty()
                val branchRows = rows.indices.filter { branch in rows[it].branchIds }
                val index = branchRows.indexOf(rowIndex).takeIf {
                    branchRows.size == stops.size && stops.getOrNull(it) == stopId
                } ?: stops.indices.singleOrNull { stops[it] == stopId } ?: continue

                for ((day, departures) in branch.replacementTimetable) {
                    timesByDay.getOrPut(day) { mutableSetOf() }.addAll(departures.getOrNull(index).orEmpty())
                }
            }
            timesByDay.entries.sortedBy { it.key }.map { (day, times) ->
                val date = LocalDate.parse(day)
                LondonBusTimetables.Schedule(busTimetableDateLabel(date), times.sorted(), emptyList(), date)
            }
        }
    }

    private suspend fun etaQueryReplacementBus(stopId: String, stopIndex: Int, route: Route, deferBusPositions: Boolean): ETAQueryResult {
        val co = Operator.RAIL_REPLACEMENT_BUS
        val branches = replacementBranches(route)
        val timetable = replacementBusTimetable(route, stopIndex - 1, stopId)
        val now = currentEpochSeconds
        val today = currentLocalDateTime().date.toEpochDays()
        val horizon = 120 * 60L
        val scheduled = timetable.asSequence().flatMap { schedule ->
            val day = schedule.operatingDate?.toEpochDays()
            if (day == null || day !in (today - 1)..(today + 1)) emptySequence() else {
                schedule.departures.asSequence().map { time ->
                    val date = LocalDate.fromEpochDays(day + time / 1440)
                    LocalDateTime(date, LocalTime(time / 60 % 24, time % 60)).toInstant(londonTimeZone).epochSeconds
                }
            }
        }.filter { it - now in -horizon..horizon }.distinct().sorted().toList()
        val direction = route.idBound(co).substringBefore(':')
        val line = branches.mapNotNull { it.replacementLiveLine }.distinct().singleOrNull()
        val predictions = if (line == null || scheduled.isEmpty()) emptyList() else {
            try {
                withTimeoutOrNull(4_000L) {
                    LondonBusData.getBusArrivals(
                        line, stopId, direction, stopIndex, londonBusStopPasses(route, co)[stopId].orEmpty(),
                        londonBusOriginsAtStop(branches, co, stopId), resolvePositions = !deferBusPositions
                    ) { londonDestinationsAtStop(route, co, it) }
                }.orEmpty()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                emptyList()
            }
        }
        if (line != null && predictions.isNotEmpty()) {
            return formatLondonBusArrivals(line, direction, predictions, route, stopIndex, now, co, deferBusPositions)
        }

        val lines = scheduled.asSequence().dropWhile { it < now }.take(4)
            .mapIndexed { index, time -> index + 1 to formatLondonBusTime(route.routeNumber, time, now, scheduled = true) }
            .toMap()
        return ETAQueryResult.result(false, co, lines.ifEmpty { mapOf(1 to ETALineEntry.textEntry("No upcoming scheduled departures")) })
    }

    private suspend fun etaQueryLondon(
        stopId: String, stopIndex: Int, co: Operator, route: Route, options: EtaQueryOptions?,
        deferBusPositions: Boolean
    ): ETAQueryResult {
        val direction = route.idBound(co).substringBefore(':')
        val downstreamByStop = mutableMapOf<String, MutableSet<List<String>>>()
        val combinedElizabethBoard = co == Operator.ELIZABETH && options?.elizabethLineStationBoard == true
        val branches = if (!co.isTrain || route.londonRailGroup(co) == null) listOf(route) else {
            getAllBranchRoutes(route.routeNumber, route.idBound(co), co)
        }
        val predictions = if (co.isTrain) {
            var isBranchTerminus = false
            val originStops = mutableSetOf<String>()
            val throughStops = mutableSetOf<String>()
            for (branch in branches) {
                val stops = branch.stops[co].orEmpty()
                val index = (stopIndex - 1).takeIf { stops.getOrNull(it) == stopId }
                    ?: stops.indexOf(stopId)
                if (index < 0) continue
                if (index == stops.lastIndex) {
                    isBranchTerminus = true
                } else {
                    val station = stops[index]
                    if (index == 0) originStops.add(station) else throughStops.add(station)
                    downstreamByStop.getOrPut(station) { mutableSetOf() }.add(stops.drop(index + 1))
                }
            }
            if (isBranchTerminus && downstreamByStop.isEmpty()) {
                return ETAQueryResult.result(
                    isRailEndOfLine = true,
                    nextCo = co,
                    lines = mapOf(1 to ETALineEntry.textEntry(route.endOfLineText[Shared.language]))
                )
            }
            LondonBusData.mergeRailArrivals(downstreamByStop.flatMap { (station, paths) ->
                val destinations = paths.flatten().toSet()
                val index = londonDestinationsAtStop(route, co, station)
                val destinationsInOtherDirections = index.otherDirections(direction)
                val platformGroup = if (co == Operator.ELIZABETH) elizabethStationPlatformGroup(station) else null
                fun matchesPlatform(arrival: LondonBusData.Arrival): Boolean {
                    if (platformGroup == null) return true
                    val actual = arrival.elizabethPlatformGroup()
                    // TfL publishes the same predictions against both stop IDs at these stations.
                    // Show unconfirmed trains at either stop, and only once on the combined board.
                    return actual == platformGroup ||
                        (actual == null && (!combinedElizabethBoard || platformGroup == ElizabethPlatformGroup.THROUGH))
                }
                val showTerminusArrivals = co.modeLabel == "LU" && station in originStops &&
                    station !in throughStops && destinationsInOtherDirections.isEmpty()
                val arrivals = LondonBusData.getArrivals(
                    route.routeNumber, station, direction, destinations, destinationsInOtherDirections,
                    showTerminusArrivals = showTerminusArrivals, destinationNames = index.stopsByName,
                    canReachVia = if (co.modeLabel == "LU") { arrival ->
                        val via = LondonBusData.destinationNameKey(co.londonViaLabel(arrival.via))
                        destinations.any { viaStop ->
                            viaStop !in destinationsInOtherDirections &&
                                getStopById(viaStop)?.name?.en?.let(LondonBusData::destinationNameKey) == via &&
                                londonDestinationsAtStop(route, co, viaStop).stopsByDirection.values.any {
                                    arrival.destinationId in it
                                }
                        }
                    } else null
                )
                if (platformGroup != null) {
                    val departures = withTimeoutOrNull(2_000L) {
                        LondonBusData.getRailDepartures(
                            route.routeNumber, station, direction, destinations, destinationsInOtherDirections, index.stopsByName
                        )
                    }.orEmpty()
                    return@flatMap LondonBusData.mergeRailDepartureSources(arrivals, departures).filter(::matchesPlatform)
                }
                val matchingArrivals = arrivals.filter(::matchesPlatform)
                val mode = co.modeLabel
                val now = currentEpochSeconds
                if (mode != "LO" && mode != "EL" || matchingArrivals.any { it.expectedArrival >= now }) {
                    return@flatMap matchingArrivals
                }
                val departures = LondonBusData.getRailDepartures(
                    route.routeNumber, station, direction, destinations, destinationsInOtherDirections, index.stopsByName
                )
                LondonBusData.mergeRailDepartureSources(matchingArrivals, departures)
            }, DATA?.railSameTrackPlatforms.orEmpty())
        } else if (co === Operator.BUSES) {
            val passes = londonBusStopPasses(route)[stopId].orEmpty()
            val busBranches = londonBusBranches(route, co).ifEmpty { listOf(route) }
            val busArrivals = LondonBusData.getBusArrivals(
                route.routeNumber, stopId, direction, stopIndex, passes, londonBusOriginsAtStop(busBranches, co, stopId),
                resolvePositions = !deferBusPositions
            ) {
                londonDestinationsAtStop(route, co, it)
            }
            return formatLondonBusArrivals(
                route.routeNumber, direction, busArrivals, route, stopIndex, currentEpochSeconds, co, deferBusPositions
            )
        } else {
            LondonBusData.getArrivals(route.routeNumber, stopId, direction)
        }
        val skippedStops = if (combinedElizabethBoard) {
            predictions.take(4).groupBy { it.stopId }.flatMap { (station, arrivals) ->
                val paths = downstreamByStop[station].orEmpty()
                val stationDepartures = if (arrivals.any { it.scheduledDeparture == null }) {
                    withTimeoutOrNull(2_000L) {
                        val index = londonDestinationsAtStop(route, co, station)
                        LondonBusData.getRailDepartures(
                            route.routeNumber, station, direction, paths.flatten().toSet(),
                            index.otherDirections(direction), index.stopsByName
                        )
                    }.orEmpty()
                } else {
                    emptyList()
                }
                NationalRailDepartures.skippedElizabethLineStops(station, arrivals, stationDepartures, paths)
                    .entries
            }.associate { (arrival, stops) ->
                arrival to stops.mapNotNull { getStopById(it)?.name?.en }.takeIf { it.size == stops.size }.orEmpty()
            }
        } else {
            emptyMap()
        }
        val now = currentEpochSeconds
        val branchPaths = if (co.isTrain) branches.map { it.stops[co].orEmpty() } else emptyList()
        val branchStops = branchPaths.flatten().toSet()
        val lines = predictions.mapIndexed { index, prediction ->
            val entry = if (co.isTrain) {
                formatLondonTrainArrival(
                    prediction, route, co, now, downstreamByStop[prediction.stopId].orEmpty(),
                    branchPaths, branchStops, skippedStops[prediction].orEmpty(),
                    platformUnconfirmed = co == Operator.ELIZABETH &&
                        elizabethStationPlatformGroup(prediction.stopId) != null && prediction.elizabethPlatformGroup() == null
                )
            } else {
                formatLondonBusArrival(prediction, route, stopIndex, now)
            }
            index + 1 to entry
        }.toMap()
        return ETAQueryResult.result(false, co, lines.ifEmpty { mapOf(1 to ETALineEntry.textEntry(NO_LIVE_ARRIVALS)) })
    }

    private enum class ElizabethPlatformGroup { MAINLINE, THROUGH }

    private fun elizabethStationPlatformGroup(stopId: String): ElizabethPlatformGroup? = when (stopId) {
        in elizabethSurfaceToThroughStation -> ElizabethPlatformGroup.MAINLINE
        in elizabethSurfaceToThroughStation.values -> ElizabethPlatformGroup.THROUGH
        else -> null
    }

    private fun LondonBusData.Arrival.elizabethPlatformGroup(): ElizabethPlatformGroup? {
        val labels = platformLabels
        return when {
            labels.isEmpty() -> null
            labels.all { it == "A" || it == "B" } -> ElizabethPlatformGroup.THROUGH
            labels.all { it.takeWhile(Char::isDigit).toIntOrNull()?.let { number -> number > 0 } == true } ->
                ElizabethPlatformGroup.MAINLINE
            else -> null
        }
    }

    private fun londonBusBranches(route: Route, co: Operator): List<Route> {
        val bound = route.idBound(co)
        return cache("londonBusBranches", DATA?.catalogueVersion, route.routeNumber, bound, co) {
            getAllBranchRoutes(route.routeNumber, bound, co)
        }
    }

    private fun londonBusOriginsAtStop(branches: List<Route>, co: Operator, stopId: String): Set<String> =
        branches.mapNotNullTo(mutableSetOf()) { branch ->
            val stops = branch.stops[co].orEmpty()
            val origin = stops.firstOrNull()
            origin?.takeIf { stopId in stops && stops.lastIndexOf(it) == 0 }
        }

    private fun londonBusStopPasses(route: Route, co: Operator = Operator.BUSES): Map<String, List<LondonBusData.BusStopPass>> {
        val bound = route.idBound(co)
        return cache("londonBusStopPasses", DATA?.catalogueVersion, route.routeNumber, bound, co) {
            val branches = londonBusBranches(route, co)
            val repeatedStops = branches.flatMapTo(mutableSetOf()) { branch ->
                val seen = mutableSetOf<String>()
                branch.stops[co].orEmpty().filter { !seen.add(it) }
            }
            if (repeatedStops.isEmpty() && branches.size <= 1) return@cache emptyMap()
            val rows = getAllStops(route.routeNumber, bound, co)
            val seenOnEarlierRows = mutableSetOf<String>()
            for (row in rows) {
                for (stopId in row.mergedStopIds.keys + row.stopId) {
                    if (!seenOnEarlierRows.add(stopId)) repeatedStops.add(stopId)
                }
            }
            repeatedStops.associateWith { stopId ->
                val passes = mutableListOf<LondonBusData.BusStopPass>()
                for (branch in branches) {
                    val stops = branch.stops[co].orEmpty()
                    val visits = stops.indices.filter { stops[it] == stopId }
                    val displayRows = londonBusStopRows(rows, branch, stopId)
                    // A merged row can also represent distinct IDs with the same stop name.
                    // Only assign visits when every occurrence in this branch has a corresponding row.
                    if (visits.size != displayRows.size) return@associateWith emptyList()
                    for ((pass, visit) in visits.withIndex()) {
                        val previousVisit = visits.getOrNull(pass - 1) ?: -1
                        val nextVisit = visits.getOrNull(pass + 1) ?: stops.size
                        passes.add(LondonBusData.BusStopPass(
                            displayRows[pass] + 1,
                            stops.subList(previousVisit + 1, visit).asReversed(),
                            stops.subList(visit + 1, nextVisit)
                        ))
                    }
                }
                passes.distinct()
            }
        }
    }

    private fun londonBusStopRows(rows: List<StopData>, branch: Route, stopId: String): List<Int> =
        rows.indices.filter { index ->
            val row = rows[index]
            branch in row.branchIds && (row.stopId == stopId || branch in row.mergedStopIds[stopId].orEmpty())
        }

    private fun londonDestinationsAtStop(
        route: Route,
        co: Operator,
        stopId: String
    ): LondonBusData.DestinationIndex = cache("londonDestinationsAtStop", DATA?.catalogueVersion, route.routeNumber, co, stopId) {
        val stopsByDirection = mutableMapOf<String, MutableSet<String>>()
        val stopsByName = mutableMapOf<String, MutableSet<String>>()
        fun addName(name: String, id: String) {
            val key = LondonBusData.destinationNameKey(name)
            if (key.isNotEmpty()) stopsByName.getOrPut(key) { mutableSetOf() }.add(id)
        }

        for (branch in DATA?.dataSheet?.routeList.orEmpty().values) {
            if (branch.routeNumber != route.routeNumber || co !in branch.co) continue
            val stops = branch.stops[co].orEmpty()
            val index = stops.indexOf(stopId)
            if (index < 0 || index == stops.lastIndex) continue
            val direction = branch.idBound(co).substringBefore(':')
            // The first visit's suffix includes the downstream stops for later visits too.
            val downstream = stops.subList(index + 1, stops.size)
            stopsByDirection.getOrPut(direction) { mutableSetOf() }.addAll(downstream)
            for (id in downstream) {
                getStopById(id)?.let { addName(it.name.en, id) }
            }
            addName(branch.dest.en, stops.last())
        }
        LondonBusData.DestinationIndex(stopsByDirection, stopsByName)
    }

    private fun formatLondonBusArrivals(
        line: String, direction: String, predictions: List<LondonBusData.Arrival>, route: Route,
        stopIndex: Int, now: Long, co: Operator, deferBusPositions: Boolean
    ): ETAQueryResult {
        fun format(arrivals: List<LondonBusData.Arrival>): Map<Int, ETALineEntry> =
            arrivals.mapIndexed { index, arrival ->
                index + 1 to formatLondonBusArrival(arrival, route, stopIndex, now, co)
            }.toMap().ifEmpty { mapOf(1 to ETALineEntry.textEntry(NO_LIVE_ARRIVALS)) }

        val update = if (deferBusPositions && predictions.any { it.predictedOriginDeparture != null }) {
            BusPositionLabelUpdate(line) { positions ->
                format(LondonBusData.markBusTripStarts(predictions, direction, positions))
            }
        } else {
            null
        }
        return ETAQueryResult.resultWithBusPositionLabels(co, format(predictions), update)
    }

    private fun formatLondonBusArrival(
        prediction: LondonBusData.Arrival,
        route: Route,
        stopIndex: Int,
        now: Long,
        co: Operator = Operator.BUSES
    ): ETALineEntry {
        val stops = route.stops[co].orEmpty()
        val terminal = stops.lastOrNull()
        val boardingIndex = (stopIndex - 1).takeIf { stops.getOrNull(it) == prediction.stopId }
            ?: stops.lastIndexOf(prediction.stopId)
        val destination = prediction.destination.trim()
        val destinationName = normalizeLondonRouteSearch(destination)
        val normalHeadsign = destinationName == normalizeLondonRouteSearch(route.dest.en)
        val destinationId = prediction.destinationId.trim().ifEmpty {
            if (destinationName.isEmpty() || normalHeadsign) {
                ""
            } else {
                stops.distinct().singleOrNull { stopId ->
                    val name = DATA?.dataSheet?.stopList?.get(stopId)?.name?.en
                    name != null && normalizeLondonRouteSearch(name) == destinationName
                }.orEmpty()
            }
        }
        val terminatesEarly = destinationId.isNotEmpty() && destinationId != terminal &&
            boardingIndex >= 0 && (boardingIndex until stops.lastIndex).any { stops[it] == destinationId }
        val remark = when {
            terminatesEarly -> destination.ifBlank { DATA?.dataSheet?.stopList?.get(destinationId)?.name?.en.orEmpty() }
            destinationId != terminal && destination.isNotBlank() && !normalHeadsign -> destination
            else -> ""
        }
        return formatLondonBusTime(
            route.routeNumber, prediction.expectedArrival, now, remark, terminatesEarly,
            scheduled = prediction.awaitingTripStart
        )
    }

    private fun formatLondonBusTime(
        routeNumber: String,
        expectedArrival: Long,
        now: Long,
        remark: String = "",
        terminatesEarly: Boolean = false,
        scheduled: Boolean = false
    ): ETALineEntry {
        val minutes = (expectedArrival - now).coerceAtLeast(0) / 60.0
        val rounded = minutes.roundToInt().toLong()
        val isDue = rounded == 0L && !scheduled
        val minuteText = if (isDue) "Due" else rounded.toString()
        val unit = if (isDue) "" else minuteUnit(rounded)
        val time = buildFormattedString {
            append(minuteText, BoldStyle)
            if (unit.isNotEmpty()) append(" $unit", SmallSize)
        }
        val formattedRemark = if (remark.isEmpty()) "".asFormattedText() else " ($remark)".asFormattedText(SmallSize)
        return ETALineEntry.etaEntry(
            ETALineEntryText.bus(time, formattedRemark),
            ETAShortText(if (terminatesEarly) "*$minuteText" else minuteText, unit, isScheduled = scheduled),
            emptyList(), routeNumber, minutes, rounded, expectedArrivalEpochSeconds = expectedArrival.takeIf { scheduled }
        )
    }

    private fun Operator.londonViaLabel(via: String): String =
        if (this == Operator.NORTHERN && via.equals("CX", ignoreCase = true)) "Charing Cross" else via

    private fun isLondonRailViaUseful(
        via: String,
        stopId: String,
        destinationId: String,
        downstreamPaths: Set<List<String>>,
        branchPaths: List<List<String>>,
        branchStops: Set<String>
    ): Boolean {
        val viaName = normalizeLondonRouteSearch(via)
        val stops = DATA?.dataSheet?.stopList.orEmpty()
        val viaStops = branchStops.filterTo(mutableSetOf()) { id ->
            stops[id]?.name?.en?.let(::normalizeLondonRouteSearch) == viaName
        }
        if (viaStops.isEmpty()) return true
        if (stopId in viaStops) return false

        val remainingPaths = downstreamPaths.map { path ->
            val destination = path.indexOf(destinationId)
            if (destination < 0) path else path.take(destination + 1)
        }.distinct()
        val pathsToVia = remainingPaths.mapNotNull { path ->
            val viaIndex = path.indexOfFirst { it in viaStops }
            path.take(viaIndex + 1).takeIf { viaIndex >= 0 }
        }
        if (pathsToVia.isNotEmpty()) {
            // Only a divergence before the via point is still a branch choice.
            // A shorter service along the same tracks can end before that point.
            return remainingPaths.any { alternate ->
                alternate.none { it in viaStops } && pathsToVia.any { path ->
                    (0 until minOf(path.size, alternate.size)).any { path[it] != alternate[it] }
                }
            }
        }

        // A live prediction can use a route that is missing from the catalogue.
        // Keep the label unless a known route establishes that the via point is behind this stop.
        return branchPaths.none { path ->
            val here = path.indexOf(stopId)
            here >= 0 && path.lastIndexOf(destinationId) > here &&
                path.take(here + 1).any { it in viaStops }
        }
    }

    private fun formatLondonTrainArrival(
        prediction: LondonBusData.Arrival,
        route: Route,
        co: Operator,
        now: Long,
        downstreamPaths: Set<List<String>>,
        branchPaths: List<List<String>>,
        branchStops: Set<String>,
        skippedStops: List<String>,
        platformUnconfirmed: Boolean
    ): ETALineEntry {
        val secondsRemaining = (prediction.expectedArrival - now).coerceAtLeast(0)
        val minutes = secondsRemaining / 60.0
        val rounded = minutes.roundToInt().toLong()
        val unit = minuteUnit(rounded)
        val status = when {
            prediction.hasArrived(now) -> "Arrived" to "Arr."
            secondsRemaining <= 60L -> "Approaching" to "Appr."
            else -> null
        }
        val platforms = if (platformUnconfirmed) emptyList() else prediction.platformLabels
        val color = co.getColor(route.routeNumber, 0xFF333333)
        val lineColor = Colored(color, if (color == 0xFF000000) 0xFFFFFFFF else color)
        val platform = buildFormattedString {
            if (platforms.isNotEmpty()) {
                val sharedTracks = DATA?.railSameTrackPlatforms?.get(prediction.stopId).orEmpty()
                val groups = LondonBusData.railPlatformGroups(platforms, sharedTracks)
                append(groups.joinToString(" / ") { group ->
                    group.joinToString(" ") { label ->
                        label.toIntOrNull()?.getCircledNumber()
                            ?: label.singleOrNull()?.takeIf { it in 'A'..'Z' }?.let { ('Ⓐ' + (it - 'A')).toString() }
                            ?: label
                    }
                }, lineColor)
                append(" ")
            }
        }
        val destination = buildFormattedString {
            val name = prediction.destination.withoutLondonRailStationSuffix().ifBlank { route.dest.en }
            val viaSuffix = londonRailViaSuffix.find(name)
            val viaLabel = prediction.via.ifBlank { viaSuffix?.groupValues?.get(1).orEmpty() }
            val via = co.londonViaLabel(viaLabel)
            append(if (viaSuffix == null) name else name.removeRange(viaSuffix.range).trimEnd())
            if (via.isNotBlank() && isLondonRailViaUseful(
                    via, prediction.stopId, prediction.destinationId, downstreamPaths, branchPaths, branchStops
                )
            ) {
                append(" via $via", SmallSize)
            }
            append(EMSP)
        }
        val time = when {
            status != null -> status.first.asFormattedText(BoldStyle)
            rounded > 59L -> {
                val local = Instant.fromEpochSeconds(prediction.expectedArrival).toLocalDateTime(TimeZone.of("Europe/London"))
                "${local.hour.toString().padStart(2, '0')}:${local.minute.toString().padStart(2, '0')}".asFormattedText(BoldStyle)
            }
            else -> buildFormattedString {
                append(rounded.toString(), BoldStyle)
                append(" $unit", SmallSize)
            }
        }
        val shortText = if (status == null) ETAShortText(rounded.toString(), unit) else ETAShortText(status.second, "")
        val remark = if (skippedStops.isEmpty()) "" else "Not stopping at ${skippedStops.joinToString(", ")}"
        return ETALineEntry.etaEntry(
            ETALineEntryText.rail(platform, destination, time, remark.asFormattedText()),
            shortText, platforms.mapNotNull(String::toIntOrNull), route.routeNumber, minutes, rounded,
            platformLabels = platforms,
            expectedArrivalEpochSeconds = prediction.expectedArrival
        )
    }

    @Immutable
    class ETAQueryTask(errorResult: ETAQueryResult, task: suspend () -> ETAQueryResult): QueryTask<ETAQueryResult>(errorResult, task)

    @Immutable
    class ETALineEntryText private constructor(
        val clockTime: FormattedText = "".asFormattedText(),
        val platform: FormattedText = "".asFormattedText(),
        val routeNumber: FormattedText = "".asFormattedText(),
        val destination: FormattedText = "".asFormattedText(),
        val time: FormattedText,
        val operator: FormattedText = "".asFormattedText(),
        val remark: FormattedText = "".asFormattedText(),
        private val isTrain: Boolean = false
    ): FormattedText(if (isTrain) {
        platform + routeNumber + destination + clockTime + time + remark
    } else {
        clockTime + platform + routeNumber + destination + time + operator + remark
    }) {
        companion object {
            val EMPTY_NOTHING = ETALineEntryText(time = "".asFormattedText())
            val EMPTY = ETALineEntryText(time = "-".asFormattedText())
            fun remark(remark: FormattedText): ETALineEntryText {
                if (remark.isEmpty()) return EMPTY
                return ETALineEntryText(time = remark)
            }
            fun remark(remark: String): ETALineEntryText {
                if (remark.isEmpty()) return EMPTY
                return ETALineEntryText(time = remark.asFormattedText())
            }
            fun bus(time: FormattedText, remark: FormattedText): ETALineEntryText {
                if (time.isEmpty()) return remark(remark)
                return ETALineEntryText(time = time, remark = remark)
            }
            fun bus(time: FormattedText, operator: FormattedText, remark: FormattedText): ETALineEntryText {
                if (time.isEmpty()) return remark(remark)
                return ETALineEntryText(time = time, operator = operator, remark = remark)
            }
            fun rail(platform: FormattedText, destination: FormattedText, time: FormattedText, remark: FormattedText): ETALineEntryText {
                if (time.isEmpty()) return remark(remark)
                return ETALineEntryText(platform = platform, destination = destination, time = time, remark = remark, isTrain = true)
            }
        }

        val resolvedClockTime: FormattedText = clockTime.ifBlank { time }

        internal fun withScheduledRemark(): ETALineEntryText =
            ETALineEntryText(
                clockTime = clockTime, platform = platform, routeNumber = routeNumber, destination = destination,
                time = time, operator = operator, remark = remark + " (Scheduled)".asFormattedText(SmallSize),
                isTrain = isTrain
            )

        fun withDisplayMode(clockTime: FormattedText, displayMode: ETADisplayMode): ETALineEntryText {
            return when (displayMode) {
                ETADisplayMode.COUNTDOWN -> this
                ETADisplayMode.CLOCK_TIME -> ETALineEntryText(
                    platform = platform,
                    routeNumber = routeNumber,
                    destination = destination,
                    time = buildFormattedString { append(clockTime, BoldStyle) },
                    operator = operator,
                    remark = remark,
                    isTrain = isTrain
                )
                ETADisplayMode.CLOCK_TIME_WITH_COUNTDOWN -> ETALineEntryText(
                    clockTime = buildFormattedString {
                        append(clockTime, Colored(0xFF2582C4, 0xFFFFE600))
                        append(" ")
                    },
                    platform = platform,
                    routeNumber = routeNumber,
                    destination = destination,
                    time = time,
                    operator = operator,
                    remark = remark,
                    isTrain = isTrain
                )
            }
        }

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is ETALineEntryText) return false
            if (!super.equals(other)) return false

            if (clockTime != other.clockTime) return false
            if (platform != other.platform) return false
            if (routeNumber != other.routeNumber) return false
            if (destination != other.destination) return false
            if (time != other.time) return false
            if (operator != other.operator) return false
            if (remark != other.remark) return false
            if (isTrain != other.isTrain) return false
            if (resolvedClockTime != other.resolvedClockTime) return false

            return true
        }

        override fun hashCode(): Int {
            var result = super.hashCode()
            result = 31 * result + clockTime.hashCode()
            result = 31 * result + platform.hashCode()
            result = 31 * result + routeNumber.hashCode()
            result = 31 * result + destination.hashCode()
            result = 31 * result.hashCode()
            result = 31 * result + time.hashCode()
            result = 31 * result + operator.hashCode()
            result = 31 * result + remark.hashCode()
            result = 31 * result + isTrain.hashCode()
            result = 31 * result + resolvedClockTime.hashCode()
            return result
        }

    }

    @Immutable
    class ETALineEntry private constructor(
        val text: ETALineEntryText,
        val shortText: ETAShortText,
        val platforms: List<Int>,
        val routeNumber: String,
        val eta: Double,
        val etaRounded: Long,
        val internalRouteNumber: String = routeNumber,
        val platformLabels: List<String> = platforms.map(Int::toString),
        val expectedArrivalEpochSeconds: Long? = null
    ) {

        companion object {

            val EMPTY = ETALineEntry(ETALineEntryText.EMPTY, ETAShortText.EMPTY, emptyList(), "", -1.0, -1)

            fun textEntry(text: String): ETALineEntry {
                return ETALineEntry(ETALineEntryText.remark(text.asFormattedText()), ETAShortText.EMPTY, emptyList(), "", -1.0, -1)
            }

            fun textEntry(text: FormattedText): ETALineEntry {
                return ETALineEntry(ETALineEntryText.remark(text), ETAShortText.EMPTY, emptyList(), "", -1.0, -1)
            }

            fun etaEntry(text: ETALineEntryText, shortText: ETAShortText, routeNumber: String, eta: Double, etaRounded: Long): ETALineEntry {
                return etaEntry(text, shortText, emptyList(), routeNumber, eta, etaRounded)
            }

            fun etaEntry(
                text: ETALineEntryText,
                shortText: ETAShortText,
                platforms: List<Int>,
                routeNumber: String,
                eta: Double,
                etaRounded: Long,
                internalRouteNumber: String = routeNumber,
                platformLabels: List<String> = platforms.map(Int::toString),
                expectedArrivalEpochSeconds: Long? = null
            ): ETALineEntry {
                val valid = etaRounded > -60
                return ETALineEntry(
                    text, shortText, platforms, routeNumber,
                    if (valid) eta.coerceAtLeast(0.0) else -1.0,
                    if (valid) etaRounded.coerceAtLeast(0) else -1,
                    internalRouteNumber, platformLabels, expectedArrivalEpochSeconds
                )
            }
        }

        val primaryPlatform: Int get() = platforms.firstOrNull()?: -1

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is ETALineEntry) return false

            if (text != other.text) return false
            if (shortText != other.shortText) return false
            if (platforms != other.platforms || platformLabels != other.platformLabels) return false
            if (expectedArrivalEpochSeconds != other.expectedArrivalEpochSeconds) return false
            if (routeNumber != other.routeNumber) return false
            if (eta != other.eta) return false
            if (etaRounded != other.etaRounded) return false
            return internalRouteNumber == other.internalRouteNumber
        }

        override fun hashCode(): Int {
            var result = text.hashCode()
            result = 31 * result + shortText.hashCode()
            result = 31 * result + platforms.hashCode()
            result = 31 * result + platformLabels.hashCode()
            result = 31 * result + expectedArrivalEpochSeconds.hashCode()
            result = 31 * result + routeNumber.hashCode()
            result = 31 * result + eta.hashCode()
            result = 31 * result + etaRounded.hashCode()
            result = 31 * result + internalRouteNumber.hashCode()
            return result
        }
    }

    @Immutable
    data class ETAShortText(
        val first: String,
        val second: String,
        val isScheduled: Boolean = false
    ) {
        companion object {
            val EMPTY = ETAShortText("", "")
        }
    }

    internal class BusPositionLabelUpdate(
        val line: String,
        val format: (List<BusPosition>) -> Map<Int, ETALineEntry>
    )

    @Immutable
    class ETAQueryResult private constructor(
        val isConnectionError: Boolean,
        val isRailEndOfLine: Boolean,
        val nextCo: Operator,
        lines: Map<Int, ETALineEntry>,
        val time: Long = currentTimeMillis(),
        private val busPositionLabels: BusPositionLabelUpdate? = null
    ) {

        companion object {

            val NULL_VALUE: ETAQueryResult? = null

            fun connectionError(restrictionType: BackgroundRestrictionType?, co: Operator): ETAQueryResult {
                val lines: Map<Int, ETALineEntry> = when (restrictionType) {
                    BackgroundRestrictionType.POWER_SAVE_MODE -> {
                        mapOf(
                            1 to ETALineEntry.textEntry("Background Internet Restricted"),
                            2 to ETALineEntry.textEntry("Power Saving")
                        )
                    }
                    BackgroundRestrictionType.RESTRICT_BACKGROUND_STATUS -> {
                        mapOf(
                            1 to ETALineEntry.textEntry("Background Internet Restricted"),
                            2 to ETALineEntry.textEntry("Data Saver")
                        )
                    }
                    BackgroundRestrictionType.LOW_POWER_STANDBY -> {
                        mapOf(
                            1 to ETALineEntry.textEntry("Background Internet Restricted"),
                            2 to ETALineEntry.textEntry("Low Power Standby")
                        )
                    }
                    else -> {
                        mapOf(
                            1 to ETALineEntry.textEntry("Unable to Connect")
                        )
                    }
                }
                return ETAQueryResult(isConnectionError = true, isRailEndOfLine = false, co, lines)
            }

            fun result(isRailEndOfLine: Boolean, nextCo: Operator, lines: Map<Int, ETALineEntry>): ETAQueryResult {
                return ETAQueryResult(false, isRailEndOfLine, nextCo, lines)
            }

            internal fun resultWithBusPositionLabels(
                co: Operator, lines: Map<Int, ETALineEntry>, update: BusPositionLabelUpdate?
            ): ETAQueryResult = ETAQueryResult(false, false, co, lines, busPositionLabels = update)
        }

        suspend fun observeBusPositionLabels(onUpdate: (ETAQueryResult) -> Unit) {
            val update = busPositionLabels ?: return
            coroutineScope {
                launch { LondonBusPositions.get(update.line) }
                LondonBusPositions.observe(update.line).collect { positions ->
                    val lines = update.format(positions.orEmpty())
                    onUpdate(if (lines == rawLines) this@ETAQueryResult else ETAQueryResult(false, false, nextCo, lines, time))
                }
            }
        }

        fun isOutdated(): Boolean {
            return currentTimeMillis() - time > Shared.ETA_FRESHNESS
        }

        val rawLines: Map<Int, ETALineEntry> = lines
        val nextScheduledBus: Long = lines[1]?.etaRounded?: -1

        val firstLine: ETALineEntry get() = this[1]

        fun getLine(index: Int): ETALineEntry {
            return rawLines[index]?: ETALineEntry.EMPTY
        }

        operator fun get(index: Int): ETALineEntry {
            return getLine(index)
        }

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other == null || this::class != other::class) return false

            other as ETAQueryResult

            if (time != other.time) return false
            if (isConnectionError != other.isConnectionError) return false
            if (isRailEndOfLine != other.isRailEndOfLine) return false
            if (nextCo != other.nextCo) return false
            if (rawLines != other.rawLines) return false
            return nextScheduledBus == other.nextScheduledBus
        }

        override fun hashCode(): Int {
            var result = time.hashCode()
            result = 31 * result + isConnectionError.hashCode()
            result = 31 * result + isRailEndOfLine.hashCode()
            result = 31 * result + nextCo.hashCode()
            result = 31 * result + rawLines.hashCode()
            result = 31 * result + nextScheduledBus.hashCode()
            return result
        }

    }

    @Immutable
    class MergedETAQueryResult<T> private constructor(
        val isConnectionError: Boolean,
        val isRailEndOfLine: Boolean,
        val nextCo: Operator,
        private val lines: Map<Int, Pair<T, ETALineEntry>>,
        val mergedCount: Int,
        val time: Long,
    ) {

        val nextScheduledBus: Long = lines[1]?.second?.etaRounded?: -1
        val firstKey: T? = lines.minByOrNull { it.key }?.value?.first
        val allKeys: Set<T> = lines.entries.asSequence().map { it.value.first }.toSet()

        fun getLine(index: Int): Pair<T?, ETALineEntry> {
            return lines[index]?: (null to ETALineEntry.EMPTY)
        }

        operator fun get(index: Int): Pair<T?, ETALineEntry> {
            return getLine(index)
        }

        fun isOutdated(): Boolean {
            return currentTimeMillis() - time > Shared.ETA_FRESHNESS
        }

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is MergedETAQueryResult<*>) return false

            if (time != other.time) return false
            if (isConnectionError != other.isConnectionError) return false
            if (isRailEndOfLine != other.isRailEndOfLine) return false
            if (nextCo != other.nextCo) return false
            if (lines != other.lines) return false
            if (mergedCount != other.mergedCount) return false
            if (nextScheduledBus != other.nextScheduledBus) return false
            if (firstKey != other.firstKey) return false
            return allKeys == other.allKeys
        }

        override fun hashCode(): Int {
            var result = time.hashCode()
            result = 31 * result + isConnectionError.hashCode()
            result = 31 * result + isRailEndOfLine.hashCode()
            result = 31 * result + nextCo.hashCode()
            result = 31 * result + lines.hashCode()
            result = 31 * result + mergedCount
            result = 31 * result + nextScheduledBus.hashCode()
            result = 31 * result + (firstKey?.hashCode() ?: 0)
            result = 31 * result + allKeys.hashCode()
            return result
        }

        companion object {

            fun <T> loading(nextCo: Operator): MergedETAQueryResult<T> {
                return MergedETAQueryResult(
                    isConnectionError = false,
                    isRailEndOfLine = false,
                    nextCo = nextCo,
                    lines = emptyMap(),
                    mergedCount = 1,
                    time = -1
                )
            }

            fun <T> merge(etaQueryResult: List<Pair<T, ETAQueryResult>>): MergedETAQueryResult<T> {
                if (etaQueryResult.size == 1) {
                    val (key, value) = etaQueryResult[0]
                    val lines = value.rawLines.mapValues { key to it.value }
                    return MergedETAQueryResult(value.isConnectionError, value.isRailEndOfLine, value.nextCo, lines, 1, value.time)
                }
                val time = etaQueryResult.minOf { it.second.time }
                val isConnectionError = etaQueryResult.all { it.second.isConnectionError }
                val isRailEndOfLine = etaQueryResult.all { it.second.isRailEndOfLine }
                if (isConnectionError) {
                    val (key, value) = etaQueryResult[0]
                    val lines = value.rawLines.mapValues { key to it.value }
                    return MergedETAQueryResult(true, isRailEndOfLine, value.nextCo, lines, etaQueryResult.size, time)
                }
                val linesSorted: MutableList<Triple<T, ETALineEntry, Operator>> = etaQueryResult.asSequence()
                    .flatMap { it.second.rawLines.values.asSequence().map { line -> Triple(it.first, line, it.second.nextCo) } }
                    .sortedWith(
                        compareBy<Triple<T, ETALineEntry, Operator>> { it.second.eta.let { v -> if (v < 0) Double.MAX_VALUE else v } }
                            .thenBy { etaQueryResult.indexOfFirst { i -> i.first == it.first } }
                    )
                    .toMutableList()
                if (linesSorted.any { it.second.eta >= 0 }) {
                    linesSorted.removeAll { it.second.eta < 0 }
                }
                val nextCo = if (linesSorted.isEmpty()) etaQueryResult[0].second.nextCo else linesSorted[0].third
                val lines: MutableMap<Int, Pair<T, ETALineEntry>> = mutableMapOf()
                linesSorted.withIndex().forEach { lines[it.index + 1] = it.value.first to it.value.second }
                return MergedETAQueryResult(false, isRailEndOfLine, nextCo, lines, etaQueryResult.size, time)
            }

        }

    }

    enum class State(val isProcessing: Boolean) {
        LOADING(true),
        UPDATE_CHECKING(true),
        UPDATING(true),
        READY(false),
        ERROR(false)
    }
}

fun Collection<RouteSearchResultEntry>.getPossibleNextChar(input: String): Registry.PossibleNextCharResult {
    val result: MutableSet<Char> = HashSet()
    var exactMatch = false
    val londonQuery = normalizeLondonRouteSearch(input)
    for (entry in this) {
        val routeNumber = entry.route?.routeNumber?: continue
        if (entry.co.isRail) {
            entry.co.matchingRailSearchCode(londonQuery)?.let { key ->
                val next = key.getOrNull(londonQuery.length)
                if (next == null) exactMatch = true else result.add(next.uppercaseChar())
            }
            continue
        }
        if (routeNumber.startsWith(input)) {
            if (routeNumber.length > input.length) {
                result.add(routeNumber[input.length])
            } else {
                exactMatch = true
            }
        }
    }
    return Registry.PossibleNextCharResult(result, exactMatch)
}
