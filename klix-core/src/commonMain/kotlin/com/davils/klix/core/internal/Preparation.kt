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

internal class Preparation(
    private val line: CommandLine,
    private val wording: Wording,
    private val resolving: ValueResolving,
) {
    suspend fun prepared(isAsking: Boolean): Prepared {
        val skipping = resolvedAll(isPrompting = false) { value -> value.details.isSkippingPrompts }
        val isPrompting = isAsking && skipping.values.none { value -> value.isSkippingPrompts }
        val resolved = skipping + resolvedAll(isPrompting) { value -> !value.details.isSkippingPrompts }
        val rules = line.path.map { command -> OptionRuleChecking(command, resolved, wording) }
        val withheld = rules.flatMap { rule -> rule.withheld() }.toSet()
        val values = line.path.flatMap { command -> command.values.mapNotNull(resolved::get) }
        val warnings = values.flatMap { value -> value.warnings }
        return Prepared(
            values = values,
            withheld = withheld,
            problems = line.path.flatMap { command -> problemsOf(command, resolved, withheld) } +
                rules.flatMap { rule -> rule.problems() },
            warnings = commandWarnings() + warnings,
            isPrompting = isPrompting,
        )
    }

    private fun problemsOf(
        command: CommandSpec,
        resolved: Map<ValueSpec<*, *>, ResolvedValue>,
        withheld: Set<ValueSpec<*, *>>,
    ): List<String> = command.values.flatMap { value ->
        val found = resolved.getValue(value)
        val isLacking = found.isMissing && value !in withheld
        found.problems + listOfNotNull(missingValue(command, value).takeIf { isLacking })
    }

    private suspend fun resolvedAll(
        isPrompting: Boolean,
        isWanted: (ValueSpec<*, *>) -> Boolean,
    ): Map<ValueSpec<*, *>, ResolvedValue> {
        val wanted = line.path.flatMap { command -> command.values.filter(isWanted).map { value -> command to value } }
        return wanted.associate { [command, value] ->
            value to resolving.resolved(command, value, isPrompting = isPrompting)
        }
    }

    private fun commandWarnings(): List<String> = line.path.mapNotNull { command ->
        command.texts.deprecation?.let { advice ->
            deprecationWarning(name = commandLabel(command.path), advice = advice, wording = wording)
        }
    }

    private fun missingValue(command: CommandSpec, spec: ValueSpec<*, *>): String {
        val name = shown(spec.displayName)
        val variable = command.variableOf(spec)
        val argument = wording.text(Message.MISSING_ARGUMENT, "argument" to name).takeIf { spec.kind.isArgument }
        val everywhere = variable?.let { found -> missingEverywhere(name, found) }
        return argument ?: everywhere ?: wording.text(Message.MISSING_OPTION, "option" to name)
    }

    private fun missingEverywhere(name: String, variable: String): String =
        wording.text(Message.MISSING_OPTION_AND_VARIABLE, "option" to name, "variable" to shown(variable))
}
