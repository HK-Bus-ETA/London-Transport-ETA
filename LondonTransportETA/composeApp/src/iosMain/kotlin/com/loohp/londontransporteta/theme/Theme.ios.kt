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

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import com.materialkolor.dynamicColorScheme
import com.slapps.cupertino.theme.CupertinoTheme
import com.slapps.cupertino.theme.Typography as CupertinoTypography
import com.slapps.cupertino.theme.darkColorScheme
import com.slapps.cupertino.theme.lightColorScheme

@Composable
fun resolveColorScheme(useDarkTheme: Boolean, customColor: Color?): ColorScheme {
    return when {
        customColor != null -> dynamicColorScheme(customColor, useDarkTheme, true)
        useDarkTheme -> DarkColors
        else -> LightColors
    }
}

@Composable
actual fun AppTheme(
    useDarkTheme: Boolean,
    customColor: Color?,
    useMetropolitanFont: Boolean,
    content: @Composable () -> Unit
) {
    val fontFamily = appFontFamily(useMetropolitanFont)
    MaterialTheme(
        colorScheme = resolveColorScheme(useDarkTheme, customColor),
        typography = MaterialTheme.typography.applyFontFamily(fontFamily),
    ) {
        CupertinoTheme(
            colorScheme = if (!useDarkTheme) lightColorScheme() else darkColorScheme(),
            typography = CupertinoTypography().applyFontFamily(fontFamily),
            content = content
        )
    }
}

private fun CupertinoTypography.applyFontFamily(fontFamily: FontFamily): CupertinoTypography {
    return copy(
        largeTitle = largeTitle.copy(fontFamily = fontFamily),
        title1 = title1.copy(fontFamily = fontFamily),
        title2 = title2.copy(fontFamily = fontFamily),
        title3 = title3.copy(fontFamily = fontFamily),
        headline = headline.copy(fontFamily = fontFamily),
        body = body.copy(fontFamily = fontFamily),
        callout = callout.copy(fontFamily = fontFamily),
        subhead = subhead.copy(fontFamily = fontFamily),
        footnote = footnote.copy(fontFamily = fontFamily),
        caption1 = caption1.copy(fontFamily = fontFamily),
        caption2 = caption2.copy(fontFamily = fontFamily),
    )
}
