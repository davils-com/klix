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

import com.davils.klix.core.fixture.Executed
import com.davils.klix.core.fixture.FEATURE
import com.davils.klix.core.fixture.INIT
import com.davils.klix.core.fixture.InitValues
import com.davils.klix.core.fixture.LIBRARY
import com.davils.klix.core.fixture.RecordingTerminal
import com.davils.klix.core.fixture.SERVICE
import com.davils.klix.core.fixture.TEMPLATE
import com.davils.klix.core.fixture.TOKEN
import com.davils.klix.core.fixture.TOKEN_VARIABLE
import com.davils.klix.core.fixture.YES
import com.davils.klix.core.fixture.initializer
import com.davils.knot.shutdown.exit.ExitCode
import com.davils.kore.core.arguments.conversion.Converter
import com.davils.kore.core.arguments.conversion.Converters
import com.davils.kore.testing.HostileFragments
import com.davils.kore.testing.isSafeToShow
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldBeEmpty
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.string.shouldStartWith
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.cancellation.CancellationException

private const val APP: String = "app"
private const val DEPLOY: String = "deploy"
private const val TARGET: String = "--target"
private const val TARGET_VARIABLE: String = "DEPLOY_TARGET"
private const val FROM_COMMAND_LINE: String = "from-command-line"
private const val FROM_ENVIRONMENT: String = "from-environment"
private const val SECRET_DETAIL: String = "secret detail"
private const val DISK_FULL: String = "disk full"
private const val WORD: String = "word"
private const val VERBOSE: String = "--verbose"
private const val CANCELLATION_TIMEOUT_MILLIS: Long = 50
private const val CUSTOM_EXIT: Int = 3
private const val LONG_TEXT_LENGTH: Int = 400

private suspend fun executed(cli: Cli, argv: List<String>, environment: Map<String, String> = emptyMap()): Executed {
    val terminal = RecordingTerminal()
    val exitCode = cli.execute(argv = argv, environment = environment, terminal = terminal)
    return Executed(exitCode = exitCode, terminal = terminal)
}

private suspend fun initialized(argv: List<String>, environment: Map<String, String> = emptyMap()): InitValues? {
    var recorded: InitValues? = null
    executed(initializer { values -> recorded = values }, argv, environment)
    return recorded
}

private suspend fun failing(throwable: Throwable): Executed =
    executed(cli("davils") { command(INIT) { run { throw throwable } } }, listOf(INIT))

private val refusingWithError: Converter<String> = Converter { _ -> throw AssertionError(SECRET_DETAIL) }

class ExecuteTest : FunSpec({
    context("values") {
        test("a value comes from the command line before the environment") {
            val values = initialized(
                listOf(INIT, APP, TOKEN, FROM_COMMAND_LINE),
                mapOf(TOKEN_VARIABLE to FROM_ENVIRONMENT),
            )

            values?.token shouldBe FROM_COMMAND_LINE
        }

        test("a declared environment variable fills a missing option") {
            initialized(listOf(INIT, APP), mapOf(TOKEN_VARIABLE to FROM_ENVIRONMENT))?.token shouldBe FROM_ENVIRONMENT
        }

        test("an empty environment variable counts as not set") {
            initialized(listOf(INIT, APP), mapOf(TOKEN_VARIABLE to ""))?.token.shouldBeNull()
        }

        test("the default applies when neither gives a value") {
            val values = initialized(listOf(INIT, APP))

            values?.name shouldBe APP
            values?.template shouldBe LIBRARY
            values?.features.orEmpty().shouldBeEmpty()
            values?.token.shouldBeNull()
            values?.isYes shouldBe false
        }

        test("a given value is converted by its converter") {
            initialized(listOf(INIT, APP, "-t", "SERVICE"))?.template shouldBe SERVICE
        }

        test("a repeated option keeps every value in order") {
            initialized(listOf(INIT, APP, FEATURE, "a", FEATURE, "b"))?.features shouldBe listOf("a", "b")
        }

        test("a flag is true when it is given, under any of its names") {
            initialized(listOf(INIT, APP, YES))?.isYes shouldBe true
            initialized(listOf(INIT, APP, "-y"))?.isYes shouldBe true
        }

        test("a flag reads its environment variable as a boolean") {
            val verboseValues = mutableListOf<Boolean>()
            val program = cli("echo") {
                val isVerbose by flag(VERBOSE) { fromEnvironment("ECHO_VERBOSE") }
                run { verboseValues += isVerbose }
            }

            executed(program, emptyList(), mapOf("ECHO_VERBOSE" to "true"))

            verboseValues shouldBe listOf(true)
        }

        test("the values of every command on the way are read") {
            val verboseValues = mutableListOf<Boolean>()
            val program = cli("echo") {
                val isVerbose by flag(VERBOSE)
                command("say") { run { verboseValues += isVerbose } }
            }

            executed(program, listOf(VERBOSE, "say")).exitCode shouldBe CommandExitCodes.SUCCESS

            verboseValues shouldBe listOf(true)
        }

        test("a second execute does not see the values of the first") {
            val program = cli("echo") {
                val word by argument(WORD)
                run { terminal.write("$word\n") }
            }

            executed(program, listOf("one"))
            val second = executed(program, listOf("two"))

            second.stdout shouldBe "two\n"
        }
    }

    context("problems") {
        test("are all reported with a hint where to find the usage") {
            val execution = executed(initializer(), listOf(INIT, "--tempalte=library"))

            execution.exitCode shouldBe CommandExitCodes.USAGE
            execution.stdout.shouldBeEmpty()
            execution.stderr shouldBe """
                |error: unknown option "--tempalte"; did you mean "--template"?
                |error: missing argument "<name>"
                |
                |Run "davils init --help" for usage.
                |
            """.trimMargin()
        }

        test("a missing required option names its environment variable") {
            val program = cli(DEPLOY) {
                val target by required(TARGET) { fromEnvironment(TARGET_VARIABLE) }
                run { terminal.write(target) }
            }

            executed(program, emptyList()).stderr shouldStartWith
                """error: missing option "--target" and its environment variable "DEPLOY_TARGET" is not set"""
        }

        test("a refused choice suggests the closest one") {
            val execution = executed(initializer(), listOf(INIT, APP, TEMPLATE, "libary"))

            execution.exitCode shouldBe CommandExitCodes.USAGE
            execution.stderr shouldStartWith """error: invalid value for "--template": "libary" """
            execution.stderr shouldContain """did you mean "library"?"""
        }

        test("a refused value from the environment names its variable") {
            val program = cli(DEPLOY) {
                val port by optional("--port", type = Converters.int) { fromEnvironment("DEPLOY_PORT") }
                run { terminal.write("${port ?: 0}") }
            }

            executed(program, emptyList(), mapOf("DEPLOY_PORT" to "eighty")).stderr shouldStartWith
                """error: invalid value for "--port" in the environment variable "DEPLOY_PORT": "eighty" """
        }

        test("an environment variable as long as an argument may be is read") {
            val long = "a".repeat(Limits.MAX_ARGUMENT_LENGTH)

            initialized(listOf(INIT, APP), mapOf(TOKEN_VARIABLE to long))?.token shouldBe long
        }

        test("an environment variable longer than an argument may be is refused without its value") {
            val long = "a".repeat(Limits.MAX_ARGUMENT_LENGTH + 1)

            val execution = executed(initializer(), listOf(INIT, APP), mapOf(TOKEN_VARIABLE to long))

            execution.exitCode shouldBe CommandExitCodes.USAGE
            execution.stderr shouldStartWith
                """error: the environment variable "DAVILS_TOKEN" is longer than ${Limits.MAX_ARGUMENT_LENGTH} characters"""
        }

        test("a value is never read from a variable it did not declare") {
            val seen = mutableListOf<Int?>()
            val program = cli("echo") {
                val number by optionalArgument(WORD, type = Converters.int)
                run { seen += number }
            }

            executed(program, emptyList(), mapOf("" to "42"))

            seen shouldBe listOf(null)
        }

        test("a converter that throws an Error is reported as an invalid value, not as a crash") {
            val program = cli("echo") {
                val word by argument(WORD, type = refusingWithError)
                run { terminal.write(word) }
            }

            val execution = executed(program, listOf("hello"))

            execution.exitCode shouldBe CommandExitCodes.USAGE
            execution.stderr shouldStartWith """error: invalid value for "<word>": "hello" could not be read as """
            execution.stderr shouldNotContain SECRET_DETAIL
        }

        test("a sensitive value is never shown and gets no suggestion") {
            val program = cli("login") {
                val secret by optional("--secret", type = Converters.choice("alpha", "beta")) { sensitive() }
                run { terminal.write(secret.orEmpty()) }
            }

            val stderr = executed(program, listOf("--secret", "alpah")).stderr

            stderr shouldStartWith """error: invalid value for "--secret": **** could not be read as """
            stderr shouldNotContain "alpah"
            stderr shouldNotContain "did you mean"
        }

        test("a sensitive option on the command line warns and goes on") {
            val execution = executed(initializer(), listOf(INIT, APP, TOKEN, FROM_COMMAND_LINE))

            execution.exitCode shouldBe CommandExitCodes.SUCCESS
            execution.stderr shouldBe """
                |warning: "--token" was given on the command line, where other users of this machine can see it; prefer the environment variable "DAVILS_TOKEN"
                |
            """.trimMargin()
        }

        test("an option that is not sensitive does not warn when it is given on the command line") {
            val program = cli(DEPLOY) {
                val target by optional(TARGET) { fromEnvironment(TARGET_VARIABLE) }
                run { terminal.write(target.orEmpty()) }
            }

            executed(program, listOf(TARGET, "prod")).stderr.shouldBeEmpty()
        }
    }

    context("requests") {
        test("help is written to the standard output and succeeds") {
            val execution = executed(initializer(), listOf(INIT, "--help"))

            execution.exitCode shouldBe CommandExitCodes.SUCCESS
            execution.stdout shouldStartWith "Usage: davils init"
            execution.stderr.shouldBeEmpty()
        }

        test("help wins over the problems of the command line") {
            executed(initializer(), listOf(INIT, "--nope", "--help")).exitCode shouldBe CommandExitCodes.SUCCESS
        }

        test("version is written with the program name and succeeds") {
            val execution = executed(initializer(), listOf("--version"))

            execution.exitCode shouldBe CommandExitCodes.SUCCESS
            execution.stdout shouldBe "davils 1.0.0\n"
        }

        test("version is escaped") {
            val program = cli("echo") {
                version = "1.0${HostileFragments.CLEAR_SCREEN}${HostileFragments.FORGED_LOG_LINE}"
                run {}
            }

            val stdout = executed(program, listOf("--version")).stdout

            stdout.lines().all { line -> isSafeToShow(line) } shouldBe true
            stdout.lines().count { line -> line.isNotEmpty() } shouldBe 1
        }

        test("a command without an action shows its help on the standard error") {
            val execution = executed(initializer(), emptyList())

            execution.exitCode shouldBe CommandExitCodes.USAGE
            execution.stdout.shouldBeEmpty()
            execution.stderr shouldStartWith "Usage: davils"
        }
    }

    context("actions") {
        test("success exits with SUCCESS") {
            executed(initializer(), listOf(INIT, APP)).exitCode shouldBe CommandExitCodes.SUCCESS
        }

        test("fail writes the message and returns its exit code") {
            val program = cli("echo") { run { fail(DISK_FULL, ExitCode(CUSTOM_EXIT)) } }

            val execution = executed(program, emptyList())

            execution.exitCode shouldBe ExitCode(CUSTOM_EXIT)
            execution.stderr shouldBe "error: $DISK_FULL\n"
        }

        test("failIf writes the message and returns its exit code when its condition holds") {
            val program = cli("echo") { run { failIf(true, DISK_FULL, ExitCode(CUSTOM_EXIT)) } }

            val execution = executed(program, emptyList())

            execution.exitCode shouldBe ExitCode(CUSTOM_EXIT)
            execution.stderr shouldBe "error: $DISK_FULL\n"
        }

        test("failIf exits with FAILURE when no exit code is given") {
            val program = cli("echo") { run { failIf(true, DISK_FULL) } }

            executed(program, emptyList()).exitCode shouldBe CommandExitCodes.FAILURE
        }

        test("failIf lets the action go on when its condition does not hold") {
            val program = cli("echo") {
                run {
                    failIf(false, DISK_FULL)
                    terminal.write("done")
                }
            }

            val execution = executed(program, emptyList())

            execution.exitCode shouldBe CommandExitCodes.SUCCESS
            execution.stdout shouldBe "done"
            execution.stderr.shouldBeEmpty()
        }

        test("fail writes a long message whole") {
            val message = "m".repeat(LONG_TEXT_LENGTH)
            val program = cli("echo") { run { fail(message) } }

            executed(program, emptyList()).stderr shouldBe "error: $message\n"
        }

        test("fail escapes its message") {
            val program = cli("echo") {
                run { fail("bad ${HostileFragments.CLEAR_SCREEN}${HostileFragments.FORGED_LOG_LINE}") }
            }

            val execution = executed(program, emptyList())

            execution.exitCode shouldBe CommandExitCodes.FAILURE
            execution.stderr.lines().all { line -> isSafeToShow(line) } shouldBe true
            execution.stderr.lines().count { line -> line.isNotEmpty() } shouldBe 1
        }

        test("an unexpected exception exits with SOFTWARE and does not show its message") {
            val execution = failing(IllegalStateException(SECRET_DETAIL))

            execution.exitCode shouldBe CommandExitCodes.SOFTWARE
            execution.stderr shouldBe """
                |error: "davils init" failed unexpectedly (IllegalStateException)
                |
            """.trimMargin()
            execution.stderr shouldNotContain SECRET_DETAIL
        }

        test("an exception of an anonymous class is still named as unexpected") {
            val execution = failing(object : RuntimeException(SECRET_DETAIL) {})

            execution.exitCode shouldBe CommandExitCodes.SOFTWARE
            execution.stderr shouldStartWith """error: "davils init" failed unexpectedly ("""
            execution.stderr shouldNotContain SECRET_DETAIL
        }

        test("a cancellation that does not come from the caller is an unexpected failure") {
            failing(CancellationException(SECRET_DETAIL)).exitCode shouldBe CommandExitCodes.SOFTWARE
        }

        test("the caller's cancellation is not turned into an exit code") {
            val program = cli("wait") { run { awaitCancellation() } }

            shouldThrow<CancellationException> {
                withTimeout(
                    CANCELLATION_TIMEOUT_MILLIS,
                ) { program.execute(emptyList(), emptyMap(), RecordingTerminal()) }
            }
        }
    }

    test("a cancelled caller starts no further command of a chain") {
        val ran = mutableListOf<String>()
        val tool = cli("tool") {
            chainsCommands()
            command("a") {
                run {
                    ran += "a"
                    currentCoroutineContext().cancel()
                }
            }
            command("b") { run { ran += "b" } }
        }

        shouldThrow<CancellationException> {
            coroutineScope { tool.execute(argv = listOf("a", "b"), terminal = RecordingTerminal()) }
        }
        ran shouldBe listOf("a")
    }
})
