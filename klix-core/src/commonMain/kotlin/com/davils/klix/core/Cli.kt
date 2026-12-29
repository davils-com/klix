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

import com.davils.klix.core.declaration.CommandBuilder
import com.davils.klix.core.internal.CommandSpec
import com.davils.klix.core.internal.Execution
import com.davils.klix.core.internal.TreeSettings
import com.davils.klix.core.internal.commandLabel
import com.davils.klix.core.internal.completionScript
import com.davils.klix.core.internal.helpText
import com.davils.klix.core.internal.isCommandName
import com.davils.klix.core.internal.shown
import com.davils.klix.core.internal.treeProblems
import com.davils.knot.shutdown.exit.ExitCode
import com.davils.kore.core.processEnvironment

/**
 * A command line program: its root command, its subcommands and their actions, as [cli] declared them.
 *
 * A `Cli` keeps the declaration, not its values. Every execution declares the commands anew, so two executions never
 * share a value and a `Cli` may be executed any number of times.
 *
 * @since 1.0.0
 */
public class Cli internal constructor(
    /**
     * The name of the program, as the user types it, such as `davils`.
     *
     * @since 1.0.0
     */
    public val name: String,
    private val declaration: CommandBuilder.() -> Unit,
) {
    init {
        declare()
    }

    /**
     * Reads [argv], gives every value of the reached command and of the commands above it its value and runs the
     * action of the reached command.
     *
     * A value is taken from the command line first, then from the environment variable it declares, where a variable
     * set to the empty text counts as not set, then, when it is declared with `prompt(question)`, from the answer to
     * its question, and from its default last. The question is asked, before the action runs, only when [terminal] is
     * interactive, has cursor control and has input, and no flag of the reached command or of a command above it that
     * is declared with `skipsPrompts()` is `true`. Every problem of the command line is written to the standard
     * error of [terminal], each on its own line, followed by where to find the usage, and the command ends with
     * [CommandExitCodes.USAGE] without running its action and without asking. A sensitive value is never written: an
     * error shows `****` in its place.
     *
     * `--help` writes the help of the command reached so far and `--version` the name and version of the program,
     * both to the standard output, and both end with [CommandExitCodes.SUCCESS]. A command with subcommands but no
     * action of its own writes its help to the standard error and ends with [CommandExitCodes.USAGE].
     *
     * The action ends with [CommandExitCodes.SUCCESS] when it returns, with the code it gave to [RunScope.fail], or
     * with [CommandExitCodes.SOFTWARE] when it throws anything else, whose message is never written. The cancellation
     * of the calling coroutine is thrown on as it is.
     *
     * While a prompt is asked, whether one of a declared value or one of [RunScope], this call reads [terminal] in
     * raw mode on the thread of the caller, which it blocks for at most 50 ms between two checks for cancellation.
     * Raw mode ends with the prompt however the prompt ends. Only `Cli.main` also leaves raw mode, resets the style
     * and shows the cursor when a termination signal ends the process during a prompt; a caller that passes
     * `Terminal.standard()` to this function directly gets no such restoration.
     *
     * The commands are declared anew for every call, so calls never share a value. The declaration block must declare
     * the same commands on every call; a block that declares a broken tree on a later call makes this call throw.
     * What [terminal] throws while klix writes to it is thrown on as well.
     *
     * @param argv the arguments of the command line, without the name of the program.
     * @param environment the environment variables to read, those of the running process by default.
     * @param terminal the terminal to write to and to read the answers to prompts from, the one of the running
     * process by default.
     * @return the exit code of the command.
     * @throws kotlin.coroutines.cancellation.CancellationException if the calling coroutine is cancelled.
     * @throws IllegalArgumentException if the declaration block declares a broken command tree on this call.
     * @since 1.0.0
     */
    public suspend fun execute(
        argv: List<String>,
        environment: Map<String, String> = processEnvironment(),
        terminal: Terminal = Terminal.standard(),
    ): ExitCode = Execution(root = declare(), terminal = terminal, environment = environment).run(argv)

    /**
     * Returns the help of the command at [commandPath], as `--help` writes it.
     *
     * The help shows how the command is called, its description, its subcommands, its arguments and its options with
     * their type, their choices, their default, whether they repeat and the environment variable they read. The
     * default of a sensitive value is never shown, and every text of the declaration is escaped and shortened to
     * 1,024 characters, kore's `Limits.MAX_MESSAGE_LENGTH`.
     *
     * @param commandPath the names of the subcommands below the program, such as `listOf("init")`; empty for the
     * program itself.
     * @return the help, with a line break at its end.
     * @throws IllegalArgumentException if no command has the path [commandPath], or if the declaration block declares a
     * broken command tree on this call.
     * @since 1.0.0
     */
    public fun help(commandPath: List<String> = emptyList()): String = helpText(found(commandPath))

    /**
     * Returns the help of a command, its lines wrapped to a width.
     *
     * @param commandPath the names of the subcommands that lead to the command, empty for the root command.
     * @param columns the most characters of a line. A word that is longer keeps its line, and so does the text beside
     * a name that leaves too little room.
     * @return the help, ending with a line break.
     * @throws IllegalArgumentException if there is no such command, or if [columns] is not positive.
     * @since 1.1.0
     */
    public fun help(commandPath: List<String>, columns: Int): String {
        require(columns > 0) { "The width of a help must be positive, but was $columns" }
        return helpText(found(commandPath), columns)
    }

    private fun found(commandPath: List<String>): CommandSpec = commandPath.fold(declare()) { current, name ->
        val found = current.subcommands.firstOrNull { child -> child.name == name }
        requireNotNull(found) { "There is no command ${commandLabel(listOf(this.name) + commandPath)}" }
    }

    /**
     * Returns the completion script of [shell], the text `--generate-completion` writes.
     *
     * @param shell the shell.
     * @return the script, ending with a line break.
     * @throws IllegalStateException if the root command does not declare `completion()`, without which the script
     * would call a tool that does not answer.
     * @since 1.1.0
     */
    public fun completionScript(shell: Shell): String {
        check(declare().settings.isCompleting) { "The root command of ${shown(name)} does not declare completion()" }
        return completionScript(name = name, shell = shell)
    }

    internal fun declare(): CommandSpec {
        val builder = CommandBuilder(path = listOf(name), settings = TreeSettings())
        builder.declaration()
        val declared = builder.build()
        val nameProblems = listOfNotNull(
            "The program name ${shown(name)} is not kebab case, such as \"davils\"".takeUnless { isCommandName(name) },
        )
        val problems = nameProblems + declared.problems + treeProblems(declared.spec)
        require(problems.isEmpty()) {
            val listed = problems.joinToString(separator = "\n") { problem -> "- $problem" }
            "The commands of ${shown(name)} are declared wrongly:\n$listed"
        }
        return declared.spec
    }

    override fun toString(): String = "Cli(${shown(name)})"
}
