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

import com.davils.klix.core.internal.standardTerminal
import kotlinx.coroutines.flow.Flow

private const val DEFAULT_COLUMNS: Int = 80
private const val DEFAULT_ROWS: Int = 24

/**
 * The terminal a command line program reads from and writes to.
 *
 * A [Cli] writes its help and its results to [write] and its errors and warnings to [writeError]. Every text it writes
 * is escaped already, so an implementation writes it as given. What an implementation throws is thrown on out of
 * [Cli.execute]. An implementation must be safe to call from the coroutine that executes the command.
 *
 * @since 1.0.0
 */
public interface Terminal {
    /**
     * Whether a person can answer on this terminal, which is `false` for a pipe, a file or a build server.
     *
     * @since 1.0.0
     */
    public val isInteractive: Boolean

    /**
     * Whether this terminal shows ANSI styles, such as colours.
     *
     * klix writes a style only when it holds. It is `false` unless an implementation overrides it, which a terminal
     * that does not show ANSI styles never does. `NO_COLOR` switches it off, and a terminal that has it has
     * [hasCursorControl] as well.
     *
     * @since 1.1.0
     */
    public val hasStyles: Boolean get() = false

    /**
     * Whether this terminal interprets ANSI control sequences, so that klix may move its cursor and redraw lines.
     *
     * klix hides the cursor, clears a line or redraws only when it holds. Its default follows [hasStyles]. `TERM=dumb`
     * switches it off, and `NO_COLOR` does not, because the variable asks for no colour and not for a terminal
     * that cannot redraw.
     *
     * @since 1.1.0
     */
    public val hasCursorControl: Boolean get() = hasStyles

    /**
     * The width of this terminal in columns, at least 1.
     *
     * It is read on every access, so it follows a window that the user resizes. An implementation that knows no size
     * reports 80.
     *
     * @since 1.1.0
     */
    public val columns: Int get() = DEFAULT_COLUMNS

    /**
     * The height of this terminal in rows, at least 1.
     *
     * It is read on every access, so it follows a window that the user resizes. An implementation that knows no size
     * reports 24.
     *
     * @since 1.1.0
     */
    public val rows: Int get() = DEFAULT_ROWS

    /**
     * Whether [readingInput] can hand out what the user types on this terminal.
     *
     * klix reads input only when it holds, and a terminal without it is one where klix does not prompt, so a prompt
     * takes its non-interactive answer. It is `false` unless an implementation overrides it, so a terminal that does
     * not override [readingInput] reports no input, even when it is interactive.
     *
     * @since 1.1.0
     */
    public val hasInput: Boolean get() = false

    /**
     * Runs [block] with the text the user types, read in raw mode.
     *
     * Raw mode holds only for [block]: the terminal passes every key on as it is typed and echoes nothing in the
     * meantime, and it is left again however [block] ends. A chunk is what one read delivered, so it may hold one key,
     * a part of an escape sequence or a whole paste. `"\u0004"` (Ctrl+D) ends the input, and it is also what a closed
     * input delivers. The flow reads on the thread of the caller and blocks it for at most 50 ms between two checks for
     * cancellation.
     *
     * It is meant to be called only when [hasInput] holds. Unless an implementation overrides it, it throws an
     * [IllegalStateException].
     *
     * @param T the type [block] returns.
     * @param block receives the typed chunks and runs while raw mode holds.
     * @return what [block] returns.
     * @throws IllegalStateException when this terminal reads no input or cannot switch to raw mode.
     * @since 1.1.0
     */
    public suspend fun <T> readingInput(block: suspend (input: Flow<String>) -> T): T =
        error("This terminal reads no input")

    /**
     * Writes [text] to the standard output, as given.
     *
     * @param text the text, with its own line breaks.
     * @since 1.0.0
     */
    public fun write(text: String)

    /**
     * Writes [text] and a line break to the standard output, as given.
     *
     * The line break is `\n` on every target. Unless an implementation overrides it, it writes through [write].
     *
     * @param text the text of the line, without its line break; empty for an empty line.
     * @since 1.0.0
     */
    public fun writeln(text: String = "") {
        write("$text\n")
    }

    /**
     * Writes [text] to the standard error, as given.
     *
     * @param text the text, with its own line breaks.
     * @since 1.0.0
     */
    public fun writeError(text: String)

    /**
     * Creates terminals.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * Returns the terminal of the running process: its standard output and standard error.
         *
         * On the JVM it is interactive when the process has a console that is a terminal. On Kotlin/Native it is
         * interactive when the standard input and the standard output are both terminals; it writes to a Windows
         * console through the console API, so text beyond ASCII shows whatever the code page of the console, and
         * everywhere else the text as UTF-8 through the C library. On WebAssembly it writes through `process.stdout`
         * and `process.stderr` under Node.js, through the console otherwise, and it is never interactive, so a
         * command behaves there as on a build server.
         *
         * It has cursor control when `TERM` is not `dumb` and the output reaches a terminal: on the JVM when the
         * process has a terminal; on Linux and macOS when the standard output and the standard error are terminals;
         * on Windows, on the JVM as on Kotlin/Native, when virtual terminal processing could also be switched on for
         * both consoles, a mode that stays on after the process ends. It has styles when it has cursor control and
         * `NO_COLOR` is unset or empty. On WebAssembly it has neither.
         *
         * On the JVM, raw mode, the input, the size of the terminal and, on Windows, cursor control go through the
         * foreign function API of the JDK, to the C library on Linux on x86_64 and aarch64 and on macOS and to
         * `kernel32` on Windows, and only when the tool grants klix native access: with
         * `--enable-native-access=com.davils.klix.core` on the module path, `--enable-native-access=ALL-UNNAMED` on
         * the class path or `Enable-Native-Access: ALL-UNNAMED` in the manifest of a JAR started with `java -jar`.
         * Without the grant, or on any other system, it never calls native code and the JVM never warns: it has no
         * input, so [hasInput] is `false` and klix does not prompt on it, its size is the default, and on Windows it
         * has no cursor control and no styles.
         *
         * It has input when it is interactive: on Kotlin/Native always then, on the JVM only with the grant on one of
         * these systems, and on WebAssembly never.
         *
         * @return the terminal of the running process.
         * @since 1.0.0
         */
        public fun standard(): Terminal = standardTerminal()
    }
}
