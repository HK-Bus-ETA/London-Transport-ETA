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

package com.loohp.londontransporteta.notificationserver

import com.loohp.londontransporteta.common.appcontext.AppBundle
import com.loohp.londontransporteta.common.appcontext.AppContext
import com.loohp.londontransporteta.common.appcontext.AppIntent
import com.loohp.londontransporteta.common.appcontext.AppShortcutIcon
import com.loohp.londontransporteta.common.appcontext.FormFactor
import com.loohp.londontransporteta.common.appcontext.ToastDuration
import com.loohp.londontransporteta.common.appcontext.withGlobalWritingFilesCounter
import com.loohp.londontransporteta.common.objects.Preferences
import com.loohp.londontransporteta.common.utils.BackgroundRestrictionType
import com.loohp.londontransporteta.common.utils.StringReadChannel
import com.loohp.londontransporteta.common.utils.londonZoneId
import com.loohp.londontransporteta.common.utils.toStringReadChannel
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.charsets.Charset
import io.ktor.utils.io.jvm.javaio.copyTo
import io.ktor.utils.io.jvm.javaio.toByteReadChannel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toJavaLocalDateTime
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.encodeToStream
import java.io.File
import java.nio.file.Files
import java.time.ZoneId
import java.time.format.DateTimeFormatter


val DATA_FOLDER: File by lazy {
    val path = File("data").toPath()
    if (!Files.exists(path)) {
        Files.createDirectories(path)
    }
    path.toFile()
}

@Suppress("NOTHING_TO_INLINE")
private inline fun doNothing() = Unit

object ServerAppContext: AppContext {
    override val packageName: String = "com.loohp.londontransporteta.notificationserver"
    override val versionName: String = "1.0.0"
    override val versionCode: Long = 1
    override val screenWidth: Int = 1
    override val screenHeight: Int = 1
    override val minScreenSize: Int = 1
    override val screenScale: Float = 1F
    override val density: Float = 1F
    override val scaledDensity: Float = 1F
    override val formFactor: FormFactor = FormFactor.NORMAL
    override fun syncPreference(preferences: Preferences) = doNothing()
    override fun requestPreferencesIfPossible(): Deferred<Boolean> = CompletableDeferred(false)
    override fun hasConnection(): Boolean = true
    override fun currentBackgroundRestrictions(): BackgroundRestrictionType = BackgroundRestrictionType.NONE
    override fun logFirebaseEvent(title: String, values: AppBundle) = doNothing()
    override fun getResourceString(resId: Int): String = ""
    override fun isScreenRound(): Boolean = false
    override fun startActivity(appIntent: AppIntent) = doNothing()
    override fun startForegroundService(appIntent: AppIntent) = doNothing()
    override fun showToastText(text: String, duration: ToastDuration) = doNothing()
    override fun setAppShortcut(id: String, shortLabel: String, longLabel: String, icon: AppShortcutIcon, tint: Long?, rank: Int, url: String) = doNothing()
    override fun sendLocalNotification(id: Int, channel: String, title: String, content: String, url: String) = doNothing()

    override fun removeAppShortcut(id: String) = doNothing()
    override suspend fun <T> withHighBandwidthNetwork(block: suspend () -> T): T = block.invoke()

    override suspend fun readTextFile(fileName: String, charset: Charset): StringReadChannel {
        return File(DATA_FOLDER, fileName).inputStream().toStringReadChannel(charset)
    }

    override suspend fun writeTextFile(fileName: String, writeText: () -> StringReadChannel) {
        withGlobalWritingFilesCounter {
            File(DATA_FOLDER, fileName).outputStream().use {
                writeText.invoke().transferTo(it)
                it.flush()
            }
        }
    }

    @OptIn(ExperimentalSerializationApi::class)
    override suspend fun <T> writeTextFile(fileName: String, json: Json, serializer: SerializationStrategy<T>, writeJson: () -> T) {
        withGlobalWritingFilesCounter {
            File(DATA_FOLDER, fileName).outputStream().use {
                val value = writeJson.invoke()
                json.encodeToStream(serializer, value, it)
                it.flush()
            }
        }
    }

    override suspend fun readRawFile(fileName: String): ByteReadChannel {
        return File(DATA_FOLDER, fileName).inputStream().toByteReadChannel()
    }

    override suspend fun writeRawFile(fileName: String, writeBytes: () -> ByteReadChannel) {
        withGlobalWritingFilesCounter {
            File(DATA_FOLDER, fileName).outputStream().use {
                writeBytes.invoke().copyTo(it)
                it.flush()
            }
        }
    }

    override suspend fun listFiles(): List<String> {
        return DATA_FOLDER.listFiles()?.map { it.name }.orEmpty()
    }

    override suspend fun deleteFile(fileName: String): Boolean {
        return File(DATA_FOLDER, fileName).delete()
    }

    override fun formatTime(localDateTime: LocalDateTime): String {
        return localDateTime.toJavaLocalDateTime()
            .atZone(ZoneId.of(londonZoneId))
            .format(DateTimeFormatter.ofPattern("HH:mm:ss"))
    }

    override fun formatDateTime(localDateTime: LocalDateTime, includeTime: Boolean): String {
        val pattern = if (includeTime) "dd/MM/yyyy HH:mm:ss zzz" else "dd/MM/yyyy"
        return localDateTime.toJavaLocalDateTime()
            .atZone(ZoneId.of(londonZoneId))
            .format(DateTimeFormatter.ofPattern(pattern))
    }

}