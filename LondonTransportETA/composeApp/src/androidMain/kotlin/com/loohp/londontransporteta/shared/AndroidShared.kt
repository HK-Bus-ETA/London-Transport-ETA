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

package com.loohp.londontransporteta.shared

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.loohp.londontransporteta.appcontext.applicationAppContext
import com.loohp.londontransporteta.background.DailyUpdateWorker
import com.loohp.londontransporteta.background.WidgetUpdateWorker
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.common.utils.currentTimeMillis
import com.loohp.londontransporteta.common.utils.nextScheduledDataUpdateMillis
import kotlinx.coroutines.runBlocking
import java.util.concurrent.TimeUnit


object AndroidShared {

    fun setDefaultExceptionHandler() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                runBlocking { Shared.invalidateCache(applicationAppContext) }
            } finally {
                defaultHandler?.uncaughtException(thread, throwable)
                throw throwable
            }
        }
    }

    private const val DAILY_UPDATE_WORK_NAME: String = "LONDON_TRANSPORT_ETA_DAILY_UPDATE"
    private const val WIDGET_UPDATE_WORK_NAME: String = "LONDON_TRANSPORT_ETA_WIDGET_UPDATE"

    fun scheduleBackgroundUpdateService(context: Context, time: Long? = null) {
        val workManager = WorkManager.getInstance(context)
        // Remove schedules created by earlier London test builds.
        workManager.cancelUniqueWork("HK_BUS_ETA_BG_SERVICE")
        workManager.cancelUniqueWork("HK_BUS_ETA_WG_SERVICE")
        scheduleBackgroundDailyUpdateService(workManager, time)
        scheduleBackgroundWidgetUpdateService(workManager)
    }

    private fun scheduleBackgroundDailyUpdateService(workManager: WorkManager, time: Long?) {
        val updateRequest = PeriodicWorkRequestBuilder<DailyUpdateWorker>(1, TimeUnit.DAYS, 60, TimeUnit.MINUTES)
            .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED, requiresBatteryNotLow = true))
            .setInitialDelay((time?: nextScheduledDataUpdateMillis()) + 3600000 - currentTimeMillis(), TimeUnit.MILLISECONDS)
            .build()
        val existingPolicy = time?.let { ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE }?: ExistingPeriodicWorkPolicy.KEEP
        workManager.enqueueUniquePeriodicWork(DAILY_UPDATE_WORK_NAME, existingPolicy, updateRequest)
    }

    private fun scheduleBackgroundWidgetUpdateService(workManager: WorkManager) {
        val updateRequest = PeriodicWorkRequestBuilder<WidgetUpdateWorker>(5, TimeUnit.MINUTES, 1, TimeUnit.MINUTES)
            .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED, requiresBatteryNotLow = true))
            .build()
        workManager.enqueueUniquePeriodicWork(WIDGET_UPDATE_WORK_NAME, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, updateRequest)
    }

}