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
package com.davils.klix.core.declaration

import com.davils.klix.core.CommandExitCodes
import com.davils.klix.core.fixture.executed
import com.davils.klix.core.fixture.problemsOf
import com.davils.klix.core.fixture.prompting
import com.davils.klix.core.fixture.ran
import com.davils.klix.core.fixture.withoutOwnSequences
import com.davils.kore.core.arguments.conversion.Converters
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain

private const val UNKNOWN: String = "does not exist"
private const val KNOWN: String = "known"
private const val PORT: String = "--port"
private const val TOKEN: String = "--token"
private const val HUNTER: String = "hunter2"
private const val FROM: String = "--from"
private const val TO: String = "--to"
private const val ENTER: String = "\r"
private const val DEFAULT_PORT: Int = 8080
private const val LAST_PORT: Int = 65_535
private const val FIRST_FREE_PORT: Int = 1024

private val listening: CommandBuilder.() -> Unit = {
    val port by defaulted(PORT, default = DEFAULT_PORT, type = Converters.int) {
        inRange(1..LAST_PORT)
        validate { value -> if (value < FIRST_FREE_PORT) warn("needs the rights of an administrator") }
        fromEnvironment("PORT")
    }
    run { terminal.write(port.toString()) }
}

class ValueRuleTest : FunSpec({
    context("a rule of a value") {
        test("refuses what it does not allow, with its reason") {
            problemsOf(PORT, "0", declaration = listening) shouldContainExactly
                listOf("""error: invalid value for "--port": "0" must be within 1..65535""")
        }

        test("applies to the environment, and names it") {
            problemsOf(environment = mapOf("PORT" to "0"), declaration = listening) shouldContainExactly listOf(
                """error: invalid value for "--port" in the environment variable "PORT": "0" must be within 1..65535""",
            )
        }

        test("may only warn") {
            val shown = ran(PORT, "80", declaration = listening)

            shown.stdout shouldBe "80"
            shown.stderr shouldBe """warning: "--port": needs the rights of an administrator""" + "\n"
        }

        test("does not see a default") {
            val shown = ran {
                val port by defaulted(PORT, default = 0, type = Converters.int) { inRange(1..2) }
                run { terminal.write(port.toString()) }
            }

            shown.stdout shouldBe "0"
        }

        test("never shows its message for a sensitive value") {
            val problems = problemsOf(TOKEN, HUNTER) {
                optional(TOKEN) {
                    sensitive()
                    validate { value -> fail("is $value") }
                }
                run {}
            }

            problems shouldContainExactly
                listOf("""error: invalid value for "--token": **** is not allowed""")
        }

        test("refuses the value when it fails itself") {
            val problems = problemsOf(TOKEN, HUNTER) {
                optional(TOKEN) { validate { error("broken") } }
                run {}
            }

            problems shouldContainExactly listOf("""error: invalid value for "--token": "hunter2" is not allowed""")
        }

        test("asks again at a prompt") {
            val execution = executed(prompting(listOf("0", ENTER, "\u007F", "7", ENTER))) {
                val port by required(PORT, type = Converters.int) {
                    inRange(1..9)
                    prompt("Port")
                }
                run { terminal.write("chosen $port") }
            }

            withoutOwnSequences(execution.stdout) shouldContain "must be within 1..9"
            execution.stdout shouldContain "chosen 7"
        }
    }

    context("a condition that may suspend") {
        val checking: CommandBuilder.() -> Unit = {
            val name by required(TOKEN) {
                check(UNKNOWN) { value -> value == KNOWN }
                prompt("Name")
            }
            run { terminal.write("found $name") }
        }

        test("refuses what does not meet it") {
            problemsOf(TOKEN, "other", declaration = checking) shouldContainExactly
                listOf("""error: invalid value for "--token": "other" does not exist""")
            ran(TOKEN, KNOWN, declaration = checking).stdout shouldBe "found known"
        }

        test("refuses the value when it fails itself") {
            val problems = problemsOf(TOKEN, "x") {
                optional(TOKEN) { check(UNKNOWN) { error(HUNTER) } }
                run {}
            }

            problems shouldContainExactly listOf("""error: invalid value for "--token": "x" is not allowed""")
        }

        test("asks again at a prompt") {
            val execution = executed(prompting(listOf("other", ENTER, KNOWN, ENTER)), declaration = checking)

            withoutOwnSequences(execution.stdout) shouldContain UNKNOWN
            execution.stdout shouldContain "found known"
        }

        test("asks again for a choice") {
            val execution = executed(prompting(listOf(ENTER, "\u001B[B", ENTER))) {
                val size by required("--size", type = Converters.choice("small", "large")) {
                    check("is sold out") { value -> value == "large" }
                    prompt("Size")
                }
                run { terminal.write("took $size") }
            }

            execution.stderr shouldContain """invalid value for "--size": "small" is sold out"""
            execution.stdout shouldContain "took large"
        }
    }

    context("a rule over several values") {
        val ranging: CommandBuilder.() -> Unit = {
            val from by defaulted(FROM, default = 1, type = Converters.int)
            val to by defaulted(TO, default = 2, type = Converters.int)
            validate {
                if (from > to) fail("--from is after --to")
                if (from == to) warn("the range is empty")
            }
            run { terminal.write("$from..$to") }
        }

        test("refuses the command line") {
            val shown = ran(FROM, "3", declaration = ranging)

            shown.exitCode shouldBe CommandExitCodes.USAGE
            shown.stdout shouldBe ""
            shown.stderr shouldBe """
                |error: --from is after --to
                |
                |Run "tool --help" for usage.
                |
            """.trimMargin()
        }

        test("may only warn") {
            val shown = ran(FROM, "2", declaration = ranging)

            shown.stdout shouldBe "2..2"
            shown.stderr shouldBe "warning: the range is empty\n"
        }

        test("ends the tool without its message when it fails") {
            val shown = ran {
                validate { error(HUNTER) }
                run {}
            }

            shown.exitCode shouldBe CommandExitCodes.SOFTWARE
            shown.stderr shouldNotContain HUNTER
        }
    }

    context("a new secret") {
        test("is asked for twice until both answers are the same") {
            val typed = listOf("one", ENTER, "two", ENTER, "one", ENTER, "one", ENTER)
            val execution = executed(prompting(typed)) {
                val token by required(TOKEN) {
                    sensitive()
                    prompt("New token", repeated = "Again")
                }
                run { terminal.write("length ${token.length}") }
            }

            withoutOwnSequences(execution.stdout) shouldContain "the answers differ, try again"
            execution.stdout shouldContain "length 3"
        }

        test("is asked for twice inside an action too") {
            val typed = listOf("one", ENTER, "two", ENTER, "one", ENTER, "one", ENTER)
            val execution = executed(prompting(typed)) {
                run { terminal.write("length ${newSecret("New token", repeated = "Again").length}") }
            }

            withoutOwnSequences(execution.stdout) shouldContain "the answers differ, try again"
            execution.stdout shouldContain "length 3"
        }

        test("needs an interactive terminal") {
            ran { run { newSecret("New token", repeated = "Again") } }.stderr shouldBe
                """error: cannot ask "New token" without an interactive terminal""" + "\n"
        }
    }
})
