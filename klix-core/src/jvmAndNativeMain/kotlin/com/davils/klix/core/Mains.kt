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

import com.davils.klix.core.internal.restoring
import com.davils.knot.shutdown.process.ShutdownRuntime
import com.davils.knot.shutdown.process.install
import com.davils.knot.shutdown.shutdown
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking

/**
 * Executes this program with the arguments of a `main` function and ends the process with its exit code.
 *
 * It reads the environment of the process and writes to [Terminal.standard], blocking the calling thread until the
 * command ends:
 *
 * ```kotlin
 * fun main(argv: Array<String>): Unit = cli("davils") { … }.main(argv)
 * ```
 *
 * It exists on the JVM and on Kotlin/Native; on Wasm, [Cli.execute] returns the exit code and ending the process is up
 * to the host.
 *
 * For the duration of the command it installs a shutdown of knot named `klix` on the process. When an
 * interrupt such as Ctrl+C or a termination signal ends the process meanwhile, that shutdown leaves raw mode, resets
 * the style of the terminal and shows its cursor before the process ends, so neither a prompt nor a spinner leaves a
 * terminal behind that echoes nothing or hides its cursor. Inside a prompt, raw mode turns Ctrl+C into a key, which
 * cancels the prompt and ends the command with [CommandExitCodes.CANCELLED], 130, and no interrupt. When the command
 * ends on its own, the shutdown is uninstalled first and writes nothing. A process killed with `SIGKILL` cannot restore
 * anything; on Linux and macOS, `stty sane` repairs its terminal.
 *
 * @param argv the arguments of the command line, as the JVM or Kotlin/Native passes them to `main`.
 * @return never, the process ends.
 * @since 1.0.0
 */
public fun Cli.main(argv: Array<String>): Nothing =
    runMain(argv = argv, terminal = processTerminal()) { code -> endProcess(code) }

private const val SHUTDOWN_NAME: String = "klix"

internal fun Cli.runMain(
    argv: Array<String>,
    terminal: Terminal,
    runtime: ShutdownRuntime = ShutdownRuntime.Platform,
    exit: (Int) -> Nothing,
): Nothing {
    val scope = CoroutineScope(SupervisorJob())
    val restoration = shutdown(scope) { name = SHUTDOWN_NAME }
    val installation = restoration.install(runtime = runtime)
    restoration.restoring(terminal)
    val exitCode = try {
        runBlocking { execute(argv = argv.toList(), terminal = terminal) }
    } finally {
        installation.uninstall()
        scope.cancel()
    }
    exit(exitCode.value)
}

internal expect fun endProcess(code: Int): Nothing

internal expect fun occupyStandardStreams()

private fun processTerminal(): Terminal {
    occupyStandardStreams()
    return Terminal.standard()
}
