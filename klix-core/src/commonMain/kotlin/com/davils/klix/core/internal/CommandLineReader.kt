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

internal class CommandLineReader(private val root: CommandSpec) {
    fun read(argv: List<String>): CommandLine {
        val refused = limitProblems(argv)
        if (refused.isNotEmpty()) {
            return CommandLine(path = listOf(root), raw = emptyMap(), request = Request.RUN, problems = refused)
        }
        return CommandLineReading(root = root, argv = argv).read()
    }

    private fun limitProblems(argv: List<String>): List<String> {
        if (argv.size > Limits.MAX_ARGUMENTS) {
            return listOf("the command line has ${argv.size} arguments, more than ${Limits.MAX_ARGUMENTS}")
        }
        val overlong = argv.withIndex().filter { (_, argument) -> argument.length > Limits.MAX_ARGUMENT_LENGTH }
        return overlong.map { (index, _) ->
            "argument ${index + 1} is longer than ${Limits.MAX_ARGUMENT_LENGTH} characters"
        }
    }
}
