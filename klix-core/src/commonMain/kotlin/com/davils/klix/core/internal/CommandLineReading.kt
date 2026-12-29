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

private const val DOUBLE_DASH: String = "--"

internal class CommandLineReading(
    root: CommandSpec,
    argv: List<String>,
    private val files: ArgumentFiles? = null,
) {
    private val state: ReadingState = ReadingState(root, argv)
    private val options: OptionReading = OptionReading(state)
    private val words: WordReading = WordReading(state)

    suspend fun read(): CommandLine {
        readAll()
        words.assign()
        val isUntouched = state.isEmpty && state.problems.isEmpty() && state.request == Request.RUN
        val isUsage = isUntouched && state.current.traits.isHelpingWhenEmpty
        return CommandLine(
            path = state.path.toList(),
            chained = state.chained.toList(),
            given = state.given,
            request = Request.USAGE.takeIf { isUsage } ?: state.request,
            problems = state.problems.toList(),
            information = state.information,
            shell = state.shell,
            isUnread = state.isUnread,
        )
    }

    suspend fun position(): CompletionPosition? {
        readAll()
        val isOver = state.isStopped || state.request != Request.RUN
        val position = CompletionPosition(
            command = state.current,
            commands = state.chaining ?: state.current,
            given = state.given,
            option = state.pendingOption,
            argument = words.nextArgument(),
            isShellNeeded = state.isShellNeeded,
            isAfterDashes = state.isAfterDashes,
        )
        return position.takeUnless { isOver }
    }

    private suspend fun readAll() {
        while (state.isReading) readNext()
    }

    private suspend fun readNext() {
        val expanding = files.takeUnless { state.isAfterDashes || state.cursor.isLiteral }
        val token = state.cursor.next().orEmpty()
        val expanded = expanding?.expanded(token) ?: FileWords(words = listOf(token))
        val isItself = expanded.words.size == 1 && expanded.words.first() == token
        if (isItself) return readToken(token)
        state.replaceWith(expanded)
    }

    private fun readToken(token: String) {
        val isOption = token.length > 1 && token.startsWith(SHORT_PREFIX)
        state.advance()
        when {
            state.isAfterDashes -> words.readArgument(token)
            token == DOUBLE_DASH -> state.isAfterDashes = true
            isOption && options.isPassedOn(token) -> words.readArgument(token, isPassedOn = true)
            token.startsWith(LONG_PREFIX) -> options.readLong(token)
            isOption -> options.readShort(token)
            !isOption -> words.readWord(token)
        }
    }
}
