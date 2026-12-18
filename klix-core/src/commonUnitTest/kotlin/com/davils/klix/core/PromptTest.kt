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
import com.davils.klix.core.fixture.Executed
import com.davils.klix.core.fixture.RecordingTerminal
import com.davils.kore.testing.HostileFragments
import com.davils.kore.testing.isSafeToShow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val TOOL: String = "tool"
private const val NAME: String = "Name"
private const val DEMO: String = "demo"
private const val ENTER: String = "\r"
private const val DOWN: String = "\u001B[B"
private const val SPACE: String = " "
private const val CTRL_C: String = "\u0003"
private const val YES: String = "--yes"
private const val YES_VARIABLE: String = "TOOL_YES"
private const val SECRET: String = "hunter2"
private const val TOKEN: String = "Token"
private const val UNEXPECTED: String = """error: "tool" failed unexpectedly (IllegalArgumentException)""" + "\n"

private fun prompting(input: List<String> = emptyList()): RecordingTerminal =
    RecordingTerminal(isInteractive = true, hasCursorControl = true, hasInput = true, input = input)

private suspend fun executed(
    terminal: RecordingTerminal,
    argv: List<String> = emptyList(),
    environment: Map<String, String> = emptyMap(),
    declaration: CommandBuilder.() -> Unit,
): Executed {
    val exitCode = cli(TOOL, declaration).execute(argv = argv, environment = environment, terminal = terminal)
    return Executed(exitCode = exitCode, terminal = terminal)
}

class PromptTest : FunSpec({
    context("ask") {
        test("answers from the terminal") {
            val answers = mutableListOf<Any>()

            val execution = executed(prompting(listOf(DEMO, ENTER))) { run { answers += ask(NAME, default = null) } }

            execution.exitCode shouldBe CommandExitCodes.SUCCESS
            answers shouldBe listOf(DEMO)
        }

        test("answers with the default on an empty answer") {
            val answers = mutableListOf<Any>()

            executed(prompting(listOf(ENTER))) { run { answers += ask(NAME, default = DEMO) } }

            answers shouldBe listOf(DEMO)
        }

        test("refuses an empty answer") {
            val answers = mutableListOf<Any>()

            val execution = executed(prompting(listOf(ENTER, DEMO, ENTER))) {
                run { answers += ask(NAME, default = null) }
            }

            answers shouldBe listOf(DEMO)
            execution.stdout.contains("? Name  enter a value") shouldBe true
        }

        test("fails where nobody can answer and there is no default") {
            val execution = executed(RecordingTerminal()) { run { ask(NAME, default = null) } }

            execution.exitCode shouldBe CommandExitCodes.FAILURE
            execution.stderr shouldBe """error: cannot ask "Name" without an interactive terminal""" + "\n"
            execution.stdout shouldBe ""
        }

        test("escapes the question where nobody can answer") {
            val question = "Name${HostileFragments.CLEAR_SCREEN}${HostileFragments.FORGED_LOG_LINE}"

            val execution = executed(RecordingTerminal()) { run { ask(question, default = null) } }

            execution.stderr.lines().all { line -> isSafeToShow(line) } shouldBe true
            execution.stderr.lines().count { line -> line.isNotEmpty() } shouldBe 1
        }

        test("refuses an empty default") {
            val execution = executed(RecordingTerminal()) { run { ask(NAME, default = "") } }

            execution.exitCode shouldBe CommandExitCodes.SOFTWARE
            execution.stderr shouldBe UNEXPECTED
        }
    }

    context("secret") {
        test("answers from the terminal and never shows the answer") {
            val answers = mutableListOf<Any>()

            val execution = executed(prompting(listOf(SECRET, ENTER))) { run { answers += secret(TOKEN, null) } }

            answers shouldBe listOf(SECRET)
            execution.stdout.contains(SECRET) shouldBe false
            execution.stderr shouldBe ""
        }

        test("refuses an empty answer") {
            val answers = mutableListOf<Any>()

            val execution = executed(prompting(listOf(ENTER, SECRET, ENTER))) {
                run { answers += secret(TOKEN, default = null) }
            }

            answers shouldBe listOf(SECRET)
            execution.stdout.contains("? Token  enter a value") shouldBe true
        }

        test("answers with the default where nobody can answer and writes nothing") {
            val answers = mutableListOf<Any>()

            val execution = executed(RecordingTerminal()) { run { answers += secret(TOKEN, default = SECRET) } }

            answers shouldBe listOf(SECRET)
            execution.stdout shouldBe ""
            execution.stderr shouldBe ""
        }
    }

    context("confirm") {
        test("answers from the terminal") {
            val answers = mutableListOf<Any>()

            executed(prompting(listOf("n"))) { run { answers += confirm("Go?", default = true) } }

            answers shouldBe listOf(false)
        }

        test("answers with the default where nobody can answer") {
            val answers = mutableListOf<Any>()

            val execution = executed(RecordingTerminal()) { run { answers += confirm("Go?", default = true) } }

            answers shouldBe listOf(true)
            execution.stdout shouldBe ""
            execution.stderr shouldBe ""
        }
    }

    context("select") {
        test("answers with the choice under the cursor") {
            val answers = mutableListOf<Any>()

            executed(prompting(listOf(DOWN, ENTER))) {
                run { answers += select("T", listOf("a", "b", "c"), default = "a") }
            }

            answers shouldBe listOf("b")
        }

        test("starts on the default") {
            val answers = mutableListOf<Any>()

            executed(prompting(listOf(ENTER))) { run { answers += select("T", listOf("a", "b"), default = "b") } }

            answers shouldBe listOf("b")
        }

        test("starts on the first choice without a default") {
            val answers = mutableListOf<Any>()

            executed(prompting(listOf(ENTER))) { run { answers += select("T", listOf("a", "b"), default = null) } }

            answers shouldBe listOf("a")
        }

        test("fails where nobody can answer and there is no default") {
            val execution = executed(RecordingTerminal()) { run { select("T", listOf("a"), default = null) } }

            execution.exitCode shouldBe CommandExitCodes.FAILURE
            execution.stderr shouldBe """error: cannot ask "T" without an interactive terminal""" + "\n"
        }

        test("rejects a default that is not a choice") {
            val execution = executed(prompting(listOf(ENTER))) { run { select("T", listOf("a"), default = "z") } }

            execution.exitCode shouldBe CommandExitCodes.SOFTWARE
            execution.stderr shouldBe UNEXPECTED
            execution.stdout shouldBe ""
        }

        test("rejects a default that is not a choice where nobody can answer") {
            val execution = executed(RecordingTerminal()) { run { select("T", listOf("a"), default = "z") } }

            execution.exitCode shouldBe CommandExitCodes.SOFTWARE
        }

        test("rejects an empty list of choices") {
            val execution = executed(RecordingTerminal()) { run { select("T", emptyList(), default = null) } }

            execution.exitCode shouldBe CommandExitCodes.SOFTWARE
            execution.stderr shouldBe UNEXPECTED
        }
    }

    context("multiSelect") {
        test("answers with the chosen choices in their order") {
            val answers = mutableListOf<Any>()

            executed(prompting(listOf(SPACE, ENTER))) {
                run { answers.add(multiSelect("F", listOf("a", "b", "c"), default = listOf("c"))) }
            }

            answers shouldBe listOf(listOf("a", "c"))
        }

        test("answers with the default in the order of the choices where nobody can answer") {
            val answers = mutableListOf<Any>()

            executed(RecordingTerminal()) {
                run { answers.add(multiSelect("F", listOf("a", "b", "c"), default = listOf("c", "a"))) }
            }

            answers shouldBe listOf(listOf("a", "c"))
        }

        test("answers with nothing where nobody can answer and nothing is chosen") {
            val answers = mutableListOf<Any>()

            executed(RecordingTerminal()) { run { answers.add(multiSelect("F", listOf("a"), default = emptyList())) } }

            answers shouldBe listOf(emptyList<String>())
        }

        test("rejects a default that is not a choice") {
            val execution = executed(RecordingTerminal()) {
                run { multiSelect("F", listOf("a"), default = listOf("a", "z")) }
            }

            execution.exitCode shouldBe CommandExitCodes.SOFTWARE
            execution.stderr shouldBe UNEXPECTED
        }

        test("rejects an empty list of choices") {
            val execution = executed(RecordingTerminal()) { run { multiSelect("F", emptyList(), emptyList()) } }

            execution.exitCode shouldBe CommandExitCodes.SOFTWARE
        }
    }

    context("who may prompt") {
        test("skips prompts with the declared flag") {
            val answers = mutableListOf<Any>()
            val terminal = prompting(listOf(ENTER))

            val execution = executed(terminal, argv = listOf(YES)) {
                flag(YES, "-y") { skipsPrompts() }
                run { answers += select("T", listOf("a", "b"), default = "b") }
            }

            answers shouldBe listOf("b")
            execution.stdout shouldBe ""
            terminal.readings shouldBe 0
        }

        test("skips prompts with the short name of the declared flag") {
            val terminal = prompting(listOf(ENTER))

            executed(terminal, argv = listOf("-y")) {
                flag(YES, "-y") { skipsPrompts() }
                run { confirm("Go?", default = true) }
            }

            terminal.readings shouldBe 0
        }

        test("skips prompts with the environment variable of the declared flag") {
            val answers = mutableListOf<Any>()
            val terminal = prompting(listOf("n"))

            executed(terminal, environment = mapOf(YES_VARIABLE to "true")) {
                flag(YES) {
                    skipsPrompts()
                    fromEnvironment(YES_VARIABLE)
                }
                run { answers += confirm("Go?", default = true) }
            }

            answers shouldBe listOf(true)
            terminal.readings shouldBe 0
        }

        test("skips prompts with a declared flag of a parent command") {
            val terminal = prompting(listOf(ENTER))

            executed(terminal, argv = listOf(YES, "init")) {
                flag(YES) { skipsPrompts() }
                command("init") { run { confirm("Go?", default = true) } }
            }

            terminal.readings shouldBe 0
        }

        test("prompts while the declared flag is not given") {
            val answers = mutableListOf<Any>()
            val terminal = prompting(listOf("n"))

            executed(terminal, environment = mapOf(YES_VARIABLE to "false")) {
                flag(YES) {
                    skipsPrompts()
                    fromEnvironment(YES_VARIABLE)
                }
                run { answers += confirm("Go?", default = true) }
            }

            answers shouldBe listOf(false)
            terminal.readings shouldBe 1
        }

        test("prompts while a flag that does not skip prompts is given") {
            val terminal = prompting(listOf("y"))

            executed(terminal, argv = listOf(YES)) {
                flag(YES)
                run { confirm("Go?", default = false) }
            }

            terminal.readings shouldBe 1
        }

        test("does not prompt without cursor control") {
            val answers = mutableListOf<Any>()
            val terminal = RecordingTerminal(isInteractive = true, hasCursorControl = false, hasInput = true)

            val execution = executed(terminal) { run { answers += ask(NAME, default = DEMO) } }

            answers shouldBe listOf(DEMO)
            execution.stdout shouldBe ""
            terminal.readings shouldBe 0
        }

        test("does not prompt without input") {
            val answers = mutableListOf<Any>()
            val terminal = RecordingTerminal(isInteractive = true, hasCursorControl = true, hasInput = false)

            val execution = executed(terminal) { run { answers += ask(NAME, default = DEMO) } }

            answers shouldBe listOf(DEMO)
            execution.stdout shouldBe ""
            terminal.readings shouldBe 0
        }

        test("does not prompt on a terminal that is not interactive") {
            val terminal = RecordingTerminal(isInteractive = false, hasCursorControl = true, hasInput = true)

            executed(terminal) { run { confirm("Go?", default = true) } }

            terminal.readings shouldBe 0
        }
    }

    context("cancelling") {
        test("ends with 130 on Ctrl+C") {
            val answers = mutableListOf<Any>()

            val execution = executed(prompting(listOf(CTRL_C))) { run { answers += ask(NAME, default = DEMO) } }

            execution.exitCode shouldBe CommandExitCodes.CANCELLED
            execution.stderr shouldBe "error: cancelled\n"
            answers shouldBe emptyList()
        }

        test("ends with 130 at the end of input") {
            val execution = executed(prompting()) { run { confirm("Go?", default = true) } }

            execution.exitCode shouldBe CommandExitCodes.CANCELLED
            execution.stderr shouldBe "error: cancelled\n"
        }
    }
})
