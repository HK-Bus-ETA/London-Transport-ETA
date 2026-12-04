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

import com.loohp.londontransporteta.common.utils.BigSize
import com.loohp.londontransporteta.common.utils.BoldStyle
import com.loohp.londontransporteta.common.utils.Immutable
import com.loohp.londontransporteta.common.utils.buildFormattedString
import kotlinx.serialization.Serializable


enum class RouteNoticeImportance {
    IMPORTANT, NORMAL, NOT_IMPORTANT
}

@Serializable
@Immutable
sealed interface RouteNotice: Comparable<RouteNotice> {
    companion object {
        private val routeNoticeComparator = compareBy<RouteNotice> { it.importance }
            .thenBy { it.co?.ordinal?: Int.MAX_VALUE }
            .thenBy { it.sort }
    }

    val title: LocalizedText
    val co: Operator?
    val importance: RouteNoticeImportance
    val sort: Int
    
    override fun compareTo(other: RouteNotice): Int = routeNoticeComparator.compare(this, other)
}

@Serializable
@Immutable
class RouteNoticeExternal(
    override val title: LocalizedText,
    override val co: Operator?,
    override val importance: RouteNoticeImportance,
    val url: LocalizedText,
    override val sort: Int = Int.MAX_VALUE
): RouteNotice {
    val isPdf: Boolean = url.en.endsWith(".pdf") && url.en.endsWith(".pdf")
}

@Serializable
@Immutable
class RouteNoticeText(
    override val title: LocalizedText,
    override val co: Operator?,
    override val importance: RouteNoticeImportance,
    override val sort: Int = Int.MAX_VALUE,
    val isRealTitle: Boolean,
    val content: LocalizedText
): RouteNotice {
    val display: LocalizedFormattedText by lazy {
        buildFormattedString(extractUrls = true) {
            if (isRealTitle) {
                append(title.en, BigSize, BoldStyle)
                appendLineBreak(2)
            }
            append(content.en)
        }.asLocalizedText()
    }
}
