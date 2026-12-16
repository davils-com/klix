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
package com.davils.klix.core

import kotlinx.coroutines.runBlocking

/**
 * Executes this program with the arguments of a `main` function and ends the process with its exit code.
 *
 * It reads the environment of the process and writes to [Terminal.standard], blocking the calling thread until the
 * command ends:
 *
 * ```kotlin
 * fun main(argv: Array<String>) = cli("davils") { … }.main(argv)
 * ```
 *
 * It exists on the JVM and on Kotlin/Native; on Wasm, [Cli.execute] returns the exit code and ending the process is up
 * to the host.
 *
 * @param argv the arguments of the command line, as the JVM or Kotlin/Native passes them to `main`.
 * @return never, the process ends.
 * @since 1.0.0
 */
public fun Cli.main(argv: Array<String>): Nothing =
    runMain(argv = argv, terminal = Terminal.standard()) { code -> endProcess(code) }

internal fun Cli.runMain(argv: Array<String>, terminal: Terminal, exit: (Int) -> Nothing): Nothing {
    val exitCode = runBlocking { execute(argv = argv.toList(), terminal = terminal) }
    exit(exitCode.value)
}

internal expect fun endProcess(code: Int): Nothing
