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

import com.davils.klix.core.ArgumentFileReader
import com.davils.klix.core.Limits
import com.davils.klix.core.Message
import com.davils.kore.core.failure.attempted

private const val MARK: String = "@"

internal class ArgumentFiles(
    private val reader: ArgumentFileReader,
    private val limits: ArgumentLimits,
    private val wording: Wording,
    private var count: Int,
) {
    private var remaining: Int = Limits.MAX_ARGUMENT_FILE_LENGTH

    suspend fun expanded(token: String): FileWords {
        val name = token.removePrefix(MARK)
        val isMarked = token.startsWith(MARK) && name.isNotEmpty()
        val isFile = isMarked && !name.startsWith(MARK)
        if (isFile) return read(name)
        return FileWords(words = listOf(name.takeIf { isMarked } ?: token))
    }

    private suspend fun read(name: String): FileWords {
        val text = attempted { reader.read(name, remaining) }.getOrNull()
        val words = text?.takeIf { it.length <= remaining }?.let(::argumentsIn)
        remaining -= text.orEmpty().length
        val message = listOfNotNull(
            Message.ARGUMENT_FILE_FAILED.takeIf { text == null },
            Message.ARGUMENT_FILE_TOO_LARGE.takeIf { remaining < 0 },
            Message.ARGUMENT_FILE_UNFINISHED.takeIf { words == null },
        ).firstOrNull()
        val limit = "limit" to Limits.MAX_ARGUMENT_FILE_LENGTH
        val problem = message?.let { found -> wording.text(found, "file" to shown(name), limit) }
        return FileWords(problems = listOfNotNull(problem)).takeIf { problem != null } ?: counted(words.orEmpty())
    }

    private fun counted(words: List<String>): FileWords {
        count += words.size - 1
        return FileWords(words = words, problems = limits.problems(words, count = count))
    }
}
