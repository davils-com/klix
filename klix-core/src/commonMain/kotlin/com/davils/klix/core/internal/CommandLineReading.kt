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

private const val DOUBLE_DASH: String = "--"
private const val EQUALS: Char = '='
private const val FLAG_GIVEN: String = ""

internal class CommandLineReading(root: CommandSpec, private val argv: List<String>) {
    private val path: MutableList<CommandSpec> = mutableListOf(root)
    private val raw: MutableMap<ValueSpec<*, *>, MutableList<String>> = linkedMapOf()
    private val problems: MutableList<String> = mutableListOf()
    private var index: Int = 0
    private var positional: Int = 0
    private var isAfterDashes: Boolean = false
    private var isStopped: Boolean = false
    private var request: Request = Request.RUN
    private var unknownOptionIndex: Int = Int.MIN_VALUE
    private var unknownOptionName: String = ""

    private val current: CommandSpec get() = path.last()

    fun read(): CommandLine {
        while (index < argv.size && request == Request.RUN && !isStopped) {
            val token = argv[index]
            index += 1
            readToken(token)
        }
        return CommandLine(path = path.toList(), raw = raw.toMap(), request = request, problems = problems.toList())
    }

    private fun readToken(token: String) {
        val isShortOption = token.length > 1 && token.startsWith(SHORT_PREFIX) && !token.startsWith(LONG_PREFIX)
        val isWord = !token.startsWith(SHORT_PREFIX) || token == SHORT_PREFIX
        when {
            isAfterDashes -> readArgument(token)
            token == DOUBLE_DASH -> isAfterDashes = true
            token == HELP_LONG || token == HELP_SHORT -> request = Request.HELP
            token == VERSION_LONG && isVersionAvailable() -> request = Request.VERSION
            token.startsWith(LONG_PREFIX) -> readLong(token)
            isShortOption -> readOption(name = token, attached = null)
            isWord -> readWord(token)
        }
    }

    private fun isVersionAvailable(): Boolean = path.size == 1 && current.version != null

    private fun readLong(token: String) {
        val name = token.substringBefore(EQUALS)
        val attached = token.takeIf { EQUALS in token }?.substringAfter(EQUALS)
        readOption(name = name, attached = attached)
    }

    private fun readOption(name: String, attached: String?) {
        val option = current.values.firstOrNull { value -> !value.kind.isArgument && name in value.names }
            ?: return unknownOption(name, attached)
        if (option.kind == ValueKind.FLAG) return readFlag(option, attached)
        readValue(option, attached)
    }

    private fun unknownOption(name: String, attached: String?) {
        if (attached == null) {
            unknownOptionIndex = index - 1
            unknownOptionName = name
        }
        problems += withSuggestion(
            message = "unknown option ${shown(name)}",
            token = name,
            candidates = candidatesFor(name),
        )
    }

    private fun readValue(option: ValueSpec<*, *>, attached: String?) {
        val value = attached ?: nextArgument()
        if (value == null) {
            problems += "option ${shown(option.displayName)} needs a value"
            return
        }
        record(option, value)
    }

    private fun readFlag(flag: ValueSpec<*, *>, attached: String?) {
        if (attached != null) {
            problems += "flag ${shown(flag.displayName)} takes no value"
            return
        }
        record(flag, FLAG_GIVEN)
    }

    private fun nextArgument(): String? {
        val next = argv.getOrNull(index) ?: return null
        index += 1
        return next
    }

    private fun candidatesFor(name: String): List<String> {
        val reserved = listOfNotNull(HELP_LONG, HELP_SHORT, VERSION_LONG.takeIf { isVersionAvailable() })
        val declared = current.values.filterNot { value -> value.kind.isArgument }.flatMap { value -> value.names }
        val isLong = name.startsWith(LONG_PREFIX)
        return (declared + reserved).filter { candidate -> candidate.startsWith(LONG_PREFIX) == isLong }
    }

    private fun readWord(token: String) {
        if (current.subcommands.isEmpty()) {
            readArgument(token)
            return
        }
        val command = current.subcommands.firstOrNull { subcommand -> subcommand.name == token }
        if (command == null) {
            problems += unknownCommand(token)
            isStopped = true
            return
        }
        path += command
        positional = 0
    }

    private fun unknownCommand(token: String): String {
        if (isAfterUnknownOption()) return "unknown command ${described(token)}"
        val names = current.subcommands.map { subcommand -> subcommand.name }
        return withSuggestion(message = "unknown command ${shown(token)}", token = token, candidates = names)
    }

    private fun described(token: String): String =
        "after the unknown option ${shown(unknownOptionName)}".takeIf { isAfterUnknownOption() } ?: shown(token)

    private fun isAfterUnknownOption(): Boolean = unknownOptionIndex == index - 2

    private fun readArgument(token: String) {
        val arguments = current.values.filter { value -> value.kind.isArgument }
        val argument = arguments.getOrNull(positional)
        if (argument == null) {
            problems += "unexpected argument ${described(token)}"
            return
        }
        positional += 1
        record(argument, token)
    }

    private fun record(value: ValueSpec<*, *>, text: String) {
        val given = raw.getOrPut(value) { mutableListOf() }
        if (!value.kind.isRepeatable && given.isNotEmpty()) {
            problems += "option ${shown(value.displayName)} is given more than once"
            return
        }
        if (given.size >= Limits.MAX_REPEATS) {
            problems += "option ${shown(value.displayName)} is given more than ${Limits.MAX_REPEATS} times"
            isStopped = true
            return
        }
        given += text
    }
}
