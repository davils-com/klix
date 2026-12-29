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
import com.davils.klix.core.Message
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.arguments.conversion.ChoiceConverter
import com.davils.kore.core.arguments.conversion.ConversionException
import com.davils.kore.core.failure.attempted
import com.davils.kore.core.failure.isolated
import com.davils.kore.core.text.SafeText
import com.davils.kore.core.validation.validate

internal class ValueConverting(private val wording: Wording) {
    suspend fun <T : Any> converted(spec: ValueSpec<T, *>, texts: List<String>, origin: String?): Converted<T> {
        val pieces = split(spec, texts)
        if (pieces.size > Limits.MAX_REPEATS) return Converted(values = emptyList(), problems = listOf(tooMany(spec)))
        val judged = pieces.map { text -> judged(spec, text, origin) }
        val values = judged.flatMap { one -> one.values }
        val problems = judged.flatMap { one -> one.problems }
        val collective = values.takeIf { problems.isEmpty() }?.let { found -> spec.rules.collective(found, wording) }
        return Converted(
            values = values,
            problems = problems + listOfNotNull(collective?.let { problem -> concealed(spec, problem, origin) }),
            warnings = judged.flatMap { one -> one.warnings },
        )
    }

    fun <T : Any> read(spec: ValueSpec<T, *>, text: String): Converted<T> {
        val result = isolated { spec.converter.convert(text) }
        val value = result.getOrNull()
        if (value == null) {
            val reason = conversionReason(spec, text, result.exceptionOrNull())
            return Converted(values = emptyList(), problems = listOf(reason))
        }
        return ruled(spec, value)
    }

    suspend fun <T : Any> checkProblem(spec: ValueSpec<T, *>, value: T): String? {
        val failing = spec.rules.checks.firstNotNullOfOrNull { check ->
            val outcome = attempted { check.isMet(value) }
            val reason = check.problem.takeIf { outcome.isSuccess } ?: wording.text(Message.NOT_ALLOWED)
            reason.takeUnless { outcome.getOrDefault(false) }
        }
        return failing?.let(::declared)
    }

    private suspend fun <T : Any> judged(spec: ValueSpec<T, *>, text: String, origin: String?): Converted<T> {
        val read = read(spec, text)
        val unmet = read.values.firstNotNullOfOrNull { value -> checkProblem(spec, value) }
        val reasons = read.problems.ifEmpty { listOfNotNull(unmet) }
        return Converted(
            values = read.values.takeIf { reasons.isEmpty() }.orEmpty(),
            problems = reasons.map { reason -> invalid(spec = spec, text = text, reason = reason, origin = origin) },
            warnings = read.warnings.filter { reasons.isEmpty() }.map { warning ->
                wording.text(Message.VALUE_WARNING, "name" to shown(spec.displayName), "reason" to warning)
            },
        )
    }

    private fun <T : Any> ruled(spec: ValueSpec<T, *>, value: T): Converted<T> {
        val refusal = Converted(values = emptyList<T>(), problems = listOf(wording.text(Message.NOT_ALLOWED)))
        val validated = isolated { RuledValue(value, spec.rules.rules).validate(subject = spec.displayName) }
        val report = validated.getOrNull() ?: return refusal
        val isSensitive = spec.details.isSensitive
        val told = Converted(
            values = listOf(value).filter { report.isValid },
            problems = report.errors.map { violation -> declared(violation.message) },
            warnings = report.warnings.filterNot { isSensitive }.map { violation -> declared(violation.message) },
        )
        return refusal.takeIf { isSensitive && !report.isValid } ?: told
    }

    private fun conversionReason(spec: ValueSpec<*, *>, text: String, failure: Throwable?): String {
        val unreadable = wording.text(Message.UNREADABLE, "type" to SafeText.text(spec.typeName))
        if (spec.details.isSensitive) return unreadable
        val isNoPair = spec.kind == ValueKind.PAIRS && !isPair(text)
        val refusal = failure as? ConversionException
        val given = refusal?.message.orEmpty()
        val told = SafeText.text(given).takeIf { given.isNotEmpty() } ?: unreadable
        return wording.text(Message.NO_PAIR).takeIf { isNoPair } ?: told
    }

    private fun invalid(spec: ValueSpec<*, *>, text: String, reason: String, origin: String?): String {
        val isSensitive = spec.details.isSensitive
        val message = Message.INVALID_VALUE.takeIf { origin == null } ?: Message.INVALID_VALUE_FROM
        val problem = wording.text(
            message,
            "name" to shown(spec.displayName),
            "value" to (SafeText.REDACTED.takeIf { isSensitive } ?: shown(text)),
            "reason" to reason,
            "origin" to origin.orEmpty(),
        )
        val choices = (spec.converter as? ChoiceConverter<*>)?.choices.takeUnless { isSensitive }
        return withSuggestion(problem = problem, token = text, candidates = choices.orEmpty(), wording = wording)
    }

    private fun concealed(spec: ValueSpec<*, *>, problem: String, origin: String?): String {
        val isTelling = spec.kind == ValueKind.PAIRS && spec.details.isSensitive
        if (!isTelling) return problem
        return invalid(spec = spec, text = "", reason = wording.text(Message.NOT_ALLOWED), origin = origin)
    }

    private fun tooMany(spec: ValueSpec<*, *>): String =
        wording.text(Message.TOO_MANY_VALUES, "name" to shown(spec.displayName), "limit" to Limits.MAX_REPEATS)
}

private fun split(spec: ValueSpec<*, *>, texts: List<String>): List<String> {
    val delimiter = spec.details.origins.delimiter ?: return texts
    return texts.flatMap { text -> text.split(delimiter, limit = Limits.MAX_REPEATS + 1) }
}
