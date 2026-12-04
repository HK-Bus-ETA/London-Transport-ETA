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

import kotlinx.serialization.Serializable

@Serializable
data class RailStationInfo(
    val fareZones: List<String> = emptyList(),
    val facilities: List<String> = emptyList(),
    val platforms: Map<String, List<RailPlatformAccess>> = emptyMap(),
    val toilets: List<RailStationToilet>? = null
)

@Serializable
data class RailPlatformAccess(
    val platform: String,
    val towards: String? = null,
    val fromStreet: Boolean? = null,
    val toStreet: Boolean? = null,
    val boarding: String? = null,
    val boardingLocation: String? = null,
    val entrance: String? = null
) {
    val isStepFreeBetweenStreetAndTrain: Boolean
        get() = fromStreet == true && toStreet == true && (boarding == "level" || boarding == "step-free")
}

@Serializable
data class RailStationToilet(
    val type: String,
    val location: String,
    val accessible: Boolean = false,
    val babyChanging: Boolean = false,
    val insideGates: Boolean? = null
)
