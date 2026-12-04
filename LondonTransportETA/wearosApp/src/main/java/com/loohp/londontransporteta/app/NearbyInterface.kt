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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import com.loohp.londontransporteta.common.appcontext.AppActiveContext
import com.loohp.londontransporteta.common.appcontext.AppIntent
import com.loohp.londontransporteta.common.appcontext.AppScreen
import com.loohp.londontransporteta.common.objects.Operator
import com.loohp.londontransporteta.common.objects.RecentSortMode
import com.loohp.londontransporteta.common.objects.RouteListType
import com.loohp.londontransporteta.common.objects.Stop
import com.loohp.londontransporteta.common.shared.Registry
import com.loohp.londontransporteta.common.shared.Shared
import com.loohp.londontransporteta.common.utils.LocationResult
import com.loohp.londontransporteta.common.utils.formatDecimalSeparator
import com.loohp.londontransporteta.common.utils.toJsonArray
import com.loohp.londontransporteta.shared.WearOSShared
import com.loohp.londontransporteta.theme.LondonTransportETATheme
import com.loohp.londontransporteta.utils.clamp
import com.loohp.londontransporteta.utils.getGPSLocation
import com.loohp.londontransporteta.utils.scaledSize
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.ImmutableSet
import kotlin.math.roundToInt


@Composable
fun NearbyPage(location: LocationResult?, exclude: ImmutableMap<Operator, Set<String>>, interchangeSearch: Boolean, instance: AppActiveContext) {
    LondonTransportETATheme {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colors.background),
            verticalArrangement = Arrangement.Top
        ) {
            WearOSShared.MainTime()
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp, 0.dp),
            verticalArrangement = Arrangement.Center
        ) {
            MainElement(location, exclude, interchangeSearch, instance)
        }
    }
}

@Composable
fun WaitingText(usingGps: Boolean, instance: AppActiveContext) {
    Text(
        modifier = Modifier.fillMaxWidth(),
        textAlign = TextAlign.Center,
        color = MaterialTheme.colors.primary,
        fontSize = 17F.scaledSize(instance).sp.clamp(max = 20F.scaledSize(instance).dp),
        text = if (usingGps) {
            "Locating..."
        } else {
            "Searching Nearby..."
        }
    )
}

@Composable
fun FailedText(instance: AppActiveContext) {
    Text(
        modifier = Modifier
            .fillMaxWidth(),
        textAlign = TextAlign.Center,
        color = MaterialTheme.colors.primary,
        fontSize = 17F.scaledSize(instance).sp,
        text = "Unable to read your location"
    )
    Spacer(modifier = Modifier.size(7.scaledSize(instance).dp))
    Text(
        modifier = Modifier
            .fillMaxWidth(),
        textAlign = TextAlign.Center,
        color = MaterialTheme.colors.primary,
        fontSize = 14F.scaledSize(instance).sp,
        text = "Please check whether your GPS is enabled"
    )
}

@Composable
fun NoNearbyText(closestStop: Stop, distance: Double, instance: AppActiveContext) {
    Text(
        modifier = Modifier
            .fillMaxWidth(),
        textAlign = TextAlign.Center,
        color = MaterialTheme.colors.primary,
        fontSize = 17F.scaledSize(instance).sp,
        text = "There are no nearby bus stops"
    )
    Spacer(modifier = Modifier.size(7.scaledSize(instance).dp))
    Text(
        modifier = Modifier
            .fillMaxWidth(),
        textAlign = TextAlign.Center,
        color = MaterialTheme.colors.primary,
        fontSize = 12.5F.scaledSize(instance).sp,
        text = "Nearest Stop: ${closestStop.name.en} (${(distance * 1000).roundToInt().formatDecimalSeparator()}m)"
    )
}

@Composable
fun MainElement(location: LocationResult?, exclude: ImmutableMap<Operator, Set<String>>, interchangeSearch: Boolean, instance: AppActiveContext) {
    var state by remember { mutableStateOf(false) }
    var result: Registry.NearbyRoutesResult? by remember { mutableStateOf(null) }

    LaunchedEffect (Unit) {
        val locationResult = location?: getGPSLocation(instance).await()
        if (locationResult?.isSuccess == true) {
            val loc = locationResult.location!!
            result = Registry.getInstance(instance).getNearbyRoutes(loc, exclude, interchangeSearch)
        }
        state = true
    }

    EvaluatedElement(state, result, location == null, instance)
}

@Composable
fun EvaluatedElement(state: Boolean, result: Registry.NearbyRoutesResult?, usingGps: Boolean, instance: AppActiveContext) {
    if (state) {
        if (result == null) {
            FailedText(instance)
        } else {
            val list = result.result
            if (list.isEmpty()) {
                NoNearbyText(result.closestStop, result.closestDistance, instance)
            } else {
                val intent = AppIntent(instance, AppScreen.LIST_ROUTES)
                intent.putExtra("result", list.asSequence().map { it.strip(); it.serialize() }.toJsonArray().toString())
                intent.putExtra("showEta", true)
                intent.putExtra("recentSort", RecentSortMode.CHOICE.ordinal)
                intent.putExtra("proximitySortOrigin", doubleArrayOf(result.origin.lat, result.origin.lng))
                intent.putExtra("listType", RouteListType.NEARBY.name)
                instance.startActivity(intent)
                instance.finish()
            }
        }
    } else {
        WaitingText(usingGps, instance)
    }
}