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
@file:OptIn(DavilsInternal::class)

package com.davils.klix.core.internal

import com.davils.klix.core.Terminal
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration

private const val CLEAR_TO_END: String = "\u001B[K"

internal fun shownLabel(label: String): String = SafeText.text(value = label)

internal suspend fun <T> animated(
    terminal: Terminal,
    label: String,
    interval: Duration,
    line: () -> String,
    block: suspend () -> T,
): T {
    if (!terminal.isInteractive || !terminal.hasCursorControl) {
        terminal.writeError("${shownLabel(label)}\n")
        return block()
    }
    return coroutineScope {
        val animation = launch(start = CoroutineStart.UNDISPATCHED) { animate(terminal, interval, line) }
        try {
            block()
        } finally {
            withContext(NonCancellable) { animation.cancelAndJoin() }
            terminal.writeError(CLEAR_LINE + SHOW_CURSOR)
        }
    }
}

private suspend fun animate(terminal: Terminal, interval: Duration, line: () -> String) {
    terminal.writeError(HIDE_CURSOR)
    while (true) {
        terminal.writeError("\r${line()}$CLEAR_TO_END")
        delay(interval)
    }
}
