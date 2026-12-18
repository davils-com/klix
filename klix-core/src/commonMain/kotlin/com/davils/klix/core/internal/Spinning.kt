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

import com.davils.klix.core.Style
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
import kotlin.time.Duration.Companion.milliseconds

internal val SPINNER_FRAMES: List<String> = listOf("⠋", "⠙", "⠹", "⠸", "⠼", "⠴", "⠦", "⠧", "⠇", "⠏")

internal val SPINNER_INTERVAL: Duration = 80.milliseconds

private const val CLEAR_TO_END: String = "\u001B[K"

internal suspend fun <T> spinning(terminal: Terminal, label: String, interval: Duration, block: suspend () -> T): T {
    val shown = SafeText.text(value = label)
    if (!terminal.isInteractive || !terminal.hasCursorControl) {
        terminal.writeError("$shown\n")
        return block()
    }
    return coroutineScope {
        val animation = launch(start = CoroutineStart.UNDISPATCHED) { animate(terminal, shown, interval) }
        try {
            block()
        } finally {
            withContext(NonCancellable) { animation.cancelAndJoin() }
            terminal.writeError(CLEAR_LINE + SHOW_CURSOR)
        }
    }
}

private suspend fun animate(terminal: Terminal, shown: String, interval: Duration) {
    terminal.writeError(HIDE_CURSOR)
    var index = 0
    while (true) {
        val frame = painted(text = SPINNER_FRAMES[index], styles = listOf(Style.CYAN), isEnabled = terminal.hasStyles)
        terminal.writeError("\r$frame $shown$CLEAR_TO_END")
        index = (index + 1) % SPINNER_FRAMES.size
        delay(interval)
    }
}
