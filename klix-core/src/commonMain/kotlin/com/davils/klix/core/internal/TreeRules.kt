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

internal fun treeProblems(root: CommandSpec): List<String> {
    val commands = allCommands(root)
    val prefix = root.settings.environmentPrefix
    val informationNames = root.traits.information.flatMap { information -> information.names }
    val names = root.options.flatMap { option -> option.allNames } + informationNames
    val problems = listOfNotNull(
        "The environment prefix ${shown(prefix.orEmpty())} is not made of capital letters, digits and underscores"
            .takeIf { prefix != null && !isVariablePrefix(prefix) },
        "Command ${commandLabel(root.path)} declares the option name ${shown(COMPLETION_LONG)}, which klix reserves"
            .takeIf { root.settings.isCompleting && COMPLETION_LONG in names },
    )
    return commands.flatMap(::environmentProblems) + sharedVariableProblems(commands) + problems
}

private fun allCommands(command: CommandSpec): List<CommandSpec> =
    listOf(command) + command.subcommands.flatMap { child -> allCommands(child) }

private fun environmentProblems(command: CommandSpec): List<String> {
    val label = commandLabel(command.path)
    val variables = command.options.mapNotNull { option -> command.variableOf(option) }
    val malformed = variables.filterNot { variable -> isVariableName(variable) }
    val unreadable = malformed.map { variable ->
        "Command $label reads the environment variable ${shown(variable)}, which is not a well-formed name"
    }
    val repeated = duplicatesOf(variables).map { variable ->
        "Command $label reads the environment variable ${shown(variable)} for more than one value"
    }
    return unreadable + repeated
}

private fun sharedVariableProblems(commands: List<CommandSpec>): List<String> {
    val derived = commands.flatMap { command ->
        val options = command.options.filter { option -> option.details.origins.variable == null }
        options.mapNotNull { option -> command.variableOf(option) }.distinct()
    }
    return duplicatesOf(derived).map { variable ->
        "The environment prefix gives options of several commands the environment variable ${shown(variable)}"
    }
}
