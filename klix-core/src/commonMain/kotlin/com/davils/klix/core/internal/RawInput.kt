/*
 * Copyright 2026 Davils
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.davils.klix.core.internal

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.yield
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

internal val INPUT_POLL: Duration = 50.milliseconds

private const val END_OF_INPUT: String = "\u0004"

internal suspend fun <T> rawInput(device: TerminalDevice, poll: Duration, block: suspend (Flow<String>) -> T): T {
    check(device.enterRawMode()) { "The terminal could not switch to raw mode" }
    try {
        return block(chunksOf(device, poll))
    } finally {
        device.leaveRawMode()
    }
}

internal fun inputChunk(bytes: ByteArray, decoder: Utf8Decoder): String? {
    if (bytes.isEmpty()) return END_OF_INPUT
    return decoder.decoded(bytes).takeIf { text -> text.isNotEmpty() }
}

private fun chunksOf(device: TerminalDevice, poll: Duration): Flow<String> = flow {
    var isEnded = false
    while (!isEnded) isEnded = emitNext(device, poll)
}

private suspend fun FlowCollector<String>.emitNext(device: TerminalDevice, poll: Duration): Boolean {
    val chunk = device.read(poll)
    if (chunk == null) {
        currentCoroutineContext().ensureActive()
        yield()
        return false
    }
    emit(chunk)
    return chunk == END_OF_INPUT
}
