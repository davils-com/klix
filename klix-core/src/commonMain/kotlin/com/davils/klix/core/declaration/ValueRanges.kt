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
package com.davils.klix.core.declaration

import com.davils.kore.core.validation.ValidationScope

/**
 * Lets the value be only within [range], both ends included.
 *
 * It is short for a rule of [ValueBuilder.validate], so a default is not checked.
 *
 * @param T the type of the value.
 * @param range the allowed values, such as `1..65535`.
 * @since 1.1.0
 */
public fun <T : Comparable<T>> ValueBuilder<T>.inRange(range: ClosedRange<T>) {
    val rule: ValidationScope.(T) -> Unit = { value ->
        if (value !in range) fail("must be within ${range.start}..${range.endInclusive}")
    }
    validate(rule)
}
