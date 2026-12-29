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

import com.davils.klix.core.Limits
import com.davils.klix.core.cli
import com.davils.klix.core.fixture.Refused
import com.davils.klix.core.fixture.refusalsOf
import com.davils.kore.core.arguments.conversion.Converters
import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.collections.shouldContainExactly

private const val NAME: String = "--name"
private const val MODE: String = "--mode"
private const val SECRET: String = "--secret"
private const val INIT: String = "init"

private fun refused(problem: String, block: CommandBuilder.() -> Unit): Refused = Refused(problem) {
    block()
    run {}
}

private val values: List<Refused> = listOf(
    refused("""Command "tool" declares "--name" as negatable, which only a flag may""") {
        optional(NAME) { negatable() }
    },
    refused("""Command "tool" splits "--name", which only a value that may be repeated allows""") {
        optional(NAME) { split(",") }
    },
    refused("""Command "tool" splits "--name" at an empty delimiter""") {
        multiple(NAME) { split("") }
    },
    refused("""Command "tool" declares an implied value for "--name", which only an option with one value may have""") {
        multiple(NAME) { impliedValue("x") }
    },
    refused("""Command "tool" lets "--name" take unknown options, which only an argument with several values may""") {
        optional(NAME) { takesUnknownOptions() }
    },
    refused("""Command "tool" puts the argument "<name>" into a group, which only options may be in""") {
        val output = group("Output")
        argument("name") { inGroup(output) }
    },
    refused("""Command "tool" declares the argument "<name>" as deprecated, which only an option may be""") {
        argument("name") { deprecated() }
    },
    refused(
        """Command "tool" lets "--name" read the environment, which an option with several values at once may not""",
    ) {
        several(NAME, count = 2) { fromEnvironment("NAME") }
    },
    refused("""Command "tool" declares "--name" with the count 1..1, which is not within 2..${Limits.MAX_REPEATS}""") {
        several(NAME, count = 1)
    },
    refused("""Command "tool" declares "<name>" with the count 1..0, which is not within 0..${Limits.MAX_REPEATS}""") {
        arguments("name", count = IntRange.EMPTY)
    },
    refused(
        """Command "tool" declares "<name>" with the count 1..${Limits.MAX_REPEATS + 1}, """ +
            "which is not within 0..${Limits.MAX_REPEATS}",
    ) {
        arguments("name", count = 1..Limits.MAX_REPEATS + 1)
    },
    refused("""Command "tool" lets "--name" prompt, which a value of its kind may not""") {
        counted(NAME) { prompt("How often") }
    },
    refused("""Command "tool" repeats the question for "--name", which is chosen and not typed""") {
        flag(NAME) { prompt("Name", repeated = "Again") }
    },
    refused("""Command "tool" declares an empty question for "--name"""") {
        optional(NAME) { prompt("Name", repeated = " ") }
    },
    refused("""Command "tool" declares more than one argument with several values""") {
        arguments("first")
        arguments("second")
    },
    refused("""Command "tool" declares an optional argument next to one with several values""") {
        arguments("first")
        optionalArgument("second", type = Converters.int)
    },
    refused("""Command "tool" declares the option "--no-color" more than once""") {
        flag("--color") { negatable() }
        flag("--no-color")
    },
    refused("""Command "tool" declares the option "--name" more than once""") {
        optional(NAME)
        information(NAME) { "" }
    },
    refused("""Command "tool" declares the option name "--help", which klix reserves""") {
        information("--help") { "" }
    },
    refused("""Command "tool" declares the option name "--generate-completion", which klix reserves""") {
        completion()
        flag("--generate-completion")
    },
)

private val rules: List<Refused> = listOf(
    refused("""Command "tool" has a rule for "--nope", which is not one of its options""") {
        optional(NAME)
        exclusive(NAME, "--nope")
    },
    refused("""Command "tool" has a rule that names "--name" more than once""") {
        optional(NAME)
        requires(NAME, NAME)
    },
    refused("""Command "tool" has a rule with fewer than 2 options""") {
        optional(NAME)
        together(NAME)
    },
    refused("""Command "tool" has a rule with fewer than 1 options""") {
        optional(NAME)
        requires(NAME)
    },
    refused("""Command "tool" has a rule for "--mode", which is required or prompts""") {
        optional(NAME)
        required(MODE)
        exclusive(NAME, MODE)
    },
    refused("""Command "tool" has a rule for "--mode", which is required or prompts""") {
        optional(NAME)
        optional(MODE) { prompt("Mode") }
        together(NAME, MODE)
    },
    refused("""Command "tool" ties "--name", which prompts, to a choice""") {
        optional(NAME) { prompt("Name") }
        optional(MODE)
        onlyWith(option = MODE, value = "a", NAME)
    },
    refused("""Command "tool" ties options to "--secret", which is sensitive""") {
        optional(NAME)
        optional(SECRET) { sensitive() }
        onlyWith(option = SECRET, value = "a", NAME)
    },
    refused("""Command "tool" ties options to "--mode", whose value is known too late""") {
        optional(NAME)
        derived(MODE, default = { "a" })
        onlyWith(option = MODE, value = "a", NAME)
    },
    refused("""Command "tool" ties options to a value "--mode" cannot have""") {
        optional(NAME)
        optional(MODE, type = Converters.choice("a", "b"))
        onlyWith(option = MODE, value = "c", NAME)
    },
)

private val commands: List<Refused> = listOf(
    refused("""Command "tool" declares the alias "ci" more than once""") {
        command(INIT) { run {} }
        alias("ci", INIT)
        alias("ci", INIT)
    },
    refused("""Command "tool" declares the alias "Ci", which is not kebab case, such as "init"""") {
        command(INIT) { run {} }
        alias("Ci", INIT)
    },
    refused("""Command "tool" declares the alias "init", which is a command already""") {
        command(INIT) { run {} }
        alias(INIT, INIT)
    },
    refused("""Command "tool" declares the alias "ci", which does not start with one of its commands""") {
        command(INIT) { run {} }
        alias("other", INIT)
        alias("ci", "other")
    },
    refused("""Command "tool" declares the alias "ci" with more than ${Limits.MAX_ALIAS_WORDS} words""") {
        command(INIT) { run {} }
        alias("ci", INIT, *Array(Limits.MAX_ALIAS_WORDS) { "x" })
    },
    refused("""Command "tool" declares before { }, which only a command with subcommands may""") { before {} },
    refused("""Command "tool" declares before { } more than once""") {
        before {}
        before {}
        command(INIT) { run {} }
    },
    refused("""Command "tool" chains its subcommands but has none""") { chainsCommands() },
    refused("""Command "tool" chains its subcommands, so none of them may have subcommands""") {
        chainsCommands()
        command(INIT) { command("deep") { run {} } }
    },
    refused("""Command "tool init" declares that it ignores case, which only the root command may""") {
        command(INIT) {
            ignoresCase()
            run {}
        }
    },
    refused("""The environment prefix "tool" is not made of capital letters, digits and underscores""") {
        environmentPrefix("tool")
    },
    refused("""The environment prefix gives options of several commands the environment variable "TOOL_A_B_C"""") {
        environmentPrefix("TOOL")
        command("a") {
            optional("--b-c")
            run {}
        }
        command("a-b") {
            optional("--c")
            run {}
        }
    },
)

class DeclarationRuleTest : FunSpec({
    context("a declaration is refused for") {
        withData(nameFn = { refused -> refused.problem }, values + rules + commands) { refused ->
            refusalsOf(refused.block) shouldContainExactly listOf(refused.problem)
        }
    }

    context("a declaration is accepted with") {
        test("an alias of as many words as allowed") {
            shouldNotThrowAny {
                cli("tool") {
                    command(INIT) { run {} }
                    alias("ci", INIT, *Array(Limits.MAX_ALIAS_WORDS - 1) { "x" })
                }
            }
        }

        test("the same variable named by two commands") {
            shouldNotThrowAny {
                cli("tool") {
                    environmentPrefix("TOOL")
                    listOf("a", "b").forEach { name ->
                        command(name) {
                            optional(NAME) { fromEnvironment("NAME") }
                            run {}
                        }
                    }
                }
            }
        }
    }
})
