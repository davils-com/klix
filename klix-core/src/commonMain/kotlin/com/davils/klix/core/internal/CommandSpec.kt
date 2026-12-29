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

import com.davils.klix.core.RunScope

internal class CommandSpec(
    val path: List<String>,
    val texts: CommandTexts,
    val values: List<ValueSpec<*, *>>,
    val subcommands: List<CommandSpec>,
    val traits: CommandTraits,
    val actions: CommandActions,
    val settings: TreeSettings,
) {
    val name: String get() = path.last()
    val description: String get() = texts.description
    val version: String? get() = texts.version
    val action: (suspend RunScope.() -> Unit)? get() = actions.action
    val isRoot: Boolean get() = path.size == 1
    val arguments: List<ValueSpec<*, *>> = values.filter { value -> value.kind.isArgument }
    val options: List<ValueSpec<*, *>> = values.filterNot { value -> value.kind.isArgument }

    val visibleCommands: List<CommandSpec> get() = subcommands.filterNot { child -> child.texts.isHidden }

    val visibleCommandNames: List<String>
        get() = visibleCommands.map { child -> child.name } + traits.aliases.keys

    val visibleOptionNames: List<String>
        get() {
            val shown = options.filterNot { option -> option.details.presentation.isHidden }
            val builtIn = listOfNotNull(
                HELP_LONG,
                HELP_SHORT,
                VERSION_LONG.takeIf(::isVersionOption),
                COMPLETION_LONG.takeIf(::isCompletionOption),
            )
            val declared = shown.flatMap { option -> option.allNames }
            return declared + traits.information.flatMap { information -> information.names } + builtIn
        }

    fun optionNamed(name: String): ValueSpec<*, *>? {
        val normalized = normalizedOption(name)
        return options.firstOrNull { option -> normalized in option.allNames }
    }

    fun informationNamed(name: String): InformationSpec? {
        val normalized = normalizedOption(name)
        return traits.information.firstOrNull { information -> normalized in information.names }
    }

    fun commandNamed(name: String): CommandSpec? {
        val normalized = settings.normalized(name)
        return subcommands.firstOrNull { command -> command.name == normalized }
    }

    fun aliasNamed(name: String): List<String>? = traits.aliases[settings.normalized(name)]

    fun descriptionOf(option: String): String {
        val declared = listOfNotNull(optionNamed(option)).map { found -> found.details.description }
        val informing = listOfNotNull(informationNamed(option)).map { found -> found.description }
        return (declared + informing).firstOrNull().orEmpty()
    }

    fun isTakingValue(option: String): Boolean {
        val named = optionNamed(option) ?: return false
        return named.kind.isTakingValue
    }

    fun isVersionOption(name: String): Boolean = isRoot && version != null && normalizedOption(name) == VERSION_LONG

    fun isCompletionOption(name: String): Boolean =
        isRoot && settings.isCompleting && normalizedOption(name) == COMPLETION_LONG

    fun isKnownOption(name: String): Boolean {
        val isDeclared = optionNamed(name) != null || informationNamed(name) != null
        val isBuiltIn = normalizedOption(name) in setOf(HELP_LONG, HELP_SHORT)
        return isDeclared || isBuiltIn || isVersionOption(name) || isCompletionOption(name)
    }

    fun variableOf(value: ValueSpec<*, *>): String? = settings.variableOf(path, value)

    fun normalizedOption(name: String): String = settings.normalized(name).takeIf { isLongPrefixed(name) } ?: name
}

private fun isLongPrefixed(name: String): Boolean = name.startsWith(LONG_PREFIX)
