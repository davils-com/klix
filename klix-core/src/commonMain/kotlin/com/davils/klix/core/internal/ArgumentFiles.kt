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

import com.davils.klix.core.Limits
import com.davils.klix.core.Message
import com.davils.kore.core.failure.attempted

private const val MARK: String = "@"
private const val DOUBLE_DASH: String = "--"

internal class ArgumentFiles(private val settings: TreeSettings) {
    private val arguments: MutableList<String> = mutableListOf()
    private var remaining: Int = Limits.MAX_ARGUMENT_FILE_LENGTH
    private var isAfterDashes: Boolean = false

    suspend fun expanded(argv: List<String>, refused: List<String>): Expansion {
        val isPlain = settings.argumentFileReader == null || refused.isNotEmpty()
        if (isPlain) return Expansion(arguments = argv, problems = refused)
        val problem = argv.firstNotNullOfOrNull { token -> read(token) }
        return Expansion(arguments = arguments.toList(), problems = listOfNotNull(problem))
    }

    private suspend fun read(token: String): String? {
        val isMarked = token.startsWith(MARK) && token != MARK && !isAfterDashes
        val name = token.removePrefix(MARK)
        val isFile = isMarked && !name.startsWith(MARK)
        if (isFile) return readFile(name)
        isAfterDashes = isAfterDashes || token == DOUBLE_DASH
        arguments += name.takeIf { isMarked } ?: token
        return null
    }

    private suspend fun readFile(name: String): String? {
        val text = attempted { settings.argumentFileReader?.read(name, remaining) }.getOrNull()
        val words = text?.takeIf { it.length <= remaining }?.let(::argumentsIn)
        remaining -= text.orEmpty().length
        words?.let(::add)
        val message = listOfNotNull(
            Message.ARGUMENT_FILE_FAILED.takeIf { text == null },
            Message.ARGUMENT_FILE_TOO_LARGE.takeIf { remaining < 0 },
            Message.ARGUMENT_FILE_UNFINISHED.takeIf { words == null },
        ).firstOrNull()
        val limit = "limit" to Limits.MAX_ARGUMENT_FILE_LENGTH
        return message?.let { found -> settings.wording.text(found, "file" to shown(name), limit) }
    }

    private fun add(words: List<String>) {
        isAfterDashes = isAfterDashes || DOUBLE_DASH in words
        arguments += words
    }
}
