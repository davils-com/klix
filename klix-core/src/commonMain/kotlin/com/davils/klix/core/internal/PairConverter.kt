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
import com.davils.kore.core.arguments.conversion.ConversionException
import com.davils.kore.core.arguments.conversion.Converter

private const val SEPARATOR: Char = '='

internal class PairConverter<T : Any>(private val value: Converter<T>) : Converter<Pair<String, T>> {
    override val typeName: String get() = "key=${value.typeName}"

    override fun convert(raw: String): Pair<String, T> {
        if (!isPair(raw)) throw ConversionException(Message.NO_PAIR.text)
        val end = raw.indexOf(SEPARATOR)
        return raw.substring(startIndex = 0, endIndex = end) to value.convert(raw.substring(end + 1))
    }
}

internal fun isPair(raw: String): Boolean = raw.indexOf(SEPARATOR) > 0

internal fun repeatedKey(pairs: List<Pair<String, *>>, option: String, wording: Wording): String? {
    val repeated = duplicatesOf(pairs.map { [key, _] -> key }).firstOrNull() ?: return null
    return wording.text(Message.PAIR_REPEATED, "name" to shown(option), "key" to shown(repeated))
}
