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

private const val ASKING_MARK: String = "? "
private const val ANSWERED_MARK: String = "✔ "
private const val CANCELLED_MARK: String = "✖ "
private const val ANSWER_SEPARATOR: String = " · "

internal interface Prompt<out T> {
    val isCursorShown: Boolean

    fun pressed(key: Key): PromptStep<T>

    fun frame(rows: Int, columns: Int): List<List<Span>>

    fun summary(answer: @UnsafeVariance T?): List<Span>
}

internal fun questionLine(question: String, hints: List<Span>): List<Span> =
    listOf(Span(text = ASKING_MARK, styles = listOf(Style.CYAN)), Span(text = question, styles = listOf(Style.BOLD))) +
        hints

internal fun summaryLine(question: String, answer: Span?): List<Span> {
    val asked = Span(text = question, styles = listOf(Style.BOLD))
    if (answer == null) return listOf(Span(text = CANCELLED_MARK, styles = listOf(Style.RED)), asked)
    val separator = Span(text = ANSWER_SEPARATOR, styles = listOf(Style.DIM))
    return listOf(Span(text = ANSWERED_MARK, styles = listOf(Style.GREEN)), asked, separator, answer)
}

internal fun answerSpan(text: String): Span = Span(text = text, styles = listOf(Style.CYAN))
