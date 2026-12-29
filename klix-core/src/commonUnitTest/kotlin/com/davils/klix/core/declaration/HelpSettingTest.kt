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

import com.davils.klix.core.cli
import com.davils.klix.core.fixture.RecordingTerminal
import com.davils.klix.core.fixture.executed
import com.davils.kore.core.arguments.conversion.Converters
import com.davils.kore.testing.HostileFragments
import com.davils.kore.testing.isSafeToShow
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain

private const val COMMIT: String = "commit"
private const val OUTPUT: String = "Output"
private const val TOOL: String = "tool"
private const val HUNTER: String = "hunter2"
private const val NARROW: Int = 50

private val everything: CommandBuilder.() -> Unit = {
    description = "Copies files"
    version = "1.0.0"
    epilog = "Examples:\n  tool a b\n"
    environmentPrefix("TOOL")
    completion()
    val output = group(OUTPUT, description = "How the result is shown")
    arguments("source") { describedAs("What to copy") }
    argument("target")
    flag("--color", "-c") {
        negatable()
        inGroup(output)
        describedAs("Use colours")
    }
    defaulted("--format", default = "text", type = Converters.choice("text", "json")) {
        inGroup(output)
        noEnvironment()
    }
    counted("--verbose", "-v")
    several("--size", count = 2, type = Converters.int) { placeholder("pixels") }
    pairs("--define", "-D") { noEnvironment() }
    oneOf("--small" to 1, "--large" to 2, default = 1) { noEnvironment() }
    defaulted("--when", default = "auto") {
        impliedValue("always")
        noEnvironment()
    }
    derived("--path", default = { "x" }, shownDefault = "next to the source") { noEnvironment() }
    optional("--old") {
        deprecated("use --new")
        noEnvironment()
    }
    optional("--secret-door") { hidden() }
    information("--license", description = "Show the license and exit") { "Apache" }
    run {}
}

private val everythingShown: String = """
    |Usage: tool [options] <source>... <target>
    |
    |Copies files
    |
    |Arguments:
    |  <source>...  What to copy
    |  <target>
    |
    |Options:
    |  -v, --verbose                      (repeatable; env: TOOL_VERBOSE)
    |      --size <pixels> <pixels>
    |  -D, --define <key=text>            (repeatable)
    |      --small, --large               (default: --small)
    |      --when[=<text>]                (default: auto)
    |      --path <text>                  (default: next to the source)
    |      --old <text>                   (deprecated)
    |      --license                      Show the license and exit
    |  -h, --help                         Show this help and exit
    |      --version                      Show the version and exit
    |      --generate-completion <shell>  Write the completion script of a shell and exit
    |
    |Output:
    |  How the result is shown
    |  -c, --color, --no-color  Use colours (env: TOOL_COLOR)
    |      --format <choice>    (one of: text, json; default: text)
    |
    |Examples:
    |  tool a b
    |
""".trimMargin()

private val commands: CommandBuilder.() -> Unit = {
    chainsCommands()
    alias("ci", COMMIT, "--all")
    command(COMMIT) {
        description = "Records changes"
        flag("--all")
        run {}
    }
    command("save") {
        deprecated()
        run {}
    }
    command("debug") {
        hidden()
        run {}
    }
}

private val wrappedShown: String = """
    |Usage: tool [options]
    |
    |A description that is too long for a line of a
    |narrow terminal
    |
    |Options:
    |      --name <text>  A name that is too long for a
    |                     line of a narrow terminal
    |  -h, --help         Show this help and exit
    |
""".trimMargin()

private val wrapping: CommandBuilder.() -> Unit = {
    description = "A description that is too long for a line of a narrow terminal"
    optional("--name") { describedAs("A name that is too long for a line of a narrow terminal") }
    run {}
}

class HelpSettingTest : FunSpec({
    context("help") {
        test("shows every setting of a value") {
            cli(TOOL, everything).help() shouldBe everythingShown
        }

        test("shows chained, aliased and deprecated commands, and no hidden one") {
            cli(TOOL, commands).help() shouldBe """
                |Usage: tool [options] <command>...
                |
                |Commands:
                |  commit  Records changes
                |  save    (deprecated)
                |  ci      Same as commit --all
                |
                |Options:
                |  -h, --help  Show this help and exit
                |
            """.trimMargin()
        }

        test("wraps its lines to a width") {
            cli(TOOL, wrapping).help(commandPath = emptyList(), columns = NARROW) shouldBe wrappedShown
        }

        test("wraps its lines to an interactive terminal only") {
            val narrow = RecordingTerminal(isInteractive = true, columns = NARROW)
            val piped = RecordingTerminal(columns = NARROW)

            executed(narrow, argv = listOf("--help"), declaration = wrapping).stdout shouldBe wrappedShown
            executed(piped, argv = listOf("--help"), declaration = wrapping).stdout shouldBe
                cli(TOOL, wrapping).help()
        }

        test("keeps the text whole where a name leaves too little room") {
            val help = cli(TOOL, wrapping).help(commandPath = emptyList(), columns = 30)

            help.lines().any { line -> line.endsWith("for a line of a narrow terminal") } shouldBe true
        }

        test("refuses a width that is not positive") {
            shouldThrow<IllegalArgumentException> { cli(TOOL, wrapping).help(commandPath = emptyList(), columns = 0) }
        }

        test("never shows the default of a sensitive value") {
            val help = cli(TOOL) {
                derived("--token", default = { "x" }, shownDefault = HUNTER) { sensitive() }
                oneOf("--$HUNTER" to 1, "--other" to 2, default = 2) { sensitive() }
                run {}
            }.help()

            help shouldNotContain "default"
        }

        test("is safe to show however hostile its texts") {
            val hostile = "a${HostileFragments.CLEAR_SCREEN}\n${HostileFragments.FORGED_LOG_LINE}"
            val help = cli(TOOL) {
                epilog = hostile
                val group = group(hostile, description = hostile)
                optional("--name") {
                    placeholder(hostile)
                    inGroup(group)
                }
                derived("--path", default = { "" }, shownDefault = hostile)
                information("--license", description = hostile) { "" }
                command(COMMIT) { run {} }
                alias("ci", COMMIT, hostile)
                run {}
            }.help()

            help.lines().all { line -> isSafeToShow(line) } shouldBe true
        }

        test("names a group for a log") {
            val shown = mutableListOf<String>()
            cli(TOOL) {
                shown += group(OUTPUT).toString()
                run {}
            }

            shown.first() shouldBe """OptionGroup("Output")"""
        }
    }

    test("the text of a group keeps the width with its indentation") {
        val tool = cli(TOOL) {
            val output = group(OUTPUT, description = "word ".repeat(NARROW).trimEnd())
            flag("--color") { inGroup(output) }
            run {}
        }

        val shown = tool.help(commandPath = emptyList(), columns = NARROW)
        val described = shown.lines().filter { line -> "word" in line }

        described.all { line -> line.length <= NARROW } shouldBe true
    }
})
