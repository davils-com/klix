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
import com.davils.klix.core.fixture.ran
import com.davils.kore.core.arguments.conversion.Converters
import com.davils.kore.testing.HostileFragments
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain

private const val ALIAS_LINE: String = "new\tinit --yes"
private const val INIT_LINE: String = "init\tCreates a project"
private const val BUILD: String = "build"
private const val TOKEN: String = "--token"
private const val TAG: String = "--tag"
private const val INIT: String = "init"
private const val TEMPLATE: String = "--template"
private const val NONE: String = "none"
private const val FILES: String = "files"
private const val LIBRARY: String = "library"
private const val SERVICE: String = "service"
private const val COMPLETE: String = "__complete"
private const val GENERATE: String = "--generate-completion"
private const val TOOL: String = "tool"

private val completing: CommandBuilder.() -> Unit = {
    completion()
    version = "1.0.0"
    alias("new", INIT, "--yes")
    command(INIT) {
        description = "Creates a project"
        arguments("name") { suggests { typed -> listOf("${typed}x", "other", "bad\nname", "bad\tname") } }
        optional(TEMPLATE, "-t", type = Converters.choice(LIBRARY, SERVICE)) { describedAs("The template") }
        optional("--output") { suggests(Suggested.FILES) }
        optional("--host") { suggests(Suggested.HOSTS) }
        multiple(TAG) {
            split(",")
            suggests { listOf("one", "two") }
        }
        optional(TOKEN) {
            sensitive()
            suggests { listOf("hunter2") }
        }
        optional("--broken") { suggests { error("broken") } }
        optional("--old") { hidden() }
        flag("--yes", "-y")
        information("--license", description = "Show the license") { "" }
        run { terminal.write("ran") }
    }
    command("secret") {
        hidden()
        run {}
    }
}

private val chaining: CommandBuilder.() -> Unit = {
    completion()
    chainsCommands()
    command(BUILD) { run {} }
    command("test") {
        argument("suite") { suggests(Suggested.DIRECTORIES) }
        run {}
    }
}

private suspend fun answered(vararg words: String, declaration: CommandBuilder.() -> Unit = completing): List<String> =
    answered(words.asList(), declaration)

private suspend fun answered(words: List<String>, declaration: CommandBuilder.() -> Unit = completing): List<String> {
    val shown = ran(listOf(COMPLETE) + words, declaration = declaration).stdout
    return shown.lines().dropLast(1)
}

class CompletionTest : FunSpec({
    context("completing") {
        val answers = listOf(
            listOf("") to listOf(NONE, INIT_LINE, ALIAS_LINE),
            listOf("i") to listOf(NONE, INIT_LINE),
            listOf("--v") to listOf(NONE, "--version"),
            listOf(INIT, TEMPLATE, "") to listOf(NONE, LIBRARY, SERVICE),
            listOf(INIT, TEMPLATE, "s") to listOf(NONE, SERVICE),
            listOf(INIT, "--template=l") to listOf(NONE, "--template=library"),
            listOf(INIT, "--t") to listOf(NONE, "--template\tThe template", TAG, TOKEN),
            listOf(INIT, "-t", LIBRARY, "--te") to listOf(NONE),
            listOf(INIT, "--output", "a") to listOf(FILES),
            listOf(INIT, "--output=a") to listOf(FILES),
            listOf(INIT, "--host", "") to listOf("hosts"),
            listOf(INIT, TAG, "one,t") to listOf(NONE, "one,two"),
            listOf(INIT, "--tag=t") to listOf(NONE, "--tag=two"),
            listOf(INIT, "a") to listOf(NONE, "ax"),
            listOf(INIT, "--", "--y") to listOf(NONE, "--yx"),
            listOf(INIT, "--li") to listOf(NONE, "--license\tShow the license"),
            listOf(INIT, "--ol") to listOf(NONE),
            listOf(INIT, "--yes=") to listOf(NONE),
            listOf(INIT, "--nope=") to listOf(NONE),
            listOf(INIT, "--broken", "") to listOf(NONE),
            listOf(INIT, TOKEN, "") to listOf(NONE),
            listOf("--help", "") to listOf(NONE),
            listOf("nope", "") to listOf(NONE),
            emptyList<String>() to listOf(NONE, INIT_LINE, ALIAS_LINE),
        )
        withData(nameFn = { (words, _) -> "the words $words" }, answers) { (words, expected) ->
            answered(words) shouldContainExactly expected
        }

        test("follows a chain of commands") {
            answered(BUILD, "", declaration = chaining) shouldContainExactly listOf(NONE, BUILD, "test")
            answered("test", "", declaration = chaining) shouldContainExactly listOf("directories")
            answered("test", "a", "b", declaration = chaining) shouldContainExactly listOf(NONE, BUILD)
        }

        test("answers nothing beyond the limits of a command line") {
            answered(INIT, "a".repeat(Limits.MAX_ARGUMENT_LENGTH + 1)) shouldContainExactly listOf(NONE)
        }

        test("gives as many candidates as allowed, and not one more") {
            val many: CommandBuilder.() -> Unit = {
                completion()
                argument("name") { suggests { List(Limits.MAX_SUGGESTIONS + 1) { index -> "n$index" } } }
                run {}
            }

            answered("", declaration = many).size shouldBe Limits.MAX_SUGGESTIONS + 1
        }

        test("leaves out every candidate that is not safe to show") {
            val hostile: CommandBuilder.() -> Unit = {
                completion()
                argument("name") { suggests { HostileFragments.all + "good" } }
                run {}
            }

            answered("goo", declaration = hostile) shouldContainExactly listOf(NONE, "good")
            answered("", declaration = hostile).none { line -> '\u001B' in line } shouldBe true
        }

        test("is an ordinary word for a tool without it") {
            val shown = ran(COMPLETE, "x") {
                val words by arguments("word")
                run { terminal.write(words.toString()) }
            }

            shown.stdout shouldBe "[__complete, x]"
        }
    }

    context("a completion script") {
        withData(nameFn = { shell -> "of ${shell.label} is written by the option" }, Shell.entries) { shell ->
            val written = ran(GENERATE, shell.label, declaration = completing).stdout

            written shouldBe cli(TOOL, completing).completionScript(shell)
            written shouldContain "command tool __complete"
            written shouldNotContain "%NAME%"
            written shouldNotContain "%FUNCTION%"
        }

        test("names a function after a tool with a dash") {
            val script = cli("my-tool", completing).completionScript(Shell.BASH)

            script shouldContain "complete -F _my_tool_complete my-tool"
        }

        test("is refused for another shell, or none") {
            ran("--generate-completion=csh", declaration = completing).stderr shouldContain
                """error: invalid value for "--generate-completion": "csh" is not one of bash, zsh, fish"""
            ran(GENERATE, declaration = completing).stderr shouldContain
                """error: option "--generate-completion" needs a value"""
        }

        test("is refused for a tool that would not answer") {
            shouldThrow<IllegalStateException> { cli(TOOL) { run {} }.completionScript(Shell.ZSH) }
        }
    }

    test("the shells of the completion script are offered") {
        ran(COMPLETE, GENERATE, "", declaration = completing).stdout shouldBe
            listOf(NONE, "bash", "zsh", "fish", "").joinToString("\n")
        ran(COMPLETE, "$GENERATE=z", declaration = completing).stdout shouldBe
            "none\n$GENERATE=zsh\n"
    }

    test("a hidden argument offers nothing") {
        ran(COMPLETE, "") {
            completion()
            argument("mode", type = Converters.choice(LIBRARY, SERVICE)) { hidden() }
            run {}
        }.stdout shouldBe "none\n"
    }
})
