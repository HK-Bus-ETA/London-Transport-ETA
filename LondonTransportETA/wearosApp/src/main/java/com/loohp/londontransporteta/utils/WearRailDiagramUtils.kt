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

package com.loohp.londontransporteta.utils

import androidx.annotation.FloatRange
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.loohp.londontransporteta.common.utils.LondonRailDiagramRow
import com.loohp.londontransporteta.common.utils.layout
import com.loohp.londontransporteta.common.utils.londonRailWatchColor

@Suppress("NOTHING_TO_INLINE")
private inline fun DrawScope.drawPath(
    path: Path,
    color: Color,
    @FloatRange(from = 0.0, to = 1.0) alpha: Float = 1.0f,
    style: DrawStyle = Fill,
    colorFilter: ColorFilter? = null,
    blendMode: BlendMode = DrawScope.DefaultBlendMode,
    outlineMode: Boolean,
    outlineWidth: Float
) {
    drawPath(path, color, alpha, style, colorFilter, blendMode)
    if (outlineMode && style is Stroke) {
        val stroke = Stroke(
            width = style.width - outlineWidth,
            miter = style.miter,
            cap = style.cap,
            join = style.join,
            pathEffect = style.pathEffect
        )
        drawPath(path, Color(0xFF000000), alpha, stroke, colorFilter, blendMode)
    }
}

@Composable
fun LondonRailLineSection(row: LondonRailDiagramRow, lineColor: Color, ambientMode: Boolean, selected: Boolean) {
    Canvas(Modifier.fillMaxSize()) {
        val lineWidth = 4.5.dp.toPx()
        val drawing = row.layout(size.width, size.height, 7.dp.toPx(), lineWidth)
        val dash = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 3.5.dp.toPx()))
        for (track in drawing.strokes) {
            val path = Path().apply {
                moveTo(track.startX, track.startY)
                track.turn?.let {
                    lineTo(it.centerX, track.startY)
                    arcTo(Rect(Offset(it.centerX, it.centerY), it.radius), it.startAngle, it.sweepAngle, false)
                }
                lineTo(track.endX, track.endY)
            }
            drawPath(path, lineColor, style = Stroke(lineWidth, pathEffect = dash.takeIf { track.dashed }),
                outlineMode = ambientMode, outlineWidth = lineWidth * 0.6F)
        }
        fun marker(radius: Float, color: Color) {
            drawRoundRect(
                color, Offset(drawing.stationX - radius, drawing.stationY - radius),
                Size(radius * 2F + drawing.stationWidthExpansion, radius * 2F), CornerRadius(radius)
            )
        }
        marker(5.5.dp.toPx(), Color(londonRailWatchColor(0xFF003180)))
        marker(3.75.dp.toPx(), if (ambientMode) Color.Black else if (selected) Color.Yellow else Color.White)
    }
}
