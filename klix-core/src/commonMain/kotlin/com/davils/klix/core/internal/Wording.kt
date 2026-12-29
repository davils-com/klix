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

private const val OPENING: Char = '{'
private const val CLOSING: Char = '}'
private const val BRACES: Int = 2

internal class Wording(private val translations: Map<Message, String> = emptyMap()) {
    fun text(message: Message, vararg values: Pair<String, Any>): String {
        val template = translations[message] ?: message.text
        val byName = values.associate { [name, value] -> name to value.toString() }
        return filled(template, byName)
    }

    private fun filled(template: String, values: Map<String, String>): String = buildString {
        var index = 0
        while (index < template.length) {
            val name = placeholderAt(template, index).orEmpty()
            val value = values[name]
            append(value ?: template[index])
            index += (name.length + BRACES).takeIf { value != null } ?: 1
        }
    }
}

internal fun placeholdersOf(template: String): Set<String> =
    template.indices.mapNotNull { index -> placeholderAt(template, index) }.toSet()

private fun placeholderAt(template: String, index: Int): String? {
    if (template[index] != OPENING) return null
    val rest = template.drop(index + 1)
    return rest.substringBefore(CLOSING).takeIf { CLOSING in rest }
}
