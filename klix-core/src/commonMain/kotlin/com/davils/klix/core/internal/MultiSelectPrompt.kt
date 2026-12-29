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

private const val TOGGLE: String = " "
private const val CHOSEN_MARK: String = "◉"
private const val NOT_CHOSEN_MARK: String = "◯"
private const val LABEL_SEPARATOR: String = ", "

internal class MultiSelectPrompt(
    private val question: String,
    private val choices: List<String>,
    private val cursor: Int = 0,
    private val chosen: Set<Int>,
    private val wording: Wording = Wording(),
) : Prompt<List<Int>> {
    init {
        requireSelectable(choices = choices, cursor = cursor)
        val unknown = chosen - choices.indices
        require(unknown.isEmpty()) { "A chosen index must be one of the choices" }
    }

    override val isCursorShown: Boolean = false

    override fun pressed(key: Key): PromptStep<List<Int>> = when (key.kind) {
        KeyKind.UP, KeyKind.DOWN -> PromptStep.Asking(movedBy(key))
        KeyKind.TEXT -> PromptStep.Asking(toggledBy(key.text))
        KeyKind.ENTER -> PromptStep.Answered(chosen.sorted())
        KeyKind.BACKSPACE -> PromptStep.Asking(this)
        KeyKind.INTERRUPT, KeyKind.END_OF_INPUT -> PromptStep.Cancelled
    }

    override fun frame(rows: Int, columns: Int): List<List<Span>> {
        val size = pageSize(rows)
        val hint = Span(text = "  ${wording.text(Message.MULTI_SELECT_HINT)}", styles = listOf(Style.DIM))
        val hints = listOf(hint) + positionHints(cursor, count = choices.size, size = size)
        val lines = pageOf(cursor, count = choices.size, size = size).map { index -> choiceLine(index) }
        return listOf(questionLine(question, hints)) + lines
    }

    override fun summary(answer: List<Int>?): List<Span> =
        summaryLine(question, answer = answer?.let { indices -> summarised(indices) })

    private fun choiceLine(index: Int): List<Span> {
        val label = Span(text = " " + choices[index], styles = labelStylesOf(index))
        return listOf(cursorMark(index, cursor), chosenMark(index), label)
    }

    private fun labelStylesOf(index: Int): List<Style> {
        if (index == cursor) return listOf(Style.CYAN)
        return emptyList()
    }

    private fun chosenMark(index: Int): Span {
        if (index in chosen) return Span(text = CHOSEN_MARK, styles = listOf(Style.GREEN))
        return Span(text = NOT_CHOSEN_MARK)
    }

    private fun summarised(indices: List<Int>): Span {
        if (indices.isEmpty()) return Span(text = wording.text(Message.NOTHING_CHOSEN), styles = listOf(Style.DIM))
        return answerSpan(indices.joinToString(separator = LABEL_SEPARATOR) { index -> choices[index] })
    }

    private fun movedBy(key: Key): MultiSelectPrompt =
        changed(cursor = moved(cursor, key = key, count = choices.size), chosen = chosen)

    private fun toggledBy(text: String): MultiSelectPrompt {
        if (text != TOGGLE) return this
        return changed(cursor = cursor, chosen = toggled())
    }

    private fun toggled(): Set<Int> {
        if (cursor in chosen) return chosen - cursor
        return chosen + cursor
    }

    private fun changed(cursor: Int, chosen: Set<Int>): MultiSelectPrompt = MultiSelectPrompt(
        question = question,
        choices = choices,
        cursor = cursor,
        chosen = chosen,
        wording = wording,
    )
}
