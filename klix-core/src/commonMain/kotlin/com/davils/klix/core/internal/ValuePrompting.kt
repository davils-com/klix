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

internal suspend fun <T : Any, R> promptedValue(spec: ValueSpec<T, R>, terminal: Terminal) {
    val texts = answerOf(spec = spec, question = spec.details.question.orEmpty(), terminal = terminal)
    spec.bind(valuesOf(spec, texts))
}

private suspend fun answerOf(spec: ValueSpec<*, *>, question: String, terminal: Terminal): List<String> {
    val choices = (spec.converter as? ChoiceConverter<*>)?.choices
    if (spec.kind == ValueKind.FLAG) return confirmed(question, terminal)
    return chosenOrTyped(
        spec = spec,
        question = question,
        choices = choices.takeUnless { spec.details.isSensitive },
        terminal = terminal,
    )
}

private suspend fun chosenOrTyped(
    spec: ValueSpec<*, *>,
    question: String,
    choices: List<String>?,
    terminal: Terminal,
): List<String> {
    if (choices == null) return typed(spec, question, terminal)
    return chosen(spec = spec, question = question, choices = choices, terminal = terminal)
}

private suspend fun chosen(
    spec: ValueSpec<*, *>,
    question: String,
    choices: List<String>,
    terminal: Terminal,
): List<String> {
    if (spec.kind == ValueKind.MULTIPLE) return multiSelected(question, choices, terminal)
    val defaultText = defaultTextOf(spec)
    val cursor = choices.indexOfFirst { choice -> choice == defaultText }.coerceAtLeast(0)
    val index = asked(terminal, SelectPrompt(question = question, choices = choices, cursor = cursor))
    return listOf(choices[index])
}

private suspend fun confirmed(question: String, terminal: Terminal): List<String> {
    val isYes = asked(terminal, ConfirmPrompt(question = question, default = false))
    return listOf(isYes.toString())
}

private suspend fun multiSelected(question: String, choices: List<String>, terminal: Terminal): List<String> {
    val indices = asked(terminal, MultiSelectPrompt(question = question, choices = choices, chosen = emptySet()))
    return indices.map { index -> choices[index] }
}

private suspend fun typed(spec: ValueSpec<*, *>, question: String, terminal: Terminal): List<String> {
    val prompt = TextPrompt(
        question = question,
        isHidden = spec.details.isSensitive,
        default = defaultTextOf(spec),
    ) { answer -> problemOf(spec, answer) }
    return listOf(asked(terminal, prompt))
}

private fun problemOf(spec: ValueSpec<*, *>, answer: String): String? {
    if (answer.isEmpty() || answer == defaultTextOf(spec)) {
        return EMPTY_ANSWER.takeIf { answer.isEmpty() && spec.kind.isRequired }
    }
    val failure = isolated { spec.converter.convert(answer) }.exceptionOrNull()
    return failure?.let { found -> reasonOf(spec, found) }
}

private fun reasonOf(spec: ValueSpec<*, *>, failure: Throwable): String {
    val reason = (failure as? ConversionException)?.message.takeUnless { spec.details.isSensitive }
    return reason ?: "could not be read as ${spec.converter.typeName}"
}

private fun <T : Any> valuesOf(spec: ValueSpec<T, *>, texts: List<String>): List<T> {
    val defaultText = defaultTextOf(spec)
    val given = texts.filterNot { text -> text.isEmpty() && text != defaultText }
    return given.map { text -> spec.default.takeIf { text == defaultText } ?: convertedAnswer(spec, text) }
}

private fun <T : Any> convertedAnswer(spec: ValueSpec<T, *>, text: String): T =
    isolated { spec.converter.convert(text) }.getOrThrow()

private fun defaultTextOf(spec: ValueSpec<*, *>): String? = spec.default?.toString()
