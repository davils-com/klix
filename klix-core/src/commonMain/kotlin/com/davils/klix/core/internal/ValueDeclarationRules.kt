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
import com.davils.kore.core.arguments.conversion.ChoiceConverter

private val splittableKinds: Set<ValueKind> = setOf(ValueKind.MULTIPLE, ValueKind.ARGUMENTS)
private val impliableKinds: Set<ValueKind> =
    setOf(ValueKind.REQUIRED, ValueKind.DEFAULTED, ValueKind.OPTIONAL, ValueKind.DERIVED)

internal fun valueProblems(command: CommandSpec): List<String> {
    val label = "Command ${commandLabel(command.path)}"
    return command.values.flatMap { value ->
        val name = shown(value.displayName)
        countProblems(label, name, value) + settingProblems(label, name, value) + questionProblems(label, name, value)
    }
}

private fun countProblems(label: String, name: String, value: ValueSpec<*, *>): List<String> {
    val least = 2.takeIf { value.kind == ValueKind.SEVERAL } ?: 0
    val isSound = value.count.first in least..value.count.last && value.count.last in 1..Limits.MAX_REPEATS
    return listOfNotNull(
        "$label declares $name with the count ${value.count}, which is not within $least..${Limits.MAX_REPEATS}"
            .takeUnless { isSound },
    )
}

private fun settingProblems(label: String, name: String, value: ValueSpec<*, *>): List<String> {
    val [presentation, origins] = value.details.run { presentation to origins }
    val isEmptyDelimiter = origins.delimiter?.isEmpty() == true
    val isArgument = value.kind.isArgument
    return listOfNotNull(
        "$label declares $name as negatable, which only a flag may"
            .takeIf { origins.isNegatable && value.kind != ValueKind.FLAG },
        "$label splits $name, which only a value that may be repeated allows"
            .takeIf { origins.delimiter != null && value.kind !in splittableKinds },
        "$label splits $name at an empty delimiter".takeIf { isEmptyDelimiter },
        "$label declares an implied value for $name, which only an option with one value may have"
            .takeIf { value.fallbacks.implied != null && value.kind !in impliableKinds },
        "$label lets $name take unknown options, which only an argument with several values may"
            .takeIf { origins.isTakingUnknown && value.kind != ValueKind.ARGUMENTS },
        "$label puts the argument $name into a group, which only options may be in"
            .takeIf { isArgument && presentation.group != null },
        "$label declares the argument $name as deprecated, which only an option may be"
            .takeIf { isArgument && presentation.deprecation != null },
        "$label lets the argument $name read the environment, which only options may"
            .takeIf { isArgument && origins.variable != null },
        "$label lets $name read the environment, which an option with several values at once may not"
            .takeIf { value.kind == ValueKind.SEVERAL && origins.variable != null },
        "$label declares $name as skipping prompts, which only a flag may"
            .takeIf { value.details.isSkippingPrompts && value.kind != ValueKind.FLAG },
    )
}

private fun questionProblems(label: String, name: String, value: ValueSpec<*, *>): List<String> {
    val asking = value.details.asking ?: return emptyList()
    val questions = listOfNotNull(asking.text, asking.repeated)
    val isChoice = value.converter is ChoiceConverter<*> && !value.details.isSensitive
    val isTyped = value.kind != ValueKind.FLAG && !isChoice
    return listOfNotNull(
        "$label declares an empty question for $name".takeIf { questions.any { question -> question.isBlank() } },
        "$label lets $name prompt, which a multiple value may only with choices and when not sensitive"
            .takeIf { value.kind == ValueKind.MULTIPLE && !isChoice },
        "$label lets $name prompt, which a value of its kind may not".takeUnless { value.kind.isPromptable },
        "$label declares a question for $name, which skips prompts".takeIf { value.details.isSkippingPrompts },
        "$label declares a question for $name, a sensitive flag, whose answer would show"
            .takeIf { value.kind == ValueKind.FLAG && value.details.isSensitive },
        "$label repeats the question for $name, which is chosen and not typed"
            .takeIf { asking.repeated != null && !isTyped },
    )
}
