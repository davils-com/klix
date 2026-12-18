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
package com.davils.klix.core.fixture

import com.davils.klix.core.Style
import com.davils.klix.core.internal.HIDE_CURSOR
import com.davils.klix.core.internal.Key
import com.davils.klix.core.internal.Prompt
import com.davils.klix.core.internal.PromptStep
import com.davils.klix.core.internal.RESET
import com.davils.klix.core.internal.SHOW_CURSOR
import com.davils.klix.core.internal.Span
import com.davils.klix.core.internal.rendered
import com.davils.kore.testing.HostileFragments
import io.kotest.property.Arb
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.map

internal const val WIDE: Int = 80
private const val ROWS: Int = 24
private const val MAX_FRAGMENTS: Int = 8

internal val redraws: Regex = Regex("""(\u001B\[[0-9]+A)?\r\u001B\[J""")

private val ownSequences: List<String> =
    listOf(HIDE_CURSOR, SHOW_CURSOR, RESET) + Style.entries.map { style -> "\u001B[${style.code}m" }

internal val hostileTexts: Arb<String> =
    Arb.list(Arb.element(HostileFragments.all), 0..MAX_FRAGMENTS).map { fragments -> fragments.joinToString("") }

internal fun withoutOwnSequences(text: String): String {
    val withoutRedraws = text.replace(redraws, "")
    return ownSequences.fold(withoutRedraws) { rest, sequence -> rest.replace(oldValue = sequence, newValue = "") }
}

internal fun shown(lines: List<List<Span>>, columns: Int = WIDE): List<String> =
    lines.map { spans -> rendered(spans, columns = columns, hasStyles = false) }

internal fun <T> Prompt<T>.after(vararg keys: Key): PromptStep<T> =
    keys.fold<Key, PromptStep<T>>(PromptStep.Asking(this)) { step, key -> step.asking().pressed(key) }

internal fun <T> PromptStep<T>.asking(): Prompt<T> = (this as PromptStep.Asking<T>).prompt

internal fun <T> Prompt<T>.shownAfter(vararg keys: Key, rows: Int = ROWS, columns: Int = WIDE): List<String> {
    val asking = after(*keys).asking()
    return shown(asking.frame(rows = rows, columns = columns), columns = columns)
}
