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

private const val PIECE_LENGTH: Int = 64

internal fun declared(text: String): String = SafeText.text(text, maxLength = KoreLimits.MAX_MESSAGE_LENGTH)

internal fun whole(text: String): String {
    val pieces = codePointStarts(text).chunked(PIECE_LENGTH)
    val ends = pieces.drop(1).map { starts -> starts.first() } + text.length
    val shown = pieces.zip(ends) { starts, end ->
        declared(text.substring(startIndex = starts.first(), endIndex = end))
    }
    return shown.joinToString(separator = "")
}

internal fun linesOf(text: String): String {
    val lines = text.trimEnd('\n').lines()
    return lines.joinToString(separator = "\n") { line -> whole(line) }
}
