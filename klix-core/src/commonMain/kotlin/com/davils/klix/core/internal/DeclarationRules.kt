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
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText

private const val LONG_EXAMPLE: String = "\"--name\""
private const val SHORT_EXAMPLE: String = "\"-n\""

internal fun shown(text: String): String = SafeText.quoted(text)

internal fun commandLabel(path: List<String>): String = shown(path.joinToString(separator = " "))

internal fun commandProblems(command: CommandSpec, actionCount: Int): List<String> =
    shapeProblems(command, actionCount) + nameProblems(command) + valueProblems(command) + ruleProblems(command)

internal fun commandNameProblem(parentLabel: String, name: String): String? {
    if (isCommandName(name)) return null
    return "Command $parentLabel declares the command ${shown(name)}, which is not kebab case, such as \"init\""
}

internal fun duplicatesOf(names: List<String>): Set<String> {
    val seen = mutableSetOf<String>()
    return names.filterNot { name -> seen.add(name) }.toSet()
}

private fun shapeProblems(command: CommandSpec, actionCount: Int): List<String> {
    val label = commandLabel(command.path)
    val arguments = command.arguments
    val names = arguments.joinToString { argument -> shown(argument.displayName) }
    val hasSubcommands = command.subcommands.isNotEmpty()
    val isNested = command.subcommands.any { child -> child.subcommands.isNotEmpty() }
    val traits = command.traits
    val problems = listOfNotNull(
        "Command $label declares subcommands and the arguments $names; a command has one or the other"
            .takeIf { hasSubcommands && arguments.isNotEmpty() },
        "Command $label has no action; declare it with run { }".takeIf { !hasSubcommands && actionCount == 0 },
        "Command $label declares its action more than once".takeIf { actionCount > 1 },
        "Command $label declares a version, which only the root command may"
            .takeIf { command.version != null && !command.isRoot },
        "Command $label declares more than ${Limits.MAX_DECLARATIONS} values and subcommands"
            .takeIf { command.values.size + command.subcommands.size > Limits.MAX_DECLARATIONS },
        "Command $label declares before { }, which only a command with subcommands may"
            .takeIf { command.actions.before != null && !hasSubcommands },
        "Command $label chains its subcommands but has none".takeIf { traits.isChaining && !hasSubcommands },
        "Command $label chains its subcommands, so none of them may have subcommands"
            .takeIf { traits.isChaining && isNested },
    )
    return problems + orderProblems(label, arguments) + aliasProblems(label, command)
}

private fun orderProblems(label: String, arguments: List<ValueSpec<*, *>>): List<String> {
    val several = arguments.filter { argument -> argument.kind == ValueKind.ARGUMENTS }
    val firstOptional = arguments.indexOfFirst { argument -> argument.kind == ValueKind.OPTIONAL_ARGUMENT }
    val late = arguments.withIndex().filter { [index, argument] ->
        firstOptional in 0..<index && argument.kind.isRequired
    }
    val hasOptional = firstOptional >= 0
    val misplaced = late.map { [_, argument] ->
        "Command $label declares the required argument ${shown(argument.displayName)} after an optional one"
    }
    val crowded = listOfNotNull(
        "Command $label declares more than one argument with several values".takeIf { several.size > 1 },
        "Command $label declares an optional argument next to one with several values"
            .takeIf { hasOptional && several.isNotEmpty() },
    )
    return misplaced + crowded
}

private fun aliasProblems(label: String, command: CommandSpec): List<String> {
    val names = command.subcommands.map { child -> child.name }.toSet()
    return command.traits.aliases.flatMap { [alias, words] ->
        val start = "Command $label declares the alias ${shown(alias)}"
        listOfNotNull(
            "$start, which is not kebab case, such as \"init\"".takeUnless { isCommandName(alias) },
            "$start, which is a command already".takeIf { alias in names },
            "$start, which does not start with one of its commands".takeUnless { words.firstOrNull() in names },
            "$start with more than ${Limits.MAX_ALIAS_WORDS} words".takeIf { words.size > Limits.MAX_ALIAS_WORDS },
        )
    }
}

private fun nameProblems(command: CommandSpec): List<String> {
    val label = commandLabel(command.path)
    val reserved = listOf(HELP_LONG, HELP_SHORT, VERSION_LONG.takeIf { command.isRoot && command.version != null })
    val informationNames = command.traits.information.map { information -> information.names }
    val optionNames = command.options.map { option -> option.names } + informationNames
    val argumentNames = command.arguments.flatMap { argument -> argument.names }
    return buildList {
        optionNames.forEach { names -> addAll(optionNameProblems(label, names, reserved.toSet())) }
        addAll(argumentNames.mapNotNull { name -> argumentNameProblem(label, name) })
        val allNames = command.options.flatMap { option -> option.allNames } + informationNames.flatten()
        addAll(duplicateProblems(label, noun = "option", names = allNames))
        addAll(duplicateProblems(label, noun = "argument", names = argumentNames))
        addAll(duplicateProblems(label, noun = "command", names = command.subcommands.map { child -> child.name }))
    }
}

private fun duplicateProblems(label: String, noun: String, names: List<String>): List<String> =
    duplicatesOf(names).map { name -> "Command $label declares the $noun ${shown(name)} more than once" }

private fun optionNameProblems(label: String, names: List<String>, reserved: Set<String?>): List<String> {
    val first = names.firstOrNull() ?: return listOf("Command $label declares an option with no name")
    val malformed = names.filterNot { name -> isLongName(name) || isShortName(name) }.map { name ->
        val start = "Command $label declares the option name ${shown(name)}"
        "$start, which is neither $LONG_EXAMPLE nor $SHORT_EXAMPLE"
    }
    val taken = names.filter { name -> name in reserved }.map { name ->
        "Command $label declares the option name ${shown(name)}, which klix reserves"
    }
    val isShortOnly = names.none { name -> name.startsWith(LONG_PREFIX) }
    val lacking = "Command $label declares the option ${shown(first)} without a long name, such as $LONG_EXAMPLE"
    return malformed + taken + listOfNotNull(lacking.takeIf { isShortOnly })
}

private fun argumentNameProblem(label: String, name: String): String? {
    if (isCommandName(name)) return null
    return "Command $label declares the argument ${shown(name)}, which is not kebab case, such as \"name\""
}
