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
import com.davils.kore.core.arguments.conversion.ChoiceConverter
import com.davils.kore.core.text.SafeText

private const val LONG_EXAMPLE: String = "\"--name\""
private const val SHORT_EXAMPLE: String = "\"-n\""

private val alwaysReserved: Set<String> = setOf(HELP_LONG, HELP_SHORT)

internal fun shown(text: String): String = SafeText.quoted(text)

internal fun commandLabel(path: List<String>): String = shown(path.joinToString(separator = " "))

internal fun commandProblems(
    path: List<String>,
    version: String?,
    values: List<ValueSpec<*, *>>,
    subcommands: List<CommandSpec>,
    actionCount: Int,
): List<String> {
    val label = commandLabel(path)
    return buildList {
        addAll(
            shapeProblems(
                label = label,
                path = path,
                version = version,
                values = values,
                subcommands = subcommands,
                actionCount = actionCount,
            ),
        )
        addAll(
            nameProblems(label = label, path = path, version = version, values = values, subcommands = subcommands),
        )
        addAll(environmentProblems(label, values))
        addAll(promptProblems(label, values))
    }
}

internal fun commandNameProblem(parentLabel: String, name: String): String? {
    if (isCommandName(name)) return null
    return "Command $parentLabel declares the command ${shown(name)}, which is not kebab case, such as \"init\""
}

private fun shapeProblems(
    label: String,
    path: List<String>,
    version: String?,
    values: List<ValueSpec<*, *>>,
    subcommands: List<CommandSpec>,
    actionCount: Int,
): List<String> = buildList {
    val arguments = values.filter { value -> value.kind.isArgument }
    if (subcommands.isNotEmpty() && arguments.isNotEmpty()) {
        val names = arguments.joinToString { argument -> shown(argument.displayName) }
        add("Command $label declares subcommands and the arguments $names; a command has one or the other")
    }
    val firstOptional = arguments.indexOfFirst { argument -> !argument.kind.isRequired }
    val lateRequired = arguments.withIndex().filter { (index, argument) ->
        firstOptional in 0..<index && argument.kind.isRequired
    }
    lateRequired.forEach { (_, argument) ->
        add("Command $label declares the required argument ${shown(argument.displayName)} after an optional one")
    }
    if (subcommands.isEmpty() && actionCount == 0) add("Command $label has no action; declare it with run { }")
    if (actionCount > 1) add("Command $label declares its action more than once")
    if (version != null && path.size > 1) add("Command $label declares a version, which only the root command may")
    if (values.size + subcommands.size > Limits.MAX_DECLARATIONS) {
        add("Command $label declares more than ${Limits.MAX_DECLARATIONS} values and subcommands")
    }
}

private fun nameProblems(
    label: String,
    path: List<String>,
    version: String?,
    values: List<ValueSpec<*, *>>,
    subcommands: List<CommandSpec>,
): List<String> = buildList {
    val reserved = reservedNames(isRoot = path.size == 1, hasVersion = version != null)
    values.forEach { value -> addAll(valueNameProblems(label, value, reserved)) }
    val optionNames = values.filterNot { value -> value.kind.isArgument }.flatMap { value -> value.names }
    duplicatesOf(
        optionNames,
    ).forEach { name -> add("Command $label declares the option ${shown(name)} more than once") }
    val argumentNames = values.filter { value -> value.kind.isArgument }.flatMap { value -> value.names }
    duplicatesOf(argumentNames).forEach { name ->
        add("Command $label declares the argument ${shown(name)} more than once")
    }
    duplicatesOf(subcommands.map { command -> command.name }).forEach { name ->
        add("Command $label declares the command ${shown(name)} more than once")
    }
}

private fun reservedNames(isRoot: Boolean, hasVersion: Boolean): Set<String> {
    if (isRoot && hasVersion) return alwaysReserved + VERSION_LONG
    return alwaysReserved
}

private fun valueNameProblems(label: String, value: ValueSpec<*, *>, reserved: Set<String>): List<String> {
    if (value.kind.isArgument) return argumentNameProblems(label, value)
    return optionNameProblems(label, value, reserved)
}

private fun optionNameProblems(label: String, value: ValueSpec<*, *>, reserved: Set<String>): List<String> {
    if (value.names.isEmpty()) return listOf("Command $label declares an option with no name")
    return buildList {
        value.names.filterNot { name -> isLongName(name) || isShortName(name) }.forEach { name ->
            add(
                "Command $label declares the option name ${shown(
                    name,
                )}, which is neither $LONG_EXAMPLE nor $SHORT_EXAMPLE",
            )
        }
        value.names.filter { name -> name in reserved }.forEach { name ->
            add("Command $label declares the option name ${shown(name)}, which klix reserves")
        }
        if (value.names.none { name -> name.startsWith(LONG_PREFIX) }) {
            val first = shown(value.names.first())
            add("Command $label declares the option $first without a long name, such as $LONG_EXAMPLE")
        }
    }
}

private fun argumentNameProblems(label: String, value: ValueSpec<*, *>): List<String> {
    val name = value.names.single()
    if (isCommandName(name)) return emptyList()
    return listOf("Command $label declares the argument ${shown(name)}, which is not kebab case, such as \"name\"")
}

private fun environmentProblems(label: String, values: List<ValueSpec<*, *>>): List<String> = buildList {
    val reading = values.filter { value -> value.details.environmentVariable != null }
    reading.filter { value -> value.kind.isArgument }.forEach { value ->
        add("Command $label lets the argument ${shown(value.displayName)} read the environment, which only options may")
    }
    val variables = reading.mapNotNull { value -> value.details.environmentVariable }
    variables.filterNot { variable -> isVariableName(variable) }.forEach { variable ->
        add("Command $label reads the environment variable ${shown(variable)}, which is not a well-formed name")
    }
    duplicatesOf(variables).forEach { variable ->
        add("Command $label reads the environment variable ${shown(variable)} for more than one value")
    }
}

private fun promptProblems(label: String, values: List<ValueSpec<*, *>>): List<String> {
    val skipping = values.filter { value -> value.details.isSkippingPrompts && value.kind != ValueKind.FLAG }
    val misplaced = skipping.map { value ->
        "Command $label declares ${shown(value.displayName)} as skipping prompts, which only a flag may"
    }
    return misplaced + values.flatMap { value -> questionProblems(label, value) }
}

private fun questionProblems(label: String, value: ValueSpec<*, *>): List<String> {
    val question = value.details.question ?: return emptyList()
    val name = shown(value.displayName)
    val isMultiSelectable = value.converter is ChoiceConverter<*> && !value.details.isSensitive
    return listOfNotNull(
        "Command $label declares an empty question for $name".takeIf { question.isBlank() },
        "Command $label lets $name prompt, which a multiple value may only with choices and when not sensitive"
            .takeIf { value.kind == ValueKind.MULTIPLE && !isMultiSelectable },
        "Command $label declares a question for $name, which skips prompts".takeIf { value.details.isSkippingPrompts },
    )
}

private fun duplicatesOf(names: List<String>): Set<String> {
    val seen = mutableSetOf<String>()
    return names.filterNot { name -> seen.add(name) }.toSet()
}
