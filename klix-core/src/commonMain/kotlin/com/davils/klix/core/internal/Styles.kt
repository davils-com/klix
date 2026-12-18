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

import com.davils.klix.core.Style

internal const val RESET: String = "\u001B[0m"
internal const val HIDE_CURSOR: String = "\u001B[?25l"
internal const val SHOW_CURSOR: String = "\u001B[?25h"
internal const val CLEAR_LINE: String = "\r\u001B[K"

private const val CONTROL_SEQUENCE: String = "\u001B["
private const val NO_COLOR: String = "NO_COLOR"
private const val TERM: String = "TERM"
private const val DUMB: String = "dumb"

internal fun cursorControlAllowed(environment: Map<String, String>): Boolean = environment[TERM] != DUMB

internal fun stylesAllowed(environment: Map<String, String>): Boolean =
    cursorControlAllowed(environment) && environment[NO_COLOR].isNullOrEmpty()

internal fun painted(text: String, styles: List<Style>, isEnabled: Boolean): String {
    if (!isEnabled || styles.isEmpty()) return text
    val codes = styles.joinToString(separator = ";") { style -> style.code.toString() }
    return "$CONTROL_SEQUENCE${codes}m$text$RESET"
}
