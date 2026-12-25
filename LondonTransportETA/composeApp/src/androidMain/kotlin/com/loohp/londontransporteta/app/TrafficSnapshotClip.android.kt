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

import android.content.Context
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.viewinterop.AndroidView
import coil3.compose.AsyncImage
import com.loohp.londontransporteta.compose.PlatformCircularProgressIndicator
import com.loohp.londontransporteta.compose.PlatformText

@Composable
internal actual fun TrafficSnapshotVideo(clip: TrafficSnapshotMedia, modifier: Modifier) {
    key(clip) {
        var ready by remember { mutableStateOf(false) }
        var failed by remember { mutableStateOf(false) }
        Box(modifier.background(Color(0xFF444444)), contentAlignment = Alignment.Center) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    TrafficClipView(context, clip.videoUrl, onFrame = { ready = true }, onError = { failed = true })
                },
                onRelease = { it.release() }
            )
            if (!ready || failed) {
                AsyncImage(
                    model = clip.imageUrl,
                    contentDescription = "Traffic snapshot",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
                if (failed) {
                    PlatformText("Clip unavailable", color = Color.White, modifier = Modifier.background(Color(0xCC000000)))
                } else {
                    PlatformCircularProgressIndicator()
                }
            }
        }
    }
}

private class TrafficClipView(
    context: Context,
    private val videoUrl: String,
    private val onFrame: () -> Unit,
    private val onError: () -> Unit
) : TextureView(context), TextureView.SurfaceTextureListener {
    private var player: MediaPlayer? = null
    private var surface: Surface? = null
    private var prepared = false
    private var videoWidth = 0
    private var videoHeight = 0

    init {
        isOpaque = false
        surfaceTextureListener = this
        contentDescription = "Pause or resume traffic clip"
        setOnClickListener {
            if (prepared) {
                player?.let { if (it.isPlaying) it.pause() else it.start() }
            }
        }
    }

    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
        val output = Surface(texture).also { surface = it }
        val media = MediaPlayer().also { player = it }
        try {
            media.setSurface(output)
            media.setDataSource(videoUrl)
            media.setOnVideoSizeChangedListener { _, w, h ->
                videoWidth = w
                videoHeight = h
                fitVideo()
            }
            media.setOnPreparedListener {
                prepared = true
                it.setVolume(0F, 0F)
                it.isLooping = true
                it.start()
            }
            media.setOnInfoListener { _, what, _ ->
                if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START) onFrame()
                false
            }
            media.setOnErrorListener { _, _, _ ->
                release()
                onError()
                true
            }
            media.prepareAsync()
        } catch (_: Exception) {
            release()
            onError()
        }
    }

    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) {
        fitVideo()
    }

    private fun fitVideo() {
        if (width <= 0 || height <= 0 || videoWidth <= 0 || videoHeight <= 0) return
        val fit = minOf(width.toFloat() / videoWidth, height.toFloat() / videoHeight)
        setTransform(Matrix().apply {
            setScale(videoWidth * fit / width, videoHeight * fit / height, width / 2F, height / 2F)
        })
    }

    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
        release()
        return true
    }

    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit

    fun release() {
        prepared = false
        player?.release()
        player = null
        surface?.release()
        surface = null
    }
}
