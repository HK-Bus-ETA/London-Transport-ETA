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

package com.loohp.londontransporteta.utils

import com.loohp.londontransporteta.common.utils.IO
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.coroutines.CoroutineContext

expect fun <T> runBlockingIfPossible(context: CoroutineContext, block: suspend CoroutineScope.() -> T, orElse: () -> T): T

fun <T> runBlockingIfPossible(block: suspend CoroutineScope.() -> T, orElse: () -> T): T {
    return runBlockingIfPossible(Dispatchers.IO, block, orElse)
}

fun <T> runBlockingIfPossible(block: suspend CoroutineScope.() -> T): T? {
    return runBlockingIfPossible(Dispatchers.IO, block) { null }
}