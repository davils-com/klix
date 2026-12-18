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
package com.davils.klix.testing

import com.davils.klix.core.Terminal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

private const val DEFAULT_COLUMNS: Int = 80
private const val DEFAULT_ROWS: Int = 24

/**
 * A [Terminal] for tests, which types a script into the prompts of a tool and keeps what the tool wrote, raw and as
 * the lines of a screen. It is meant for tests and never for production.
 *
 * It is interactive, has cursor control and has input, so klix prompts on it as on the terminal of a person, and it
 * shows styles unless [hasStyles] says otherwise:
 *
 * ```kotlin
 * val terminal = ScriptedTerminal("demo", Keys.ENTER, Keys.DOWN, Keys.ENTER)
 * val exitCode = tool.execute(argv = listOf("init"), environment = emptyMap(), terminal = terminal)
 * terminal.screen shouldBe listOf("✔ Project name · demo", "✔ Template · service")
 * ```
 *
 * Every element of the script is handed to the tool as one chunk of input, in the order given. A prompt takes chunks
 * until it is answered, and the chunks it did not take stay for the next prompt; when the script is used up, the input
 * ends, which cancels a prompt that is still asking. A chunk belongs to one prompt: the keys after the one that answers
 * it in the same chunk are dropped, as on a real terminal, so the keys of the next answer go into elements of their
 * own: after `"demo", Keys.ENTER, Keys.DOWN, Keys.ENTER` the selection that follows the text prompt moves down, after
 * `"demo" + Keys.ENTER + Keys.DOWN, Keys.ENTER` it does not. [Keys] holds the text of the keys that drive the prompts.
 *
 * [screen] interprets only the control sequences that klix writes, which is enough for the output of klix and not for
 * that of an arbitrary program. It is not safe for use by several threads at once.
 *
 * @param input the script: the chunks of text the user types, in order, such as `"demo"` or [Keys.ENTER].
 * @param columns the width of the terminal in columns, at which [screen] wraps its lines; 80 by default.
 * @param rows the height of the terminal in rows; 24 by default.
 * @param hasStyles whether the terminal shows ANSI styles; `true` by default.
 * @throws IllegalArgumentException if [columns] or [rows] is less than 1.
 * @since 1.1.0
 */
public class ScriptedTerminal(
    vararg input: String,
    override val columns: Int = DEFAULT_COLUMNS,
    override val rows: Int = DEFAULT_ROWS,
    override val hasStyles: Boolean = true,
) : Terminal {
    init {
        require(columns >= 1) { "A scripted terminal needs at least one column" }
        require(rows >= 1) { "A scripted terminal needs at least one row" }
    }

    private val script: List<String> = input.toList()
    private val standardOutput: StringBuilder = StringBuilder()
    private val standardError: StringBuilder = StringBuilder()
    private val display: Screen = Screen(columns)
    private var consumed: Int = 0

    override val isInteractive: Boolean = true
    override val hasCursorControl: Boolean = true
    override val hasInput: Boolean = true

    /**
     * Everything written to the standard output so far, as written, with every control sequence.
     *
     * @since 1.1.0
     */
    public val output: String get() = standardOutput.toString()

    /**
     * Everything written to the standard error so far, as written, with every control sequence.
     *
     * @since 1.1.0
     */
    public val errorOutput: String get() = standardError.toString()

    /**
     * The lines the terminal shows now, from the standard output and the standard error in the order they were written.
     *
     * A line holds what is visible on it, without styles and without trailing spaces, and the empty lines after the
     * last visible one are left out. The screen keeps every line and scrolls nothing away. Printable text wraps at
     * [columns], and every code point takes one column. The screen follows only what klix writes: a line break, which
     * also returns to the first column, a carriage return, the cursor moving up (`ESC[nA`), erasing to the end of the
     * line (`ESC[K`) and below the cursor (`ESC[J`), hiding and showing the cursor (`ESC[?25l`, `ESC[?25h`) and
     * styles (`ESC[…m`), which it drops. Any other control sequence is dropped and changes nothing, as are any
     * other control character and an escape that starts no control sequence; a control sequence split between two
     * writes is not recognised.
     *
     * @since 1.1.0
     */
    public val screen: List<String> get() = display.lines

    /**
     * Whether the cursor is visible now: `true` until klix hides it and again after klix shows it.
     *
     * @since 1.1.0
     */
    public val isCursorVisible: Boolean get() = display.isCursorVisible

    override suspend fun <T> readingInput(block: suspend (input: Flow<String>) -> T): T = block(remainingInput())

    override fun write(text: String) {
        standardOutput.append(text)
        display.written(text)
    }

    override fun writeError(text: String) {
        standardError.append(text)
        display.written(text)
    }

    private fun remainingInput(): Flow<String> = flow {
        while (consumed < script.size) {
            val chunk = script[consumed]
            consumed += 1
            emit(chunk)
        }
    }
}
