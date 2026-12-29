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

internal fun capacityOf(arguments: List<ValueSpec<*, *>>): Int = arguments.sumOf { argument -> argument.count.last }

internal fun assignedWords(arguments: List<ValueSpec<*, *>>, words: List<String>): Map<ValueSpec<*, *>, List<String>> {
    val needed = arguments.sumOf { argument -> argument.count.first }
    val assigned = linkedMapOf<ValueSpec<*, *>, List<String>>()
    var spare = (words.size - needed).coerceAtLeast(0)
    var start = 0
    arguments.forEach { argument ->
        val extra = minOf(a = spare, b = argument.count.last - argument.count.first)
        val end = minOf(a = start + argument.count.first + extra, b = words.size)
        if (end > start) assigned[argument] = words.subList(fromIndex = start, toIndex = end).toList()
        spare -= extra
        start = end
    }
    return assigned
}
