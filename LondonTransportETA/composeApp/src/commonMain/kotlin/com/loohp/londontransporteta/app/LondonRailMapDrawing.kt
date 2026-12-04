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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.floor
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val TILE_PIXEL_SIZE = 512
private const val TILE_BLEED_PIXELS = 2
private const val TILE_CACHE_PIXELS = 12_000_000
private val tileScales = floatArrayOf(0.5F, 0.75F, 1F, 1.5F, 2F, 3F, 4F, 6F, 8F, 12F, 16F)

private val outOfHoursTrackColor = Color(0xFFE9E9E9)
private val suspendedTrackColor = Color(0xFFD6D6D6)
private val suspendedLabelColor = Color(0xFF808080)

@Serializable
private data class RailMapGeometryData(val glyphs: Map<String, String>, val draws: List<RailMapDrawData>)

@Serializable
private data class RailMapDrawData(
    val bounds: List<Int>,
    val path: String? = null,
    val glyph: String? = null,
    val matrix: List<Float>? = null,
    val fill: Int? = null,
    val stroke: RailMapStrokeData? = null,
    val label: Int? = null,
    val line: String? = null
)

@Serializable
private data class RailMapStrokeData(
    val color: Int,
    val width: Float,
    val roundCap: Boolean,
    val roundJoin: Boolean,
    val dash: List<Float>? = null,
    val phase: Float = 0F
)

internal data class RailMapTrackMask(val lines: Set<String>, val sections: Map<String, Path>)

internal data class RailMapDrawingStatus(
    val outOfHours: RailMapTrackMask,
    val disrupted: RailMapTrackMask,
    val closedLabels: Set<Int>,
    val delayedSections: Map<String, Path>
) {
    private val delayBounds = delayedSections.values.map { it.getBounds() }

    fun hasGlow(bounds: IntRect): Boolean {
        val area = Rect(bounds.left.toFloat(), bounds.top.toFloat(), bounds.right.toFloat(), bounds.bottom.toFloat())
        return delayBounds.any { it.overlaps(area) }
    }
}

internal fun railMapTileScale(viewScale: Float, visible: IntRect): Float {
    // Leave room for the tiles that only partly intersect the viewport.
    val budgetScale = sqrt(TILE_CACHE_PIXELS * 0.65F / (visible.width.toFloat() * visible.height))
    val preferred = viewScale * 0.9F
    return tileScales.firstOrNull { it >= preferred && it <= budgetScale }
        ?: tileScales.lastOrNull { it <= minOf(preferred, budgetScale) }
        ?: tileScales.first()
}

internal fun railMapTiles(area: IntRect, mapBounds: IntRect, scale: Float): List<RailMapTileKey> {
    if (area.isEmpty) return emptyList()
    val side = (TILE_PIXEL_SIZE / 2F.pow(floor(log2(scale)))).toInt()
    return buildList {
        for (top in (area.top / side * side) until area.bottom step side) {
            for (left in (area.left / side * side) until area.right step side) {
                val bounds = IntRect(left, top, left + side, top + side).intersect(mapBounds)
                add(RailMapTileKey(bounds, scale))
            }
        }
    }
}

internal data class RailMapTileKey(val bounds: IntRect, val scale: Float)

internal class RailMapTile(
    val key: RailMapTileKey,
    val status: RailMapDrawingStatus?,
    private val image: ImageBitmap,
    private val peakGlow: ImageBitmap?
) {
    val pixels get() = image.width * image.height * if (peakGlow == null) 1 else 2

    fun draw(scope: DrawScope, glowStrength: Float) = with(scope) {
        val (bounds, scale) = key
        clipRect(bounds.left.toFloat(), bounds.top.toFloat(), bounds.right.toFloat(), bounds.bottom.toFloat()) {
            withTransform({
                translate(bounds.left - TILE_BLEED_PIXELS / scale, bounds.top - TILE_BLEED_PIXELS / scale)
                this.scale(1F / scale, 1F / scale, Offset.Zero)
            }) {
                drawImage(image)
                peakGlow?.let { drawImage(it, alpha = glowStrength) }
            }
        }
    }
}

internal class RailMapTileCache {
    private val entries = linkedMapOf<RailMapTileKey, RailMapTile>()
    private var pixels = 0

    fun contains(key: RailMapTileKey, status: RailMapDrawingStatus?): Boolean =
        entries[key]?.let { it.status === status } == true

    fun touch(keys: Collection<RailMapTileKey>) {
        for (key in keys) {
            val tile = entries.remove(key) ?: continue
            entries[key] = tile
        }
    }

    fun store(tile: RailMapTile, visible: Set<RailMapTileKey>): List<RailMapTile> {
        entries.remove(tile.key)?.let { pixels -= it.pixels }
        entries[tile.key] = tile
        pixels += tile.pixels
        val oldest = entries.iterator()
        while (pixels > TILE_CACHE_PIXELS && oldest.hasNext()) {
            val entry = oldest.next()
            if (entry.key != tile.key && entry.key !in visible) {
                pixels -= entry.value.pixels
                oldest.remove()
            }
        }
        return entries.values.sortedBy { it.key.scale }
    }
}

internal class RailMapDrawing(bytes: ByteArray) {
    private val operations: List<Operation>

    init {
        val geometry = Json.decodeFromString<RailMapGeometryData>(bytes.decodeToString())
        val parser = PathParser()
        val paths = mutableMapOf<String, Path>()
        operations = geometry.draws.map { data ->
            val pathData = data.path ?: geometry.glyphs.getValue(checkNotNull(data.glyph))
            val path = paths.getOrPut(pathData) {
                parser.clear()
                parser.parsePathString(pathData).toPath()
            }
            Operation(data, path)
        }
    }

    fun draw(scope: DrawScope, visible: IntRect, status: RailMapDrawingStatus?) = with(scope) {
        val glowBounds = if (status?.delayedSections.isNullOrEmpty()) visible else visible.inflate(8)
        for (operation in operations) {
            if (operation.bounds.overlaps(glowBounds)) operation.draw(this, status)
        }
    }

    fun rasterize(key: RailMapTileKey, status: RailMapDrawingStatus?): RailMapTile {
        val (bounds, scale) = key
        val bleed = (TILE_BLEED_PIXELS / scale).toInt() + 1
        val visible = bounds.inflate(bleed)
        val hasGlow = status?.hasGlow(visible) == true
        val baseStatus = if (hasGlow) status?.copy(delayedSections = emptyMap()) else status

        fun render(style: RailMapDrawingStatus?): ImageBitmap {
            val image = ImageBitmap(
                width = (bounds.width * scale).roundToInt() + 2 * TILE_BLEED_PIXELS,
                height = (bounds.height * scale).roundToInt() + 2 * TILE_BLEED_PIXELS
            )
            CanvasDrawScope().draw(Density(1F), LayoutDirection.Ltr, Canvas(image), Size(image.width.toFloat(), image.height.toFloat())) {
                drawRect(Color.White)
                withTransform({
                    translate(TILE_BLEED_PIXELS - bounds.left * scale, TILE_BLEED_PIXELS - bounds.top * scale)
                    this.scale(scale, scale, Offset.Zero)
                }) {
                    draw(this, visible, style)
                }
            }
            image.prepareToDraw()
            return image
        }

        val image = render(baseStatus)
        // Only affected tiles get a second image. Each frame blends the cached pair.
        val peakGlow = if (hasGlow) render(status) else null
        return RailMapTile(key, status, image, peakGlow)
    }

    private class Operation(data: RailMapDrawData, val path: Path) {
        val bounds = IntRect(data.bounds[0], data.bounds[1], data.bounds[2], data.bounds[3])
        private val matrix = data.matrix?.let { values ->
            val (a, b, c, d, x) = values
            Matrix().apply {
                this[0, 0] = a
                this[0, 1] = b
                this[1, 0] = c
                this[1, 1] = d
                this[3, 0] = x
                this[3, 1] = values[5]
            }
        }
        private val fill = data.fill?.let { Color(it or 0xFF000000.toInt()) }
        private val label = data.label
        private val line = data.line
        private val strokeColor = data.stroke?.let { Color(it.color or 0xFF000000.toInt()) }
        private val stroke = data.stroke?.let { spec ->
            val effect = spec.dash?.let { dash ->
                val intervals = if (dash.size % 2 == 0) dash else dash + dash
                PathEffect.dashPathEffect(intervals.toFloatArray(), spec.phase)
            }
            Stroke(
                width = spec.width,
                cap = if (spec.roundCap) StrokeCap.Round else StrokeCap.Butt,
                join = if (spec.roundJoin) StrokeJoin.Round else StrokeJoin.Miter,
                pathEffect = effect
            )
        }

        private val glow = stroke?.takeIf { line != null }?.let {
            listOf(
                Stroke(width = it.width * 2.6F, cap = StrokeCap.Round, join = StrokeJoin.Round),
                Stroke(width = it.width * 1.8F, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        fun draw(scope: DrawScope, status: RailMapDrawingStatus?) = with(scope) {
            val paint = if (label != null && status?.closedLabels?.contains(label) == true) suspendedLabelColor else fill
            val wholeTrackColor = when {
                line == null -> null
                status?.outOfHours?.lines?.contains(line) == true -> outOfHoursTrackColor
                status?.disrupted?.lines?.contains(line) == true -> suspendedTrackColor
                else -> null
            }
            val outline = wholeTrackColor ?: strokeColor
            val outOfHours = if (line != null && wholeTrackColor == null) status?.outOfHours?.sections?.get(line) else null
            val disrupted = if (line != null && wholeTrackColor == null) status?.disrupted?.sections?.get(line) else null
            val delay = if (line != null && wholeTrackColor == null) status?.delayedSections?.get(line) else null
            if (delay != null && glow != null) {
                clipPath(delay) {
                    if (outOfHours != null && disrupted != null) {
                        clipPath(outOfHours, ClipOp.Difference) {
                            clipPath(disrupted, ClipOp.Difference) { drawGlow() }
                        }
                    } else {
                        val closedSection = outOfHours ?: disrupted
                        if (closedSection != null) clipPath(closedSection, ClipOp.Difference) { drawGlow() }
                        else drawGlow()
                    }
                }
            }
            drawTransformed {
                if (paint != null) drawPath(path, paint)
                if (outline != null && stroke != null) drawPath(path, outline, style = stroke)
            }
            // Both versions occupy the same layer as the affected stroke.
            if (stroke != null) {
                if (disrupted != null) {
                    clipPath(disrupted) { drawTransformed { drawPath(path, suspendedTrackColor, style = stroke) } }
                }
                if (outOfHours != null) {
                    clipPath(outOfHours) { drawTransformed { drawPath(path, outOfHoursTrackColor, style = stroke) } }
                }
            }
        }

        private fun DrawScope.drawGlow() = drawTransformed {
            val color = strokeColor
            if (color != null && glow != null) {
                drawPath(path, color, alpha = 0.18F, style = glow[0])
                drawPath(path, color, alpha = 0.28F, style = glow[1])
            }
        }

        private inline fun DrawScope.drawTransformed(draw: DrawScope.() -> Unit) {
            if (matrix == null) {
                draw()
            } else {
                withTransform({ transform(matrix) }, draw)
            }
        }
    }
}
