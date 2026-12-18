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
@file:OptIn(DavilsInternal::class)

package com.davils.klix.core.internal

import com.davils.klix.core.CommandExitCodes
import com.davils.klix.core.RunScope
import com.davils.klix.core.Style
import com.davils.klix.core.Terminal
import com.davils.knot.shutdown.exit.ExitCode
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.failure.attempted
import com.davils.kore.core.text.SafeText
import com.davils.kore.core.Limits as KoreLimits

private const val UNKNOWN_TYPE: String = "an unknown type"

internal class Execution(
    private val root: CommandSpec,
    private val terminal: Terminal,
    private val environment: Map<String, String>,
) {
    private val errorLabel: String =
        painted(text = "error:", styles = listOf(Style.RED), isEnabled = terminal.hasStyles)
    private val warningLabel: String =
        painted(text = "warning:", styles = listOf(Style.YELLOW), isEnabled = terminal.hasStyles)

    suspend fun run(argv: List<String>): ExitCode {
        val line = CommandLineReader(root).read(argv)
        return when (line.request) {
            Request.HELP -> written(helpText(line.command))
            Request.VERSION -> written("${root.name} ${SafeText.text(root.version.orEmpty())}\n")
            Request.RUN -> ran(line)
        }
    }

    private fun written(text: String): ExitCode {
        terminal.write(text)
        return CommandExitCodes.SUCCESS
    }

    private suspend fun ran(line: CommandLine): ExitCode {
        val values = line.path.flatMap { command -> command.values }
        val skipping = values.filter { value -> value.details.isSkippingPrompts }.associateWith { value ->
            resolved(spec = value, given = line.raw[value], environment = environment, isPrompting = false)
        }
        val isSkipped = skipping.values.any { value -> value.isSkippingPrompts }
        val isPrompting = !isSkipped && canPrompt()
        val resolved = values.map { value ->
            skipping[value] ?: resolved(
                spec = value,
                given = line.raw[value],
                environment = environment,
                isPrompting = isPrompting,
            )
        }
        val warnings = resolved.flatMap { value -> value.warnings }
        warnings.forEach { warning -> terminal.writeError("$warningLabel $warning\n") }
        val problems = line.problems + resolved.flatMap { value -> value.problems }
        if (problems.isNotEmpty()) return reported(line.command, problems)
        resolved.forEach { value -> value.bind() }
        val unanswered = values.filterIndexed { index, _ -> resolved[index].isAwaitingAnswer }
        return acted(line.command, isPrompting = isPrompting, unanswered = unanswered)
    }

    private fun canPrompt(): Boolean = terminal.isInteractive && terminal.hasCursorControl && terminal.hasInput

    private fun reported(command: CommandSpec, problems: List<String>): ExitCode {
        val listed = problems.joinToString(separator = "") { problem -> "$errorLabel $problem\n" }
        terminal.writeError("$listed\nRun ${commandLabel(command.path + HELP_LONG)} for usage.\n")
        return CommandExitCodes.USAGE
    }

    private suspend fun acted(
        command: CommandSpec,
        isPrompting: Boolean,
        unanswered: List<ValueSpec<*, *>>,
    ): ExitCode {
        val action = command.action ?: return usageOnly(command)
        val outcome = attempted {
            unanswered.forEach { value -> promptedValue(value, terminal) }
            RunScope(terminal = terminal, isPrompting = isPrompting).action()
        }
        return outcome.fold(
            onSuccess = { CommandExitCodes.SUCCESS },
            onFailure = { failure -> failed(command, failure) },
        )
    }

    private fun usageOnly(command: CommandSpec): ExitCode {
        terminal.writeError(helpText(command))
        return CommandExitCodes.USAGE
    }

    private fun failed(command: CommandSpec, failure: Throwable): ExitCode {
        val expected = failure as? CommandFailure ?: return unexpected(command, failure)
        val reason = SafeText.text(expected.reason, maxLength = KoreLimits.MAX_MESSAGE_LENGTH)
        terminal.writeError("$errorLabel $reason\n")
        return expected.exitCode
    }

    private fun unexpected(command: CommandSpec, failure: Throwable): ExitCode {
        val type = failure::class.simpleName ?: UNKNOWN_TYPE
        terminal.writeError("$errorLabel ${commandLabel(command.path)} failed unexpectedly ($type)\n")
        return CommandExitCodes.SOFTWARE
    }
}
