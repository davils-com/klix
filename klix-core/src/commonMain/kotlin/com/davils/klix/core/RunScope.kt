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

import com.davils.klix.core.internal.CommandFailure
import com.davils.klix.core.internal.painted
import com.davils.knot.shutdown.exit.ExitCode
import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText
import com.davils.kore.core.Limits as KoreLimits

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
     * `Limits.MAX_MESSAGE_LENGTH`. It is wrapped in the codes of [styles] and a reset only when [terminal] supports
     * styles; otherwise it is returned plain. Its result is meant for [Terminal.write] and [Terminal.writeError]: [success],
     * [warning] and [fail] escape their message themselves and would show the codes of a style as text.
     *
     * @param text the text.
     * @param styles the styles of the text, applied together; none for plain text.
     * @return the escaped text, styled for [terminal].
     * @since 1.1.0
     */
    @OptIn(DavilsInternal::class)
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
}
