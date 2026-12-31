package com.loohp.londontransporteta.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.loohp.londontransporteta.appcontext.ScreenState
import com.loohp.londontransporteta.appcontext.isDarkMode
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.compose.collectAsStateMultiplatform
import com.multiplatform.webview.jsbridge.IJsMessageHandler
import com.multiplatform.webview.jsbridge.JsMessage
import com.multiplatform.webview.jsbridge.rememberWebViewJsBridge
import com.multiplatform.webview.web.LoadingState
import com.multiplatform.webview.web.WebView
import com.multiplatform.webview.web.WebViewNavigator
import com.multiplatform.webview.web.rememberWebViewNavigator
import com.multiplatform.webview.web.rememberWebViewStateWithHTMLData
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

@Composable
internal actual fun RailGeoBasemap(
    data: GeoRailMap,
    visibleOperators: Set<String>,
    stations: List<GeoRailStation>,
    nearest: GeoRailStation?,
    starting: GeoRailStation?,
    pan: RailMapPan?,
    visible: Boolean,
    onStationSelected: (String) -> Unit,
    onStationLongPressed: (String) -> Unit
) {
    KCEFWebContainer {
        val shouldHide by ScreenState.hasInterruptElement.collectAsStateMultiplatform()
        val markup = remember { baseHtml.replace("setView([51.5074, -0.1278], 13)", "setView([51.511, -0.124], 10)") }
        val state = rememberWebViewStateWithHTMLData(markup)
        val navigator = rememberWebViewNavigator()
        val bridge = rememberWebViewJsBridge()
        val stationSelected = rememberUpdatedState(onStationSelected)
        val stationLongPressed = rememberUpdatedState(onStationLongPressed)
        val scope = rememberCoroutineScope()
        val features = rememberLeafletRailFeatures(data, visibleOperators, stations)
        val dark = Shared.theme.isDarkMode
        var appliedPan by remember(state) { mutableStateOf<RailMapPan?>(null) }
        LaunchedEffect(bridge) {
            bridge.register(object : IJsMessageHandler {
                override fun methodName(): String = "SelectRailStation"
                override fun handle(message: JsMessage, navigator: WebViewNavigator?, callback: (String) -> Unit) {
                    scope.launch { stationSelected.value(message.params) }
                }
            })
        }
        LaunchedEffect(bridge) {
            bridge.register(object : IJsMessageHandler {
                override fun methodName(): String = "SetRailStartingStation"
                override fun handle(message: JsMessage, navigator: WebViewNavigator?, callback: (String) -> Unit) {
                    scope.launch { stationLongPressed.value(message.params) }
                }
            })
        }
        LaunchedEffect(state.loadingState, dark) {
            if (state.loadingState == LoadingState.Finished) {
                val tiles = if (dark) "dark_nolabels" else "light_nolabels"
                navigator.evaluateJavaScript("""
                    tileLayers.clearLayers();
                    L.tileLayer('https://cartodb-basemaps-{s}.global.ssl.fastly.net/$tiles/{z}/{x}/{y}.png?key=cb1_2hza_1_5548584f4b723493af41eb95', {
                        maxZoom: 19,
                        attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OSM</a> contributors &copy; <a href="https://carto.com/attributions">CARTO</a>'
                    }).addTo(tileLayers);
                """.trimIndent())
            }
        }
        LaunchedEffect(state.loadingState, features) {
            if (state.loadingState == LoadingState.Finished) {
                navigator.evaluateJavaScript("""
                    ($DRAW_NATIONAL_RAIL_LEAFLET)(map, ${Json.encodeToString(features)},
                        code => window.kmpJsBridge.callNative("SelectRailStation", code, null),
                        code => window.kmpJsBridge.callNative("SetRailStartingStation", code, null));
                """.trimIndent())
            }
        }
        LaunchedEffect(state.loadingState, nearest, starting, visible, shouldHide) {
            if (state.loadingState == LoadingState.Finished) {
                val blue = nearest.takeIf { visible && !shouldHide }
                val green = starting.takeIf { visible && !shouldHide }
                navigator.evaluateJavaScript("""
                    {
                    const updateRailPulse = $SET_RAIL_PULSE_LEAFLET;
                    updateRailPulse(map, 'nearestRailPulse', ${blue?.lat ?: "NaN"}, ${blue?.lng ?: "NaN"}, '$NEAREST_RAIL_STATION_COLOR_CSS');
                    updateRailPulse(map, 'startingRailPulse', ${green?.lat ?: "NaN"}, ${green?.lng ?: "NaN"}, '$STARTING_RAIL_STATION_COLOR_CSS');
                    }
                """.trimIndent())
            }
        }
        LaunchedEffect(state.loadingState, pan, visible) {
            if (state.loadingState == LoadingState.Finished && visible && pan != appliedPan) {
                pan?.station?.let { station ->
                    navigator.evaluateJavaScript(
                        "map.flyTo([${station.lat}, ${station.lng}], Math.max(14, map.getZoom()), {duration: 0.5});"
                    )
                    appliedPan = pan
                }
            }
        }
        LaunchedEffect(state.loadingState, visible, shouldHide) {
            if (state.loadingState == LoadingState.Finished && visible && !shouldHide) {
                navigator.evaluateJavaScript("requestAnimationFrame(() => map.invalidateSize({pan: false}));")
            }
        }
        WebView(
            modifier = if (visible && !shouldHide) Modifier.fillMaxSize() else Modifier.size(0.dp),
            state = state,
            navigator = navigator,
            webViewJsBridge = bridge,
            captureBackPresses = false
        )
    }
}
