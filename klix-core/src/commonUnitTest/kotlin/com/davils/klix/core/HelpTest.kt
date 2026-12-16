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

import com.davils.klix.core.fixture.INIT
import com.davils.klix.core.fixture.RecordingTerminal
import com.davils.klix.core.fixture.initializer
import com.davils.kore.core.arguments.conversion.Converters
import com.davils.kore.testing.HostileFragments
import com.davils.kore.testing.isSafeToShow
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain

private const val TOOL: String = "tool"
private const val HUNTER: String = "hunter2"
private const val LONG_TEXT_LENGTH: Int = 400

private val rootHelp: String = """
    |Usage: davils [options] <command>
    |
    |Creates new Davils projects
    |
    |Commands:
    |  init  Creates a new project
    |
    |Options:
    |  -h, --help     Show this help and exit
    |      --version  Show the version and exit
    |
""".trimMargin()

private val initHelp: String = """
    |Usage: davils init [options] <name>
    |
    |Creates a new project
    |
    |Arguments:
    |  <name>  Directory of the new project
    |
    |Options:
    |  -t, --template <choice>  Template of the project (one of: library, service; default: library)
    |      --feature <text>     Feature to enable (repeatable)
    |      --token <text>       Access token (env: DAVILS_TOKEN)
    |  -y, --yes                Accept every default
    |  -h, --help               Show this help and exit
    |
""".trimMargin()

class HelpTest : FunSpec({
    context("help") {
        test("of the root lists its commands and the version") {
            initializer().help() shouldBe rootHelp
        }

        test("of a command lists its arguments and options") {
            initializer().help(listOf(INIT)) shouldBe initHelp
        }

        test("leaves out the sections without entries") {
            val plain = cli(TOOL) { run {} }

            plain.help() shouldBe """
                |Usage: tool [options]
                |
                |Options:
                |  -h, --help  Show this help and exit
                |
            """.trimMargin()
        }

        test("writes an optional argument in brackets and marks a required option") {
            val help = cli(TOOL) {
                optionalArgument("path", type = Converters.int)
                required("--target")
                run {}
            }.help()

            help shouldContain "Usage: tool [options] [<path>]"
            help shouldContain "--target <text>  (required)"
        }

        test("marks a command that runs without a subcommand as optional") {
            cli(TOOL) {
                command(INIT) { run {} }
                run {}
            }.help() shouldContain "Usage: tool [options] [<command>]"
        }

        test("never shows the default of a sensitive value") {
            val help = cli(TOOL) {
                defaulted("--password", default = HUNTER) { sensitive() }
                run {}
            }.help()

            help shouldNotContain HUNTER
        }

        test("is safe to show however hostile the descriptions") {
            val hostile = "bad${HostileFragments.CLEAR_SCREEN}${HostileFragments.FORGED_LOG_LINE}"
            val help = cli(TOOL) {
                description = hostile
                defaulted("--mode", default = hostile) { describedAs(hostile) }
                run {}
            }.help()

            help.lines().all { line -> isSafeToShow(line) } shouldBe true
            help.lines().none { line -> line.startsWith("2026-11-16") } shouldBe true
        }

        test("shows a long description whole") {
            val long = "d".repeat(LONG_TEXT_LENGTH)
            val help = cli(TOOL) {
                description = long
                flag("--verbose") { describedAs(long) }
                run {}
            }.help()

            help shouldBe """
                |Usage: tool [options]
                |
                |$long
                |
                |Options:
                |      --verbose  $long
                |  -h, --help     Show this help and exit
                |
            """.trimMargin()
        }

        test("of an unknown command is refused") {
            shouldThrow<IllegalArgumentException> {
                initializer().help(
                    listOf("deploy"),
                )
            }.message shouldContain "deploy"
        }
    }

    context("the command line") {
        test("--help writes the help of the command reached so far") {
            val terminal = RecordingTerminal()

            initializer().execute(argv = listOf(INIT, "--help"), environment = emptyMap(), terminal = terminal)

            terminal.stdout shouldBe initHelp
        }

        test("a command without an action writes its help to the standard error") {
            val terminal = RecordingTerminal()

            initializer().execute(argv = emptyList(), environment = emptyMap(), terminal = terminal)

            terminal.stderr shouldBe rootHelp
        }
    }
})
