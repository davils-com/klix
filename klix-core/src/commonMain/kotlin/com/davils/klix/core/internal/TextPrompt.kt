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

import com.davils.klix.core.Limits
import com.davils.klix.core.Message
import com.davils.klix.core.Style
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText

private const val INPUT_MARK: String = "› "
private const val HINT_INDENT: String = "  "
private const val CUT_MARK: String = "…"

internal class TextPrompt(
    private val question: String,
    private val isHidden: Boolean,
    private val default: String?,
    private val input: String = "",
    private val problem: String? = null,
    private val wording: Wording = Wording(),
    private val check: (String) -> String?,
) : Prompt<String> {
    override val isCursorShown: Boolean = true

    override fun pressed(key: Key): PromptStep<String> = when (key.kind) {
        KeyKind.TEXT -> PromptStep.Asking(edited((input + key.text).take(Limits.MAX_ARGUMENT_LENGTH)))
        KeyKind.BACKSPACE -> PromptStep.Asking(edited(withoutLastCodePoint(input)))
        KeyKind.ENTER -> submitted()
        KeyKind.UP, KeyKind.DOWN -> PromptStep.Asking(this)
        KeyKind.INTERRUPT, KeyKind.END_OF_INPUT -> PromptStep.Cancelled
    }

    override fun frame(rows: Int, columns: Int): List<List<Span>> =
        listOf(questionLine(question, hints()), inputLine(width = (columns - 1).coerceAtLeast(1)))

    override fun summary(answer: String?): List<Span> =
        summaryLine(question, answer = answer?.let { text -> answerSpan(shownAnswer(text)) })

    private fun hints(): List<Span> {
        val problemHint = problem?.let { text -> Span(text = HINT_INDENT + text, styles = listOf(Style.RED)) }
        return listOfNotNull(problemHint ?: quietHint())
    }

    private fun quietHint(): Span? {
        if (isHidden) return Span(text = HINT_INDENT + wording.text(Message.TYPING_HIDDEN), styles = listOf(Style.DIM))
        val shownDefault = default?.takeIf { input.isEmpty() }
        return shownDefault?.let { text ->
            val hint = wording.text(Message.PROMPT_DEFAULT, "value" to text)
            Span(text = HINT_INDENT + hint, styles = listOf(Style.DIM))
        }
    }

    private fun inputLine(width: Int): List<Span> {
        val mark = Span(text = INPUT_MARK, styles = listOf(Style.DIM))
        if (isHidden) return listOf(mark)
        return listOf(mark) + shownInput(width - INPUT_MARK.length)
    }

    private fun shownInput(width: Int): List<Span> {
        if (shownWidth(input) <= width) return listOf(Span(text = input))
        val tail = fittingTail(input, width = width - CUT_MARK.length)
        return listOf(Span(text = CUT_MARK, styles = listOf(Style.DIM)), Span(text = tail))
    }

    private fun shownAnswer(answer: String): String = SafeText.REDACTED.takeIf { isHidden } ?: answer

    private fun submitted(): PromptStep<String> {
        val found = check(input) ?: return PromptStep.Answered(input.ifEmpty { default.orEmpty() })
        return PromptStep.Asking(changed(input = input, problem = found))
    }

    private fun edited(input: String): TextPrompt = changed(input = input, problem = null)

    private fun changed(input: String, problem: String?): TextPrompt = TextPrompt(
        question = question,
        isHidden = isHidden,
        default = default,
        input = input,
        problem = problem,
        wording = wording,
        check = check,
    )
}

private fun withoutLastCodePoint(text: String): String {
    val lastStart = codePointStarts(text).lastOrNull() ?: 0
    return text.substring(startIndex = 0, endIndex = lastStart)
}
