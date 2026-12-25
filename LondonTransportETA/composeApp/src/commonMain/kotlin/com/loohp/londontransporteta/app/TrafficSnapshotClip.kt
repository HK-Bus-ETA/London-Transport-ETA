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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.OutlinedCard
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.loohp.londontransporteta.common.shared.LondonTrafficSnapshots.Camera
import com.loohp.londontransporteta.common.utils.currentEpochSeconds
import com.loohp.londontransporteta.compose.PhotoCamera
import com.loohp.londontransporteta.compose.PlatformIcon
import com.loohp.londontransporteta.compose.PlatformIcons
import com.loohp.londontransporteta.compose.PlatformText
import com.loohp.londontransporteta.compose.platformLargeShape
import com.loohp.londontransporteta.utils.Small
import com.loohp.londontransporteta.utils.append

@Composable
internal fun TrafficSnapshotCards(cameras: List<Camera>, expandedCamera: String?, onCameraClick: (String) -> Unit) {
    if (cameras.isEmpty()) return
    FlowRow(
        modifier = Modifier.padding(top = 10.dp, bottom = 10.dp, end = 20.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        for (camera in cameras) {
            OutlinedCard(
                modifier = Modifier.width(400.dp).padding(5.dp).clip(platformLargeShape),
                shape = platformLargeShape
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { onCameraClick(camera.id) }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlatformIcon(
                        modifier = Modifier.size(20.dp),
                        painter = PlatformIcons.Filled.PhotoCamera,
                        contentDescription = "Traffic Snapshot"
                    )
                    PlatformText(
                        fontSize = 16.sp,
                        lineHeight = 1.1F.em,
                        text = buildAnnotatedString {
                            append(camera.name)
                            append(" [${camera.id}]", SpanStyle(fontSize = TextUnit.Small))
                        }
                    )
                }
                val expanded = expandedCamera == camera.id
                AnimatedVisibility(
                    visible = expanded,
                    enter = expandVertically(
                        expandFrom = Alignment.Top,
                        animationSpec = spring(stiffness = Spring.StiffnessHigh)
                    ),
                    exit = shrinkVertically(
                        shrinkTowards = Alignment.Top,
                        animationSpec = spring(stiffness = Spring.StiffnessHigh)
                    )
                ) {
                    val clip = remember(camera) {
                        val timeSlot = currentEpochSeconds / 120
                        fun freshUrl(url: String): String = "$url${if ('?' in url) '&' else '?'}v=$timeSlot"
                        TrafficSnapshotMedia(freshUrl(camera.videoUrl), freshUrl(camera.imageUrl))
                    }
                    val frame = Modifier.fillMaxWidth().aspectRatio(4F / 3F)
                    if (expanded) {
                        TrafficSnapshotVideo(clip, frame)
                    } else {
                        // Release the player immediately so only the newly opened clip can play.
                        AsyncImage(
                            model = clip.imageUrl,
                            contentDescription = null,
                            modifier = frame,
                            contentScale = ContentScale.Fit
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal expect fun TrafficSnapshotVideo(clip: TrafficSnapshotMedia, modifier: Modifier)

internal data class TrafficSnapshotMedia(val videoUrl: String, val imageUrl: String) {
    fun playerMarkup(): String {
        fun mediaUrl(url: String): String = url.replace("&", "&amp;").replace("\"", "&quot;")
            .replace("<", "&lt;").replace(">", "&gt;")
    return """
        <!doctype html>
        <html lang="en">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <style>
            html, body { margin: 0; width: 100%; height: 100%; overflow: hidden; background: #444; }
            video { display: block; width: 100%; height: 100%; object-fit: contain; }
            #error { position: absolute; inset: 0; place-items: center; color: white;
                     background: #444; font: bold 18px system-ui, sans-serif; }
            #error:not([hidden]) { display: grid; }
        </style>
        <video src="${mediaUrl(videoUrl)}" poster="${mediaUrl(imageUrl)}" aria-label="Traffic snapshot clip"
               controls autoplay muted playsinline onerror="document.getElementById('error').hidden = false"></video>
        <div id="error" role="status" hidden>Clip unavailable</div>
        </html>
        """.trimIndent()
    }
}
