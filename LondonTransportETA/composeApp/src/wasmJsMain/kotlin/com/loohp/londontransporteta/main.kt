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

package com.loohp.londontransporteta

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.loohp.londontransporteta.appcontext.HistoryStack
import com.loohp.londontransporteta.appcontext.setVersionImpl
import com.loohp.londontransporteta.common.external.extractShareLink
import com.loohp.londontransporteta.common.external.shareLaunch
import com.loohp.londontransporteta.common.objects.Theme
import com.loohp.londontransporteta.common.shared.BASE_URL
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.common.shared.URL_ROUTE
import com.loohp.londontransporteta.common.shared.URL_STACK_COUNT
import com.loohp.londontransporteta.common.utils.asString
import com.loohp.londontransporteta.common.utils.provideGzipBodyAsTextImpl
import com.loohp.londontransporteta.common.utils.remove
import com.loohp.londontransporteta.compose.collectAsStateMultiplatform
import com.loohp.londontransporteta.utils.awaitCallback
import io.ktor.http.decodeURLPart
import io.ktor.util.decodeBase64Bytes
import io.ktor.util.encodeBase64
import kotlinx.browser.window
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.io.encoding.Base64
import kotlin.time.Duration.Companion.milliseconds


external fun canDecodeGzip(): Boolean
external fun decodeGzip(data: String, callback: (String) -> Unit)
external fun isAppleDevice(): Boolean
external fun isMobileDevice(): Boolean
external fun isStandaloneApp(): Boolean
external fun setDownloadAppSheetVisible(isApple: Boolean, visible: Boolean, forceDarkMode: Boolean, wasmSupported: Boolean)
external fun isDownloadAppSheetVisible(): Boolean
external fun isWasmSupported(callback: (Boolean) -> Unit)
external fun setThemeColor(color: Int, useDarkTheme: Boolean)

suspend fun isWasmSupported(): Boolean = awaitCallback { isWasmSupported { complete(it) } }

@OptIn(ExperimentalComposeUiApi::class, ExperimentalWasmJsInterop::class)
fun main() {
    setVersionImpl { Triple("com.loohp.londontransporteta", "1.0.1", 19) }
    if (canDecodeGzip()) {
        provideGzipBodyAsTextImpl { data, charset ->
            val defer = CompletableDeferred<String>()
            decodeGzip(Base64.encode(data)) {
                defer.complete(Base64.decode(it).asString(charset))
            }
            defer.await()
        }
    }
    window.onbeforeunload = {
        it.preventDefault()
        ("Are you sure you want to quit the app?").apply { it.returnValue = this }
    }
    window.history.replaceState(null, "", "${BASE_URL.remove("/#")}/#$URL_ROUTE")
    window.addEventListener("popstate") {
        CoroutineScope(Dispatchers.Main).launch {
            delay(100.milliseconds)
            if (URL_STACK_COUNT < HistoryStack.historyStack.value.size) {
                HistoryStack.historyStack.value.lastOrNull()?.finish()
            }
        }
    }
    ComposeViewport(viewportContainerId = "compose-target") {
        var language by remember { mutableStateOf(Shared.language) }
        val historyStack by HistoryStack.historyStack.collectAsStateMultiplatform()

        LaunchedEffect (Unit) {
            window.location.href.extractShareLink()?.shareLaunch(HistoryStack.historyStack.value.last(), true)
        }
        LaunchedEffect (Unit) {
            while (true) {
                language = Shared.language
                delay(500.milliseconds)
            }
        }
        LaunchedEffect (language) {
            window.document.title = "London Transport ETA"
            window.document.documentElement?.setAttribute("lang", language)
        }
        LaunchedEffect (historyStack) {
            delay(100.milliseconds)
            val url = "${BASE_URL.remove("/#")}${"/#".repeat(historyStack.size + 1)}$URL_ROUTE"
            if (window.location.href.decodeURLPart() != url.decodeURLPart()) {
                if (URL_STACK_COUNT > historyStack.size) {
                    window.history.back()
                    delay(100.milliseconds)
                    window.history.replaceState(null, "", url)
                } else {
                    window.history.pushState(null, "", url)
                }
            }
        }
        LaunchedEffect (Unit) {
            val wasmSupported = isWasmSupported()
            var forceDarkMode: Boolean? = null
            while (true) {
                val value = Shared.theme == Theme.DARK
                if (value != forceDarkMode) {
                    forceDarkMode = value
                    if (isDownloadAppSheetVisible()) {
                        setDownloadAppSheetVisible(isAppleDevice(), true, value, wasmSupported)
                    }
                }
                delay(100.milliseconds)
            }
        }

        App { window.document.getElementById("splash")?.remove() }
    }
}
