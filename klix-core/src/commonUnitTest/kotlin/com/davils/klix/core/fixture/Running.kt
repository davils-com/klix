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

import com.davils.klix.core.cli
import com.davils.klix.core.declaration.CommandBuilder
import io.kotest.assertions.throwables.shouldThrow

private const val TOOL: String = "tool"
private const val SEE_HELP: String = "\nRun "

internal suspend fun ran(
    vararg argv: String,
    environment: Map<String, String> = emptyMap(),
    declaration: CommandBuilder.() -> Unit,
): Executed = ran(argv.asList(), environment, declaration)

internal suspend fun ran(
    argv: List<String>,
    environment: Map<String, String> = emptyMap(),
    declaration: CommandBuilder.() -> Unit,
): Executed = executed(
    terminal = RecordingTerminal(),
    argv = argv,
    environment = environment,
    declaration = declaration,
)

internal suspend fun problemsOf(
    vararg argv: String,
    environment: Map<String, String> = emptyMap(),
    declaration: CommandBuilder.() -> Unit,
): List<String> = problemsOf(argv.asList(), environment, declaration)

internal suspend fun problemsOf(
    argv: List<String>,
    environment: Map<String, String> = emptyMap(),
    declaration: CommandBuilder.() -> Unit,
): List<String> {
    val shown = ran(argv, environment, declaration).stderr
    val problems = shown.substringBefore(SEE_HELP)
    return problems.lines().filter { line -> line.isNotEmpty() }
}

internal fun refusalsOf(block: CommandBuilder.() -> Unit): List<String> {
    val refused = shouldThrow<IllegalArgumentException> { cli(TOOL, block) }
    val lines = refused.message.orEmpty().lines()
    return lines.drop(1).map { line -> line.removePrefix("- ") }
}
