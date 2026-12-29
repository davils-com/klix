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

import com.davils.klix.core.Message
import com.davils.klix.core.Style

internal const val PAGE_SIZE: Int = 7

private const val CURSOR_MARK: String = "❯ "
private const val NO_CURSOR_MARK: String = "  "
private const val QUESTION_ROWS: Int = 2

internal class SelectPrompt(
    private val question: String,
    private val choices: List<String>,
    private val cursor: Int,
    private val wording: Wording = Wording(),
) : Prompt<Int> {
    init {
        requireSelectable(choices = choices, cursor = cursor)
    }

    override val isCursorShown: Boolean = false

    override fun pressed(key: Key): PromptStep<Int> = when (key.kind) {
        KeyKind.UP, KeyKind.DOWN -> PromptStep.Asking(movedBy(key))
        KeyKind.ENTER -> PromptStep.Answered(cursor)
        KeyKind.TEXT, KeyKind.BACKSPACE -> PromptStep.Asking(this)
        KeyKind.INTERRUPT, KeyKind.END_OF_INPUT -> PromptStep.Cancelled
    }

    override fun frame(rows: Int, columns: Int): List<List<Span>> {
        val size = pageSize(rows)
        val hint = Span(text = "  ${wording.text(Message.SELECT_HINT)}", styles = listOf(Style.DIM))
        val hints = listOf(hint) + positionHints(cursor, count = choices.size, size = size)
        val lines = pageOf(cursor, count = choices.size, size = size).map { index -> choiceLine(index) }
        return listOf(questionLine(question, hints)) + lines
    }

    override fun summary(answer: Int?): List<Span> =
        summaryLine(question, answer = answer?.let { index -> answerSpan(choices[index]) })

    private fun movedBy(key: Key): SelectPrompt = SelectPrompt(
        question = question,
        choices = choices,
        cursor = moved(cursor, key = key, count = choices.size),
        wording = wording,
    )

    private fun choiceLine(index: Int): List<Span> {
        if (index == cursor) return listOf(Span(text = CURSOR_MARK + choices[index], styles = listOf(Style.CYAN)))
        return listOf(Span(text = NO_CURSOR_MARK + choices[index]))
    }
}

internal fun requireSelectable(choices: List<String>, cursor: Int) {
    require(choices.isNotEmpty()) { "A selection needs at least one choice" }
    require(cursor in choices.indices) { "The cursor of a selection must stand on one of its choices" }
}

internal fun moved(cursor: Int, key: Key, count: Int): Int {
    if (key.kind == KeyKind.DOWN) return (cursor + 1) % count
    return (cursor + count - 1) % count
}

internal fun pageSize(rows: Int): Int = (rows - QUESTION_ROWS).coerceIn(minimumValue = 1, maximumValue = PAGE_SIZE)

internal fun pageOf(cursor: Int, count: Int, size: Int): IntRange {
    val start = cursor / size * size
    return start until (start + size).coerceAtMost(count)
}

internal fun positionHints(cursor: Int, count: Int, size: Int): List<Span> {
    val hint = Span(text = "  ${cursor + 1}/$count", styles = listOf(Style.DIM))
    return listOfNotNull(hint.takeIf { count > size })
}

internal fun cursorMark(index: Int, cursor: Int): Span {
    if (index == cursor) return Span(text = CURSOR_MARK, styles = listOf(Style.CYAN))
    return Span(text = NO_CURSOR_MARK)
}
