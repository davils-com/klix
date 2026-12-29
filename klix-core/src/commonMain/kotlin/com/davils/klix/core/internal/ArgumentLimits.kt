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

import com.davils.klix.core.Limits
import com.davils.klix.core.Message

internal class ArgumentLimits(private val wording: Wording) {
    fun problems(argv: List<String>, count: Int = argv.size): List<String> {
        if (count > Limits.MAX_ARGUMENTS) {
            val problem = wording.text(
                Message.TOO_MANY_ARGUMENTS,
                "count" to count,
                "limit" to Limits.MAX_ARGUMENTS,
            )
            return listOf(problem)
        }
        val overlong = argv.withIndex().filter { [_, argument] -> argument.length > Limits.MAX_ARGUMENT_LENGTH }
        return overlong.map { [index, _] ->
            wording.text(
                Message.ARGUMENT_TOO_LONG,
                "position" to index + 1,
                "limit" to Limits.MAX_ARGUMENT_LENGTH,
            )
        }
    }
}
