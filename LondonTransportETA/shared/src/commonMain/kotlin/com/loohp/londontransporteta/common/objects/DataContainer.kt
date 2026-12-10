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
package com.loohp.londontransporteta.common.objects

import com.loohp.londontransporteta.common.appcontext.ReduceDataOmitted
import com.loohp.londontransporteta.common.utils.Immutable
import com.loohp.londontransporteta.common.utils.currentTimeMillis
import kotlinx.serialization.Serializable


@Serializable
@Immutable
data class DataContainer(
    val dataSheet: DataSheet,
    val routeRemarks: Map<Operator, Map<String, LocalizedText>> = emptyMap(),
    @ReduceDataOmitted val splashEntries: List<SplashEntry>? = null,
    val updatedTime: Long = currentTimeMillis(),
    val catalogueVersion: String? = null,
    val railStationInfo: Map<String, RailStationInfo> = emptyMap(),
    val busFlatFare: String? = null,
    val railSameTrackPlatforms: Map<String, List<Set<String>>> = emptyMap()
)
