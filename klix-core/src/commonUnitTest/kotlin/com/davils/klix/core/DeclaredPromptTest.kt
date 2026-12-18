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

import com.davils.klix.core.fixture.RecordingTerminal
import com.davils.klix.core.fixture.executed
import com.davils.klix.core.fixture.prompting
import com.davils.kore.core.arguments.conversion.Converter
import com.davils.kore.core.arguments.conversion.Converters
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val ENTER: String = "\r"
private const val DOWN: String = "\u001B[B"
private const val SPACE: String = " "
private const val BACKSPACE: String = "\u007F"
private const val CTRL_C: String = "\u0003"
private const val FRAME_START: String = "\r\u001B[J"
private const val DEMO: String = "demo"
private const val NAME: String = "name"
private const val PROJECT_NAME: String = "Project name"
private const val SECRET: String = "hunter2"
private const val DEFAULT_PORT: Int = 8080
private const val TYPED_PORT: Int = 80
private const val RETRIES: Int = 42
private const val PORT: String = "--port"
private const val TOKEN: String = "--token"
private const val TEMPLATE: String = "--template"
private const val YES: String = "--yes"
private const val YES_VARIABLE: String = "TOOL_YES"
private const val LIBRARY: String = "library"
private const val SERVICE: String = "service"
private const val MISSING_PORT: String = """error: missing option "--port"""" + "\n"

private val refusingAsBroken: Converter<Int> = object : Converter<Int> {
    override val typeName: String = "port"

    override fun convert(raw: String): Int = error("broken")
}

private fun framesOf(stdout: String): List<List<String>> {
    val frames = stdout.split(FRAME_START).drop(1)
    return frames.map { frame -> frame.lines() }
}

private fun firstLinesOf(stdout: String): List<String> = framesOf(stdout).map { frame -> frame.first() }

class DeclaredPromptTest : FunSpec({
    context("a missing value with a question") {
        test("asks for a missing argument") {
            val values = mutableListOf<Any?>()

            val execution = executed(prompting(listOf(DEMO, ENTER))) {
                val name by argument(NAME) { prompt(PROJECT_NAME) }
                run { values += name }
            }

            execution.exitCode shouldBe CommandExitCodes.SUCCESS
            values shouldBe listOf(DEMO)
            firstLinesOf(execution.stdout).first() shouldBe "? Project name"
        }

        test("does not ask for a given value") {
            val terminal = prompting(listOf(DEMO, ENTER))

            val execution = executed(terminal, argv = listOf(DEMO)) {
                argument(NAME) { prompt(PROJECT_NAME) }
                run {}
            }

            execution.stdout shouldBe ""
            terminal.readings shouldBe 0
        }

        test("does not ask when the environment gives it") {
            val values = mutableListOf<Any?>()

            val execution = executed(prompting(listOf(DEMO, ENTER)), environment = mapOf("TOKEN" to "x")) {
                val token by required(TOKEN) {
                    fromEnvironment("TOKEN")
                    prompt("Token")
                }
                run { values += token }
            }

            execution.stdout shouldBe ""
            values shouldBe listOf("x")
        }

        test("selects among the choices of the converter") {
            val values = mutableListOf<Any?>()

            val execution = executed(prompting(listOf(DOWN, ENTER))) {
                val template by defaulted(TEMPLATE, default = LIBRARY, type = Converters.choice(LIBRARY, SERVICE)) {
                    prompt("Template")
                }
                run { values += template }
            }

            values shouldBe listOf(SERVICE)
            framesOf(execution.stdout).first()[1] shouldBe "❯ library"
        }

        test("starts the selection on the default") {
            val values = mutableListOf<Any?>()

            executed(prompting(listOf(ENTER))) {
                val template by defaulted(TEMPLATE, default = SERVICE, type = Converters.choice(LIBRARY, SERVICE)) {
                    prompt("Template")
                }
                run { values += template }
            }

            values shouldBe listOf(SERVICE)
        }

        test("asks again on an invalid value") {
            val values = mutableListOf<Any?>()

            val execution = executed(prompting(listOf("x", ENTER, "$BACKSPACE$DEFAULT_PORT", ENTER))) {
                val port by required(PORT, type = Converters.int) { prompt("Port") }
                run { values += port }
            }

            values shouldBe listOf(DEFAULT_PORT)
            firstLinesOf(execution.stdout).any { line -> line.endsWith("is not a valid integer") } shouldBe true
        }

        test("names the type when the converter fails without a reason") {
            val execution = executed(prompting(listOf("x", ENTER))) {
                required(PORT, type = refusingAsBroken) { prompt("Port") }
                run {}
            }

            execution.exitCode shouldBe CommandExitCodes.CANCELLED
            firstLinesOf(execution.stdout).any { line -> line.endsWith("could not be read as port") } shouldBe true
        }

        test("refuses an empty answer to a required value") {
            val values = mutableListOf<Any?>()

            val execution = executed(prompting(listOf(ENTER, DEMO, ENTER))) {
                val name by argument(NAME) { prompt(PROJECT_NAME) }
                run { values += name }
            }

            values shouldBe listOf(DEMO)
            firstLinesOf(execution.stdout).any { line -> line.endsWith("enter a value") } shouldBe true
        }

        test("takes the default on an empty answer") {
            val values = mutableListOf<Any?>()

            val execution = executed(prompting(listOf(ENTER))) {
                val port by defaulted(PORT, default = DEFAULT_PORT, type = Converters.int) { prompt("Port") }
                run { values += port }
            }

            values shouldBe listOf(DEFAULT_PORT)
            firstLinesOf(execution.stdout).first() shouldBe "? Port  (default: $DEFAULT_PORT)"
        }

        test("leaves an optional value out on an empty answer") {
            val values = mutableListOf<Any?>()

            executed(prompting(listOf(ENTER))) {
                val label by optional("--label") { prompt("Label") }
                run { values += label }
            }

            values shouldBe listOf(null)
        }

        test("converts a typed answer") {
            val values = mutableListOf<Any?>()

            executed(prompting(listOf(RETRIES.toString(), ENTER))) {
                val retries by optional("--retries", type = Converters.int) { prompt("Retries") }
                run { values += retries }
            }

            values shouldBe listOf(RETRIES)
        }

        test("confirms a flag, no by default") {
            val values = mutableListOf<Any?>()

            val execution = executed(prompting(listOf(ENTER))) {
                val isForced by flag("--force") { prompt("Overwrite?") }
                run { values += isForced }
            }

            values shouldBe listOf(false)
            firstLinesOf(execution.stdout).first() shouldBe "? Overwrite? (y/N)"
        }

        test("confirms a flag with yes") {
            val values = mutableListOf<Any?>()

            executed(prompting(listOf("y"))) {
                val isForced by flag("--force") { prompt("Overwrite?") }
                run { values += isForced }
            }

            values shouldBe listOf(true)
        }

        test("selects several among the choices of a multiple value") {
            val values = mutableListOf<Any?>()

            executed(prompting(listOf(DOWN, SPACE, ENTER))) {
                val features by multiple("--feature", type = Converters.choice("docs", "testing")) {
                    prompt("Features")
                }
                run { values.add(features) }
            }

            values shouldBe listOf(listOf("testing"))
        }

        test("asks for a sensitive value without showing it") {
            val values = mutableListOf<Any?>()

            val execution = executed(prompting(listOf(SECRET, ENTER))) {
                val token by required(TOKEN) {
                    sensitive()
                    prompt("Token")
                }
                run { values += token }
            }

            values shouldBe listOf(SECRET)
            execution.stdout.contains(SECRET) shouldBe false
            firstLinesOf(execution.stdout).first() shouldBe "? Token  (typing is hidden)"
        }

        test("asks the values of a parent command first, each in the order of its declaration") {
            val values = mutableListOf<Any?>()

            executed(prompting(listOf("acme", ENTER, "eu", ENTER, DEMO, ENTER)), argv = listOf("init")) {
                val organisation by required("--org") { prompt("Organisation") }
                val region by required("--region") { prompt("Region") }
                command("init") {
                    val name by argument(NAME) { prompt(PROJECT_NAME) }
                    run { values.addAll(listOf(organisation, region, name)) }
                }
            }

            values shouldBe listOf("acme", "eu", DEMO)
        }

        test("ends with 130 when a question is cancelled") {
            val values = mutableListOf<Any?>()

            val execution = executed(prompting(listOf(CTRL_C))) {
                val name by argument(NAME) { prompt(PROJECT_NAME) }
                run { values += name }
            }

            execution.exitCode shouldBe CommandExitCodes.CANCELLED
            execution.stderr shouldBe "error: cancelled\n"
            values shouldBe emptyList()
        }

        test("reports a missing value without a question as before") {
            val terminal = prompting(listOf(DEMO, ENTER))

            val execution = executed(terminal) {
                required(PORT)
                run {}
            }

            execution.exitCode shouldBe CommandExitCodes.USAGE
            execution.stderr.startsWith(MISSING_PORT) shouldBe true
            terminal.readings shouldBe 0
        }
    }

    context("where nobody can answer") {
        test("reports command-line errors before asking") {
            val terminal = prompting(listOf(DEMO, ENTER))

            val execution = executed(terminal, argv = listOf("--unknown")) {
                argument(NAME) { prompt(PROJECT_NAME) }
                run {}
            }

            execution.exitCode shouldBe CommandExitCodes.USAGE
            execution.stdout shouldBe ""
            terminal.readings shouldBe 0
        }

        test("falls back without a terminal") {
            val execution = executed(RecordingTerminal()) {
                required(PORT, type = Converters.int) { prompt("Port") }
                run {}
            }

            execution.exitCode shouldBe CommandExitCodes.USAGE
            execution.stderr.startsWith(MISSING_PORT) shouldBe true
        }

        test("reports a missing required value while a flag skips prompts") {
            val terminal = prompting(listOf(TYPED_PORT.toString(), ENTER))

            val execution = executed(terminal, argv = listOf(YES)) {
                flag(YES) { skipsPrompts() }
                required(PORT, type = Converters.int) { prompt("Port") }
                run {}
            }

            execution.exitCode shouldBe CommandExitCodes.USAGE
            execution.stderr.startsWith(MISSING_PORT) shouldBe true
            execution.stdout shouldBe ""
            terminal.readings shouldBe 0
        }

        test("takes the default while a flag of a parent command skips prompts") {
            val values = mutableListOf<Any?>()
            val terminal = prompting(listOf(TYPED_PORT.toString(), ENTER))

            executed(terminal, argv = listOf(YES, "init")) {
                flag(YES) { skipsPrompts() }
                command("init") {
                    val port by defaulted(PORT, default = DEFAULT_PORT, type = Converters.int) { prompt("Port") }
                    run { values += port }
                }
            }

            values shouldBe listOf(DEFAULT_PORT)
            terminal.readings shouldBe 0
        }

        test("asks while the flag that skips prompts is false") {
            val values = mutableListOf<Any?>()

            executed(prompting(listOf(TYPED_PORT.toString(), ENTER)), environment = mapOf(YES_VARIABLE to "false")) {
                flag(YES) {
                    skipsPrompts()
                    fromEnvironment(YES_VARIABLE)
                }
                val port by defaulted(PORT, default = DEFAULT_PORT, type = Converters.int) { prompt("Port") }
                run { values += port }
            }

            values shouldBe listOf(TYPED_PORT)
        }

        test("takes the default while the flag that skips prompts is true in the environment") {
            val terminal = prompting(listOf(TYPED_PORT.toString(), ENTER))

            executed(terminal, environment = mapOf(YES_VARIABLE to "true")) {
                flag(YES) {
                    skipsPrompts()
                    fromEnvironment(YES_VARIABLE)
                }
                defaulted(PORT, default = DEFAULT_PORT, type = Converters.int) { prompt("Port") }
                run {}
            }

            terminal.readings shouldBe 0
        }
    }
})
