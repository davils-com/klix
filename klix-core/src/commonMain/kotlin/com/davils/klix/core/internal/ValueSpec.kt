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

internal class ValueSpec<T : Any, R>(
    val kind: ValueKind,
    val names: List<String>,
    val converter: Converter<T>,
    val default: T?,
    val details: ValueDetails,
    private val handle: ValueHandle<R>,
    private val shaping: (List<T>) -> R,
) {
    val displayName: String get() = handle.name

    val isSkippingPromptsNow: Boolean get() = details.isSkippingPrompts && handle.isBoundTo(true)

    fun bind(values: List<T>) {
        handle.bind(shaping(values))
    }
}
