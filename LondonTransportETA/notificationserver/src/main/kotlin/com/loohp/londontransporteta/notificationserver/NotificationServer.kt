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

import com.google.auth.oauth2.GoogleCredentials
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.ApnsConfig
import com.google.firebase.messaging.Aps
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingException
import com.google.firebase.messaging.Message
import com.loohp.londontransporteta.common.shared.Registry
import com.loohp.londontransporteta.common.utils.currentLocalDateTime
import com.loohp.londontransporteta.common.utils.londonZoneId
import com.loohp.londontransporteta.common.utils.toString
import com.loohp.londontransporteta.notificationserver.utils.asLogging
import com.loohp.londontransporteta.notificationserver.utils.awaitUntil
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.toJavaLocalDateTime
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.io.PrintStream
import java.time.format.DateTimeFormatter
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPOutputStream
import kotlin.time.Duration.Companion.minutes


val START_TIME: LocalDateTime = currentLocalDateTime()

fun main(args: Array<String>) {
    require(args.isEmpty() || args.contentEquals(arrayOf("--once"))) {
        "Usage: java -jar notificationserver-1.0.0.jar [--once]"
    }
    initLogging()
    val options = FirebaseOptions.builder()
        .setCredentials(GoogleCredentials.getApplicationDefault())
        .setProjectId("london-transport-eta")
        .build()
    val app = FirebaseApp.initializeApp(options)

    /* Enable these jobs when route notice and daily refresh pushes are ready.
    Timer().scheduleAtFixedRate(
        TimerTask {
            log("Resetting registry")
            runBlocking { resetRegistry() }
        },
        Date(
            currentLocalDateTime().toJavaLocalDateTime()
                .atZone(ZoneId.of(londonZoneId))
                .withNano(0)
                .withSecond(0)
                .withMinute(0)
                .plusHours(1)
                .toEpochSecond() * 1000
        ),
        1.hours.inWholeMilliseconds
    )

    Timer().schedule(
        TimerTask {
            runBlocking {
                log("Checking notice updates")
                val notifications = checkNoticeUpdates()
                pushAlerts(notifications)
            }
        },
        Date(
            currentLocalDateTime().toJavaLocalDateTime()
                .atZone(ZoneId.of(londonZoneId))
                .withNano(0)
                .withSecond(0)
                .plusMinutes(1)
                .toEpochSecond() * 1000
        ),
        5.minutes.inWholeMilliseconds
    )

    Timer().scheduleAtFixedRate(
        TimerTask {
            log("Pushing daily refresh")
            pushDailyRefresh()
        },
        Date(
            currentLocalDateTime().toJavaLocalDateTime()
                .atZone(ZoneId.of(londonZoneId))
                .withNano(0)
                .withSecond(0)
                .withMinute(0)
                .withHour(6)
                .toEpochSecond() * 1000
        ),
        1.days.inWholeMilliseconds
    )
    */

    if (args.isNotEmpty()) {
        try {
            pushRouteStopLive()
        } finally {
            app.delete()
        }
        return
    }

    val scheduler = Executors.newSingleThreadScheduledExecutor()
    scheduler.scheduleWithFixedDelay({
        try {
            pushRouteStopLive()
        } catch (error: FirebaseMessagingException) {
            System.err.println("RouteStopLive push failed: ${error.message}")
        }
    }, 0, 30, TimeUnit.MINUTES)
}


fun log(vararg message: Any?) {
    val time = ServerAppContext.formatDateTime(currentLocalDateTime(), true)
    val log = message.joinToString(
        prefix = "[$time] ",
        separator = ", ",
        transform = { it.toString() }
    )
    println(log)
}

fun initLogging() {
    val logFolder = File("logs").apply { mkdirs() }
    val latestFileName = "latest.log"
    val logFile = File(logFolder, latestFileName)
    val logs = PrintStream(logFile.outputStream(append = true), true, Charsets.UTF_8)
    System.setOut(System.out.asLogging(logs))
    System.setErr(System.err.asLogging(logs))
    Runtime.getRuntime().addShutdownHook(Thread {
        logs.flush()
        logs.close()
        val logFormat = DateTimeFormatter.ofPattern("yyyy'-'MM'-'dd'_'HH'-'mm'-'ss'_'zzz'.log.gz'")
        val fileName = START_TIME.toJavaLocalDateTime().atZone(ZoneId.of(londonZoneId)).format(logFormat)
        File(logFolder, fileName).outputStream().zipped().use { output ->
            logFile.inputStream().use { input -> input.copyTo(output) }
        }
        logFile.delete()
    })
}

fun File.outputStream(append: Boolean): OutputStream = FileOutputStream(this, append)
fun OutputStream.zipped(): OutputStream = GZIPOutputStream(this)

suspend fun registry(): Registry {
    val init = !Registry.hasInstanceCreated()
    val registry = Registry.getInstance(ServerAppContext)
    var wasUpdating = false
    while (true) {
        try {
            withTimeout(1.minutes.inWholeMilliseconds) {
                awaitUntil(
                    predicate = { !registry.state.value.isProcessing },
                    onPollFailed = {
                        if (registry.state.value == Registry.State.UPDATING) {
                            wasUpdating = true
                            log("Updating... ${(registry.updatePercentageState.value * 100F).toString(2)}%")
                        }
                    }
                )
            }
            break
        } catch (e: Throwable) {
            e.printStackTrace()
            resetRegistry()
        }
    }
    if (init) {
        registry.setLanguage("en", ServerAppContext)
    }
    if (wasUpdating) {
        log("Done!")
    }
    return registry
}

suspend fun resetRegistry(): Registry {
    Registry.clearInstance()
    log("Reset registry")
    return registry()
}

fun pushRouteStopLive() {
    val message = Message.builder()
        .putData("action", "RouteStopLive")
        .setTopic("RouteStopLive")
        .setApnsConfig(
            ApnsConfig.builder()
                .putHeader("apns-push-type", "background")
                .putHeader("apns-priority", "5")
                .putHeader("apns-collapse-id", "RouteStopLive")
                .putHeader("apns-expiration", Instant.now().plusSeconds(120).epochSecond.toString())
                .setAps(
                    Aps.builder()
                        .setContentAvailable(true)
                        .build()
                )
                .build()
        )
        .build()

    val response = FirebaseMessaging.getInstance().send(message)
    log("Successfully pushed route stop live: $response")
}

/* Route notices and daily catalogue refresh pushes are disabled.
fun pushAlerts(notifications: List<AlertNotification>) {
    val messages = notifications.map {
        Message.builder()
            .putData("action", "Alert")
            .putData("data", JsonIgnoreUnknownKeys.encodeToString(it))
            .setTopic("Alert")
            .setAndroidConfig(
                AndroidConfig.builder()
                    .setPriority(AndroidConfig.Priority.HIGH)
                    .build()
            )
            .setApnsConfig(
                ApnsConfig.builder()
                    .setAps(
                        Aps.builder()
                            .setContentAvailable(true)
                            .build()
                    )
                    .build()
            )
            .build()
    }
    log("There are ${messages.size} alert messages")

    if (messages.isNotEmpty()) {
        val response = FirebaseMessaging.getInstance().sendEach(messages)
        log("Successfully sent message: $response")
    }
}

fun pushDailyRefresh() {
    val message = Message.builder()
        .putData("action", "Refresh")
        .setTopic("Refresh")
        .setAndroidConfig(
            AndroidConfig.builder()
                .setPriority(AndroidConfig.Priority.HIGH)
                .build()
        )
        .setApnsConfig(
            ApnsConfig.builder()
                .setAps(
                    Aps.builder()
                        .setContentAvailable(true)
                        .build()
                )
                .build()
        )
        .build()

    val response = FirebaseMessaging.getInstance().send(message)
    log("Successfully push daily refresh: $response")
}
*/
