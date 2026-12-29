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

internal class Prepared(
    val values: List<ResolvedValue>,
    val withheld: Set<ValueSpec<*, *>>,
    val problems: List<String>,
    val warnings: List<String>,
    val isPrompting: Boolean,
) {
    val awaited: List<ValueSpec<*, *>> get() = specsOf(ValueOrigin.AWAITED)
    val derived: List<ValueSpec<*, *>> get() = specsOf(ValueOrigin.DERIVED) - withheld

    fun bind() {
        withheld.forEach { value -> value.withhold() }
        val known = values.filter { value -> value.origin == ValueOrigin.GIVEN || value.origin == ValueOrigin.DEFAULT }
        known.filterNot { value -> value.isMissing }.forEach { value -> value.bind() }
    }

    private fun specsOf(origin: ValueOrigin): List<ValueSpec<*, *>> =
        values.filter { value -> value.origin == origin }.map { value -> value.spec }
}
