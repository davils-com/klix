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

internal class CommandLineReading(root: CommandSpec, argv: List<String>) {
    private val state: ReadingState = ReadingState(root, argv)
    private val options: OptionReading = OptionReading(state)
    private val words: WordReading = WordReading(state)

    fun read(): CommandLine {
        readAll()
        words.assign()
        val isUsage = state.isEmpty && state.current.traits.isHelpingWhenEmpty && state.request == Request.RUN
        return CommandLine(
            path = state.path.toList(),
            chained = state.chained.toList(),
            given = state.given,
            request = Request.USAGE.takeIf { isUsage } ?: state.request,
            problems = state.problems.toList(),
            information = state.information,
            shell = state.shell,
        )
    }

    fun position(): CompletionPosition? {
        readAll()
        val isOver = state.isStopped || state.request != Request.RUN
        val position = CompletionPosition(
            command = state.current,
            commands = state.chaining ?: state.current,
            given = state.given,
            option = state.pendingOption,
            argument = words.nextArgument(),
            isAfterDashes = state.isAfterDashes,
        )
        return position.takeUnless { isOver }
    }

    private fun readAll() {
        while (state.isReading) state.cursor.next()?.let(::readToken)
    }

    private fun readToken(token: String) {
        val isOption = token.length > 1 && token.startsWith(SHORT_PREFIX)
        state.advance()
        when {
            state.isAfterDashes -> words.readArgument(token)
            token == DOUBLE_DASH -> state.isAfterDashes = true
            isOption && options.isPassedOn(token) -> words.readArgument(token)
            token.startsWith(LONG_PREFIX) -> options.readLong(token)
            isOption -> options.readShort(token)
            !isOption -> words.readWord(token)
        }
    }
}
