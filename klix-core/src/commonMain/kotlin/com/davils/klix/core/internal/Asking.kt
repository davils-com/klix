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

import com.davils.klix.core.CommandExitCodes
import com.davils.klix.core.Message
import com.davils.klix.core.Terminal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

private const val LINE_START: String = "\r"
private const val ERASE_BELOW: String = "\u001B[J"
private const val LINE_BREAK: String = "\n"

internal suspend fun <T> asked(terminal: Terminal, prompt: Prompt<T>, wording: Wording = Wording()): T {
    if (!prompt.isCursorShown) terminal.write(HIDE_CURSOR)
    val answer = try {
        terminal.readingInput { input -> answerOf(terminal, prompt, input) }
    } finally {
        terminal.write(LINE_BREAK + SHOW_CURSOR)
    }
    val cancelled = CommandFailure(reason = wording.text(Message.CANCELLED), exitCode = CommandExitCodes.CANCELLED)
    val answered = answer ?: throw cancelled
    return answered.value
}

private suspend fun <T> answerOf(terminal: Terminal, prompt: Prompt<T>, input: Flow<String>): PromptStep.Answered<T>? {
    var asking = prompt
    var shownLines = drawn(terminal, shownBefore = emptyList(), frame = prompt::frame)
    val steps = keysOf(input).map { key -> asking.pressed(key) }
    val ended = steps.first { step ->
        val next = (step as? PromptStep.Asking<T>)?.prompt
        next?.let { shown ->
            asking = shown
            shownLines = drawn(terminal, shownBefore = shownLines, frame = shown::frame)
        }
        next == null
    }
    val answer = ended as? PromptStep.Answered<T>
    drawn(terminal, shownBefore = shownLines) { _, _ -> listOf(asking.summary(answer?.value)) }
    return answer
}

private fun keysOf(input: Flow<String>): Flow<Key> = flow {
    val decoder = KeyDecoder()
    input.collect { chunk -> decoder.decoded(chunk).forEach { key -> emit(key) } }
    emit(Key.END_OF_INPUT)
}

private fun drawn(
    terminal: Terminal,
    shownBefore: List<String>,
    frame: (rows: Int, columns: Int) -> List<List<Span>>,
): List<String> {
    val rows = terminal.rows
    val columns = terminal.columns
    val hasStyles = terminal.hasStyles
    val lines = frame(rows, columns).take((rows - 1).coerceAtLeast(1))
    val shown = lines.map { spans -> rendered(spans, columns = columns, hasStyles = hasStyles) }
    if (shown == shownBefore) return shownBefore
    terminal.write(cursorUp(shownBefore.size) + LINE_START + ERASE_BELOW + shown.joinToString(separator = LINE_BREAK))
    return shown
}

private fun cursorUp(drawnLines: Int): String = "\u001B[${drawnLines - 1}A".takeIf { drawnLines > 1 }.orEmpty()
