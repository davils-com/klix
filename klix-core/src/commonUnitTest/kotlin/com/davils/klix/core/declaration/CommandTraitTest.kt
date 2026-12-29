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
import com.davils.klix.core.fixture.problemsOf
import com.davils.klix.core.fixture.ran
import com.davils.kore.core.arguments.conversion.Converters
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.string.shouldStartWith

private const val NOTHING: String = "nothing"
private const val REMOTE: String = "remote"
private const val FAST: String = "--fast"
private const val BUILD: String = "build"
private const val CLEAN: String = "clean"
private const val TEST: String = "test"
private const val COMMIT: String = "commit"
private const val HUNTER: String = "hunter2"
private const val LICENSE: String = "--license"
private const val LICENSE_LINES: Int = 3

private val chaining: CommandBuilder.() -> Unit = {
    chainsCommands()
    before { terminal.write("start;") }
    command(CLEAN) { run { terminal.write("clean;") } }
    command(BUILD) {
        val target by argument("target")
        val isFast by flag(FAST)
        run { terminal.write("build $target $isFast;") }
    }
    command(TEST) {
        run {
            terminal.write("test;")
            fail("a test failed")
        }
    }
}

private val committing: CommandBuilder.() -> Unit = {
    alias("ci", COMMIT, "--all")
    alias("save", COMMIT)
    command(COMMIT) {
        val isAll by flag("--all")
        val message by optionalArgument("message", type = Converters.int)
        run { terminal.write("$isAll ${message ?: NOTHING}") }
    }
}

private const val LONG: Int = 5_000

class CommandTraitTest : FunSpec({
    context("chained commands") {
        test("run in turn after what runs before them") {
            ran(CLEAN, BUILD, "app", FAST, declaration = chaining).stdout shouldBe "start;clean;build app true;"
        }

        test("stop at the first that fails") {
            val shown = ran(TEST, CLEAN, declaration = chaining)

            shown.exitCode shouldBe CommandExitCodes.FAILURE
            shown.stdout shouldBe "start;test;"
        }

        test("are all checked before the first one runs") {
            val shown = ran(CLEAN, BUILD, declaration = chaining)

            shown.exitCode shouldBe CommandExitCodes.USAGE
            shown.stdout shouldBe ""
        }

        test("are refused twice and when they are unknown") {
            problemsOf(CLEAN, CLEAN, declaration = chaining) shouldContainExactly
                listOf("""error: command "clean" is given more than once""")
            problemsOf(CLEAN, "tset", declaration = chaining) shouldContainExactly
                listOf("""error: unknown command "tset"; did you mean "test"?""")
        }

        test("take everything after a double dash as an argument") {
            ran(BUILD, "--", CLEAN, declaration = chaining).stdout shouldBe "start;build clean false;"
        }
    }

    context("what runs before a subcommand") {
        test("runs from the outer to the inner command, and not before the own action") {
            val declaration: CommandBuilder.() -> Unit = {
                before { terminal.write("root;") }
                command(REMOTE) {
                    before { terminal.write("remote;") }
                    command("add") { run { terminal.write("add") } }
                    run { terminal.write("list") }
                }
            }

            ran(REMOTE, "add", declaration = declaration).stdout shouldBe "root;remote;add"
            ran(REMOTE, declaration = declaration).stdout shouldBe "root;list"
        }

        test("keeps the subcommand from running when it fails") {
            val shown = ran(CLEAN) {
                before { fail("no access") }
                command(CLEAN) { run { terminal.write(CLEAN) } }
            }

            shown.stdout shouldBe ""
            shown.stderr shouldBe "error: no access\n"
        }
    }

    context("an alias") {
        test("stands for its words, before the ones that follow it") {
            ran("ci", "5", declaration = committing).stdout shouldBe "true 5"
            ran("save", declaration = committing).stdout shouldBe "false nothing"
        }

        test("is suggested like a command") {
            problemsOf("sav", declaration = committing) shouldContainExactly
                listOf("""error: unknown command "sav"; did you mean "save"?""")
        }
    }

    context("names without regard to case") {
        val declaration: CommandBuilder.() -> Unit = {
            ignoresCase()
            command(BUILD) {
                val isFast by flag(FAST, "-f")
                run { terminal.write(isFast.toString()) }
            }
        }

        test("match commands and long options") {
            ran("Build", "--FAST", declaration = declaration).stdout shouldBe "true"
            ran("BUILD", "--Help", declaration = declaration).stdout shouldStartWith "Usage: tool build"
        }

        test("leave short options alone") {
            problemsOf(BUILD, "-F", declaration = declaration).single() shouldStartWith """error: unknown option "-F""""
        }

        test("are off without the setting") {
            problemsOf("Clean", declaration = chaining).single() shouldStartWith """error: unknown command "Clean""""
        }
    }

    context("an empty call") {
        val declaration: CommandBuilder.() -> Unit = {
            helpsWhenEmpty()
            argument("name")
            run {}
        }

        test("shows the help in place of the problems") {
            val shown = ran(declaration = declaration)

            shown.exitCode shouldBe CommandExitCodes.USAGE
            shown.stderr shouldStartWith "Usage: tool [options] <name>"
        }

        test("is not empty with an option") {
            problemsOf("--nope", declaration = declaration).first() shouldStartWith "error: unknown option"
        }
    }

    context("an information") {
        test("writes its text and ends the tool, over everything after it") {
            val shown = ran(LICENSE, "--nope") {
                information(LICENSE, "-l") { "Apache\n\u001B[2J2.0\n" }
                run {}
            }

            shown.exitCode shouldBe CommandExitCodes.SUCCESS
            shown.stdout.lines() shouldHaveSize LICENSE_LINES
            shown.stdout shouldNotContain "\u001B"
        }

        test("ends the tool without its message when it fails") {
            val shown = ran(LICENSE) {
                information(LICENSE) { error(HUNTER) }
                run {}
            }

            shown.exitCode shouldBe CommandExitCodes.SOFTWARE
            shown.stderr shouldNotContain HUNTER
        }
    }

    context("deprecation") {
        test("warns about a command and an option that are used, and only then") {
            val declaration: CommandBuilder.() -> Unit = {
                command("old") {
                    deprecated("use new")
                    optional("--mode") { deprecated() }
                    run {}
                }
            }

            ran("old", declaration = declaration).stderr shouldBe
                """warning: "tool old" is deprecated: use new""" + "\n"
            ran("old", "--mode", "x", declaration = declaration).stderr shouldBe
                """warning: "tool old" is deprecated: use new""" + "\n" + """warning: "--mode" is deprecated""" + "\n"
        }
    }

    test("an empty command does not hide an earlier problem behind its help") {
        problemsOf("--fats", "a") {
            command("a") {
                helpsWhenEmpty()
                run {}
            }
        } shouldContainExactly listOf("""error: unknown option "--fats"""")
    }

    test("a long line of an information is written whole") {
        val license = "x\u001B".repeat(LONG)

        ran(LICENSE) {
            information(LICENSE) { license }
            run {}
        }.stdout shouldBe "x\\u{001B}".repeat(LONG) + "\n"
    }
})
