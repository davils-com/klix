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
import com.davils.klix.core.Message
import com.davils.klix.core.Style
import com.davils.klix.core.Terminal
import com.davils.knot.shutdown.exit.ExitCode
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText
import com.davils.kore.core.Limits as KoreLimits

internal class Reporting(private val terminal: Terminal, private val wording: Wording) {
    private val columns: Int? get() = terminal.columns.takeIf { terminal.isInteractive }

    fun written(text: String): ExitCode {
        terminal.write(text)
        return CommandExitCodes.SUCCESS
    }

    fun help(command: CommandSpec): ExitCode = written(helpText(command, columns))

    fun usage(command: CommandSpec): ExitCode {
        terminal.writeError(helpText(command, columns))
        return CommandExitCodes.USAGE
    }

    fun warn(warnings: List<String>) {
        warnings.forEach { warning -> terminal.writeError("${label(Message.WARNING_LABEL, Style.YELLOW)} $warning\n") }
    }

    fun refuse(command: CommandSpec, problems: List<String>): ExitCode {
        problems.forEach { problem -> writeProblem(problem) }
        val help = "command" to commandLabel(command.path + HELP_LONG)
        terminal.writeError("\n${wording.text(Message.SEE_HELP, help)}\n")
        return CommandExitCodes.USAGE
    }

    fun fail(command: CommandSpec, failure: Throwable): ExitCode {
        val expected = failure as? CommandFailure ?: return failUnexpectedly(command, failure)
        writeProblem(SafeText.text(expected.reason, maxLength = KoreLimits.MAX_MESSAGE_LENGTH))
        return expected.exitCode
    }

    fun writeProblem(problem: String) {
        terminal.writeError("${label(Message.ERROR_LABEL, Style.RED)} $problem\n")
    }

    private fun failUnexpectedly(command: CommandSpec, failure: Throwable): ExitCode {
        val type = failure::class.simpleName ?: wording.text(Message.UNKNOWN_TYPE)
        val label = "command" to commandLabel(command.path)
        writeProblem(wording.text(Message.UNEXPECTED_FAILURE, label, "type" to type))
        return CommandExitCodes.SOFTWARE
    }

    private fun label(message: Message, style: Style): String =
        painted(text = wording.text(message), styles = listOf(style), isEnabled = terminal.hasStyles)
}
