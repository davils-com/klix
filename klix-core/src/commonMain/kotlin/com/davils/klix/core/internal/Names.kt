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

import com.davils.kore.core.naming.NameRule
import com.davils.kore.core.Limits as KoreLimits

internal const val LONG_PREFIX: String = "--"
internal const val SHORT_PREFIX: String = "-"
internal const val HELP_LONG: String = "--help"
internal const val HELP_SHORT: String = "-h"
internal const val VERSION_LONG: String = "--version"
internal const val COMPLETION_LONG: String = "--generate-completion"
internal const val COMPLETION_WORD: String = "__complete"
internal const val NEGATION_PREFIX: String = "--no-"

private const val SHORT_NAME_LENGTH: Int = 2

internal fun isCommandName(name: String): Boolean = NameRule.STRICT_KEBAB.matches(name)

internal fun isLongName(name: String): Boolean =
    name.startsWith(LONG_PREFIX) && NameRule.STRICT_KEBAB.matches(name.removePrefix(LONG_PREFIX))

internal fun isShortName(name: String): Boolean {
    if (name.length != SHORT_NAME_LENGTH || !name.startsWith(SHORT_PREFIX)) return false
    return isAsciiLetterOrDigit(name[1])
}

internal fun isVariableName(name: String): Boolean {
    val isBounded = name.length in 1..KoreLimits.MAX_NAME_LENGTH
    if (!isBounded || name.first() in '0'..'9') return false
    return name.all { character -> isAsciiLetterOrDigit(character) || character == '_' }
}

internal fun isVariablePrefix(name: String): Boolean =
    isVariableName(name) && name.none { character -> character in 'a'..'z' }

private fun isAsciiLetterOrDigit(character: Char): Boolean =
    character in 'a'..'z' || character in 'A'..'Z' || character in '0'..'9'
