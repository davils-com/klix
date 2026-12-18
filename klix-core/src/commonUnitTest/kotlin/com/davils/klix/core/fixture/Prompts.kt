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

import com.davils.klix.core.internal.Key
import com.davils.klix.core.internal.Prompt
import com.davils.klix.core.internal.PromptStep
import com.davils.klix.core.internal.Span
import com.davils.klix.core.internal.rendered

internal const val WIDE: Int = 80
private const val ROWS: Int = 24

internal fun shown(lines: List<List<Span>>, columns: Int = WIDE): List<String> =
    lines.map { spans -> rendered(spans, columns = columns, hasStyles = false) }

internal fun <T> Prompt<T>.after(vararg keys: Key): PromptStep<T> =
    keys.fold<Key, PromptStep<T>>(PromptStep.Asking(this)) { step, key -> step.asking().pressed(key) }

internal fun <T> PromptStep<T>.asking(): Prompt<T> = (this as PromptStep.Asking<T>).prompt

internal fun <T> Prompt<T>.shownAfter(vararg keys: Key, rows: Int = ROWS, columns: Int = WIDE): List<String> {
    val asking = after(*keys).asking()
    return shown(asking.frame(rows = rows, columns = columns), columns = columns)
}
