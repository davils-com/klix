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
import com.davils.klix.core.Shell

private const val EQUALS: Char = '='
private const val OPTION: String = "option"

internal class OptionReading(private val state: ReadingState) {
    private val command: CommandSpec get() = state.current

    fun isPassedOn(token: String): Boolean {
        val isTakingUnknown = command.arguments.any { argument -> argument.details.origins.isTakingUnknown }
        if (!isTakingUnknown) return false
        return !isKnown(token)
    }

    fun readLong(token: String) {
        val name = command.normalizedOption(token.substringBefore(EQUALS))
        val attached = token.takeIf { EQUALS in token }?.substringAfter(EQUALS)
        val isRequest = attached == null && isRequested(name)
        if (isRequest) return
        readNamed(name, attached)
    }

    fun readShort(token: String) {
        var letters = token.removePrefix(SHORT_PREFIX)
        while (letters.isNotEmpty() && !state.isStopped) letters = afterLetter(letters)
    }

    private fun readNamed(name: String, attached: String?) {
        val option = command.optionNamed(name)
        if (option != null) return readOption(option, name, attached)
        if (command.isCompletionOption(name)) return readShell(attached ?: state.cursor.next())
        state.refuseUnknownOption(name, mayHaveValue = attached == null)
    }

    private fun afterLetter(letters: String): String {
        val name = SHORT_PREFIX + letters.first()
        val option = command.optionNamed(name)
        val rest = letters.drop(1)
        if (isRequested(name)) return ""
        val attached = rest.takeIf { it.isNotEmpty() }?.removePrefix(EQUALS.toString())
        val isLast = option == null || option.kind.isTakingValue || rest.startsWith(EQUALS)
        when {
            option == null -> state.refuseUnknownOption(name, mayHaveValue = rest.isEmpty())
            isLast -> readOption(option, name, attached)
            !isLast -> readOption(option, name, attached = null)
        }
        return rest.takeUnless { isLast }.orEmpty()
    }

    private fun readOption(option: ValueSpec<*, *>, name: String, attached: String?) {
        val isImplied = attached == null && option.fallbacks.implied != null
        val isSecretNear = attached == null && option.kind.isTakingValue && option.details.isSensitive
        if (isSecretNear) state.expectSecret()
        when {
            !option.kind.isTakingValue -> readSwitch(option, name, attached)
            isImplied -> state.given.recordImplied(option)?.let(state.problems::add)
            !isImplied -> readValues(option, attached)
        }
    }

    private fun readSwitch(option: ValueSpec<*, *>, name: String, attached: String?) {
        if (attached == null) return record(option, listOf(name))
        state.refuse(Message.NO_VALUE_TAKEN, OPTION to shown(name))
    }

    private fun readValues(option: ValueSpec<*, *>, attached: String?) {
        val needed = option.count.first
        val first = listOfNotNull(attached)
        val texts = first + state.cursor.next(needed - first.size)
        if (texts.size == needed) return record(option, texts)
        val message = Message.VALUES_NEEDED.takeIf { needed > 1 } ?: Message.VALUE_NEEDED
        state.pendingOption = option
        state.refuse(message, OPTION to shown(option.displayName), "count" to needed)
    }

    private fun record(option: ValueSpec<*, *>, texts: List<String>) {
        val isFull = option.kind.isRepeatable && state.given.isFull(option)
        state.given.record(option, texts)?.let(state.problems::add)
        if (isFull) state.isStopped = true
    }

    private fun isRequested(name: String): Boolean {
        val information = command.informationNamed(name)
        val request = listOfNotNull(
            Request.HELP.takeIf { name == HELP_LONG || name == HELP_SHORT },
            Request.VERSION.takeIf { command.isVersionOption(name) },
            Request.INFORMATION.takeIf { information != null },
        ).firstOrNull() ?: return false
        state.information = information
        state.request = request
        return true
    }

    private fun readShell(label: String?) {
        state.isShellNeeded = label == null
        if (label == null) return state.refuse(Message.VALUE_NEEDED, OPTION to shown(COMPLETION_LONG))
        val shell = Shell.entries.firstOrNull { shell -> shell.label == label } ?: return refuseShell(label)
        state.shell = shell
        state.request = Request.COMPLETION
    }

    private fun refuseShell(label: String) {
        val labels = Shell.entries.joinToString { shell -> shell.label }
        val name = "name" to shown(COMPLETION_LONG)
        state.refuse(Message.INVALID_VALUE, name, "value" to shown(label), "reason" to "is not one of $labels")
    }

    private fun isKnown(token: String): Boolean {
        val named = token.substringBefore(EQUALS)
        if (token.startsWith(LONG_PREFIX)) return command.isKnownOption(named)
        val names = named.removePrefix(SHORT_PREFIX).map { letter -> SHORT_PREFIX + letter }
        val read = names.takeWhile { name -> !command.isTakingValue(name) }
        return names.isNotEmpty() && read.all { name -> command.isKnownOption(name) }
    }
}
