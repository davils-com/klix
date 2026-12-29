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

import com.davils.klix.core.ArgumentFileReader
import com.davils.klix.core.ValueSource

private const val DASH: Char = '-'
private const val UNDERSCORE: Char = '_'

internal class TreeSettings {
    val sources: MutableList<ValueSource> = mutableListOf()
    var wording: Wording = Wording()
    var environmentPrefix: String? = null
    var argumentFileReader: ArgumentFileReader? = null
    var isIgnoringCase: Boolean = false
    var isCompleting: Boolean = false

    fun variableOf(path: List<String>, value: ValueSpec<*, *>): String? {
        val origins = value.details.origins
        val derived = environmentPrefix?.let { prefix -> derivedVariable(prefix, path, value) }
        return origins.variable ?: derived.takeIf { value.isSourced && !origins.isEnvironmentRefused }
    }

    fun normalized(name: String): String = name.lowercase().takeIf { isIgnoringCase } ?: name

    private fun derivedVariable(prefix: String, path: List<String>, value: ValueSpec<*, *>): String {
        val option = value.displayName.trimStart(DASH)
        val words = listOf(prefix) + path.drop(1) + option
        val joined = words.joinToString(UNDERSCORE.toString())
        return joined.replace(oldChar = DASH, newChar = UNDERSCORE).uppercase()
    }
}
