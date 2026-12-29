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

private const val YES_HINT: String = " (Y/n)"
private const val NO_HINT: String = " (y/N)"

private val answers: Map<String, Boolean> = mapOf("y" to true, "Y" to true, "n" to false, "N" to false)

internal class ConfirmPrompt(
    private val question: String,
    default: Boolean,
    private val wording: Wording = Wording(),
) : Prompt<Boolean> {
    private val isYesByDefault: Boolean = default

    override val isCursorShown: Boolean = false

    override fun pressed(key: Key): PromptStep<Boolean> = when (key.kind) {
        KeyKind.TEXT -> answered(key.text)
        KeyKind.ENTER -> PromptStep.Answered(isYesByDefault)
        KeyKind.UP, KeyKind.DOWN, KeyKind.BACKSPACE -> PromptStep.Asking(this)
        KeyKind.INTERRUPT, KeyKind.END_OF_INPUT -> PromptStep.Cancelled
    }

    override fun frame(rows: Int, columns: Int): List<List<Span>> {
        val hint = Span(text = hintOf(isYesByDefault), styles = listOf(Style.DIM))
        return listOf(questionLine(question, hints = listOf(hint)))
    }

    override fun summary(answer: Boolean?): List<Span> =
        summaryLine(question, answer = answer?.let { value -> answerSpan(wording.text(wordOf(value))) })

    private fun answered(text: String): PromptStep<Boolean> {
        val isYes = answers[text] ?: return PromptStep.Asking(this)
        return PromptStep.Answered(isYes)
    }
}

private fun hintOf(isYesByDefault: Boolean): String {
    if (isYesByDefault) return YES_HINT
    return NO_HINT
}

private fun wordOf(isYes: Boolean): Message {
    if (isYes) return Message.YES
    return Message.NO
}
