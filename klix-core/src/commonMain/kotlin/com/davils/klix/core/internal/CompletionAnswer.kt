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
import com.davils.klix.core.Suggested
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText

private const val NOTHING: String = "none"
private const val MAX_DESCRIPTION_LENGTH: Int = 80

internal class CompletionAnswer(
    private val candidates: List<CompletionCandidate> = emptyList(),
    private val suggested: Suggested? = null,
) {
    fun text(typed: String): String {
        val name = suggested?.name ?: NOTHING
        val directive = name.lowercase()
        val fitting = candidates.filter { candidate ->
            candidate.text.startsWith(typed) && SafeText.text(candidate.text) == candidate.text
        }
        val lines = fitting.take(Limits.MAX_SUGGESTIONS).map { candidate -> lineOf(candidate) }
        return (listOf(directive) + lines).joinToString(separator = "\n", postfix = "\n")
    }

    private fun lineOf(candidate: CompletionCandidate): String {
        val description = SafeText.text(candidate.description, maxLength = MAX_DESCRIPTION_LENGTH)
        return candidate.text + "\t$description".takeIf { description.isNotEmpty() }.orEmpty()
    }
}
