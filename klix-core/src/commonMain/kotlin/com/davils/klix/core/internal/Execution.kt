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
import com.davils.klix.core.Terminal
import com.davils.knot.shutdown.exit.ExitCode
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.failure.attempted
import com.davils.kore.core.failure.isolated
import com.davils.kore.core.text.SafeText
import com.davils.kore.core.validation.report.ValidationReport

internal class Execution(
    private val root: CommandSpec,
    private val terminal: Terminal,
    private val environment: Map<String, String>,
) {
    private val settings: TreeSettings = root.settings
    private val reporting: Reporting = Reporting(terminal, settings.wording)

    suspend fun run(argv: List<String>): ExitCode {
        val isCompleting = settings.isCompleting && argv.firstOrNull() == COMPLETION_WORD
        if (isCompleting) return reporting.written(completionAnswer(root, words = argv.drop(1)))
        return read(argv)
    }

    private suspend fun read(argv: List<String>): ExitCode {
        val reader = CommandLineReader(root)
        val expansion = ArgumentFiles(settings).expanded(argv, reader.limitProblems(argv))
        if (expansion.problems.isNotEmpty()) return reporting.refuse(root, expansion.problems)
        val line = reader.read(expansion.arguments)
        return when (line.request) {
            Request.HELP -> reporting.help(line.command)
            Request.USAGE -> reporting.usage(line.command)
            Request.VERSION -> reporting.written("${root.name} ${SafeText.text(root.version.orEmpty())}\n")
            Request.INFORMATION -> informed(line)
            Request.COMPLETION -> reporting.written(scriptOf(line))
            Request.RUN -> ran(line)
        }
    }

    private fun scriptOf(line: CommandLine): String {
        val shells = listOfNotNull(line.shell)
        return shells.joinToString(separator = "") { shell -> completionScript(root.name, shell) }
    }

    private fun informed(line: CommandLine): ExitCode {
        val texts = listOfNotNull(line.information).map { information -> information.text }
        val text = isolated { texts.joinToString(separator = "") { read -> read() } }
        return text.fold(
            onSuccess = { found -> reporting.written("${linesOf(found)}\n") },
            onFailure = { failure -> reporting.fail(line.command, failure) },
        )
    }

    private suspend fun ran(line: CommandLine): ExitCode {
        val isAsking = terminal.isInteractive && terminal.hasCursorControl && terminal.hasInput
        val resolving = ValueResolving(line, environment, settings)
        val preparation = Preparation(line = line, wording = settings.wording, resolving = resolving)
        val prepared = preparation.prepared(isAsking)
        reporting.warn(prepared.warnings)
        val problems = line.problems + prepared.problems
        if (problems.isNotEmpty()) return reporting.refuse(line.command, problems)
        val idle = line.running.firstOrNull { command -> command.action == null }
        return idle?.let(reporting::usage) ?: answered(line, prepared)
    }

    private suspend fun answered(line: CommandLine, prepared: Prepared): ExitCode {
        val prompting = ValuePrompting(terminal, settings.wording, reporting)
        val validated = attempted {
            prepared.bind()
            prepared.awaited.forEach { value -> prompting.answer(value) }
            prepared.derived.forEach { value -> value.bindDerived() }
            Validations(line.path.flatMap { command -> command.actions.validations }).report()
        }
        return validated.fold(
            onSuccess = { report -> judged(line, prepared, report) },
            onFailure = { failure -> reporting.fail(line.command, failure) },
        )
    }

    private suspend fun judged(line: CommandLine, prepared: Prepared, report: ValidationReport): ExitCode {
        reporting.warn(report.warnings.map { violation -> declared(violation.message) })
        if (report.isValid) return acted(line, prepared.isPrompting)
        return reporting.refuse(line.command, report.errors.map { violation -> declared(violation.message) })
    }

    private suspend fun acted(line: CommandLine, isPrompting: Boolean): ExitCode {
        val scope = RunScope(terminal = terminal, isPrompting = isPrompting, wording = settings.wording)
        val steps = line.leading.map { command -> command to command.actions.before } +
            line.running.map { command -> command to command.action }
        val failed = steps.firstNotNullOfOrNull { [command, step] ->
            val outcome = attempted { step?.invoke(scope) }
            outcome.exceptionOrNull()?.let { failure -> reporting.fail(command, failure) }
        }
        return failed ?: CommandExitCodes.SUCCESS
    }
}
