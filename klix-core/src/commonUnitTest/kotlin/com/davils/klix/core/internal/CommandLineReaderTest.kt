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
package com.davils.klix.core.internal

import com.davils.klix.core.Limits
import com.davils.klix.core.cli
import com.davils.klix.core.fixture.FEATURE
import com.davils.klix.core.fixture.INIT
import com.davils.klix.core.fixture.TEMPLATE
import com.davils.klix.core.fixture.YES
import com.davils.klix.core.fixture.initializer
import com.davils.kore.core.arguments.conversion.Converters
import com.davils.kore.testing.HostileFragments
import com.davils.kore.testing.isSafeToShow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith

private const val APP: String = "app"
private const val SERVICE_VALUE: String = "service"
private const val OFFSET: String = "--offset"

private const val NAME: String = "<name>"
private const val NOPE: String = "--nope"
private const val SECRET: String = "s3cr3t"
private const val FEATURE_GIVEN: String = "$FEATURE=x"
private const val HELP: String = "--help"
private const val VERSION: String = "--version"
private const val UNKNOWN_VERSION: String = """unknown option "--version""""

private suspend fun readAll(argv: List<String>): CommandLine = CommandLineReader(initializer().declare()).read(argv)

private suspend fun read(vararg argv: String): CommandLine = readAll(argv.toList())

private suspend fun problemsOf(vararg argv: String): List<String> = readAll(argv.toList()).problems

private suspend fun problemsOfAll(argv: List<String>): List<String> = readAll(argv).problems

private suspend fun valuesOf(vararg argv: String): Map<String, List<String>> =
    readAll(argv.toList()).raw.mapKeys { (value, _) -> value.displayName }

class CommandLineReaderTest : FunSpec({
    context("commands") {
        test("a command name descends into the command") {
            read(INIT, APP).command.name shouldBe INIT
        }

        test("a typo in a command name suggests the command") {
            problemsOf("inti").single() shouldBe """unknown command "inti"; did you mean "init"?"""
        }

        test("a command name without a close match gets no suggestion") {
            problemsOf("deploy").single() shouldBe """unknown command "deploy""""
        }
    }

    context("options") {
        test("a long option takes its value after an equals sign or as the next argument") {
            valuesOf(INIT, APP, "$TEMPLATE=service")[TEMPLATE] shouldBe listOf(SERVICE_VALUE)
            valuesOf(INIT, APP, TEMPLATE, SERVICE_VALUE)[TEMPLATE] shouldBe listOf(SERVICE_VALUE)
        }

        test("a short option takes the next argument") {
            valuesOf(INIT, APP, "-t", SERVICE_VALUE)[TEMPLATE] shouldBe listOf(SERVICE_VALUE)
        }

        test("a value that starts with a dash belongs to the option before it") {
            val calc = cli("calc") {
                required(OFFSET, type = Converters.int)
                run {}
            }

            val line = CommandLineReader(calc.declare()).read(listOf(OFFSET, "-5"))

            line.raw.mapKeys { (value, _) -> value.displayName }[OFFSET] shouldBe listOf("-5")
            line.problems.shouldBeEmpty()
        }

        test("an option without its value at the end is a problem") {
            problemsOf(INIT, APP, TEMPLATE).single() shouldBe """option "--template" needs a value"""
        }

        test("a repeatable option collects every value in order") {
            valuesOf(INIT, APP, FEATURE, "a", "$FEATURE=b")[FEATURE] shouldBe listOf("a", "b")
        }

        test("a single option given twice is a problem") {
            problemsOf(INIT, APP, "-t", "a", TEMPLATE, "b").single() shouldBe
                """option "--template" is given more than once"""
        }

        test("a flag given twice is no problem") {
            problemsOf(INIT, APP, YES, "-y").shouldBeEmpty()
        }

        test("a flag with a value is a problem") {
            problemsOf(INIT, APP, "$YES=no").single() shouldBe """flag "--yes" takes no value"""
        }

        test("an unknown long option suggests the closest one") {
            problemsOf(INIT, APP, "--tempalte=$LIBRARY_VALUE").single() shouldBe
                """unknown option "--tempalte"; did you mean "--template"?"""
        }

        test("an unknown option never shows the value written into it") {
            problemsOf(
                INIT,
                APP,
                "--tokn=secret",
            ).single() shouldBe """unknown option "--tokn"; did you mean "--token"?"""
        }

        test("an unknown letter among bundled short flags is an unknown option") {
            problemsOf(INIT, APP, "-yx").single() shouldStartWith """unknown option "-x""""
        }

        test("options of a parent are not read after its subcommand") {
            problemsOf(INIT, APP, VERSION).single() shouldBe UNKNOWN_VERSION
        }
    }

    context("arguments") {
        test("arguments fill the declared arguments in order") {
            valuesOf(INIT, APP)[NAME] shouldBe listOf(APP)
        }

        test("an argument beyond the declared ones is a problem") {
            problemsOf(INIT, APP, "extra").single() shouldBe """unexpected argument "extra""""
        }

        test("everything after a double dash is an argument") {
            valuesOf(INIT, "--", "--yes")[NAME] shouldBe listOf(YES)
        }

        test("a single dash is an argument") {
            valuesOf(INIT, "-")[NAME] shouldBe listOf("-")
        }
    }

    context("requests") {
        test("help before a double dash asks for the help of the command reached so far") {
            val line = read(INIT, HELP, NOPE)

            line.request shouldBe Request.HELP
            line.command.name shouldBe INIT
            line.problems.shouldBeEmpty()
        }

        test("the short help asks for help too") {
            read("-h").request shouldBe Request.HELP
        }

        test("help after a double dash is an argument") {
            valuesOf(INIT, "--", HELP)[NAME] shouldBe listOf(HELP)
        }

        test("version is an unknown option of a program without a version") {
            val unversioned = cli("plain") { run {} }.declare()

            val problems = CommandLineReader(unversioned).read(listOf(VERSION)).problems

            problems.single() shouldBe UNKNOWN_VERSION
        }

        test("a misspelt version on the root is suggested") {
            problemsOf("--versoin").single() shouldBe """unknown option "--versoin"; did you mean "--version"?"""
        }

        test("version on the root asks for the version") {
            read(VERSION).request shouldBe Request.VERSION
        }

        test("a plain command line asks to run") {
            read(INIT, APP).request shouldBe Request.RUN
        }
    }

    context("the token after an unknown option") {
        test("is not shown when it is an unexpected argument") {
            problemsOf(INIT, APP, "--tokn", SECRET) shouldBe listOf(
                """unknown option "--tokn"; did you mean "--token"?""",
                """unexpected argument after the unknown option "--tokn"""",
            )
        }

        test("is not shown when it is an unknown command") {
            problemsOf("--tokn", SECRET).last() shouldBe """unknown command after the unknown option "--tokn""""
        }

        test("is shown when the unknown option carried its value") {
            problemsOf(INIT, APP, "--tokn=x", "extra").last() shouldBe """unexpected argument "extra""""
        }
    }

    context("every problem") {
        test("is reported, not only the first") {
            problemsOf(INIT, "--tempalte", "x", NOPE) shouldHaveSize 2
        }

        test("is safe to show however hostile the input") {
            val hostile = "--x${HostileFragments.CLEAR_SCREEN}${HostileFragments.RIGHT_TO_LEFT_OVERRIDE}\nforged"

            problemsOf(INIT, APP, hostile).all { problem -> isSafeToShow(problem) } shouldBe true
        }
    }

    context("limits") {
        test("too many arguments are refused before they are read") {
            val argv = List(Limits.MAX_ARGUMENTS + 1) { NOPE }

            problemsOfAll(argv).single() shouldBe
                "the command line has ${Limits.MAX_ARGUMENTS + 1} arguments, more than ${Limits.MAX_ARGUMENTS}"
        }

        test("an overlong argument is refused before it is read") {
            val long = "a".repeat(Limits.MAX_ARGUMENT_LENGTH + 1)

            problemsOf(INIT, long).single() shouldBe
                "argument 2 is longer than ${Limits.MAX_ARGUMENT_LENGTH} characters"
        }

        test("as many arguments as allowed are read") {
            val argv = listOf(INIT, APP) + List(Limits.MAX_ARGUMENTS - 2) { FEATURE_GIVEN }

            problemsOfAll(argv).none { problem -> problem.startsWith("the command line has") } shouldBe true
        }

        test("an argument as long as allowed is read") {
            val long = "a".repeat(Limits.MAX_ARGUMENT_LENGTH)

            valuesOf(INIT, long)[NAME] shouldBe listOf(long)
        }

        test("an option given as often as allowed is read") {
            val argv = listOf(INIT, APP) + List(Limits.MAX_REPEATS) { FEATURE_GIVEN }

            problemsOfAll(argv).shouldBeEmpty()
        }

        test("an option given more often than allowed is refused") {
            val argv = listOf(INIT, APP) + List(Limits.MAX_REPEATS + 1) { FEATURE_GIVEN }

            problemsOfAll(argv).single() shouldBe
                """option "--feature" is given more than ${Limits.MAX_REPEATS} times"""
        }
    }
})

private const val LIBRARY_VALUE: String = "library"
