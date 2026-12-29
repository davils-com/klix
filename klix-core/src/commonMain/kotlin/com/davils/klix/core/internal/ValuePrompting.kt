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
import com.davils.klix.core.Terminal
import com.davils.kore.core.arguments.conversion.ChoiceConverter

private val omittableKinds: Set<ValueKind> = setOf(ValueKind.OPTIONAL, ValueKind.OPTIONAL_ARGUMENT)

internal class ValuePrompting(
    private val terminal: Terminal,
    private val wording: Wording,
    private val reporting: Reporting,
) {
    private val converting: ValueConverting = ValueConverting(wording)

    suspend fun <T : Any, R> answer(spec: ValueSpec<T, R>) {
        val asking = spec.details.asking ?: return
        val choices = (spec.converter as? ChoiceConverter<*>)?.choices.takeUnless { spec.details.isSensitive }
        val isTyped = spec.kind != ValueKind.FLAG && choices == null
        if (isTyped) return spec.bind(typed(spec, asking))
        spec.bind(chosen(spec, asking.text, choices.orEmpty()))
    }

    private suspend fun <T : Any> chosen(spec: ValueSpec<T, *>, question: String, choices: List<String>): List<T> {
        while (true) {
            val texts = chosenTexts(spec, question, choices)
            val converted = converting.converted(spec, texts, origin = null)
            if (converted.problems.isEmpty()) return converted.values
            converted.problems.forEach(reporting::writeProblem)
        }
    }

    private suspend fun chosenTexts(spec: ValueSpec<*, *>, question: String, choices: List<String>): List<String> {
        if (spec.kind == ValueKind.FLAG) return listOf(confirmed(question).toString())
        return selected(spec, question, choices)
    }

    private suspend fun confirmed(question: String): Boolean =
        asked(terminal, ConfirmPrompt(question = question, default = false, wording = wording), wording)

    private suspend fun severalSelected(question: String, choices: List<String>): List<String> {
        val prompt = MultiSelectPrompt(question = question, choices = choices, chosen = emptySet(), wording = wording)
        return asked(terminal, prompt, wording).map { index -> choices[index] }
    }

    private suspend fun selected(spec: ValueSpec<*, *>, question: String, choices: List<String>): List<String> {
        if (spec.kind == ValueKind.MULTIPLE) return severalSelected(question, choices)
        val isOmittable = spec.kind in omittableKinds
        val shown = choices + listOfNotNull(wording.text(Message.NO_CHOICE).takeIf { isOmittable })
        val start = shown.lastIndex.takeIf { isOmittable } ?: choices.indexOfFirst { text -> isDefault(spec, text) }
        val prompt = SelectPrompt(
            question = question,
            choices = shown,
            cursor = start.coerceAtLeast(0),
            wording = wording,
        )
        return listOfNotNull(choices.getOrNull(asked(terminal, prompt, wording)))
    }

    private suspend fun <T : Any> typed(spec: ValueSpec<T, *>, asking: ValueQuestion): List<T> {
        var problem: String? = null
        while (true) {
            var accepted: List<T> = emptyList()
            var isSkipped = false
            val prompt = TextPrompt(
                question = asking.text,
                isHidden = spec.details.isSensitive,
                default = spec.defaultText,
                problem = problem,
                wording = wording,
            ) { input ->
                isSkipped = input.isEmpty()
                problemOf(spec, input) { values -> accepted = values }
            }
            val text = asked(terminal, prompt, wording)
            if (isSkipped) return accepted
            problem = repetitionProblem(spec, asking, text) ?: checkProblem(spec, accepted)
            if (problem == null) return accepted
        }
    }

    private suspend fun <T : Any> checkProblem(spec: ValueSpec<T, *>, accepted: List<T>): String? {
        val value = accepted.singleOrNull() ?: return null
        return converting.checkProblem(spec, value)
    }

    private fun <T : Any> isDefault(spec: ValueSpec<T, *>, text: String): Boolean {
        val default = spec.default ?: return false
        val written = converting.read(spec, default.toString())
        val converted = converting.read(spec, text)
        return converted.values.any { value -> value == default || value in written.values }
    }

    private suspend fun repetitionProblem(spec: ValueSpec<*, *>, asking: ValueQuestion, text: String): String? {
        val question = asking.repeated ?: return null
        val prompt = TextPrompt(
            question = question,
            isHidden = spec.details.isSensitive,
            default = null,
            wording = wording,
        ) { null }
        val isSame = asked(terminal, prompt, wording) == text
        return wording.text(Message.ANSWERS_DIFFER).takeUnless { isSame }
    }

    private fun <T : Any> problemOf(spec: ValueSpec<T, *>, input: String, accepting: (List<T>) -> Unit): String? {
        if (input.isEmpty()) {
            accepting(listOfNotNull(spec.default))
            return wording.text(Message.ANSWER_NEEDED).takeIf { spec.kind.isRequired }
        }
        val read = converting.read(spec, input)
        accepting(read.values)
        return read.problems.firstOrNull()
    }
}
