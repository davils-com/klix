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

import com.davils.klix.core.declaration.ValueHandle
import com.davils.kore.core.arguments.conversion.Converter
import com.davils.kore.core.failure.isolated

private const val UNNAMED_TYPE: String = "value"

internal class ValueSpec<T : Any, R>(
    private val shape: ValueShape,
    val converter: Converter<T>,
    val fallbacks: Fallbacks<T>,
    val rules: ValueRules<T>,
    val details: ValueDetails,
    private val handle: ValueHandle<R>,
    private val shaping: (List<T>) -> R,
) {
    val kind: ValueKind = shape.kind
    val names: List<String> = shape.names.toList()
    val count: IntRange = shape.count
    val default: T? get() = fallbacks.default
    val displayName: String get() = handle.name
    val negatedNames: List<String> =
        names.filter { name -> details.origins.isNegatable && isLongName(name) }.map { name -> negated(name) }
    val allNames: List<String> = names + negatedNames

    val isSourced: Boolean get() = !kind.isArgument && kind != ValueKind.SEVERAL
    val usageName: String get() = displayName + "...".takeIf { kind == ValueKind.ARGUMENTS }.orEmpty()
    val isShownRepeatable: Boolean get() = kind.isRepeatable && kind != ValueKind.FLAG && kind != ValueKind.CHOSEN
    private val isWanting: Boolean get() = kind == ValueKind.ARGUMENTS && count.first > 0
    val isNeeded: Boolean get() = kind.isRequired || isWanting
    val typeName: String get() = isolated { converter.typeName }.getOrDefault(UNNAMED_TYPE)
    val defaultText: String? get() = default?.let { value -> isolated { value.toString() }.getOrNull() }

    fun meaningOf(name: String): Any? {
        if (kind == ValueKind.CHOSEN) return converter.convert(name)
        return (name in negatedNames).takeIf { kind == ValueKind.FLAG }
    }

    fun concealed(): ValueSpec<T, R> = ValueSpec(
        shape = shape,
        converter = converter,
        fallbacks = fallbacks,
        rules = rules,
        details = details.concealed(),
        handle = handle,
        shaping = shaping,
    )

    fun bind(values: List<T>) {
        handle.bind(shaping(values))
    }

    fun bindDerived() {
        bind(listOfNotNull(fallbacks.derivation?.invoke()))
    }

    fun withhold() {
        handle.withhold()
    }
}

private fun negated(name: String): String = NEGATION_PREFIX + name.removePrefix(LONG_PREFIX)
