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

private const val NAMES: String = "names"

internal class OptionRuleChecking(
    private val command: CommandSpec,
    private val resolved: Map<ValueSpec<*, *>, ResolvedValue>,
    private val wording: Wording,
) {
    private val choices: List<OptionRule.OnlyWith> = command.traits.rules.filterIsInstance<OptionRule.OnlyWith>()

    fun problems(): List<String> {
        val ruled = command.traits.rules.mapNotNull { rule -> problemOf(rule) }
        val tied = choices.flatMap { rule -> rule.names }.distinct()
        return ruled + tied.mapNotNull { name -> misplaced(name) }
    }

    fun withheld(): List<ValueSpec<*, *>> = command.options.filter(::isWithheld)

    private fun isWithheld(value: ValueSpec<*, *>): Boolean {
        val rules = choices.filter { rule -> rule.names.any { name -> command.optionNamed(name) == value } }
        return rules.isNotEmpty() && rules.none(::isMet)
    }

    private fun problemOf(rule: OptionRule): String? = when (rule) {
        is OptionRule.Exclusive -> exclusiveProblem(rule)
        is OptionRule.Needing -> needingProblem(rule)
        is OptionRule.Together -> togetherProblem(rule)
        is OptionRule.OnlyWith -> null
    }

    private fun exclusiveProblem(rule: OptionRule.Exclusive): String? {
        val given = rule.names.filter(::isGiven)
        val clash = wording.text(Message.EXCLUSIVE, NAMES to joined(given)).takeIf { given.size > 1 }
        val isLacking = rule.isRequired && given.isEmpty()
        return clash ?: wording.text(Message.ONE_NEEDED, NAMES to joined(rule.names)).takeIf { isLacking }
    }

    private fun needingProblem(rule: OptionRule.Needing): String? {
        val missing = rule.names.filterNot(::isGiven)
        val problem = wording.text(
            Message.OTHERS_NEEDED,
            "option" to shown(rule.option),
            NAMES to joined(missing),
        )
        return problem.takeIf { isGiven(rule.option) && missing.isNotEmpty() }
    }

    private fun togetherProblem(rule: OptionRule.Together): String? {
        val given = rule.names.count(::isGiven)
        return wording.text(Message.TOGETHER, NAMES to joined(rule.names)).takeIf { given in 1..<rule.names.size }
    }

    private fun misplaced(name: String): String? {
        val rules = choices.filter { rule -> name in rule.names }
        val isUnclear = rules.any(::isUnclear)
        val isMisplaced = isGiven(name) && !isUnclear && rules.none(::isMet)
        val conditions = rules.joinToString { rule -> conditionOf(rule) }
        val problem = wording.text(Message.ONLY_WITH, "option" to shown(name), "condition" to conditions)
        return problem.takeIf { isMisplaced }
    }

    private fun isUnclear(rule: OptionRule.OnlyWith): Boolean = found(rule.option).any { it.problems.isNotEmpty() }

    private fun conditionOf(rule: OptionRule.OnlyWith): String {
        val option = rule.option
        val deciding = command.optionNamed(option)
        val isSwitch = deciding != null && deciding.kind == ValueKind.FLAG
        return shown(option.takeIf { isSwitch } ?: "$option ${rule.value}")
    }

    private fun isMet(rule: OptionRule.OnlyWith): Boolean = found(rule.option).any { rule.value in it.values }

    private fun isGiven(name: String): Boolean = found(name).any { it.isGiven }

    private fun found(name: String): List<ResolvedValue> = listOfNotNull(command.optionNamed(name)?.let(resolved::get))
}

private fun joined(names: List<String>): String = names.joinToString { name -> shown(name) }
