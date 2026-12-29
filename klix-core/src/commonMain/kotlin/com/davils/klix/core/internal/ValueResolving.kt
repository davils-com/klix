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

import com.davils.klix.core.Limits
import com.davils.klix.core.Message
import com.davils.klix.core.ValueSource
import com.davils.klix.core.ValueSourceKey
import com.davils.kore.core.failure.attempted
import com.davils.kore.core.failure.isolated

private const val UNNAMED_SOURCE: String = "source"

internal class ValueResolving(
    private val line: CommandLine,
    private val environment: Map<String, String>,
    private val settings: TreeSettings,
) {
    private val wording: Wording = settings.wording
    private val converting: ValueConverting = ValueConverting(wording)
    private val failedSources: MutableSet<ValueSource> = mutableSetOf()

    suspend fun <T : Any, R> resolved(
        command: CommandSpec,
        spec: ValueSpec<T, R>,
        isPrompting: Boolean,
    ): ResolvedValue {
        val given = fromCommandLine(command, spec) ?: fromVariable(command, spec) ?: fromSources(command, spec)
        return given ?: withoutValue(spec, isAsking = isPrompting && spec.details.question != null)
    }

    private suspend fun <T : Any, R> fromCommandLine(command: CommandSpec, spec: ValueSpec<T, R>): ResolvedValue? {
        val raw = line.raw[spec] ?: return null
        val subject = spec.takeUnless { spec in line.concealed } ?: spec.concealed()
        val implied = spec.fallbacks.implied.takeIf { spec in line.implied }
        val converted = implied?.let { value -> Converted(values = listOf(value), problems = emptyList()) }
            ?: converting.converted(subject, texts = textsOf(spec, raw), origin = null)
        val exposure = exposureWarning(command, spec).takeIf { implied == null }
        return given(spec, converted, warnings = listOfNotNull(exposure))
    }

    private suspend fun <T : Any, R> fromVariable(command: CommandSpec, spec: ValueSpec<T, R>): ResolvedValue? {
        val variable = command.variableOf(spec)
        val raw = variable?.let(environment::get).orEmpty()
        if (variable == null || raw.isEmpty()) return null
        val name = "variable" to shown(variable)
        val tooLong = wording.text(Message.VARIABLE_TOO_LONG, name, "limit" to Limits.MAX_ARGUMENT_LENGTH)
        val refused = refused(spec, tooLong).takeIf { raw.length > Limits.MAX_ARGUMENT_LENGTH }
        return refused ?: fromText(spec, raw, origin = wording.text(Message.ENVIRONMENT_VARIABLE, name))
    }

    private suspend fun <T : Any, R> fromText(spec: ValueSpec<T, R>, text: String, origin: String): ResolvedValue =
        given(spec, converting.converted(spec, texts = listOf(text), origin = origin))

    private suspend fun <T : Any, R> fromSources(command: CommandSpec, spec: ValueSpec<T, R>): ResolvedValue? {
        if (!spec.isSourced) return null
        val key = ValueSourceKey(command = command.path.drop(1), option = spec.displayName)
        val sources = settings.sources.filterNot { source -> source in failedSources }
        return sources.firstNotNullOfOrNull { source -> fromSource(source, key, spec) }
    }

    private suspend fun <T : Any, R> fromSource(
        source: ValueSource,
        key: ValueSourceKey,
        spec: ValueSpec<T, R>,
    ): ResolvedValue? {
        val read = attempted { source.read(key)?.take(Limits.MAX_REPEATS + 1) }
        val texts = read.getOrNull().orEmpty()
        val name = "source" to shown(isolated { source.name }.getOrDefault(UNNAMED_SOURCE))
        val option = "option" to shown(spec.displayName)
        if (read.isFailure) failedSources += source
        val problem = listOfNotNull(
            Message.SOURCE_FAILED.takeIf { read.isFailure },
            Message.SOURCE_TOO_LARGE.takeIf { isTooLarge(spec, texts) },
        ).firstOrNull()
        val refused = problem?.let { message -> refused(spec, wording.text(message, name, option)) }
        val origin = wording.text(Message.VALUE_SOURCE, name)
        return refused ?: texts.takeIf { it.isNotEmpty() }?.let { found ->
            given(spec, converting.converted(spec, found, origin))
        }
    }

    private fun <T : Any, R> withoutValue(spec: ValueSpec<T, R>, isAsking: Boolean): ResolvedValue {
        val values = listOfNotNull(spec.default)
        val origin = listOfNotNull(
            ValueOrigin.AWAITED.takeIf { isAsking },
            ValueOrigin.DERIVED.takeIf { spec.kind == ValueKind.DERIVED },
        ).firstOrNull() ?: ValueOrigin.DEFAULT
        return ResolvedValue(spec = spec, values = values, origin = origin) { spec.bind(values) }
    }

    private fun <T : Any, R> given(
        spec: ValueSpec<T, R>,
        converted: Converted<T>,
        warnings: List<String> = emptyList(),
    ): ResolvedValue = ResolvedValue(
        spec = spec,
        values = converted.values,
        problems = converted.problems,
        warnings = warnings + converted.warnings + listOfNotNull(deprecationOf(spec)),
        origin = ValueOrigin.GIVEN,
    ) { spec.bind(converted.values) }

    private fun deprecationOf(spec: ValueSpec<*, *>): String? = spec.details.presentation.deprecation
        ?.let { advice -> deprecationWarning(name = shown(spec.displayName), advice = advice, wording = wording) }

    private fun exposureWarning(command: CommandSpec, spec: ValueSpec<*, *>): String? {
        val variable = command.variableOf(spec) ?: return null
        val option = "option" to shown(spec.displayName)
        val warning = wording.text(Message.EXPOSED, option, "variable" to shown(variable))
        return warning.takeIf { spec.details.isSensitive }
    }
}

private fun refused(spec: ValueSpec<*, *>, problem: String): ResolvedValue =
    ResolvedValue(spec = spec, problems = listOf(problem), origin = ValueOrigin.GIVEN)

private fun textsOf(spec: ValueSpec<*, *>, raw: List<String>): List<String> = when (spec.kind) {
    ValueKind.FLAG -> listOf((raw.first() !in spec.negatedNames).toString())

    ValueKind.COUNTED -> listOf(raw.size.toString())

    ValueKind.CHOSEN -> raw.take(1)

    ValueKind.ARGUMENT,
    ValueKind.OPTIONAL_ARGUMENT,
    ValueKind.ARGUMENTS,
    ValueKind.REQUIRED,
    ValueKind.DEFAULTED,
    ValueKind.OPTIONAL,
    ValueKind.MULTIPLE,
    ValueKind.PAIRS,
    ValueKind.SEVERAL,
    ValueKind.DERIVED,
    -> raw
}

private fun isTooLarge(spec: ValueSpec<*, *>, texts: List<String>): Boolean {
    val limit = Limits.MAX_REPEATS.takeIf { spec.kind.isRepeatable && spec.kind.isTakingValue } ?: 1
    return texts.size > limit || texts.any { text -> text.length > Limits.MAX_ARGUMENT_LENGTH }
}
