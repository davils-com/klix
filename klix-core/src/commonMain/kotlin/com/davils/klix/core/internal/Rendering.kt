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

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText
import com.davils.kore.core.Limits as KoreLimits

private const val ELLIPSIS: String = "…"

internal fun rendered(spans: List<Span>, columns: Int, hasStyles: Boolean): String {
    val escaped = spans.map { span -> Span(text = escapedText(span.text), styles = span.styles) }
    val fitting = fitted(escaped, width = (columns - 1).coerceAtLeast(1))
    return fitting.joinToString(separator = "") { span ->
        painted(text = span.text, styles = span.styles, isEnabled = hasStyles)
    }
}

internal fun codePointStarts(text: String): List<Int> = text.indices.filterNot { index -> isLowHalfOfPair(text, index) }

internal fun shownWidth(text: String): Int = codePointStarts(escapedText(text)).size

internal fun fittingTail(text: String, width: Int): String {
    val starts = codePointStarts(text)
    var tail = ""
    for (start in starts.asReversed().take(width.coerceAtLeast(0))) {
        val longer = text.substring(start)
        if (shownWidth(longer) > width) break
        tail = longer
    }
    return tail
}

private fun escapedText(text: String): String = SafeText.text(text, maxLength = KoreLimits.MAX_MESSAGE_LENGTH)

private fun fitted(spans: List<Span>, width: Int): List<Span> {
    val lengths = spans.map { span -> codePointStarts(span.text).size }
    if (lengths.sum() <= width) return spans
    val starts = lengths.runningFold(initial = 0) { start, length -> start + length }
    val kept = spans.mapIndexed { index, span ->
        Span(text = prefixOf(span.text, codePoints = width - 1 - starts[index]), styles = span.styles)
    }
    return kept.filter { span -> span.text.isNotEmpty() } + Span(text = ELLIPSIS)
}

private fun prefixOf(text: String, codePoints: Int): String {
    val starts = codePointStarts(text)
    val count = codePoints.coerceAtLeast(0)
    if (count >= starts.size) return text
    return text.substring(startIndex = 0, endIndex = starts[count])
}

private fun isLowHalfOfPair(text: String, index: Int): Boolean =
    index > 0 && text[index].isLowSurrogate() && text[index - 1].isHighSurrogate()
