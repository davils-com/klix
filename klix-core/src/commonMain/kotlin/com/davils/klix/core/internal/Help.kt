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

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.arguments.conversion.ChoiceConverter
import com.davils.kore.core.text.SafeText
import com.davils.kore.core.Limits as KoreLimits

private const val INDENT: String = "  "
private const val COLUMN_GAP: String = "  "
private const val NO_SHORT_NAME: String = "    "
private const val SECTION_SEPARATOR: String = "\n\n"
private const val LIST_SEPARATOR: String = ", "

private val helpEntry: HelpEntry = HelpEntry(label = "$HELP_SHORT, $HELP_LONG", text = "Show this help and exit")
private val versionEntry: HelpEntry = HelpEntry(
    label = "$NO_SHORT_NAME$VERSION_LONG",
    text = "Show the version and exit",
)

internal fun helpText(command: CommandSpec): String {
    val arguments = command.values.filter { value -> value.kind.isArgument }
    val options = command.values.filterNot { value -> value.kind.isArgument }
    val blocks = listOfNotNull(
        usageOf(command, arguments),
        describedText(command.description),
        section(title = "Commands", entries = command.subcommands.map { child -> commandEntry(child) }),
        section(title = "Arguments", entries = arguments.map { argument -> argumentEntry(argument) }),
        section(title = "Options", entries = options.map { option -> optionEntry(option) } + builtInEntries(command)),
    )
    return blocks.joinToString(separator = SECTION_SEPARATOR, postfix = "\n")
}

private fun usageOf(command: CommandSpec, arguments: List<ValueSpec<*, *>>): String {
    val shownArguments = arguments.map { argument ->
        argument.displayName.takeIf { argument.kind.isRequired } ?: "[${argument.displayName}]"
    }
    val subcommand = listOfNotNull(
        "<command>".takeIf { command.subcommands.isNotEmpty() && command.action == null },
        "[<command>]".takeIf { command.subcommands.isNotEmpty() && command.action != null },
    )
    val parts = command.path + "[options]" + shownArguments + subcommand
    return "Usage: ${parts.joinToString(separator = " ")}"
}

private fun section(title: String, entries: List<HelpEntry>): String? {
    if (entries.isEmpty()) return null
    val width = entries.maxOf { entry -> entry.label.length }
    val lines = entries.map { entry -> "$INDENT${entry.label.padEnd(width)}$COLUMN_GAP${entry.text}".trimEnd() }
    return "$title:\n${lines.joinToString(separator = "\n")}"
}

private fun commandEntry(command: CommandSpec): HelpEntry =
    HelpEntry(label = command.name, text = declared(command.description))

private fun argumentEntry(argument: ValueSpec<*, *>): HelpEntry =
    HelpEntry(label = argument.displayName, text = declared(argument.details.description))

private fun optionEntry(option: ValueSpec<*, *>): HelpEntry {
    val shortNames = option.names.filter { name -> isShortName(name) }
    val names = (shortNames + option.names.filterNot { name -> isShortName(name) }).joinToString(LIST_SEPARATOR)
    val indent = NO_SHORT_NAME.takeIf { shortNames.isEmpty() }.orEmpty()
    val type = " <${SafeText.text(option.converter.typeName)}>".takeUnless { option.kind == ValueKind.FLAG }.orEmpty()
    val description = listOfNotNull(describedText(option.details.description), detailsText(option))
    return HelpEntry(label = "$indent$names$type", text = description.joinToString(separator = " "))
}

private fun describedText(description: String): String? = declared(description).takeIf { description.isNotEmpty() }

private fun declared(text: String): String = SafeText.text(text, maxLength = KoreLimits.MAX_MESSAGE_LENGTH)

private fun detailsText(option: ValueSpec<*, *>): String? {
    val details = detailsOf(option)
    if (details.isEmpty()) return null
    return details.joinToString(separator = "; ", prefix = "(", postfix = ")")
}

private fun detailsOf(option: ValueSpec<*, *>): List<String> {
    val choices = (option.converter as? ChoiceConverter<*>)?.choices
    val isDefaultShown = option.kind == ValueKind.DEFAULTED && !option.details.isSensitive
    return listOfNotNull(
        "required".takeIf { option.kind == ValueKind.REQUIRED },
        choices?.let { found -> "one of: ${found.joinToString(LIST_SEPARATOR) { choice -> SafeText.text(choice) }}" },
        option.default?.takeIf { isDefaultShown }?.run { "default: ${SafeText.text(toString())}" },
        "repeatable".takeIf { option.kind == ValueKind.MULTIPLE },
        option.details.environmentVariable?.let { variable -> "env: $variable" },
    )
}

private fun builtInEntries(command: CommandSpec): List<HelpEntry> {
    val isVersioned = command.path.size == 1 && command.version != null
    return listOfNotNull(helpEntry, versionEntry.takeIf { isVersioned })
}
