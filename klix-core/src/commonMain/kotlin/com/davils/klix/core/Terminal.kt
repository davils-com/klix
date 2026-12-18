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
         * process has a terminal, except on Windows, where it has none yet; on Linux and macOS when the standard
         * output and the standard error are terminals; on Windows when virtual terminal processing could be switched
         * on for both consoles, a mode that stays on after the process ends. It has styles when it has cursor
         * control and `NO_COLOR` is unset or empty. On WebAssembly it has neither.
         *
         * @return the terminal of the running process.
         * @since 1.0.0
         */
        public fun standard(): Terminal = standardTerminal()
    }
}
