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

import com.davils.klix.core.Shell
import com.davils.kore.core.arguments.conversion.ChoiceConverter
import com.davils.kore.core.failure.attempted

private const val EQUALS: String = "="

internal suspend fun completionAnswer(root: CommandSpec, words: List<String>): String {
    val typed = words.lastOrNull().orEmpty()
    val problems = ArgumentLimits(root.settings.wording).problems(words)
    val reading = CommandLineReading(root, words.dropLast(1)).takeIf { problems.isEmpty() }
    val answer = reading?.position()?.let { found -> Completing(found, typed).answer() } ?: CompletionAnswer()
    return answer.text(typed)
}

private class Completing(private val position: CompletionPosition, private val typed: String) {
    suspend fun answer(): CompletionAnswer {
        val isOption = typed.startsWith(SHORT_PREFIX) && !position.isAfterDashes
        val isAttached = isOption && typed.startsWith(LONG_PREFIX) && EQUALS in typed
        val option = position.option?.let { found -> valuesOf(found, prefix = "") }
        val awaited = option ?: shells(prefix = "").takeIf { position.isShellNeeded }
        return awaited ?: withoutOption(isOption = isOption, isAttached = isAttached)
    }

    private suspend fun withoutOption(isOption: Boolean, isAttached: Boolean): CompletionAnswer {
        if (isAttached) return attachedValues()
        return CompletionAnswer(optionNames()).takeIf { isOption } ?: words()
    }

    private suspend fun attachedValues(): CompletionAnswer {
        val name = typed.substringBefore(EQUALS)
        val prefix = name + EQUALS
        val option = position.command.optionNamed(name)?.takeIf { found -> found.kind.isTakingValue }
        val values = option?.let { found -> valuesOf(found, prefix) }
        return values ?: shells(prefix).takeIf { position.command.isCompletionOption(name) } ?: CompletionAnswer()
    }

    private fun shells(prefix: String): CompletionAnswer =
        CompletionAnswer(Shell.entries.map { shell -> CompletionCandidate(prefix + shell.label) })

    private suspend fun words(): CompletionAnswer {
        val argument = position.argument
        if (argument != null) return argumentValues(argument)
        return CompletionAnswer(commandNames().filterNot { position.isAfterDashes })
    }

    private suspend fun argumentValues(argument: ValueSpec<*, *>): CompletionAnswer {
        if (argument.details.presentation.isHidden) return CompletionAnswer()
        return valuesOf(argument, prefix = "")
    }

    private fun commandNames(): List<CompletionCandidate> {
        val commands = position.commands
        val named = commands.visibleCommands.map { child ->
            CompletionCandidate(text = child.name, description = child.description)
        }
        val aliases = commands.traits.aliases.map { [name, words] ->
            CompletionCandidate(text = name, description = words.joinToString(" "))
        }
        return named + aliases
    }

    private fun optionNames(): List<CompletionCandidate> {
        val command = position.command
        val spent = command.options.filter { option -> !option.kind.isRepeatable && position.given.isGiven(option) }
        val unwanted = spent.flatMap { option -> option.allNames }.toSet()
        val offered = command.visibleOptionNames - unwanted
        return offered.map { name ->
            CompletionCandidate(text = name, description = command.descriptionOf(name))
        }
    }

    private suspend fun valuesOf(option: ValueSpec<*, *>, prefix: String): CompletionAnswer {
        if (option.details.isSensitive) return CompletionAnswer()
        val suggesting = option.details.suggesting
        val value = typed.removePrefix(prefix)
        val delimiter = option.details.origins.delimiter
        val last = delimiter?.let(value::substringAfterLast) ?: value
        val start = prefix + value.removeSuffix(last)
        val choices = (option.converter as? ChoiceConverter<*>)?.choices.orEmpty()
        val texts = suggesting.tool?.let { tool -> attempted { tool(last) }.getOrDefault(emptyList()) } ?: choices
        return CompletionAnswer(
            candidates = texts.map { text -> CompletionCandidate(start + text) },
            suggested = suggesting.shell,
        )
    }
}
