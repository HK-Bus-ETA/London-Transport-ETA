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

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.loohp.londontransporteta.common.objects.Operator
import com.loohp.londontransporteta.common.shared.Registry
import com.loohp.londontransporteta.common.utils.LondonRailDiagramRow as Diagram
import com.loohp.londontransporteta.common.utils.buildLondonRailDiagram as buildDiagram
import com.loohp.londontransporteta.common.utils.layout
import com.loohp.londontransporteta.common.utils.LondonRailDiagramDrawing

internal data class LondonRailDiagramRow(val color: Color, val topology: Diagram) {
    val labelGap get() = topology.labelGap.dp
    val width get() = topology.width.dp
}

internal fun buildLondonRailDiagram(operator: Operator, stops: List<Registry.StopData>, color: Color): List<LondonRailDiagramRow> =
    buildDiagram(operator, stops).map { LondonRailDiagramRow(color, it) }

@Composable
internal fun LondonRailDiagramSection(
    row: LondonRailDiagramRow,
    extension: Boolean = false,
    highlight: RouteHighlightType = RouteHighlightType.NORMAL
) {
    Canvas(Modifier.fillMaxSize()) {
        val lineWidth = 9.dp.toPx()
        val drawing = row.topology.layout(size.width, size.height, 14.dp.toPx(), lineWidth, extension)
        drawLondonRailTracks(drawing, lineWidth, row.color)
        if (!extension) {
            val center = Offset(drawing.stationX, drawing.stationY)
            val outerRadius = 15.dp.toPx() / 1.4F
            val innerRadius = 7.5.dp.toPx()
            drawRoundRect(
                color = Color(0xFF003180),
                topLeft = center - Offset(outerRadius, outerRadius),
                size = Size(outerRadius * 2 + drawing.stationWidthExpansion, outerRadius * 2),
                cornerRadius = CornerRadius(outerRadius)
            )
            drawRoundRect(
                color = highlight.color,
                topLeft = center - Offset(innerRadius, innerRadius),
                size = Size(innerRadius * 2 + drawing.stationWidthExpansion, innerRadius * 2),
                cornerRadius = CornerRadius(innerRadius)
            )
        }
    }
}


internal fun DrawScope.drawLondonRailTracks(
    drawing: LondonRailDiagramDrawing,
    lineWidth: Float,
    lineColor: Color,
    affectedColor: Color = lineColor
) {
    val dash = PathEffect.dashPathEffect(floatArrayOf(14.dp.toPx(), 7.dp.toPx()))
    for (track in drawing.strokes) {
        val color = if (track.affected) affectedColor else lineColor
        val effect = dash.takeIf { track.dashed }
        val turn = track.turn
        if (turn == null) {
            drawLine(color, Offset(track.startX, track.startY), Offset(track.endX, track.endY), lineWidth, pathEffect = effect)
        } else {
            val path = Path().apply {
                moveTo(track.startX, track.startY)
                lineTo(turn.centerX, track.startY)
                arcTo(Rect(Offset(turn.centerX, turn.centerY), turn.radius), turn.startAngle, turn.sweepAngle, false)
                lineTo(track.endX, track.endY)
            }
            drawPath(path, color, style = Stroke(width = lineWidth, pathEffect = effect))
        }
    }
}
