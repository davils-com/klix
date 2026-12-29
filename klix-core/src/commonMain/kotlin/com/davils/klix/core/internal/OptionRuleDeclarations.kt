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

import com.davils.kore.core.arguments.conversion.ChoiceConverter
import com.davils.kore.core.failure.isolated

internal fun ruleProblems(command: CommandSpec): List<String> {
    val label = "Command ${commandLabel(command.path)}"
    return command.traits.rules.flatMap { rule ->
        unknownProblems(label, command, rule) + membershipProblems(label, command, rule)
    }
}

private fun unknownProblems(label: String, command: CommandSpec, rule: OptionRule): List<String> {
    val names = rule.names + listOfNotNull(leadingOption(rule))
    val unknown = names.filter { name -> command.optionNamed(name) == null }
    val isShort = rule.names.size < leastOf(rule)
    return unknown.map { name -> "$label has a rule for ${shown(name)}, which is not one of its options" } +
        duplicatesOf(names).map { name -> "$label has a rule that names ${shown(name)} more than once" } +
        listOfNotNull("$label has a rule with fewer than ${leastOf(rule)} options".takeIf { isShort })
}

private fun membershipProblems(label: String, command: CommandSpec, rule: OptionRule): List<String> = when (rule) {
    is OptionRule.Exclusive -> freeProblems(label, command, rule.names)
    is OptionRule.Together -> freeProblems(label, command, rule.names)
    is OptionRule.Needing -> askingProblems(label, command, rule.names + rule.option)
    is OptionRule.OnlyWith -> choiceProblems(label, command, rule)
}

private fun freeProblems(label: String, command: CommandSpec, names: List<String>): List<String> {
    val options = names.mapNotNull(command::optionNamed)
    val bound = options.filter { option -> option.kind.isRequired || option.details.asking != null }
    return bound.map { option ->
        "$label has a rule for ${shown(option.displayName)}, which is required or prompts"
    }
}

private fun askingProblems(label: String, command: CommandSpec, names: List<String>): List<String> {
    val options = names.mapNotNull(command::optionNamed)
    val asking = options.filter { option -> option.details.asking != null }
    return asking.map { option -> "$label has a rule for ${shown(option.displayName)}, which prompts" }
}

private fun choiceProblems(label: String, command: CommandSpec, rule: OptionRule.OnlyWith): List<String> {
    val deciding = command.optionNamed(rule.option) ?: return emptyList()
    val name = shown(deciding.displayName)
    val asking = rule.names.mapNotNull(command::optionNamed).filter { option -> option.details.asking != null }
    val isLate = deciding.details.asking != null || deciding.kind == ValueKind.DERIVED
    val isPossible = isPossible(option = deciding, value = rule.value)
    return asking.map { option -> "$label ties ${shown(option.displayName)}, which prompts, to a choice" } +
        listOfNotNull(
            "$label ties options to $name, which is sensitive".takeIf { deciding.details.isSensitive },
            "$label ties options to $name, whose value is known too late".takeIf { isLate },
            "$label ties options to a value $name cannot have".takeUnless { isPossible },
        )
}

private fun isPossible(option: ValueSpec<*, *>, value: Any): Boolean {
    val converter = option.converter as? ChoiceConverter<*> ?: return true
    return converter.choices.any { choice -> isolated { converter.convert(choice) }.getOrNull() == value }
}

private fun leadingOption(rule: OptionRule): String? = when (rule) {
    is OptionRule.Exclusive, is OptionRule.Together -> null
    is OptionRule.Needing -> rule.option
    is OptionRule.OnlyWith -> rule.option
}

private fun leastOf(rule: OptionRule): Int = when (rule) {
    is OptionRule.Exclusive, is OptionRule.Together -> 2
    is OptionRule.Needing, is OptionRule.OnlyWith -> 1
}
