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

package com.davils.klix.core

import com.davils.klix.core.internal.CommandFailure
import com.davils.klix.core.internal.ConfirmPrompt
import com.davils.klix.core.internal.MultiSelectPrompt
import com.davils.klix.core.internal.PROGRESS_INTERVAL
import com.davils.klix.core.internal.Prompt
import com.davils.klix.core.internal.SPINNER_INTERVAL
import com.davils.klix.core.internal.SelectPrompt
import com.davils.klix.core.internal.TextPrompt
import com.davils.klix.core.internal.Wording
import com.davils.klix.core.internal.asked
import com.davils.klix.core.internal.painted
import com.davils.klix.core.internal.progressing
import com.davils.klix.core.internal.requireSelectable
import com.davils.klix.core.internal.spinning
import com.davils.knot.shutdown.exit.ExitCode
import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList
import com.davils.kore.core.text.SafeText
import com.davils.kore.core.Limits as KoreLimits

private const val EMPTY_DEFAULT: String = "The default answer of a text prompt must not be empty"
private const val UNKNOWN_DEFAULT: String = "The default answer of a selection must be one of its choices"

/**
 * The scope in which the action of a command runs, declared with `run { }`.
 *
 * The action reads its values through the delegated properties of its command, writes through [terminal] and ends
 * normally for success. It reports a failure it expects with [fail]; any other exception ends the command with
 * [CommandExitCodes.SOFTWARE] and a message that names the command but never the exception's text.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class RunScope internal constructor(
    /**
     * The terminal of this execution.
     *
     * @since 1.0.0
     */
    public val terminal: Terminal,
    private val isPrompting: Boolean = false,
    private val wording: Wording = Wording(),
) {
    /**
     * Ends the command with [message] on the standard error and [exitCode].
     *
     * The message is escaped before it is written, so it may contain text from the input, and shortened to 1,024
     * characters, kore's `Limits.MAX_MESSAGE_LENGTH`.
     *
     * @param message what went wrong and, where possible, what the user can do about it.
     * @param exitCode the exit code of the command, [CommandExitCodes.FAILURE] by default.
     * @return never, the command ends.
     * @since 1.0.0
     */
    public fun fail(message: String, exitCode: ExitCode = CommandExitCodes.FAILURE): Nothing =
        throw CommandFailure(reason = message, exitCode = exitCode)

    /**
     * Ends the command as [fail] does when [condition] holds, and returns otherwise.
     *
     * The message is escaped and shortened as for [fail]. It is built before the call, even when [condition] does
     * not hold.
     *
     * @param condition whether the command fails.
     * @param message what went wrong and, where possible, what the user can do about it.
     * @param exitCode the exit code of the command, [CommandExitCodes.FAILURE] by default.
     * @since 1.0.0
     */
    public fun failIf(condition: Boolean, message: String, exitCode: ExitCode = CommandExitCodes.FAILURE) {
        if (condition) fail(message = message, exitCode = exitCode)
    }

    /**
     * Returns [text] in [styles], for [Terminal.write] or [Terminal.writeError].
     *
     * The text is escaped, so it may contain text from the input, and shortened to 1,024 characters, kore's
     * `Limits.MAX_MESSAGE_LENGTH`. A line break in it is escaped too, so one call makes one line, and the result of
     * [styled] passed to [styled] again shows its codes as text. It is wrapped in the codes of [styles] and a reset
     * only when [terminal] supports styles; otherwise it is returned plain. Its result is meant for [Terminal.write]
     * and [Terminal.writeError]: [success], [warning] and [fail] escape their message themselves and would show the
     * codes of a style as text.
     *
     * @param text the text.
     * @param styles the styles of the text, applied together; none for plain text.
     * @return the escaped text, styled for [terminal].
     * @since 1.1.0
     */
    public fun styled(text: String, vararg styles: Style): String {
        val escaped = SafeText.text(value = text, maxLength = KoreLimits.MAX_MESSAGE_LENGTH)
        return painted(text = escaped, styles = styles.toList(), isEnabled = terminal.hasStyles)
    }

    /**
     * Writes [message] as a line to the standard output, after a green check mark when [terminal] supports styles.
     *
     * The message is escaped and shortened as for [styled].
     *
     * @param message what was done.
     * @since 1.1.0
     */
    public fun success(message: String) {
        val mark = "${styled("✔", Style.GREEN)} ".takeIf { terminal.hasStyles }.orEmpty()
        terminal.write("$mark${styled(message)}\n")
    }

    /**
     * Writes [message] as a line to the standard error, after the label `warning:`, yellow when [terminal] supports
     * styles.
     *
     * The message is escaped and shortened as for [styled]. The command goes on.
     *
     * @param message what the user should know.
     * @since 1.1.0
     */
    public fun warning(message: String) {
        terminal.writeError("${styled("warning:", Style.YELLOW)} ${styled(message)}\n")
    }

    /**
     * Runs [block] while a spinner turns before [label] on the standard error, and returns what [block] returns.
     *
     * The spinner turns only when [terminal] is interactive and has cursor control, painted cyan when it has styles
     * as well; it hides the cursor while it turns, and clears its line and shows the cursor again when [block]
     * returns, throws or is cancelled. On every other terminal the label is written once as a line, so a build log
     * still names the work. It turns in a coroutine of the caller and only while [block] suspends: work that blocks a
     * thread belongs in `withContext(Dispatchers.IO)`. The label is escaped and shortened to 256 characters, kore's
     * `Limits.MAX_DISPLAY_LENGTH`.
     *
     * What [block] writes to the terminal lands on the line of the spinner; write after [block] returns. For the
     * same reason [block] must not ask: [ask], [secret], [confirm], [select] and [multiSelect] run before or after
     * the spinner, never inside it, because the spinner would draw over the prompt.
     *
     * What [block] throws is thrown on, so [fail] inside it ends the command as anywhere else.
     *
     * @param T the type of the result of [block].
     * @param label what the work does, such as `Generating files`.
     * @param block the work.
     * @return the result of [block].
     * @since 1.1.0
     */
    public suspend fun <T> spinner(label: String, block: suspend () -> T): T =
        spinning(terminal = terminal, label = label, interval = SPINNER_INTERVAL, block = block)

    /**
     * Asks [question] and returns the text the user types, or [default] when they answer with nothing.
     *
     * It asks only when [terminal] is interactive, has cursor control and has input, and no flag of the command or of
     * a command above it that is declared with `skipsPrompts()`, such as `--yes`, is `true`. Otherwise it answers
     * with [default] without writing anything, and fails the command with [CommandExitCodes.FAILURE] and the error
     * `cannot ask "<question>" without an interactive terminal` when [default] is `null`. Pass `default = null`
     * only when the command must not go on where nobody can answer, such as in CI.
     *
     * An empty answer is refused with the hint `enter a value`, and the user types again. The answer is at most
     * [Limits.MAX_ARGUMENT_LENGTH] characters long; what is typed beyond that is dropped. The question, the default
     * and the answer are escaped before they are shown. The prompt is drawn on the standard output; Ctrl+C or the end
     * of the input cancels it and ends the command with [CommandExitCodes.CANCELLED], 130.
     *
     * It reads what the user types on the thread of the caller, which it blocks for at most 50 ms between two
     * checks for cancellation. On WebAssembly it never asks and answers as where nobody can answer. It must not run
     * inside the block of [spinner], which would draw over the prompt.
     *
     * @param question the question, a single line, such as `Project name`.
     * @param default the answer to an empty input and the answer where nobody can answer, or `null` for none.
     * @return the answer, never empty.
     * @throws IllegalArgumentException if [default] is empty; the command then ends with [CommandExitCodes.SOFTWARE].
     * @since 1.1.0
     */
    public suspend fun ask(question: String, default: String?): String = typed(question, default, isHidden = false)

    /**
     * Asks [question] for a secret, such as a password or a token, and returns what the user types, or [default]
     * when they answer with nothing.
     *
     * It asks and answers with [default] as [ask] does and refuses an empty answer the same way. The secret is never
     * shown: not while it is typed, where neither its characters nor its length appear, not in the line that
     * summarizes the answer, where it is masked as `****`, and not in an error. [default] is never shown either.
     * The secret is at most [Limits.MAX_ARGUMENT_LENGTH] characters long; what is typed beyond that is dropped. The
     * prompt is drawn on the standard output; Ctrl+C or the end of the input cancels it and ends the command with
     * [CommandExitCodes.CANCELLED], 130.
     *
     * It reads what the user types on the thread of the caller, which it blocks for at most 50 ms between two
     * checks for cancellation. On WebAssembly it never asks and answers as where nobody can answer. It must not run
     * inside the block of [spinner], which would draw over the prompt.
     *
     * @param question the question, a single line, such as `Access token`.
     * @param default the answer to an empty input and the answer where nobody can answer, or `null` for none.
     * @return the secret, never empty.
     * @throws IllegalArgumentException if [default] is empty; the command then ends with [CommandExitCodes.SOFTWARE].
     * @since 1.1.0
     */
    public suspend fun secret(question: String, default: String?): String = typed(question, default, isHidden = true)

    /**
     * Asks [question] to be answered with yes or no.
     *
     * It asks only where [ask] does and answers with [default] without writing anything otherwise. `y` answers yes,
     * `n` answers no and Enter answers [default]. The question is escaped before it is shown. The prompt is drawn
     * on the standard output; Ctrl+C or the end of the input cancels it and ends the command with
     * [CommandExitCodes.CANCELLED], 130.
     *
     * It reads what the user types on the thread of the caller, which it blocks for at most 50 ms between two
     * checks for cancellation. On WebAssembly it never asks and answers as where nobody can answer. It must not run
     * inside the block of [spinner], which would draw over the prompt.
     *
     * @param question the question, a single line, such as `Create the project?`.
     * @param default the answer to Enter and the answer where nobody can answer.
     * @return `true` for yes, `false` for no.
     * @since 1.1.0
     */
    public suspend fun confirm(question: String, default: Boolean): Boolean =
        answered(question = question, default = default) {
            ConfirmPrompt(question = question, default = default, wording = wording)
        }

    /**
     * Asks [question] and returns the one of [choices] the user selects with the arrow keys and Enter.
     *
     * The cursor starts on [default], or on the first choice when [default] is `null`. It asks only where [ask] does
     * and otherwise answers with [default] without writing anything, or fails the command as [ask] does when
     * [default] is `null`. The question and the choices are escaped before they are shown. The prompt is drawn on
     * the standard output; Ctrl+C or the end of the input cancels it and ends the command with
     * [CommandExitCodes.CANCELLED], 130.
     *
     * It reads what the user types on the thread of the caller, which it blocks for at most 50 ms between two
     * checks for cancellation. On WebAssembly it never asks and answers as where nobody can answer. It must not run
     * inside the block of [spinner], which would draw over the prompt.
     *
     * @param question the question, a single line, such as `Template`.
     * @param choices the choices, in the order they are shown; at least one.
     * @param default one of [choices], the answer where nobody can answer, or `null` for none.
     * @return one of [choices].
     * @throws IllegalArgumentException if [choices] is empty or [default] is not one of them, whether or not the
     * terminal could answer; the command then ends with [CommandExitCodes.SOFTWARE].
     * @since 1.1.0
     */
    public suspend fun select(question: String, choices: List<String>, default: String?): String {
        val shown = choices.immutableList()
        val cursor = cursorOf(choices = shown, default = default)
        val index = answered(question = question, default = cursor.takeIf { default != null }) {
            SelectPrompt(question = question, choices = shown, cursor = cursor, wording = wording)
        }
        return shown[index]
    }

    /**
     * Asks [question] and returns the [choices] the user marks with the arrow keys and Space, once they press Enter.
     *
     * The choices in [default] start marked. The answer lists the marked choices in the order of [choices], and may
     * be empty. It asks only where [ask] does and otherwise answers with [default], in the order of [choices],
     * without writing anything. The question and the choices are escaped before they are shown. The prompt is drawn
     * on the standard output; Ctrl+C or the end of the input cancels it and ends the command with
     * [CommandExitCodes.CANCELLED], 130.
     *
     * It reads what the user types on the thread of the caller, which it blocks for at most 50 ms between two
     * checks for cancellation. On WebAssembly it never asks and answers as where nobody can answer. It must not run
     * inside the block of [spinner], which would draw over the prompt.
     *
     * @param question the question, a single line, such as `Features`.
     * @param choices the choices, in the order they are shown; at least one.
     * @param default the choices that start marked and the answer where nobody can answer; each one of [choices].
     * @return the marked choices, in the order of [choices].
     * @throws IllegalArgumentException if [choices] is empty or [default] holds a text that is not one of them,
     * whether or not the terminal could answer; the command then ends with [CommandExitCodes.SOFTWARE].
     * @since 1.1.0
     */
    public suspend fun multiSelect(question: String, choices: List<String>, default: List<String>): List<String> {
        val shown = choices.immutableList()
        require(shown.containsAll(default)) { UNKNOWN_DEFAULT }
        requireSelectable(choices = shown, cursor = 0)
        val chosen = default.map { choice -> shown.indexOf(choice) }.toSet()
        val indices = answered(question = question, default = chosen.sorted()) {
            MultiSelectPrompt(question = question, choices = shown, chosen = chosen, wording = wording)
        }
        return indices.map { index -> shown[index] }.immutableList()
    }

    /**
     * Asks for a new secret twice, until both answers are the same, without showing what is typed.
     *
     * @param question the question of the first prompt.
     * @param repeated the question of the second prompt.
     * @return the secret, never empty.
     * @since 1.1.0
     */
    public suspend fun newSecret(question: String, repeated: String): String {
        var problem: String? = null
        while (true) {
            val hint = problem
            val first = answered(question = question, default = null) { newSecretPrompt(question, hint) }
            val second = answered(question = repeated, default = null) { newSecretPrompt(repeated, problem = null) }
            if (first == second) return first
            problem = wording.text(Message.ANSWERS_DIFFER)
        }
    }

    /**
     * Shows how much of some work is done while [block] does it.
     *
     * On an interactive terminal with cursor control a bar and the share in percent are redrawn on the standard error
     * and removed at the end; elsewhere the label is written once, so a log holds one line. For work whose amount is
     * unknown there is [spinner].
     *
     * @param T the type of the result.
     * @param label what is being done; klix escapes it.
     * @param total how much there is to do, such as a number of files or bytes, not negative;
     * nothing to do is shown as done.
     * @param block the work, which calls [ProgressScope.advance].
     * @return the result of [block].
     * @throws IllegalArgumentException if [total] is negative.
     * @since 1.1.0
     */
    public suspend fun <T> progress(label: String, total: Long, block: suspend ProgressScope.() -> T): T =
        progressing(terminal = terminal, label = label, total = total, interval = PROGRESS_INTERVAL, block = block)

    /**
     * Writes a table to the standard output: a line of headings and a line for every row.
     *
     * The columns are as wide as their widest cell. On an interactive terminal the widest ones are narrowed until the
     * table fits, and a cell that is cut ends with `…`; elsewhere every cell is whole, and a cell
     * wider than 100 characters moves the ones after it.
     *
     * @param block the columns and the rows.
     * @throws IllegalArgumentException if the table has no column or breaks a rule of [TableScope].
     * @since 1.1.0
     */
    public fun table(block: TableScope.() -> Unit) {
        val scope = TableScope()
        scope.block()
        scope.build().writeTo(terminal)
    }

    private fun newSecretPrompt(question: String, problem: String?): Prompt<String> = TextPrompt(
        question = question,
        isHidden = true,
        default = null,
        problem = problem,
        wording = wording,
    ) { input -> wording.text(Message.ANSWER_NEEDED).takeIf { input.isEmpty() } }

    private suspend fun typed(question: String, default: String?, isHidden: Boolean): String {
        require(default == null || default.isNotEmpty()) { EMPTY_DEFAULT }
        return answered(question = question, default = default) {
            TextPrompt(question = question, isHidden = isHidden, default = default, wording = wording) { input ->
                wording.text(Message.ANSWER_NEEDED).takeIf { input.isEmpty() && default == null }
            }
        }
    }

    private fun unanswerable(question: String): CommandFailure = CommandFailure(
        reason = wording.text(Message.NO_TERMINAL, "question" to SafeText.quoted(question)),
        exitCode = CommandExitCodes.FAILURE,
    )

    private suspend fun <T : Any> answered(question: String, default: T?, prompt: () -> Prompt<T>): T {
        if (isPrompting) return asked(terminal = terminal, prompt = prompt(), wording = wording)
        return default ?: throw unanswerable(question)
    }
}

private fun cursorOf(choices: List<String>, default: String?): Int {
    require(default == null || default in choices) { UNKNOWN_DEFAULT }
    val cursor = default?.let { choice -> choices.indexOf(choice) } ?: 0
    requireSelectable(choices = choices, cursor = cursor)
    return cursor
}
