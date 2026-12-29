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

internal class CommandLineReader(private val root: CommandSpec) {
    private val settings: TreeSettings = root.settings
    private val limits: ArgumentLimits = ArgumentLimits(settings.wording)

    suspend fun read(argv: List<String>): CommandLine {
        val refused = limits.problems(argv)
        if (refused.isEmpty()) return CommandLineReading(root = root, argv = argv, files = filesFor(argv)).read()
        return CommandLine(
            path = listOf(root),
            chained = emptyList(),
            given = GivenValues(settings.wording),
            request = Request.RUN,
            problems = refused,
            isUnread = true,
        )
    }

    private fun filesFor(argv: List<String>): ArgumentFiles? = settings.argumentFileReader?.let { reader ->
        ArgumentFiles(reader = reader, limits = limits, wording = settings.wording, count = argv.size)
    }
}
