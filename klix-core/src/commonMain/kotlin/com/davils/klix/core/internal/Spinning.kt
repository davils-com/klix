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

import com.davils.klix.core.Style
import com.davils.klix.core.Terminal
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

internal val SPINNER_FRAMES: List<String> = listOf("⠋", "⠙", "⠹", "⠸", "⠼", "⠴", "⠦", "⠧", "⠇", "⠏")

internal val SPINNER_INTERVAL: Duration = 80.milliseconds

internal suspend fun <T> spinning(terminal: Terminal, label: String, interval: Duration, block: suspend () -> T): T {
    var index = 0
    val line = {
        val frame = painted(text = SPINNER_FRAMES[index], styles = listOf(Style.CYAN), isEnabled = terminal.hasStyles)
        index = (index + 1) % SPINNER_FRAMES.size
        "$frame ${shownLabel(label)}"
    }
    return animated(terminal = terminal, label = label, interval = interval, line = line, block = block)
}
