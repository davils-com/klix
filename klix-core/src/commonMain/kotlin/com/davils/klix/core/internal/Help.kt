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

import com.davils.klix.core.Message
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.arguments.conversion.ChoiceConverter
import com.davils.kore.core.text.SafeText

private const val NO_SHORT_NAME: String = "    "
private const val SECTION_SEPARATOR: String = "\n\n"
private const val LIST_SEPARATOR: String = ", "

internal fun helpText(command: CommandSpec, columns: Int? = null): String = Help(command, HelpLayout(columns)).text()

private class Help(private val command: CommandSpec, private val layout: HelpLayout) {
    private val wording: Wording = command.settings.wording
    private val options: List<ValueSpec<*, *>> =
        command.options.filterNot { option -> option.details.presentation.isHidden }

    fun text(): String {
        val arguments = command.arguments.filterNot { argument -> argument.details.presentation.isHidden }
        val ungrouped = options.filter { option -> option.details.presentation.group == null }
        val blocks = listOfNotNull(
            usage(),
            layout.paragraph(declared(command.description)),
            section(Message.COMMANDS, command.visibleCommands.map(::commandEntry) + aliasEntries()),
            section(Message.ARGUMENTS, arguments.map(::argumentEntry)),
            section(Message.OPTIONS, ungrouped.map(::optionEntry) + informationEntries() + builtInEntries()),
        )
        val closing = listOf(linesOf(command.texts.epilog)).filter { epilog -> epilog.isNotEmpty() }
        return (blocks + groups() + closing).joinToString(separator = SECTION_SEPARATOR, postfix = "\n")
    }

    private fun usage(): String {
        val arguments = command.arguments.filterNot { argument -> argument.details.presentation.isHidden }
        val shownArguments = arguments.map { argument ->
            argument.usageName.takeIf { argument.isNeeded } ?: "[${argument.usageName}]"
        }
        val repeated = "...".takeIf { command.traits.isChaining }.orEmpty()
        val placeholder = wording.text(Message.COMMAND_PLACEHOLDER) + repeated
        val subcommand = placeholder.takeIf { command.action == null } ?: "[$placeholder]"
        val words = shownArguments + listOfNotNull(subcommand.takeIf { command.subcommands.isNotEmpty() })
        val parts = command.path + wording.text(Message.OPTIONS_PLACEHOLDER) + words
        return "${wording.text(Message.USAGE)}: ${parts.joinToString(separator = " ")}"
    }

    private fun section(title: Message, entries: List<HelpEntry>): String? =
        layout.section(title = wording.text(title), description = "", entries = entries)

    private fun groups(): List<String> {
        val byGroup = options.groupBy { option -> option.details.presentation.group }
        return byGroup.mapNotNull { [group, members] ->
            group?.let { found ->
                layout.section(
                    title = declared(found.title),
                    description = declared(found.description),
                    entries = members.map(::optionEntry),
                )
            }
        }
    }

    private fun commandEntry(child: CommandSpec): HelpEntry {
        val deprecated = "(${wording.text(Message.DETAIL_DEPRECATED)})".takeIf { child.texts.deprecation != null }
        val texts = listOf(declared(child.description), deprecated.orEmpty())
        return HelpEntry(label = child.name, text = joinedTexts(texts))
    }

    private fun aliasEntries(): List<HelpEntry> = command.traits.aliases.map { [name, words] ->
        val meaning = declared(words.joinToString(separator = " "))
        HelpEntry(label = name, text = wording.text(Message.ALIAS_DESCRIPTION, "command" to meaning))
    }

    private fun argumentEntry(argument: ValueSpec<*, *>): HelpEntry =
        HelpEntry(label = argument.usageName, text = declared(argument.details.description))

    private fun optionEntry(option: ValueSpec<*, *>): HelpEntry {
        val details = detailsOf(option)
        val shownDetails = details.joinToString(separator = "; ", prefix = "(", postfix = ")")
        val texts = listOf(declared(option.details.description), shownDetails.takeIf { details.isNotEmpty() }.orEmpty())
        return HelpEntry(label = namesOf(option.allNames) + typeOf(option), text = joinedTexts(texts))
    }

    private fun typeOf(option: ValueSpec<*, *>): String {
        val name = option.details.presentation.placeholder ?: option.typeName
        val type = "<${SafeText.text(name)}>"
        val implied = "[=$type]".takeIf { option.fallbacks.implied != null }
        val shown = implied ?: " $type".repeat(option.count.first.coerceAtLeast(1))
        return shown.takeIf { option.kind.isTakingValue }.orEmpty()
    }

    private fun detailsOf(option: ValueSpec<*, *>): List<String> {
        val choices = (option.converter as? ChoiceConverter<*>)?.choices.takeUnless { option.details.isSensitive }
        val shownChoices = choices?.joinToString(LIST_SEPARATOR) { choice -> SafeText.text(choice) }
        val variable = command.variableOf(option)
        return listOfNotNull(
            wording.text(Message.DETAIL_REQUIRED).takeIf { option.kind == ValueKind.REQUIRED },
            shownChoices?.let { found -> wording.text(Message.DETAIL_CHOICES, "choices" to found) },
            defaultOf(option)?.let { value -> wording.text(Message.DETAIL_DEFAULT, "value" to value) },
            wording.text(Message.DETAIL_REPEATABLE).takeIf { option.isShownRepeatable },
            variable?.let { name -> wording.text(Message.DETAIL_ENVIRONMENT, "variable" to name) },
            wording.text(Message.DETAIL_DEPRECATED).takeIf { option.details.presentation.deprecation != null },
        )
    }

    private fun defaultOf(option: ValueSpec<*, *>): String? {
        val names = option.names.takeIf { option.kind == ValueKind.CHOSEN && option.default != null }
        val chosen = names?.firstOrNull { name -> option.meaningOf(name) == option.default }
        val plain = option.defaultText.takeIf { option.kind == ValueKind.DEFAULTED }
        val found = chosen ?: plain ?: option.fallbacks.shownDefault
        return found?.let { text -> SafeText.text(text) }.takeUnless { option.details.isSensitive }
    }

    private fun informationEntries(): List<HelpEntry> = command.traits.information.map { information ->
        HelpEntry(label = namesOf(information.names), text = declared(information.description))
    }

    private fun builtInEntries(): List<HelpEntry> {
        val version = builtIn(VERSION_LONG, Message.VERSION_DESCRIPTION)
        val completion = builtIn("$COMPLETION_LONG <shell>", Message.COMPLETION_DESCRIPTION)
        return listOfNotNull(
            HelpEntry(label = "$HELP_SHORT, $HELP_LONG", text = wording.text(Message.HELP_DESCRIPTION)),
            version.takeIf { command.isVersionOption(VERSION_LONG) },
            completion.takeIf { command.isCompletionOption(COMPLETION_LONG) },
        )
    }

    private fun builtIn(label: String, text: Message): HelpEntry =
        HelpEntry(label = NO_SHORT_NAME + label, text = wording.text(text))
}

private fun namesOf(names: List<String>): String {
    val [short, long] = names.partition(::isShortName)
    val indent = NO_SHORT_NAME.takeIf { short.isEmpty() }.orEmpty()
    return indent + (short + long).joinToString(LIST_SEPARATOR)
}

private fun joinedTexts(texts: List<String>): String =
    texts.filter { text -> text.isNotEmpty() }.joinToString(separator = " ")
