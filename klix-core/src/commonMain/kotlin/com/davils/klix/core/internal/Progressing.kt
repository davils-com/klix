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

import com.davils.klix.core.ProgressScope
import com.davils.klix.core.Style
import com.davils.klix.core.Terminal
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

internal val PROGRESS_INTERVAL: Duration = 100.milliseconds

private const val DONE: String = "█"
private const val OPEN: String = "░"
private const val MOST_BAR_WIDTH: Int = 30
private const val LEAST_BAR_WIDTH: Int = 5
private const val WHOLE: Int = 100
private const val PERCENT_WIDTH: Int = 3
private const val TEXT_WIDTH: Int = 9

internal suspend fun <T> progressing(
    terminal: Terminal,
    label: String,
    total: Long,
    interval: Duration,
    block: suspend ProgressScope.() -> T,
): T {
    require(total >= 0L) { "The total of a progress must not be negative, but was $total" }
    val scope = ProgressScope(total)
    val line = { progressLine(terminal = terminal, label = label, done = scope.done, total = total) }
    return animated(terminal = terminal, label = label, interval = interval, line = line) { scope.block() }
}

private fun progressLine(terminal: Terminal, label: String, done: Long, total: Long): String {
    val share = (done.toDouble() / total).takeIf { total > 0L } ?: 1.0
    val percent = "${(share * WHOLE).toInt()}".padStart(PERCENT_WIDTH)
    val room = terminal.columns - TEXT_WIDTH - shownWidth(label)
    val width = room.coerceIn(minimumValue = LEAST_BAR_WIDTH, maximumValue = MOST_BAR_WIDTH)
    val filled = (share * width).toInt()
    val spans = listOf(
        Span(text = DONE.repeat(filled), styles = listOf(Style.CYAN)),
        Span(text = OPEN.repeat(width - filled), styles = listOf(Style.DIM)),
        Span(text = " $percent % $label"),
    )
    return rendered(spans, columns = terminal.columns, hasStyles = terminal.hasStyles)
}
