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

package com.loohp.londontransporteta.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.wear.compose.material.MaterialTheme
import com.loohp.londontransporteta.common.shared.Shared

@Composable
fun LondonTransportETATheme(
    content: @Composable () -> Unit
) {
    val useMetropolitanFont by Shared.useMetropolitanFont.collectAsState()
    val typography = remember(useMetropolitanFont) { appTypography(useMetropolitanFont) }
    MaterialTheme(
        colors = wearColorPalette,
        typography = typography,
        content = content
    )
}