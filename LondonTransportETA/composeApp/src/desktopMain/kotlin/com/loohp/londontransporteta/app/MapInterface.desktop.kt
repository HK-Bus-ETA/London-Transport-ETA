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

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.loohp.londontransporteta.appcontext.ScreenState
import com.loohp.londontransporteta.common.appcontext.AppActiveContext
import com.loohp.londontransporteta.common.objects.Coordinates
import com.loohp.londontransporteta.common.objects.isTrain
import com.loohp.londontransporteta.appcontext.isDarkMode
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.common.utils.DATA_FOLDER
import com.loohp.londontransporteta.common.utils.KCEF_FOLDER
import com.loohp.londontransporteta.common.utils.asImmutableList
import com.loohp.londontransporteta.compose.ChangedEffect
import com.loohp.londontransporteta.compose.ImmediateEffect
import com.loohp.londontransporteta.compose.LanguageDarkModeChangeEffect
import com.loohp.londontransporteta.compose.collectAsStateMultiplatform
import com.loohp.londontransporteta.compose.platformBackgroundColor
import com.loohp.londontransporteta.utils.closenessTo
import com.loohp.londontransporteta.utils.mapRouteColor
import com.loohp.londontransporteta.utils.getOperatorColor
import com.loohp.londontransporteta.utils.pathsInRouteDirection
import com.loohp.londontransporteta.utils.toHexString
import com.multiplatform.webview.jsbridge.IJsMessageHandler
import com.multiplatform.webview.jsbridge.JsMessage
import com.multiplatform.webview.jsbridge.rememberWebViewJsBridge
import com.multiplatform.webview.web.LoadingState
import com.multiplatform.webview.web.WebView
import com.multiplatform.webview.web.WebViewNavigator
import com.multiplatform.webview.web.rememberWebViewNavigator
import com.multiplatform.webview.web.rememberWebViewStateWithHTMLData
import dev.datlag.kcef.KCEF
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.cef.CefSettings
import java.io.File
import java.util.Base64
import kotlin.math.max
import kotlin.math.roundToInt

enum class KCEFLoadState {
    INITIALIZED, DOWNLOADING, RESTART_REQUIRED, ERROR, NOT_INITIALIZED
}

@Composable
fun KCEFWebContainer(contentName: String = "map", content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    var kcefLoadState by rememberSaveable { mutableStateOf(KCEFLoadState.NOT_INITIALIZED) }
    var downloadingProgress by rememberSaveable { mutableFloatStateOf(0F) }
    val background = platformBackgroundColor
    var waitOneSecond by remember { mutableStateOf(false) }

    ImmediateEffect (Unit) {
        CoroutineScope(Dispatchers.IO).launch {
            var success = true
            try {
                KCEF.init(
                    builder = {
                        installDir(KCEF_FOLDER)
                        settings {
                            cachePath = File(DATA_FOLDER, "kcef-cache").absolutePath
                            backgroundColor = CefSettings().ColorType(
                                (background.alpha * 255).roundToInt(),
                                (background.red * 255).roundToInt(),
                                (background.green * 255).roundToInt(),
                                (background.blue * 255).roundToInt()
                            )
                        }
                        progress {
                            onDownloading {
                                scope.launch {
                                    kcefLoadState = KCEFLoadState.DOWNLOADING
                                    downloadingProgress = max(it / 100F, 0F)
                                }
                            }
                            onInitialized {
                                scope.launch { kcefLoadState = KCEFLoadState.INITIALIZED }
                            }
                        }
                    },
                    onError = {
                        success = false
                        it?.printStackTrace()
                        scope.launch { kcefLoadState = KCEFLoadState.ERROR }
                    },
                    onRestartRequired = {
                        success = false
                        scope.launch { kcefLoadState = KCEFLoadState.RESTART_REQUIRED }
                    }
                )
            } catch (e: Throwable) {
                success = false
                e.printStackTrace()
            }
            if (success) {
                withContext(Dispatchers.Main) { kcefLoadState = KCEFLoadState.INITIALIZED }
            }
        }
    }
    LaunchedEffect (Unit) {
        delay(1000)
        waitOneSecond = true
    }

    Surface (
        modifier = Modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            when (kcefLoadState) {
                KCEFLoadState.NOT_INITIALIZED -> if (waitOneSecond) {
                    Text(
                        fontSize = 25.sp,
                        textAlign = TextAlign.Center,
                        text = "Loading ${contentName.replaceFirstChar(Char::uppercaseChar)}..."
                    )
                }
                KCEFLoadState.RESTART_REQUIRED -> Text(
                    fontSize = 25.sp,
                    textAlign = TextAlign.Center,
                    text = "Please relaunch app"
                )
                KCEFLoadState.DOWNLOADING -> Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val progressAnimation by animateFloatAsState(
                        targetValue = downloadingProgress,
                        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
                        label = "LoadingProgressAnimation"
                    )
                    Text(
                        fontSize = 25.sp,
                        textAlign = TextAlign.Center,
                        text = "Downloading data for $contentName display"
                    )
                    LinearProgressIndicator(
                        progress = { progressAnimation },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(25.dp, 0.dp),
                        color = Color(0xFFF9DE09),
                        trackColor = Color(0xFF797979),
                    )
                }
                KCEFLoadState.ERROR -> Text(
                    fontSize = 25.sp,
                    textAlign = TextAlign.Center,
                    text = "Error occurred while displaying $contentName"
                )
                KCEFLoadState.INITIALIZED -> content.invoke()
            }
        }
    }
}

const val baseHtml: String = """
<!DOCTYPE html>
<html>
<head>
    <title>Route Map</title>
    <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css"
          integrity="sha256-p4NxAoJBhIIN+hmNHrzRCf9tD/miZyoHS5obTRR9BMY="
          crossorigin=""/>
    <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"
            integrity="sha256-20nQCchB9co0qIjJZRGuk2/Z9VM+kNiyxNV1lvTlZBo="
            crossorigin=""></script>
    <style>
        #map { 
            position: absolute; top: 0; bottom: 0; left: 0; right: 0; 
        }
        
        .leaflet-dark-theme.leaflet-control-attribution {
            background: #111111 !important;
            color: #AAAAAA;
            filter: brightness(1.4);
        }
        
        .leaflet-dark-theme.leaflet-control-zoom {
            filter: brightness(0.6) invert(1) contrast(3);
        }

        .route-direction-arrow {
            background: transparent;
            border: 0;
            pointer-events: none;
        }
    </style>
</head>
<body>
    <div id="map"></div>
    <script>
        var map = L.map('map').setView([51.5074, -0.1278], 13);
        var mapElement = document.getElementById("map");

        var tileLayers = L.layerGroup();
        map.addLayer(tileLayers);

        var layer = L.layerGroup();
        map.addLayer(layer);

        map.createPane('routeDirections');
        map.getPane('routeDirections').style.zIndex = 450;
        map.getPane('routeDirections').style.pointerEvents = 'none';
        
        var stopMarkers = [];
        
        var polylines = [];
        var polylinesOutline = [];
        var routeArrowSections = [];
        var routeArrowMarkers = [];
        var routeArrowUpdateTimer = null;

        function updateRouteDirectionArrows() {
            routeArrowMarkers.forEach(function(marker) { layer.removeLayer(marker); });
            routeArrowMarkers = [];
            var occupied = [];
            var allStops = [];
            routeArrowSections.forEach(function(section) {
                section.stops.forEach(function(stop) { allStops.push(map.latLngToContainerPoint(stop)); });
            });
            var size = map.getSize();

            routeArrowSections.forEach(function(section) {
                var segments = [];
                var totalLength = 0;
                section.paths.forEach(function(path) {
                    for (var i = 1; i < path.length; i++) {
                        var startPoint = map.latLngToContainerPoint(path[i - 1]);
                        var endPoint = map.latLngToContainerPoint(path[i]);
                        var length = startPoint.distanceTo(endPoint);
                        if (Number.isFinite(length) && length > 0) {
                            segments.push({ start: path[i - 1], end: path[i], startPoint: startPoint, endPoint: endPoint, length: length });
                            totalLength += length;
                        }
                    }
                });
                if (totalLength < 40) return;

                var traversed = 0;
                var nextDistance = totalLength < 96 ? totalLength / 2 : 48;
                var lastDistance = totalLength < 96 ? nextDistance : totalLength - 48;
                var visibleCount = 0;
                var opposingPhaseShifted = false;
                for (var s = 0; s < segments.length && visibleCount < 24; s++) {
                    var segment = segments[s];
                    var segmentEnd = traversed + segment.length;
                    while (nextDistance <= segmentEnd && nextDistance <= lastDistance && visibleCount < 24) {
                        var fraction = Math.max(0, Math.min(1, (nextDistance - traversed) / segment.length));
                        var x = segment.startPoint.x + (segment.endPoint.x - segment.startPoint.x) * fraction;
                        var y = segment.startPoint.y + (segment.endPoint.y - segment.startPoint.y) * fraction;
                        var rotation = (Math.atan2(segment.endPoint.y - segment.startPoint.y, segment.endPoint.x - segment.startPoint.x) * 180 / Math.PI + 450) % 360;
                        var conflicts = occupied.map(function(arrow) { return { arrow: arrow, distance: arrow.point.distanceTo([x, y]) }; }).filter(function(conflict) { return conflict.distance < 48; });
                        var hardOpposingOverlap = conflicts.some(function(conflict) { return angleDifference(conflict.arrow.rotation, rotation) >= 120 && conflict.distance < 14; });
                        if (hardOpposingOverlap && !opposingPhaseShifted && nextDistance + 48 <= lastDistance) {
                            nextDistance += 48;
                            opposingPhaseShifted = true;
                            continue;
                        }
                        var clearOfStops = allStops.every(function(point) { return point.distanceTo([x, y]) >= 24; });
                        var clearOfArrows = conflicts.every(function(conflict) { return angleDifference(conflict.arrow.rotation, rotation) >= 120 && conflict.distance >= 14; });
                        if (x >= 0 && y >= 0 && x <= size.x && y <= size.y && clearOfStops && clearOfArrows) {
                            var location = [
                                segment.start[0] + (segment.end[0] - segment.start[0]) * fraction,
                                segment.start[1] + (segment.end[1] - segment.start[1]) * fraction
                            ];
                            var icon = L.divIcon({
                                className: 'route-direction-arrow',
                                iconSize: [14, 14],
                                iconAnchor: [7, 7],
                                html: '<svg width="14" height="14" viewBox="0 0 12 12" style="transform:rotate(' + rotation + 'deg)"><path d="M6 0.8 L10.8 11.2 L6 8.9 L1.2 11.2 Z" fill="' + section.color + '" stroke="' + section.color + '" stroke-width="1.4" stroke-linejoin="round"/></svg>'
                            });
                            routeArrowMarkers.push(L.marker(location, { icon: icon, pane: 'routeDirections', interactive: false, keyboard: false }).addTo(layer));
                            occupied.push({ point: L.point(x, y), rotation: rotation });
                            visibleCount++;
                        }
                        nextDistance += 96;
                    }
                    traversed = segmentEnd;
                }
            });
        }

        function scheduleRouteDirectionArrowUpdate() {
            clearTimeout(routeArrowUpdateTimer);
            routeArrowUpdateTimer = setTimeout(updateRouteDirectionArrows, 50);
        }

        function angleDifference(first, second) {
            var difference = Math.abs(first - second) % 360;
            return Math.min(difference, 360 - difference);
        }

        map.on('moveend zoomend', scheduleRouteDirectionArrowUpdate);
    </script>
</body>
</html>
"""

@Composable
fun rememberLeafletScript(
    sections: ImmutableList<MapRouteSection>,
    indexMap: ImmutableList<ImmutableList<Int>>
): State<String> {
    val closures = rememberMapBusStopClosures(sections)
    val stopNames = remember(sections, closures) {
        sections.indices.joinToString(prefix = "[", postfix = "]") { sectionIndex ->
            sections[sectionIndex].waypoints.stops.mapIndexed { index, stop ->
                kotlinx.serialization.json.JsonPrimitive(mapStopCalloutHtml(
                    stop.name[Shared.language], stop.remark?.get(Shared.language), closures[sectionIndex][index]
                ))
            }.joinToString(prefix = "[", postfix = "]")
        }
    }
    val closedStops = remember(closures) {
        closures.joinToString(prefix = "[", postfix = "]") { row ->
            row.joinToString(prefix = "[", postfix = "]") { (it != null).toString() }
        }
    }
    val stopsJsArray by remember(sections) { derivedStateOf {
        sections.joinToString(prefix = "[", separator = "],[", postfix = "]") {
                s -> s.waypoints.stops.joinToString(",") { "[${it.location.lat}, ${it.location.lng}]" }
        }
    } }
    val pathsJsArray by remember(sections) { derivedStateOf {
        sections.joinToString(prefix = "[", separator = "],[", postfix = "]") { s ->
            s.waypoints.pathsInRouteDirection().joinToString(",") { path -> "[" + path.joinToString(separator = ",") { "[${it.lat},${it.lng}]" } + "]" }
        }
    } }
    val darkMode = Shared.theme.isDarkMode
    val pathColors = remember(sections) { sections.map { it.waypoints.mapRouteColor(darkMode) } }
    val colorHexes = remember(pathColors) {
        pathColors.joinToString(prefix = "[\"", separator = "\"],[\"", postfix = "\"]") { it.toHexString() }
    }
    val (iconUrls, closedIconUrl) = remember(sections) {
        fun localIcon(file: String): String {
            val svg = MapRouteSection::class.java.getResourceAsStream("/assets/$file")!!.use { it.readBytes() }
            return "data:image/svg+xml;base64,${Base64.getEncoder().encodeToString(svg)}"
        }
        val busIcon by lazy { localIcon("bus_tfl.svg") }
        val railIcon by lazy { localIcon("rail_stop.svg") }
        sections.joinToString(prefix = "[\"", separator = "\"],[\"", postfix = "\"]") {
            if (it.waypoints.co.isTrain) railIcon else busIcon
        } to localIcon("bus_tfl_closed.svg")
    }
    val anchors = remember(sections) {
        sections.joinToString(prefix = "[", postfix = "]") {
            if (it.waypoints.co.isTrain) "[15, 15]" else "[15, 30]"
        }
    }
    val clearnesses = remember(pathColors) { pathColors.map { it.closenessTo(Color(0xFFFDE293)) } }
    val outlineHexOpacity = remember(clearnesses) { clearnesses.asSequence()
        .map { if (it > 0.8F) { "[\"${Color.Blue.toHexString()}\", ${((it - 0.8) / 0.05).toFloat()}]" } else "[null, 0]" }
        .joinToString(prefix = "[", separator = "],[", postfix = "]")
    }
    val shouldShowStopIndex = remember(sections) {
        sections.joinToString(prefix = "[", separator = "],[", postfix = "]") {
            (!it.waypoints.co.isTrain).toString()
        }
    }
    val indexMapStr = remember(indexMap) { indexMap.joinToString(prefix = "[", separator = "],[", postfix = "]") { it.joinToString(prefix = "[", separator = ",", postfix = "]") } }

    return remember(sections, stopNames, closedStops, stopsJsArray, pathsJsArray) { derivedStateOf { """
        layer.clearLayers();
        
        polylinesList = [];
        polylinesOutlineList = [];
        stopMarkersList = [];

        var stops = $stopsJsArray;
        var stopNames = $stopNames;
        var closedStops = $closedStops;
        var indexMap = $indexMapStr;
        var colorHexes = $colorHexes;
        var iconUrls = $iconUrls;
        var anchors = $anchors;
        var outlineHexOpacity = $outlineHexOpacity;
        var shouldShowStopIndex = $shouldShowStopIndex;
        var paths = [$pathsJsArray];
        routeArrowSections = paths.map(function(sectionPaths, sectionIndex) { return { paths: sectionPaths, stops: stops, color: colorHexes[sectionIndex] }; });
        
        for (var i = 0; i < ${sections.size}; i++) {
            var sectionIndex = i;
            var stopIcon = L.icon({
                iconUrl: iconUrls[sectionIndex],
                iconSize: [30, 30],
                iconAnchor: anchors[sectionIndex]
            });
    
            var closedIcon = L.icon({
                iconUrl: '$closedIconUrl',
                iconSize: [30, 30],
                iconAnchor: anchors[sectionIndex]
            });
            var stopMarkers = stops.map(function(point, index) {
                var title;
                if (shouldShowStopIndex[sectionIndex]) {
                    title = "<div style='text-align: center;'><b>" + (indexMap[sectionIndex][index] + 1) + ". </b>" + stopNames[sectionIndex][index] + "<div>";
                } else {
                    title = "<div style='text-align: center;'>" + stopNames[sectionIndex][index] + "<div>";
                }
                return L.marker(point, {icon: closedStops[sectionIndex][index] ? closedIcon : stopIcon})
                    .addTo(layer)
                    .bindPopup(title, { offset: L.point(0, -22), closeButton: false })
                    .on('click', () => window.kmpJsBridge.callNative("SelectStop", sectionIndex + "," + index, null));
            });
            
            var polylines = [];
            var polylinesOutline = [];
            paths[sectionIndex].forEach(function(path) {
                polylinesOutline.push(L.polyline(path, { color: outlineHexOpacity[sectionIndex][0], opacity: outlineHexOpacity[sectionIndex][1], weight: 5 }).addTo(layer));
            });
            paths[sectionIndex].forEach(function(path) {
                polylines.push(L.polyline(path, { color: colorHexes[sectionIndex], opacity: 1.0, weight: 4 }).addTo(layer));
            });
            
            stopMarkersList.push(stopMarkers);
            polylinesList.push(polylines);
            polylinesOutlineList.push(polylinesOutline);
        }
        scheduleRouteDirectionArrowUpdate();
    """.trimIndent() } }
}

@Composable
actual fun MapRouteInterface(
    instance: AppActiveContext,
    sections: ImmutableList<MapRouteSection>,
    selectedStopState: MutableIntState,
    selectedSectionState: MutableIntState,
    useSizeToggle: Boolean,
    sizeToggleState: MutableState<Boolean>,
    busMarkers: List<BusMapMarker>
) {
    KCEFWebContainer {
        val scope = rememberCoroutineScope()
        val shouldHide by ScreenState.hasInterruptElement.collectAsStateMultiplatform()
        val webViewState = rememberWebViewStateWithHTMLData(baseHtml)
        val webViewNavigator = rememberWebViewNavigator()
        val webViewJsBridge = rememberWebViewJsBridge()
        var selectedStop by selectedStopState
        var selectedSection by selectedSectionState
        val indexMap by remember(sections) { derivedStateOf { sections.map { it.waypoints.buildStopListMapping(instance, it.stops) }.asImmutableList() } }
        val script by rememberLeafletScript(sections, indexMap)
        val appFontScript = rememberLeafletAppFontScript()
        val darkMode = Shared.theme.isDarkMode
        val pathColors = remember(sections, darkMode) { sections.map { it.waypoints.mapRouteColor(darkMode) } }
        val background = platformBackgroundColor

        ImmediateEffect (Unit) {
            webViewState.webSettings.backgroundColor = background
        }
        LaunchedEffect (script, webViewState.loadingState) {
            if (webViewState.loadingState == LoadingState.Finished) {
                webViewNavigator.evaluateJavaScript(script)
            }
        }
        LaunchedEffect(appFontScript, webViewState.loadingState) {
            if (webViewState.loadingState == LoadingState.Finished) {
                webViewNavigator.evaluateJavaScript(appFontScript)
            }
        }
        LaunchedEffect(busMarkers, webViewState.loadingState) {
            if (webViewState.loadingState == LoadingState.Finished) {
                val payload = kotlinx.serialization.json.Json.encodeToString(busMarkersJson(busMarkers))
                webViewNavigator.evaluateJavaScript("($UPDATE_LEAFLET_BUS_MARKERS)(map, $payload);")
            }
        }
        LaunchedEffect (pathColors, webViewState.loadingState) {
            if (webViewState.loadingState == LoadingState.Finished) {
                for ((index, pathColor) in pathColors.withIndex()) {
                    val colorHex = pathColor.toHexString()
                    val clearness = pathColor.closenessTo(Color(0xFFFDE293))
                    val (outlineHex, outlineOpacity) = if (clearness > 0.8F) { Color.Blue.toHexString() to ((clearness - 0.8) / 0.05).toFloat() } else null to 0F
                    webViewNavigator.evaluateJavaScript("""
                        if (polylinesList[$index] || polylinesOutlineList[$index]) {
                            polylinesOutlineList[$index].forEach(function(polyline) {
                                polyline.setStyle({ color: '$outlineHex', opacity: $outlineOpacity });
                            });
                            polylinesList[$index].forEach(function(polyline) {
                                polyline.setStyle({ color: '$colorHex', opacity: 1.0 });
                            });
                        }
                        if (routeArrowSections[$index]) {
                            routeArrowSections[$index].color = '$colorHex';
                            scheduleRouteDirectionArrowUpdate();
                        }
                    """.trimIndent())
                }
            }
        }
        LaunchedEffect (selectedSection, selectedStop, webViewState.loadingState) {
            if (webViewState.loadingState == LoadingState.Finished) {
                val location = sections[selectedSection].stops[selectedStop - 1].stop.location
                webViewNavigator.evaluateJavaScript("""
                    map.flyTo([${location.lat},${location.lng}], 15, {animate: true, duration: 0.5});
                """.trimIndent())
            }
        }
        LaunchedEffect (Unit) {
            webViewJsBridge.clear()
            webViewJsBridge.register(object : IJsMessageHandler {
                override fun methodName(): String = "SelectStop"
                override fun handle(message: JsMessage, navigator: WebViewNavigator?, callback: (String) -> Unit) {
                    val (sectionIndex, stopIndex) = message.params.split(",").map { it.toIntOrNull() }
                    if (sectionIndex != null && stopIndex != null) {
                        scope.launch {
                            selectedSection = sectionIndex
                            selectedStop = indexMap[sectionIndex][stopIndex] + 1
                        }
                    }
                }
            })
        }
        LanguageDarkModeChangeEffect (webViewState.loadingState) { _, darkMode ->
            if (webViewState.loadingState == LoadingState.Finished) {
                webViewNavigator.evaluateJavaScript("""
                    tileLayers.clearLayers();
                        
                    const argb = Number(${background.toArgb()});
                    const alpha = (argb >> 24) & 0xFF;
                    const red = (argb >> 16) & 0xFF;
                    const green = (argb >> 8) & 0xFF;
                    const blue = argb & 0xFF;
                    const alphaCss = alpha / 255;
                    mapElement.style.backgroundColor = "rgba(" + red + ", " + green + ", " + blue + ", " + alphaCss + ")";
                    
                    L.tileLayer('$darkMode' === 'true' ? 'https://cartodb-basemaps-{s}.global.ssl.fastly.net/dark_all/{z}/{x}/{y}.png?key=cb1_2hza_1_5548584f4b723493af41eb95' : 'https://cartodb-basemaps-{s}.global.ssl.fastly.net/rastertiles/voyager/{z}/{x}/{y}.png?key=cb1_2hza_1_5548584f4b723493af41eb95', {
                        maxZoom: 19,
                        attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OSM</a> contributors &copy; <a href="https://carto.com/attributions">CARTO</a>'
                    }).addTo(tileLayers);
                    
                    mapElement.querySelectorAll('.leaflet-control-zoom, .leaflet-control-attribution').forEach(element =>
                        element.classList.toggle('leaflet-dark-theme', '$darkMode' === 'true')
                    );
                """.trimIndent())
            }
        }
        ChangedEffect (selectedSection, selectedStop) {
            val index = indexMap[selectedSection].indexOf(selectedStop - 1)
            if (index >= 0) {
                webViewNavigator.evaluateJavaScript("""
                    stopMarkersList[$selectedSection][$index].openPopup();
                """.trimIndent())
            }
        }

        if (!shouldHide) {
            WebView(
                modifier = Modifier.fillMaxSize(),
                state = webViewState,
                navigator = webViewNavigator,
                webViewJsBridge = webViewJsBridge,
                captureBackPresses = false
            )
        }
    }
}

@Composable
actual fun MapSelectInterface(
    instance: AppActiveContext,
    initialPosition: Coordinates,
    currentRadius: Float,
    busStops: List<NearbyBusStopMarker>,
    onMove: (Coordinates, Float) -> Unit
) {
    KCEFWebContainer {
        val webViewState = rememberWebViewStateWithHTMLData(baseHtml)
        val webViewNavigator = rememberWebViewNavigator()
        val webViewJsBridge = rememberWebViewJsBridge()
        val shouldHide by ScreenState.hasInterruptElement.collectAsStateMultiplatform()
        var position by remember { mutableStateOf(initialPosition) }
        var init by remember { mutableStateOf(false) }
        val background = platformBackgroundColor
        val scope = rememberCoroutineScope()

        ImmediateEffect (Unit) {
            webViewState.webSettings.backgroundColor = background
        }
        LaunchedEffect (Unit) {
            webViewJsBridge.register(object : IJsMessageHandler {
                override fun methodName(): String = "MoveCenter"
                override fun handle(message: JsMessage, navigator: WebViewNavigator?, callback: (String) -> Unit) {
                    val parts = message.params.split(",")
                    val pos = Coordinates(parts[0].toDouble(), parts[1].toDouble())
                    scope.launch {
                        position = pos
                        onMove.invoke(pos, parts[2].toFloat())
                    }
                }
            })
        }
        LaunchedEffect (initialPosition, webViewState.loadingState) {
            if (webViewState.loadingState == LoadingState.Finished) {
                if (init) {
                    webViewNavigator.evaluateJavaScript("""
                        map.flyTo([${initialPosition.lat},${initialPosition.lng}], 15, {animate: true, duration: 0.5});
                    """.trimIndent())
                } else {
                    webViewNavigator.evaluateJavaScript("""
                        map.flyTo([${initialPosition.lat},${initialPosition.lng}], 15, {animate: false});
                        
                        function onMapMove() {
                            var center = map.getCenter();
                            var zoom = map.getZoom();
                            window.kmpJsBridge.callNative("MoveCenter", center.lat + "," + center.lng + "," + zoom, null);
                        }
                        
                        map.on('moveend', onMapMove);
                    """.trimIndent())
                    init = true
                }
            }
        }
        LaunchedEffect (position, currentRadius, webViewState.loadingState) {
            if (webViewState.loadingState == LoadingState.Finished && init) {
                webViewNavigator.evaluateJavaScript("""
                    this.layer.clearLayers();
                    L.marker([${position.lat}, ${position.lng}]).addTo(this.layer);
                    L.circle([${position.lat}, ${position.lng}], {
                        color: '#199fff',
                        fillColor: '#199fff',
                        fillOpacity: 0.3,
                        radius: ${currentRadius * 1000F}
                    }).addTo(this.layer);
                """.trimIndent())
            }
        }
        LaunchedEffect(busStops, webViewState.loadingState) {
            if (webViewState.loadingState == LoadingState.Finished) {
                webViewNavigator.evaluateJavaScript(busStops.nearbyBusStopsLeafletScript())
            }
        }
        LanguageDarkModeChangeEffect (webViewState.loadingState) { _, darkMode ->
            if (webViewState.loadingState == LoadingState.Finished) {
                webViewNavigator.evaluateJavaScript("""
                    tileLayers.clearLayers();
                    
                    const argb = Number(${background.toArgb()});
                    const alpha = (argb >> 24) & 0xFF;
                    const red = (argb >> 16) & 0xFF;
                    const green = (argb >> 8) & 0xFF;
                    const blue = argb & 0xFF;
                    const alphaCss = alpha / 255;
                    mapElement.style.backgroundColor = "rgba(" + red + ", " + green + ", " + blue + ", " + alphaCss + ")";
                    
                    L.tileLayer('$darkMode' === 'true' ? 'https://cartodb-basemaps-{s}.global.ssl.fastly.net/dark_all/{z}/{x}/{y}.png?key=cb1_2hza_1_5548584f4b723493af41eb95' : 'https://cartodb-basemaps-{s}.global.ssl.fastly.net/rastertiles/voyager/{z}/{x}/{y}.png?key=cb1_2hza_1_5548584f4b723493af41eb95', {
                        maxZoom: 19,
                        attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OSM</a> contributors &copy; <a href="https://carto.com/attributions">CARTO</a>'
                    }).addTo(tileLayers);
                    
                    mapElement.querySelectorAll('.leaflet-control-zoom, .leaflet-control-attribution').forEach(element =>
                        element.classList.toggle('leaflet-dark-theme', '$darkMode' === 'true')
                    );
                """.trimIndent())
            }
        }

        if (!shouldHide) {
            WebView(
                modifier = Modifier.fillMaxSize(),
                state = webViewState,
                navigator = webViewNavigator,
                webViewJsBridge = webViewJsBridge,
                captureBackPresses = false
            )
        }
    }
}

actual val isMapOverlayAlwaysOnTop: Boolean = true
