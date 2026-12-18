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

import com.davils.klix.core.CommandExitCodes
import com.davils.klix.core.cli
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList

private const val TOOL: String = "tool"
private const val DEMO: String = "demo"
private const val LIBRARY: String = "library"
private const val NARROW: Int = 20
private const val SHORT: Int = 4
private const val DEFAULT_COLUMNS: Int = 80
private const val DEFAULT_ROWS: Int = 24

class ScriptedTerminalTest : FunSpec({
    context("readingInput") {
        test("answers two prompts of one run from one script") {
            val answers = mutableListOf<Any>()
            val terminal = ScriptedTerminal(DEMO, Keys.ENTER, "n")

            val exitCode = cli(TOOL) {
                run {
                    answers += ask("Name", default = null)
                    answers += confirm("Go?", default = true)
                }
            }.execute(argv = emptyList(), environment = emptyMap(), terminal = terminal)

            exitCode shouldBe CommandExitCodes.SUCCESS
            answers shouldBe listOf(DEMO, false)
        }

        test("drops the keys after the answer in the same element of the script") {
            val answers = mutableListOf<String>()
            val terminal = ScriptedTerminal(DEMO + Keys.ENTER + Keys.DOWN, Keys.ENTER)

            cli(TOOL) {
                run {
                    answers += ask("Name", default = null)
                    answers += select("Template", listOf(LIBRARY, "service"), default = LIBRARY)
                }
            }.execute(argv = emptyList(), environment = emptyMap(), terminal = terminal)

            answers shouldBe listOf(DEMO, LIBRARY)
        }

        test("cancels a prompt when the script runs out") {
            val terminal = ScriptedTerminal(DEMO)

            val exitCode = cli(TOOL) { run { ask("Name", default = null) } }
                .execute(argv = emptyList(), environment = emptyMap(), terminal = terminal)

            exitCode shouldBe CommandExitCodes.CANCELLED
            terminal.screen shouldBe listOf("✖ Name", "error: cancelled")
        }

        test("keeps what a reading left unread for the next one") {
            val terminal = ScriptedTerminal("a", "b", "c")

            val first = terminal.readingInput { input -> input.first() }
            val rest = terminal.readingInput { input -> input.toList() }

            first shouldBe "a"
            rest shouldBe listOf("b", "c")
        }

        test("completes at once when the script is used up") {
            val terminal = ScriptedTerminal("a")

            terminal.readingInput { input -> input.toList() }
            val rest = terminal.readingInput { input -> input.toList() }

            rest shouldBe emptyList()
        }
    }

    context("output") {
        test("holds the raw text of the standard output and of the standard error apart") {
            val terminal = ScriptedTerminal()

            terminal.write("\u001B[1mout\u001B[0m")
            terminal.writeError("err\n")
            terminal.writeln("put")

            terminal.output shouldBe "\u001B[1mout\u001B[0mput\n"
            terminal.errorOutput shouldBe "err\n"
        }
    }

    context("screen") {
        test("shows the standard output and the standard error in the order written") {
            val terminal = ScriptedTerminal()

            terminal.write("one\n")
            terminal.writeError("two\n")
            terminal.write("three")

            terminal.screen shouldBe listOf("one", "two", "three")
        }

        test("wraps at the columns of the terminal") {
            val terminal = ScriptedTerminal(columns = NARROW)

            terminal.write("a".repeat(NARROW + 1))

            terminal.screen shouldBe listOf("a".repeat(NARROW), "a")
        }

        test("shows the cursor until something hides it") {
            val terminal = ScriptedTerminal()
            val isVisibleAtFirst = terminal.isCursorVisible

            terminal.write("\u001B[?25l")

            isVisibleAtFirst shouldBe true
            terminal.isCursorVisible shouldBe false
        }
    }

    context("capabilities") {
        test("is an interactive terminal with cursor control, input and styles") {
            val terminal = ScriptedTerminal()

            listOf(terminal.isInteractive, terminal.hasCursorControl, terminal.hasInput, terminal.hasStyles) shouldBe
                listOf(true, true, true, true)
            listOf(terminal.columns, terminal.rows) shouldBe listOf(DEFAULT_COLUMNS, DEFAULT_ROWS)
        }

        test("takes its size and whether it shows styles") {
            val terminal = ScriptedTerminal(columns = NARROW, rows = SHORT, hasStyles = false)

            listOf(terminal.columns, terminal.rows) shouldBe listOf(NARROW, SHORT)
            terminal.hasStyles shouldBe false
        }

        test("draws a prompt without styles when it has none") {
            val terminal = ScriptedTerminal(DEMO, Keys.ENTER, hasStyles = false)

            cli(TOOL) { run { ask("Name", default = null) } }
                .execute(argv = emptyList(), environment = emptyMap(), terminal = terminal)

            terminal.output.contains("\u001B[0m") shouldBe false
            terminal.screen shouldBe listOf("✔ Name · demo")
        }

        test("refuses fewer than one column") {
            shouldThrow<IllegalArgumentException> { ScriptedTerminal(columns = 0) }
        }

        test("refuses fewer than one row") {
            shouldThrow<IllegalArgumentException> { ScriptedTerminal(rows = 0) }
        }
    }
})
