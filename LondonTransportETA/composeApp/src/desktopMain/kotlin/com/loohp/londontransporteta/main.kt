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

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.loohp.londontransporteta.appcontext.setVersionImpl
import com.loohp.londontransporteta.appcontext.setWidthHeightDensityImpl
import com.loohp.londontransporteta.compose.ImmediateEffect
import com.loohp.londontransporteta.shared.DesktopShared
import java.awt.Dimension


fun main() = application {
    DesktopShared.setSystemFormatProviders()
    DesktopShared.setDefaultExceptionHandler()
    DesktopShared.startupJavaFX()
    setVersionImpl { Triple("London Transport ETA", "1.0.0", 11) }
    Window(
        onCloseRequest = ::exitApplication,
        title = "London Transport ETA",
        icon = @Suppress("DEPRECATION") painterResource("icon_full_smaller.png"),
        state = rememberWindowState(size = DpSize(1200.dp, 800.dp)),
    ) {
        val composeWindow = LocalWindowInfo.current.containerSize
        val density = LocalDensity.current.density
        ImmediateEffect (Unit) {
            window.minimumSize = Dimension(337, 600)
        }
        ImmediateEffect (composeWindow.width, composeWindow.height, density) {
            val impl = Triple(composeWindow.width, composeWindow.height, density)
            setWidthHeightDensityImpl { impl }
        }
        App()

    }
}
