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

import com.davils.klix.core.Terminal
import com.davils.kore.core.arguments.conversion.ChoiceConverter
import com.davils.kore.core.arguments.conversion.ConversionException
import com.davils.kore.core.failure.isolated

internal const val EMPTY_ANSWER: String = "enter a value"

private const val NO_CHOICE: String = "(none)"

private val omittableKinds: Set<ValueKind> = setOf(ValueKind.OPTIONAL, ValueKind.OPTIONAL_ARGUMENT)

internal suspend fun <T : Any, R> promptedValue(spec: ValueSpec<T, R>, terminal: Terminal) {
    spec.bind(answerOf(spec = spec, question = spec.details.question.orEmpty(), terminal = terminal))
}

private suspend fun <T : Any> answerOf(spec: ValueSpec<T, *>, question: String, terminal: Terminal): List<T> {
    val choices = (spec.converter as? ChoiceConverter<*>)?.choices
    if (spec.kind == ValueKind.FLAG) return convertedAll(spec, confirmed(question, terminal))
    return chosenOrTyped(
        spec = spec,
        question = question,
        choices = choices.takeUnless { spec.details.isSensitive },
        terminal = terminal,
    )
}

private suspend fun <T : Any> chosenOrTyped(
    spec: ValueSpec<T, *>,
    question: String,
    choices: List<String>?,
    terminal: Terminal,
): List<T> {
    if (choices == null) return typed(spec, question, terminal)
    return convertedAll(spec, chosen(spec = spec, question = question, choices = choices, terminal = terminal))
}

private suspend fun chosen(
    spec: ValueSpec<*, *>,
    question: String,
    choices: List<String>,
    terminal: Terminal,
): List<String> {
    if (spec.kind == ValueKind.MULTIPLE) return multiSelected(question, choices, terminal)
    return selected(spec = spec, question = question, choices = choices, terminal = terminal)
}

private suspend fun selected(
    spec: ValueSpec<*, *>,
    question: String,
    choices: List<String>,
    terminal: Terminal,
): List<String> {
    val isOmittable = spec.kind in omittableKinds
    val shown = choices + listOfNotNull(NO_CHOICE.takeIf { isOmittable })
    val defaultText = defaultTextOf(spec)
    val start = shown.lastIndex.takeIf { isOmittable } ?: choices.indexOfFirst { choice -> choice == defaultText }
    val index = asked(terminal, SelectPrompt(question = question, choices = shown, cursor = start.coerceAtLeast(0)))
    return listOfNotNull(choices.getOrNull(index))
}

private suspend fun confirmed(question: String, terminal: Terminal): List<String> {
    val isYes = asked(terminal, ConfirmPrompt(question = question, default = false))
    return listOf(isYes.toString())
}

private suspend fun multiSelected(question: String, choices: List<String>, terminal: Terminal): List<String> {
    val indices = asked(terminal, MultiSelectPrompt(question = question, choices = choices, chosen = emptySet()))
    return indices.map { index -> choices[index] }
}

private suspend fun <T : Any> typed(spec: ValueSpec<T, *>, question: String, terminal: Terminal): List<T> {
    var accepted: List<T> = emptyList()
    val prompt = TextPrompt(
        question = question,
        isHidden = spec.details.isSensitive,
        default = defaultTextOf(spec),
    ) { input -> problemOf(spec = spec, input = input) { values -> accepted = values } }
    asked(terminal, prompt)
    return accepted
}

private fun <T : Any> problemOf(spec: ValueSpec<T, *>, input: String, accepting: (List<T>) -> Unit): String? {
    if (input.isEmpty()) return emptyProblemOf(spec, accepting)
    val result = isolated { spec.converter.convert(input) }
    result.onSuccess { value -> accepting(listOf(value)) }
    return result.exceptionOrNull()?.let { failure -> reasonOf(spec, failure) }
}

private fun <T : Any> emptyProblemOf(spec: ValueSpec<T, *>, accepting: (List<T>) -> Unit): String? {
    accepting(listOfNotNull(spec.default))
    return EMPTY_ANSWER.takeIf { spec.kind.isRequired }
}

private fun reasonOf(spec: ValueSpec<*, *>, failure: Throwable): String {
    val reason = (failure as? ConversionException)?.message.takeUnless { spec.details.isSensitive }
    return reason ?: "could not be read as ${spec.converter.typeName}"
}

private fun <T : Any> convertedAll(spec: ValueSpec<T, *>, texts: List<String>): List<T> =
    texts.map { text -> isolated { spec.converter.convert(text) }.getOrThrow() }

private fun defaultTextOf(spec: ValueSpec<*, *>): String? = spec.default?.toString()
