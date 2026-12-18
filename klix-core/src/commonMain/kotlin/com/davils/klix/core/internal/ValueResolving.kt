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
import com.davils.kore.core.arguments.conversion.ConversionException
import com.davils.kore.core.failure.isolated
import com.davils.kore.core.text.SafeText

private const val FLAG_TEXT: String = "true"
private const val ARGUMENT_NOUN: String = "argument"
private const val OPTION_NOUN: String = "option"

internal fun <T : Any, R> resolved(
    spec: ValueSpec<T, R>,
    given: List<String>?,
    environment: Map<String, String>,
    isPrompting: Boolean,
): ResolvedValue {
    if (given != null) return fromCommandLine(spec, given)
    val isAsking = isPrompting && spec.details.question != null
    return fromEnvironment(spec = spec, environment = environment, isAsking = isAsking)
}

private fun <T : Any, R> fromEnvironment(
    spec: ValueSpec<T, R>,
    environment: Map<String, String>,
    isAsking: Boolean,
): ResolvedValue {
    val variable = spec.details.environmentVariable ?: return fromDefault(spec, isAsking)
    return fromVariable(spec = spec, variable = variable, raw = environment[variable], isAsking = isAsking)
}

private fun <T : Any, R> fromVariable(
    spec: ValueSpec<T, R>,
    variable: String,
    raw: String?,
    isAsking: Boolean,
): ResolvedValue {
    if (raw.isNullOrEmpty()) return fromDefault(spec, isAsking)
    val overlong = "the environment variable ${shown(variable)} is longer than ${Limits.MAX_ARGUMENT_LENGTH} characters"
    return refused(overlong).takeIf { raw.length > Limits.MAX_ARGUMENT_LENGTH }
        ?: converted(spec = spec, texts = listOf(raw), origin = environmentOrigin(variable))
}

private fun refused(problem: String): ResolvedValue = ResolvedValue(
    problems = listOf(problem),
    warnings = emptyList(),
) {}

private fun <T : Any, R> fromCommandLine(spec: ValueSpec<T, R>, given: List<String>): ResolvedValue {
    val texts = given.takeUnless { spec.kind == ValueKind.FLAG } ?: listOf(FLAG_TEXT)
    val converted = converted(spec = spec, texts = texts, origin = "")
    return ResolvedValue(
        problems = converted.problems,
        warnings = listOfNotNull(exposureWarning(spec)),
        isSkippingPrompts = converted.isSkippingPrompts,
        binding = converted::bind,
    )
}

private fun <T : Any, R> converted(spec: ValueSpec<T, R>, texts: List<String>, origin: String): ResolvedValue {
    val results = texts.map { raw -> raw to isolated { spec.converter.convert(raw) } }
    val problems = results.mapNotNull { (raw, result) ->
        result.exceptionOrNull()?.let { failure ->
            invalidValue(
                spec = spec,
                raw = raw,
                failure = failure,
                origin = origin,
            )
        }
    }
    val values = results.mapNotNull { (_, result) -> result.getOrNull() }
    val isSkippingPrompts = spec.details.isSkippingPrompts && values.singleOrNull() == true
    return ResolvedValue(problems = problems, warnings = emptyList(), isSkippingPrompts = isSkippingPrompts) {
        spec.bind(values)
    }
}

private fun <T : Any, R> fromDefault(spec: ValueSpec<T, R>, isAsking: Boolean): ResolvedValue {
    if (isAsking) return ResolvedValue(problems = emptyList(), warnings = emptyList(), isAwaitingAnswer = true) {}
    val values = listOfNotNull(spec.default)
    return ResolvedValue(problems = listOfNotNull(missingValue(spec)), warnings = emptyList()) { spec.bind(values) }
}

private fun environmentOrigin(variable: String): String = " in the environment variable ${shown(variable)}"

private fun invalidValue(spec: ValueSpec<*, *>, raw: String, failure: Throwable, origin: String): String {
    val subject = "invalid value for ${shown(spec.displayName)}$origin:"
    if (spec.details.isSensitive) return "$subject ${SafeText.REDACTED} ${unreadable(spec)}"
    val reason = (failure as? ConversionException)?.run { SafeText.text(message) }
    val choices = (spec.converter as? ChoiceConverter<*>)?.choices.orEmpty()
    return withSuggestion(
        message = "$subject ${shown(raw)} ${reason ?: unreadable(spec)}",
        token = raw,
        candidates = choices,
    )
}

private fun unreadable(spec: ValueSpec<*, *>): String = "could not be read as ${SafeText.text(spec.converter.typeName)}"

private fun missingValue(spec: ValueSpec<*, *>): String? {
    val noun = ARGUMENT_NOUN.takeIf { spec.kind.isArgument } ?: OPTION_NOUN
    val variable = spec.details.environmentVariable
    val unset = variable?.let { name -> " and its environment variable ${shown(name)} is not set" }.orEmpty()
    return "missing $noun ${shown(spec.displayName)}$unset".takeIf { spec.kind.isRequired }
}

private fun exposureWarning(spec: ValueSpec<*, *>): String? {
    val variable = spec.details.environmentVariable ?: return null
    val warning = "${shown(spec.displayName)} was given on the command line, where other users of this machine can " +
        "see it; prefer the environment variable ${shown(variable)}"
    return warning.takeIf { spec.details.isSensitive }
}
